package dev.koth.visuals.module.impl.cosmetics.trail;

final class TrailPath {
   static final int CAPACITY = 2048;
   static final double SPACING = 0.08;
   static final double BREAK = 8.0;
   static final int MAX_FILL = 96;
   private final double[] x = new double[2048];
   private final double[] y = new double[2048];
   private final double[] z = new double[2048];
   private final double[] time = new double[2048];
   private final double[] odo = new double[2048];
   private final boolean[] runStart = new boolean[2048];
   private int start;
   private int count;
   private boolean hasHead;
   private double headX;
   private double headY;
   private double headZ;
   private double headTime;

   void follow(double lastX, double lastY, double lastZ, double clock) {
      if (!this.hasHead) {
         this.hasHead = true;
         this.moveHead(lastX, lastY, lastZ, clock);
         this.push(lastX, lastY, lastZ, clock, 0.0, true);
      } else {
         double deltaLastX = lastX - this.headX;
         double deltaLastY = lastY - this.headY;
         double deltaLastZ = lastZ - this.headZ;
         double length = Math.sqrt(deltaLastX * deltaLastX + deltaLastY * deltaLastY + deltaLastZ * deltaLastZ);
         if (length > 8.0) {
            this.moveHead(lastX, lastY, lastZ, clock);
            this.push(lastX, lastY, lastZ, clock, this.odo(this.count - 1), true);
         } else {
            if (length > 1.0E-4) {
               this.moveHead(lastX, lastY, lastZ, clock);
            }

            int index = this.index(this.count - 1);
            double headX = this.x[index];
            double headY = this.y[index];
            double headZ = this.z[index];
            double headTime = this.time[index];
            double headDistance = this.odo[index];
            double followDeltaLastX = lastX - headX;
            double followDeltaLastY = lastY - headY;
            double followDeltaLastZ = lastZ - headZ;
            double followLength = Math.sqrt(followDeltaLastX * followDeltaLastX + followDeltaLastY * followDeltaLastY + followDeltaLastZ * followDeltaLastZ);
            if (!(followLength < 0.08)) {
               int otherLength = (int)Math.min(followLength / 0.08, 96.0);
               double nextLength = otherLength == 96 ? followLength / otherLength : 0.08;

               for (int i = 1; i <= otherLength; i++) {
                  double localLength = i * nextLength / followLength;
                  this.push(headX + followDeltaLastX * localLength, headY + followDeltaLastY * localLength, headZ + followDeltaLastZ * localLength, headTime + (clock - headTime) * localLength, headDistance + i * nextLength, false);
               }
            }
         }
      }
   }

   void trim(double clock, double lifetime) {
      while (this.count > 1 && clock - this.time[this.index(1)] > lifetime) {
         this.start = (this.start + 1) % 2048;
         this.count--;
      }
   }

   boolean visible(double clock, double lifetime) {
      return this.hasHead && clock - this.headTime < lifetime;
   }

   void clear() {
      this.start = 0;
      this.count = 0;
      this.hasHead = false;
   }

   private void moveHead(double headX, double headY, double headZ, double headTime) {
      this.headX = headX;
      this.headY = headY;
      this.headZ = headZ;
      this.headTime = headTime;
   }

   private void push(double lastX, double lastY, double lastZ, double clock, double odo, boolean newRun) {
      if (this.count == 2048) {
         this.start = (this.start + 1) % 2048;
         this.count--;
      }

      int index = this.index(this.count);
      this.x[index] = lastX;
      this.y[index] = lastY;
      this.z[index] = lastZ;
      this.time[index] = clock;
      this.odo[index] = odo;
      this.runStart[index] = newRun || this.count == 0;
      this.count++;
   }

   private int index(int pointIndex) {
      return (this.start + pointIndex) % 2048;
   }

   int count() {
      return this.count;
   }

   double x(int pointIndex) {
      return this.x[this.index(pointIndex)];
   }

   double y(int pointIndex) {
      return this.y[this.index(pointIndex)];
   }

   double z(int pointIndex) {
      return this.z[this.index(pointIndex)];
   }

   double time(int cursor) {
      return this.time[this.index(cursor)];
   }

   double odo(int pointIndex) {
      return this.odo[this.index(pointIndex)];
   }

   boolean runStart(int pointIndex) {
      return this.runStart[this.index(pointIndex)];
   }

   boolean hasHead() {
      return this.hasHead;
   }

   double headX() {
      return this.headX;
   }

   double headY() {
      return this.headY;
   }

   double headZ() {
      return this.headZ;
   }

   double headTime() {
      return this.headTime;
   }

   double headOdo() {
      if (this.count == 0) {
         return 0.0;
      } else {
         int index = this.index(this.count - 1);
         double headX = this.headX - this.x[index];
         double headY = this.headY - this.y[index];
         double headZ = this.headZ - this.z[index];
         return this.odo[index] + Math.sqrt(headX * headX + headY * headY + headZ * headZ);
      }
   }
}
