package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.config.NameRegistry;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.handlers.EntityPositionTracker;
import dev.koth.combatengine.client.handlers.LatencyTracker;
import dev.koth.combatengine.client.handlers.PositionSample;
import dev.koth.combatengine.client.handlers.VelocitySample;
import dev.koth.combatengine.client.handlers.rotation.AimTransition;
import dev.koth.combatengine.client.handlers.rotation.RotationManager;
import dev.koth.combatengine.client.handlers.rotation.RotationPriority;
import dev.koth.combatengine.client.handlers.rotation.RotationSettings;
import dev.koth.combatengine.client.handlers.rotation.RotationVisibility;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.MinecraftClientAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.targeting.CrosshairHits;
import dev.koth.combatengine.client.utils.targeting.TargetSelection;
import dev.koth.combatengine.client.utils.trajectory.MovingTargetLaunch;
import dev.koth.combatengine.client.utils.trajectory.MovingTargetTrajectorySearch;
import dev.koth.combatengine.client.utils.trajectory.TargetPath;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.ClientTickEndC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class PearlGrapple extends Module {
   private static final double EYE_OFFSET = 0.1;
   private static final float MAX_TARGET_DISTANCE = 48.0F;
   private static final double REQUIRED_HIT_FRACTION = 0.5;
   private static final double MANUAL_HIT_TOLERANCE = 0.15;
   private static final int AIM_WAIT_TICKS = 10;
   private static final double AIM_POINT_DISTANCE = 100.0;
   private static final float MIN_ROTATION_SPEED = 180.0F;
   private static final float MAX_ROTATION_SPEED = 1200.0F;
   private static final double TELEPORT_DISTANCE = 8.0;
   private static final int TELEPORT_SAMPLE_TICKS = 5;
   private static final double FAST_TARGET_SPEED = 0.8;
   private static final int WIND_CHARGE_WAIT_TICKS = 20;
   private static final float WIND_CHARGE_PITCH = 50.0F;
   private static final double VELOCITY_PACKET_THRESHOLD_SQUARED = 0.1;
   private static final double RISE_VELOCITY = 0.6;
   private static final int REQUIRED_RISE_SAMPLES = 3;
   private static final double HIGH_LATENCY_SPEED = 0.5;
   private static final int HIGH_LATENCY_MILLIS = 150;
   private static final double ORDINARY_MOVING_HIT_FRACTION = 0.5;
   private static final double PERTURBED_HIT_FRACTION = 0.25;
   private static final double PREDICTION_PERTURBATION_TICKS = 1.0;
   private static final double FAST_FALL_VELOCITY = -1.0;
   private static final double FALLING_HIT_FRACTION = 0.9;
   private static final CharSequence NO_PEARL = CatalogText.literal("No ender pearl in hotbar");
   private static final CharSequence PEARL_COOLDOWN = CatalogText.literal("Ender pearl is on cooldown");
   private static final CharSequence NO_TARGET = CatalogText.literal("No target in range");
   private static final CharSequence TARGET_LEFT_RANGE = CatalogText.literal("Target left range");
   private static final CharSequence BLOCKED_PATH = CatalogText.literal("Pearl path is blocked");
   private static final CharSequence NO_RELIABLE_SHOT = CatalogText.literal("No reliable shot");
   private static FloatSetting distance;
   private static IntSetting maxPredictTicks;
   private static BooleanSetting silentRotations;
   private PearlGrapplePhase phase;
   private PlayerEntity target;
   private int selectedAtPlayerTick;
   private int selectedAtTrackerTick;
   private boolean delayedForWindCharge;
   private int riseStartTrackerTick;
   private TargetPath targetPath;
   private MovingTargetTrajectorySearch.Result targetMotion;
   private MovingTargetLaunch bestLaunch;
   private int pathUpdatedPlayerTick;
   private Vec3d lastSentPosition;
   private Vec3d sentVelocity;
   private boolean sentOnGround;
   private boolean sentMovementThisTick;

   public PearlGrapple() {
      super(
         new ModuleInfo(
            CatalogText.literal("Pearl Grapple"), CatalogText.literal("Throws an ender pearl that hits the best player target"), ModuleCategory.UTILITY
         )
      );
   }

   @Override
   public boolean isFilteredFromDefaultList() {
      return true;
   }

   @Override
   public void postInitialize() {
      this.phase = PearlGrapplePhase.SELECT;
      this.riseStartTrackerTick = -1;
      this.pathUpdatedPlayerTick = -1;
      this.sentVelocity = Vec3d.ZERO;
      this.sentOnGround = true;
      maxPredictTicks.description(CatalogText.literal("How many ticks of pearl flight and target movement are simulated"));
   }

   @Override
   public void onEnable() {
      try {
         Class.forName(PearlCatch.class.getName(), true, PearlCatch.class.getClassLoader());
      } catch (ClassNotFoundException var12) {
         throw new IllegalStateException("Resolved class initialization failed", var12);
      }

      PearlGrapplePhase selected = PearlGrapplePhase.SELECT;

      try {
         Class.forName(PearlGrapplePhase.class.getName(), true, PearlGrapplePhase.class.getClassLoader());
      } catch (ClassNotFoundException var11) {
         throw new IllegalStateException("Resolved class initialization failed", var11);
      }

      this.phase = selected;
      initializePearlPlayerType();
      this.target = null;
      this.targetPath = null;
      this.targetMotion = null;
      this.bestLaunch = null;
      this.pathUpdatedPlayerTick = -1;
      initializePearlClientType();
      Vec3d position;
      if (client.player != null) {
         initializePearlClientType();
         position = client.player.getEntityPos();
      } else {
         position = null;
      }

      initializePearlVectorType();
      this.lastSentPosition = position;
      initializePearlClientType();
      Vec3d movement;
      if (client.player != null) {
         initializePearlClientType();
         Vec3d current = client.player.getEntityPos();
         initializePearlClientType();
         double previousX = client.player.lastX;
         initializePearlClientType();
         double previousY = client.player.lastY;
         initializePearlClientType();
         double previousZ = client.player.lastZ;
         movement = current.subtract(previousX, previousY, previousZ);
      } else {
         movement = Vec3d.ZERO;
      }

      initializePearlVectorType();
      this.sentVelocity = movement;
      initializePearlClientType();
      boolean onGround;
      if (client.player != null) {
         initializePearlClientType();
         onGround = client.player.isOnGround();
      } else {
         onGround = true;
      }

      this.sentOnGround = onGround;
      this.sentMovementThisTick = false;
      super.onEnable();
   }

   @Override
   public void onDisable() {
      DeferredActionQueue.finish(this, true);
      initializePearlRotationType();
      RotationManager rotations = this.rotations();
      initializePearlRotationType();
      rotations.cancel(this);
      initializePearlPlayerType();
      this.target = null;
      this.targetPath = null;
      this.targetMotion = null;
      this.bestLaunch = null;
      super.onDisable();
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (this.isOutsideWorld()) {
         this.setEnabled(false);
      } else if (MinecraftRenderState.getScreen() == null) {
         switch (this.phase) {
            case SELECT:
               this.select();
               break;
            case AIM:
               this.aim();
               break;
            case RESTORE:
               this.setEnabled(false);
         }
      }
   }

   private void select() {
      int slot = InventoryItems.findStackInHotbar(stack -> stack.isOf(Items.ENDER_PEARL));
      if (slot == -1) {
         this.fail(NO_PEARL);
      } else if (this.isPearlCoolingDown()) {
         this.fail(PEARL_COOLDOWN);
      } else {
         this.target = this.selectTarget();
         if (this.target == null) {
            this.fail(NO_TARGET);
         } else if (client.player.getInventory().getSelectedSlot() != slot && !DeferredActionQueue.ensureSelected(this, slot, -1, true)) {
            this.setEnabled(false);
         } else {
            this.selectedAtPlayerTick = client.player.age;
            this.selectedAtTrackerTick = EntityPositionTracker.currentTick();
            this.delayedForWindCharge = false;
            this.riseStartTrackerTick = -1;
            this.phase = PearlGrapplePhase.AIM;
         }
      }
   }

   private void aim() {
      int tick = client.player.age;
      if (!client.player.getMainHandStack().isOf(Items.ENDER_PEARL)) {
         this.fail(NO_PEARL);
      } else if (!this.isValidTarget(this.target)) {
         this.fail(TARGET_LEFT_RANGE);
      } else if (tick > this.selectedAtPlayerTick && this.pathUpdatedPlayerTick == tick) {
         if (tick - this.selectedAtPlayerTick < 20 && this.shouldWaitForWindCharge(this.target)) {
            this.delayedForWindCharge = true;
         } else {
            VelocitySample velocity = EntityPositionTracker.velocity(this.target);
            if (velocity == null || this.targetMotion == null || this.targetMotion.tick() >= velocity.tick()) {
               boolean receivedVelocity = velocity != null && velocity.tick() >= this.selectedAtTrackerTick;
               if (receivedVelocity || tick - this.selectedAtPlayerTick >= 30 || !this.awaitingRiseSamples()) {
                  boolean force = tick - this.selectedAtPlayerTick >= 10 + (this.delayedForWindCharge ? 20 : 0);
                  MovingTargetLaunch launch = this.acceptableLaunch(force);
                  if (launch != null) {
                     this.throwPearl(launch);
                  }

                  if (this.phase == PearlGrapplePhase.AIM && force) {
                     this.fail(
                        this.targetPath != null
                              && MovingTargetTrajectorySearch.findLaunch(this.targetPath.withoutObstructions()) != null
                              && this.bestLaunch == null
                           ? BLOCKED_PATH
                           : NO_RELIABLE_SHOT
                     );
                  }
               }
            }
         }
      }
   }

   private MovingTargetLaunch acceptableLaunch(boolean force) {
      if (this.bestLaunch != null && (this.targetMotion.reliable() || force)) {
         MovingTargetLaunch launch = this.bestLaunch;
         if (!silentRotations.getValue()) {
            float yaw = client.player.getYaw();
            float pitch = client.player.getPitch();
            double fraction = MovingTargetTrajectorySearch.hitFraction(this.targetPath, yaw, pitch);
            double required = force ? 0.0 : Math.min(0.5, this.bestLaunch.hitFraction() - 0.15);
            if (fraction <= 0.0 || fraction < required) {
               return null;
            }

            launch = new MovingTargetLaunch(yaw, pitch, fraction, this.bestLaunch.meanHitTick());
         }

         if (this.requiresRobustPrediction()) {
            return this.remainsReliableWhenPerturbed(launch) ? launch : null;
         } else {
            return !(launch.hitFraction() >= 0.5) && !force ? null : launch;
         }
      } else {
         return null;
      }
   }

   private boolean awaitingRiseSamples() {
      return this.riseStartTrackerTick < 0
         ? false
         : EntityPositionTracker.positions(this.target).stream().filter(sample -> sample.tick() >= this.riseStartTrackerTick).count() < 3L;
   }

   private boolean shouldWaitForWindCharge(PlayerEntity player) {
      VelocitySample velocity = EntityPositionTracker.velocity(player);
      if (velocity != null && velocity.tick() >= this.selectedAtTrackerTick && velocity.velocity().lengthSquared() > 0.1) {
         return false;
      } else if (this.targetMotion != null && this.targetMotion.velocity().y > 0.6) {
         if (this.riseStartTrackerTick < 0) {
            this.riseStartTrackerTick = EntityPositionTracker.currentTick();
         }

         return false;
      } else {
         boolean holdsWindCharge = player.getMainHandStack().isOf(Items.WIND_CHARGE) || player.getOffHandStack().isOf(Items.WIND_CHARGE);
         return holdsWindCharge && player.getPitch() >= 50.0F;
      }
   }

   private boolean requiresRobustPrediction() {
      double speed = LatencyTracker.milliseconds() > 150 ? 0.5 : 0.8;
      if (this.targetMotion.velocity().length() > speed) {
         return true;
      } else {
         Vec3d velocity = this.targetMotion.velocity();
         return this.sentVelocity.y < -1.0 && !this.sentOnGround && velocity.horizontalLength() > Math.abs(velocity.y);
      }
   }

   private boolean remainsReliableWhenPerturbed(MovingTargetLaunch launch) {
      boolean falling = this.sentVelocity.y < -1.0 && !this.sentOnGround;
      if (launch.hitFraction() < (falling ? 0.9 : 0.5)) {
         return false;
      } else {
         double age = predictionAge(this.targetMotion);
         int ticks = maxPredictTicks.getValue();

         for (double offset : new double[]{-1.0, 1.0}) {
            Box[] boxes = MovingTargetTrajectorySearch.predictBoxes(this.target, this.targetMotion, age + offset, ticks);
            TargetPath perturbed = this.targetPath.withTargetBoxes(boxes);
            if (MovingTargetTrajectorySearch.hitFraction(perturbed, launch.yaw(), launch.pitch()) < 0.25) {
               return false;
            }
         }

         return true;
      }
   }

   private void throwPearl(MovingTargetLaunch launch) {
      if (this.isPearlCoolingDown()) {
         this.fail(PEARL_COOLDOWN);
      } else if (!silentRotations.getValue()
         || !this.rotations().override(this, RotationPriority.HIGH, new Rotation(launch.yaw(), launch.pitch())).map(scope -> {
            scope.commit();
            return true;
         }).isEmpty()) {
         CrosshairHits.withItemUseHit(() -> ((MinecraftClientAccessor)client).invokeDoItemUse());
         this.rotations().cancel(this);
         this.phase = PearlGrapplePhase.RESTORE;
         if (!this.isPearlCoolingDown()) {
            this.setEnabled(false);
         }
      }
   }

   private void fail(CharSequence message) {
      NameRegistry.postNotification(this, message);
      this.setEnabled(false);
   }

   private boolean isPearlCoolingDown() {
      return client.player.getItemCooldownManager().isCoolingDown(new ItemStack(Items.ENDER_PEARL));
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (!this.isOutsideWorld() && !silentRotations.getValue() && this.phase == PearlGrapplePhase.AIM) {
         if (this.bestLaunch == null) {
            this.rotations().cancel(this);
         } else {
            Vec3d point = client.player.getEyePos().add(Vec3d.fromPolar(this.bestLaunch.pitch(), this.bestLaunch.yaw()).multiply(100.0));
            float yawDelta = Math.abs(MathHelper.wrapDegrees(this.bestLaunch.yaw() - client.player.getYaw()));
            float pitchDelta = Math.abs(this.bestLaunch.pitch() - client.player.getPitch());
            float speed = MathHelper.clamp(Math.max(yawDelta, pitchDelta) / 0.1F, 180.0F, 1200.0F);
            this.rotations().aim(this, RotationPriority.HIGH, point, RotationSettings.uniform(RotationVisibility.VISIBLE, AimTransition.NATURAL, speed));
         }
      }
   }

   @Subscribe
   private void onPacketSend(PacketSendEvent event) {
      if (client.player != null) {
         if (event.getPacket() instanceof PlayerMoveC2SPacket movement) {
            if (movement.changesPosition()) {
               Vec3d position = new Vec3d(movement.getX(0.0), movement.getY(0.0), movement.getZ(0.0));
               this.sentVelocity = this.lastSentPosition == null ? client.player.getVelocity() : position.subtract(this.lastSentPosition);
               this.lastSentPosition = position;
            } else {
               this.sentVelocity = Vec3d.ZERO;
            }

            this.sentOnGround = movement.isOnGround();
            this.sentMovementThisTick = true;
         } else if (event.getPacket() instanceof ClientTickEndC2SPacket) {
            if (!this.sentMovementThisTick) {
               this.sentVelocity = Vec3d.ZERO;
            }

            this.sentMovementThisTick = false;
            if (this.phase == PearlGrapplePhase.AIM && this.isValidTarget(this.target)) {
               this.targetMotion = estimateMotion(this.target);
               this.targetPath = this.buildTargetPath(this.target, this.targetMotion);
               this.bestLaunch = MovingTargetTrajectorySearch.findLaunch(this.targetPath);
               this.pathUpdatedPlayerTick = client.player.age;
            }
         } else if (event.getPacket() instanceof TeleportConfirmC2SPacket) {
            this.lastSentPosition = null;
            this.sentVelocity = Vec3d.ZERO;
         }
      }
   }

   private TargetPath buildTargetPath(PlayerEntity player, MovingTargetTrajectorySearch.Result motion) {
      Vec3d origin = this.lastSentPosition != null ? this.lastSentPosition : client.player.getEntityPos();
      Vec3d eye = origin.add(0.0, client.player.getStandingEyeHeight() - 0.1, 0.0);
      Vec3d inherited = new Vec3d(this.sentVelocity.x, this.sentOnGround ? 0.0 : this.sentVelocity.y, this.sentVelocity.z);
      int ticks = maxPredictTicks.getValue();
      double age = predictionAge(motion);
      Box[] boxes = MovingTargetTrajectorySearch.predictBoxes(player, motion, age, ticks);
      return new TargetPath(eye, inherited, boxes, this.blockers(player));
   }

   private static MovingTargetTrajectorySearch.Result estimateMotion(PlayerEntity player) {
      int tick = EntityPositionTracker.currentTick();
      VelocitySample velocity = EntityPositionTracker.velocity(player);
      List<PositionSample> history = EntityPositionTracker.positions(player);
      return MovingTargetTrajectorySearch.estimateMotion(player, history, velocity, tick);
   }

   private static double predictionAge(MovingTargetTrajectorySearch.Result motion) {
      return EntityPositionTracker.currentTick() + 1 - motion.tick() + LatencyTracker.milliseconds() / 50.0;
   }

   private List<Box> blockers(PlayerEntity player) {
      return client.world
         .getOtherEntities(
            client.player,
            client.player.getBoundingBox().expand(targetDistance()),
            entity -> entity != player && entity.canBeHitByProjectile() && !(entity instanceof ProjectileEntity)
         )
         .stream()
         .<Box>map(Entity::getBoundingBox)
         .toList();
   }

   private PlayerEntity selectTarget() {
      PlayerEntity best = null;
      double bestFraction = -1.0;
      double bestDistance = Double.MAX_VALUE;

      for (PlayerEntity player : client.world.getPlayers()) {
         if (this.isValidTarget(player)) {
            double playerDistance = client.player.distanceTo(player);
            MovingTargetTrajectorySearch.Result motion = estimateMotion(player);
            TargetPath path = this.buildTargetPath(player, motion);
            MovingTargetLaunch launch = MovingTargetTrajectorySearch.findLaunch(path);
            double fraction = launch == null ? 0.0 : launch.hitFraction();
            if (fraction > bestFraction || fraction == bestFraction && playerDistance < bestDistance) {
               best = player;
               bestFraction = fraction;
               bestDistance = playerDistance;
            }
         }
      }

      return best;
   }

   private boolean isValidTarget(PlayerEntity player) {
      return player != null
         && player != client.player
         && TargetSelection.isValidTarget(player)
         && client.player.distanceTo(player) <= targetDistance()
         && !player.hasVehicle()
         && !player.isUsingRiptide()
         && !recentlyTeleported(player);
   }

   private static boolean recentlyTeleported(PlayerEntity player) {
      List<PositionSample> history = EntityPositionTracker.positions(player);

      for (int i = 1; i < history.size(); i++) {
         if (EntityPositionTracker.currentTick() - history.get(i).tick() <= 5 && history.get(i).position().distanceTo(history.get(i - 1).position()) > 8.0) {
            return true;
         }
      }

      return false;
   }

   private static float targetDistance() {
      return Math.min(distance.getValue(), 48.0F);
   }

   private static void initializePearlPlayerType() {
      try {
         Class.forName(PlayerEntity.class.getName(), true, PlayerEntity.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializePearlClientType() {
      try {
         Class.forName(MinecraftClient.class.getName(), true, MinecraftClient.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializePearlVectorType() {
      try {
         Class.forName(Vec3d.class.getName(), true, Vec3d.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   private static void initializePearlRotationType() {
      try {
         Class.forName(RotationManager.class.getName(), true, RotationManager.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }
   }

   public static void appendBootstrapSettings(PearlGrapple Module) {
      CatalogSettings.append(Module, distance);
      CatalogSettings.append(Module, maxPredictTicks);
      CatalogSettings.append(Module, silentRotations);
   }

   public static void assignBootstrapSettings(
      PearlGrapple Module, IntSetting preparedMaxPredictTicks, FloatSetting preparedDistance, BooleanSetting preparedSilentRotations
   ) {
      maxPredictTicks = preparedMaxPredictTicks;
      distance = preparedDistance;
      silentRotations = preparedSilentRotations;
   }
}
