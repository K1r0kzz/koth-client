// Adapted from the KOTH Wings implementation for Fabric 1.21.11.
package dev.koth.module.visual.wings;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.math.Vec3d;
import dev.koth.client.KothClient;
import org.jspecify.annotations.Nullable;

public final class WingAnimationController {
   private static final float SPRING_STEP = 0.004166667F;
   private static final float TAU = (float) (Math.PI * 2);
   private final WingAnimationController.WingSpringChannel spreadSpring = new WingAnimationController.WingSpringChannel(
      7.5F, 0.72F
   );
   private final WingAnimationController.WingSpringChannel rollSpring = new WingAnimationController.WingSpringChannel(
      10.0F, 0.55F
   );
   private final WingAnimationController.WingSpringChannel yawSpring = new WingAnimationController.WingSpringChannel(
      7.0F, 0.8F
   );
   private final WingAnimationController.WingSpringChannel pitchSpring = new WingAnimationController.WingSpringChannel(
      6.0F, 0.9F
   );
   private final WingAnimationController.WingSpringChannel camberSpring = new WingAnimationController.WingSpringChannel(
      6.0F, 0.9F
   );
   private final WingAnimationController.WingSpringChannel turnSpring = new WingAnimationController.WingSpringChannel(
      9.0F, 0.42F
   );
   private float flapPhase;
   private float flapStrength;
   private float flapFrequency = 2.4F;
   private float flapTimeRemaining;
   private float requestedFlapStrength;
   private float impactFlutter;
   private float airflowFlutter;
   private float elapsedTime;
   private float airTime;
   private float fallTime;
   private boolean wasOnGround = true;
   private boolean wasHurt;
   private boolean springsInitialized;
   private float previousBodyYaw;
   private float smoothedYawRate;
   private double previousX;
   private double previousY;
   private double previousZ;
   private float estimatedVelocityX;
   private float estimatedVelocityY;
   private float estimatedVelocityZ;
   private long lastUpdateNanos;
   private WingAnimationController.@Nullable WingAction activeAction;
   private float actionTimeRemaining;
   private @Nullable WingPose heldPose;
   private float frozenTime = -1.0F;
   public final WingPose firstWingPose = new WingPose();
   public final WingPose secondWingPose = new WingPose();

   public float time() {
      return this.frozenTime >= 0.0F ? this.frozenTime : this.elapsedTime;
   }

   public void act(WingAnimationController.WingAction action, float duration) {
      this.activeAction = action;
      this.actionTimeRemaining = duration;
      if (action == WingAnimationController.WingAction.FLAP) {
         this.startFlap(2.6F, 1.0F, duration);
      }
   }

   public void hold(@Nullable WingPose pose) {
      this.heldPose = pose;
   }

   public void freeze(float time) {
      this.frozenTime = time;
   }

   public boolean update(PlayerEntityRenderState renderState, @Nullable Entity entity, KothWings.Options settings, boolean exaggeratedMotion) {
      long nowNanos = System.nanoTime();
      float elapsedSeconds = this.lastUpdateNanos == 0L ? 1.0F : (float)(nowNanos - this.lastUpdateNanos) / 1.0E9F;
      if (this.lastUpdateNanos != 0L && elapsedSeconds < 5.0E-4F) {
         return false;
      }

      this.lastUpdateNanos = nowNanos;
      boolean resetSprings = !this.springsInitialized || elapsedSeconds > 0.5F;
      float deltaSeconds = Math.min(elapsedSeconds, 0.1F);
      this.elapsedTime += deltaSeconds;
      boolean onGround = entity == null || entity.isOnGround();
      boolean creativeFlight = entity instanceof ClientPlayerEntity clientPlayer && clientPlayer.getAbilities().flying;
      Vec3d velocity = entity == null ? Vec3d.ZERO : entity.getVelocity();
      if (!(entity instanceof ClientPlayerEntity)) {
         if (!resetSprings && deltaSeconds > 0.0F) {
            this.estimatedVelocityX = (float)((renderState.x - this.previousX) / deltaSeconds / 20.0);
            this.estimatedVelocityY = (float)((renderState.y - this.previousY) / deltaSeconds / 20.0);
            this.estimatedVelocityZ = (float)((renderState.z - this.previousZ) / deltaSeconds / 20.0);
         }

         velocity = new Vec3d(this.estimatedVelocityX, this.estimatedVelocityY, this.estimatedVelocityZ);
      }

      this.previousX = renderState.x;
      this.previousY = renderState.y;
      this.previousZ = renderState.z;
      float verticalSpeed = (float)velocity.y;
      float horizontalSpeed = (float)Math.hypot(velocity.x, velocity.z);
      boolean gliding = renderState.isGliding;
      boolean inWater = renderState.touchingWater || renderState.isSwimming;
      boolean restrictedPose = renderState.hasVehicle || (entity != null && entity.getPose() == EntityPose.SLEEPING) || (entity != null && entity.getPose() == EntityPose.SPIN_ATTACK);
      boolean hurt = renderState.hurt;
      float bodyYaw = (float)Math.toRadians(renderState.bodyYaw);
      if (!resetSprings && deltaSeconds > 0.0F) {
         float yawDelta = wrapRadians(bodyYaw - this.previousBodyYaw);
         this.smoothedYawRate = this.smoothedYawRate + (yawDelta / deltaSeconds - this.smoothedYawRate) * Math.min(1.0F, deltaSeconds * 12.0F);
      }

      this.previousBodyYaw = bodyYaw;
      if (!onGround && !gliding && !inWater && !creativeFlight) {
         if (this.wasOnGround && verticalSpeed > 0.1F && settings.flapOnJump()) {
            float jumpFlapFrequency = exaggeratedMotion ? 9.5F : 2.5F;
            float jumpFlapStrength = exaggeratedMotion ? 0.45F : 0.9F;
            float jumpFlapDuration = 0.78F;
            float requestedStrength = jumpFlapStrength;
            float requestedFrequency = jumpFlapFrequency;
            this.startFlap(requestedFrequency, requestedStrength, jumpFlapDuration);
         }

         this.airTime += deltaSeconds;
         this.fallTime = verticalSpeed < -0.18F ? this.fallTime + deltaSeconds : Math.max(0.0F, this.fallTime - deltaSeconds * 2.0F);
      } else {
         if (!this.wasOnGround && onGround && this.airTime > 0.25F) {
            this.rollSpring.velocity -= 2.2F;
            this.impactFlutter = Math.max(this.impactFlutter, 0.45F);
         }

         this.airTime = 0.0F;
         this.fallTime = 0.0F;
      }

      this.wasOnGround = onGround;
      if (hurt && !this.wasHurt) {
         this.impactFlutter = 1.0F;
         this.spreadSpring.velocity += 2.4F;
      }

      this.wasHurt = hurt;
      boolean restsOpen = settings.restsOpen();
      float restOpenBlend = restsOpen ? 1.0F : 0.0F;
      float restSpread = 0.8F * restOpenBlend;
      float restRoll = lerp(0.04F, 0.22F, restOpenBlend);
      float restYaw = lerp(0.45F, 0.3F, restOpenBlend);
      float targetPitch = lerp(0.24F, 0.1F, restOpenBlend);
      float targetCamber = lerp(2.0F, 3.2F, restOpenBlend);
      float animationTime = this.elapsedTime;
      restSpread += (0.035F + 0.045F * restOpenBlend) * (float)Math.sin(animationTime * 1.2F);
      restRoll += 0.03F * (float)Math.sin(animationTime * 1.2F + 0.6F);
      float walkingBlend = clamp01(horizontalSpeed / 0.22F) * (onGround ? 1 : 0);
      float targetYaw = restYaw + 0.14F * walkingBlend;
      float targetSpread = restSpread - 0.25F * walkingBlend * restOpenBlend;
      float targetRoll = restRoll + 0.05F * walkingBlend * (float)Math.sin(renderState.limbSwingAnimationProgress * 0.6662F * 2.0F);
      if (renderState.isInSneakingPose) {
         targetSpread = 0.0F;
         targetYaw = 0.58F;
         targetRoll = 0.0F;
         targetCamber = 0.8F;
      }

      if (inWater || restrictedPose) {
         targetSpread = 0.0F;
         targetYaw = 0.62F;
         targetRoll = -0.02F;
         targetPitch = inWater ? 0.25F : 0.04F;
         targetCamber = 0.8F;
      }

      float flightFlapStrength = 0.0F;
      if (creativeFlight && !gliding) {
         targetSpread = 1.0F;
         targetPitch = 0.42F;
         targetYaw = 0.24F;
         targetRoll = 0.1F;
         targetCamber = 3.6F;
         flightFlapStrength = 0.42F + clamp01(verticalSpeed / 0.4F) * 0.4F;
         this.flapFrequency = 1.5F + clamp01(verticalSpeed / 0.4F) * 0.9F;
      }

      if (!onGround && !creativeFlight && !gliding && !inWater && this.airTime > 0.0F) {
         float airborneBlend = smoothstep(this.airTime / 0.14F);
         targetSpread = lerp(targetSpread, 1.0F, airborneBlend);
         targetPitch = lerp(targetPitch, 0.22F, airborneBlend);
         targetYaw = lerp(targetYaw, 0.22F, airborneBlend);
         targetRoll = lerp(targetRoll, 0.16F, airborneBlend);
         targetCamber = lerp(targetCamber, 3.4F, airborneBlend);
      }

      if (this.fallTime > 0.3F) {
         float fallBlend = smoothstep((this.fallTime - 0.3F) / 0.45F);
         float fallRoll = clamp01(-verticalSpeed / 1.2F) * 0.3F;
         targetSpread = lerp(targetSpread, 1.0F, fallBlend);
         targetPitch = lerp(targetPitch, 1.0F, fallBlend);
         targetYaw = lerp(targetYaw, 0.3F, fallBlend);
         targetRoll = lerp(targetRoll, 0.26F + fallRoll + 0.1F * (float)Math.sin(animationTime * 2.3F), fallBlend);
         targetCamber = lerp(targetCamber, 4.0F, fallBlend);
         this.airflowFlutter = Math.max(this.airflowFlutter, fallBlend * clamp01(-verticalSpeed / 1.5F));
      }

      float diveBlend = 0.0F;
      if (gliding) {
         float glideBlend = renderState.getGlidingProgress();
         diveBlend = clamp01((renderState.pitch - 10.0F) / 60.0F);
         float climbBlend = clamp01(-renderState.pitch / 45.0F);
         targetSpread = lerp(targetSpread, 1.0F - 0.18F * diveBlend, glideBlend);
         targetPitch = lerp(targetPitch, 0.02F, glideBlend);
         targetRoll = lerp(targetRoll, -0.3F - 0.42F * diveBlend, glideBlend);
         targetYaw = lerp(targetYaw, 0.32F - 0.08F * climbBlend, glideBlend);
         targetCamber = lerp(targetCamber, 2.6F, glideBlend);
         flightFlapStrength = Math.max(flightFlapStrength, glideBlend * (0.18F + 0.55F * climbBlend));
         this.flapFrequency = 1.4F + 0.6F * climbBlend;
         this.airflowFlutter = Math.max(this.airflowFlutter, glideBlend * clamp01((horizontalSpeed - 0.6F) / 1.4F));
      }

      if (this.activeAction != null) {
         this.actionTimeRemaining -= deltaSeconds;
         switch (this.activeAction) {
            case SPREAD:
               targetSpread = 1.0F;
               targetPitch = 0.1F;
               targetYaw = 0.26F;
               targetRoll = 0.22F + 0.04F * (float)Math.sin(animationTime * 1.3F);
               targetCamber = 3.4F;
               break;
            case FLAP:
               targetSpread = 1.0F;
               targetPitch = 0.18F;
               targetYaw = 0.24F;
               targetRoll = 0.14F;
               targetCamber = 3.4F;
               break;
            case GLIDE:
               targetSpread = 1.0F;
               targetPitch = 1.0F;
               targetYaw = 0.3F;
               targetRoll = 0.3F + 0.1F * (float)Math.sin(animationTime * 2.3F);
               targetCamber = 4.0F;
               break;
            case FOLD:
               targetSpread = 0.0F;
               targetYaw = 0.45F;
               targetRoll = 0.04F;
               targetPitch = 0.24F;
               targetCamber = 2.0F;
         }

         if (this.actionTimeRemaining <= 0.0F) {
            this.activeAction = null;
         }
      }

      if (exaggeratedMotion) {
         targetSpread = Math.max(targetSpread, 0.55F + 0.12F * (float)Math.sin(animationTime * 1.3F));
         targetRoll += 0.05F * (float)Math.sin(animationTime * 1.3F + 1.1F);
         targetPitch = Math.min(targetPitch, 0.35F);
         if (!onGround && !inWater || creativeFlight) {
            flightFlapStrength = Math.max(flightFlapStrength, 0.3F);
            this.flapFrequency = 9.5F;
         }
      }

      float turnOffset = clampTurnOffset(-this.smoothedYawRate * 0.07F) * (gliding ? 0.3F : 1.0F);
      if (resetSprings) {
         this.spreadSpring.snap(targetSpread);
         this.rollSpring.snap(targetRoll);
         this.yawSpring.snap(targetYaw);
         this.pitchSpring.snap(targetPitch);
         this.camberSpring.snap(targetCamber);
         this.turnSpring.snap(0.0F);
         this.springsInitialized = true;
      } else {
         for (float springTimeRemaining = deltaSeconds; springTimeRemaining > 1.0E-5F; springTimeRemaining -= 0.004166667F) {
            float springStep = Math.min(0.004166667F, springTimeRemaining);
            this.spreadSpring.step(targetSpread, springStep);
            this.rollSpring.step(targetRoll, springStep);
            this.yawSpring.step(targetYaw, springStep);
            this.pitchSpring.step(targetPitch, springStep);
            this.camberSpring.step(targetCamber, springStep);
            this.turnSpring.step(turnOffset, springStep);
         }
      }

      if (this.flapTimeRemaining > 0.0F) {
         this.flapTimeRemaining -= deltaSeconds;
      }

      float targetFlapStrength = Math.max(this.flapTimeRemaining > 0.0F ? this.requestedFlapStrength : 0.0F, flightFlapStrength);
      this.flapStrength = this.flapStrength + (targetFlapStrength - this.flapStrength) * (1.0F - (float)Math.exp(-deltaSeconds * (targetFlapStrength > this.flapStrength ? 14 : 4)));
      this.flapPhase = (this.flapPhase + deltaSeconds * this.flapFrequency * (float) (Math.PI * 2)) % (float) (Math.PI * 2);
      float flapWave = (float)Math.sin(this.flapPhase + 0.42F * Math.sin(this.flapPhase));
      float flapCosine = (float)Math.cos(this.flapPhase);
      this.impactFlutter = this.impactFlutter * (float)Math.exp(-deltaSeconds * 7.0F);
      this.airflowFlutter = this.airflowFlutter * (float)Math.exp(-deltaSeconds * 3.0F);
      float wingSize = settings.size();

      for (int wingIndex = 0; wingIndex < 2; wingIndex++) {
         WingPose pose = wingIndex == 0 ? this.firstWingPose : this.secondWingPose;
         float sideTurnOffset = wingIndex == 0 ? this.turnSpring.value : -this.turnSpring.value;
         pose.spread = clamp01(
            this.spreadSpring.value - 0.06F * this.flapStrength * Math.max(0.0F, flapWave));
         pose.pitch = this.pitchSpring.value;
         pose.camber = this.camberSpring.value;
         if (gliding) {
            pose.roll = this.rollSpring.value;
            pose.yaw = this.yawSpring.value + sideTurnOffset + this.flapStrength * 0.5F * flapWave;
         } else {
            pose.roll = this.rollSpring.value + this.flapStrength * 0.62F * flapWave;
            pose.yaw = this.yawSpring.value + sideTurnOffset;
         }

         pose.featherTwist = this.flapStrength * 0.6F * flapCosine - 0.1F * diveBlend;
         pose.featherFlex = this.flapStrength * 0.5F * Math.max(0.0F, -flapCosine) + 0.4F * this.airflowFlutter;
         pose.impactFlutter = this.impactFlutter;
         pose.airflowFlutter = this.airflowFlutter;
         pose.scale = wingSize;
         if (this.heldPose != null) {
            pose.set(this.heldPose);
            pose.scale = wingSize;
         }
      }

      return true;
   }

   private void startFlap(float frequency, float strength, float duration) {
      this.flapFrequency = frequency;
      this.requestedFlapStrength = strength;
      this.flapTimeRemaining = duration;
      if (this.flapStrength < 0.2F) {
         this.flapPhase = (float)(-Math.PI / 2);
      }
   }

   private static float wrapRadians(float angle) {
      angle %= TAU;
      return angle > Math.PI ? angle - TAU : (angle < -Math.PI ? angle + TAU : angle);
   }

   private static float clamp01(float value) {
      return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
   }

   private static float clampTurnOffset(float value) {
      return value < -0.5F ? -0.5F : Math.min(value, 0.5F);
   }

   private static float smoothstep(float value) {
      value = clamp01(value);
      return value * value * (3.0F - 2.0F * value);
   }

   private static float lerp(float start, float end, float blend) {
      return start + (end - start) * blend;
   }

   public enum WingAction {
      SPREAD,
      FLAP,
      GLIDE,
      FOLD
   }

   private static final class WingSpringChannel {
      public final float angularFrequency;
      public final float dampingRatio;
      public float value;
      public float velocity;

      public WingSpringChannel(float angularFrequency, float dampingRatio) {
         this.angularFrequency = angularFrequency;
         this.dampingRatio = dampingRatio;
      }

      public void step(float target, float deltaSeconds) {
         float acceleration = this.angularFrequency * this.angularFrequency * (target - this.value) - 2.0F * this.dampingRatio * this.angularFrequency * this.velocity;
         this.velocity += acceleration * deltaSeconds;
         this.value = this.value + this.velocity * deltaSeconds;
      }

      public void snap(float target) {
         this.value = target;
         this.velocity = 0.0F;
      }
   }
}
