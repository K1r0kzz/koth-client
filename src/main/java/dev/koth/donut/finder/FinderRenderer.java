package dev.koth.donut.finder;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import dev.koth.donut.VertexConsumerSupport4;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * The finder look: everything glows additively and shows through walls, in the same light style as the Sus Chunk
 * Scanner. A frame draws in two passes (soft glow, then crisp lines); the painters call the shapes below.
 */
public final class FinderRenderer {
  public static final float TAU = (float) (Math.PI * 2);

  private static final RenderPipeline GLOW_PIPELINE =
      RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
          .withLocation("kothclient/pipeline/finder_glow")
          .withCull(false)
          .withBlend(BlendFunction.LIGHTNING)
          .withDepthWrite(false)
          .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
          .build();
  private static final RenderLayer GLOW =
      RenderLayer.of("kothclient:finder_glow", RenderSetup.builder(GLOW_PIPELINE).translucent().build());
  private static final RenderPipeline LINE_PIPELINE =
      RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
          .withLocation("kothclient/pipeline/finder_lines")
          .withBlend(BlendFunction.LIGHTNING)
          .withDepthWrite(false)
          .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
          .build();
  private static final RenderLayer LINES =
      RenderLayer.of("kothclient:finder_lines", RenderSetup.builder(LINE_PIPELINE).build());

  private static VertexConsumer buffer;
  private static MatrixStack.Entry entry;
  private static double camX, camY, camZ;
  private static float rightX, rightY, rightZ, upX, upY, upZ;
  private static Vec3d eye = Vec3d.ZERO;
  private static long last;
  private static double clock;
  private static float dt;

  private FinderRenderer() {}

  /** Seconds since the first frame, for animations. */
  public static float time() {
    return (float) clock;
  }

  /** Seconds since the last frame (at most 0.1). */
  public static float delta() {
    return dt;
  }

  public static double camX() {
    return camX;
  }

  public static double camZ() {
    return camZ;
  }

  /** Advances the clock once per frame, before any painter runs. */
  public static void tick() {
    long now = System.nanoTime();
    dt = last == 0 ? 0.016F : Math.min(0.1F, (now - last) / 1.0E9F);
    last = now;
    clock += dt;
  }

  /** Draws one painter: it is called with true for the glow pass and false for the line pass. */
  public static void draw(Immediate immediate, MatrixStack matrices, Vec3d camera, Consumer<Boolean> painter) {
    MinecraftClient client = MinecraftClient.getInstance();
    camX = camera.x;
    camY = camera.y;
    camZ = camera.z;
    Camera view = client.gameRenderer.getCamera();
    Vec3d look = Vec3d.fromPolar(view.getPitch(), view.getYaw());
    eye = camera.add(look.multiply(0.6));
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
    entry = matrices.peek();
    try {
      buffer = immediate.getBuffer(GLOW);
      painter.accept(true);
      buffer = immediate.getBuffer(LINES);
      painter.accept(false);
      immediate.draw(GLOW);
      immediate.draw(LINES);
    } finally {
      buffer = null;
    }
  }

  // ---- shapes ------------------------------------------------------------------------------------------

  /**
   * A glowing gem: a box of light with a soft halo, a bright core, crisp edges and an optional tracer. It flashes and
   * grows in when found ({@code age} seconds ago) and breathes slowly afterwards.
   */
  public static void gem(boolean glow, double x0, double y0, double z0, double x1, double y1, double z1,
                         int c1, int c2, float fade, float age, float seed, boolean tracer) {
    float a = ease(fade);
    if (a <= 0.01F) return;
    float t = time();
    float pulse = 0.75F + 0.25F * MathHelper.sin(t * 2.4F + seed * TAU);
    float grow = age < 0.45F ? ease(age / 0.45F) : 1;
    double cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, cz = (z0 + z1) / 2;
    double hx = (x1 - x0) / 2 * grow, hy = (y1 - y0) / 2 * grow, hz = (z1 - z0) / 2 * grow;
    x0 = cx - hx;
    x1 = cx + hx;
    y0 = cy - hy;
    y1 = cy + hy;
    z0 = cz - hz;
    z1 = cz + hz;
    int core = mix(c1, 0xFFFFFF, 0.55F);
    double size = Math.max(hx, Math.max(hy, hz));
    if (glow) {
      int bottom = argb(c1, 0.30F * a * pulse), top = argb(c2, 0.16F * a * pulse);
      box(x0, y0, z0, x1, y1, z1, bottom, top);
      billboardDisc(cx, cy, cz, size * (2.1 + 0.35 * pulse), argb(c1, 0.32F * a * pulse), argb(c2, 0), 18);
      billboardDisc(cx, cy, cz, size * 0.75, argb(core, 0.65F * a * pulse), argb(c1, 0), 12);
      if (age < 1.2F) {
        float q = age / 1.2F;
        billboardDisc(cx, cy, cz, size * (1.5 + 6 * ease(q)), argb(core, 0.5F * (1 - q) * (1 - q) * a), argb(c1, 0), 24);
      }
    } else {
      int lo = argb(core, 0.95F * a), hi = argb(c2, 0.95F * a);
      edges(x0, y0, z0, x1, y1, z1, lo, hi, 2.2F);
      if (tracer) {
        line(eye.x, eye.y, eye.z, cx, cy, cz, argb(c1, 0.15F * a), argb(core, 0.85F * a), 1.6F);
      }
    }
  }

  /** A slim beam of light standing from (x, y, z) up to {@code top}, with a base ripple; for columns that have no exact block. */
  public static void column(boolean glow, double x, double y, double z, double top, int c1, int c2, float fade, float age, float seed,
                            boolean tracer) {
    float a = ease(fade);
    if (a <= 0.01F) return;
    float t = time();
    float pulse = 0.7F + 0.3F * MathHelper.sin(t * 2.0F + seed * TAU);
    double h = Math.max(4, top - y);
    int core = mix(c1, 0xFFFFFF, 0.5F);
    if (glow) {
      double w = 0.45 + 0.1 * pulse;
      // Two crossed sheets of light, bright at the bottom and fading out at the top.
      quad(x - w, y, z, x + w, y, z, x + w, y + h, z, x - w, y + h, z,
          argb(c1, 0.42F * a), argb(c1, 0.42F * a), argb(c2, 0), argb(c2, 0));
      quad(x, y, z - w, x, y, z + w, x, y + h, z + w, x, y + h, z - w,
          argb(c1, 0.42F * a), argb(c1, 0.42F * a), argb(c2, 0), argb(c2, 0));
      double w2 = 0.12;
      quad(x - w2, y, z, x + w2, y, z, x + w2, y + h * 0.6, z, x - w2, y + h * 0.6, z,
          argb(core, 0.8F * a), argb(core, 0.8F * a), argb(c1, 0), argb(c1, 0));
      quad(x, y, z - w2, x, y, z + w2, x, y + h * 0.6, z + w2, x, y + h * 0.6, z - w2,
          argb(core, 0.8F * a), argb(core, 0.8F * a), argb(c1, 0), argb(c1, 0));
      billboardDisc(x, y, z, 1.4 + 0.3 * pulse, argb(core, 0.7F * a), argb(c1, 0), 16);
      float q = frac(t * 0.6F + seed);
      disc(x, y + 0.05, z, 0.6 + 3.2 * q, argb(c1, 0.35F * a * (1 - q)), argb(c2, 0), 28);
      // A spark climbing the beam.
      float s = frac(t * 0.35F + seed * 3);
      billboardDisc(x, y + s * h * 0.8, z, 0.28, argb(core, 0.9F * a * (1 - s)), argb(c1, 0), 8);
      if (age < 1.2F) {
        float f = age / 1.2F;
        disc(x, y + 0.05, z, 1 + 7 * ease(f), argb(core, 0.5F * (1 - f) * (1 - f) * a), argb(c1, 0), 28);
      }
    } else {
      line(x, y, z, x, y + h * 0.75, z, argb(core, 0.95F * a), argb(c2, 0), 2.2F);
      if (tracer) line(eye.x, eye.y, eye.z, x, y, z, argb(c1, 0.15F * a), argb(core, 0.85F * a), 1.6F);
    }
  }

  /** A line of light from just in front of your eyes to (x, y, z). */
  public static void tracer(double x, double y, double z, int color, float alpha) {
    int core = mix(color, 0xFFFFFF, 0.5F);
    line(eye.x, eye.y, eye.z, x, y, z, argb(color, 0.15F * alpha), argb(core, 0.85F * alpha), 1.6F);
  }

  /** A ring of light on the ground around (x, z) with a soft band inside it. */
  public static void ring(boolean glow, double x, double y, double z, double r, int c1, int c2, float alpha) {
    int seg = 128;
    float t = time();
    if (glow) {
      for (int i = 0; i < seg; i++) {
        double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
        double ir = r - 2.2;
        quad(x + Math.cos(a1) * ir, y, z + Math.sin(a1) * ir, x + Math.cos(a2) * ir, y, z + Math.sin(a2) * ir,
            x + Math.cos(a2) * r, y, z + Math.sin(a2) * r, x + Math.cos(a1) * r, y, z + Math.sin(a1) * r,
            argb(c2, 0), argb(c2, 0), argb(c1, 0.35F * alpha), argb(c1, 0.35F * alpha));
      }
    } else {
      for (int i = 0; i < seg; i++) {
        double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
        // A bright comet runs around the ring.
        float head = frac((float) (a1 / TAU) - t * 0.08F);
        float boost = (float) Math.pow(1 - head, 6);
        int c = mix(mix(c1, c2, (float) (0.5 + 0.5 * Math.sin(a1 * 2))), 0xFFFFFF, 0.6F * boost);
        line(x + Math.cos(a1) * r, y, z + Math.sin(a1) * r, x + Math.cos(a2) * r, y, z + Math.sin(a2) * r,
            argb(c, (0.55F + 0.45F * boost) * alpha), argb(c, (0.55F + 0.45F * boost) * alpha), 2.0F);
      }
    }
  }

  /** The outline of a chunk rectangle, with light running along it; for the wide search areas. */
  public static void area(boolean glow, int minCx, int minCz, int maxCx, int maxCz, double y, int c1, int c2, float alpha) {
    double x0 = minCx * 16.0, z0 = minCz * 16.0, x1 = (maxCx + 1) * 16.0, z1 = (maxCz + 1) * 16.0;
    double[][] sides = {{x0, z0, x1, z0, 0, -1}, {x1, z0, x1, z1, 1, 0}, {x1, z1, x0, z1, 0, 1}, {x0, z1, x0, z0, -1, 0}};
    float t = time();
    if (glow) {
      for (double[] e : sides) {
        int c = argb(c1, 0.22F * alpha), clear = c & 0xFFFFFF;
        double nx = e[4], nz = e[5], w = 3.0;
        quad(e[0] - nx * w, y, e[1] - nz * w, e[2] - nx * w, y, e[3] - nz * w, e[2], y, e[3], e[0], y, e[1], clear, clear, c, c);
      }
    } else {
      double perimeter = 2 * ((x1 - x0) + (z1 - z0));
      double walked = 0;
      for (double[] e : sides) {
        double len = Math.hypot(e[2] - e[0], e[3] - e[1]);
        int steps = Math.max(1, (int) (len / 4));
        for (int i = 0; i < steps; i++) {
          double p1 = (double) i / steps, p2 = (double) (i + 1) / steps;
          double along = (walked + len * p1) / perimeter;
          float run = (float) Math.pow(Math.max(0, Math.cos(TAU * (along * 6 - t * 0.25))), 8);
          int c = mix(mix(c1, c2, (float) along), 0xFFFFFF, 0.5F * run);
          float a = (0.45F + 0.55F * run) * alpha;
          line(e[0] + (e[2] - e[0]) * p1, y, e[1] + (e[3] - e[1]) * p1, e[0] + (e[2] - e[0]) * p2, y, e[1] + (e[3] - e[1]) * p2,
              argb(c, a), argb(c, a), 2.0F);
        }
        walked += len;
      }
    }
  }

  // ---- building blocks ------------------------------------------------------------------------------------

  public static void box(double x0, double y0, double z0, double x1, double y1, double z1, int bottom, int top) {
    quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bottom, bottom, bottom, bottom);
    quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, top, top, top, top);
    quad(x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, bottom, top, top, bottom);
    quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bottom, bottom, top, top);
    quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bottom, bottom, top, top);
    quad(x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, bottom, top, top, bottom);
  }

  public static void edges(double x0, double y0, double z0, double x1, double y1, double z1, int lo, int hi, float width) {
    line(x0, y0, z0, x1, y0, z0, lo, lo, width);
    line(x1, y0, z0, x1, y0, z1, lo, lo, width);
    line(x1, y0, z1, x0, y0, z1, lo, lo, width);
    line(x0, y0, z1, x0, y0, z0, lo, lo, width);
    line(x0, y1, z0, x1, y1, z0, hi, hi, width);
    line(x1, y1, z0, x1, y1, z1, hi, hi, width);
    line(x1, y1, z1, x0, y1, z1, hi, hi, width);
    line(x0, y1, z1, x0, y1, z0, hi, hi, width);
    line(x0, y0, z0, x0, y1, z0, lo, hi, width);
    line(x1, y0, z0, x1, y1, z0, lo, hi, width);
    line(x1, y0, z1, x1, y1, z1, lo, hi, width);
    line(x0, y0, z1, x0, y1, z1, lo, hi, width);
  }

  public static void disc(double x, double y, double z, double r, int center, int edge, int seg) {
    for (int i = 0; i < seg; i++) {
      double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
      quad(x, y, z, x, y, z, x + Math.cos(a2) * r, y, z + Math.sin(a2) * r, x + Math.cos(a1) * r, y, z + Math.sin(a1) * r, center, center, edge, edge);
    }
  }

  public static void billboardDisc(double x, double y, double z, double r, int center, int edge, int seg) {
    for (int i = 0; i < seg; i++) {
      double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
      double c1 = Math.cos(a1) * r, s1 = Math.sin(a1) * r, c2 = Math.cos(a2) * r, s2 = Math.sin(a2) * r;
      quad(x, y, z, x, y, z,
          x + rightX * c2 + upX * s2, y + rightY * c2 + upY * s2, z + rightZ * c2 + upZ * s2,
          x + rightX * c1 + upX * s1, y + rightY * c1 + upY * s1, z + rightZ * c1 + upZ * s1,
          center, center, edge, edge);
    }
  }

  public static void quad(double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3,
                          double x4, double y4, double z4, int c1, int c2, int c3, int c4) {
    vertex(x1, y1, z1, c1);
    vertex(x2, y2, z2, c2);
    vertex(x3, y3, z3, c3);
    vertex(x4, y4, z4, c4);
  }

  public static void line(double x1, double y1, double z1, double x2, double y2, double z2, int c1, int c2, float width) {
    VertexConsumerSupport4.render(buffer, entry, (float) (x1 - camX), (float) (y1 - camY), (float) (z1 - camZ),
        (float) (x2 - camX), (float) (y2 - camY), (float) (z2 - camZ), c1, c2, width);
  }

  private static void vertex(double x, double y, double z, int color) {
    buffer.vertex(entry, (float) (x - camX), (float) (y - camY), (float) (z - camZ)).color(color);
  }

  // ---- helpers ------------------------------------------------------------------------------------------

  public static float ease(float q) {
    q = MathHelper.clamp(q, 0, 1);
    return 1 - (1 - q) * (1 - q) * (1 - q);
  }

  public static float frac(float v) {
    return v - (float) Math.floor(v);
  }

  public static float hash(float v) {
    return frac(MathHelper.sin(v * 12.9898F) * 43758.547F);
  }

  /** A stable 0..1 number for a key, so each find animates a little differently. */
  public static float seed(long key) {
    return Math.floorMod(key * 2654435761L, 1000L) / 1000F;
  }

  public static int argb(int rgb, float alpha) {
    return (Math.round(255 * MathHelper.clamp(alpha, 0, 1)) << 24) | (rgb & 0xFFFFFF);
  }

  public static int mix(int a, int b, float t) {
    t = MathHelper.clamp(t, 0, 1);
    int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
    int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
    return Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
  }
}
