package dev.koth.donut.finder;

import static dev.koth.donut.finder.FinderRenderer.argb;
import static dev.koth.donut.finder.FinderRenderer.billboardDisc;
import static dev.koth.donut.finder.FinderRenderer.disc;
import static dev.koth.donut.finder.FinderRenderer.ease;
import static dev.koth.donut.finder.FinderRenderer.frac;
import static dev.koth.donut.finder.FinderRenderer.hash;
import static dev.koth.donut.finder.FinderRenderer.line;
import static dev.koth.donut.finder.FinderRenderer.mix;
import static dev.koth.donut.finder.FinderRenderer.quad;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;

/**
 * Chunks drawn as glowing zones: touching chunks merge into one, the floor lies on the ground as one sheet with
 * ripples rolling out from the zone's centre, the outer border has lit edges, glowing corners and optional light
 * curtains with a band climbing them. New chunks flash as they join and fade in; dropped chunks fade out.
 */
public final class ZoneLayer {
  private static final class Shown {
    float fade;
    float age;
    double y = Double.NaN;
    final float seed;

    Shown(long key) {
      seed = FinderRenderer.seed(key);
    }
  }

  private record Zone(List<Long> chunks, double cx, double cz, double reach, double y, List<double[]> border, List<double[]> corners) {}

  private final Map<Long, Shown> shown = new HashMap<>();
  private final Map<Long, Double> zoneY = new HashMap<>();
  private List<Zone> zones = List.of();
  /** When set, the zones float at this height instead of lying on the ground. */
  private double fixedY = Double.NaN;

  /** Makes the zones float at a fixed height (NaN: on the ground). */
  public ZoneLayer fixedY(double y) {
    fixedY = y;
    return this;
  }

  /** Forgets every chunk (new world, module off). */
  public void reset() {
    shown.clear();
    zoneY.clear();
    zones = List.of();
  }

  public boolean isEmpty() {
    return shown.isEmpty();
  }

  /** Once per frame, before drawing: fades chunks in and out and merges them into zones. */
  public void update(Set<Long> wanted) {
    MinecraftClient client = MinecraftClient.getInstance();
    ClientWorld world = client.world;
    if (world == null) {
      reset();
      return;
    }
    float dt = FinderRenderer.delta();
    for (long key : wanted) shown.computeIfAbsent(key, Shown::new);
    Iterator<Map.Entry<Long, Shown>> iterator = shown.entrySet().iterator();
    while (iterator.hasNext()) {
      Map.Entry<Long, Shown> e = iterator.next();
      Shown s = e.getValue();
      boolean on = wanted.contains(e.getKey());
      s.fade = MathHelper.clamp(s.fade + (on ? dt / 0.5F : -dt / 0.7F), 0, 1);
      s.age += dt;
      if (!on && s.fade <= 0) {
        iterator.remove();
        continue;
      }
      long key = e.getKey();
      int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
      if (!Double.isNaN(fixedY)) {
        s.y = fixedY;
      } else if (world.isChunkLoaded(cx, cz)) {
        int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, cx * 16 + 8, cz * 16 + 8);
        if (top > world.getBottomY()) s.y = top;
      }
      if (Double.isNaN(s.y)) s.y = client.player == null ? 63 : client.player.getY() - 1;
    }
    zones = shown.isEmpty() ? List.of() : merge(dt);
    if (shown.isEmpty()) zoneY.clear();
  }

  /** Draws the zones in the current pass. */
  public void draw(boolean glow, int c1, int c2, boolean walls) {
    float t = FinderRenderer.time();
    for (Zone zone : zones) zone(zone, c1, c2, walls, t, glow);
  }

  private List<Zone> merge(float dt) {
    List<Zone> out = new ArrayList<>();
    Set<Long> seen = new HashSet<>();
    Map<Long, Double> heights = new HashMap<>();
    for (long start : shown.keySet()) {
      if (!seen.add(start)) continue;
      List<Long> chunks = new ArrayList<>();
      ArrayDeque<Long> todo = new ArrayDeque<>();
      todo.add(start);
      while (!todo.isEmpty()) {
        long key = todo.poll();
        chunks.add(key);
        int x = ChunkPos.getPackedX(key), z = ChunkPos.getPackedZ(key);
        for (long next : new long[] {ChunkPos.toLong(x + 1, z), ChunkPos.toLong(x - 1, z), ChunkPos.toLong(x, z + 1), ChunkPos.toLong(x, z - 1)})
          if (shown.containsKey(next) && seen.add(next)) todo.add(next);
      }
      Set<Long> member = new HashSet<>(chunks);
      double sx = 0, sz = 0, sy = 0;
      long anchor = Long.MAX_VALUE;
      for (long key : chunks) {
        sx += ChunkPos.getPackedX(key) * 16 + 8;
        sz += ChunkPos.getPackedZ(key) * 16 + 8;
        sy += shown.get(key).y;
        anchor = Math.min(anchor, key);
      }
      double cx = sx / chunks.size(), cz = sz / chunks.size();
      double target = sy / chunks.size();
      Double previous = zoneY.get(anchor);
      double y = previous == null ? target : previous + (target - previous) * Math.min(1, dt * 4);
      heights.put(anchor, y);
      double reach = 8;
      List<double[]> border = new ArrayList<>();
      for (long key : chunks) {
        int x = ChunkPos.getPackedX(key), z = ChunkPos.getPackedZ(key);
        double x0 = x * 16, z0 = z * 16, x1 = x0 + 16, z1 = z0 + 16;
        reach = Math.max(reach, Math.max(Math.hypot(x0 - cx, z0 - cz), Math.hypot(x1 - cx, z1 - cz)));
        reach = Math.max(reach, Math.max(Math.hypot(x0 - cx, z1 - cz), Math.hypot(x1 - cx, z0 - cz)));
        float fade = shown.get(key).fade;
        if (!member.contains(ChunkPos.toLong(x, z - 1))) border.add(new double[] {x0, z0, x1, z0, 0, -1, fade});
        if (!member.contains(ChunkPos.toLong(x + 1, z))) border.add(new double[] {x1, z0, x1, z1, 1, 0, fade});
        if (!member.contains(ChunkPos.toLong(x, z + 1))) border.add(new double[] {x1, z1, x0, z1, 0, 1, fade});
        if (!member.contains(ChunkPos.toLong(x - 1, z))) border.add(new double[] {x0, z1, x0, z0, -1, 0, fade});
      }
      List<double[]> corners = new ArrayList<>();
      Set<Long> cornerSeen = new HashSet<>();
      for (long key : chunks) {
        int x = ChunkPos.getPackedX(key), z = ChunkPos.getPackedZ(key);
        for (int dx = 0; dx <= 1; dx++) {
          for (int dz = 0; dz <= 1; dz++) {
            int gx = x + dx, gz = z + dz;
            if (!cornerSeen.add(ChunkPos.toLong(gx, gz))) continue;
            boolean a = member.contains(ChunkPos.toLong(gx - 1, gz - 1)), b = member.contains(ChunkPos.toLong(gx, gz - 1));
            boolean c = member.contains(ChunkPos.toLong(gx - 1, gz)), d = member.contains(ChunkPos.toLong(gx, gz));
            int count = (a ? 1 : 0) + (b ? 1 : 0) + (c ? 1 : 0) + (d ? 1 : 0);
            boolean diagonal = count == 2 && a == d;
            if (count == 1 || count == 3 || diagonal) corners.add(new double[] {gx * 16, gz * 16});
          }
        }
      }
      out.add(new Zone(chunks, cx, cz, reach, y, border, corners));
    }
    zoneY.clear();
    zoneY.putAll(heights);
    return out;
  }

  private void zone(Zone zone, int c1, int c2, boolean walls, float t, boolean glow) {
    double y = zone.y() + 0.06;
    double dist = Math.hypot(zone.cx() - FinderRenderer.camX(), zone.cz() - FinderRenderer.camZ());
    boolean near = dist < 160 + zone.reach();
    int core = mix(c1, 0xFFFFFF, 0.45F);
    if (glow) {
      int cells = dist < 96 + zone.reach() ? 4 : 2;
      for (long key : zone.chunks()) floor(key, shown.get(key), zone, y, cells, c1, c2, t);
      for (double[] e : zone.border()) edgeGlow(e, y + 0.01, 1.8, 0.7, argb(c1, 0.55F * ease((float) e[6])));
      if (walls) {
        float climb = frac(t * 0.5F);
        for (double[] e : zone.border()) {
          float a = ease((float) e[6]);
          wall(e, y, 2.6, argb(c1, 0.26F * a), argb(c2, 0));
          wallBand(e, y + 0.2 + 2.2 * climb, 0.7, argb(core, 0.38F * a * (1 - climb)));
        }
      }
      if (near) {
        for (int k = 0; k < zone.corners().size(); k++) {
          double[] p = zone.corners().get(k);
          float pulse = 0.6F + 0.4F * net.minecraft.util.math.MathHelper.sin(t * 3 + k * 1.6F);
          billboardDisc(p[0], y + 0.25, p[1], 0.6 + 0.25 * pulse, argb(core, 0.75F * pulse), argb(c1, 0), 14);
        }
      }
      for (long key : zone.chunks()) {
        Shown s = shown.get(key);
        double x = ChunkPos.getPackedX(key) * 16.0 + 8, z = ChunkPos.getPackedZ(key) * 16.0 + 8;
        if (s.age < 1.6F) {
          float q = s.age / 1.6F;
          disc(x, y + 0.03, z, 2 + 9 * ease(q), argb(core, 0.55F * (1 - q) * (1 - q)), argb(c1, 0), 24);
        }
        if (Math.hypot(x - FinderRenderer.camX(), z - FinderRenderer.camZ()) < 72) {
          for (int i = 0; i < 4; i++) {
            float h1 = hash(s.seed * 31 + i * 5.7F), h2 = hash(s.seed * 17 + i * 3.1F);
            float q = frac(t * (0.18F + 0.1F * h2) + h1);
            double px = x + (h1 * 2 - 1) * 7.2, pz = z + (h2 * 2 - 1) * 7.2;
            billboardDisc(px, y + 0.2 + q * 3.2, pz, 0.16, argb(core, 0.8F * ease(s.fade) * (1 - q)), argb(c1, 0), 8);
          }
        }
      }
    } else {
      for (double[] e : zone.border()) {
        float a = ease((float) e[6]);
        line(e[0], y + 0.02, e[1], e[2], y + 0.02, e[3], argb(core, 0.95F * a), argb(c2, 0.95F * a), 2.6F);
      }
      if (near) {
        for (long key : zone.chunks()) {
          float a = ease(shown.get(key).fade);
          int grid = argb(c1, 0.2F * a);
          double x0 = ChunkPos.getPackedX(key) * 16.0, z0 = ChunkPos.getPackedZ(key) * 16.0;
          for (int i = 4; i < 16; i += 4) {
            line(x0 + i, y + 0.02, z0, x0 + i, y + 0.02, z0 + 16, grid, grid, 1F);
            line(x0, y + 0.02, z0 + i, x0 + 16, y + 0.02, z0 + i, grid, grid, 1F);
          }
        }
        int white = argb(0xFFFFFF, 0.85F);
        for (double[] p : zone.corners()) line(p[0], y + 0.02, p[1], p[0], y + (walls ? 2.6 : 1.2), p[1], white, argb(c2, 0), 2F);
      }
      if (walls) {
        float climb = frac(t * 0.5F);
        for (double[] e : zone.border()) {
          float a = ease((float) e[6]) * (1 - climb) * 0.5F;
          double h = y + 0.2 + 2.2 * climb;
          line(e[0], h, e[1], e[2], h, e[3], argb(core, a), argb(c2, a), 1.6F);
        }
      }
    }
  }

  private static void floor(long key, Shown s, Zone zone, double y, int cells, int c1, int c2, float t) {
    float a = ease(s.fade);
    if (a <= 0.01F) return;
    double x0 = ChunkPos.getPackedX(key) * 16.0, z0 = ChunkPos.getPackedZ(key) * 16.0;
    float flash = s.age < 1.6F ? (1 - s.age / 1.6F) : 0;
    double step = 16.0 / cells;
    int[][] col = new int[cells + 1][cells + 1];
    for (int i = 0; i <= cells; i++) {
      for (int j = 0; j <= cells; j++) {
        double px = x0 + i * step, pz = z0 + j * step;
        double d = Math.hypot(px - zone.cx(), pz - zone.cz());
        float q = (float) MathHelper.clamp(d / zone.reach(), 0, 1);
        float ring = (float) Math.pow(Math.max(0, Math.cos(FinderRenderer.TAU * (d / 10.0 - t * 0.45))), 6);
        float alpha = a * (0.07F + 0.1F * q + 0.32F * ring * (1 - 0.5F * q) + 0.25F * flash);
        col[i][j] = argb(mix(mix(c1, 0xFFFFFF, 0.25F * ring), c2, q * 0.8F), alpha);
      }
    }
    for (int i = 0; i < cells; i++) {
      for (int j = 0; j < cells; j++) {
        double ax = x0 + i * step, az = z0 + j * step, bx = ax + step, bz = az + step;
        quad(ax, y, az, bx, y, az, bx, y, bz, ax, y, bz, col[i][j], col[i + 1][j], col[i + 1][j + 1], col[i][j + 1]);
      }
    }
  }

  private static void edgeGlow(double[] e, double y, double inside, double outside, int color) {
    int clear = color & 0xFFFFFF;
    double nx = e[4], nz = e[5];
    double ax = e[0], az = e[1], bx = e[2], bz = e[3];
    quad(ax - nx * inside, y, az - nz * inside, bx - nx * inside, y, bz - nz * inside, bx, y, bz, ax, y, az, clear, clear, color, color);
    quad(ax, y, az, bx, y, bz, bx + nx * outside, y, bz + nz * outside, ax + nx * outside, y, az + nz * outside, color, color, clear, clear);
  }

  private static void wall(double[] e, double y, double height, int bottom, int top) {
    quad(e[0], y, e[1], e[2], y, e[3], e[2], y + height, e[3], e[0], y + height, e[1], bottom, bottom, top, top);
  }

  private static void wallBand(double[] e, double y, double height, int color) {
    int clear = color & 0xFFFFFF;
    double lo = y - height / 2, hi = y + height / 2;
    quad(e[0], lo, e[1], e[2], lo, e[3], e[2], y, e[3], e[0], y, e[1], clear, clear, color, color);
    quad(e[0], y, e[1], e[2], y, e[3], e[2], hi, e[3], e[0], hi, e[1], color, color, clear, clear);
  }
}
