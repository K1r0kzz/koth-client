package dev.koth.visuals.module.impl.cosmetics.knives;

import java.util.Arrays;
import java.util.random.RandomGenerator;
import org.joml.Vector3f;

public final class KnifeAnimator {
   private static final int N = 18;
   private static final float WALK = 4.3F;
   private final KnifeMoves moves;
   private final float[] rest;
   private KnifeClip clip;
   private float time;
   private float rate = 1.0F;
   private boolean fresh;
   private final float[] base = new float[18];
   private final float[] pose = new float[18];
   private final float[] velocity = new float[18];
   private final float[] off = new float[18];
   private final float[] offV = new float[18];
   private final float[] start = new float[18];
   private final float[] startV = new float[18];
   private float omega = 30.0F;
   public final float[] out = new float[18];
   private float clock;
   private float walking;
   private float sprinting;
   private float crouching;
   private float lookX;
   private float lookXv;
   private float lookY;
   private float lookYv;
   private float bump;
   private float bumpV;
   private float flinch;
   private float flinchV;
   private float falling;
   private float lastYaw = Float.NaN;
   private float lastPitch;
   private boolean wasGround = true;
   private final Vector3f elbow = new Vector3f();
   private final Vector3f elbowV = new Vector3f();
   private final float[] released = new float[18];
   private final float[] caught = new float[18];
   private KnifeClip.Keyframe flying;
   private final float[] letGo = new float[18];
   private final RandomGenerator random;

   public KnifeAnimator(KnifeMoves moves, RandomGenerator random) {
      this.moves = moves;
      this.rest = moves.rig.rest();
      this.random = random;
      this.reset();
   }

   public KnifeMoves moves() {
      return this.moves;
   }

   public void reset() {
      this.clip = null;
      this.time = 0.0F;
      System.arraycopy(this.rest, 0, this.base, 0, 18);
      System.arraycopy(this.rest, 0, this.pose, 0, 18);
      System.arraycopy(this.rest, 0, this.out, 0, 18);
      Arrays.fill(this.velocity, 0.0F);
      Arrays.fill(this.off, 0.0F);
      Arrays.fill(this.offV, 0.0F);
      this.lookX = this.lookXv = this.lookY = this.lookYv = this.bump = this.bumpV = this.flinch = this.flinchV = 0.0F;
      this.lastYaw = Float.NaN;
      this.elbow.zero();
      this.elbowV.zero();
      this.flying = null;
   }

   public KnifeRig.HandRig solve(boolean slim, float size, KnifeRig.HandRig handRig) {
      KnifeRig rig = this.moves.rig;
      KnifeClip.Keyframe flying = this.clip == null ? null : this.clip.flight(this.time);
      if (flying == null) {
         this.flying = null;
         return rig.solve(this.out, slim, size, handRig, this.elbow, null, 0.0F, null, null);
      } else {
         if (flying != this.flying) {
            this.flying = flying;

            for (int i = 0; i < 18; i++) {
               this.letGo[i] = this.out[i] - this.base[i];
            }
         }

         float progress = flying.progress(this.time);
         float smooth = smooth((progress - 0.55F) / 0.45F);
         this.clip.sample(flying.from(), this.released);
         this.clip.sample(flying.to(), this.caught);

         for (int j = 0; j < 18; j++) {
            float offset = this.out[j] - this.base[j];
            this.released[j] = this.released[j] + this.letGo[j];
            this.caught[j] = this.caught[j] + (this.letGo[j] + (offset - this.letGo[j]) * smooth);
         }

         return rig.solve(this.out, slim, size, handRig, this.elbow, flying, progress, this.released, this.caught);
      }
   }

   private static float smooth(float progress) {
      progress = Math.clamp(progress, 0.0F, 1.0F);
      return progress * progress * (3.0F - 2.0F * progress);
   }

   public void play(KnifeClip clip, float rate, float fadeTime) {
      clip.sample(0.0F, this.start);
      clip.sample(0.004166667F, this.startV);

      for (int i = 0; i < 18; i++) {
         this.startV[i] = (this.startV[i] - this.start[i]) * 240.0F;
      }

      if (fadeTime <= 0.0F) {
         System.arraycopy(this.start, 0, this.pose, 0, 18);
         System.arraycopy(this.startV, 0, this.velocity, 0, 18);
         Arrays.fill(this.off, 0.0F);
         Arrays.fill(this.offV, 0.0F);
      } else {
         this.retarget(fadeTime);
      }

      this.clip = clip;
      this.time = 0.0F;
      this.rate = rate;
      this.fresh = true;
   }

   public void stop(float fadeTime) {
      System.arraycopy(this.rest, 0, this.start, 0, 18);
      Arrays.fill(this.startV, 0.0F);
      this.retarget(fadeTime);
      this.clip = null;
   }

   private void retarget(float fadeTime) {
      for (int i = 0; i < 18; i++) {
         if (RigChannel.stepped(i)) {
            this.off[i] = this.offV[i] = 0.0F;
         } else {
            float gap = this.pose[i] - this.start[i];
            this.off[i] = RigChannel.turn(i) ? RigChannel.nearest(gap) : gap;
            this.offV[i] = this.velocity[i] - this.startV[i];
         }
      }

      this.omega = 4.74F / Math.max(0.02F, fadeTime);
   }

   public void seek(float target) {
      if (this.clip != null) {
         this.time = Math.clamp(target, 0.0F, this.clip.length - 0.001F);
         this.clip.sample(this.time, this.pose);
         Arrays.fill(this.off, 0.0F);
         Arrays.fill(this.offV, 0.0F);
         Arrays.fill(this.velocity, 0.0F);
         this.fresh = false;
      }
   }

   public KnifeClip clip() {
      return this.clip;
   }

   public float time() {
      return this.time;
   }

   public boolean playing() {
      return this.clip != null;
   }

   public void update(KnifeAnimator.AnimatorInput in, KnifeAnimator.FrameListener sounds) {
      float dt = Math.max(0.0F, in.dt);
      if (this.clip != null) {
         float time = this.time;
         this.time = this.time + dt * this.rate;

         for (KnifeClip.SoundCue sound : this.clip.sounds) {
            if ((sound.time() > time || this.fresh && sound.time() <= 0.0F) && sound.time() <= this.time && sounds != null) {
               sounds.play(sound.name(), sound.volume(), sound.pitch());
            }
         }

         this.fresh = false;
         if (this.time >= this.clip.length) {
            this.stop(0.22F);
         }
      }

      if (this.clip != null) {
         this.clip.sample(this.time, this.base);
      } else {
         System.arraycopy(this.rest, 0, this.base, 0, 18);
      }

      float decay = (float)Math.exp(-this.omega * dt);

      for (int i = 0; i < 18; i++) {
         if (dt > 0.0F) {
            float offset = this.off[i];
            float offsetSpeed = this.offV[i];
            float omega = offsetSpeed + this.omega * offset;
            this.off[i] = (offset + omega * dt) * decay;
            this.offV[i] = (offsetSpeed - this.omega * omega * dt) * decay;
         }

         float position = this.base[i] + this.off[i];
         if (dt > 0.0F) {
            float change = position - this.pose[i];
            this.velocity[i] = (RigChannel.turn(i) ? RigChannel.nearest(change) : change) / dt;
         }

         this.pose[i] = position;
         this.out[i] = position;
      }

      this.life(in, dt);
      this.follow(dt);
   }

   private void follow(float dt) {
      KnifeRig rig = this.moves.rig;
      if (!(dt <= 0.0F) && rig.elbow.lengthSquared() != 0.0F) {
         float[] position = new float[]{this.elbow.x, this.elbow.y, this.elbow.z};
         float[] speed = new float[]{this.elbowV.x, this.elbowV.y, this.elbowV.z};
         float[] goal = new float[]{rig.elbow.x, rig.elbow.y, rig.elbow.z};

         for (int i = 0; i < 3; i++) {
            float[] spring = spring(position[i], speed[i], goal[i] * this.out[0 + i], rig.elbowHz, rig.elbowZeta, dt);
            position[i] = spring[0];
            speed[i] = spring[1];
         }

         this.elbow.set(position[0], position[1], position[2]);
         this.elbowV.set(speed[0], speed[1], speed[2]);
      }
   }

   private void life(KnifeAnimator.AnimatorInput in, float dt) {
      float[] out = this.out;
      this.clock += dt;
      boolean hasClip = this.clip != null && this.clip.sort.ordinal() >= KnifeClip.ClipKind.SLASH.ordinal();
      float damp = hasClip ? 0.35F : 1.0F;
      float cadence = this.clip != null && this.clip.sort == KnifeClip.ClipKind.WALK ? 0.5F : 1.0F;
      float sway = Math.max(0.0F, in.sway);
      double angle = this.clock * 2.0F * Math.PI * 0.22;
      out[1] += 0.0035F * (float)Math.sin(angle);
      out[4] += 0.9F * (float)Math.sin(angle - 0.8);
      out[3] += 0.7F * (float)Math.sin(this.clock * 2.0F * Math.PI * 0.09 + 1.3);
      out[5] += 0.5F * (float)Math.sin(this.clock * 2.0F * Math.PI * 0.13 + 0.4);
      float speed = in.ground ? Math.min(1.5F, in.speed / 4.3F) : 0.0F;
      this.walking = approach(this.walking, speed, 7.0F, dt);
      this.sprinting = approach(this.sprinting, in.sprint && speed > 0.5F ? 1.0F : 0.0F, 5.0F, dt);
      this.crouching = approach(this.crouching, in.crouch ? 1.0F : 0.0F, 9.0F, dt);
      float walking = this.walking * sway * damp * (1.0F + 0.35F * this.sprinting);
      if (walking > 1.0E-4F) {
         double lifeAngle = in.walk * Math.PI;
         float sin = (float)(-Math.sin(lifeAngle));
         out[0] += walking * 0.042F * sin;
         out[1] += walking * (0.014F - 0.03F * (float)Math.abs(Math.cos(lifeAngle)));
         out[2] += walking * 0.009F * (float)Math.cos(2.0 * lifeAngle);
         out[3] += walking * cadence * 8.0F * sin;
         out[5] += walking * cadence * 10.0F * (float)(-Math.sin(lifeAngle - 0.9));
         out[4] += walking * cadence * 3.5F * ((float)Math.abs(Math.cos(lifeAngle - 0.4)) - 0.5F);
      }

      float sprinting = this.sprinting * sway;
      out[1] -= 0.03F * sprinting;
      out[0] += 0.015F * sprinting;
      out[4] -= 10.0F * sprinting;
      out[3] += 6.0F * sprinting;
      float crouching = this.crouching;
      out[1] -= 0.018F * crouching;
      out[2] += 0.02F * crouching;
      if (!Float.isNaN(this.lastYaw) && dt > 0.0F) {
         float deltaLastYaw = this.lastYaw - in.yaw;
         deltaLastYaw -= 360.0F * Math.round(deltaLastYaw / 360.0F);
         float deltaPitch = in.pitch - this.lastPitch;
         float lifeDeltaLastYaw = Math.clamp(deltaLastYaw / dt * 1.0E-4F, -0.04F, 0.04F) * sway;
         float lifeDeltaPitch = Math.clamp(deltaPitch / dt * 8.0E-5F, -0.03F, 0.03F) * sway;
         float[] spring = spring(this.lookX, this.lookXv, lifeDeltaLastYaw, 11.0F, 0.42F, dt);
         this.lookX = spring[0];
         this.lookXv = spring[1];
         float[] lifeSpring = spring(this.lookY, this.lookYv, lifeDeltaPitch, 11.0F, 0.42F, dt);
         this.lookY = lifeSpring[0];
         this.lookYv = lifeSpring[1];
      }

      this.lastYaw = in.yaw;
      this.lastPitch = in.pitch;
      float lookX = this.lookX * (hasClip ? 0.5F : 1.0F);
      float lookY = this.lookY * (hasClip ? 0.5F : 1.0F);
      out[0] += lookX;
      out[1] += lookY;
      out[3] += lookX * 140.0F;
      out[5] -= lookX * 60.0F;
      out[4] += lookY * 120.0F;
      if (!in.ground) {
         this.falling = Math.max(this.falling, -in.vy);
      }

      if (this.wasGround && !in.ground && in.vy > 0.5F) {
         this.bumpV -= 0.22F * sway;
      }

      if (!this.wasGround && in.ground) {
         this.bumpV = this.bumpV - Math.clamp(this.falling * 0.03F, 0.05F, 0.45F) * sway;
         this.falling = 0.0F;
      }

      this.wasGround = in.ground;
      if (in.hurt) {
         this.flinchV = this.flinchV + (this.random.nextBoolean() ? 1 : -1) * 0.25F;
         this.bumpV -= 0.12F;
      }

      float[] spring = spring(this.bump, this.bumpV, 0.0F, 13.0F, 0.5F, dt);
      this.bump = spring[0];
      this.bumpV = spring[1];
      float[] lifeSpring = spring(this.flinch, this.flinchV, 0.0F, 10.0F, 0.45F, dt);
      this.flinch = lifeSpring[0];
      this.flinchV = lifeSpring[1];
      out[1] += this.bump;
      out[4] -= this.bump * 70.0F;
      out[0] += this.flinch;
      out[3] += this.flinch * 120.0F;
   }

   private static float approach(float from, float speed, float rate, float dt) {
      return from + (speed - from) * (1.0F - (float)Math.exp(-rate * dt));
   }

   private static float[] spring(float totalDt, float totalDeltaAngle, float deltaLastYaw, float elbowHz, float elbowZeta, float dt) {
      float angle = (float)((Math.PI * 2) * elbowHz);
      int springDt = Math.max(1, (int)Math.ceil(dt / 0.004F));
      float otherDt = dt / springDt;

      for (int i = 0; i < springDt; i++) {
         float deltaAngle = angle * angle * (deltaLastYaw - totalDt) - 2.0F * elbowZeta * angle * totalDeltaAngle;
         totalDeltaAngle += deltaAngle * otherDt;
         totalDt += totalDeltaAngle * otherDt;
      }

      return new float[]{totalDt, totalDeltaAngle};
   }

   public interface FrameListener {
      void play(String name, float volume, float pitch);
   }

   public static final class AnimatorInput {
      public float dt;
      public float speed;
      public float vy;
      public float walk;
      public float yaw;
      public float pitch;
      public boolean ground = true;
      public boolean sprint;
      public boolean crouch;
      public boolean hurt;
      public float sway = 1.0F;
      public float rate = 1.0F;
   }
}
