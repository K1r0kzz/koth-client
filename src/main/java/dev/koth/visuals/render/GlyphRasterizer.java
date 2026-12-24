package dev.koth.visuals.render;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

final class GlyphRasterizer {
   static final int EM = 64;
   static final int SPREAD = 8;
   static final int OVERSAMPLE = 4;
   private static final float INF = 1.0E20F;

   private GlyphRasterizer() {
   }

   @Nullable
   static GlyphRasterizer.Raster rasterize(STBTTFontinfo stbttFontinfo, int glyphIndex) {
      float stbtt_ScaleForMappingEmToPixels = STBTruetype.stbtt_ScaleForMappingEmToPixels(stbttFontinfo, 256.0F);
      MemoryStack stackPush = MemoryStack.stackPush();

      int left;
      int top;
      int right;
      int bottom;
      try {
         IntBuffer mallocInt = stackPush.mallocInt(1);
         IntBuffer intBuffer = stackPush.mallocInt(1);
         IntBuffer rasterizeMallocInt = stackPush.mallocInt(1);
         IntBuffer otherMallocInt = stackPush.mallocInt(1);
         STBTruetype.stbtt_GetGlyphBitmapBox(stbttFontinfo, glyphIndex, stbtt_ScaleForMappingEmToPixels, stbtt_ScaleForMappingEmToPixels, mallocInt, intBuffer, rasterizeMallocInt, otherMallocInt);
         left = mallocInt.get(0);
         top = intBuffer.get(0);
         right = rasterizeMallocInt.get(0);
         bottom = otherMallocInt.get(0);
      } catch (Throwable error) {
         if (stackPush != null) {
            try {
               stackPush.close();
            } catch (Throwable rasterizeError) {
               error.addSuppressed(rasterizeError);
            }
         }

         throw error;
      }

      if (stackPush != null) {
         stackPush.close();
      }

      if (right > left && bottom > top) {
         int floorDiv = Math.floorDiv(left, 4) - 8;
         int rasterizeFloorDiv = Math.floorDiv(top, 4) - 8;
         int otherFloorDiv = -Math.floorDiv(-right, 4) + 8;
         int nextFloorDiv = -Math.floorDiv(-bottom, 4) + 8;
         int deltaFloorDiv = otherFloorDiv - floorDiv;
         int rasterizeDeltaFloorDiv = nextFloorDiv - rasterizeFloorDiv;
         int otherDeltaFloorDiv = deltaFloorDiv * 4;
         int nextDeltaFloorDiv = rasterizeDeltaFloorDiv * 4;
         int localDeltaFloorDiv = otherDeltaFloorDiv * nextDeltaFloorDiv;
         ByteBuffer memCalloc = MemoryUtil.memCalloc(localDeltaFloorDiv);
         float[] outer = new float[localDeltaFloorDiv];
         float[] inner = new float[localDeltaFloorDiv];

         try {
            int localFloorDiv = (top - rasterizeFloorDiv * 4) * otherDeltaFloorDiv + (left - floorDiv * 4);
            ByteBuffer memSlice = MemoryUtil.memSlice(memCalloc, localFloorDiv, localDeltaFloorDiv - localFloorDiv);
            STBTruetype.stbtt_MakeGlyphBitmap(stbttFontinfo, memSlice, right - left, bottom - top, otherDeltaFloorDiv, stbtt_ScaleForMappingEmToPixels, stbtt_ScaleForMappingEmToPixels, glyphIndex);

            for (int i = 0; i < localDeltaFloorDiv; i++) {
               float coverage = (memCalloc.get(i) & 255) / 255.0F;
               if (coverage <= 0.0F) {
                  outer[i] = 1.0E20F;
                  inner[i] = 0.0F;
               } else if (coverage >= 1.0F) {
                  outer[i] = 0.0F;
                  inner[i] = 1.0E20F;
               } else {
                  float offset = 0.5F - coverage;
                  outer[i] = offset > 0.0F ? offset * offset : 0.0F;
                  inner[i] = offset < 0.0F ? offset * offset : 0.0F;
               }
            }
         } finally {
            MemoryUtil.memFree(memCalloc);
         }

         int secondDeltaFloorDiv = Math.max(otherDeltaFloorDiv, nextDeltaFloorDiv);
         float[] scratch = new float[secondDeltaFloorDiv];
         float[] bounds = new float[secondDeltaFloorDiv + 1];
         int[] sites = new int[secondDeltaFloorDiv];
         edt(outer, otherDeltaFloorDiv, nextDeltaFloorDiv, scratch, sites, bounds);
         edt(inner, otherDeltaFloorDiv, nextDeltaFloorDiv, scratch, sites, bounds);
         byte[] bytes = new byte[deltaFloorDiv * rasterizeDeltaFloorDiv];
         int spread = 2;

         for (int j = 0; j < rasterizeDeltaFloorDiv; j++) {
            int sourceY = j * 4 + spread;

            for (int k = 0; k < deltaFloorDiv; k++) {
               int sourceX = k * 4 + spread;
               float signed = signed(outer, inner, (sourceY - 1) * otherDeltaFloorDiv + sourceX - 1)
                  + signed(outer, inner, (sourceY - 1) * otherDeltaFloorDiv + sourceX)
                  + signed(outer, inner, sourceY * otherDeltaFloorDiv + sourceX - 1)
                  + signed(outer, inner, sourceY * otherDeltaFloorDiv + sourceX);
               signed = signed * 0.25F / 4.0F;
               float rasterizeSigned = 0.5F - signed / 16.0F;
               int otherSigned = Math.round(Math.max(0.0F, Math.min(1.0F, rasterizeSigned)) * 255.0F);
               bytes[j * deltaFloorDiv + k] = (byte)otherSigned;
            }
         }

         return new GlyphRasterizer.Raster(deltaFloorDiv, rasterizeDeltaFloorDiv, bytes, floorDiv, rasterizeFloorDiv);
      } else {
         return null;
      }
   }

   private static float signed(float[] outer, float[] inner, int deltaFloorDiv) {
      return (float)(Math.sqrt(outer[deltaFloorDiv]) - Math.sqrt(inner[deltaFloorDiv]));
   }

   private static void edt(float[] grid, int deltaFloorDiv, int edtDeltaFloorDiv, float[] scratch, int[] sites, float[] bounds) {
      for (int i = 0; i < deltaFloorDiv; i++) {
         edt1d(grid, i, deltaFloorDiv, edtDeltaFloorDiv, scratch, sites, bounds);
      }

      for (int j = 0; j < edtDeltaFloorDiv; j++) {
         edt1d(grid, j * deltaFloorDiv, 1, deltaFloorDiv, scratch, sites, bounds);
      }
   }

   private static void edt1d(float[] grid, int value, int deltaFloorDiv, int edt1dDeltaFloorDiv, float[] scratch, int[] sites, float[] bounds) {
      sites[0] = 0;
      bounds[0] = -1.0E20F;
      bounds[1] = 1.0E20F;
      scratch[0] = grid[value];
      int count = 0;

      for (int j = 1; j < edt1dDeltaFloorDiv; j++) {
         scratch[j] = grid[value + j * deltaFloorDiv];
         float square = (float)j * j;

         float cross;
         do {
            int site = sites[count];
            cross = (scratch[j] - scratch[site] + square - (float)site * site) / (j - site) / 2.0F;
         } while (cross <= bounds[count] && --count > -1);

         sites[++count] = j;
         bounds[count] = cross;
         bounds[count + 1] = 1.0E20F;
      }

      count = 0;

      for (int i = 0; i < edt1dDeltaFloorDiv; i++) {
         while (bounds[count + 1] < i) {
            count++;
         }

         int nearest = sites[count];
         float gap = i - nearest;
         grid[value + i * deltaFloorDiv] = scratch[nearest] + gap * gap;
      }
   }

   record Raster(int width, int height, byte[] data, int originX, int originY) {
   }
}
