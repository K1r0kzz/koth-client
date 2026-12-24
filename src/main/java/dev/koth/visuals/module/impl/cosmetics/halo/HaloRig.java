package dev.koth.visuals.module.impl.cosmetics.halo;

import org.joml.Vector3f;

final class HaloRig {
   static final float GAP = 4.0F;
   private static final float BACK = 9.0F;
   private float back = 9.0F;
   private static final float APPEAR = 1.0F;
   private static final float VANISH = 0.55F;
   private float time;
   private float frozen = -1.0F;
   private float presence;
   private float flash;
   private float flourish;
   private float spin;
   private final Vector3f axis = new Vector3f(0.0F, 1.0F, 0.0F);
   private final Vector3f velocity = new Vector3f();
   private final Vector3f target = new Vector3f();
   private boolean settled;
   private float wobbleX;
   private float wobbleZ;
   private float wobbleVX;
   private float wobbleVZ;
   private boolean hurt;
   private int kicks;
   private float rise;
   private double lastX;
   private double lastY;
   private double lastZ;
   private boolean tracked;
   private float windX;
   private float windZ;
   private final Vector3f a = new Vector3f();
   private final Vector3f b = new Vector3f();
   private final Vector3f u = new Vector3f();

   float time() {
      return this.time;
   }

   float presence() {
      return this.presence;
   }

   boolean visible() {
      return this.presence > 0.0F;
   }

   void update(float deltaTime, boolean enabled, HeadPose head, double x, double y, double z, float follow, boolean floats) {
      deltaTime = Math.clamp(deltaTime, 0.0F, 0.1F);
      this.time = this.frozen >= 0.0F ? this.frozen : this.time + deltaTime;
      boolean dying = head != null && head.dying;
      float previousPresence = this.presence;
      if (enabled && !dying) {
         this.presence = Math.min(1.0F, this.presence + deltaTime / 1.0F);
      } else if (!dying) {
         this.presence = Math.max(0.0F, this.presence - deltaTime / 0.55F);
      }

      if (previousPresence < 1.0F && this.presence >= 1.0F) {
         this.flash = 1.0F;
      }

      this.flash = Math.max(0.0F, this.flash - deltaTime / 0.9F);
      this.flourish = Math.max(0.0F, this.flourish - deltaTime / 1.1F);
      this.spin = this.spin + deltaTime * (0.1F + 5.0F * this.flourish * this.flourish);
      if (dying) {
         this.rise += deltaTime;
         if (this.rise > 1.8F) {
            this.presence = 0.0F;
         }
      } else {
         this.rise = 0.0F;
      }

      if (head == null) {
         this.settled = false;
         this.tracked = false;
      } else {
         this.wind(deltaTime, x, y, z);
         if (head.hurt && !this.hurt) {
            float kickDirection = (this.kicks++ & 1) == 0 ? 1.0F : -1.0F;
            this.wobbleVX += 2.0F * kickDirection;
            this.wobbleVZ = this.wobbleVZ + 1.4F * (this.kicks % 3 == 0 ? -kickDirection : kickDirection);
         }

         this.hurt = head.hurt;
         int steps = Math.max(1, (int)Math.ceil(deltaTime / 0.008333334F));
         float step = deltaTime / steps;
         float wobbleFrequency = 16.3F;
         float wobbleDamping = 0.18F;

         for (int i = 0; i < steps; i++) {
            this.wobbleVX = this.wobbleVX + (-wobbleFrequency * wobbleFrequency * this.wobbleX - 2.0F * wobbleDamping * wobbleFrequency * this.wobbleVX) * step;
            this.wobbleVZ = this.wobbleVZ + (-wobbleFrequency * wobbleFrequency * this.wobbleZ - 2.0F * wobbleDamping * wobbleFrequency * this.wobbleVZ) * step;
            this.wobbleX = this.wobbleX + this.wobbleVX * step;
            this.wobbleZ = this.wobbleZ + this.wobbleVZ * step;
         }

         this.aim(head, follow, floats);
         if (!this.settled) {
            this.axis.set(this.target);
            this.velocity.zero();
            this.settled = true;
         } else {
            float aimFrequency = 11.0F;
            float aimDamping = 0.55F;

            for (int j = 0; j < steps; j++) {
               float accelX = aimFrequency * aimFrequency * (this.target.x - this.axis.x) - 2.0F * aimDamping * aimFrequency * this.velocity.x;
               float accelY = aimFrequency * aimFrequency * (this.target.y - this.axis.y) - 2.0F * aimDamping * aimFrequency * this.velocity.y;
               float accelZ = aimFrequency * aimFrequency * (this.target.z - this.axis.z) - 2.0F * aimDamping * aimFrequency * this.velocity.z;
               this.velocity.add(accelX * step, accelY * step, accelZ * step);
               this.axis.add(this.velocity.x * step, this.velocity.y * step, this.velocity.z * step);
            }

            if (this.axis.lengthSquared() < 1.0E-6F) {
               this.axis.set(this.target);
            }

            this.axis.normalize();
         }
      }
   }

   private void aim(HeadPose head, float follow, boolean floats) {
      float baseUpX = 0.0F;
      float baseUpY = 1.0F;
      float baseUpZ = 0.0F;
      if (head.upsideDown || head.pictured) {
         baseUpX = head.bodyUpX;
         baseUpY = head.bodyUpY;
         baseUpZ = head.bodyUpZ;
      }

      float blend = follow * (!head.gliding && !head.swimming ? 1.0F : 0.35F);
      Vector3f up = this.target.set(baseUpX + (head.upX - baseUpX) * blend, baseUpY + (head.upY - baseUpY) * blend, baseUpZ + (head.upZ - baseUpZ) * blend);
      if (up.lengthSquared() < 1.0E-4F) {
         up.set(baseUpX, baseUpY, baseUpZ);
      }

      up.normalize();
      Vector3f forward = this.a.set(head.forwardX, head.forwardY, head.forwardZ);
      forward.sub(up.x * forward.dot(up), up.y * forward.dot(up), up.z * forward.dot(up));
      if (forward.lengthSquared() < 1.0E-4F) {
         forward.set(1.0F, 0.0F, 0.0F);
      }

      forward.normalize();
      Vector3f right = up.cross(forward, this.b).normalize();
      float windStrength = (float)Math.sqrt(this.windX * this.windX + this.windZ * this.windZ);
      float windOffset = Math.min(windStrength * 0.035F, 0.14F);
      float windDirX = windStrength > 0.001F ? -this.windX / windStrength : 0.0F;
      float windDirZ = windStrength > 0.001F ? -this.windZ / windStrength : 0.0F;
      float bobX = floats ? 0.022F * (float)Math.sin(this.time * 0.83F) : 0.0F;
      float bobZ = floats ? 0.018F * (float)Math.sin(this.time * 0.61F + 1.7F) : 0.0F;
      float wobbleOffsetX = this.wobbleX + bobX;
      float wobbleOffsetZ = this.wobbleZ + bobZ;
      up.add(forward.x * wobbleOffsetX + right.x * wobbleOffsetZ + windDirX * windOffset, forward.y * wobbleOffsetX + right.y * wobbleOffsetZ, forward.z * wobbleOffsetX + right.z * wobbleOffsetZ + windDirZ * windOffset)
         .normalize();
   }

   private void wind(float deltaTime, double x, double y, double z) {
      if (this.tracked && !(deltaTime <= 0.0F)) {
         double dx = x - this.lastX;
         double dz = z - this.lastZ;
         this.lastX = x;
         this.lastY = y;
         this.lastZ = z;
         if (dx * dx + dz * dz > 4.0) {
            this.windX = this.windZ = 0.0F;
         } else {
            float smoothing = 1.0F - (float)Math.exp(-deltaTime * 6.0F);
            this.windX = this.windX + ((float)(dx / deltaTime) - this.windX) * smoothing;
            this.windZ = this.windZ + ((float)(dz / deltaTime) - this.windZ) * smoothing;
         }
      } else {
         this.tracked = true;
         this.lastX = x;
         this.lastY = y;
         this.lastZ = z;
         this.windX = this.windZ = 0.0F;
      }
   }

   float place(HeadPose head, HaloDesign haloDesign, float size, float height, boolean floats, HaloShape.Frame frame, HaloShape.Look look) {
      Vector3f vector3f = this.u.set(this.axis);
      Vector3f forward = this.a.set(head.forwardX, head.forwardY, head.forwardZ);
      forward.sub(vector3f.x * forward.dot(vector3f), vector3f.y * forward.dot(vector3f), vector3f.z * forward.dot(vector3f));
      if (forward.lengthSquared() < 1.0E-4F) {
         forward.set(Math.abs(vector3f.x) < 0.9F ? 1.0F : 0.0F, Math.abs(vector3f.x) < 0.9F ? 0.0F : 1.0F, 0.0F);
         forward.sub(vector3f.x * forward.dot(vector3f), vector3f.y * forward.dot(vector3f), vector3f.z * forward.dot(vector3f));
      }

      forward.normalize();
      Vector3f right = vector3f.cross(forward, this.b).normalize();
      float angle = (float)Math.toRadians(this.back);
      float cosAngle = (float)Math.cos(angle);
      float sinAngle = (float)Math.sin(angle);
      float tmpX = vector3f.x * cosAngle - forward.x * sinAngle;
      float tmpY = vector3f.y * cosAngle - forward.y * sinAngle;
      float tmpZ = vector3f.z * cosAngle - forward.z * sinAngle;
      forward.set(forward.x * cosAngle + vector3f.x * sinAngle, forward.y * cosAngle + vector3f.y * sinAngle, forward.z * cosAngle + vector3f.z * sinAngle);
      vector3f.set(tmpX, tmpY, tmpZ);
      if (haloDesign.lean != 0.0F) {
         angle = (float)Math.toRadians(haloDesign.lean);
         cosAngle = (float)Math.cos(angle);
         sinAngle = (float)Math.sin(angle);
         tmpX = vector3f.x * cosAngle + right.x * sinAngle;
         tmpY = vector3f.y * cosAngle + right.y * sinAngle;
         tmpZ = vector3f.z * cosAngle + right.z * sinAngle;
         right.set(right.x * cosAngle - vector3f.x * sinAngle, right.y * cosAngle - vector3f.y * sinAngle, right.z * cosAngle - vector3f.z * sinAngle);
         vector3f.set(tmpX, tmpY, tmpZ);
      }

      look.size = size * Math.clamp(head.halfWidth * 1.12F / 5.2F, 1.0F, 1.45F);
      angle = floats ? 0.45F * (0.5F + 0.5F * (float)Math.sin(this.time * 1.55F)) + 0.1F * (0.5F + 0.5F * (float)Math.sin(this.time * 2.9F + 1.3F)) : 0.0F;
      cosAngle = 4.0F * height + (0.5F + haloDesign.below) * look.size + angle;
      sinAngle = head.reach(vector3f.x, vector3f.y, vector3f.z) + cosAngle * head.px;
      tmpX = head.cx + vector3f.x * sinAngle;
      tmpY = head.cy + vector3f.y * sinAngle;
      tmpZ = head.cz + vector3f.z * sinAngle;
      float alpha = 1.0F;
      if (this.rise > 0.0F) {
         float riseFraction = Math.min(1.0F, this.rise / 1.6F);
         tmpY += (1.0F - (1.0F - riseFraction) * (1.0F - riseFraction)) * 15.0F * head.px;
         alpha = 1.0F - HaloShape.smooth(0.7F, 1.7F, this.rise);
      }

      frame.cx = tmpX;
      frame.cy = tmpY;
      frame.cz = tmpZ;
      frame.basis(forward.x, forward.y, forward.z, vector3f.x, vector3f.y, vector3f.z, right.x, right.y, right.z);
      frame.px = head.px;
      frame.spin = this.spin;
      look.time = this.time;
      look.reveal = this.presence;
      look.flash = this.flash;
      look.flourish = this.flourish;
      return alpha;
   }

   void leanBack(float back) {
      this.back = back;
   }

   void flourish() {
      this.flourish = 1.0F;
   }

   void shiver() {
      this.wobbleVX += 2.0F;
      this.wobbleVZ--;
   }

   void appear() {
      this.presence = 0.0F;
   }

   void freeze(float frozenTime) {
      this.frozen = frozenTime;
      if (frozenTime >= 0.0F) {
         this.time = frozenTime;
      }
   }
}
