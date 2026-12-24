package dev.koth.visuals.render.shockwave;

public final class WaveMath {
   public static final int LANDING = 0;
   public static final int STEP = 1;
   public static final int BLAST = 2;
   public static final float MAX_RISE = 0.25F;
   public static final float MAX_SINK = 0.45F;
   static final float FRONT_SPEED = 12.0F;
   static final float PERIOD = 0.4F;
   static final float DAMPING = 0.17F;
   static final float CALM = 0.35F;
   static final float FULL = 1.45F;
   static final float STEP_REACH = 1.25F;
   static final float STEP_PRESS = 0.045F;
   static final float STEP_RELEASE = 0.26F;
   static final float LEVEL_NEAR = 0.6F;
   static final float LEVEL_FAR = 2.1F;
   static final float GLOW_TIME = 0.4F;
   private static final float TAU = (float) (Math.PI * 2);
   private static final float STEP_PEAK = pressPeak();

   private WaveMath() {
   }

   static float level(double height) {
      return 1.0F - smoothstep(0.6F, 2.1F, (float)Math.abs(height));
   }

   public static float sink(WaveMath.Wave wave, double x, double z, double y, double time) {
      float age = (float)(time - wave.born);
      if (age <= 0.0F) {
         return 0.0F;
      } else {
         float dist = distance(wave, x, z);
         float amplitude = wave.amplitude(dist);
         if (amplitude <= 0.0F) {
            return 0.0F;
         } else {
            amplitude *= level(y - wave.floor);
            if (wave.kind == 1) {
               return amplitude * press(age);
            } else {
               float sinceArrival = age - wave.arrival(dist);
               return sinceArrival <= 0.0F ? 0.0F : amplitude * swing(sinceArrival);
            }
         }
      }
   }

   public static float shine(WaveMath.Wave wave, double x, double z, double y, double time) {
      float age = (float)(time - wave.born);
      if (age <= 0.0F) {
         return 0.0F;
      } else {
         float dist = distance(wave, x, z);
         float amplitude = wave.amplitude(dist);
         if (amplitude <= 0.0F) {
            return 0.0F;
         } else {
            float glow = Math.min(amplitude / 0.12F, 1.0F) * level(y - wave.floor);
            if (wave.kind == 1) {
               return glow * 0.5F * press(age);
            } else {
               float sinceArrival = age - wave.arrival(dist);
               return sinceArrival <= 0.0F ? 0.0F : glow * smoothstep(0.0F, 0.035F, sinceArrival) * (float)Math.exp(-sinceArrival / 0.4F);
            }
         }
      }
   }

   static float swing(float elapsed) {
      return (float)(Math.sin((float) (Math.PI * 2) * elapsed / 0.4F) * Math.exp(-elapsed / 0.17F));
   }

   static float press(float elapsed) {
      return (float)((1.0 - Math.exp(-elapsed / 0.045F)) * Math.exp(-elapsed / 0.26F)) / STEP_PEAK;
   }

   private static float pressPeak() {
      double pressTime = 0.045F;
      double releaseTime = 0.26F;
      double peakTime = pressTime * Math.log((pressTime + releaseTime) / pressTime);
      return (float)((1.0 - Math.exp(-peakTime / pressTime)) * Math.exp(-peakTime / releaseTime));
   }

   public static float turn(WaveMath.Wave wave, double x, double z) {
      double fraction = Math.atan2(z - wave.z, x - wave.x) / (float) (Math.PI * 2);
      double shifted = fraction + wave.hue;
      return (float)(shifted - Math.floor(shifted));
   }

   static float distance(WaveMath.Wave wave, double x, double z) {
      double dx = x - wave.x;
      double dz = z - wave.z;
      return (float)Math.sqrt(dx * dx + dz * dz);
   }

   static float smoothstep(float lowerEdge, float upperEdge, float x) {
      float edge = Math.clamp((x - lowerEdge) / (upperEdge - lowerEdge), 0.0F, 1.0F);
      return edge * edge * (3.0F - 2.0F * edge);
   }

   public static final class Wave {
      public final double x;
      public final double z;
      public final double floor;
      public final double born;
      public final float reach;
      public final float depth;
      public final float hue;
      public final int kind;
      final float travel;

      public Wave(double x, double z, double floor, double born, float reach, float depth, float hue, int kind) {
         this.x = x;
         this.z = z;
         this.floor = floor;
         this.born = born;
         this.reach = Math.max(reach, 0.5F);
         this.depth = depth;
         this.hue = hue;
         this.kind = kind;
         this.travel = 2.0F * this.reach / 12.0F;
      }

      public float life() {
         return this.kind == 1 ? 1.3F : this.travel + 1.02F;
      }

      public boolean alive(double clock) {
         return clock - this.born < this.life();
      }

      public float extent() {
         return this.kind == 1 ? 1.75F : this.reach;
      }

      public float front(float age) {
         if (this.kind == 1) {
            return 1.25F;
         } else {
            float progress = Math.clamp(age / this.travel, 0.0F, 1.0F);
            return this.reach * (1.0F - (1.0F - progress) * (1.0F - progress));
         }
      }

      float arrival(float distance) {
         return distance >= this.reach ? Float.POSITIVE_INFINITY : this.travel * (1.0F - (float)Math.sqrt(1.0F - distance / this.reach));
      }

      float amplitude(float distance) {
         if (this.kind == 1) {
            return this.depth * (1.0F - WaveMath.smoothstep(0.3F, 1.25F, distance));
         } else if (distance >= this.reach) {
            return 0.0F;
         } else {
            float ratio = distance / this.reach;
            return this.depth * WaveMath.smoothstep(0.35F, 1.45F, distance) * (float)Math.pow(1.0F - ratio * ratio, 1.2F);
         }
      }
   }
}
