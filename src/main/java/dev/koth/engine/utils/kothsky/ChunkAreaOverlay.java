package dev.koth.engine.utils.kothsky;

import dev.koth.engine.render.VertexBuilderUtils;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.util.math.ChunkPos;
import org.joml.Matrix4f;

public final class ChunkAreaOverlay {
   private final Map<Long, Float> shown = new HashMap<>();
   private final Set<Long> pending = new HashSet<>();
   private long previous;
   private long pendingSince;
   private long lastAdded;
   private static final int[][] SIDES = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

   public void clear() {
      this.shown.clear();
      this.pending.clear();
      this.previous = this.pendingSince = this.lastAdded = 0L;
   }

   public void draw(Set<Long> chunks, int color, boolean tracers) {
      long now = System.nanoTime();
      float dt = this.previous == 0L ? 0.0F : (float)(now - this.previous) / 1.0E9F;
      this.previous = now;
      if (dt > 0.5F) {
         this.shown.clear();
         this.pending.clear();
         dt = 0.0F;
      }

      for (long key : chunks) {
         if (!this.shown.containsKey(key) && this.pending.add(key)) {
            if (this.pending.size() == 1) {
               this.pendingSince = now;
            }

            this.lastAdded = now;
         }
      }

      this.pending.removeIf(keyx -> !chunks.contains(keyx));
      if (!this.pending.isEmpty() && (now - this.lastAdded >= 250000000L || now - this.pendingSince >= 1000000000L)) {
         for (long keyx : this.pending) {
            this.shown.put(keyx, 0.0F);
         }

         this.pending.clear();
      }

      Iterator<Entry<Long, Float>> entries = this.shown.entrySet().iterator();

      while (entries.hasNext()) {
         Entry<Long, Float> entry = entries.next();
         float next = entry.getValue() + (chunks.contains(entry.getKey()) ? dt / 0.3F : -dt / 0.25F);
         if (next <= 0.0F && !chunks.contains(entry.getKey())) {
            entries.remove();
         } else {
            entry.setValue(Math.max(0.0F, Math.min(1.0F, next)));
         }
      }

      Matrix4f matrix = VertexBuilderUtils.getMatrix();
      Set<Long> visited = new HashSet<>();
      ArrayDeque<Long> queue = new ArrayDeque<>();

      for (long start : this.shown.keySet()) {
         if (visited.add(start)) {
            float progress = this.shown.get(start);
            boolean present = chunks.contains(start);
            List<Long> group = new ArrayList<>();
            queue.add(start);
            double sumX = 0.0;
            double sumZ = 0.0;

            while (!queue.isEmpty()) {
               long keyx = queue.remove();
               group.add(keyx);
               int cx = ChunkPos.getPackedX(keyx);
               int cz = ChunkPos.getPackedZ(keyx);
               sumX += cx * 16.0 + 8.0;
               sumZ += cz * 16.0 + 8.0;

               for (int[] side : SIDES) {
                  long neighbour = ChunkPos.toLong(cx + side[0], cz + side[1]);
                  if (this.joined(neighbour, progress, present, chunks) && visited.add(neighbour)) {
                     queue.add(neighbour);
                  }
               }
            }

            float size = 1.0F - (float)Math.pow(1.0F - progress, 3.0);
            if (!(size <= 0.001F)) {
               double mx = sumX / group.size();
               double mz = sumZ / group.size();
               float a = (color >>> 24 & 0xFF) / 255.0F * size;
               int edge = Math.min(255, Math.round((color >>> 24 & 0xFF) * size * 1.5F)) << 24
                  | (int)((color >>> 16 & 0xFF) * 0.77F) << 16
                  | (int)((color >>> 8 & 0xFF) * 0.77F) << 8
                  | (int)((color & 0xFF) * 0.77F);

               for (long keyx : group) {
                  int cx = ChunkPos.getPackedX(keyx);
                  int cz = ChunkPos.getPackedZ(keyx);
                  double x0 = mx + (cx * 16.0 - mx) * size;
                  double z0 = mz + (cz * 16.0 - mz) * size;
                  double x1 = x0 + 16.0F * size;
                  double z1 = z0 + 16.0F * size;
                  if (!VertexBuilderUtils.canVector((x0 + x1) / 2.0, 63.0, (z0 + z1) / 2.0, 12.0F)) {
                     boolean north = !this.joined(ChunkPos.toLong(cx, cz - 1), progress, present, chunks);
                     boolean south = !this.joined(ChunkPos.toLong(cx, cz + 1), progress, present, chunks);
                     boolean west = !this.joined(ChunkPos.toLong(cx - 1, cz), progress, present, chunks);
                     boolean east = !this.joined(ChunkPos.toLong(cx + 1, cz), progress, present, chunks);
                     int fill = Math.round((color >>> 24 & 0xFF) * size) << 24 | color & 16777215;
                     tile(matrix, x0, z0, x1, z1, 2.0F * size, north, south, west, east, fill, edge);
                  }
               }
            }
         }
      }

      if (tracers) {
         drawTracers(chunks, color, matrix);
      }
   }

   private boolean joined(long key, float progress, boolean present, Set<Long> chunks) {
      Float p = this.shown.get(key);
      return p != null && chunks.contains(key) == present && p == progress;
   }

   private static void tile(
      Matrix4f m, double x0, double z0, double x1, double z1, double radius, boolean north, boolean south, boolean west, boolean east, int fill, int edge
   ) {
      double nw = north && west ? radius : 0.0;
      double ne = north && east ? radius : 0.0;
      double se = south && east ? radius : 0.0;
      double sw = south && west ? radius : 0.0;
      List<double[]> points = new ArrayList<>(20);
      corner(m, points, x0 + nw, z0 + nw, nw, 180.0, edge);
      corner(m, points, x1 - ne, z0 + ne, ne, 270.0, edge);
      corner(m, points, x1 - se, z1 - se, se, 0.0, edge);
      corner(m, points, x0 + sw, z1 - sw, sw, 90.0, edge);
      float y = VertexBuilderUtils.getAmount(63.0);

      for (int i = 1; i + 1 < points.size(); i++) {
         double[] p = points.get(0);
         double[] q = points.get(i);
         double[] r = points.get(i + 1);
         VertexBuilderUtils.handle(
            m,
            VertexBuilderUtils.getAmountX(p[0]),
            y,
            VertexBuilderUtils.getAmountForDouble(p[1]),
            VertexBuilderUtils.getAmountX(q[0]),
            y,
            VertexBuilderUtils.getAmountForDouble(q[1]),
            VertexBuilderUtils.getAmountX(r[0]),
            y,
            VertexBuilderUtils.getAmountForDouble(r[1]),
            VertexBuilderUtils.getAmountX(r[0]),
            y,
            VertexBuilderUtils.getAmountForDouble(r[1]),
            fill
         );
      }

      if (north) {
         worldLine(m, x0 + nw, z0, x1 - ne, z0, edge);
      }

      if (south) {
         worldLine(m, x0 + sw, z1, x1 - se, z1, edge);
      }

      if (west) {
         worldLine(m, x0, z0 + nw, x0, z1 - sw, edge);
      }

      if (east) {
         worldLine(m, x1, z0 + ne, x1, z1 - se, edge);
      }
   }

   private static void corner(Matrix4f m, List<double[]> points, double cx, double cz, double radius, double start, int edge) {
      if (radius <= 0.0) {
         points.add(new double[]{cx, cz});
      } else {
         double px = 0.0;
         double pz = 0.0;

         for (int i = 0; i <= 4; i++) {
            double angle = Math.toRadians(start + 90.0 * i / 4.0);
            double x = cx + Math.cos(angle) * radius;
            double z = cz + Math.sin(angle) * radius;
            points.add(new double[]{x, z});
            if (i > 0) {
               worldLine(m, px, pz, x, z, edge);
            }

            px = x;
            pz = z;
         }
      }
   }

   private static void worldLine(Matrix4f m, double x, double z, double xx, double zz, int color) {
      float y = VertexBuilderUtils.getAmount(63.0);
      line(
         m,
         VertexBuilderUtils.getAmountX(x),
         y,
         VertexBuilderUtils.getAmountForDouble(z),
         VertexBuilderUtils.getAmountX(xx),
         y,
         VertexBuilderUtils.getAmountForDouble(zz),
         color
      );
   }

   private static void line(Matrix4f m, float x, float y, float z, float xx, float yy, float zz, int c) {
      VertexBuilderUtils.handleForMatrix4fFloat(m, x, y, z, xx, yy, zz, c, 1.5F);
   }

   private static void drawTracers(Set<Long> chunks, int color, Matrix4f matrix) {
      Set<Long> left = new HashSet<>(chunks);
      ArrayDeque<Long> queue = new ArrayDeque<>();

      while (!left.isEmpty()) {
         long first = left.iterator().next();
         left.remove(first);
         queue.add(first);
         List<Long> area = new ArrayList<>();
         double x = 0.0;
         double z = 0.0;

         while (!queue.isEmpty()) {
            long key = queue.remove();
            area.add(key);
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            x += cx * 16.0 + 8.0;
            z += cz * 16.0 + 8.0;

            for (int dx = -1; dx <= 1; dx++) {
               for (int dz = -1; dz <= 1; dz++) {
                  long n = ChunkPos.toLong(cx + dx, cz + dz);
                  if (left.remove(n)) {
                     queue.add(n);
                  }
               }
            }
         }

         x /= area.size();
         z /= area.size();
         if (!chunks.contains(ChunkPos.toLong((int)Math.floor(x) >> 4, (int)Math.floor(z) >> 4))) {
            double best = Double.MAX_VALUE;
            double bx = x;
            double bz = z;

            for (long key : area) {
               double xx = ChunkPos.getPackedX(key) * 16.0 + 8.0;
               double zz = ChunkPos.getPackedZ(key) * 16.0 + 8.0;
               double d = (xx - x) * (xx - x) + (zz - z) * (zz - z);
               if (d < best) {
                  best = d;
                  bx = xx;
                  bz = zz;
               }
            }

            x = bx;
            z = bz;
         }

         line(
            matrix,
            0.0F,
            0.0F,
            0.0F,
            VertexBuilderUtils.getAmountX(x),
            VertexBuilderUtils.getAmount(63.0),
            VertexBuilderUtils.getAmountForDouble(z),
            0xFF000000 | color & 16777215
         );
      }
   }
}
