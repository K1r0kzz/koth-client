package dev.koth.visuals.packages.client.hand;

import dev.koth.visuals.player.hand.SwingStyle;

final class SwingChain {
   static final float CHAIN = 0.2F;
   private static final int SIZE = 4;
   private final double[] start = new double[4];
   private final float[] duration = new float[4];
   private final SwingStyle[] style = new SwingStyle[4];
   private final float[] amount = new float[4];
   private int count;
   private final SwingStyle.SwingTransform previous = new SwingStyle.SwingTransform();

   void push(double clock, float duration, SwingStyle swingStyle, float floatValue) {
      for (int i = 3; i > 0; i--) {
         this.start[i] = this.start[i - 1];
         this.duration[i] = this.duration[i - 1];
         this.style[i] = this.style[i - 1];
         this.amount[i] = this.amount[i - 1];
      }

      this.start[0] = clock;
      this.duration[0] = duration;
      this.style[0] = swingStyle;
      this.amount[0] = floatValue;
      this.count = Math.min(4, this.count + 1);
   }

   double lastStart() {
      return this.count == 0 ? Double.NEGATIVE_INFINITY : this.start[0];
   }

   float lastDuration() {
      return this.count == 0 ? 0.0F : this.duration[0];
   }

   boolean within(double clock, float windowSeconds) {
      return this.count > 0 && clock - this.start[0] < this.duration[0] + windowSeconds;
   }

   void evaluate(double clock, boolean arm, SwingStyle.SwingTransform scratch) {
      int startIndex = 0;

      while (startIndex < this.count && this.start[startIndex] > clock) {
         startIndex++;
      }

      if (startIndex >= this.count) {
         scratch.rest(45.0F);
      } else {
         float progress = (float)((clock - this.start[startIndex]) / this.duration[startIndex]);
         if (progress >= 1.0F) {
            scratch.rest(this.style[startIndex].restBase(arm));
         } else {
            this.shape(startIndex, progress, arm, scratch);
            int durationIndex = startIndex + 1;
            if (durationIndex < this.count) {
               float progressValue = (float)((this.start[startIndex] - this.start[durationIndex]) / this.duration[durationIndex]);
               if (progressValue < 1.0F) {
                  float amount = Math.max(0.02F, 0.2F * this.duration[startIndex]);
                  float blend = (float)((clock - this.start[startIndex]) / amount);
                  if (blend < 1.0F) {
                     this.shape(durationIndex, progressValue + (1.0F - progressValue) * blend, arm, this.previous);
                     float evaluateBlend = blend * blend * (3.0F - 2.0F * blend);
                     scratch.set(this.previous.lerp(scratch, evaluateBlend));
                  }
               }
            }
         }
      }
   }

   private void shape(int styleIndex, float progress, boolean arm, SwingStyle.SwingTransform scratch) {
      if (arm) {
         this.style[styleIndex].arm(progress, this.amount[styleIndex], scratch);
      } else {
         this.style[styleIndex].item(progress, this.amount[styleIndex], scratch);
      }
   }
}
