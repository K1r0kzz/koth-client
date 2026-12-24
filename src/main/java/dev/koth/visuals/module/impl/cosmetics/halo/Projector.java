package dev.koth.visuals.module.impl.cosmetics.halo;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.joml.Matrix4f;
import org.joml.Vector4f;

final class Projector {
   static final int MAX_PIECES = 64;
   static final int MAX_POINTS = 288;
   static final int BYTES = 15984;
   private final float[] mx = new float[256];
   private final float[] my = new float[256];
   private final float[] mDist = new float[256];
   private final float[] mScale = new float[256];
   private final float[] mSide = new float[256];
   private final float[] x = new float[288];
   private final float[] y = new float[288];
   private final float[] dist = new float[288];
   private final float[] width = new float[288];
   private final float[] reach = new float[288];
   private final float[] core = new float[288];
   private final float[] glow = new float[288];
   private final float[] opacity = new float[288];
   private final float[] white = new float[288];
   private final int[] coreColour = new int[288];
   private final int[] glowColour = new int[288];
   private int points;
   private final int[] first = new int[64];
   private final int[] count = new int[64];
   private final int[] kind = new int[64];
   private final int[] order = new int[64];
   private final float[] sparkle = new float[64];
   private final float[] depth = new float[64];
   private final float[] rect = new float[256];
   private int pieces;
   private float x0;
   private float y0;
   private float x1;
   private float y1;
   private final Vector4f clip = new Vector4f();
   private final float[] matrix = new float[16];

   boolean project(StrokeMesh mesh, Projector.View view) {
      this.points = 0;
      this.pieces = 0;
      if (mesh.strokes != 0 && !(view.fade <= 0.003F) && view.width > 0 && view.height > 0) {
         float deltaCentreX = view.centreX - view.camX;
         float deltaCentreY = view.centreY - view.camY;
         float deltaCentreZ = view.centreZ - view.camZ;

         for (int i = 0; i < mesh.points; i++) {
            this.clip.set(mesh.x[i], mesh.y[i], mesh.z[i], 1.0F);
            view.viewProj.transform(this.clip);
            if (this.clip.w < 0.02F) {
               return false;
            }

            this.mx[i] = (this.clip.x / this.clip.w * 0.5F + 0.5F) * view.width;
            this.my[i] = (this.clip.y / this.clip.w * 0.5F + 0.5F) * view.height;
            this.mScale[i] = view.focal / this.clip.w;
            float camX = mesh.x[i] - view.camX;
            float camY = mesh.y[i] - view.camY;
            float camZ = mesh.z[i] - view.camZ;
            this.mDist[i] = (float)Math.sqrt(camX * camX + camY * camY + camZ * camZ);
            this.mSide[i] = (mesh.x[i] - view.centreX) * deltaCentreX + (mesh.y[i] - view.centreY) * deltaCentreY + (mesh.z[i] - view.centreZ) * deltaCentreZ;
         }

         for (int j = 0; j < mesh.strokes; j++) {
            if (mesh.kind[j] == 1) {
               if (this.beginPiece(1, mesh.sparkle[j])) {
                  this.copy(mesh, mesh.first[j]);
                  this.endPiece();
               }
            } else {
               this.cut(mesh, j);
            }
         }

         if (this.pieces == 0) {
            return false;
         } else {
            int orderIndex = 0;

            while (orderIndex < this.pieces) {
               this.order[orderIndex] = orderIndex++;
            }

            for (int k = 1; k < this.pieces; k++) {
               int depthIndex = this.order[k];
               float pieceDepth = this.depth[depthIndex];

               int projectOrderIndex;
               for (projectOrderIndex = k - 1; projectOrderIndex >= 0 && this.depth[this.order[projectOrderIndex]] < pieceDepth; projectOrderIndex--) {
                  this.order[projectOrderIndex + 1] = this.order[projectOrderIndex];
               }

               this.order[projectOrderIndex + 1] = depthIndex;
            }

            this.x0 = Math.max(0.0F, this.x0);
            this.y0 = Math.max(0.0F, this.y0);
            this.x1 = Math.min((float)view.width, this.x1);
            this.y1 = Math.min((float)view.height, this.y1);
            return this.x1 > this.x0 && this.y1 > this.y0;
         }
      } else {
         return false;
      }
   }

   private void cut(StrokeMesh mesh, int firstIndex) {
      int mSideIndex = mesh.first[firstIndex];
      int cutMSideIndex = mesh.count[firstIndex];
      boolean shouldNear = mesh.closed[firstIndex] && cutMSideIndex > 2;
      int total = 0;
      if (shouldNear) {
         total = -1;

         for (int i = 0; i < cutMSideIndex; i++) {
            if (near(this.mSide[mSideIndex + i]) != near(this.mSide[mSideIndex + (i + cutMSideIndex - 1) % cutMSideIndex])) {
               total = i;
               break;
            }
         }

         if (total < 0) {
            if (this.beginPiece(0, 0.0F)) {
               for (int j = 0; j <= cutMSideIndex; j++) {
                  this.copy(mesh, mSideIndex + j % cutMSideIndex);
               }

               this.endPiece();
            }

            return;
         }
      }

      int otherMSideIndex = shouldNear ? cutMSideIndex : cutMSideIndex - 1;
      int mScaleIndex = mSideIndex + total;
      if (this.beginPiece(0, 0.0F)) {
         if (shouldNear) {
            this.crossing(mesh, mSideIndex + (total + cutMSideIndex - 1) % cutMSideIndex, mScaleIndex);
         }

         this.copy(mesh, mScaleIndex);

         for (int k = 1; k <= otherMSideIndex; k++) {
            int nextMSideIndex = mSideIndex + (total + k) % cutMSideIndex;
            if (near(this.mSide[mScaleIndex]) != near(this.mSide[nextMSideIndex])) {
               this.crossing(mesh, mScaleIndex, nextMSideIndex);
               this.endPiece();
               if (!this.beginPiece(0, 0.0F)) {
                  return;
               }

               this.crossing(mesh, mScaleIndex, nextMSideIndex);
            }

            if (!shouldNear || k != otherMSideIndex) {
               this.copy(mesh, nextMSideIndex);
            }

            mScaleIndex = nextMSideIndex;
         }

         this.endPiece();
      }
   }

   private static boolean near(float near) {
      return near < 0.0F;
   }

   private boolean beginPiece(int pieceKind, float glitter) {
      if (this.pieces < 64 && this.points < 288) {
         int pieces = this.pieces;
         this.first[pieces] = this.points;
         this.count[pieces] = 0;
         this.kind[pieces] = pieceKind;
         this.sparkle[pieces] = glitter;
         return true;
      } else {
         return false;
      }
   }

   private void endPiece() {
      int pieces = this.pieces;
      int pointCount = this.count[pieces];
      if (pointCount != 0 && (this.kind[pieces] != 0 || pointCount >= 2)) {
         float depthSum = 0.0F;
         float min = Float.MAX_VALUE;
         float endPieceMin = Float.MAX_VALUE;
         float max = -Float.MAX_VALUE;
         float endPieceMax = -Float.MAX_VALUE;
         boolean sparkling = this.kind[pieces] == 1 && this.sparkle[pieces] > 0.0F;

         for (int i = this.first[pieces]; i < this.first[pieces] + pointCount; i++) {
            depthSum += this.dist[i];
            float margin = this.width[i] + this.reach[i] * (sparkling ? 1.4F : 1.0F) + 1.5F;
            min = Math.min(min, this.x[i] - margin);
            endPieceMin = Math.min(endPieceMin, this.y[i] - margin);
            max = Math.max(max, this.x[i] + margin);
            endPieceMax = Math.max(endPieceMax, this.y[i] + margin);
         }

         this.depth[pieces] = depthSum / pointCount;
         this.rect[pieces * 4] = min;
         this.rect[pieces * 4 + 1] = endPieceMin;
         this.rect[pieces * 4 + 2] = max;
         this.rect[pieces * 4 + 3] = endPieceMax;
         if (this.pieces == 0) {
            this.x0 = min;
            this.y0 = endPieceMin;
            this.x1 = max;
            this.y1 = endPieceMax;
         } else {
            this.x0 = Math.min(this.x0, min);
            this.y0 = Math.min(this.y0, endPieceMin);
            this.x1 = Math.max(this.x1, max);
            this.y1 = Math.max(this.y1, endPieceMax);
         }

         this.pieces++;
      } else {
         this.points = this.first[pieces];
      }
   }

   private void copy(StrokeMesh mesh, int mScaleIndex) {
      if (this.points < 288) {
         int distIndex = this.points++;
         float scale = this.mScale[mScaleIndex];
         this.x[distIndex] = this.mx[mScaleIndex];
         this.y[distIndex] = this.my[mScaleIndex];
         this.dist[distIndex] = this.mDist[mScaleIndex];
         this.width[distIndex] = mesh.width[mScaleIndex] * scale;
         this.reach[distIndex] = mesh.reach[mScaleIndex] * scale;
         this.core[distIndex] = mesh.core[mScaleIndex];
         this.glow[distIndex] = mesh.glow[mScaleIndex];
         this.opacity[distIndex] = mesh.opacity[mScaleIndex];
         this.white[distIndex] = mesh.white[mScaleIndex];
         this.coreColour[distIndex] = mesh.coreColour[mScaleIndex];
         this.glowColour[distIndex] = mesh.glowColour[mScaleIndex];
         this.count[this.pieces]++;
      }
   }

   private void crossing(StrokeMesh mesh, int mSideIndex, int mScaleIndex) {
      if (this.points < 288) {
         float sideA = this.mSide[mSideIndex];
         float sideB = this.mSide[mScaleIndex];
         float progress = Math.abs(sideA - sideB) < 1.0E-9F ? 0.5F : Math.clamp(sideA / (sideA - sideB), 0.0F, 1.0F);
         int distIndex = this.points++;
         float crossingProgress = lerp(this.mScale[mSideIndex], this.mScale[mScaleIndex], progress);
         this.x[distIndex] = lerp(this.mx[mSideIndex], this.mx[mScaleIndex], progress);
         this.y[distIndex] = lerp(this.my[mSideIndex], this.my[mScaleIndex], progress);
         this.dist[distIndex] = lerp(this.mDist[mSideIndex], this.mDist[mScaleIndex], progress);
         this.width[distIndex] = lerp(mesh.width[mSideIndex], mesh.width[mScaleIndex], progress) * crossingProgress;
         this.reach[distIndex] = lerp(mesh.reach[mSideIndex], mesh.reach[mScaleIndex], progress) * crossingProgress;
         this.core[distIndex] = lerp(mesh.core[mSideIndex], mesh.core[mScaleIndex], progress);
         this.glow[distIndex] = lerp(mesh.glow[mSideIndex], mesh.glow[mScaleIndex], progress);
         this.opacity[distIndex] = lerp(mesh.opacity[mSideIndex], mesh.opacity[mScaleIndex], progress);
         this.white[distIndex] = lerp(mesh.white[mSideIndex], mesh.white[mScaleIndex], progress);
         this.coreColour[distIndex] = progress < 0.5F ? mesh.coreColour[mSideIndex] : mesh.coreColour[mScaleIndex];
         this.glowColour[distIndex] = progress < 0.5F ? mesh.glowColour[mSideIndex] : mesh.glowColour[mScaleIndex];
         this.count[this.pieces]++;
      }
   }

   private static float lerp(float from, float to, float progress) {
      return from + (to - from) * progress;
   }

   ByteBuffer pack(Projector.View view, ByteBuffer staging) {
      staging.order(ByteOrder.nativeOrder());
      view.inverse.get(this.matrix);

      for (float element : this.matrix) {
         staging.putFloat(element);
      }

      vec4(staging, view.width, view.height, this.pieces, view.depth ? 1.0F : 0.0F);
      vec4(staging, this.x0, this.y0, this.x1, this.y1);
      vec4(staging, view.centreX - view.camX, view.centreY - view.camY, view.centreZ - view.camZ, Math.clamp(view.fade, 0.0F, 1.0F));

      for (int i = 0; i < 64; i++) {
         if (i >= this.pieces) {
            vec4(staging, 0.0F, 0.0F, 0.0F, 0.0F);
            vec4(staging, 0.0F, 0.0F, 0.0F, 0.0F);
         } else {
            int firstIndex = this.order[i];
            vec4(staging, this.first[firstIndex], this.count[firstIndex], this.kind[firstIndex], this.sparkle[firstIndex]);
            vec4(staging, this.rect[firstIndex * 4], this.rect[firstIndex * 4 + 1], this.rect[firstIndex * 4 + 2], this.rect[firstIndex * 4 + 3]);
         }
      }

      for (int j = 0; j < this.points; j++) {
         vec4(staging, this.x[j], this.y[j], this.dist[j], this.width[j]);
         vec4(staging, this.reach[j], this.core[j], this.glow[j], this.opacity[j]);
         vec4(staging, packed(this.coreColour[j]), packed(this.glowColour[j]), this.white[j], 0.0F);
      }

      return staging.flip();
   }

   private static void vec4(ByteBuffer staging, float startX, float startY, float endX, float endY) {
      staging.putFloat(startX).putFloat(startY).putFloat(endX).putFloat(endY);
   }

   private static float packed(int rgb) {
      return (rgb >>> 16 & 0xFF) + (rgb >>> 8 & 0xFF) * 256.0F + (rgb & 0xFF) * 65536.0F;
   }

   String stats() {
      return this.pieces + " pieces, " + this.points + " points, " + Math.round(this.x1 - this.x0) + "x" + Math.round(this.y1 - this.y0) + " px";
   }

   static final class View {
      final Matrix4f viewProj = new Matrix4f();
      final Matrix4f inverse = new Matrix4f();
      float camX;
      float camY;
      float camZ;
      float focal;
      int width;
      int height;
      boolean depth;
      float centreX;
      float centreY;
      float centreZ;
      float fade = 1.0F;
   }
}
