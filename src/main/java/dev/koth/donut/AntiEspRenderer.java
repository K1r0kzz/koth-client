package dev.koth.donut;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import dev.koth.donut.module.AntiEspEspModule;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Anti ESP ESP's unmasked chunks, merged: chunks that touch become one zone. The zone's floor glows as one sheet with
 * light ripples rolling out from its centre across every chunk of it (they stay inside the zone), and only its outer
 * border has lit edges, glowing corners and low light curtains with a band climbing them. A newly found chunk flashes
 * as it joins. No beams; everything is in blue (the two colours you pick), glows additively and shows through walls.
 */
public final class AntiEspRenderer {
  private static final float TAU = (float) (Math.PI * 2);

  private static final RenderPipeline GLOW_PIPELINE =
      RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
          .withLocation("kothclient/pipeline/anti_esp_glow")
          .withCull(false)
          .withBlend(BlendFunction.LIGHTNING)
          .withDepthWrite(false)
          .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
          .build();
  private static final RenderLayer GLOW =
      RenderLayer.of("kothclient:anti_esp_glow", RenderSetup.builder(GLOW_PIPELINE).translucent().build());
  private static final RenderPipeline LINE_PIPELINE =
      RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
          .withLocation("kothclient/pipeline/anti_esp_lines")
          .withBlend(BlendFunction.LIGHTNING)
          .withDepthWrite(false)
          .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
          .build();
  private static final RenderLayer LINES =
      RenderLayer.of("kothclient:anti_esp_lines", RenderSetup.builder(LINE_PIPELINE).build());

  /** Per chunk: how far it has faded in (0..1), how long it has been shown, and its smoothed ground height. */
  private static final class Shown {
    float fade;
    float age;
    double y = Double.NaN;
    final float seed;

    Shown(long key) {
      seed = (Math.floorMod(key * 2654435761L, 1000L)) / 1000F;
    }
  }

  /** Touching chunks drawn as one: its centre, reach, floor height and outer border. */
  private record Zone(List<Long> chunks, double cx, double cz, double reach, double y, List<double[]> border, List<double[]> corners) {}

  private static final Map<Long, Shown> SHOWN = new HashMap<>();
  private static final Map<Long, Double> ZONE_Y = new HashMap<>();
  private static long last;
  private static double clock;

  private static VertexConsumer buffer;
  private static MatrixStack.Entry entry;
  private static double camX, camY, camZ;
  private static float rightX, rightY, rightZ, upX, upY, upZ;

  private AntiEspRenderer() {}

  public static void apply(Immediate immediate, MatrixStack matrices, Vec3d camera, AntiEspEspModule module) {
    MinecraftClient client = MinecraftClient.getInstance();
    ClientWorld world = client.world;
    if (world == null) return;
    long now = System.nanoTime();
    float dt = last == 0 ? 0.016F : Math.min(0.1F, (now - last) / 1.0E9F);
    last = now;
    clock += dt;

    Set<Long> wanted = module.scanner.flagged();
    for (long key : wanted) SHOWN.computeIfAbsent(key, Shown::new);
    Iterator<Map.Entry<Long, Shown>> iterator = SHOWN.entrySet().iterator();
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
      int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, cx * 16 + 8, cz * 16 + 8);
      if (top > world.getBottomY()) s.y = top;
      else if (Double.isNaN(s.y)) s.y = client.player == null ? camera.y - 2 : client.player.getY() - 1;
    }
    if (SHOWN.isEmpty()) {
      ZONE_Y.clear();
      return;
    }
    List<Zone> zones = zones(dt);

    camX = camera.x;
    camY = camera.y;
    camZ = camera.z;
    Camera view = client.gameRenderer.getCamera();
    Vec3d look = Vec3d.fromPolar(view.getPitch(), view.getYaw());
    Vec3d right = new Vec3d(-look.z, 0, look.x);
    if (right.lengthSquared() < 1.0E-6) right = new Vec3d(1, 0, 0);
    right = right.normalize();
    Vec3d up = right.crossProduct(look).normalize();
    rightX = (float) right.x;
    rightY = (float) right.y;
    rightZ = (float) right.z;
    upX = (float) up.x;
    upY = (float) up.y;
    upZ = (float) up.z;

    int c1 = module.colorSetting.rgb(), c2 = module.secondColorSetting.rgb();
    boolean walls = module.wallsSetting.getValue();
    float t = (float) clock;
    entry = matrices.peek();
    try {
      buffer = immediate.getBuffer(GLOW);
      for (Zone zone : zones) zone(zone, c1, c2, walls, t, true);
      buffer = immediate.getBuffer(LINES);
      for (Zone zone : zones) zone(zone, c1, c2, walls, t, false);
      immediate.draw(GLOW);
      immediate.draw(LINES);
    } finally {
      buffer = null;
    }
  }

  /** New world or module off: forget the drawn chunks. */
  public static void reset() {
    SHOWN.clear();
    ZONE_Y.clear();
    last = 0;
  }

  // ---- merging touching chunks -------------------------------------------------------------------

  private static List<Zone> zones(float dt) {
    List<Zone> zones = new ArrayList<>();
    Set<Long> seen = new HashSet<>();
    Map<Long, Double> heights = new HashMap<>();
    for (long start : SHOWN.keySet()) {
      if (!seen.add(start)) continue;
      List<Long> chunks = new ArrayList<>();
      ArrayDeque<Long> todo = new ArrayDeque<>();
      todo.add(start);
      while (!todo.isEmpty()) {
        long key = todo.poll();
        chunks.add(key);
        int x = ChunkPos.getPackedX(key), z = ChunkPos.getPackedZ(key);
        for (long next : new long[] {ChunkPos.toLong(x + 1, z), ChunkPos.toLong(x - 1, z), ChunkPos.toLong(x, z + 1), ChunkPos.toLong(x, z - 1)})
          if (SHOWN.containsKey(next) && seen.add(next)) todo.add(next);
      }
      Set<Long> member = new HashSet<>(chunks);
      double sx = 0, sz = 0, sy = 0;
      long anchor = Long.MAX_VALUE;
      for (long key : chunks) {
        sx += ChunkPos.getPackedX(key) * 16 + 8;
        sz += ChunkPos.getPackedZ(key) * 16 + 8;
        sy += SHOWN.get(key).y;
        anchor = Math.min(anchor, key);
      }
      double cx = sx / chunks.size(), cz = sz / chunks.size();
      // One floor height for the whole zone, smoothed so it does not jump as chunks join.
      double target = sy / chunks.size();
      Double previous = ZONE_Y.get(anchor);
      double y = previous == null ? target : previous + (target - previous) * Math.min(1, dt * 4);
      heights.put(anchor, y);
      double reach = 8;
      List<double[]> border = new ArrayList<>();
      for (long key : chunks) {
        int x = ChunkPos.getPackedX(key), z = ChunkPos.getPackedZ(key);
        double x0 = x * 16, z0 = z * 16, x1 = x0 + 16, z1 = z0 + 16;
        reach = Math.max(reach, Math.max(Math.hypot(x0 - cx, z0 - cz), Math.hypot(x1 - cx, z1 - cz)));
        reach = Math.max(reach, Math.max(Math.hypot(x0 - cx, z1 - cz), Math.hypot(x1 - cx, z0 - cz)));
        float fade = SHOWN.get(key).fade;
        // Each side that does not touch another chunk of the zone is part of its outer border: {from, to, outward normal, fade}.
        if (!member.contains(ChunkPos.toLong(x, z - 1))) border.add(new double[] {x0, z0, x1, z0, 0, -1, fade});
        if (!member.contains(ChunkPos.toLong(x + 1, z))) border.add(new double[] {x1, z0, x1, z1, 1, 0, fade});
        if (!member.contains(ChunkPos.toLong(x, z + 1))) border.add(new double[] {x1, z1, x0, z1, 0, 1, fade});
        if (!member.contains(ChunkPos.toLong(x - 1, z))) border.add(new double[] {x0, z1, x0, z0, -1, 0, fade});
      }
      // Corners of the outline: grid points touched by one chunk (outer corner) or three (inner corner).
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
      zones.add(new Zone(chunks, cx, cz, reach, y, border, corners));
    }
    ZONE_Y.clear();
    ZONE_Y.putAll(heights);
    return zones;
  }

  // ---- one zone ------------------------------------------------------------------------------------

  private static void zone(Zone zone, int c1, int c2, boolean walls, float t, boolean glow) {
    double y = zone.y() + 0.06;
    double dist = Math.sqrt(sq(zone.cx() - camX) + sq(zone.cz() - camZ));
    boolean near = dist < 160 + zone.reach();
    int core = mix(c1, 0xFFFFFF, 0.45F);

    if (glow) {
      // The floor: one glowing sheet with ripples rolling out from the zone's centre.
      int cells = dist < 96 + zone.reach() ? 4 : 2;
      for (long key : zone.chunks()) floor(key, SHOWN.get(key), zone, y, cells, c1, c2, t);
      // Outer border: a soft glow strip inside and out.
      for (double[] e : zone.border()) {
        float a = ease((float) e[6]);
        edgeGlow(e, y + 0.01, 1.8, 0.7, argb(c1, 0.55F * a));
      }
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
          float pulse = 0.6F + 0.4F * MathHelper.sin(t * 3 + k * 1.6F);
          billboardDisc(p[0], y + 0.25, p[1], 0.6 + 0.25 * pulse, argb(core, 0.75F * pulse), argb(c1, 0), 14);
        }
      }
      // A new chunk flashes as it joins the zone, and a few motes drift up.
      for (long key : zone.chunks()) {
        Shown s = SHOWN.get(key);
        double x = ChunkPos.getPackedX(key) * 16.0 + 8, z = ChunkPos.getPackedZ(key) * 16.0 + 8;
        if (s.age < 1.6F) {
          float q = s.age / 1.6F;
          disc(x, y + 0.03, z, 2 + 9 * ease(q), argb(core, 0.55F * (1 - q) * (1 - q)), argb(c1, 0), 24);
        }
        if (Math.sqrt(sq(x - camX) + sq(z - camZ)) < 72) {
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
        // Faint grid every 4 blocks over the whole zone (chunk borders inside the zone look like any other line).
        for (long key : zone.chunks()) {
          float a = ease(SHOWN.get(key).fade);
          int grid = argb(c1, 0.2F * a);
          double x0 = ChunkPos.getPackedX(key) * 16.0, z0 = ChunkPos.getPackedZ(key) * 16.0;
          for (int i = 4; i < 16; i += 4) {
            line(x0 + i, y + 0.02, z0, x0 + i, y + 0.02, z0 + 16, grid, grid, 1F);
            line(x0, y + 0.02, z0 + i, x0 + 16, y + 0.02, z0 + i, grid, grid, 1F);
          }
        }
        int white = argb(0xFFFFFF, 0.85F);
        for (double[] p : zone.corners()) {
          line(p[0], y + 0.02, p[1], p[0], y + (walls ? 2.6 : 1.2), p[1], white, argb(c2, 0), 2F);
        }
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

  /** One chunk of the zone's floor, split in cells so the ripples (measured from the zone's centre) run smoothly over it. */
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
        // Thin bright rings every 10 blocks, moving outwards.
        float ring = (float) Math.pow(Math.max(0, Math.cos(TAU * (d / 10.0 - t * 0.45))), 6);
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

  // ---- border shapes ------------------------------------------------------------------------------------

  /** Soft glow along a border edge: a strip fading into the zone and a thinner one fading outwards. */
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

  private static void disc(double x, double y, double z, double r, int center, int edge, int seg) {
    for (int i = 0; i < seg; i++) {
      double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
      quad(x, y, z, x, y, z, x + Math.cos(a2) * r, y, z + Math.sin(a2) * r, x + Math.cos(a1) * r, y, z + Math.sin(a1) * r, center, center, edge, edge);
    }
  }

  private static void billboardDisc(double x, double y, double z, double r, int center, int edge, int seg) {
    for (int i = 0; i < seg; i++) {
      double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
      double c1 = Math.cos(a1) * r, s1 = Math.sin(a1) * r, c2 = Math.cos(a2) * r, s2 = Math.sin(a2) * r;
      quad(x, y, z, x, y, z,
          x + rightX * c2 + upX * s2, y + rightY * c2 + upY * s2, z + rightZ * c2 + upZ * s2,
          x + rightX * c1 + upX * s1, y + rightY * c1 + upY * s1, z + rightZ * c1 + upZ * s1,
          center, center, edge, edge);
    }
  }

  // ---- primitives ----------------------------------------------------------------------------------------

  private static void vertex(double x, double y, double z, int color) {
    buffer.vertex(entry, (float) (x - camX), (float) (y - camY), (float) (z - camZ)).color(color);
  }

  private static void quad(double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3,
                           double x4, double y4, double z4, int c1, int c2, int c3, int c4) {
    vertex(x1, y1, z1, c1);
    vertex(x2, y2, z2, c2);
    vertex(x3, y3, z3, c3);
    vertex(x4, y4, z4, c4);
  }

  private static void line(double x1, double y1, double z1, double x2, double y2, double z2, int c1, int c2, float width) {
    VertexConsumerSupport4.render(buffer, entry, (float) (x1 - camX), (float) (y1 - camY), (float) (z1 - camZ),
        (float) (x2 - camX), (float) (y2 - camY), (float) (z2 - camZ), c1, c2, width);
  }

  // ---- helpers -----------------------------------------------------------------------------------------

  private static float ease(float q) {
    q = MathHelper.clamp(q, 0, 1);
    return 1 - (1 - q) * (1 - q) * (1 - q);
  }

  private static float frac(float v) {
    return v - (float) Math.floor(v);
  }

  private static float hash(float v) {
    return frac(MathHelper.sin(v * 12.9898F) * 43758.547F);
  }

  private static double sq(double v) {
    return v * v;
  }

  private static int argb(int rgb, float alpha) {
    return (Math.round(255 * MathHelper.clamp(alpha, 0, 1)) << 24) | (rgb & 0xFFFFFF);
  }

  private static int mix(int a, int b, float t) {
    t = MathHelper.clamp(t, 0, 1);
    int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
    int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
    return Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
  }
}
