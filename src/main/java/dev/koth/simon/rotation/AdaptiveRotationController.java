package dev.koth.simon.rotation;

import dev.koth.simon.utils.MathUtil;
import dev.koth.simon.utils.RotationVectorMath;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * chat-v4 gg.simon.rotation.AdaptiveRotationController: the Silent Aim controller. While silent it turns its own
 * yaw/pitch (currentYaw/currentPitch) with mouse-quantized steps; RotationManager sends that rotation to the server.
 * Colors are ARGB ints (chat-v4 MutableColor).
 */
public class AdaptiveRotationController extends FixedRotationController {
   private boolean blockWhenScreenOpen;
   private long lastJitterUpdateTime;
   private boolean normalizeTargetYaw;
   private double renderLineWidth;
   private RotationAngles fixedTargetRotation;
   private float yawOffset;
   private float pitchJitterPhase;
   private float yawJitterAmplitude;
   private int primaryColor;
   private boolean relativeMode;
   private boolean silent = true;
   private int secondaryColor;
   private float yawJitterPhase;
   private final Random random;
   private Float referenceYawOverride;
   private Vec3d target;
   private float currentYaw;
   private float currentPitch;
   private float pitchJitterAmplitude;
   private boolean useSecondaryColor;
   private float yawJitterSpeed;
   private LivingEntity referenceEntity;
   private static final RotationAngles ZERO_ROTATION = new RotationAngles(0.0F, 0.0F);
   private float pitchJitterSpeed;

   /** chat-v4 Entity.c()/A()/Z() with Timer.renderPartialTicks (raw RenderTickCounter tickProgress). */
   private static Vec3d interpolatedPosition(LivingEntity entity) {
      float f = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true);
      return new Vec3d(
         entity.lastRenderX + (entity.getX() - entity.lastRenderX) * f,
         entity.lastRenderY + (entity.getY() - entity.lastRenderY) * f,
         entity.lastRenderZ + (entity.getZ() - entity.lastRenderZ) * f
      );
   }

   private static LivingEntity localPlayer() {
      return MinecraftClient.getInstance().player;
   }

   public float getReferenceYaw() {
      LivingEntity reference = this.referenceEntity != null ? this.referenceEntity : localPlayer();
      if (reference != null) {
         return this.referenceYawOverride != null ? this.referenceYawOverride : reference.getYaw();
      } else {
         return this.referenceYawOverride != null ? this.referenceYawOverride : 0.0F;
      }
   }

   public float getYawOffset() {
      return this.yawOffset;
   }

   @Override
   public boolean updatePitch() {
      if (this.targetPitch == -999.0F) {
         return true;
      } else {
         float currentPitch = this.getCurrentPitch() == -90.0F ? -89.99F : this.getCurrentPitch();
         float mouseScale = this.getMouseScale();
         float predictedYaw = this.getCurrentYaw() + (int)this.pendingYawDelta * mouseScale * 0.15F;
         float predictedPitch = currentPitch - (int)(-this.pendingPitchDelta) * mouseScale * 0.15F;
         double yawError = MathUtil.wrapAngleTo180((this.targetYaw - predictedYaw) % 360.0F);
         double pitchError = MathUtil.wrapAngleTo180((this.targetPitch - predictedPitch) % 360.0F);
         double absolutePitchError = Math.abs(pitchError);
         if (!this.isOutsideTolerance(absolutePitchError)) {
            return true;
         } else {
            double step = this.getSpeed() * 0.25;
            double axisRatio = absolutePitchError / Math.abs(yawError);
            if (this.isAxisScalingEnabled() && axisRatio < 1.0) {
               step *= axisRatio;
            }

            step = this.applyPitchAcceleration(step, absolutePitchError);
            this.pendingPitchDelta = this.addPendingStep(this.pendingPitchDelta, pitchError, step);
            return false;
         }
      }
   }

   public void setSecondaryColor(int color) {
      this.secondaryColor = color;
   }

   public void setRenderLineWidth(double renderLineWidth) {
      this.renderLineWidth = renderLineWidth;
   }

   @Override
   public void onPreMouseUpdate(ClientPlayerEntity player) {
   }

   public AdaptiveRotationController(PlayerEntity referencePlayer) {
      super(referencePlayer.getYaw(), referencePlayer.getPitch());
      this.blockWhenScreenOpen = false;
      this.normalizeTargetYaw = true;
      this.referenceYawOverride = null;
      this.primaryColor = 0xFFFFFFFF;
      this.secondaryColor = 0xFFFFAF33;
      this.yawOffset = 0.0F;
      this.random = new Random();
      this.yawJitterPhase = 0.0F;
      this.pitchJitterPhase = 0.0F;
      this.yawJitterSpeed = 0.0F;
      this.pitchJitterSpeed = 0.0F;
      this.yawJitterAmplitude = 0.0F;
      this.pitchJitterAmplitude = 0.0F;
      this.lastJitterUpdateTime = 0L;
      this.referenceEntity = referencePlayer;
      this.currentYaw = this.targetYaw;
      this.currentPitch = this.targetPitch;
      this.renderLineWidth = 3.0;
   }

   public boolean isRelativeMode() {
      return this.relativeMode;
   }

   public boolean isSilent() {
      return this.silent;
   }

   public void setSilent(boolean silent) {
      this.silent = silent;
   }

   private float calculateYawJitter() {
      float primaryWave = (float)(Math.sin(this.yawJitterPhase) * this.yawJitterAmplitude);
      float secondaryWave = (float)(Math.sin(this.yawJitterPhase * 2.7F + 1.3F) * this.yawJitterAmplitude * 0.3);
      return primaryWave + secondaryWave;
   }

   public double getRenderLineWidth() {
      return this.renderLineWidth;
   }

   public void refreshTargetRotation() {
      if (this.relativeMode) {
         this.setTargetRotation(ZERO_ROTATION);
      } else {
         RotationAngles targetRotation = null;
         if (this.target != null) {
            targetRotation = this.calculateRotation(this.target);
         } else if (this.fixedTargetRotation != null) {
            targetRotation = this.fixedTargetRotation;
         }

         if (targetRotation != null) {
            if (this.yawOffset != 0.0F) {
               this.setTargetRotation(targetRotation.getYaw() + this.yawOffset, targetRotation.getPitch());
            } else {
               this.setTargetRotation(targetRotation);
            }
         }
      }
   }

   public AdaptiveRotationController() {
      super(RotationManager.INSTANCE.getManagedYaw(), RotationManager.INSTANCE.getManagedPitch());
      this.blockWhenScreenOpen = false;
      this.normalizeTargetYaw = true;
      this.referenceYawOverride = null;
      this.primaryColor = 0xFFFFFFFF;
      this.secondaryColor = 0xFFFFAF33;
      this.yawOffset = 0.0F;
      this.random = new Random();
      this.yawJitterPhase = 0.0F;
      this.pitchJitterPhase = 0.0F;
      this.yawJitterSpeed = 0.0F;
      this.pitchJitterSpeed = 0.0F;
      this.yawJitterAmplitude = 0.0F;
      this.pitchJitterAmplitude = 0.0F;
      this.lastJitterUpdateTime = 0L;
      this.currentYaw = this.targetYaw;
      this.currentPitch = this.targetPitch;
      this.renderLineWidth = 3.0;
   }

   public RotationAngles calculateRotation(Vec3d target) {
      LivingEntity reference = this.referenceEntity != null ? this.referenceEntity : localPlayer();
      Vec3d targetPosition = new Vec3d(target.getX(), target.getY(), target.getZ());
      // chat-v4 reference.c()/A()/Z(): lastTickPos + (pos - lastTickPos) * renderPartialTicks
      // chat-v4 eyeHeight = ForgeVersion.MC_1_7_10.Y() (version > 1.7.10, true on 1.21.11) ? X() (getEyeHeight) : 0
      Vec3d eyePosition = interpolatedPosition(reference).add(0.0, reference.getStandingEyeHeight(), 0.0);
      return RotationVectorMath.H(eyePosition, targetPosition, this.getCurrentYaw(), false);
   }

   private void updateJitter() {
      long currentTime = System.currentTimeMillis();
      if (currentTime - this.lastJitterUpdateTime > 200 + this.random.nextInt(300)) {
         this.lastJitterUpdateTime = currentTime;
         this.yawJitterSpeed = 0.05F + this.random.nextFloat() * 0.15F;
         this.pitchJitterSpeed = 0.04F + this.random.nextFloat() * 0.12F;
         this.yawJitterAmplitude = 0.15F + this.random.nextFloat() * 0.25F;
         this.pitchJitterAmplitude = 0.1F + this.random.nextFloat() * 0.2F;
      }

      this.yawJitterPhase = this.yawJitterPhase + this.yawJitterSpeed;
      this.pitchJitterPhase = this.pitchJitterPhase + this.pitchJitterSpeed;
      if (this.yawJitterPhase > Math.PI * 2) {
         this.yawJitterPhase -= (float) (Math.PI * 2);
      }

      if (this.pitchJitterPhase > Math.PI * 2) {
         this.pitchJitterPhase -= (float) (Math.PI * 2);
      }
   }

   public void setNormalizeTargetYaw(boolean normalizeTargetYaw) {
      this.normalizeTargetYaw = normalizeTargetYaw;
   }

   public void setBlockWhenScreenOpen(boolean blockWhenScreenOpen) {
      this.blockWhenScreenOpen = blockWhenScreenOpen;
   }

   public void copyFrom(AdaptiveRotationController source) {
      this.currentYaw = source.currentYaw;
      this.currentPitch = source.currentPitch;
      this.targetYaw = source.targetYaw;
      this.targetPitch = source.targetPitch;
      this.renderLineWidth = source.renderLineWidth;
      this.pendingYawDelta = source.pendingYawDelta;
      this.pendingPitchDelta = source.pendingPitchDelta;
      this.yawDistance = source.yawDistance;
      this.pitchDistance = source.pitchDistance;
      this.setRestoreCapturedRotation(source.shouldRestoreCapturedRotation());
      this.setClampStepToRemaining(source.isStepClampedToRemaining());
      this.setScaleAxesProportionally(source.isAxisScalingEnabled());
      this.setAngleBasedAcceleration(source.isAngleBasedAccelerationEnabled());
      this.setLinearAcceleration(source.isLinearAccelerationEnabled());
      this.setCubicAcceleration(source.isCubicAccelerationEnabled());
      this.setRetainAfterCompletion(source.shouldRetainAfterCompletion());
      this.setComplete(source.isComplete());
      this.speed = source.speed;
      this.tolerance = source.tolerance;
      this.relativeMode = source.relativeMode;
      this.silent = source.silent;
      this.referenceYawOverride = source.referenceYawOverride;
   }

   public AdaptiveRotationController(float yaw, float pitch) {
      super(yaw, pitch);
      this.blockWhenScreenOpen = false;
      this.normalizeTargetYaw = true;
      this.referenceYawOverride = null;
      this.primaryColor = 0xFFFFFFFF;
      this.secondaryColor = 0xFFFFAF33;
      this.yawOffset = 0.0F;
      this.random = new Random();
      this.yawJitterPhase = 0.0F;
      this.pitchJitterPhase = 0.0F;
      this.yawJitterSpeed = 0.0F;
      this.pitchJitterSpeed = 0.0F;
      this.yawJitterAmplitude = 0.0F;
      this.pitchJitterAmplitude = 0.0F;
      this.lastJitterUpdateTime = 0L;
      this.currentYaw = localPlayer().getYaw();
      this.currentPitch = localPlayer().getPitch();
      this.renderLineWidth = 3.0;
      this.silent = true;
   }

   public int getPrimaryColor() {
      return this.primaryColor;
   }

   @Override
   public void applyMouseDelta(float yawDelta, float pitchDelta) {
      if (!this.silent) {
         super.applyMouseDelta(yawDelta, pitchDelta);
      } else {
         this.currentYaw = (float)(this.currentYaw + yawDelta * 0.15);
         this.currentPitch = (float)(this.currentPitch - pitchDelta * 0.15);
         this.currentPitch = MathUtil.clamp(this.currentPitch, -90.0F, 90.0F);
      }
   }

   public void setReferenceEntity(LivingEntity referenceEntity) {
      this.referenceEntity = referenceEntity;
   }

   public void setYawOffset(float yawOffset) {
      this.yawOffset = yawOffset;
   }

   public void setTarget(double x, double y, double z) {
      this.setTarget(new Vec3d(x, y, z));
   }

   @Override
   public boolean shouldRetainAfterCompletion() {
      return !this.relativeMode;
   }

   @Override
   public float getCurrentPitch() {
      return this.currentPitch;
   }

   public void setPrimaryColor(int color) {
      this.primaryColor = color;
   }

   public int getSecondaryColor() {
      return this.secondaryColor;
   }

   @Override
   public void update(ClientPlayerEntity player, Screen screen) {
      if (player != null && (!this.blockWhenScreenOpen || screen == null)) {
         this.refreshTargetRotation();
         boolean yawComplete = this.updateYaw();
         boolean pitchComplete = this.updatePitch();
         boolean rotationComplete = yawComplete && pitchComplete && Math.abs(this.pendingYawDelta) < 1.0F && Math.abs(this.pendingPitchDelta) < 1.0F;
         if (!this.relativeMode && rotationComplete && !this.shouldRetainAfterCompletion()) {
            this.setRelativeMode(true);
         } else {
            this.setComplete(rotationComplete);
         }
      }
   }

   private float calculatePitchJitter() {
      float primaryWave = (float)(Math.sin(this.pitchJitterPhase) * this.pitchJitterAmplitude);
      float secondaryWave = (float)(Math.sin(this.pitchJitterPhase * 3.1F + 0.7F) * this.pitchJitterAmplitude * 0.25);
      return primaryWave + secondaryWave;
   }

   public AdaptiveRotationController(Vec3d target) {
      this(0.0F, 0.0F);
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      Vec3d targetPosition = new Vec3d(target.getX(), target.getY(), target.getZ());
      // chat-v4 eyeHeight = ForgeVersion.MC_1_7_10.Y() (version > 1.7.10, true on 1.21.11) ? X() (getEyeHeight) : 0
      Vec3d eyePosition = interpolatedPosition(player).add(0.0, player.getStandingEyeHeight(), 0.0);
      RotationAngles rotationAngles = RotationVectorMath.H(eyePosition, targetPosition, this.getCurrentYaw(), this.isNormalizeTargetYaw());
      this.targetYaw = rotationAngles.getYaw();
      this.targetPitch = rotationAngles.getPitch();
   }

   public void setTarget(Vec3d target) {
      this.fixedTargetRotation = null;
      this.target = target;
   }

   @Override
   public boolean updateYaw() {
      if (this.targetYaw == -999.0F) {
         return true;
      } else {
         float mouseScale = this.getMouseScale();
         float predictedYaw = this.getCurrentYaw() + (int)this.pendingYawDelta * mouseScale * 0.15F;
         float predictedPitch = this.getCurrentPitch() - (int)(-this.pendingPitchDelta) * mouseScale * 0.15F;
         double yawError = MathUtil.wrapAngleTo180((this.targetYaw - predictedYaw) % 360.0F);
         double pitchError = MathUtil.wrapAngleTo180((this.targetPitch - predictedPitch) % 360.0F);
         double absoluteYawError = Math.abs(yawError);
         if (!this.isOutsideTolerance(absoluteYawError)) {
            return true;
         } else {
            double step = this.getSpeed() * 0.25;
            double axisRatio = absoluteYawError / Math.abs(pitchError);
            if (this.isAxisScalingEnabled() && axisRatio < 1.0) {
               step *= axisRatio;
            }

            step = this.applyYawAcceleration(step, absoluteYawError);
            this.pendingYawDelta = this.addPendingStep(this.pendingYawDelta, yawError, step);
            return false;
         }
      }
   }

   public float getRenderedPitch() {
      LivingEntity reference = this.referenceEntity != null ? this.referenceEntity : localPlayer();
      float renderedPitch = this.relativeMode ? reference.getPitch() + this.currentPitch : this.currentPitch;
      return MathUtil.clamp(renderedPitch, -90.0F, 90.0F);
   }

   public void setUseSecondaryColor(boolean useSecondaryColor) {
      this.useSecondaryColor = useSecondaryColor;
   }

   public boolean blocksWhenScreenOpen() {
      return this.blockWhenScreenOpen;
   }

   public void setReferenceYawOverride(Float yawOverride) {
      this.referenceYawOverride = yawOverride;
   }

   @Override
   public void onPostRenderTick(ClientPlayerEntity player) {
      if (this.relativeMode && this.referenceEntity == null) {
         float playerYawDelta = player.getYaw() - this.savedYaw;
         float playerPitchDelta = player.getPitch() - this.savedPitch;
         float remainingYaw = Math.abs(this.currentYaw - playerYawDelta);
         if (remainingYaw < Math.abs(this.currentYaw)) {
            this.currentYaw -= playerYawDelta;
         }

         float remainingPitch = Math.abs(this.currentPitch - playerPitchDelta);
         if (remainingPitch < Math.abs(this.currentPitch)) {
            this.currentPitch -= playerPitchDelta;
         }
      }
   }

   public Vec3d getTarget() {
      return this.target;
   }

   public float getRenderedYaw() {
      LivingEntity reference = this.referenceEntity != null ? this.referenceEntity : localPlayer();
      return !this.relativeMode ? this.currentYaw : (reference != null ? reference.getYaw() : 0.0F) + this.currentYaw;
   }

   @Override
   public float getCurrentYaw() {
      return this.currentYaw;
   }

   public boolean usesSecondaryColor() {
      return this.useSecondaryColor;
   }

   @Override
   public void setTargetRotation(float yaw, float pitch) {
      this.target = null;
      super.setTargetRotation(yaw, pitch);
   }

   public void setCurrentPitch(float pitch) {
      this.currentPitch = pitch;
   }

   public boolean isNormalizeTargetYaw() {
      return this.normalizeTargetYaw;
   }

   public void setCurrentYaw(float yaw) {
      this.currentYaw = yaw;
   }

   public void setRelativeMode(boolean relativeMode) {
      if (this.relativeMode != relativeMode) {
         LivingEntity reference = this.referenceEntity != null ? this.referenceEntity : localPlayer();
         if (reference == null) {
            this.relativeMode = relativeMode;
            this.setComplete(false);
            return;
         }

         if (!relativeMode) {
            this.currentYaw = this.currentYaw + reference.getYaw();
            this.currentPitch = this.currentPitch + reference.getPitch();
            this.currentPitch = MathUtil.clamp(this.currentPitch, -90.0F, 90.0F);
         } else {
            this.setReferenceYawOverride(null);
            float yawDifference = reference.getYaw() - this.currentYaw;
            float pitchDifference = reference.getPitch() - this.currentPitch;
            float yawNormalizationOffset = 0.0F;

            while (yawDifference + yawNormalizationOffset > 180.0F) {
               yawNormalizationOffset -= 360.0F;
            }

            while (yawDifference + yawNormalizationOffset < -180.0F) {
               yawNormalizationOffset += 360.0F;
            }

            if (yawNormalizationOffset != 0.0F) {
               reference.setYaw(reference.getYaw() + yawNormalizationOffset);
               reference.setHeadYaw(reference.getHeadYaw() + yawNormalizationOffset);
               reference.lastYaw = reference.lastYaw + yawNormalizationOffset;
               if (reference instanceof ClientPlayerEntity player) {
                  // chat-v4 EntityPlayerSP renderArmYaw (Mojang yBob)
                  player.renderYaw = player.renderYaw + yawNormalizationOffset;
               }
            }

            this.currentYaw = MathUtil.wrapAngleTo180(-yawDifference);
            this.currentPitch = MathUtil.clamp(-pitchDifference, -90.0F, 90.0F);
         }

         this.setComplete(false);
      }

      this.relativeMode = relativeMode;
   }
}
