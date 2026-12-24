package dev.koth.visuals.render.esp;

import java.nio.ByteBuffer;
import org.lwjgl.system.MemoryUtil;

final class VertexBatch implements AutoCloseable {
   static final int KIND_EDGE = 0;
   static final int KIND_FACE = 1;
   static final int KIND_TRACER = 2;
   static final int KIND_LINE = 3;
   static final int KIND_DOT = 4;
   static final int KIND_FILL = 5;
   static final int KIND_GLOW = 6;
   static final int KIND_ARROW = 7;
   static final int VERTEX = 100;
   static final int QUAD = 400;
   private ByteBuffer vertices = MemoryUtil.memAlloc(409600);
   private int vertexCount;
   private ByteBuffer lines = MemoryUtil.memAlloc(102400);
   private int lineVertexCount;
   private boolean toLines;
   private float boxX0;
   private float boxY0;
   private float boxZ0;
   private float boxX1;
   private float boxY1;
   private float boxZ1;
   private float self;

   void reset() {
      this.vertices.clear();
      this.vertexCount = 0;
      this.lines.clear();
      this.lineVertexCount = 0;
      this.noBox();
   }

   int quads() {
      return (this.vertexCount + this.lineVertexCount) / 4;
   }

   int boxQuads() {
      return this.vertexCount / 4;
   }

   int lineQuads() {
      return this.lineVertexCount / 4;
   }

   ByteBuffer boxData() {
      return this.vertices.duplicate().flip();
   }

   ByteBuffer lineData() {
      return this.lines.duplicate().flip();
   }

   void box(float minX, float minY, float minZ, float maxX, float maxY, float maxZ, float ownStrength) {
      this.boxX0 = minX;
      this.boxY0 = minY;
      this.boxZ0 = minZ;
      this.boxX1 = maxX;
      this.boxY1 = maxY;
      this.boxZ1 = maxZ;
      this.self = ownStrength;
   }

   void noBox() {
      this.box(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
   }

   private void vertex(
      float posX,
      float posY,
      float posZ,
      float kind,
      float uvX,
      float uvY,
      float uvZ,
      float uvW,
      float radiiX,
      float radiiY,
      float radiiZ,
      float radiiW,
      float paramsX,
      float paramsY,
      float paramsZ,
      float paramsW,
      float extraW,
      int color
   ) {
      ByteBuffer buffer;
      if (this.toLines) {
         if (this.lines.remaining() < 100) {
            this.lines = MemoryUtil.memRealloc(this.lines, this.lines.capacity() * 2);
         }

         buffer = this.lines;
         this.lineVertexCount++;
      } else {
         if (this.vertices.remaining() < 100) {
            this.vertices = MemoryUtil.memRealloc(this.vertices, this.vertices.capacity() * 2);
         }

         buffer = this.vertices;
         this.vertexCount++;
      }

      buffer.putFloat(posX).putFloat(posY).putFloat(posZ).putFloat(kind);
      buffer.putFloat(uvX).putFloat(uvY).putFloat(uvZ).putFloat(uvW);
      buffer.putFloat(radiiX).putFloat(radiiY).putFloat(radiiZ).putFloat(radiiW);
      buffer.putFloat(paramsX).putFloat(paramsY).putFloat(paramsZ).putFloat(paramsW);
      buffer.putFloat(this.boxX0).putFloat(this.boxY0).putFloat(this.boxZ0).putFloat(this.self);
      buffer.putFloat(this.boxX1).putFloat(this.boxY1).putFloat(this.boxZ1).putFloat(extraW);
      buffer.put((byte)(color >> 16)).put((byte)(color >> 8)).put((byte)color).put((byte)(color >>> 24));
   }

   void edge(
      float cornerX,
      float cornerY,
      float cornerZ,
      float uvX,
      float uvY,
      float uvZ,
      int color,
      float radius,
      float reach,
      float seen,
      float hidden,
      float waveStart,
      float waveEnd,
      boolean growsFromStart,
      float appear,
      float glint
   ) {
      for (int i = 0; i < 4; i++) {
         this.vertex(cornerX, cornerY, cornerZ, 0.0F, uvX, uvY, uvZ, glint, radius, reach, seen, hidden, waveStart, waveEnd, growsFromStart ? 1.0F : 0.0F, appear, 0.0F, color);
      }
   }

   void face(
      float localMinX,
      float localMinY,
      float localMinZ,
      float localMaxX,
      float posY,
      float posZ,
      float posX,
      float localMaxY,
      float localMaxZ,
      float faceLocalMinX,
      float faceLocalMaxY,
      float faceLocalMaxZ,
      float sizeX,
      float sizeY,
      int color,
      float rim,
      int sides,
      float seen,
      float hidden,
      float appear,
      float flash,
      float rimWeight
   ) {
      this.vertex(localMinX, localMinY, localMinZ, 1.0F, 0.0F, 0.0F, sizeX, sizeY, rim, sides, seen, hidden, appear, flash, 0.0F, 0.0F, rimWeight, color);
      this.vertex(localMaxX, posY, posZ, 1.0F, 1.0F, 0.0F, sizeX, sizeY, rim, sides, seen, hidden, appear, flash, 0.0F, 0.0F, rimWeight, color);
      this.vertex(posX, localMaxY, localMaxZ, 1.0F, 1.0F, 1.0F, sizeX, sizeY, rim, sides, seen, hidden, appear, flash, 0.0F, 0.0F, rimWeight, color);
      this.vertex(faceLocalMinX, faceLocalMaxY, faceLocalMaxZ, 1.0F, 0.0F, 1.0F, sizeX, sizeY, rim, sides, seen, hidden, appear, flash, 0.0F, 0.0F, rimWeight, color);
   }

   void fill(
      float localMinX,
      float localMinY,
      float localMinZ,
      float localMaxX,
      float posY,
      float posZ,
      float posX,
      float localMaxY,
      float localMaxZ,
      float fillLocalMinX,
      float fillLocalMaxY,
      float endPosZ,
      int color,
      float shade,
      float seen,
      float hidden,
      float flash
   ) {
      this.vertex(localMinX, localMinY, localMinZ, 5.0F, shade, flash, 0.0F, 0.0F, 0.0F, 0.0F, seen, hidden, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color);
      this.vertex(localMaxX, posY, posZ, 5.0F, shade, flash, 0.0F, 0.0F, 0.0F, 0.0F, seen, hidden, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color);
      this.vertex(posX, localMaxY, localMaxZ, 5.0F, shade, flash, 0.0F, 0.0F, 0.0F, 0.0F, seen, hidden, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color);
      this.vertex(fillLocalMinX, fillLocalMaxY, endPosZ, 5.0F, shade, flash, 0.0F, 0.0F, 0.0F, 0.0F, seen, hidden, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color);
   }

   void glow(
      float xCoord,
      float posY,
      float zCoord,
      float uvX,
      float uvY,
      float uvZ,
      int color,
      float worldWidth,
      float minWidth,
      float maxWidth,
      float seen,
      float hidden,
      float peak
   ) {
      for (int i = 0; i < 4; i++) {
         this.vertex(xCoord, posY, zCoord, 6.0F, uvX, uvY, uvZ, worldWidth, minWidth, maxWidth, seen, hidden, peak, 0.0F, 0.0F, 0.0F, 0.0F, color);
      }
   }

   void tracer(float x, float y, float z, int color, float radius, float strength, float node) {
      this.toLines = true;

      for (int i = 0; i < 4; i++) {
         this.vertex(x, y, z, 2.0F, 0.0F, node, 0.0F, 0.0F, radius, radius, strength, strength, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color);
      }

      this.toLines = false;
   }

   void arrow(float x, float y, float z, int color, float ring, float size, float reach, float glow, float strength) {
      this.toLines = true;

      for (int i = 0; i < 4; i++) {
         this.vertex(x, y, z, 7.0F, ring, size, reach, glow, 0.0F, 0.0F, strength, strength, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color);
      }

      this.toLines = false;
   }

   void line(float startX, float startY, float endX, float endY, int color, float radius, float reach, float strength, float appear, boolean fromStart) {
      this.toLines = true;

      for (int i = 0; i < 4; i++) {
         this.vertex(startX, startY, 0.0F, 3.0F, endX, endY, appear, fromStart ? 1.0F : 0.0F, radius, reach, strength, strength, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color);
      }

      this.toLines = false;
   }

   void dot(float x, float y, float z, int color, float radius, float reach, float seen, float hidden) {
      for (int i = 0; i < 4; i++) {
         this.vertex(x, y, z, 4.0F, radius, reach, 0.0F, 0.0F, 0.0F, 0.0F, seen, hidden, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, color);
      }
   }

   @Override
   public void close() {
      MemoryUtil.memFree(this.vertices);
      MemoryUtil.memFree(this.lines);
      this.vertices = MemoryUtil.memAlloc(6400);
      this.lines = MemoryUtil.memAlloc(6400);
      this.vertexCount = 0;
      this.lineVertexCount = 0;
   }
}
