package dev.koth.visuals.module.impl.cosmetics.halo;

final class StrokeMesh {
   static final int MAX_POINTS = 256;
   static final int MAX_STROKES = 48;
   static final int LINE = 0;
   static final int DOT = 1;
   final float[] x = new float[256];
   final float[] y = new float[256];
   final float[] z = new float[256];
   final float[] width = new float[256];
   final float[] reach = new float[256];
   final float[] core = new float[256];
   final float[] glow = new float[256];
   final float[] opacity = new float[256];
   final float[] white = new float[256];
   final int[] coreColour = new int[256];
   final int[] glowColour = new int[256];
   int points;
   final int[] first = new int[48];
   final int[] count = new int[48];
   final int[] kind = new int[48];
   final boolean[] closed = new boolean[48];
   final float[] sparkle = new float[48];
   int strokes;
   private int open = -1;

   void clear() {
      this.points = 0;
      this.strokes = 0;
      this.open = -1;
   }

   boolean begin(int strokeKind, boolean loop, float alpha) {
      if (this.strokes < 48 && this.points < 256) {
         this.open = this.strokes;
         this.first[this.open] = this.points;
         this.count[this.open] = 0;
         this.kind[this.open] = strokeKind;
         this.closed[this.open] = loop;
         this.sparkle[this.open] = alpha;
         return true;
      } else {
         this.open = -1;
         return false;
      }
   }

   void end() {
      int open = this.open;
      this.open = -1;
      if (open >= 0) {
         int pointCount = this.count[open];
         if (pointCount != 0 && (this.kind[open] != 0 || pointCount >= 2)) {
            this.strokes = open + 1;
         } else {
            this.points = this.first[open];
         }
      }
   }

   void point(float placeX, float placeY, float placeZ, float width, float reach, float core, float glow, float opacity, float white, int coreColour, int glowColour) {
      if (this.open >= 0 && this.points < 256) {
         int widthIndex = this.points++;
         this.x[widthIndex] = placeX;
         this.y[widthIndex] = placeY;
         this.z[widthIndex] = placeZ;
         this.width[widthIndex] = width;
         this.reach[widthIndex] = reach;
         this.core[widthIndex] = core;
         this.glow[widthIndex] = glow;
         this.opacity[widthIndex] = opacity;
         this.white[widthIndex] = white;
         this.coreColour[widthIndex] = coreColour;
         this.glowColour[widthIndex] = glowColour;
         this.count[this.open]++;
      }
   }
}
