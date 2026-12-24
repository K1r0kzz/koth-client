package dev.koth.visuals.module.impl.cosmetics.trail;

final class MoteParticles {
   static final int CAPACITY = 768;
   private static final float DRAG = 1.6F;
   private final double[] x = new double[768];
   private final double[] y = new double[768];
   private final double[] z = new double[768];
   private final float[] vx = new float[768];
   private final float[] vy = new float[768];
   private final float[] vz = new float[768];
   private final float[] lift = new float[768];
   private final float[] age = new float[768];
   private final float[] life = new float[768];
   private final float[] size = new float[768];
   private final float[] phase = new float[768];
   private final int[] color = new int[768];
   private int count;

   void spawn(double lastX, double lastY, double lastZ, float velocityX, float velocityY, float velocityZ, float rise, float lifetime, float floatValue, float wobble, int color) {
      if (this.count != 768) {
         int vxIndex = this.count++;
         this.x[vxIndex] = lastX;
         this.y[vxIndex] = lastY;
         this.z[vxIndex] = lastZ;
         this.vx[vxIndex] = velocityX;
         this.vy[vxIndex] = velocityY;
         this.vz[vxIndex] = velocityZ;
         this.lift[vxIndex] = rise;
         this.age[vxIndex] = 0.0F;
         this.life[vxIndex] = lifetime;
         this.size[vxIndex] = floatValue;
         this.phase[vxIndex] = wobble;
         this.color[vxIndex] = color;
      }
   }

   void update(float deltaNow) {
      if (!(deltaNow <= 0.0F)) {
         float drag = (float)Math.exp(-1.6F * deltaNow);

         for (int i = 0; i < this.count; i++) {
            this.age[i] = this.age[i] + deltaNow;
            if (this.age[i] >= this.life[i]) {
               this.remove(i--);
            } else {
               this.vx[i] = this.vx[i] * drag;
               this.vz[i] = this.vz[i] * drag;
               this.vy[i] = this.vy[i] * drag + this.lift[i] * deltaNow;
               this.x[i] = this.x[i] + this.vx[i] * deltaNow;
               this.y[i] = this.y[i] + this.vy[i] * deltaNow;
               this.z[i] = this.z[i] + this.vz[i] * deltaNow;
            }
         }
      }
   }

   private void remove(int vxIndex) {
      int vyIndex = --this.count;
      if (vxIndex != vyIndex) {
         this.x[vxIndex] = this.x[vyIndex];
         this.y[vxIndex] = this.y[vyIndex];
         this.z[vxIndex] = this.z[vyIndex];
         this.vx[vxIndex] = this.vx[vyIndex];
         this.vy[vxIndex] = this.vy[vyIndex];
         this.vz[vxIndex] = this.vz[vyIndex];
         this.lift[vxIndex] = this.lift[vyIndex];
         this.age[vxIndex] = this.age[vyIndex];
         this.life[vxIndex] = this.life[vyIndex];
         this.size[vxIndex] = this.size[vyIndex];
         this.phase[vxIndex] = this.phase[vyIndex];
         this.color[vxIndex] = this.color[vyIndex];
      }
   }

   void clear() {
      this.count = 0;
   }

   int count() {
      return this.count;
   }

   double x(int j) {
      return this.x[j];
   }

   double y(int j) {
      return this.y[j];
   }

   double z(int j) {
      return this.z[j];
   }

   float progress(int ageIndex) {
      return this.age[ageIndex] / this.life[ageIndex];
   }

   float size(int j) {
      return this.size[j];
   }

   float phase(int j) {
      return this.phase[j];
   }

   int color(int colorIndex) {
      return this.color[colorIndex];
   }
}
