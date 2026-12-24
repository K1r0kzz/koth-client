package dev.koth.visuals.render.esp;

final class EspMark {
   double minX;
   double minY;
   double minZ;
   double maxX;
   double maxY;
   double maxZ;
   double tx;
   double ty;
   double tz;
   int color;
   float appear;
   boolean present;
   float strength = 1.0F;
   float flash;
   double distance;
   Object data;

   void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
      this.minX = minX;
      this.minY = minY;
      this.minZ = minZ;
      this.maxX = maxX;
      this.maxY = maxY;
      this.maxZ = maxZ;
      this.tx = (minX + maxX) * 0.5;
      this.ty = (minY + maxY) * 0.5;
      this.tz = (minZ + maxZ) * 0.5;
   }

   void step(float dt) {
      this.appear = this.present ? 1.0F : 0.0F;
      this.flash = Math.max(0.0F, this.flash - dt * 2.6F);
   }

   boolean gone() {
      return !this.present;
   }
}
