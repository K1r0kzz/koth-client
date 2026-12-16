package dev.koth.engine.utils.visualfx;

public final class FootstepTracker {
   private double x;
   private double y;
   private double z;
   private double distance;
   private boolean initialized;
   private boolean grounded;
   private boolean left;
   public double dx;
   public double dz;

   public boolean left() {
      return this.left;
   }

   public boolean update(double nx, double ny, double nz, boolean onGround, boolean excluded, double spacing, double bodyYaw) {
      boolean emit = this.update(nx, ny, nz, onGround, excluded, spacing);
      if (emit && Double.isFinite(bodyYaw)) {
         double angle = Math.toRadians(bodyYaw % 360.0);
         this.dx = -Math.sin(angle);
         this.dz = Math.cos(angle);
      }

      return emit;
   }

   public boolean update(double nx, double ny, double nz, boolean onGround, boolean excluded, double spacing) {
      double mx = nx - this.x;
      double mz = nz - this.z;
      double dy = ny - this.y;
      double moved = Math.hypot(mx, mz);
      boolean valid = this.initialized && this.grounded && onGround && !excluded && Double.isFinite(moved) && moved < 2.0 && Math.abs(dy) < 0.76;
      this.x = nx;
      this.y = ny;
      this.z = nz;
      this.initialized = true;
      this.grounded = onGround && !excluded;
      if (!valid) {
         this.distance = 0.0;
         return false;
      } else if (moved < 0.002) {
         return false;
      } else {
         this.dx = mx / moved;
         this.dz = mz / moved;
         this.distance += moved;
         if (this.distance < Math.max(0.2, spacing)) {
            return false;
         } else {
            this.distance = this.distance % Math.max(0.2, spacing);
            this.left = !this.left;
            return true;
         }
      }
   }
}
