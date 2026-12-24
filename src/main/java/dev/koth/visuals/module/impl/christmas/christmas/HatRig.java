package dev.koth.visuals.module.impl.christmas.christmas;

import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.math.MathHelper;

final class HatRig {
   float leanX;
   float leanZ;
   private float speedX;
   private float speedZ;
   private float droop = 1.0F;
   private float droopSpeed;
   float bob;
   private float bobSpeed;
   float time;
   private long last;
   private boolean started;
   private HatDesign design = HatDesign.SANTA;
   private float lastYaw;
   private float lastPitch;
   private double lastX;
   private double lastY;
   private double lastZ;
   private float velX;
   private float velY;
   private float velZ;
   private float turn;
   private float nod;

   boolean update(PlayerEntityRenderState state, boolean moving, HatDesign design) {
      long now = System.nanoTime();
      float deltaTime = (float)(now - this.last) / 1.0E9F;
      if (this.started && deltaTime < 8.0E-4F && design == this.design) {
         return false;
      } else {
         this.last = now;
         float lastYaw = state.bodyYaw + state.relativeHeadYaw;
         float pitch = state.pitch;
         double dx = state.x - this.lastX;
         double dy = state.y - this.lastY;
         double dz = state.z - this.lastZ;
         boolean teleported = dx * dx + dy * dy + dz * dz > 16.0;
         if (this.started && design == this.design && !(deltaTime > 0.5F) && !teleported) {
            deltaTime = Math.min(deltaTime, 0.05F);
            this.time += deltaTime;
            float smoothing = 1.0F - (float)Math.exp(-deltaTime * 18.0F);
            this.velX = this.velX + ((float)(dx / deltaTime) - this.velX) * smoothing;
            this.velY = this.velY + ((float)(dy / deltaTime) - this.velY) * smoothing;
            this.velZ = this.velZ + ((float)(dz / deltaTime) - this.velZ) * smoothing;
            this.turn = this.turn + ((float)Math.toRadians(MathHelper.wrapDegrees(lastYaw - this.lastYaw)) / deltaTime - this.turn) * smoothing;
            this.nod = this.nod + ((float)Math.toRadians(pitch - this.lastPitch) / deltaTime - this.nod) * smoothing;
            this.lastX = state.x;
            this.lastY = state.y;
            this.lastZ = state.z;
            this.lastYaw = lastYaw;
            this.lastPitch = pitch;
            float clampedVelX = clamp(this.velX, 12.0F);
            float clampedVelY = clamp(this.velY, 30.0F);
            float clampedVelZ = clamp(this.velZ, 12.0F);
            float clampedTurn = clamp(this.turn, 14.0F);
            float clampedNod = clamp(this.nod, 10.0F);
            double yawRadians = Math.toRadians(lastYaw);
            float swayX = (float)(-Math.sin(yawRadians) * clampedVelX + Math.cos(yawRadians) * clampedVelZ);
            float swayZ = (float)(-Math.cos(yawRadians) * clampedVelX - Math.sin(yawRadians) * clampedVelZ);
            boolean cone = design.cone();
            float swayScale = cone ? 1.0F : (design == HatDesign.BEANIE ? 0.45F : 0.18F);
            float droopTarget = moving ? Math.max(0.3F, Math.min(1.5F, 1.0F + clampedVelY * 0.085F)) : 1.0F;
            float targetLeanX = this.restX(pitch) * this.droop;
            float targetLeanZ = this.restZ(pitch) * this.droop;
            if (moving) {
               targetLeanZ += (swayX * 0.11F + clampedNod * 0.09F) * swayScale;
               targetLeanX += (-swayZ * 0.11F + clampedTurn * 0.15F) * swayScale;
            }

            targetLeanX = Math.max(-2.0F, Math.min(2.0F, targetLeanX));
            targetLeanZ = Math.max(-1.6F, Math.min(2.4F, targetLeanZ));
            float bobTarget = moving ? Math.max(-1.6F, Math.min(1.6F, clampedVelY * 0.22F)) : 0.0F;
            if (!moving) {
               this.leanX = targetLeanX;
               this.leanZ = targetLeanZ;
               this.droop = 1.0F;
               this.bob = 0.0F;
               return true;
            } else {
               float leanStiffness = cone ? 46.0F : (design == HatDesign.BEANIE ? 90.0F : 150.0F);
               float leanDamping = cone ? 3.6F : (design == HatDesign.BEANIE ? 5.2F : 9.0F);
               int steps = Math.max(1, (int)Math.ceil(deltaTime * 120.0F));
               float step = deltaTime / steps;

               for (int i = 0; i < steps; i++) {
                  this.speedX = this.speedX + (leanStiffness * (targetLeanX - this.leanX) - leanDamping * this.speedX) * step;
                  this.speedZ = this.speedZ + (leanStiffness * (targetLeanZ - this.leanZ) - leanDamping * this.speedZ) * step;
                  this.leanX = this.leanX + this.speedX * step;
                  this.leanZ = this.leanZ + this.speedZ * step;
                  this.droopSpeed = this.droopSpeed + (60.0F * (droopTarget - this.droop) - 6.0F * this.droopSpeed) * step;
                  this.droop = this.droop + this.droopSpeed * step;
                  this.bobSpeed = this.bobSpeed + (110.0F * (bobTarget - this.bob) - 7.0F * this.bobSpeed) * step;
                  this.bob = this.bob + this.bobSpeed * step;
               }

               return true;
            }
         } else {
            this.started = true;
            this.design = design;
            this.velX = this.velY = this.velZ = this.turn = this.nod = 0.0F;
            this.lastX = state.x;
            this.lastY = state.y;
            this.lastZ = state.z;
            this.lastYaw = lastYaw;
            this.lastPitch = pitch;
            this.droop = 1.0F;
            this.droopSpeed = this.speedX = this.speedZ = this.bob = this.bobSpeed = 0.0F;
            this.leanX = this.restX(pitch);
            this.leanZ = this.restZ(pitch);
            return true;
         }
      }
   }

   private float restX(float pitch) {
      return switch (this.design) {
         case SANTA -> 0.5F;
         case FROST -> -0.45F;
         case ELF -> 0.16F;
         default -> 0.0F;
      };
   }

   private float restZ(float pitch) {
      float sinPitch = -((float)Math.sin(Math.toRadians(pitch)));

      return switch (this.design) {
         case SANTA -> 1.45F + sinPitch * 0.85F;
         case FROST -> 1.35F + sinPitch * 0.85F;
         case ELF -> 1.05F + sinPitch * 0.75F;
         case BEANIE -> sinPitch * 0.35F;
         default -> sinPitch * 0.06F;
      };
   }

   void kick(float impulseX, float impulseZ, float impulseDroop) {
      this.speedX += impulseX;
      this.speedZ += impulseZ;
      this.droopSpeed += impulseDroop;
      this.bobSpeed += impulseDroop * 9.0F;
   }

   private static float clamp(float angle, float limit) {
      return Math.max(-limit, Math.min(limit, angle));
   }
}
