package dev.koth.engine.gui;

final class GlassMotion {
   static final int OPEN_MS = 450;
   static final int CLOSE_MS = 200;
   static final int CATEGORY_MS = 260;
   static final int DROPDOWN_MS = 220;
   static final int SEARCH_MS = 180;
   static final int REDUCED_MS = 90;
   private long previous;
   private float delta;
   private boolean reduced;

   void frame(long now, boolean reduced) {
      this.delta = this.previous == 0L ? 0.0F : Math.clamp((float)(now - this.previous) / 1.0E9F, 0.0F, 0.1F);
      this.previous = now;
      this.reduced = reduced;
   }

   float approach(float current, float target, float speed) {
      if (this.reduced) {
         return target;
      } else {
         float value = current + (target - current) * (1.0F - (float)Math.exp(-speed * this.delta));
         return Math.abs(value - target) < 0.001F ? target : value;
      }
   }

   static float fraction(long now, long start, int ms) {
      return Math.clamp((float)(now - start) / (ms * 1000000.0F), 0.0F, 1.0F);
   }

   static float cubic(float t) {
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }

   static float quartic(float t) {
      float square = (1.0F - t) * (1.0F - t);
      return 1.0F - square * square;
   }

   static float quintic(float t) {
      float square = (1.0F - t) * (1.0F - t);
      return 1.0F - square * square * (1.0F - t);
   }

   static final class Spring {
      private float value;
      private float velocity;
      private boolean initialized;

      float update(GlassMotion clock, float target, float stiffness) {
         if (this.initialized && !clock.reduced) {
            float offset = this.value - target;
            float slope = this.velocity + stiffness * offset;
            float decay = (float)Math.exp(-stiffness * clock.delta);
            this.value = target + (offset + slope * clock.delta) * decay;
            this.velocity = (this.velocity - stiffness * slope * clock.delta) * decay;
            return this.value;
         } else {
            this.initialized = true;
            this.value = target;
            this.velocity = 0.0F;
            return this.value;
         }
      }
   }
}
