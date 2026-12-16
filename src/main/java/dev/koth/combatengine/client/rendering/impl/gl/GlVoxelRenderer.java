package dev.koth.combatengine.client.rendering.impl.gl;

import dev.koth.combatengine.client.rendering.api.Draw3D;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;

public final class GlVoxelRenderer implements Draw3D {
   private final LinkedHashSet<Long> voxels = new LinkedHashSet<>();
   private final Map<Long, Integer> colors = new HashMap<>();

   public static long key(int x, int y, int z) {
      return (long)(x & 2097151) << 42 | (long)(z & 2097151) << 21 | y & 2097151;
   }

   @Override
   public void voxel(int x, int y, int z, int argb) {
      long key = key(x, y, z);
      this.voxels.add(key);
      this.colors.put(key, argb);
   }

   public int voxelCount() {
      return this.voxels.size();
   }

   public int faceCount() {
      int faces = 0;

      for (long key : this.voxels) {
         int x = (int)(key >> 42 & 2097151L);
         int z = (int)(key >> 21 & 2097151L);
         int y = (int)(key & 2097151L);
         faces += 6;
         if (this.voxels.contains(key(x + 1, y, z))) {
            faces--;
         }

         if (this.voxels.contains(key(x, y + 1, z))) {
            faces--;
         }

         if (this.voxels.contains(key(x, y, z + 1))) {
            faces--;
         }
      }

      return faces;
   }

   public int colorOf(int x, int y, int z) {
      Integer argb = this.colors.get(key(x, y, z));
      return argb == null ? -1 : argb;
   }

   @Override
   public void box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int argb) {
   }

   @Override
   public void line(double x1, double y1, double z1, double x2, double y2, double z2, int argb) {
   }

   @Override
   public void tracer(double fromX, double fromY, double fromZ, double toX, double toY, double toZ, int argb) {
   }

   @Override
   public void particle(double x, double y, double z, float size, int argb) {
   }

   @Override
   public void flush() {
      this.voxels.clear();
      this.colors.clear();
   }

   @Override
   public int vertexCount() {
      return this.faceCount() * 4;
   }
}
