package dev.koth.visuals.packages.client.bokeh;

import java.util.Arrays;

final class FocusSpring {
   static final float OMEGA = 9.0F;
   static final float NEAREST = 0.3F;
   private float dioptre = -1.0F;
   private float velocity;

   static float dioptre(float distance) {
      return !(distance < Float.POSITIVE_INFINITY) ? 0.0F : 1.0F / Math.max(distance, 0.3F);
   }

   float update(float targetDioptre, float speed, float deltaSeconds) {
      if (this.dioptre < 0.0F) {
         return this.snap(targetDioptre);
      } else {
         float updateSpeed = 9.0F * Math.max(speed, 0.05F);
         int updateDeltaSeconds = Math.max(1, (int)Math.ceil(deltaSeconds * 240.0F));
         float otherDeltaSeconds = deltaSeconds / updateDeltaSeconds;

         for (int i = 0; i < updateDeltaSeconds; i++) {
            float deltaSpeed = updateSpeed * updateSpeed * (targetDioptre - this.dioptre) - 2.0F * updateSpeed * this.velocity;
            this.velocity += deltaSpeed * otherDeltaSeconds;
            this.dioptre = this.dioptre + this.velocity * otherDeltaSeconds;
         }

         if (this.dioptre < 0.0F) {
            this.dioptre = 0.0F;
            this.velocity = Math.max(this.velocity, 0.0F);
         }

         return this.dioptre;
      }
   }

   float snap(float targetDioptre) {
      this.dioptre = Math.max(targetDioptre, 0.0F);
      this.velocity = 0.0F;
      return this.dioptre;
   }

   float value() {
      return Math.max(this.dioptre, 0.0F);
   }

   static float median(float[] rays) {
      Arrays.sort(rays, 0, 5);
      return rays[2];
   }
}
