package dev.koth.engine.utils.visualfx;

import java.util.Random;

public final class MeteorShowerSchedule {
   private final Random random;
   private double opportunity;
   private double single;
   private double gap;
   private int pending;

   public MeteorShowerSchedule(long seed) {
      this.random = new Random(seed);
      this.opportunity = this.interval();
      this.single = this.interval();
   }

   private double interval() {
      return 0.6 + this.random.nextDouble() * 0.8;
   }

   public static int cap(String quality) {
      return "Low".equals(quality) ? 8 : ("High".equals(quality) ? 32 : 16);
   }

   public int update(double dt, boolean eligible, double frequency, double chance, int count, boolean shooting) {
      if (Double.isFinite(dt) && !(dt <= 0.0)) {
         dt = Math.min(0.25, dt);
         frequency = Double.isFinite(frequency) ? Math.clamp(frequency, 0.0, 6.0) : 0.0;
         chance = Double.isFinite(chance) ? Math.clamp(chance, 0.0, 1.0) : 0.0;
         if (eligible && !(frequency <= 0.0)) {
            this.opportunity -= dt * frequency / 60.0;
            this.single -= dt * frequency / 120.0;
            if (this.opportunity <= 0.0) {
               this.opportunity = this.interval();
               if (this.pending == 0 && this.random.nextDouble() < chance) {
                  this.pending = Math.clamp((long)count, 1, 32);
               }
            }

            this.gap -= dt;
            if (this.pending > 0 && this.gap <= 0.0) {
               this.pending--;
               this.gap = 0.12 + this.random.nextDouble() * 0.42;
               return 1;
            } else {
               if (this.pending == 0 && this.single <= 0.0) {
                  this.single = this.interval();
                  if (shooting) {
                     return 1;
                  }
               }

               return 0;
            }
         } else {
            this.pending = 0;
            this.gap = 0.0;
            return 0;
         }
      } else {
         return 0;
      }
   }
}
