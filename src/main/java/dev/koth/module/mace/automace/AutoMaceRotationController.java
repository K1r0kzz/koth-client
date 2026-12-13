package dev.koth.module.mace.automace;

import dev.koth.simon.rotation.AdaptiveRotationController;
import dev.koth.simon.rotation.PlayerMouseRotationApplier;
import dev.koth.simon.utils.MathUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;

/** chat-v4 gg.simon.module.combat.automace.AutoMaceRotationController. */
public class AutoMaceRotationController extends AdaptiveRotationController {
   private static final float MAX_ANGLE_PER_TICK = 12.0F;
   private static final float ROTATION_UPDATES_PER_TICK = 1.875F;
   private static final double MIN_HORIZONTAL_DISTANCE = 0.35;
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
         this.currentSpeed = 7.0F;
         this.setSpeed(this.currentSpeed);
         super.refreshTargetRotation();
      } else {
         ClientPlayerEntity player = player();
         if (player != null && this.target != null) {
            if (this.directlyReachable) {
               this.committedToAim = true;
               this.currentSpeed = this.speedForAngle(this.angleToCurrentTarget(player), 1);
               this.setSpeed(this.currentSpeed);
               this.aimAtCurrentTarget(player);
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
                  this.currentSpeed = this.speedForAngle(maxError, this.impactTick - 1);
                  this.setSpeed(this.currentSpeed);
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

   private void aimAtCurrentTarget(ClientPlayerEntity player) {
      Box bounds = this.target.getBoundingBox();
      double x = (bounds.minX + bounds.maxX) * 0.5;
      double y = bounds.minY + (bounds.maxY - bounds.minY) * 0.75;
      double z = (bounds.minZ + bounds.maxZ) * 0.5;
      float[] angles = this.calculateAngles(player.getX(), player.getY() + player.getStandingEyeHeight(), player.getZ(), x, y, z);
      this.setTargetRotation(angles[0], angles[1]);
   }

   private float angleToCurrentTarget(ClientPlayerEntity player) {
      Box bounds = this.target.getBoundingBox();
      double x = (bounds.minX + bounds.maxX) * 0.5;
      double y = bounds.minY + (bounds.maxY - bounds.minY) * 0.75;
      double z = (bounds.minZ + bounds.maxZ) * 0.5;
      float[] angles = this.calculateAngles(player.getX(), player.getY() + player.getStandingEyeHeight(), player.getZ(), x, y, z);
      float yawError = Math.abs(MathUtil.wrapAngleTo180(angles[0] - this.getCurrentYaw()));
      float pitchError = Math.abs(MathUtil.wrapAngleTo180(angles[1] - this.getCurrentPitch()));
      return Math.max(yawError, pitchError);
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
