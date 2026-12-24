package dev.koth.visuals.module.impl.cosmetics.auras;

final class AuraTrail implements AuraGeometry.Space {
   private static final int CAPACITY = 512;
   private static final double SPACING = 0.004;
   private static final double JUMP = 4.0;
   static final float COME = 1.1F;
   static final float GO = 0.7F;
   private final double[] time = new double[512];
   private final double[] xs = new double[512];
   private final double[] ys = new double[512];
   private final double[] zs = new double[512];
   private int newest = -1;
   private int count;
   private double camX;
   private double camY;
   private double camZ;
   private float height = 1.8F;
   private float width = 1.0F;
   private boolean sized;
   float presence;
   boolean seen;

   void follow(double clock, double x, double y, double z, float targetHeight, float targetWidth, float deltaNow) {
      if (this.count > 0) {
         int newestIndex = this.newest;
         double dx = x - this.xs[newestIndex];
         double dy = y - this.ys[newestIndex];
         double dz = z - this.zs[newestIndex];
         if (dx * dx + dy * dy + dz * dz > 16.0) {
            this.count = 0;
         }
      }

      if (this.count >= 2 && clock - this.time[this.before(this.newest)] < 0.004) {
         this.put(this.newest, clock, x, y, z);
      } else {
         this.newest = (this.newest + 1) % 512;
         this.count = Math.min(this.count + 1, 512);
         this.put(this.newest, clock, x, y, z);
      }

      if (!this.sized) {
         this.sized = true;
         this.height = targetHeight;
         this.width = targetWidth;
      } else {
         float blend = 1.0F - (float)Math.exp(-deltaNow * 10.0F);
         this.height = this.height + (targetHeight - this.height) * blend;
         this.width = this.width + (targetWidth - this.width) * blend;
      }
   }

   void come(boolean rising, float step) {
      this.presence = rising ? Math.min(1.0F, this.presence + step / 1.1F) : Math.max(0.0F, this.presence - step / 0.7F);
   }

   void from(double x, double y, double z) {
      this.camX = x;
      this.camY = y;
      this.camZ = z;
   }

   private void put(int index, double clock, double x, double y, double z) {
      this.time[index] = clock;
      this.xs[index] = x;
      this.ys[index] = y;
      this.zs[index] = z;
   }

   private int before(int index) {
      return (index - 1 + 512) % 512;
   }

   @Override
   public void feet(float time, float[] out) {
      if (this.count == 0) {
         out[0] = out[1] = out[2] = 0.0F;
      } else {
         int newestIndex = this.newest;
         double elapsed = this.time[newestIndex] - time;
         if (!(time <= 0.0F) && this.count != 1 && !(elapsed >= this.time[newestIndex])) {
            int oldest = (this.newest - this.count + 1 + 512) % 512;
            if (elapsed <= this.time[oldest]) {
               this.write(oldest, oldest, 0.0, out);
            } else {
               int low = 0;
               int high = this.count - 1;

               while (high - low > 1) {
                  int mid = low + high >>> 1;
                  if (this.time[(oldest + mid) % 512] <= elapsed) {
                     low = mid;
                  } else {
                     high = mid;
                  }
               }

               int lowIndex = (oldest + low) % 512;
               int highIndex = (oldest + high) % 512;
               double span = this.time[highIndex] - this.time[lowIndex];
               this.write(lowIndex, highIndex, span > 1.0E-9 ? (elapsed - this.time[lowIndex]) / span : 1.0, out);
            }
         } else {
            this.write(newestIndex, newestIndex, 0.0, out);
         }
      }
   }

   private void write(int fromIndex, int toIndex, double fraction, float[] out) {
      out[0] = (float)(this.xs[fromIndex] + (this.xs[toIndex] - this.xs[fromIndex]) * fraction - this.camX);
      out[1] = (float)(this.ys[fromIndex] + (this.ys[toIndex] - this.ys[fromIndex]) * fraction - this.camY);
      out[2] = (float)(this.zs[fromIndex] + (this.zs[toIndex] - this.zs[fromIndex]) * fraction - this.camZ);
   }

   @Override
   public float height() {
      return this.height;
   }

   @Override
   public float width() {
      return this.width;
   }

   void forget() {
      this.count = 0;
      this.newest = -1;
   }

   double span() {
      return this.count < 2 ? 0.0 : this.time[this.newest] - this.time[(this.newest - this.count + 1 + 512) % 512];
   }
}
