package dev.koth.module.visual.halo;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

// Geometry ported from KOTH.

public final class HaloVertexBuffer {
   private static final int MAX_VERTICES = 256;
   private static final int MAX_PIECES = 48;

   public final float[] worldX = new float[MAX_VERTICES];
   public final float[] worldY = new float[MAX_VERTICES];
   public final float[] worldZ = new float[MAX_VERTICES];
   public final float[] halfWidth = new float[MAX_VERTICES];
   public final float[] halfHeight = new float[MAX_VERTICES];
   public final float[] glowStrength = new float[MAX_VERTICES];
   public final float[] opacity = new float[MAX_VERTICES];
   public final float[] progress = new float[MAX_VERTICES];
   public final float[] emission = new float[MAX_VERTICES];
   public final int[] primaryColors = new int[MAX_VERTICES];
   public final int[] secondaryColors = new int[MAX_VERTICES];

   public float centreX, centreZ;
   public int vertexCount;
   public final int[] pieceStarts = new int[MAX_PIECES];
   public final int[] pieceVertexCounts = new int[MAX_PIECES];
   public final int[] pieceRenderModes = new int[MAX_PIECES];
   public final boolean[] pieceIsClosed = new boolean[MAX_PIECES];
   public final float[] pieceParameters = new float[MAX_PIECES];
   public int pieceCount;
   private int activePieceIndex = -1;

   public void clear() {
      this.vertexCount = 0;
      this.pieceCount = 0;
      this.activePieceIndex = -1;
   }

   public boolean beginPiece(int renderMode, boolean closed, float parameter) {
      if (this.pieceCount < MAX_PIECES && this.vertexCount < MAX_VERTICES) {
         this.activePieceIndex = this.pieceCount;
         this.pieceStarts[this.activePieceIndex] = this.vertexCount;
         this.pieceVertexCounts[this.activePieceIndex] = 0;
         this.pieceRenderModes[this.activePieceIndex] = renderMode;
         this.pieceIsClosed[this.activePieceIndex] = closed;
         this.pieceParameters[this.activePieceIndex] = parameter;
         return true;
      }

      this.activePieceIndex = -1;
      return false;
   }

   public void endPiece() {
      int completedPieceIndex = this.activePieceIndex;
      this.activePieceIndex = -1;
      if (completedPieceIndex >= 0) {
         int completedVertexCount = this.pieceVertexCounts[completedPieceIndex];
         if (completedVertexCount != 0
            && (this.pieceRenderModes[completedPieceIndex] != 0 || completedVertexCount >= 2)) {
            this.pieceCount = completedPieceIndex + 1;
         } else {
            this.vertexCount = this.pieceStarts[completedPieceIndex];
         }
      }
   }

   public void addVertex(float x, float y, float z, float width, float height, float glow,
      float alpha, float progressValue, float emissionValue, int primaryColor, int secondaryColor) {
      if (this.activePieceIndex >= 0 && this.vertexCount < MAX_VERTICES) {
         int vertexIndex = this.vertexCount++;
         this.worldX[vertexIndex] = x;
         this.worldY[vertexIndex] = y;
         this.worldZ[vertexIndex] = z;
         this.halfWidth[vertexIndex] = width;
         this.halfHeight[vertexIndex] = height;
         this.glowStrength[vertexIndex] = glow;
         this.opacity[vertexIndex] = alpha;
         this.progress[vertexIndex] = progressValue;
         this.emission[vertexIndex] = emissionValue;
         this.primaryColors[vertexIndex] = primaryColor;
         this.secondaryColors[vertexIndex] = secondaryColor;
         this.pieceVertexCounts[this.activePieceIndex]++;
      }
   }
}
