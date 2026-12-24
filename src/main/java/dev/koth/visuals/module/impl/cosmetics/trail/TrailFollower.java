package dev.koth.visuals.module.impl.cosmetics.trail;

final class TrailFollower {
   final TrailPath path = new TrailPath();
   final MoteParticles motes = new MoteParticles();
   private float speed;
   private double lastX;
   private double lastY;
   private double lastZ;
   private boolean placed;
   private float owed;
   private int random;
   boolean seen;
   private double groundY = Double.NaN;

   TrailFollower(int seed) {
      this.random = seed * 625341585 | 1;
   }

   void follow(double lastX, double lastY, double lastZ, double clock, float deltaNow, TrailStyle style, int[] palette, float floatValue, float lifetime) {
      if (this.placed && deltaNow > 0.0F) {
         double deltaLastX = lastX - this.lastX;
         double deltaLastY = lastY - this.lastY;
         double deltaLastZ = lastZ - this.lastZ;
         float length = (float)Math.sqrt(deltaLastX * deltaLastX + deltaLastY * deltaLastY + deltaLastZ * deltaLastZ);
         float followLength = length > 8.0 ? 0.0F : length / deltaNow;
         this.speed = this.speed + (followLength - this.speed) * (1.0F - (float)Math.exp(-deltaNow * 10.0F));
      }

      double endLastX = this.placed ? this.lastX : lastX;
      double endLastY = this.placed ? this.lastY : lastY;
      double endLastZ = this.placed ? this.lastZ : lastZ;
      this.placed = true;
      this.lastX = lastX;
      this.lastY = lastY;
      this.lastZ = lastZ;
      this.path.follow(lastX, lastY, lastZ, clock);
      this.path.trim(clock, lifetime);
      this.motes.update(deltaNow);
      if (deltaNow > 0.0F && style == TrailStyle.STARDUST) {
         this.leaveMotes(endLastX, endLastY, endLastZ, lastX, lastY, lastZ, deltaNow, palette, floatValue, lifetime);
      }
   }

   double ground(boolean onGround, double entityY, double anchorY) {
      if (onGround || Double.isNaN(this.groundY)) {
         this.groundY = onGround ? entityY : anchorY;
      } else if (anchorY < this.groundY) {
         this.groundY = anchorY;
      }

      float blend = TrailGeometry.smoothstep(1.3F, 2.6F, (float)(anchorY - this.groundY));
      return this.groundY + (anchorY - this.groundY) * blend;
   }

   void idle(double clock, float deltaNow, float lifetime) {
      this.path.trim(clock, lifetime);
      this.motes.update(deltaNow);
      this.placed = false;
      this.speed = 0.0F;
   }

   boolean finished(double clock, float lifetime) {
      return !this.path.visible(clock, lifetime) && this.motes.count() == 0;
   }

   void clear() {
      this.path.clear();
      this.motes.clear();
      this.placed = false;
      this.speed = 0.0F;
      this.owed = 0.0F;
      this.groundY = Double.NaN;
   }

   float speed() {
      return this.speed;
   }

   private void leaveMotes(double endLastX, double lastY, double lastZ, double lastX, double endLastY, double endLastZ, float deltaNow, int[] palette, float floatValue, float lifetime) {
      float speed = Math.min(this.speed, 12.0F);
      if (!(speed < 0.4F)) {
         this.owed += speed * 6.5F * deltaNow;
         int owed = Math.min((int)this.owed, 24);
         this.owed = this.owed - (int)this.owed;

         for (int i = 0; i < owed; i++) {
            float along = this.next();
            double thirdLastX = endLastX + (lastX - endLastX) * along;
            double thirdLastY = lastY + (endLastY - lastY) * along;
            double thirdLastZ = lastZ + (endLastZ - lastZ) * along;
            float angle = this.next() * (float) (Math.PI * 2);
            float length = (float)Math.sqrt(this.next()) * 0.3F * floatValue;
            float leaveMotesFloatValue = this.next();
            leaveMotesFloatValue = leaveMotesFloatValue * leaveMotesFloatValue * 1.05F * floatValue;
            float otherFloatValue = (0.09F + 0.07F * this.next() * this.next()) * floatValue;
            float spread = 0.22F;
            this.motes
               .spawn(
                  thirdLastX + Math.cos(angle) * length,
                  thirdLastY + 0.05 + leaveMotesFloatValue,
                  thirdLastZ + Math.sin(angle) * length,
                  (this.next() - 0.5F) * spread,
                  0.12F + 0.22F * this.next(),
                  (this.next() - 0.5F) * spread,
                  0.04F + 0.08F * this.next(),
                  (0.6F + 0.5F * this.next()) * lifetime,
                  otherFloatValue,
                  this.next(),
                  this.color(palette)
               );
         }
      }
   }

   private int color(int[] palette) {
      float pick = this.next();
      int baseColor = pick < 0.42F ? palette[0] : (pick < 0.8F ? palette[1] : palette[2]);
      float lighten = this.next() * this.next() * 0.4F;
      int red = baseColor >> 16 & 0xFF;
      int green = baseColor >> 8 & 0xFF;
      int blue = baseColor & 0xFF;
      red += (int)((255 - red) * lighten);
      green += (int)((255 - green) * lighten);
      blue += (int)((255 - blue) * lighten);
      return red << 16 | green << 8 | blue;
   }

   private float next() {
      int state = this.random;
      state ^= state << 13;
      state ^= state >>> 17;
      state ^= state << 5;
      this.random = state;
      return (state >>> 8) / 1.6777216E7F;
   }
}
