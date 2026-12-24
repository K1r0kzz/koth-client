package dev.koth.visuals.module.impl.cosmetics.wings;

import dev.koth.visuals.annotations.Nullable;

public final class WingRig {
   private static final float DEG = (float) (Math.PI / 180.0);
   private static final float STEP = 0.004166667F;
   private static final float TAU = (float) (Math.PI * 2);
   private static final WingRig.BeatPose TAKE_OFF = new WingRig.BeatPose(2.3F, 36.0F, 16.0F, 20.0F, 2.0F, 0.32F, 0.9F, 14.0F, 0.12F, 0.44F);
   private static final WingRig.BeatPose HOVER = new WingRig.BeatPose(1.45F, 32.0F, 16.0F, 22.0F, 0.0F, 0.3F, 0.8F, 12.0F, 0.1F, 0.46F);
   private static final WingRig.BeatPose CLIMB = new WingRig.BeatPose(1.8F, 7.0F, 6.0F, 30.0F, 6.0F, 0.3F, 0.8F, 10.0F, 0.12F, 0.45F);
   private static final WingRig.BeatPose LAZY = new WingRig.BeatPose(1.05F, 16.0F, 24.0F, 10.0F, 14.0F, 0.12F, 0.5F, 6.0F, 0.05F, 0.5F);
   private static final WingRig.BeatPose FLUTTER = new WingRig.BeatPose(6.5F, 10.0F, 30.0F, 42.0F, 30.0F, 0.0F, 0.0F, 8.0F, 0.05F, 0.5F);
   private final WingRig.DampedSpring raise = new WingRig.DampedSpring(8.5F, 0.62F, 0.06981317F);
   private final WingRig.DampedSpring stroke = new WingRig.DampedSpring(7.5F, 0.72F, 0.06981317F);
   private final WingRig.DampedSpring twist = new WingRig.DampedSpring(8.0F, 0.8F, 0.0F);
   private final WingRig.DampedSpring fold = new WingRig.DampedSpring(8.8F, 0.86F, 1.0F);
   private final WingRig.DampedSpring sweep = new WingRig.DampedSpring(8.0F, 0.8F, 0.0F);
   private final WingRig.DampedSpring fan = new WingRig.DampedSpring(9.0F, 0.8F, 0.0F);
   private final WingRig.DampedSpring curl = new WingRig.DampedSpring(9.0F, 0.55F, 0.0F);
   private final WingRig.DampedSpring elbowBend = new WingRig.DampedSpring(8.0F, 0.8F, 0.0F);
   private final WingRig.DampedSpring wristBend = new WingRig.DampedSpring(8.0F, 0.8F, 0.0F);
   private final WingRig.DampedSpring billow = new WingRig.DampedSpring(10.0F, 0.5F, 0.0F);
   private final WingRig.DampedSpring turn = new WingRig.DampedSpring(6.0F, 0.6F, 0.0F);
   private final WingRig.DampedSpring lagRaise = new WingRig.DampedSpring(22.0F, 0.9F, 0.0F);
   private final WingRig.DampedSpring lagStroke = new WingRig.DampedSpring(22.0F, 0.9F, 0.0F);
   private float time;
   private float breath;
   private float still;
   private float airTime;
   private float nextShake = 9.0F;
   private float nextStretch = 28.0F;
   private float nextLazy = 10.0F;
   private float shake;
   private float stretch;
   private float phase = 0.75F;
   private float amp;
   private float beatsLeft;
   @Nullable
   private WingRig.BeatPose beat;
   private boolean wasGround = true;
   private boolean wasHurt;
   private boolean settled;
   private float lastSpeed;
   private float lastRaise;
   private float lastStroke;
   @Nullable
   private WingRig.FlightState action;
   private float actionLeft;
   private long lastNanos;
   @Nullable
   private WingPose held;
   private float frozen = -1.0F;
   private int seed = 1;
   final WingPose left = new WingPose();
   final WingPose right = new WingPose();

   public float time() {
      return this.frozen >= 0.0F ? this.frozen : this.time;
   }

   public void act(WingRig.FlightState flightState, float duration) {
      this.action = flightState;
      this.actionLeft = duration;
      if (flightState == WingRig.FlightState.FLAP) {
         this.beat(TAKE_OFF, Math.max(1, Math.round(duration * TAKE_OFF.hz)));
      }
   }

   void hold(@Nullable WingPose held) {
      this.held = held;
   }

   void freeze(float seconds) {
      this.frozen = seconds;
   }

   boolean advance(WingRig.FlightInput flightInput) {
      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.016666668F : (float)(now - this.lastNanos) / 1.0E9F;
      if (this.lastNanos != 0L && dt < 5.0E-4F) {
         return false;
      } else {
         this.lastNanos = now;
         flightInput.dt = dt;
         this.update(flightInput);
         return true;
      }
   }

   void update(WingRig.FlightInput flightInput) {
      boolean reset = !this.settled || flightInput.dt > 0.5F;
      float dt = Math.min(flightInput.dt, 0.1F);
      this.settled = true;
      this.time += dt;
      boolean butterfly = flightInput.kind == WingDesign.WingShape.BUTTERFLY;
      boolean membrane = flightInput.kind == WingDesign.WingShape.MEMBRANE;
      boolean airborne = !flightInput.ground && !flightInput.elytra && !flightInput.water && !flightInput.flying && !flightInput.seated;
      if (airborne) {
         if (this.wasGround && flightInput.vy > 0.2F && flightInput.flapOnJump) {
            this.beat(butterfly ? FLUTTER : TAKE_OFF, butterfly ? 6 : 2);
            this.phase = 0.72F;
         }

         this.airTime += dt;
      } else {
         if (!this.wasGround && flightInput.ground && this.airTime > 0.35F) {
            this.raise.speed += 2.6F;
            this.fold.speed--;
            this.shake = Math.max(this.shake, 0.55F);
         }

         this.airTime = 0.0F;
      }

      this.wasGround = flightInput.ground;
      if (flightInput.hurt && !this.wasHurt) {
         this.fold.speed += 3.2F;
         this.raise.speed--;
         this.shake = Math.max(this.shake, 0.7F);
      }

      this.wasHurt = flightInput.hurt;
      boolean idle = flightInput.ground && flightInput.speed < 0.02F && !flightInput.crouch && !flightInput.seated && !flightInput.water;
      this.still = idle ? this.still + dt : 0.0F;
      if (idle && this.still > 2.0F) {
         this.nextShake -= dt;
         this.nextStretch -= dt;
         this.nextLazy -= dt;
         if (this.nextShake <= 0.0F) {
            this.shake = 1.0F;
            this.raise.speed += 0.9F;
            this.fold.speed -= 0.6F;
            this.nextShake = 7.0F + 8.0F * this.rand();
         }

         if (this.nextStretch <= 0.0F && !flightInput.restOpen) {
            this.stretch = 1.0F;
            this.nextStretch = 26.0F + 18.0F * this.rand();
         }

         if (this.nextLazy <= 0.0F && flightInput.restOpen) {
            this.beat(butterfly ? FLUTTER : LAZY, butterfly ? 4 : 1);
            this.phase = 0.6F;
            this.nextLazy = 7.0F + 8.0F * this.rand();
         }
      }

      this.shake = Math.max(0.0F, this.shake - dt * 1.25F);
      this.stretch = Math.max(0.0F, this.stretch - dt / 2.2F);
      float twistTarget = 0.0F;
      float sweepTarget = 0.0F;
      float fanTarget = 0.0F;
      float curlTarget = 0.0F;
      float elbowTarget = 0.0F;
      float wristTarget = 0.0F;
      boolean restOpen = flightInput.restOpen;
      WingRig.FlightState flightState = this.actionLeft > 0.0F ? this.action : null;
      this.actionLeft -= dt;
      if (flightState == WingRig.FlightState.SPREAD) {
         restOpen = true;
      }

      float raiseTarget;
      float strokeTarget;
      float foldTarget;
      if (!flightInput.elytra && flightState != WingRig.FlightState.GLIDE) {
         if (flightInput.flying) {
            raiseTarget = 0.2443461F;
            strokeTarget = (2.0F + Math.min(20.0F, flightInput.speed * 30.0F)) * (float) (Math.PI / 180.0);
            foldTarget = 0.08F;
            fanTarget = 0.3F;
            if (this.beat == null || this.beatsLeft < 1.0F) {
               this.beat(butterfly ? FLUTTER : HOVER, 3);
            }
         } else if (airborne && this.airTime > 0.22F) {
            float fallBlend = smooth(0.5F, 1.4F, -flightInput.vy);
            raiseTarget = lerp(20.0F, 46.0F, fallBlend) * (float) (Math.PI / 180.0);
            strokeTarget = lerp(10.0F, 26.0F, fallBlend) * (float) (Math.PI / 180.0);
            twistTarget = lerp(0.0F, 8.0F, fallBlend) * (float) (Math.PI / 180.0);
            foldTarget = lerp(0.1F, 0.04F, fallBlend);
            fanTarget = lerp(0.4F, 0.8F, fallBlend);
            curlTarget = lerp(0.05F, 0.14F, fallBlend);
            wristTarget = -0.13962634F;
         } else if (flightInput.water || flightInput.seated) {
            raiseTarget = 0.0F;
            strokeTarget = 0.10471976F;
            foldTarget = 1.0F;
         } else if (flightInput.crouch) {
            raiseTarget = -0.05235988F;
            strokeTarget = 0.034906585F;
            twistTarget = -0.08726646F;
            foldTarget = 1.0F;
         } else if (restOpen && flightState != WingRig.FlightState.FOLD) {
            float restSpeed = Math.min(1.0F, flightInput.speed * 6.0F);
            raiseTarget = lerp(24.0F, 12.0F, restSpeed) * (float) (Math.PI / 180.0);
            strokeTarget = lerp(14.0F, 22.0F, restSpeed) * (float) (Math.PI / 180.0);
            foldTarget = lerp(0.06F, 0.38F, restSpeed);
            sweepTarget = 0.034906585F;
            fanTarget = lerp(0.25F, 0.0F, restSpeed);
            curlTarget = 0.02F;
            elbowTarget = 0.10471976F;
            wristTarget = (float) (-Math.PI / 18);
         } else {
            raiseTarget = (flightInput.sprint ? -2 : -6) * (float) (Math.PI / 180.0);
            strokeTarget = (flightInput.sprint ? 9 : 4) * (float) (Math.PI / 180.0);
            twistTarget = -0.06981317F;
            foldTarget = 1.0F;
            fanTarget = -0.2F;
         }
      } else {
         float elytraBlend = flightInput.elytra ? smooth(35.0F, 70.0F, flightInput.pitch) : 0.0F;
         raiseTarget = lerp(6.0F, -14.0F, elytraBlend) * (float) (Math.PI / 180.0);
         strokeTarget = lerp(7.0F, 12.0F, elytraBlend) * (float) (Math.PI / 180.0);
         twistTarget = -0.13962634F;
         foldTarget = lerp(0.04F, 0.55F, elytraBlend);
         fanTarget = 0.35F * (1.0F - elytraBlend);
         curlTarget = 0.08F;
         wristTarget = -0.10471976F;
         if (flightInput.elytra) {
            float lift = Math.max(0.0F, flightInput.vy) * 8.0F + Math.max(0.0F, flightInput.speed - this.lastSpeed) * 25.0F;
            if (lift > 0.12F && (this.beat == null || this.beatsLeft < 1.0F)) {
               this.beat(butterfly ? FLUTTER : CLIMB, 2);
            }
         }
      }

      if (butterfly && !flightInput.elytra && !flightInput.flying && !airborne) {
         float butterflyWave = 0.5F + 0.5F * (float)Math.sin(this.time * 0.5F);
         if (restOpen) {
            raiseTarget = lerp(28.0F, 36.0F, butterflyWave) * (float) (Math.PI / 180.0);
            strokeTarget = lerp(16.0F, 34.0F, butterflyWave) * (float) (Math.PI / 180.0);
         } else {
            raiseTarget = lerp(62.0F, 48.0F, butterflyWave) * (float) (Math.PI / 180.0);
            strokeTarget = lerp(72.0F, 52.0F, butterflyWave) * (float) (Math.PI / 180.0);
         }

         foldTarget = 0.0F;
      }

      if (this.stretch > 0.0F && !butterfly) {
         float stretchWave = (float)Math.sin(Math.PI * Math.min(1.0F, (1.0F - this.stretch) * 1.15F));
         foldTarget = lerp(foldTarget, 0.3F, stretchWave);
         raiseTarget += 0.38397244F * stretchWave;
         strokeTarget += (float) (Math.PI / 18) * stretchWave;
         fanTarget += 0.6F * stretchWave;
      }

      this.breath += dt * 0.23F;
      float breathWave = (float)Math.sin(this.breath * (float) (Math.PI * 2));
      raiseTarget += (restOpen ? 2.4F : 1.1F) * (float) (Math.PI / 180.0) * breathWave;
      foldTarget -= (restOpen ? 0.02F : 0.012F) * (breathWave + 1.0F);
      if (flightInput.ground && flightInput.walkSpeed > 0.05F) {
         float walkWave = (float)Math.sin(flightInput.walk * 0.6662F * 2.0F) * Math.min(1.0F, flightInput.walkSpeed);
         raiseTarget += 0.038397245F * walkWave;
         strokeTarget += 0.02617994F * walkWave;
      }

      WingRig.BeatPose currentBeat = this.beat;
      float beatWeight = currentBeat != null && this.beatsLeft > 0.0F ? 1.0F : 0.0F;
      this.amp = this.amp + (beatWeight - this.amp) * Math.min(1.0F, dt * (beatWeight > this.amp ? 9.0F : 3.5F));
      if (currentBeat != null && !butterfly) {
         foldTarget = lerp(foldTarget, 0.05F, Math.max(beatWeight, this.amp));
      }

      float turnTarget = clamp(flightInput.yawRate * 0.06F, -0.38F, 0.38F);
      if (reset) {
         this.raise.value = raiseTarget;
         this.stroke.value = strokeTarget;
         this.twist.value = twistTarget;
         this.fold.value = clamp01(foldTarget);
      }

      for (float step = 0.0F; step < dt; step += 0.004166667F) {
         float stepDt = Math.min(0.004166667F, dt - step);
         this.raise.step(raiseTarget, stepDt);
         this.stroke.step(strokeTarget, stepDt);
         this.twist.step(twistTarget, stepDt);
         this.fold.step(clamp01(foldTarget), stepDt);
         this.sweep.step(sweepTarget, stepDt);
         this.fan.step(fanTarget, stepDt);
         this.curl.step(curlTarget, stepDt);
         this.elbowBend.step(elbowTarget, stepDt);
         this.wristBend.step(wristTarget, stepDt);
         this.turn.step(turnTarget, stepDt);
      }

      float raiseDelta = 0.0F;
      float strokeDelta = 0.0F;
      float foldBeat = 0.0F;
      float fanBeat = 0.0F;
      float twistBeat = 0.0F;
      float curlBeat = 0.0F;
      if (currentBeat != null && this.amp > 0.002F) {
         this.phase = this.phase + dt * currentBeat.hz;
         if (this.phase >= 1.0F) {
            this.phase--;
            this.beatsLeft--;
         }

         boolean descending = this.phase < currentBeat.down;
         float cosPhase;
         float phaseT;
         if (descending) {
            phaseT = this.phase / currentBeat.down;
            cosPhase = (float)Math.cos(Math.PI * phaseT);
         } else {
            phaseT = (this.phase - currentBeat.down) / (1.0F - currentBeat.down);
            cosPhase = -((float)Math.cos(Math.PI * phaseT));
         }

         float sinPhase = (float)Math.sin(Math.PI * phaseT);
         float amplitude = this.amp;
         raiseDelta = amplitude * (currentBeat.raise * cosPhase + currentBeat.raiseAt) * (float) (Math.PI / 180.0);
         strokeDelta = amplitude * (currentBeat.stroke * (0.8F * cosPhase + (descending ? -0.4F : 0.4F) * sinPhase) + currentBeat.strokeAt) * (float) (Math.PI / 180.0);
         foldBeat = descending ? 0.0F : amplitude * currentBeat.fold * sinPhase;
         fanBeat = amplitude * (descending ? -0.3F * sinPhase : currentBeat.fan * sinPhase);
         twistBeat = amplitude * currentBeat.twist * (descending ? sinPhase : -sinPhase) * (float) (Math.PI / 180.0);
         curlBeat = amplitude * currentBeat.curl * (descending ? sinPhase : -0.5F * sinPhase);
         raiseDelta -= amplitude * this.raise.value * 0.6F;
         strokeDelta -= amplitude * this.stroke.value * 0.6F;
      } else if (this.amp <= 0.002F) {
         this.beat = null;
         this.phase = 0.72F;
      }

      float shakeWave = this.shake > 0.0F ? (float)Math.sin(Math.PI * this.shake) : 0.0F;
      float raiseNow = this.raise.value + raiseDelta;
      float strokeNow = this.stroke.value + strokeDelta;
      if (!reset && dt > 0.0F) {
         float raiseVelocity = (raiseNow - this.lastRaise) / dt;
         float strokeVelocity = (strokeNow - this.lastStroke) / dt;

         for (float step = 0.0F; step < dt; step += 0.004166667F) {
            float stepDt = Math.min(0.004166667F, dt - step);
            this.lagRaise.step(clamp(raiseVelocity * 0.035F, -0.45F, 0.45F), stepDt);
            this.lagStroke.step(clamp(-strokeVelocity * 0.03F, -0.4F, 0.4F), stepDt);
            this.billow.step(clamp(-strokeVelocity * 0.06F, -0.8F, 0.8F) + (flightInput.elytra ? 0.25F : 0.0F), stepDt);
         }
      }

      this.lastRaise = raiseNow;
      this.lastStroke = strokeNow;
      this.lastSpeed = flightInput.speed;

      for (int i = 0; i < 2; i++) {
         WingPose left = i == 0 ? this.left : this.right;
         float sideSign = i == 0 ? 1.0F : -1.0F;
         float jitter = (float)Math.sin(this.time * 0.37F + i * 2.1F) * 0.9F * (float) (Math.PI / 180.0);
         left.raise = raiseNow + jitter;
         left.stroke = strokeNow + sideSign * this.turn.value + jitter * 0.6F;
         left.twist = this.twist.value + twistBeat;
         left.fold = clamp01(this.fold.value + foldBeat - shakeWave * 0.08F);
         left.sweep = this.sweep.value;
         left.fan = this.fan.value + fanBeat + shakeWave * 0.3F;
         left.curl = this.curl.value + curlBeat;
         left.elbowBend = this.elbowBend.value;
         left.wristBend = this.wristBend.value;
         left.lagRaise = this.lagRaise.value;
         left.lagStroke = this.lagStroke.value;
         left.ruffle = shakeWave * (i == 0 ? 1.0F : 0.9F);
         left.flutter = !flightInput.elytra && !airborne ? (flightInput.flying ? 0.3F : 0.0F) : Math.min(1.0F, 0.4F + flightInput.speed * 0.8F + Math.max(0.0F, -flightInput.vy));
         left.billow = membrane ? this.billow.value : (butterfly ? this.billow.value * 0.4F : 0.0F);
         left.clock = this.time + i * 0.37F;
         if (this.held != null) {
            float clock = left.clock;
            left.set(this.held);
            left.clock = clock;
         }

         if (this.frozen >= 0.0F) {
            left.clock = this.frozen + i * 0.37F;
         }
      }
   }

   private void beat(WingRig.BeatPose beatPose, int count) {
      if (this.beat != beatPose || this.amp < 0.05F) {
         this.phase = 0.72F;
      }

      this.beat = beatPose;
      this.beatsLeft = Math.max(this.beatsLeft, (float)count);
   }

   private float rand() {
      this.seed = this.seed * 1103515245 + 12345;
      return (this.seed >>> 8 & 65535) / 65535.0F;
   }

   private static float smooth(float lowerEdge, float upperEdge, float vy) {
      float progress = clamp01((vy - lowerEdge) / (upperEdge - lowerEdge));
      return progress * progress * (3.0F - 2.0F * progress);
   }

   private static float clamp(float input, float min, float max) {
      return input < min ? min : Math.min(input, max);
   }

   private static float clamp01(float progress) {
      return progress < 0.0F ? 0.0F : Math.min(progress, 1.0F);
   }

   private static float lerp(float from, float to, float progress) {
      return from + (to - from) * progress;
   }

   public static enum FlightState {
      SPREAD,
      FLAP,
      GLIDE,
      FOLD;
   }

   private static final class DampedSpring {
      final float omega;
      final float zeta;
      float value;
      float speed;

      DampedSpring(float omega, float zeta, float initial) {
         this.omega = omega;
         this.zeta = zeta;
         this.value = initial;
      }

      void step(float target, float dt) {
         float accel = this.omega * this.omega * (target - this.value) - 2.0F * this.zeta * this.omega * this.speed;
         this.speed += accel * dt;
         this.value = this.value + this.speed * dt;
      }
   }

   static final class FlightInput {
      float dt;
      boolean ground = true;
      boolean elytra;
      boolean water;
      boolean flying;
      boolean crouch;
      boolean seated;
      boolean hurt;
      boolean sprint;
      float speed;
      float vy;
      float yawRate;
      float pitch;
      float walk;
      float walkSpeed;
      boolean restOpen;
      boolean flapOnJump = true;
      WingDesign.WingShape kind = WingDesign.WingShape.FEATHERS;
   }

   private record BeatPose(float hz, float raise, float raiseAt, float stroke, float strokeAt, float fold, float fan, float twist, float curl, float down) {
   }
}
