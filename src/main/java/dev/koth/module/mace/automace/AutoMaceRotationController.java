package dev.koth.module.mace.automace;

import dev.koth.simon.rotation.AdaptiveRotationController;
import dev.koth.simon.rotation.PlayerMouseRotationApplier;
import dev.koth.simon.utils.MathUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/** chat-v4 gg.simon.module.combat.automace.AutoMaceRotationController. */
public class AutoMaceRotationController extends AdaptiveRotationController {
   private static final float MAX_ANGLE_PER_TICK = 12.0F;
   private static final float ROTATION_UPDATES_PER_TICK = 1.875F;
   private static final double MIN_HORIZONTAL_DISTANCE = 0.35;
   private static final double HITBOX_INSET = 0.15;
   private LivingEntity target;
   private boolean predictionValid;
   private int impactTick;
   private double sourceX;
   private double sourceY;
   private double sourceZ;
   private double aimX;
   private double aimY;
   private double aimZ;
   private boolean directlyReachable;
   private boolean committedToAim;
   private boolean retainVisibleRotation = true;
   private float currentSpeed = 1.0F;
   private double reach = 3.0;
   /** The speed is planned once per tick; see planSpeed. */
   private boolean replanSpeed = true;
   private int speedAge = -1;

   private static ClientPlayerEntity player() {
      return MinecraftClient.getInstance().player;
   }

   public AutoMaceRotationController(boolean silent) {
      this.setSilent(silent);
      this.setClampStepToRemaining(true);
      this.setTolerance(0.0F);
      this.setRetainAfterCompletion(true);
   }

   public void setTargetEntity(LivingEntity target) {
      this.target = target;
   }

   public LivingEntity getTargetEntity() {
      return this.target;
   }

   public void setReach(double reach) {
      this.reach = reach;
   }

   public void setPrediction(
      boolean predictionValid, int impactTick, double sourceX, double sourceY, double sourceZ, double aimX, double aimY, double aimZ, boolean directlyReachable
   ) {
      this.predictionValid = predictionValid;
      this.impactTick = impactTick;
      this.sourceX = sourceX;
      this.sourceY = sourceY;
      this.sourceZ = sourceZ;
      this.aimX = aimX;
      this.aimY = aimY;
      this.aimZ = aimZ;
      this.directlyReachable = directlyReachable;
      this.replanSpeed = true;
   }

   public boolean isDirectlyReachable() {
      return this.directlyReachable;
   }

   public boolean isCommittedToAim() {
      return this.committedToAim;
   }

   public void clearTarget() {
      this.predictionValid = false;
      this.directlyReachable = false;
      this.committedToAim = false;
      this.target = null;
   }

   @Override
   public void update(ClientPlayerEntity player, Screen screen) {
      if (this.isSilent()) {
         super.update(player, screen);
      } else if (player != null) {
         if (!this.retainVisibleRotation) {
            this.setComplete(true);
         } else {
            this.refreshTargetRotation();
            boolean yawComplete = this.updateYaw();
            boolean pitchComplete = this.updatePitch();
            this.setComplete(yawComplete && pitchComplete && Math.abs(this.pendingYawDelta) < 1.0F && Math.abs(this.pendingPitchDelta) < 1.0F);
         }
      }
   }

   @Override
   public void refreshTargetRotation() {
      if (this.isRelativeMode()) {
         this.currentSpeed = this.isSilent() ? 10.0F : 7.0F; // back to the camera: about 19 (13) degrees per tick
         this.setSpeed(this.currentSpeed);
         super.refreshTargetRotation();
      } else {
         ClientPlayerEntity player = player();
         if (player != null && this.target != null) {
            if (this.directlyReachable || this.committedToAim && this.predictionValid && this.inReachNow(player)) {
               this.committedToAim = true;
               float[] angles = this.currentTargetAngles(player);
               this.planSpeed(player, this.angleTo(angles), 1);
               this.setTargetRotation(angles[0], angles[1]);
            } else if (!this.predictionValid) {
               this.committedToAim = false;
               this.freezeRotation();
            } else {
               float[] predictedAngles = this.calculateAngles(this.sourceX, this.sourceY, this.sourceZ, this.aimX, this.aimY, this.aimZ);
               float yawError = Math.abs(MathUtil.wrapAngleTo180(predictedAngles[0] - this.getCurrentYaw()));
               float pitchError = Math.abs(MathUtil.wrapAngleTo180(predictedAngles[1] - this.getCurrentPitch()));
               float maxError = Math.max(yawError, pitchError);
               int requiredTicks = this.requiredTicks(maxError);
               if (!this.committedToAim && this.impactTick > requiredTicks) {
                  this.committedToAim = false;
                  this.freezeRotation();
               } else {
                  this.committedToAim = true;
                  // Silent: on target two ticks before the impact instead of one.
                  this.planSpeed(player, maxError, this.impactTick - (this.isSilent() ? 2 : 1));
                  this.setTargetRotation(predictedAngles[0], predictedAngles[1]);
               }
            }
         }
      }
   }

   @Override
   public void applyMouseDelta(float yawDelta, float pitchDelta) {
      if (this.isSilent()) {
         super.applyMouseDelta(yawDelta, pitchDelta);
      } else {
         PlayerMouseRotationApplier.applyTrackedMouseDelta(yawDelta, pitchDelta);
      }
   }

   @Override
   public float getCurrentYaw() {
      return !this.isSilent() && !this.isRelativeMode() ? player().getYaw() : super.getCurrentYaw();
   }

   @Override
   public float getCurrentPitch() {
      return !this.isSilent() && !this.isRelativeMode() ? player().getPitch() : super.getCurrentPitch();
   }

   @Override
   public float getRenderedYaw() {
      return !this.isSilent() && !this.isRelativeMode() ? player().getYaw() : super.getRenderedYaw();
   }

   @Override
   public float getRenderedPitch() {
      return !this.isSilent() && !this.isRelativeMode() ? player().getPitch() : super.getRenderedPitch();
   }

   @Override
   public float getSpeed() {
      return this.currentSpeed;
   }

   @Override
   public boolean shouldRetainAfterCompletion() {
      return this.isSilent() ? super.shouldRetainAfterCompletion() : this.retainVisibleRotation;
   }

   @Override
   public void setRetainAfterCompletion(boolean retainAfterCompletion) {
      super.setRetainAfterCompletion(retainAfterCompletion);
      this.retainVisibleRotation = retainAfterCompletion;
   }

   private void freezeRotation() {
      this.currentSpeed = 1.0F;
      this.setSpeed(this.currentSpeed);
      this.setTargetRotation(this.getCurrentYaw(), this.getCurrentPitch());
   }

   /** After this tick's movement the target may already be in reach, before Auto Mace looks again at the next tick. */
   private boolean inReachNow(ClientPlayerEntity player) {
      return this.target.getBoundingBox().squaredMagnitude(eyes(player)) <= this.reach * this.reach;
   }

   private static Vec3d eyes(ClientPlayerEntity player) {
      return new Vec3d(player.getX(), player.getY() + player.getStandingEyeHeight(), player.getZ());
   }

   /**
    * Silent: the nearest point of the hitbox, a bit inside it. That is the shortest turn, and the crosshair trace reaches
    * the target as soon as it is in range. Visible: the upper chest, as before.
    */
   private float[] currentTargetAngles(ClientPlayerEntity player) {
      Box bounds = this.target.getBoundingBox();
      Vec3d eyes = eyes(player);
      if (!this.isSilent()) {
         return this.calculateAngles(eyes.x, eyes.y, eyes.z, (bounds.minX + bounds.maxX) * 0.5,
            bounds.minY + (bounds.maxY - bounds.minY) * 0.75, (bounds.minZ + bounds.maxZ) * 0.5);
      }

      double deltaX = nearest(eyes.x, bounds.minX, bounds.maxX) - eyes.x;
      double deltaY = nearest(eyes.y, bounds.minY, bounds.maxY) - eyes.y;
      double deltaZ = nearest(eyes.z, bounds.minZ, bounds.maxZ) - eyes.z;
      double horizontal = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      if (horizontal < 0.1) {
         // Right above (or below) the target: straight down hits it whatever the yaw, so the yaw does not spin.
         return new float[]{this.getCurrentYaw(), deltaY == 0.0 ? this.getCurrentPitch() : deltaY < 0.0 ? 90.0F : -90.0F};
      }

      return new float[]{(float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0),
         MathUtil.clamp((float)(-Math.toDegrees(Math.atan2(deltaY, horizontal))), -90.0F, 90.0F)};
   }

   private static double nearest(double value, double min, double max) {
      double inset = Math.min(HITBOX_INSET, (max - min) * 0.5);
      return Math.max(min + inset, Math.min(max - inset, value));
   }

   private float angleTo(float[] angles) {
      float yawError = Math.abs(MathUtil.wrapAngleTo180(angles[0] - this.getCurrentYaw()));
      float pitchError = Math.abs(MathUtil.wrapAngleTo180(angles[1] - this.getCurrentPitch()));
      return Math.max(yawError, pitchError);
   }

   /**
    * Turns {@code angle} in {@code ticks}. update() runs about 50 times a tick; planning from the angle that is left each
    * time slows the turn down as it goes and covers only 64% of it, so the silent aim plans once per tick and keeps that
    * speed. The visible aim keeps the soft finish.
    */
   private void planSpeed(ClientPlayerEntity player, float angle, int ticks) {
      if (!this.isSilent()) {
         this.currentSpeed = this.speedForAngle(angle, ticks);
      } else if (this.replanSpeed || this.speedAge != player.age) {
         this.replanSpeed = false;
         this.speedAge = player.age;
         this.currentSpeed = this.speedForAngle(angle * 1.1F, ticks);
      }

      this.setSpeed(this.currentSpeed);
   }

   private float speedForAngle(float angle, int ticks) {
      float speed = angle / Math.max(1.875F * Math.max(ticks, 1), 0.01F);
      return Math.max(1.0F, Math.min(this.maximumSpeed(), speed));
   }

   private float maximumSpeed() {
      ClientPlayerEntity player = player();
      return player == null ? 75.0F : 75.0F + (int)(player.getY() * 100.0) % 5;
   }

   private int requiredTicks(float angle) {
      int ticks = (int)Math.ceil(angle / 12.0F) + 1;
      return Math.max(2, Math.min(4, ticks));
   }

   private float[] calculateAngles(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
      double deltaX = toX - fromX;
      double deltaY = toY - fromY;
      double deltaZ = toZ - fromZ;
      double horizontalDistance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float yaw = horizontalDistance < 0.35 ? this.getCurrentYaw() : (float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0);
      float pitch = (float)(-Math.toDegrees(Math.atan2(deltaY, Math.max(horizontalDistance, 1.0E-4))));
      return new float[]{yaw, MathUtil.clamp(pitch, -90.0F, 90.0F)};
   }
}
