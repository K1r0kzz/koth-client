package dev.koth.combatengine.client.handlers.rotation;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.movement.MovementPacketEvent;
import dev.koth.combatengine.client.event.movement.RotationEvent;
import dev.koth.combatengine.client.handlers.ClientHandler;
import dev.koth.combatengine.client.handlers.MouseDelta;
import dev.koth.combatengine.client.handlers.MouseSensitivity;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.internals.SilentAim;
import dev.koth.combatengine.client.utils.Rotation;
import dev.koth.combatengine.client.utils.targeting.AimPointSettings;
import java.util.Optional;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class RotationManager extends ClientHandler {
   private static final float VISUAL_SMOOTHING = 0.55F;
   private static final float RETURN_TOLERANCE = 1.0F;
   private static final int OVERRIDE_VISUAL_TICKS = 3;
   private final MouseSensitivity sensitivity = new MouseSensitivity();
   private Rotation currentRotation = new Rotation(0.0F, 0.0F);
   private Rotation previousRotation = this.currentRotation;
   private RotationRequest activeRequest;
   private RotationScope activeScope;
   private Rotation savedRotation;
   private boolean savedSilentActive;
   private boolean scopeUsed;
   private boolean silentActive;
   private int updateTick;
   private int pendingMouseX;
   private int pendingMouseY;
   private float mouseRemainderX;
   private float mouseRemainderY;
   private float serverYaw;
   private float serverPitch;
   private float serverYawDelta;
   private float consumedYawDelta;
   private boolean serverRotationChanged;
   private boolean visualActive;
   private float visualYaw;
   private float visualPitch;
   private float previousVisualPitch;
   private Rotation heldVisualRotation;
   private int visualHoldTicks;
   private boolean snapVisuals;
   /** A silent turn that is shown as it is in every frame, instead of one position per tick with straight lines between. */
   private Rotation frameRotation;
   private boolean hasServerRotation;
   private Object trackedPlayer;
   private Object trackedWorld;

   public Optional<RotationRequest> request(Module owner, RotationPriority priority) {
      if (this.hasPlayerAndWorld() && this.activeScope == null) {
         this.synchronizeContext();
         if (this.activeRequest != null && this.activeRequest.isActive()) {
            if (this.activeRequest.owner() == owner) {
               return Optional.of(this.activeRequest);
            }

            if (!priority.higherThan(this.activeRequest.priority())) {
               return Optional.empty();
            }

            this.activeRequest.invalidate();
            this.resetMouseInjection();
         }

         this.activeRequest = new RotationRequest(this, owner, priority);
         return Optional.of(this.activeRequest);
      } else {
         return Optional.empty();
      }
   }

   public RotationState snapshot() {
      Rotation player = this.playerRotation();
      RotationRequest request = this.activeRequest != null && this.activeRequest.isActive() ? this.activeRequest : null;
      AimState state = this.activeScope != null
         ? AimState.OVERRIDE
         : (request == null ? AimState.IDLE : (request.returning() ? AimState.RETURNING : AimState.AIMING));
      return new RotationState(
         player,
         this.silentActive ? this.currentRotation : player,
         this.silentActive ? this.previousRotation : player,
         this.silentActive,
         request == null ? null : request.owner(),
         request == null ? null : request.target(),
         state
      );
   }

   public boolean isRotationReady() {
      return !this.serverRotationChanged || this.serverYawDelta <= 2.0F || Math.abs(this.serverYawDelta - this.consumedYawDelta) >= 1.0E-4F;
   }

   public void acknowledgeRotation() {
      if (this.serverRotationChanged) {
         this.consumedYawDelta = this.serverYawDelta;
      }

      this.serverRotationChanged = false;
   }

   public Rotation serverRotation() {
      return this.hasServerRotation ? new Rotation(this.serverYaw, this.serverPitch) : null;
   }

   public boolean aim(Module owner, RotationPriority priority, Vec3d point, RotationSettings settings) {
      Optional<RotationRequest> acquired = this.request(owner, priority);
      return acquired.isPresent() && acquired.get().aim(point, settings);
   }

   public boolean aim(Module owner, RotationPriority priority, LivingEntity target, AimPointSettings targeting, RotationSettings settings) {
      Optional<RotationRequest> acquired = this.request(owner, priority);
      return acquired.isPresent() && acquired.get().aim(target, targeting, settings);
   }

   /** Shows this rotation on your player in every frame until {@link #stopShowing}. Only what you see, not what is sent. */
   public void show(Rotation rotation) {
      this.frameRotation = rotation;
   }

   /** Back to the usual view, going on from the rotation that was shown last. */
   public void stopShowing() {
      if (this.frameRotation != null) {
         this.visualYaw = this.frameRotation.yaw();
         this.visualPitch = this.frameRotation.pitch();
         this.previousVisualPitch = this.visualPitch;
         this.visualHoldTicks = 0;
         this.visualActive = true;
         this.frameRotation = null;
      }
   }

   public boolean isSilentRotationActive() {
      return this.silentActive;
   }

   public Rotation effectiveRotation() {
      return this.silentActive ? this.currentRotation : this.playerRotation();
   }

   /** Starts the next silent turn from this rotation, the last one sent, when nothing else is turning. */
   public void continueFrom(Rotation rotation) {
      if (this.hasPlayerAndWorld() && this.activeScope == null && !this.silentActive && (this.activeRequest == null || !this.activeRequest.isActive())) {
         this.prepareSilentRotation();
         this.updateCurrent(rotation);
         this.silentActive = true;
      }
   }

   public boolean beginReturn(Module owner) {
      if (!this.isOwnedBy(owner)) {
         return false;
      } else {
         this.release(owner);
         return this.isOwnedBy(owner);
      }
   }

   public boolean isOwnedBy(Module owner) {
      return this.activeRequest != null && this.activeRequest.isActive() && this.activeRequest.owner() == owner;
   }

   public boolean canRequest(Module owner, RotationPriority priority) {
      return this.activeScope != null
         ? false
         : this.activeRequest == null
            || !this.activeRequest.isActive()
            || this.activeRequest.owner() == owner
            || priority.higherThan(this.activeRequest.priority());
   }

   public boolean isAiming() {
      return this.activeRequest != null && this.activeRequest.isActive() && !this.activeRequest.returning();
   }

   public void release(Module owner) {
      if (this.isOwnedBy(owner)) {
         this.release(this.activeRequest);
      }
   }

   public void cancel(Module owner) {
      if (this.isOwnedBy(owner)) {
         this.clearRequest();
      }
   }

   public Optional<RotationScope> override(Module owner, RotationPriority priority, Rotation rotation) {
      if (!this.hasPlayerAndWorld()) {
         return Optional.empty();
      } else {
         this.synchronizeContext();
         if (this.activeScope == null && (this.activeRequest == null || !this.activeRequest.isActive() || priority.higherThan(this.activeRequest.priority()))) {
            this.savedRotation = this.currentRotation;
            this.savedSilentActive = this.silentActive;
            this.activeScope = new RotationScope(this);
            this.prepareSilentRotation();
            this.applyQuantized(rotation.relativeTo(this.currentRotation));
            return Optional.of(this.activeScope);
         } else {
            return Optional.empty();
         }
      }
   }

   public void reset() {
      if (this.activeRequest != null) {
         this.activeRequest.invalidate();
      }

      this.activeRequest = null;
      if (this.activeScope != null) {
         this.activeScope.invalidate();
      }

      this.activeScope = null;
      this.silentActive = false;
      this.savedRotation = null;
      this.savedSilentActive = false;
      this.scopeUsed = false;
      this.sensitivity.reset();
      this.visualActive = false;
      this.frameRotation = null;
      this.visualHoldTicks = 0;
      this.resetMouseInjection();
      this.resetServerTracking(this.playerRotation());
   }

   boolean isCurrent(RotationRequest request) {
      return this.activeRequest == request && request != null;
   }

   boolean aimAt(RotationRequest request, Vec3d point, RotationSettings settings) {
      if (!this.canUpdate(request)) {
         return false;
      } else {
         this.updateTarget(request, point, null, settings);
         return true;
      }
   }

   boolean aimAt(RotationRequest request, LivingEntity entity, AimPointSettings targeting, RotationSettings settings) {
      if (!this.canUpdate(request)) {
         return false;
      } else {
         Vec3d point = request.targetPoint(entity, targeting, this.targetTickDelta(settings)).orElse(null);
         if (point == null) {
            return false;
         } else {
            this.updateTarget(request, point, entity, settings);
            return true;
         }
      }
   }

   private boolean canUpdate(RotationRequest request) {
      if (!this.hasPlayerAndWorld()) {
         return false;
      } else {
         this.synchronizeContext();
         return request == this.activeRequest && request.isActive();
      }
   }

   private void updateTarget(RotationRequest request, Vec3d point, LivingEntity entity, RotationSettings settings) {
      if (settings.visibility() == RotationVisibility.VISIBLE && this.silentActive) {
         this.stopSilentRotation();
      }

      Rotation current = settings.visibility() == RotationVisibility.SILENT && this.silentActive ? this.currentRotation : this.playerRotation();
      if (request.settings() != null && request.settings().visibility() != settings.visibility()) {
         this.resetMouseInjection();
      }

      request.settings(settings);
      request.target(Rotation.lookingAt(CLIENT.player.getCameraPosVec(this.targetTickDelta(settings)), point).relativeTo(current), entity);
      request.refreshedTick(this.updateTick);
      request.returning(false);
   }

   void refresh(RotationRequest request) {
      if (request == this.activeRequest && request.isActive()) {
         request.refreshedTick(this.updateTick);
      }
   }

   void release(RotationRequest request) {
      if (request == this.activeRequest && request.isActive()) {
         if (request.settings() != null && request.settings().visibility() != RotationVisibility.VISIBLE) {
            request.returning(true);
            request.refreshedTick(this.updateTick);
         } else {
            this.clearRequest();
         }
      }
   }

   void markScopeUsed(RotationScope scope) {
      if (scope == this.activeScope) {
         this.scopeUsed = true;
      }
   }

   void closeScope(RotationScope scope) {
      if (scope == this.activeScope) {
         this.finishScope(false);
      }
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private void onMouseMovement(MouseMovementEvent.Pre event) {
      if (this.activeRequest != null
         && this.activeRequest.isActive()
         && !this.activeRequest.returning()
         && this.activeRequest.settings() != null
         && this.activeRequest.settings().visibility() == RotationVisibility.VISIBLE) {
         if (this.activeRequest.settings().transition() == AimTransition.SNAP) {
            event.deltaX = this.pendingMouseX;
            event.deltaY = this.pendingMouseY;
         } else {
            event.deltaX = event.deltaX + this.pendingMouseX;
            event.deltaY = event.deltaY + this.pendingMouseY;
         }

         this.pendingMouseX = 0;
         this.pendingMouseY = 0;
      }
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   private void afterMouseMovement(MouseMovementEvent.Post event) {
      if (!this.hasPlayerAndWorld()) {
         this.reset();
      } else {
         this.synchronizeContext();
         this.updateTick++;
         if (this.activeScope == null && this.activeRequest != null && this.activeRequest.isActive()) {
            if (!this.activeRequest.returning() && this.activeRequest.refreshedTick() < this.updateTick - 1) {
               this.release(this.activeRequest);
            }

            this.updateRotation();
         }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private void beforeMovementPacket(MovementPacketEvent.Pre event) {
      if (this.silentActive) {
         event.setYaw(this.currentRotation.yaw());
         event.setPitch(this.currentRotation.pitch());
      }

      this.recordServerRotation(new Rotation((float)event.getYaw(), (float)event.getPitch()));
   }

   @Subscribe
   private void afterMovementPacket(MovementPacketEvent.Post event) {
      if (this.scopeUsed && this.activeScope != null) {
         this.finishScope(true);
      }
   }

   @Subscribe
   private void onRotation(RotationEvent event) {
      switch (event.getContext()) {
         case MOVEMENT:
            return;
         case HEAD:
         case BODY:
            if (this.visualActive && SilentAim.renderRotations()) {
               event.setYaw(this.visualYaw);
               event.setPitch(this.visualPitch);
            }
            break;
         case RENDER_PITCH:
            if (this.frameRotation != null && SilentAim.renderRotations()) {
               event.setPitch(MathHelper.clamp(this.frameRotation.pitch(), -90.0F, 90.0F));
            } else if (this.visualActive && SilentAim.renderRotations()) {
               event.setPitch(MathHelper.clamp(MathHelper.lerp(event.getTickDelta(), this.previousVisualPitch, this.visualPitch), -90.0F, 90.0F));
            }
            break;
         default:
            if (this.silentActive) {
               event.setYaw(this.currentRotation.yaw());
               event.setPitch(this.currentRotation.pitch());
            }
      }
   }

   @Subscribe(
      priority = EventPriority.HIGHEST
   )
   private void onTick(ClientTickEvent event) {
      if (!this.hasPlayerAndWorld()) {
         this.visualActive = false;
      } else {
         boolean holding = this.visualHoldTicks > 0 && this.frameRotation == null;
         Rotation target = holding ? this.heldVisualRotation : this.effectiveRotation();
         if (holding) {
            this.visualHoldTicks--;
         }

         if (this.activeRequest != null && this.activeRequest.settings() != null) {
            this.snapVisuals = this.activeRequest.settings().transition() == AimTransition.SNAP;
         }

         if (!this.visualActive) {
            if (!this.silentActive && !holding) {
               return;
            }

            this.visualYaw = this.playerRotation().yaw();
            this.visualPitch = this.playerRotation().pitch();
            this.previousVisualPitch = this.visualPitch;
            this.visualActive = true;
         }

         float yawDelta = MathHelper.wrapDegrees(target.yaw() - this.visualYaw);
         float pitchDelta = target.pitch() - this.visualPitch;
         this.previousVisualPitch = this.visualPitch;
         float blend = this.snapVisuals ? 1.0F : 0.55F;
         this.visualYaw += yawDelta * blend;
         this.visualPitch += pitchDelta * blend;
         if (!this.silentActive && !holding && Math.abs(yawDelta) < 1.0F && Math.abs(pitchDelta) < 1.0F) {
            this.visualActive = false;
         }
      }
   }

   private void updateRotation() {
      RotationSettings settings = this.activeRequest.settings();
      Rotation current = settings != null && settings.visibility() == RotationVisibility.SILENT && this.silentActive
         ? this.currentRotation
         : this.playerRotation();
      Rotation desired = this.activeRequest.returning() ? this.playerRotation().relativeTo(current) : this.activeRequest.desiredRotation();
      if (settings != null && desired != null) {
         float elapsed = this.activeRequest.elapsedSeconds(System.nanoTime());
         Rotation stepped = this.activeRequest.transition(current, desired, settings, elapsed);
         if (settings.visibility() != RotationVisibility.SILENT && !this.activeRequest.returning()) {
            boolean fineScale = CLIENT.options.getPerspective().isFirstPerson() && CLIENT.player.isUsingSpyglass();
            float step = MouseSensitivity.angularStep(fineScale);
            if (step > 1.0E-5F) {
               boolean invertX = (Boolean)CLIENT.options.getInvertMouseX().getValue();
               boolean invertY = (Boolean)CLIENT.options.getInvertMouseY().getValue();
               float pendingYaw = this.pendingMouseX * (invertX ? -step : step);
               float pendingPitch = this.pendingMouseY * (invertY ? -step : step);
               float mouseX = (MathHelper.wrapDegrees(stepped.yaw() - current.yaw()) - pendingYaw) / step + this.mouseRemainderX;
               float mouseY = (stepped.pitch() - current.pitch() - pendingPitch) / step + this.mouseRemainderY;
               if (Math.abs(MathHelper.wrapDegrees(desired.yaw() - current.yaw())) < step * 0.5F) {
                  mouseX = 0.0F;
               }

               if (Math.abs(desired.pitch() - current.pitch()) < step * 0.5F) {
                  mouseY = 0.0F;
               }

               int wholeX = Math.round(mouseX);
               int wholeY = Math.round(mouseY);
               this.mouseRemainderX = mouseX - wholeX;
               this.mouseRemainderY = mouseY - wholeY;
               this.pendingMouseX += invertX ? -wholeX : wholeX;
               this.pendingMouseY += invertY ? -wholeY : wholeY;
            }
         } else {
            this.applyQuantized(stepped);
         }

         if (this.activeRequest.returning()
            && Math.abs(MathHelper.wrapDegrees(desired.yaw() - this.effectiveRotation().yaw())) < 1.0F
            && Math.abs(desired.pitch() - this.effectiveRotation().pitch()) < 1.0F) {
            this.clearRequest();
         }
      }
   }

   private void applyQuantized(Rotation requested) {
      this.prepareSilentRotation();
      float step = MouseSensitivity.angularStep(false);
      MouseDelta counts = this.sensitivity
         .quantize(MathHelper.wrapDegrees(requested.yaw() - this.currentRotation.yaw()), requested.pitch() - this.currentRotation.pitch(), false, false, false);
      if (counts.horizontalCounts() != 0 || counts.verticalCounts() != 0) {
         this.updateCurrent(
            new Rotation(this.currentRotation.yaw() + counts.horizontalCounts() * step, this.currentRotation.pitch() + counts.verticalCounts() * step)
         );
         this.silentActive = true;
      }
   }

   private void clearRequest() {
      if (this.activeRequest != null) {
         this.activeRequest.invalidate();
      }

      this.activeRequest = null;
      this.resetMouseInjection();
      if (this.silentActive) {
         this.stopSilentRotation();
      }
   }

   private void finishScope(boolean retainVisuals) {
      if (this.activeScope != null) {
         this.activeScope.invalidate();
         this.activeScope = null;
         this.scopeUsed = false;
         if (retainVisuals) {
            this.heldVisualRotation = this.currentRotation;
            this.visualHoldTicks = 3;
         }

         if (this.savedSilentActive && this.savedRotation != null) {
            this.updateCurrent(this.savedRotation);
            this.silentActive = true;
         } else {
            this.stopSilentRotation();
         }

         if (this.activeRequest != null) {
            this.activeRequest.resetClock();
         }

         this.savedRotation = null;
         this.savedSilentActive = false;
      }
   }

   private void stopSilentRotation() {
      if (this.silentActive && CLIENT.player != null) {
         float playerYaw = CLIENT.player.getYaw();
         float nearestYaw = this.currentRotation.yaw() + MathHelper.wrapDegrees(playerYaw - this.currentRotation.yaw());
         float offset = nearestYaw - playerYaw;
         if (offset != 0.0F) {
            CLIENT.player.lastYaw += offset;
            CLIENT.player.renderYaw += offset;
            CLIENT.player.lastRenderYaw += offset;
            CLIENT.player.bodyYaw += offset;
            CLIENT.player.lastBodyYaw += offset;
            CLIENT.player.headYaw += offset;
            CLIENT.player.lastHeadYaw += offset;
            CLIENT.player.setYaw(nearestYaw);
         }

         this.updateCurrent(new Rotation(nearestYaw, CLIENT.player.getPitch()));
         this.silentActive = false;
      } else {
         this.silentActive = false;
      }
   }

   private void prepareSilentRotation() {
      if (!this.silentActive && CLIENT.player != null) {
         this.updateCurrent(this.playerRotation());
         this.sensitivity.reset();
      }
   }

   private void resetMouseInjection() {
      this.pendingMouseX = 0;
      this.pendingMouseY = 0;
      this.mouseRemainderX = 0.0F;
      this.mouseRemainderY = 0.0F;
   }

   private void resetServerTracking(Rotation rotation) {
      this.serverYaw = rotation.yaw();
      this.serverPitch = rotation.pitch();
      this.consumedYawDelta = 0.0F;
      this.serverRotationChanged = false;
      this.hasServerRotation = false;
   }

   private void recordServerRotation(Rotation rotation) {
      if (rotation.yaw() != this.serverYaw || rotation.pitch() != this.serverPitch) {
         this.serverYawDelta = Math.abs(rotation.yaw() - this.serverYaw);
         this.serverRotationChanged = true;
      }

      this.serverYaw = rotation.yaw();
      this.serverPitch = rotation.pitch();
      this.hasServerRotation = true;
   }

   private void updateCurrent(Rotation rotation) {
      this.previousRotation = this.currentRotation;
      this.currentRotation = new Rotation(rotation.yaw(), PitchLimits.clampDegrees(rotation.pitch()));
   }

   private Rotation playerRotation() {
      return CLIENT.player == null ? new Rotation(0.0F, 0.0F) : new Rotation(CLIENT.player.getYaw(), CLIENT.player.getPitch());
   }

   private boolean hasPlayerAndWorld() {
      return CLIENT.player != null && CLIENT.world != null;
   }

   private float targetTickDelta(RotationSettings settings) {
      return settings.visibility() == RotationVisibility.SILENT ? 1.0F : CLIENT.getRenderTickCounter().getTickProgress(false);
   }

   private void synchronizeContext() {
      if (this.trackedPlayer != CLIENT.player || this.trackedWorld != CLIENT.world) {
         this.trackedPlayer = CLIENT.player;
         this.trackedWorld = CLIENT.world;
         this.reset();
      }

      this.trackedPlayer = CLIENT.player;
      this.trackedWorld = CLIENT.world;
   }
}
