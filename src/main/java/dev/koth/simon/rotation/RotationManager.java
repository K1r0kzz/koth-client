package dev.koth.simon.rotation;

import dev.koth.combat.Keys;
import dev.koth.mixin.SimonClientPlayerAccessor;
import dev.koth.mixin.SimonKeyBindingAccessor;
import dev.koth.simon.utils.MathUtil;
import java.util.function.Predicate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * chat-v4 gg.simon.rotation.RotationManager, the Silent Aim system, on Fabric 1.21.11 (Yarn).
 *
 * Hooks (chat-v4 event, KOTH caller):
 * EventPreTick HIGHEST / LOWEST: Port.tickHead. EventPreRenderTick / EventPostRenderTick: SimonRotationMixin around
 * GameRenderer.render. EventPreEntityRendererMouseUpdate: SimonRotationMixin at GameRenderer.updateCamera HEAD.
 * EventMouseOverUpdate: SimonRotationMixin at GameRenderer.updateCrosshairTarget RETURN. EventPreMotion HIGHEST:
 * Port.motionPre. EventPacketReceive / EventPacketSend LOWEST: Port.packetIn / Port.packetOut.
 * EventPreLocalPlayerTick / EventPostLocalPlayerTick: SimonLocalPlayerMixin around ClientPlayerEntity.tickMovement.
 * EventRightClickMouse / EventSendClickBlockToController: SimonClientMixin. EventThreadBoundPre/PostTick: SimonBucketMixin.
 *
 * chat-v4 ClientSettings used here, fixed at their chat-v4 defaults (KOTH has no client settings page for them):
 * Movement correction = Proper, 3rd person aim view = off, Aim indicator = off, Use Reach = off, Use Hitboxes = off.
 * With Reach and HitBoxes off chat-v4 uses 3.0 reach and 0 expansion; FreeLook / InvWalk / movement tasks are chat-v4
 * modules KOTH does not have (treated as disabled).
 */
public class RotationManager {
   private static final MinecraftClient mc = MinecraftClient.getInstance();
   /** chat-v4 ClientSettings defaults. */
   private static final String MOVEMENT_CORRECTION = "Proper";
   /** chat-v4 ClientSettings "3rd person aim view" (default false there); on here so F5 shows the silent aim. */
   private static final boolean THIRD_PERSON_AIM_VIEW = true;
   private static final double REACH_DISTANCE = 3.0;
   private static final double HIT_BOX_EXPANSION = 0.0;

   private boolean playerYawRestorePending;
   private MouseRotationController activeController;
   private float renderBodyYaw;
   private float savedPlayerYaw;
   private static final HitResult EMPTY_RAY_TRACE = null;
   private float managedPitch;
   private float temporarilySavedPitch;
   public static final RotationManager INSTANCE = new RotationManager();
   private float temporarilySavedYaw;
   private float motionYaw;
   private float savedPreviousYaw;
   private boolean rayTraceRefreshPending;
   private float managedYaw;
   private float previousRenderBodyYaw;
   private int controllerUpdatesThisTick;
   private float previousMotionYaw;
   private MouseButtonActionState forwardMovementOverride;
   private float previousMotionPitch;
   private float mouseSensitivity = 0.0F;
   private boolean movementKeysRemapped;
   private boolean savedLeftKeyState;
   private HitResult normalReachRayTrace;
   private HitResult extendedReachRayTrace;
   private boolean savedRightKeyState;
   private float savedPreviousPitch;
   private boolean savedForwardKeyState;
   private HitResult cachedMouseOverRayTrace;
   private double controllerUpdateAccumulator;
   private boolean controllerHooksPending;
   private float savedPlayerPitch;
   private boolean savedBackKeyState;
   private long controllerUpdateTimer = System.nanoTime();
   private static final float DEFAULT_MOVEMENT_THRESHOLD = 0.4F;
   private boolean renderRotationActive;
   private float motionPitch;
   private float savedRenderYawOffset;

   // ---- chat-v4 key helpers ---------------------------------------------------------------------
   /** chat-v4 KeyBinding.isKeyDown(): the binding's own pressed state (raw field, past kothcombat's isPressed override). */
   private static boolean isKeyDown(KeyBinding keyBinding) {
      return ((SimonKeyBindingAccessor)keyBinding).simon$isPressedRaw();
   }

   private static InputUtil.Key boundKey(KeyBinding keyBinding) {
      return InputUtil.fromTranslationKey(keyBinding.getBoundKeyTranslationKey());
   }

   /** chat-v4 ClientSettings.isPhysicalKeyDown. */
   private static boolean isPhysicalKeyDown(KeyBinding keyBinding) {
      return Keys.physical(keyBinding);
   }

   /** chat-v4 MovementInputHelper.setKeyPressed, 1.16.5+ branch. */
   private static void setKeyPressed(KeyBinding keyBinding, boolean pressed) {
      KeyBinding.setKeyPressed(boundKey(keyBinding), pressed);
      ((SimonKeyBindingAccessor)keyBinding).simon$setTimesPressed(1);
      if (pressed) {
         KeyBinding.onKeyPressed(boundKey(keyBinding));
      }
   }

   /** chat-v4 MovementInputHelper.synchronizeKeyState (V() = pressTime). */
   private static void synchronizeKeyState(KeyBinding keyBinding, boolean pressed) {
      if (pressed) {
         if (!isKeyDown(keyBinding)) {
            setKeyPressed(keyBinding, true);
         }
      } else if (isKeyDown(keyBinding) || ((SimonKeyBindingAccessor)keyBinding).simon$getTimesPressed() > 0) {
         setKeyPressed(keyBinding, false);
      }
   }

   /** chat-v4 MovementInputHelper.isPhysicalMovementInputActive. */
   private static boolean isPhysicalMovementInputActive() {
      GameOptions settings = mc.options;
      return isPhysicalKeyDown(settings.rightKey) || isPhysicalKeyDown(settings.leftKey) || isPhysicalKeyDown(settings.forwardKey) || isPhysicalKeyDown(settings.backKey);
   }

   /** chat-v4 RotationUtil.x(): any movement key binding down. */
   private static boolean isMovementKeyDown() {
      GameOptions gameSettings = mc.options;
      return isKeyDown(gameSettings.rightKey) || isKeyDown(gameSettings.leftKey) || isKeyDown(gameSettings.forwardKey) || isKeyDown(gameSettings.backKey);
   }

   public float adjustMovementYawFromBindings(float yaw, boolean useCurrentKeyState) {
      GameOptions settings = mc.options;
      KeyBinding forwardKey = settings.forwardKey;
      KeyBinding leftKey = settings.leftKey;
      KeyBinding rightKey = settings.rightKey;
      KeyBinding backKey = settings.backKey;
      boolean forward = useCurrentKeyState ? isKeyDown(forwardKey) : isPhysicalKeyDown(forwardKey);
      boolean left = useCurrentKeyState ? isKeyDown(leftKey) : isPhysicalKeyDown(leftKey);
      boolean right = useCurrentKeyState ? isKeyDown(rightKey) : isPhysicalKeyDown(rightKey);
      boolean back = useCurrentKeyState ? isKeyDown(backKey) : isPhysicalKeyDown(backKey);
      return this.adjustMovementYaw(yaw, forward, left, right, back);
   }

   private void updateBodyYaw(float targetYaw, float horizontalSpeed) {
      float targetDelta = MathUtil.wrapAngleTo180(targetYaw - this.renderBodyYaw);
      this.renderBodyYaw += targetDelta * 0.3F;
      float headDelta = MathUtil.wrapAngleTo180(this.motionYaw - this.renderBodyYaw);
      boolean flipped = headDelta < -90.0F || headDelta >= 90.0F;
      if (headDelta < -75.0F) {
         headDelta = -75.0F;
      }

      if (headDelta >= 75.0F) {
         headDelta = 75.0F;
      }

      this.renderBodyYaw = this.motionYaw - headDelta;
      if (headDelta * headDelta > 2500.0F) {
         this.renderBodyYaw += headDelta * 0.2F;
      }

      if (flipped) {
         horizontalSpeed *= -1.0F;
      }
   }

   private void updateBodyYaw(float targetYaw) {
      this.updateBodyYaw(targetYaw, 0.0F);
   }

   /** chat-v4 onPostLocalPlayerTick (LOWEST). */
   public void onPostLocalPlayerTick(ClientPlayerEntity player) {
      if (this.playerYawRestorePending) {
         player.setYaw(this.savedPlayerYaw);
         player.setHeadYaw(this.savedPlayerYaw);
         player.renderYaw = (float)(this.savedRenderYawOffset + (this.savedPlayerYaw - this.savedRenderYawOffset) * 0.5);
         this.playerYawRestorePending = false;
      }

      if (this.movementKeysRemapped) {
         this.restoreMovementKeyStates();
         this.movementKeysRemapped = false;
      }

      if (this.renderRotationActive) {
         this.updatePlayerBodyYaw(player);
      }
   }

   public void releaseActiveController() {
      this.releaseController(this.activeController);
   }

   public static float getViewYaw(ClientPlayerEntity player) {
      return player.getYaw();
   }

   /**
    * Shows the silent rotation on your player. While a silent aim turns, that is where it is in this very frame; one
    * position per tick with straight lines between them made a fast turn look jerky. Only what you see, not what is sent.
    */
   private void applyRenderRotation(ClientPlayerEntity player) {
      boolean live = this.hasAdaptiveController();
      float liveYaw = 0.0F;
      float livePitch = 0.0F;
      if (live) {
         AdaptiveRotationController controller = (AdaptiveRotationController)this.activeController;
         liveYaw = controller.getRenderedYaw();
         livePitch = MathUtil.clamp(controller.getRenderedPitch(), -90.0F, 90.0F);
         if (!this.renderRotationActive && (liveYaw != player.getYaw() || livePitch != player.getPitch())) {
            // The turn began after the last movement packet.
            this.renderBodyYaw = player.bodyYaw;
            this.previousRenderBodyYaw = player.lastBodyYaw;
            this.renderRotationActive = true;
         }
      }

      if (this.renderRotationActive) {
         this.savedPlayerYaw = player.getYaw();
         this.savedPreviousYaw = player.lastYaw;
         this.savedPlayerPitch = player.getPitch();
         this.savedPreviousPitch = player.lastPitch;
         player.setHeadYaw(live ? liveYaw : this.motionYaw);
         player.lastHeadYaw = live ? liveYaw : this.previousMotionYaw;
         player.bodyYaw = this.renderBodyYaw;
         player.lastBodyYaw = this.previousRenderBodyYaw;
         player.setPitch(live ? livePitch : this.motionPitch);
         player.lastPitch = live ? livePitch : this.previousMotionPitch;
      }
   }

   private void resetControllerUpdateState() {
      this.controllerUpdateAccumulator = 0.0;
      this.controllerUpdatesThisTick = 0;
      this.controllerUpdateTimer = System.nanoTime();
   }

   public MouseRotationController getActiveController() {
      return this.activeController;
   }

   private void applyManagedRotation(boolean apply) {
      Entity player = mc.getCameraEntity();
      if (player == null) {
         return;
      }

      if (apply) {
         this.temporarilySavedYaw = player.getYaw();
         this.temporarilySavedPitch = player.getPitch();
         player.setYaw(this.managedYaw);
         player.setHeadYaw(this.managedYaw);
         player.setPitch(this.managedPitch);
      } else {
         player.setYaw(this.temporarilySavedYaw);
         player.setHeadYaw(this.temporarilySavedYaw);
         player.setPitch(this.temporarilySavedPitch);
      }
   }

   public void releaseController(MouseRotationController controller) {
      if (this.activeController != null && this.activeController.equals(controller)) {
         if (this.activeController instanceof AdaptiveRotationController && ((AdaptiveRotationController)this.activeController).isSilent()) {
            AdaptiveRotationController adaptiveController = (AdaptiveRotationController)this.activeController;
            adaptiveController.setRelativeMode(true);
         } else {
            this.activeController.setRetainAfterCompletion(false);
            this.activeController.setComplete(true);
         }
      }
   }

   public float getManagedYaw() {
      return this.hasAdaptiveController() ? this.managedYaw : mc.getCameraEntity().getYaw();
   }

   /**
    * chat-v4 onPacketSend (LOWEST), 1.21.4+: ServerboundUseItemPacket carries the managed rotation. The packet's fields
    * are final in 1.21.11, so a copy with the managed yaw/pitch replaces it.
    */
   public Packet<?> onPacketSend(Packet<?> packet) {
      if (this.hasAdaptiveController() && packet instanceof PlayerInteractItemC2SPacket useItem) {
         return new PlayerInteractItemC2SPacket(useItem.getHand(), useItem.getSequence(), this.managedYaw, this.managedPitch);
      }

      return packet;
   }

   public boolean hasAdaptiveController() {
      return this.activeController instanceof AdaptiveRotationController && ((AdaptiveRotationController)this.activeController).isSilent();
   }

   /** chat-v4 onMouseOverUpdateHighest (HIGHEST) then onMouseOverUpdate (LOW). */
   public void onMouseOverUpdate() {
      if (this.hasAdaptiveController()) {
         this.applyManagedMouseOver();
      }

      if (this.rayTraceRefreshPending) {
         if (mc.player != null) {
            this.refreshReachRayTraces();
            this.rayTraceRefreshPending = false;
         }
      }
   }

   private void advanceControllerUpdates(double updateCount, ClientPlayerEntity player, Screen screen) {
      this.controllerUpdateAccumulator += updateCount;
      int wholeUpdates = (int)Math.round(this.controllerUpdateAccumulator);

      for (int updateIndex = 0; updateIndex < wholeUpdates; updateIndex++) {
         try {
            this.activeController.update(player, screen);
            this.activeController.applyPendingMovement(screen);
         } catch (Exception var8) {
         }

         this.controllerUpdatesThisTick++;
      }

      this.controllerUpdateAccumulator -= wholeUpdates;
   }

   /** chat-v4 onPreEntityRendererMouseUpdate (LOWEST). */
   public void onPreEntityRendererMouseUpdate() {
      if (this.controllerHooksPending && this.activeController != null && mc.player != null) {
         this.activeController.onPreMouseUpdate(mc.player);
      }
   }

   public void suppressForwardMovement() {
      this.forwardMovementOverride = MouseButtonActionState.RELEASE;
   }

   private void restoreRenderRotation(ClientPlayerEntity player) {
      if (this.renderRotationActive) {
         player.setYaw(this.savedPlayerYaw);
         player.lastYaw = this.savedPreviousYaw;
         player.setPitch(this.savedPlayerPitch);
         player.lastPitch = this.savedPreviousPitch;
      }
   }

   /**
    * chat-v4 onMotionUpdate (EventPreMotion, HIGHEST). Returns the rotation to send; previousMotion is the rotation
    * last reported to the server (EntityPlayerSP lastReportedYaw/Pitch).
    */
   public float[] onMotionUpdate(ClientPlayerEntity player, float yaw, float pitch) {
      if (this.hasAdaptiveController()) {
         yaw = this.managedYaw;
         pitch = this.managedPitch;
      }

      return new float[]{yaw, pitch};
   }

   /** Records the rotation that really goes out, whichever module set it, for the third-person view of the silent aim. */
   public void onMotionSent(ClientPlayerEntity player, float yaw, float pitch) {
      SimonClientPlayerAccessor reported = (SimonClientPlayerAccessor)player;
      this.previousMotionYaw = reported.simon$getLastYawClient();
      this.previousMotionPitch = reported.simon$getLastPitchClient();
      this.motionYaw = yaw;
      this.motionPitch = pitch;
      // In a vehicle the camera follows the head, so turning the shown head would turn the view.
      boolean rotationChanged = (this.motionYaw != player.getYaw() || this.motionPitch != player.getPitch())
         && (this.hasAdaptiveController() || !player.hasVehicle());
      if (!this.renderRotationActive && rotationChanged) {
         this.renderBodyYaw = player.bodyYaw;
         this.previousRenderBodyYaw = player.lastBodyYaw;
      }

      this.renderRotationActive = rotationChanged;
   }

   /** chat-v4: EntityPlayerSP lastReportedPitch while silent, else the camera entity's previous pitch. */
   public float getPreviousManagedPitch() {
      return this.hasAdaptiveController() ? ((SimonClientPlayerAccessor)mc.player).simon$getLastPitchClient() : mc.getCameraEntity().lastPitch;
   }

   public boolean isControllerUpdating() {
      return this.activeController != null && !this.activeController.isComplete();
   }

   private void refreshReachRayTraces() {
      double reachDistance = REACH_DISTANCE;
      double hitBoxExpansion = HIT_BOX_EXPANSION;
      boolean extendedReach = reachDistance > 3.0;
      this.extendedReachRayTrace = this.rayTraceUsingManagedRotation(reachDistance, (float)hitBoxExpansion, extendedReach);
      this.normalReachRayTrace = this.rayTraceUsingManagedRotation(3.0, 0.0F, false);
   }

   /** chat-v4 onRightClickMouse (HIGHEST). */
   public void onRightClickMouse() {
      if (this.hasAdaptiveController()) {
         this.applyManagedMouseOver();
      }
   }

   public RotationManager() {
      this.forwardMovementOverride = MouseButtonActionState.NONE;
      this.extendedReachRayTrace = EMPTY_RAY_TRACE;
      this.normalReachRayTrace = EMPTY_RAY_TRACE;
   }

   /** chat-v4 onThreadBoundPreTick (HIGHEST). */
   public void onThreadBoundPreTick() {
      if (this.hasAdaptiveController()) {
         this.applyManagedRotation(true);
      }
   }

   /** chat-v4 onPreRenderWorldPass (LOWEST), 3rd person aim view only. */
   public void onPreRenderWorldPass(ClientPlayerEntity player) {
      if (THIRD_PERSON_AIM_VIEW) {
         this.applyRenderRotation(player);
      }
   }

   private void updatePlayerBodyYaw(ClientPlayerEntity player) {
      this.previousRenderBodyYaw = this.renderBodyYaw;
      double deltaX = player.getX() - player.lastX;
      double deltaZ = player.getZ() - player.lastZ;
      float horizontalDistanceSquared = (float)(deltaX * deltaX + deltaZ * deltaZ);
      float targetBodyYaw = this.renderBodyYaw;
      float horizontalSpeed = 0.0F;
      if (horizontalDistanceSquared > 0.0025000002F) {
         horizontalSpeed = (float)Math.sqrt(horizontalDistanceSquared) * 3.0F;
         targetBodyYaw = (float)Math.atan2(deltaZ, deltaX) * 180.0F / (float)Math.PI - 90.0F;
      }

      if (player.handSwingTicks > 0) {
         targetBodyYaw = this.motionYaw;
      }

      this.updateBodyYaw(targetBodyYaw, horizontalSpeed);

      while (this.renderBodyYaw - this.previousRenderBodyYaw < -180.0F) {
         this.previousRenderBodyYaw -= 360.0F;
      }

      while (this.renderBodyYaw - this.previousRenderBodyYaw >= 180.0F) {
         this.previousRenderBodyYaw += 360.0F;
      }
   }

   /** chat-v4 onPostRenderTick. */
   public void onPostRenderTick() {
      if (this.controllerHooksPending) {
         if (this.activeController != null && mc.player != null) {
            try {
               this.activeController.onPostRenderTick(mc.player);
            } catch (NullPointerException var3) {
            }
         }

         this.controllerHooksPending = false;
      }
   }

   /** chat-v4 onPostRenderWorldPass (LOWEST), 3rd person aim view only. */
   public void onPostRenderWorldPass(ClientPlayerEntity player) {
      if (THIRD_PERSON_AIM_VIEW) {
         this.restoreRenderRotation(player);
      }
   }

   /** chat-v4 onSendClickBlockToController (HIGHEST). */
   public void onSendClickBlockToController() {
      if (this.hasAdaptiveController()) {
         this.applyManagedMouseOver();
      }
   }

   public float getMouseSensitivity() {
      return this.mouseSensitivity;
   }

   public float getSensitivityTimeScale() {
      float sensitivityBase = INSTANCE.getMouseSensitivity() * 0.6F + 0.2F;
      float currentScale = sensitivityBase * sensitivityBase * sensitivityBase * 8.0F;
      float referenceBase = 0.5F;
      float referenceScale = referenceBase * referenceBase * referenceBase * 8.0F;
      return referenceScale / currentScale;
   }

   public float adjustMovementYaw(float yaw, boolean forward, boolean left, boolean right, boolean back) {
      float adjustedYaw = yaw;
      if (forward && left) {
         adjustedYaw = yaw + 45.0F;
      } else if (back && left) {
         adjustedYaw = yaw + 135.0F;
      } else if (left) {
         adjustedYaw = yaw + 90.0F;
      } else if (forward && right) {
         adjustedYaw = yaw - 45.0F;
      } else if (back && right) {
         adjustedYaw = yaw - 135.0F;
      } else if (right) {
         adjustedYaw = yaw - 90.0F;
      } else if (back) {
         adjustedYaw = yaw + 180.0F;
      }

      return adjustedYaw;
   }

   /**
    * chat-v4 applyManagedMouseOver: once per tick the mouse-over is computed with the managed rotation and cached;
    * every call puts the cached result into objectMouseOver (Yarn crosshairTarget).
    */
   private void applyManagedMouseOver() {
      if (this.cachedMouseOverRayTrace == null) {
         Entity player = mc.getCameraEntity();
         if (player == null) {
            return;
         }

         float savedYaw = player.getYaw();
         float savedRenderYaw = player.getHeadYaw();
         float savedPitch = player.getPitch();
         player.setYaw(this.managedYaw);
         player.setHeadYaw(this.managedYaw);
         player.setPitch(this.managedPitch);
         double reachDistance = 3.0;
         double hitBoxExpansion = 0.0;
         updateMouseOver((float)reachDistance, (float)hitBoxExpansion);
         this.cachedMouseOverRayTrace = mc.crosshairTarget;
         player.setYaw(savedYaw);
         player.setHeadYaw(savedRenderYaw);
         player.setPitch(savedPitch);
      }

      mc.crosshairTarget = this.cachedMouseOverRayTrace;
   }

   /** chat-v4 MouseOverRayTraceUpdater.s -> p (1.20.6+): vanilla getMouseOver with a configurable reach / expansion. */
   private static void updateMouseOver(float f, float f2) {
      float f3 = 1.0F;
      Entity entityLivingBase = mc.getCameraEntity();
      if (entityLivingBase != null && mc.player != null) {
         mc.targetedEntity = null;
         double d = mc.player.getBlockInteractionRange();
         mc.crosshairTarget = entityLivingBase.raycast(d, f3, false);
         Vec3d vec3 = entityLivingBase.getCameraPosVec(f3);
         boolean bl = false;
         if (d > 3.0) {
            bl = true;
         }

         double d2 = f;
         d = f;
         d2 *= d2;
         if (mc.crosshairTarget != null) {
            double d3 = mc.player.getBlockInteractionRange() + (f - 3.0);
            // chat-v4 Vec3.A is already the squared distance, and it is squared again here
            d2 = entityLivingBase.raycast(d3, 1.0F, false).getPos().squaredDistanceTo(vec3);
            d2 *= d2;
         }

         Vec3d vec32 = entityLivingBase.getRotationVec(1.0F);
         Vec3d vec33 = vec3.add(vec32.x * d, vec32.y * d, vec32.z * d);
         double d4 = 1.0;
         EntityHitResult entityRayTraceResult = rayTraceEntities(
            entityLivingBase, vec3, vec33, entityLivingBase.getBoundingBox().stretch(vec32.multiply(d)).expand(d4, d4, d4), d2, f2, null
         );
         if (entityRayTraceResult != null) {
            Entity entity2 = entityRayTraceResult.getEntity();
            Vec3d vec34 = entityRayTraceResult.getPos();
            double d5 = vec3.squaredDistanceTo(vec34);
            if (bl && d5 > f * f) {
               mc.crosshairTarget = BlockHitResult.createMissed(vec34, Direction.getFacing(vec32.x, vec32.y, vec32.z), BlockPos.ofFloored(vec34));
            } else if (d5 < d2 || mc.crosshairTarget == null) {
               mc.crosshairTarget = entityRayTraceResult;
               if (entity2 instanceof LivingEntity || entity2 instanceof ItemFrameEntity) {
                  mc.targetedEntity = entity2;
               }
            }
         }
      }
   }

   /**
    * chat-v4 MouseOverRayTraceUpdater.o: closest entity whose box (grown by its pick radius + f2) the segment crosses;
    * vanilla ProjectileUtil.raycast with the extra expansion.
    */
   @Nullable
   private static EntityHitResult rayTraceEntities(Entity entity, Vec3d vec3, Vec3d vec32, net.minecraft.util.math.Box box, double d, double d2, @Nullable Predicate<Entity> predicate) {
      double d3 = d;
      Entity entity2 = null;
      Vec3d vec33 = null;

      for (Entity entity3 : entity.getEntityWorld().getOtherEntities(entity, box)) {
         if (!entity3.isSpectator() && entity3.canHit() && (predicate == null || predicate.test(entity3))) {
            net.minecraft.util.math.Box axisAlignedBB2 = entity3.getBoundingBox().expand(entity3.getTargetingMargin() + d2);
            java.util.Optional<Vec3d> optional = axisAlignedBB2.raycast(vec3, vec32);
            if (axisAlignedBB2.contains(vec3)) {
               entity2 = entity3;
               vec33 = optional.orElse(vec3);
               d3 = 0.0;
            } else {
               Vec3d vec34;
               double d4;
               if (optional.isPresent() && ((d4 = vec3.squaredDistanceTo(vec34 = optional.get())) < d3 || d3 == 0.0)) {
                  if (entity3.getRootVehicle() == entity.getRootVehicle()) {
                     if (d3 == 0.0) {
                        entity2 = entity3;
                        vec33 = vec34;
                     }
                  } else {
                     entity2 = entity3;
                     vec33 = vec34;
                     d3 = d4;
                  }
               }
            }
         }
      }

      return entity2 == null ? null : new EntityHitResult(entity2, vec33);
   }

   /** chat-v4 onPacketReceive (LOWEST). */
   public void onPacketReceive(Packet<?> packet) {
      if (this.hasAdaptiveController()) {
         ClientPlayerEntity player = mc.player;
         if (player != null) {
            AdaptiveRotationController controller = (AdaptiveRotationController)this.activeController;
            if (packet instanceof PlayerPositionLookS2CPacket positionLookPacket) {
               if (controller.isRelativeMode()) {
                  controller.setComplete(true);
               } else {
                  float packetYaw = positionLookPacket.change().yaw();
                  float packetPitch = positionLookPacket.change().pitch();
                  // chat-v4 ForgeVersion.MC_1_7_10.Y() (version > 1.7.10): true on 1.21.11. Relative flag bit 3 (Y_ROT)
                  // adjusts the pitch and bit 4 (X_ROT) the yaw, exactly as chat-v4 does.
                  for (PositionFlag relativeFlag : positionLookPacket.relatives()) {
                     if (relativeFlag.ordinal() == 3) {
                        player.setPitch(this.managedPitch);
                        this.managedPitch += packetPitch;
                     }

                     if (relativeFlag.ordinal() == 4) {
                        player.setYaw(this.managedYaw);
                        this.managedYaw += packetYaw;
                     }
                  }
               }
            }
         }
      }
   }

   public HitResult getNormalReachRayTrace() {
      return this.normalReachRayTrace;
   }

   /** chat-v4 onThreadBoundPostTick (HIGHEST). */
   public void onThreadBoundPostTick() {
      if (this.hasAdaptiveController()) {
         this.applyManagedRotation(false);
      }
   }

   // TEMP diagnostic: movement correction state every 10 remapped ticks. Remove after debugging.
   private int debugMovementTicks;

   private void debugMovement(ClientPlayerEntity player, float movementYaw, float appliedYaw, boolean forward, boolean back, boolean left, boolean right, boolean mismatch) {
      if (++this.debugMovementTicks % 10 != 0) {
         return;
      }

      GameOptions settings = mc.options;
      org.slf4j.LoggerFactory.getLogger("SimonDebug").info("[MoveFixDebug] controller=" + this.activeController.getClass().getSimpleName()
         + " physical=" + (isPhysicalKeyDown(settings.forwardKey) ? "W" : "") + (isPhysicalKeyDown(settings.leftKey) ? "A" : "")
         + (isPhysicalKeyDown(settings.backKey) ? "S" : "") + (isPhysicalKeyDown(settings.rightKey) ? "D" : "")
         + " pressed=" + (forward ? "W" : "") + (left ? "A" : "") + (back ? "S" : "") + (right ? "D" : "")
         + " mismatch=" + mismatch
         + " savedYaw=" + this.savedPlayerYaw
         + " movementYaw=" + movementYaw
         + " appliedYaw=" + appliedYaw
         + " managed=" + this.managedYaw + "/" + this.managedPitch
         + " sprinting=" + player.isSprinting()
         + " onGround=" + player.isOnGround()
         + " velocity=" + player.getVelocity());
   }

   /** chat-v4 onPreLocalPlayerTick (HIGHEST): movement correction. */
   public void onPreLocalPlayerTick(ClientPlayerEntity player) {
      if (mc.player == null) {
         this.movementKeysRemapped = false;
      } else {
         String movementMode = MOVEMENT_CORRECTION;
         if (!movementMode.equals("None") && this.isMovementCorrectionMode(movementMode)) {
            GameOptions settings = mc.options;
            boolean keyStateMismatch = this.hasMovementKeyStateMismatch(settings);
            if (!this.hasAdaptiveController()) {
               if (this.movementKeysRemapped) {
                  if (!keyStateMismatch) {
                     this.restoreMovementKeyStates();
                  }

                  this.movementKeysRemapped = false;
               }
            } else {
               boolean movementActive = keyStateMismatch ? isMovementKeyDown() : isPhysicalMovementInputActive();
               boolean shouldRemapMovement = !this.isRotationBlockedByScreen() && movementActive;
               AdaptiveRotationController controller = (AdaptiveRotationController)this.activeController;
               this.savedPlayerYaw = player.getYaw();
               this.savedRenderYawOffset = player.renderYaw;
               float referenceYaw = controller.getReferenceYaw();
               float movementYaw = this.adjustMovementYawFromBindings(referenceYaw, keyStateMismatch);
               float appliedPlayerYaw = movementMode.equals("Slow") ? movementYaw + 180.0F : this.managedYaw;
               player.setYaw(appliedPlayerYaw);
               player.setHeadYaw(appliedPlayerYaw);
               this.playerYawRestorePending = true;
               if (shouldRemapMovement) {
                  float relativeMovementYaw = MathUtil.wrapAngleTo180(MathUtil.wrapAngleTo180(appliedPlayerYaw) - movementYaw);
                  float relativeMovementRadians = relativeMovementYaw * (float)(Math.PI / 180.0);
                  float forwardProjection = (float)Math.cos(relativeMovementRadians);
                  float leftProjection = (float)(-Math.sin(relativeMovementRadians));
                  // chat-v4 PlayerMovementTaskManager has no KOTH counterpart (no active task)
                  double movementThreshold = 0.4F;
                  boolean pressForward = forwardProjection >= movementThreshold;
                  boolean pressLeft = leftProjection >= movementThreshold;
                  boolean pressRight = leftProjection <= -movementThreshold;
                  boolean pressBack = forwardProjection <= -movementThreshold;
                  if (this.forwardMovementOverride == MouseButtonActionState.PRESS) {
                     pressForward = true;
                     pressBack = false;
                  } else if (this.forwardMovementOverride == MouseButtonActionState.RELEASE) {
                     pressForward = false;
                     pressBack = false;
                  }

                  this.savedForwardKeyState = isKeyDown(settings.forwardKey);
                  this.savedLeftKeyState = isKeyDown(settings.leftKey);
                  this.savedRightKeyState = isKeyDown(settings.rightKey);
                  this.savedBackKeyState = isKeyDown(settings.backKey);
                  settings.forwardKey.setPressed(pressForward);
                  settings.leftKey.setPressed(pressLeft);
                  settings.rightKey.setPressed(pressRight);
                  settings.backKey.setPressed(pressBack);
                  this.movementKeysRemapped = true;
                  this.debugMovement(player, movementYaw, appliedPlayerYaw, pressForward, pressBack, pressLeft, pressRight, keyStateMismatch);
               } else if (this.movementKeysRemapped) {
                  if (!keyStateMismatch) {
                     this.restoreMovementKeyStates();
                  }

                  this.movementKeysRemapped = false;
               }
            }
         }
      }
   }

   private boolean isMovementCorrectionMode(String mode) {
      return mode.equals("Proper") || mode.equals("Slow");
   }

   private boolean hasMovementKeyStateMismatch(GameOptions settings) {
      KeyBinding[] movementKeys = new KeyBinding[]{settings.forwardKey, settings.leftKey, settings.rightKey, settings.backKey};

      for (KeyBinding key : movementKeys) {
         if (isPhysicalKeyDown(key) != isKeyDown(key)) {
            return true;
         }
      }

      return false;
   }

   public HitResult rayTraceUsingManagedRotation(double distance, float hitBoxExpansion, boolean extendedReach) {
      return this.rayTraceUsingManagedRotation(distance, hitBoxExpansion, extendedReach, null);
   }

   /** chat-v4 onRenderPlayerPre (LOWEST), 3rd person aim view only. */
   public void onRenderPlayerPre(ClientPlayerEntity player) {
      if (THIRD_PERSON_AIM_VIEW) {
         this.applyRenderRotation(player);
      }
   }

   private boolean isEarlyTickController() {
      return this.hasAdaptiveController() && ((AdaptiveRotationController)this.activeController).blocksWhenScreenOpen();
   }

   private void advanceAdaptiveController(ClientPlayerEntity player, Screen screen) {
      double targetUpdates = Math.round(50.0F * this.getSensitivityTimeScale());
      double remainingUpdates = Math.max(targetUpdates - this.controllerUpdatesThisTick, 0.0);
      this.advanceControllerUpdates(remainingUpdates, player, screen);
      this.controllerUpdatesThisTick = 0;
      if (this.hasAdaptiveController()) {
         AdaptiveRotationController controller = (AdaptiveRotationController)this.activeController;
         this.managedYaw = controller.getRenderedYaw();
         this.managedPitch = MathUtil.clamp(controller.getRenderedPitch(), -90.0F, 90.0F);
         this.motionYaw = this.managedYaw;
         this.motionPitch = this.managedPitch;
         this.applyManagedMouseOver();
      }

      this.refreshReachRayTraces();
   }

   /** How much of this tick's turning is still to come, from 1 (all of it) to nearly 0. */
   public double tickFractionLeft() {
      double total = Math.max(1.0, Math.round(50.0F * this.getSensitivityTimeScale()));
      return Math.max(1.0, total - this.controllerUpdatesThisTick) / total;
   }

   /** chat-v4 onTickHighest (EventPreTick, HIGHEST). */
   public void onTickHighest() {
      ClientPlayerEntity player = mc.player;
      if (this.activeController != null && player != null && this.isEarlyTickController()) {
         this.advanceAdaptiveController(player, mc.currentScreen);
      }
   }

   /** chat-v4 onTick (EventPreTick, LOWEST). */
   public void onTick() {
      ClientPlayerEntity player = mc.player;
      Screen screen = mc.currentScreen;
      this.mouseSensitivity = (float)(double)mc.options.getMouseSensitivity().getValue();
      this.rayTraceRefreshPending = true;
      this.cachedMouseOverRayTrace = EMPTY_RAY_TRACE;
      if (player != null) {
         this.refreshReachRayTraces();
      }

      if (this.activeController != null && player != null && !player.isRemoved()) {
         if (this.activeController.isComplete() && !this.activeController.shouldRetainAfterCompletion()) {
            this.activeController = null;
         }

         if (this.activeController == null) {
            this.resetControllerUpdateState();
         } else {
            this.controllerUpdateTimer = System.nanoTime();
            if (!this.isEarlyTickController()) {
               this.advanceAdaptiveController(player, screen);
            }
         }
      } else {
         this.activeController = null;
         this.resetControllerUpdateState();
      }
   }

   public static float getViewPitch(ClientPlayerEntity player) {
      return player.getPitch();
   }

   /** chat-v4: a screen blocks the rotation unless InvWalk handles it (KOTH has no chat-v4 InvWalk). */
   private boolean isRotationBlockedByScreen() {
      return mc.currentScreen != null;
   }

   public float getManagedPitch() {
      return this.hasAdaptiveController() ? this.managedPitch : mc.getCameraEntity().getPitch();
   }

   /** chat-v4 onPreRenderTick. Modern Timer.getTimerSpeed() = 50 / msPerTick = 1. */
   public void onPreRenderTick() {
      ClientPlayerEntity player = mc.player;
      if (this.activeController != null && player != null) {
         if (this.activeController.isComplete() && !this.activeController.shouldRetainAfterCompletion()) {
            this.activeController = null;
         }

         if (this.activeController == null) {
            this.resetControllerUpdateState();
         } else {
            double timerSpeed = 1.0;
            long now = System.nanoTime();
            double elapsedGameMillis = (now - this.controllerUpdateTimer) / 1000000.0 * timerSpeed;
            this.controllerUpdateTimer = now;
            double scaledUpdates = elapsedGameMillis * this.getSensitivityTimeScale();
            this.advanceControllerUpdates(scaledUpdates, player, mc.currentScreen);
            this.controllerHooksPending = true;
            this.activeController.capturePlayerRotation(player);
         }
      } else {
         this.activeController = null;
         this.resetControllerUpdateState();
      }
   }

   public HitResult getExtendedReachRayTrace() {
      return this.extendedReachRayTrace;
   }

   public void setController(@NotNull MouseRotationController controller) {
      if (this.activeController != controller) {
         if (this.activeController instanceof AdaptiveRotationController && controller instanceof AdaptiveRotationController) {
            AdaptiveRotationController previousAdaptiveController = (AdaptiveRotationController)this.activeController;
            previousAdaptiveController.setRelativeMode(true);
            previousAdaptiveController.setComplete(true);
            AdaptiveRotationController nextAdaptiveController = (AdaptiveRotationController)controller;
            nextAdaptiveController.setRelativeMode(false);
            nextAdaptiveController.setCurrentYaw(previousAdaptiveController.getRenderedYaw());
            nextAdaptiveController.setCurrentPitch(previousAdaptiveController.getRenderedPitch());
         }

         if (this.activeController == null && controller instanceof AdaptiveRotationController) {
            AdaptiveRotationController adaptiveController = (AdaptiveRotationController)controller;
            this.managedYaw = adaptiveController.getRenderedYaw();
            this.managedPitch = adaptiveController.getRenderedPitch();
         }

         this.activeController = controller;
      }
   }

   public double getControllerUpdateAccumulator() {
      return this.controllerUpdateAccumulator;
   }

   private void restoreMovementKeyStates() {
      GameOptions settings = mc.options;
      synchronizeKeyState(settings.forwardKey, this.savedForwardKeyState);
      synchronizeKeyState(settings.leftKey, this.savedLeftKeyState);
      synchronizeKeyState(settings.rightKey, this.savedRightKeyState);
      synchronizeKeyState(settings.backKey, this.savedBackKeyState);
   }

   /** chat-v4 rayTraceUsingManagedRotation: RayTraceUtil.U with the camera entity turned to the managed rotation. */
   public HitResult rayTraceUsingManagedRotation(double distance, float hitBoxExpansion, boolean extendedReach, @Nullable Predicate<Entity> predicate) {
      HitResult result;
      Entity player = mc.getCameraEntity();
      if (player == null || mc.player == null) {
         return null;
      }

      if (!this.hasAdaptiveController()) {
         result = rayTraceM(player, (float)distance, hitBoxExpansion, predicate);
      } else {
         float savedYaw = player.getYaw();
         float savedRenderYaw = player.getHeadYaw();
         float savedPitch = player.getPitch();
         player.setYaw(this.managedYaw);
         player.setHeadYaw(this.managedYaw);
         player.setPitch(this.managedPitch);
         result = rayTraceM(player, (float)distance, hitBoxExpansion, predicate);
         player.setYaw(savedYaw);
         player.setHeadYaw(savedRenderYaw);
         player.setPitch(savedPitch);
      }

      return result;
   }

   /**
    * chat-v4 RayTraceUtil.m (1.20.6+ branch of U / y): block ray at max(block reach, f), entity ray over the same
    * segment; the entity wins only when closer than the block. Results past their range become a miss.
    */
   public static HitResult rayTraceM(Entity entityLivingBase, float f, float f2, @Nullable Predicate<Entity> predicate) {
      float f3 = 1.0F;
      double d = mc.player.getBlockInteractionRange();
      double d2 = f;
      double d3 = Math.max(d, d2);
      double d4 = d3 * d3;
      Vec3d vec33 = entityLivingBase.getCameraPosVec(f3);
      HitResult rayTraceResult = entityLivingBase.raycast(d3, f3, false);
      double d5 = rayTraceResult.getPos().squaredDistanceTo(vec33);
      if (rayTraceResult.getType() != HitResult.Type.MISS) {
         d4 = d5;
         d3 = Math.sqrt(d5);
      }

      Vec3d vec3 = entityLivingBase.getRotationVec(f3);
      EntityHitResult entityRayTraceResult = rayTraceEntities(
         entityLivingBase,
         vec33,
         vec33.add(vec3.x * d3, vec3.y * d3, vec3.z * d3),
         entityLivingBase.getBoundingBox().stretch(vec3.multiply(d3)).expand(1.0, 1.0, 1.0),
         d4,
         f2,
         predicate
      );
      return entityRayTraceResult != null && entityRayTraceResult.getPos().squaredDistanceTo(vec33) < d5
         ? rangeLimited(entityRayTraceResult, vec33, d2)
         : rangeLimited(rayTraceResult, vec33, d);
   }

   /** chat-v4 RayTraceUtil.U(result, eye, range): a hit at or past the range becomes a miss. */
   private static HitResult rangeLimited(HitResult rayTraceResult, Vec3d vec3, double d) {
      Vec3d vec32 = rayTraceResult.getPos();
      if (vec32.squaredDistanceTo(vec3) >= d * d) {
         Direction direction = Direction.getFacing(vec32.x - vec3.x, vec32.y - vec3.y, vec32.z - vec3.z);
         return BlockHitResult.createMissed(vec32, direction, BlockPos.ofFloored(vec32));
      } else {
         return rayTraceResult;
      }
   }

   /** chat-v4 onRenderPlayerPost (LOWEST), 3rd person aim view only. */
   public void onRenderPlayerPost(ClientPlayerEntity player) {
      if (THIRD_PERSON_AIM_VIEW) {
         this.restoreRenderRotation(player);
      }
   }

   public void setForwardMovementOverride(boolean pressed) {
      this.forwardMovementOverride = pressed ? MouseButtonActionState.PRESS : MouseButtonActionState.NONE;
   }

   /** chat-v4: EntityPlayerSP lastReportedYaw while silent, else the camera entity's previous yaw. */
   public float getPreviousManagedYaw() {
      return this.hasAdaptiveController() ? ((SimonClientPlayerAccessor)mc.player).simon$getLastYawClient() : mc.getCameraEntity().lastYaw;
   }

   public float getMotionYaw() {
      return this.motionYaw;
   }

   public float getMotionPitch() {
      return this.motionPitch;
   }

   public float getPreviousMotionYaw() {
      return this.previousMotionYaw;
   }

   public float getPreviousMotionPitch() {
      return this.previousMotionPitch;
   }

   /** KOTH world join / leave: chat-v4 drops a controller whose player is gone in onTick. */
   public void reset() {
      this.activeController = null;
      this.resetControllerUpdateState();
      this.extendedReachRayTrace = EMPTY_RAY_TRACE;
      this.normalReachRayTrace = EMPTY_RAY_TRACE;
      this.cachedMouseOverRayTrace = EMPTY_RAY_TRACE;
      this.movementKeysRemapped = false;
      this.playerYawRestorePending = false;
   }
}
