package dev.koth.visuals.packages.client.esp;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class EspShapes {
   public static final float TAU = (float) (Math.PI * 2);
   public static final int WISPS = 3;
   public static final float GHOST_ORBIT = 1.3F;
   public static final float GHOST_PRECESSION = 11.0F;
   public static final float GHOST_TAIL = 3.1F;
   public static final float GHOST_TILT = 0.6F;
   public static final float CIRCLE_SWEEP = 2.6F;
   public static final float CIRCLE_TAIL = 0.7F;
   public static final float MARKER_ARCS = 0.42F;
   public static final float MARKER_ARROWS = -0.06F;
   public static final float MARKER_BREATH = 1.9F;
   public static final int CRYSTALS = 4;
   public static final float CRYSTAL_ORBIT = 7.5F;
   public static final float CRYSTAL_SPIN = 3.2F;
   public static final float CRYSTAL_BOB = 2.6F;
   public static final float CRYSTAL_HALF = 0.19F;
   public static final float CRYSTAL_GIRDLE = 0.074F;
   public static final float ORBIT_LEAN = 0.44F;
   public static final float ORBIT_ROLL = 0.3F;
   public static final float ORBIT_LEAN_SWAY = 7.0F;
   public static final float ORBIT_ROLL_SWAY = 9.5F;
   public static final float ORBIT_STAR = 2.2F;
   public static final float ORBIT_TRAIL = 2.4F;
   public static final float SQUARE_ROCK = 4.6F;
   public static final float SQUARE_BREATH = 2.0F;
   public static final float SQUARE_TILT = 0.785398F;
   public static final float SQUARE_SWAY = 0.32F;
   public static final float SQUARE_BREATHE = 0.13F;
   public static final float SQUARE_LIFT = 0.06F;
   public static final float HELIX_SPIN = 3.2F;
   public static final float HELIX_RUN = 1.7F;
   public static final float HELIX_TURNS = 1.2F;
   public static final float FOCUS_BREATH = 2.4F;
   public static final float PULSE_BEAT = 1.35F;
   public static final float PULSE_SECOND = 0.26F;
   public static final float PULSE_WAVE = 1.2F;
   public static final float PULSE_ECHO = 0.6F;
   public static final float PULSE_LIFT = 0.12F;
   public static final int SPARKLES = 12;
   public static final float SPARKLE_LIFE = 1.9F;
   public static final float SPARKLE_RISE = 0.24F;
   public static final float SPARKLE_SIZE = 0.16F;

   public static float ghostRadius(float scale) {
      return scale * 1.35F + 0.14F;
   }

   public static Vector3f ghost(int index, float time, float angle, float radius, Vector3f vector3f) {
      float ghostAngle = angle + index * (float) (Math.PI * 2) / 3.0F;
      float otherAngle = time + index * (float) (Math.PI * 2) / 3.0F;
      float cos = (float)Math.cos(otherAngle) * radius;
      float sin = (float)Math.sin(otherAngle) * radius;
      float ghostCos = (float)Math.cos(ghostAngle);
      float ghostSin = (float)Math.sin(ghostAngle);
      float otherCos = (float)Math.cos(0.6F);
      float otherSin = (float)Math.sin(0.6F);
      float nextCos = ghostCos * cos + ghostSin * sin;
      float offsetX = 0.0F;
      float deltaSin = ghostSin * cos - ghostCos * sin;
      float offsetZ = 0.0F;
      return vector3f.set(
         cos * otherCos + offsetX * otherSin + ghostCos * nextCos * (1.0F - otherCos), deltaSin * otherSin, sin * otherCos + offsetZ * otherSin + ghostSin * nextCos * (1.0F - otherCos)
      );
   }

   public static float circleHeight(float angle) {
      return 0.5F - 0.44F * (float)Math.cos(angle);
   }

   public static float circleRadius(float scale) {
      return scale * 1.45F + 0.05F;
   }

   public static float markerSize(float scale) {
      return Math.clamp(scale * 0.34F, 0.28F, 1.1F);
   }

   public static float crystalRadius(float scale) {
      return scale * 1.35F + 0.16F;
   }

   public static Vector3f crystal(int index, float spin, float radius, float bob, Quaternionf quaternionf, Vector3f vector3f) {
      float angle = spin / 7.5F * (float) (Math.PI * 2) + index * (float) (Math.PI * 2) / 4.0F;
      float sin = (float)Math.sin(spin / 2.6F * (float) (Math.PI * 2) + index * 1.7F);
      float crystalBob = (index % 2 == 0 ? 0.16F : -0.1F) * bob + sin * 0.07F;
      float crystalAngle = spin / 3.2F * (float) (Math.PI * 2) + index * 1.3F;
      quaternionf.identity().rotateY(-angle).rotateZ(-0.26F).rotateY(crystalAngle);
      return vector3f.set((float)Math.cos(angle) * radius, crystalBob, (float)Math.sin(angle) * radius);
   }

   public static float orbitRadius(float scale) {
      return scale * 1.9F + 0.16F;
   }

   public static void orbitAxes(float lean, float roll, float clock, Vector3f axisU, Vector3f axisV) {
      float angle = 0.44F + 0.06F * (float)Math.sin(clock / 7.0F * (float) (Math.PI * 2));
      float orbitAxesAngle = 0.3F + 0.08F * (float)Math.sin(clock / 9.5F * (float) (Math.PI * 2) + 1.3F);
      float cos = (float)Math.cos(orbitAxesAngle);
      float sin = (float)Math.sin(orbitAxesAngle);
      float orbitAxesCos = (float)Math.cos(angle);
      float orbitAxesSin = (float)Math.sin(angle);
      float otherSin = orbitAxesSin * sin;
      float nextSin = -orbitAxesSin * cos;
      float orbitAxesLean = -lean;
      axisU.set(cos * roll, sin, cos * orbitAxesLean);
      axisV.set(otherSin * roll + orbitAxesCos * lean, nextSin, otherSin * orbitAxesLean + orbitAxesCos * roll);
   }

   public static float squareSize(float scale) {
      return Math.clamp(scale * 0.16F, 0.15F, 0.65F);
   }

   public static float squareTurn(float clock) {
      return 0.785398F + 0.32F * (float)Math.sin(clock / 4.6F * (float) (Math.PI * 2));
   }

   public static float squareInnerTurn(float clock) {
      return -0.544F * (float)Math.sin(clock / 4.6F * (float) (Math.PI * 2) - 0.45F);
   }

   public static float squareBreath(float clock) {
      return 1.0F + 0.13F * (float)Math.sin(clock / 2.0F * (float) (Math.PI * 2));
   }

   public static float squareInner(float clock) {
      return 0.5F + 0.05F * (float)Math.sin(clock / 2.0F * (float) (Math.PI * 2) - 0.9F);
   }

   public static float squareCorners(float clock) {
      return 0.5F + 0.5F * (float)Math.sin(clock / 2.0F * (float) (Math.PI * 2));
   }

   public static float helixRadius(float scale) {
      return scale * 1.3F + 0.13F;
   }

   public static Vector3f helix(int index, float run, float angleOffset, float radius, float height, float lift, Vector3f vector3f) {
      float angle = run * 1.2F * (float) (Math.PI * 2) - angleOffset + index * (float) Math.PI;
      return vector3f.set((float)Math.cos(angle) * radius, height + run * lift, (float)Math.sin(angle) * radius);
   }

   public static float focusMargin(float lock) {
      return 0.2F + 0.3F * lock;
   }

   public static float focusSnap(float age) {
      float clamped = Math.clamp(age, 0.0F, 1.0F);
      return 1.0F + 0.55F * (float)Math.exp(-4.6F * clamped) * (float)Math.cos(9.738936926522737 * clamped) * (1.0F - clamped * clamped * clamped);
   }

   public static float focusBreath(float clock) {
      return 1.0F + 0.022F * (float)Math.sin(clock / 2.4F * (float) (Math.PI * 2));
   }

   public static float focusArms(float clock) {
      return 1.0F - 0.1F * (float)Math.sin(clock / 2.4F * (float) (Math.PI * 2) + 0.6F);
   }

   public static float pulseReach(float scale) {
      return Math.clamp(scale * 0.5F, 0.38F, 1.4F);
   }

   public static float pulseHeart(float scale) {
      return Math.clamp(scale * 0.026F, 0.03F, 0.09F);
   }

   public static float pulseAge(int beatIndex, float clock) {
      float pulseAgeClock = (float)Math.floor(clock / 1.35F) - (beatIndex >> 1);
      return clock - pulseAgeClock * 1.35F - ((beatIndex & 1) == 1 ? 0.26F : 0.0F);
   }

   public static float pulseSpread(float age) {
      float pulseSpreadAge = Math.clamp(age / 1.2F, 0.0F, 1.0F);
      return 0.1F + 0.9F * (1.0F - (float)Math.pow(1.0F - pulseSpreadAge, 2.3F));
   }

   public static float pulseFade(float age) {
      if (!(age < 0.0F) && !(age >= 1.2F)) {
         float x = age / 1.2F;
         return (float)Math.pow(1.0F - x, 1.7F) * smoothstep(0.0F, 0.06F, x);
      } else {
         return 0.0F;
      }
   }

   public static float pulseSwell(float clock) {
      float max = 0.0F;

      for (int i = 0; i < 2; i++) {
         float pulseAge = pulseAge(i, clock);
         if (pulseAge >= 0.0F) {
            max = Math.max(max, (float)Math.exp(-pulseAge / 0.16F) * (i == 1 ? 0.6F : 1.0F));
         }
      }

      return max;
   }

   public static float sparkleRadius(float scale) {
      return scale * 1.2F + 0.15F;
   }

   public static float sparkle(int index, float time, float seed, float radius, float rise, Vector3f vector3f) {
      float sparkleIndex = time / 1.9F + (index + 0.6F * hash(index * 3.17F + seed * 7.3F)) / 12.0F;
      float otherIndex = (float)Math.floor(sparkleIndex);
      float deltaIndex = sparkleIndex - otherIndex;
      float nextIndex = index * 7.131F + otherIndex * 1.733F + seed * 13.7F;
      float angleRadians = (float) (Math.PI * 2) * fract(index * 0.618034F + otherIndex * 0.381966F + 0.3F * hash(nextIndex));
      float fract = 0.03F + 0.99F * fract(index * 0.7548777F + otherIndex * 0.5698403F + 0.25F * hash(nextIndex + 1.0F));
      float sparkleRadius = radius * (0.86F + 0.32F * hash(nextIndex + 2.0F));
      vector3f.set((float)Math.cos(angleRadians) * sparkleRadius, fract * rise + deltaIndex * 0.24F, (float)Math.sin(angleRadians) * sparkleRadius);
      float smoothstep = smoothstep(0.0F, 0.2F, deltaIndex) * (1.0F - smoothstep(0.42F, 1.0F, deltaIndex));
      return smoothstep * (0.7F + 0.5F * hash(nextIndex + 3.0F));
   }

   public static float sparkleTurn(int index, float clock) {
      return 0.32F * (float)Math.sin(clock * 1.3F + index * 2.17F);
   }

   public static float hash(float index) {
      double sin = Math.sin(index * 12.9898) * 43758.5453;
      return (float)(sin - Math.floor(sin));
   }

   private static float fract(float index) {
      return index - (float)Math.floor(index);
   }

   public static float easeOut(float progress) {
      float easeOutProgress = 1.0F - Math.clamp(progress, 0.0F, 1.0F);
      return 1.0F - easeOutProgress * easeOutProgress * easeOutProgress;
   }

   public static float easeOutBack(float progress) {
      progress = Math.clamp(progress, 0.0F, 1.0F);
      float overshoot = 1.3F;
      float cubic = overshoot + 1.0F;
      float easeOutBackProgress = progress - 1.0F;
      return 1.0F + cubic * easeOutBackProgress * easeOutBackProgress * easeOutBackProgress + overshoot * easeOutBackProgress * easeOutBackProgress;
   }

   public static float smoothstep(float lowerEdge, float upperEdge, float x) {
      float edge = Math.clamp((x - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return edge * edge * (3.0F - 2.0F * edge);
   }

   private EspShapes() {
   }
}
