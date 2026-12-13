package dev.koth.donut;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Sus Chunk Scanner's "Beam" look. Under every flag the chunk itself lights up: a glowing tile with a block grid, a
 * square pulse, lit edges, light curtains with a band climbing them and pillars on the corners. On it stands the
 * beam: an aura, a body, a core and a white-hot centre that blend from the flag colour into the second colour,
 * energy pulses and streaks rushing up, three ribbons twisting around it and a crown of light with turning rays and a
 * bursting ring on top. The base has an impact glow, light rays fanning over the ground, rotating rings, ticks and
 * arrows, ripples and halos rising up the beam. Around it fly glowing circles with trails, floating crystals tied to
 * the base and rising sparks. Everything is drawn additively (it glows) and through walls.
 */
public final class SusFlagRenderer {
  private static final float TAU = (float) (Math.PI * 2);

  private static final RenderPipeline GLOW_PIPELINE =
      RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
          .withLocation("kothclient/pipeline/sus_flag_glow")
          .withCull(false)
          .withBlend(BlendFunction.LIGHTNING)
          .withDepthWrite(false)
          .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
          .build();
  private static final RenderLayer GLOW =
      RenderLayer.of("kothclient:sus_flag_glow", RenderSetup.builder(GLOW_PIPELINE).translucent().build());
  private static final RenderPipeline LINE_PIPELINE =
      RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
          .withLocation("kothclient/pipeline/sus_flag_lines")
          .withBlend(BlendFunction.LIGHTNING)
          .withDepthWrite(false)
          .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
          .build();
  private static final RenderLayer LINES =
      RenderLayer.of("kothclient:sus_flag_lines", RenderSetup.builder(LINE_PIPELINE).build());

  /** One flag: a single chunk or a merged zone. */
  public record Flag(double x, double z, double radius, float strength, float fade, boolean zone, float chance) {
    /** A flag with no estimated chance (previews, Deepscan). */
    public Flag(double x, double z, double radius, float strength, float fade, boolean zone) {
      this(x, z, radius, strength, fade, zone, -1);
    }
  }

  /** The look, read from the Sus Chunk Scanner settings each frame. */
  public static final class Style {
    public int color = 0xFF3355;
    public boolean rainbow;
    public double beamHeight = 90;
    public float beamWidth = 1;
    public float glow = 1;
    public float speed = 1;
    public int color2 = 0xFFB347;
    public boolean gradient = true;
    public boolean rings = true, ripples = true, crystals = true, particles = true, label = true;
    public boolean chunk = true, walls = true, helix = true, sunburst = true, crown = true, streaks = true;
    public int orbiters = 4;
    /** Only Sus Chunk Scanner's style owns the HUD labels; Deepscan draws none. */
    public boolean ownsLabels = true;
    double clock;
    long lastFrame;
  }

  private static final Map<Long, Double> GROUND = new HashMap<>();

  // Per-frame state.
  private static VertexConsumer buffer;
  private static MatrixStack.Entry entry;
  private static double camX, camY, camZ;
  private static float rightX, rightY, rightZ, upX, upY, upZ;

  private SusFlagRenderer() {}

  /** Forgets the smoothed ground heights (new world). */
  public static void reset() {
    GROUND.clear();
    LABELS.clear();
  }

  /** The module is off or the Classic look is on: no labels. */
  public static void clearLabels() {
    LABELS.clear();
  }

  private record Placed(Flag flag, double y, double distance, int color, int color2, float seed, int detail) {}

  public static void render(Immediate immediate, MatrixStack matrices, Vec3d camera, List<Flag> flags, Style style) {
    long now = System.nanoTime();
    float dt = style.lastFrame == 0 ? 0.016F : Math.min(0.1F, (now - style.lastFrame) / 1.0E9F);
    style.lastFrame = now;
    style.clock += dt * style.speed;
    if (flags.isEmpty()) {
      if (style.ownsLabels) LABELS.clear();
      return;
    }
    MinecraftClient client = MinecraftClient.getInstance();
    ClientWorld world = client.world;
    if (world == null) return;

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

    float time = (float) style.clock;
    double fallbackY = client.player == null ? camera.y - 2 : client.player.getY() - 1;
    List<Placed> placed = new ArrayList<>();
    for (Flag flag : flags) {
      double y = ground(world, flag.x(), flag.z(), fallbackY, dt);
      double distance = Math.sqrt(sq(flag.x() - camX) + sq(y - camY) + sq(flag.z() - camZ));
      float seed = (float) (((Math.floorMod((long) (flag.x() * 31 + flag.z() * 17), 997L)) / 997.0));
      int color = style.color & 0xFFFFFF, color2 = style.color2 & 0xFFFFFF;
      if (style.rainbow) {
        color = shiftHue(color, time * 0.06F + seed * 0.25F);
        color2 = shiftHue(color2, time * 0.06F + seed * 0.25F);
      }
      int detail = distance < 72 ? 2 : distance < 180 ? 1 : 0;
      placed.add(new Placed(flag, y + 0.06, distance, color, color2, seed, detail));
    }

    entry = matrices.peek();
    buffer = immediate.getBuffer(GLOW);
    for (Placed p : placed) glowPass(p, style, time);
    buffer = immediate.getBuffer(LINES);
    for (Placed p : placed) linePass(p, style, time);
    immediate.draw(GLOW);
    immediate.draw(LINES);
    buffer = null;

    if (style.ownsLabels) {
      if (style.label) collectLabels(placed, style);
      else LABELS.clear();
    }
  }

  // ---- one flag, drawn in two passes (glow quads, then lines) -------------------------------

  private static void glowPass(Placed p, Style s, float t) {
    drawFlag(p, s, t, true);
  }

  private static void linePass(Placed p, Style s, float t) {
    drawFlag(p, s, t, false);
  }

  /** Everything one flag draws: the chunk under it, the base, the beam and what moves around it. */
  private static void drawFlag(Placed p, Style s, float t, boolean glow) {
    float a = ease(p.flag().fade()) * (glow ? s.glow : Math.min(1.0F, s.glow));
    if (a <= 0.01F) return;
    double height = s.beamHeight * (0.6 + 0.4 * p.flag().strength()) * ease(p.flag().fade());
    if (s.chunk) chunk(p, s, t, a, glow);
    base(p, s, t, a, glow);
    if (height > 0.5) beam(p, s, t, a, height, glow);
    if (s.helix && p.detail() >= 1) helix(p, s, t, a, height, glow);
    if (s.crown) crown(p, s, t, a, height, glow);
    if (p.detail() >= 1) {
      orbiters(p, s, t, a, glow);
      if (s.crystals) for (int i = 0; i < 3; i++) {
        if (glow) crystalFaces(p, i, t, argb(p.color(), 0.16F * a));
        else crystalEdges(p, i, t, argb(core(p.color()), 0.95F * a), argb(p.color(), 0.45F * a));
      }
    }
    if (s.particles && p.detail() == 2) sparks(p, t, a, glow);
  }

  private static int core(int color) {
    return mix(color, 0xFFFFFF, 0.55F);
  }

  /** Colour at a height along the beam (0 = foot, 1 = top): the flag colour blending into the second colour. */
  private static int along(Placed p, Style s, double h01) {
    return s.gradient ? mix(p.color(), p.color2(), (float) MathHelper.clamp(h01, 0, 1)) : p.color();
  }

  // ---- the chunk under the beam -------------------------------------------------------------

  private static void chunk(Placed p, Style s, float t, float a, boolean glow) {
    Flag f = p.flag();
    double h = f.radius(), x = f.x(), z = f.z(), y = p.y() + 0.02;
    double x0 = x - h, x1 = x + h, z0 = z - h, z1 = z + h;
    int c = p.color(), hot = core(c);
    float breathe = 0.5F + 0.5F * MathHelper.sin(t * 1.9F + p.seed() * 6);
    float wave = frac(t / 2.4F + p.seed());
    double wallH = 3.2 + 0.9 * breathe;
    float scan = frac(t / 3.1F + p.seed() * 0.7F);
    if (glow) {
      // Fill: brighter in the middle, lit edges.
      int mid = argb(c, (0.16F + 0.06F * breathe) * a), edge = argb(c, 0.07F * a);
      quad(x, y, z, x, y, z, x1, y, z0, x0, y, z0, mid, mid, edge, edge);
      quad(x, y, z, x, y, z, x1, y, z1, x1, y, z0, mid, mid, edge, edge);
      quad(x, y, z, x, y, z, x0, y, z1, x1, y, z1, mid, mid, edge, edge);
      quad(x, y, z, x, y, z, x0, y, z0, x0, y, z1, mid, mid, edge, edge);
      double in = Math.min(2.0, h * 0.25);
      int rim = argb(c, 0.45F * a), clear = c & 0xFFFFFF;
      quad(x0, y, z0, x1, y, z0, x1 - in, y, z0 + in, x0 + in, y, z0 + in, rim, rim, clear, clear);
      quad(x1, y, z0, x1, y, z1, x1 - in, y, z1 - in, x1 - in, y, z0 + in, rim, rim, clear, clear);
      quad(x1, y, z1, x0, y, z1, x0 + in, y, z1 - in, x1 - in, y, z1 - in, rim, rim, clear, clear);
      quad(x0, y, z1, x0, y, z0, x0 + in, y, z0 + in, x0 + in, y, z1 - in, rim, rim, clear, clear);
      // A square pulse running from the middle to the edges.
      squareBand(x, y + 0.01, z, wave * h, 0.6, argb(hot, 0.40F * (1 - wave) * a));
      if (s.walls) {
        // Light curtains standing on the chunk border.
        int foot = argb(c, (0.26F + 0.10F * breathe) * a), top = c & 0xFFFFFF;
        quad(x0, y, z0, x1, y, z0, x1, y + wallH, z0, x0, y + wallH, z0, foot, foot, top, top);
        quad(x1, y, z0, x1, y, z1, x1, y + wallH, z1, x1, y + wallH, z0, foot, foot, top, top);
        quad(x1, y, z1, x0, y, z1, x0, y + wallH, z1, x1, y + wallH, z1, foot, foot, top, top);
        quad(x0, y, z1, x0, y, z0, x0, y + wallH, z0, x0, y + wallH, z1, foot, foot, top, top);
        // A bright band climbing the curtains.
        double sy = y + scan * wallH;
        int band = argb(hot, 0.35F * (1 - scan) * a);
        wallBand(x0, z0, x1, z1, sy, 0.5, band);
        // Light pillars on the corners.
        for (int k = 0; k < 4; k++) {
          double cx = k < 2 ? x0 : x1, cz = k % 2 == 0 ? z0 : z1;
          softBeam(cx, y, cz, 6 + 2 * breathe, 0.55F, argb(c, 0.30F * a), argb(c, 0.30F * a), 6);
        }
      }
    } else {
      int border = argb(hot, 0.85F * a);
      squareLine(x, y + 0.01, z, h, border, 2.5F);
      squareLine(x, y + 0.02, z, wave * h, argb(hot, 0.75F * (1 - wave) * a), 2.0F);
      if (p.detail() == 2) {
        // Faint block grid over the chunk.
        int grid = argb(c, 0.10F * a);
        int step = Math.max(1, (int) Math.round(h * 2 / 16.0));
        for (double g = x0 + step; g < x1 - 0.01; g += step) line(g, y, z0, g, y, z1, grid, grid, 1.0F);
        for (double g = z0 + step; g < z1 - 0.01; g += step) line(x0, y, g, x1, y, g, grid, grid, 1.0F);
      }
      // Corner brackets.
      double b = Math.min(3.0, h * 0.35);
      int bracket = argb(0xFFFFFF, (0.6F + 0.4F * breathe) * a);
      for (int sx = -1; sx <= 1; sx += 2) {
        for (int sz = -1; sz <= 1; sz += 2) {
          double cx = x + sx * h, cz = z + sz * h;
          line(cx, y, cz, cx - sx * b, y, cz, bracket, bracket, 3.0F);
          line(cx, y, cz, cx, y, cz - sz * b, bracket, bracket, 3.0F);
        }
      }
      if (s.walls) {
        int topLine = argb(c, 0.35F * a);
        squareLine(x, y + wallH, z, h, topLine, 1.5F);
        squareLine(x, y + scan * wallH, z, h, argb(hot, 0.8F * (1 - scan) * a), 2.0F);
        for (int k = 0; k < 4; k++) {
          double cx = k < 2 ? x0 : x1, cz = k % 2 == 0 ? z0 : z1;
          line(cx, y, cz, cx, y + 6 + 2 * breathe, cz, argb(hot, 0.9F * a), c & 0xFFFFFF, 2.5F);
        }
      }
    }
  }

  // ---- the base ------------------------------------------------------------------------------

  private static void base(Placed p, Style s, float t, float a, boolean glow) {
    Flag f = p.flag();
    double x = f.x(), z = f.z(), y = p.y() + 0.04;
    int c = p.color(), hot = core(c);
    double r = Math.min(f.radius(), 9.0) * (0.55 + 0.45 * ease(f.fade()));
    int seg = p.detail() == 2 ? 56 : p.detail() == 1 ? 36 : 22;
    float spin = t * 0.7F + p.seed() * TAU;
    float pulse = 0.5F + 0.5F * MathHelper.sin(t * 3.1F + p.seed() * TAU);
    if (glow) {
      // Impact glow where the beam hits the ground.
      disc(x, y, z, 3.4 + 0.4 * pulse, argb(hot, 0.42F * a), c & 0xFFFFFF, seg / 2);
      disc(x, y + 0.01, z, 1.2, argb(0xFFFFFF, 0.45F * a), hot & 0xFFFFFF, 16);
      if (s.sunburst) {
        // Light rays fanning out over the ground.
        int rays = p.detail() == 2 ? 18 : 10;
        for (int i = 0; i < rays; i++) {
          float ang = i * TAU / rays + t * 0.12F + p.seed();
          float flick = 0.75F + 0.25F * MathHelper.sin(t * 2.3F + i * 1.7F);
          double len = r * (0.55 + 0.4 * hash(p.seed() * 7 + i)) * flick;
          groundRay(x, y + 0.005, z, ang, len, 0.75, argb(hot, 0.24F * a));
        }
      }
      if (s.rings) {
        band(x, y + 0.02, z, 2.0, 0.35 + 0.25 * pulse, argb(c, (0.35F + 0.30F * pulse) * a), seg);
        band(x, y + 0.02, z, r * 0.62, 0.45, argb(c, 0.22F * a), seg);
        band(x, y + 0.02, z, r * 0.96, 0.55, argb(c, 0.16F * a), seg);
      }
      if (s.ripples) {
        for (int i = 0; i < 2; i++) {
          float q = frac(t / 2.6F + i * 0.5F + p.seed());
          band(x, y + 0.03, z, 1.0 + q * r * 1.35, 0.35 + q * 1.4, argb(c, 0.5F * (1 - q) * (1 - q) * a), seg);
        }
      }
      float breathe = 0.5F + 0.5F * MathHelper.sin(t * 2.4F + p.seed() * 5);
      billboardDisc(x, y + 0.6, z, 2.6 + 0.6 * breathe, argb(c, 0.42F * a), c & 0xFFFFFF, 24);
      billboardDisc(x, y + 0.6, z, 1.0, argb(0xFFFFFF, 0.60F * a), hot & 0xFFFFFF, 16);
    } else {
      if (s.rings) {
        circle(x, y, z, 2.0, seg, argb(hot, 0.9F * a), 2.5F, 0, 1);
        for (int i = 0; i < 3; i++) {
          float start = spin + i * TAU / 3;
          arc(x, y, z, r * 0.45, start, start + TAU * 0.22F, seg / 3, argb(c, 0.95F * a), 3.0F);
        }
        int dashes = 28;
        for (int i = 0; i < dashes; i++) {
          float start = -spin * 0.6F + i * TAU / dashes;
          arc(x, y, z, r * 0.62, start, start + TAU / dashes * 0.55F, 3, argb(c, 0.75F * a), 2.0F);
        }
        int ticks = p.detail() == 0 ? 24 : 48;
        for (int i = 0; i < ticks; i++) {
          float ang = spin * 0.2F + i * TAU / ticks;
          double len = i % 6 == 0 ? 0.9 : 0.35;
          double r1 = r * 0.8, r2 = r1 + len;
          int col = argb(c, (i % 6 == 0 ? 0.85F : 0.45F) * a);
          line(x + Math.cos(ang) * r1, y, z + Math.sin(ang) * r1, x + Math.cos(ang) * r2, y, z + Math.sin(ang) * r2, col, col, 1.5F);
        }
        circle(x, y, z, r * 0.96, seg, argb(c, 0.40F * a), 1.5F, 0, 1);
        for (int i = 0; i < 4; i++) {
          float ang = -spin * 0.35F + i * TAU / 4;
          double tipR = r * 0.96 - 0.15, baseR = r * 0.96 + 0.9, side = 0.45;
          double tx = x + Math.cos(ang) * tipR, tz = z + Math.sin(ang) * tipR;
          double lx = x + Math.cos(ang) * baseR - Math.sin(ang) * side, lz = z + Math.sin(ang) * baseR + Math.cos(ang) * side;
          double rx = x + Math.cos(ang) * baseR + Math.sin(ang) * side, rz = z + Math.sin(ang) * baseR - Math.cos(ang) * side;
          int col = argb(hot, 0.9F * a);
          line(lx, y, lz, tx, y, tz, col, col, 2.5F);
          line(tx, y, tz, rx, y, rz, col, col, 2.5F);
        }
      }
      if (s.ripples) {
        for (int i = 0; i < 2; i++) {
          float q = frac(t / 2.6F + i * 0.5F + p.seed());
          circle(x, y + 0.01, z, 1.0 + q * r * 1.35, seg, argb(hot, 0.7F * (1 - q) * (1 - q) * a), 2.0F, 0, 1);
        }
      }
    }
  }

  // ---- the beam ------------------------------------------------------------------------------

  private static void beam(Placed p, Style s, float t, float a, double height, boolean glow) {
    Flag f = p.flag();
    double x = f.x(), z = f.z(), y = p.y();
    float breathe = 1 + 0.08F * MathHelper.sin(t * 2.3F + p.seed() * 4);
    float w = s.beamWidth * breathe;
    int c = p.color(), top = along(p, s, 1);
    if (glow) {
      // Aura, body, core and a white-hot centre line.
      softBeam(x, y, z, height, w * 3.4F, argb(c, 0.07F * a), argb(top, 0.07F * a), 14);
      softBeam(x, y, z, height, w * 1.4F, argb(c, 0.26F * a), argb(top, 0.26F * a), 14);
      softBeam(x, y, z, height * 0.97, w * 0.5F, argb(core(c), 0.62F * a), argb(core(top), 0.62F * a), 14);
      softBeam(x, y, z, height * 0.9, w * 0.16F, argb(0xFFFFFF, 0.80F * a), argb(core(top), 0.80F * a), 10);
      // Energy pulses running up.
      for (int i = 0; i < 3; i++) {
        float q = frac(t / 2.2F + i / 3.0F + p.seed());
        double center = y + q * height, len = 3 + 3 * q;
        float alpha = 0.55F * MathHelper.sin(q * (float) Math.PI) * a;
        segmentGlow(x, z, center - len, center + len, w * 1.7F, argb(core(along(p, s, q)), alpha));
      }
      // Halo rings sliding up from the base.
      if (s.rings) {
        for (int i = 0; i < 3; i++) {
          float q = frac(t / 2.8F + i / 3.0F + p.seed());
          band(x, y + q * 14, z, 3.2 * (1 - q) + 0.7, 0.22, argb(along(p, s, q * 14 / height), 0.40F * (1 - q) * a), 28);
        }
      }
      if (s.streaks && p.detail() >= 1) {
        for (int i = 0; i < 10; i++) {
          float h1 = hash(p.seed() * 71 + i * 3.1F), q = frac(t * (0.35F + 0.4F * h1) + hash(i * 9.7F + p.seed()));
          double sy = y + q * height * 0.8, len = 2 + 4 * h1;
          double ox = (hash(i * 4.3F + p.seed() * 3) - 0.5) * w * 0.7, oz = (hash(i * 6.1F + p.seed() * 5) - 0.5) * w * 0.7;
          segmentGlow(x + ox, z + oz, sy, sy + len, w * 0.35F, argb(0xFFFFFF, 0.45F * (1 - q) * a));
        }
      }
    } else {
      line(x, y, z, x, y + height, z, argb(0xFFFFFF, 0.95F * a), top & 0xFFFFFF, 3.0F);
      if (s.rings) {
        for (int i = 0; i < 3; i++) {
          float q = frac(t / 2.8F + i / 3.0F + p.seed());
          circle(x, y + q * 14, z, 3.2 * (1 - q) + 0.7, 28, argb(core(along(p, s, q * 14 / height)), 0.7F * (1 - q) * a), 2.0F, 0, 1);
        }
      }
      if (s.streaks && p.detail() >= 1) {
        for (int i = 0; i < 10; i++) {
          float h1 = hash(p.seed() * 71 + i * 3.1F), q = frac(t * (0.35F + 0.4F * h1) + hash(i * 9.7F + p.seed()));
          double sy = y + q * height * 0.8, len = 2 + 4 * h1;
          double ox = (hash(i * 4.3F + p.seed() * 3) - 0.5) * w * 0.7, oz = (hash(i * 6.1F + p.seed() * 5) - 0.5) * w * 0.7;
          line(x + ox, sy, z + oz, x + ox, sy + len, z + oz, 0x00FFFFFF, argb(0xFFFFFF, 0.8F * (1 - q) * a), 1.5F);
        }
      }
    }
  }

  /** Three ribbons twisting up around the beam, wide at the foot and narrowing as they climb. */
  private static void helix(Placed p, Style s, float t, float a, double height, boolean glow) {
    Flag f = p.flag();
    double x = f.x(), z = f.z(), y = p.y();
    double climb = Math.min(height * 0.75, 48);
    int steps = p.detail() == 2 ? 72 : 40;
    float w = s.beamWidth;
    for (int strand = 0; strand < 3; strand++) {
      double px = 0, py = 0, pz = 0;
      for (int j = 0; j <= steps; j++) {
        double h01 = j / (double) steps;
        double rad = w * (2.1 - 1.4 * h01);
        double ang = h01 * climb * 0.42 - t * 2.2 + strand * TAU / 3 + p.seed() * TAU;
        double nx = x + Math.cos(ang) * rad, ny = y + 0.3 + h01 * climb, nz = z + Math.sin(ang) * rad;
        if (j > 0) {
          float alpha = (float) Math.pow(1 - h01, 1.3) * a;
          int col = along(p, s, (ny - y) / Math.max(1, height));
          if (glow) ribbon(px, py, pz, nx, ny, nz, 0.42, argb(col, 0.45F * alpha));
          else line(px, py, pz, nx, ny, nz, argb(core(col), 0.9F * alpha), argb(core(col), 0.9F * alpha), 2.0F);
        }
        px = nx;
        py = ny;
        pz = nz;
      }
    }
  }

  /** The top of the beam: a star of light with slowly turning rays and a ring bursting outwards. */
  private static void crown(Placed p, Style s, float t, float a, double height, boolean glow) {
    Flag f = p.flag();
    double x = f.x(), z = f.z(), y = p.y() + height;
    int c = along(p, s, 1);
    float q = frac(t / 3.0F + p.seed());
    if (glow) {
      billboardDisc(x, y, z, 2.8, argb(c, 0.40F * a), c & 0xFFFFFF, 20);
      billboardDisc(x, y, z, 0.9, argb(0xFFFFFF, 0.65F * a), core(c) & 0xFFFFFF, 14);
      int rays = 6;
      for (int i = 0; i < rays; i++) {
        float ang = i * TAU / rays + t * 0.25F;
        float flick = 0.8F + 0.2F * MathHelper.sin(t * 3.0F + i * 2.0F);
        double len = (i % 2 == 0 ? 7.0 : 4.0) * flick;
        billboardRay(x, y, z, ang, len, 0.32, argb(core(c), 0.55F * a));
      }
      band(x, y, z, 0.5 + q * 7, 0.3 + q * 0.8, argb(c, 0.45F * (1 - q) * (1 - q) * a), 32);
    } else {
      circle(x, y, z, 0.5 + q * 7, 32, argb(core(c), 0.75F * (1 - q) * (1 - q) * a), 2.0F, 0, 1);
      float spin = t * 1.1F;
      for (int i = 0; i < 3; i++) arc(x, y, z, 1.4, spin + i * TAU / 3, spin + i * TAU / 3 + TAU * 0.2F, 6, argb(core(c), 0.85F * a), 2.0F);
    }
  }

  private static void orbiters(Placed p, Style s, float t, float a, boolean glow) {
    int c = p.color(), hot = core(c);
    for (int i = 0; i < s.orbiters; i++) {
      if (glow) {
        int trail = p.detail() == 2 ? 14 : 6;
        for (int j = trail; j >= 1; j--) {
          Vec3d o = orbiter(p, i, s.orbiters, t - j * 0.04F);
          float tf = 1 - j / (float) (trail + 1);
          billboardDisc(o.x, o.y, o.z, 0.34 * tf + 0.05, argb(c, 0.32F * tf * a), c & 0xFFFFFF, 8);
        }
        Vec3d o = orbiter(p, i, s.orbiters, t);
        billboardDisc(o.x, o.y, o.z, 0.8, argb(c, 0.40F * a), c & 0xFFFFFF, 12);
        billboardDisc(o.x, o.y, o.z, 0.26, argb(0xFFFFFF, 0.8F * a), hot & 0xFFFFFF, 8);
      } else {
        Vec3d o = orbiter(p, i, s.orbiters, t);
        billboardCircle(o.x, o.y, o.z, 0.44, 16, argb(hot, 0.95F * a), 2.0F);
        billboardCircle(o.x, o.y, o.z, 0.2, 10, argb(c, 0.8F * a), 1.5F);
      }
    }
  }

  private static void sparks(Placed p, float t, float a, boolean glow) {
    Flag f = p.flag();
    double x = f.x(), z = f.z(), y = p.y();
    int c = p.color(), hot = core(c);
    for (int i = 0; i < 20; i++) {
      float h1 = hash(p.seed() * 91 + i * 13.7F), h2 = hash(p.seed() * 37 + i * 7.1F), h3 = hash(p.seed() * 11 + i * 3.3F);
      float q = frac(t * (0.18F + 0.22F * h3) + h1);
      double ang = h2 * TAU + t * 0.3F;
      double rad = (0.25 + 0.7 * h1) * f.radius() * 0.85;
      double px = x + Math.cos(ang) * rad, pz = z + Math.sin(ang) * rad, py = y + q * 9;
      float alpha = (1 - q) * MathHelper.clamp(q * 6, 0, 1) * a;
      if (glow) billboardDisc(px, py, pz, 0.15, argb(hot, 0.8F * alpha), c & 0xFFFFFF, 6);
      else line(px, py, pz, px, py + 0.55, pz, c & 0xFFFFFF, argb(hot, 0.9F * alpha), 1.5F);
    }
  }

  // ---- labels (drawn on the HUD with KOTH's font) ----------------------------------------

  /** A label waiting for the HUD pass: where it is in the world and what it says. */
  private record Label(double x, double y, double z, String title, String info, int color, float alpha) {}

  private static final List<Label> LABELS = new ArrayList<>();
  private static dev.koth.render.KothTypography type;
  private static dev.koth.render.KothPaint paint;

  private static void collectLabels(List<Placed> placed, Style s) {
    LABELS.clear();
    for (Placed p : placed) {
      Flag f = p.flag();
      float a = ease(f.fade());
      if (a < 0.05F) continue;
      double height = s.beamHeight * (0.6 + 0.4 * f.strength()) * a;
      double ly = p.y() + Math.min(5.0, height * 0.5);
      String title = f.zone() ? "SUS ZONE" : "SUS CHUNK";
      String info = Math.round(p.distance()) + "m" + (f.chance() < 0 ? "" : "  ·  " + Math.round(f.chance() * 100) + "% chance");
      LABELS.add(new Label(f.x(), ly, f.z(), title, info, p.color(), a));
    }
  }

  /**
   * HUD pass: a small, quiet tag over a flag, only while you look at it (near the crosshair). It fades in as the
   * crosshair gets close and out as it moves away, and only the flag closest to the crosshair gets one.
   */
  public static void drawLabels(net.minecraft.client.gui.DrawContext g, float tickDelta) {
    MinecraftClient client = MinecraftClient.getInstance();
    if (LABELS.isEmpty() || client.options.hudHidden || client.world == null || client.currentScreen != null) return;
    if (type == null) {
      type = new dev.koth.render.KothTypography(client.getTextureManager(), 3);
      paint = new dev.koth.render.KothPaint(client.getTextureManager(), 2);
    }
    double cx = g.getScaledWindowWidth() / 2.0, cy = g.getScaledWindowHeight() / 2.0;
    Label best = null;
    Vec3d bestScreen = null;
    double bestAim = Double.MAX_VALUE;
    for (Label label : LABELS) {
      Vec3d screen = dev.koth.combat.Render3D.toScreen(new Vec3d(label.x(), label.y(), label.z()), tickDelta);
      if (screen == null) continue;
      double aim = Math.hypot(screen.x - cx, screen.y - cy);
      if (aim < bestAim) {
        bestAim = aim;
        best = label;
        bestScreen = screen;
      }
    }
    if (best == null || bestAim > 90) return;
    float a = best.alpha() * (float) MathHelper.clamp(1 - (bestAim - 35) / 55, 0, 1);
    if (a < 0.03F) return;
    paint.beginFrame();
    String text = best.title() + "  ·  " + best.info();
    int w = type.width(text, 9, false) + 18, h = 15;
    int x = (int) Math.round(bestScreen.x) - w / 2, y = (int) Math.round(bestScreen.y) - h - 4;
    int c = best.color() & 0xFFFFFF;
    paint.fadingPanel(g, x, y, w, h, 7, 0xB00D0F14, argb(c, 0.45F), Math.round(255 * a));
    paint.fadingPanel(g, x + 6, y + 6, 4, 4, 2, argb(mix(c, 0xFFFFFF, 0.3F), 1), 0, Math.round(255 * a));
    type.draw(g, text, x + 13, y + 3, 9, argb(0xDDE1EA, a), false);
  }

  // ---- moving parts ------------------------------------------------------------------------

  /** A circle flying around the chunk on a tilted orbit, bobbing up and down. */
  private static Vec3d orbiter(Placed p, int i, int count, float t) {
    Flag f = p.flag();
    float h1 = hash(p.seed() * 53 + i * 5.3F), h2 = hash(p.seed() * 19 + i * 9.1F);
    double radius = f.radius() * (0.55 + 0.35 * h1);
    float speed = (0.55F + 0.5F * h2) * (i % 2 == 0 ? 1 : -1);
    float ang = t * speed + i * TAU / Math.max(1, count) + p.seed() * TAU;
    float tilt = (h1 - 0.5F) * 0.9F;
    double ox = Math.cos(ang) * radius, oz = Math.sin(ang) * radius;
    double oy = 2.2 + 3.5 * h2 + Math.sin(ang) * radius * Math.sin(tilt) + 0.6 * Math.sin(t * 1.7F + i);
    return new Vec3d(f.x() + ox, p.y() + oy, f.z() + oz * Math.cos(tilt));
  }

  /** Centre and size of a floating crystal. */
  private static double[] crystal(Placed p, int i, float t) {
    Flag f = p.flag();
    float ang = -t * 0.35F + i * TAU / 3 + p.seed() * 3;
    double radius = f.radius() * 0.72;
    double cx = f.x() + Math.cos(ang) * radius, cz = f.z() + Math.sin(ang) * radius;
    double cy = p.y() + 2.6 + 0.5 * Math.sin(t * 1.6F + i * 2.1F);
    return new double[] {cx, cy, cz, 0.55, t * 1.4F + i};
  }

  private static double[][] crystalPoints(double[] c) {
    double cx = c[0], cy = c[1], cz = c[2], size = c[3], spin = c[4];
    double[][] pts = new double[6][];
    for (int k = 0; k < 4; k++) {
      double ang = spin + k * Math.PI / 2;
      pts[k] = new double[] {cx + Math.cos(ang) * size * 0.7, cy, cz + Math.sin(ang) * size * 0.7};
    }
    pts[4] = new double[] {cx, cy + size * 1.25, cz};
    pts[5] = new double[] {cx, cy - size * 1.25, cz};
    return pts;
  }

  private static void crystalFaces(Placed p, int i, float t, int color) {
    double[][] pts = crystalPoints(crystal(p, i, t));
    for (int k = 0; k < 4; k++) {
      double[] a = pts[k], b = pts[(k + 1) % 4];
      for (int tip = 4; tip <= 5; tip++) {
        double[] c = pts[tip];
        quad(a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], c[0], c[1], c[2], color, color, color, color);
      }
    }
  }

  private static void crystalEdges(Placed p, int i, float t, int bright, int tether) {
    double[] c = crystal(p, i, t);
    double[][] pts = crystalPoints(c);
    for (int k = 0; k < 4; k++) {
      double[] a = pts[k], b = pts[(k + 1) % 4];
      line(a[0], a[1], a[2], b[0], b[1], b[2], bright, bright, 2.0F);
      line(a[0], a[1], a[2], pts[4][0], pts[4][1], pts[4][2], bright, bright, 2.0F);
      line(a[0], a[1], a[2], pts[5][0], pts[5][1], pts[5][2], bright, bright, 2.0F);
    }
    // Tether down to the base of the beam.
    line(pts[5][0], pts[5][1], pts[5][2], p.flag().x(), p.y() + 0.05, p.flag().z(), tether, tether & 0x00FFFFFF, 1.5F);
  }

  // ---- primitives --------------------------------------------------------------------------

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

  /** Flat disc on the ground: bright centre fading to the edge. */
  private static void disc(double x, double y, double z, double r, int center, int edge, int seg) {
    for (int i = 0; i < seg; i++) {
      double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
      quad(x, y, z, x, y, z, x + Math.cos(a2) * r, y, z + Math.sin(a2) * r, x + Math.cos(a1) * r, y, z + Math.sin(a1) * r,
          center, center, edge, edge);
    }
  }

  /** Flat glowing band (a ring with soft inner and outer edges). */
  private static void band(double x, double y, double z, double r, double width, int color, int seg) {
    double inner = Math.max(0, r - width / 2), outer = r + width / 2;
    int clear = color & 0x00FFFFFF;
    for (int i = 0; i < seg; i++) {
      double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
      double c1 = Math.cos(a1), s1 = Math.sin(a1), c2 = Math.cos(a2), s2 = Math.sin(a2);
      quad(x + c1 * inner, y, z + s1 * inner, x + c2 * inner, y, z + s2 * inner, x + c2 * r, y, z + s2 * r, x + c1 * r, y, z + s1 * r,
          clear, clear, color, color);
      quad(x + c1 * r, y, z + s1 * r, x + c2 * r, y, z + s2 * r, x + c2 * outer, y, z + s2 * outer, x + c1 * outer, y, z + s1 * outer,
          color, color, clear, clear);
    }
  }

  /** Short bright piece of the beam (an energy pulse), soft at both ends. */
  private static void segmentGlow(double x, double z, double y1, double y2, float width, int color) {
    double dx = x - camX, dz = z - camZ;
    double len = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
    double sx = -dz / len * width / 2, sz = dx / len * width / 2;
    double mid = (y1 + y2) / 2;
    int clear = color & 0x00FFFFFF;
    quad(x - sx, y1, z - sz, x, y1, z, x, mid, z, x - sx, mid, z - sz, clear, clear, color, clear);
    quad(x, y1, z, x + sx, y1, z + sz, x + sx, mid, z + sz, x, mid, z, clear, clear, clear, color);
    quad(x - sx, mid, z - sz, x, mid, z, x, y2, z, x - sx, y2, z - sz, clear, color, clear, clear);
    quad(x, mid, z, x + sx, mid, z + sz, x + sx, y2, z + sz, x, y2, z, color, clear, clear, clear);
  }

  /** Round glow that always faces the camera. */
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

  private static void line(double x1, double y1, double z1, double x2, double y2, double z2, int c1, int c2, float width) {
    VertexConsumerSupport4.render(buffer, entry, (float) (x1 - camX), (float) (y1 - camY), (float) (z1 - camZ),
        (float) (x2 - camX), (float) (y2 - camY), (float) (z2 - camZ), c1, c2, width);
  }

  private static void circle(double x, double y, double z, double r, int seg, int color, float width, float from, float to) {
    arc(x, y, z, r, from * TAU, to * TAU, seg, color, width);
  }

  private static void arc(double x, double y, double z, double r, float start, float end, int seg, int color, float width) {
    seg = Math.max(2, seg);
    double px = x + Math.cos(start) * r, pz = z + Math.sin(start) * r;
    for (int i = 1; i <= seg; i++) {
      double ang = start + (end - start) * i / seg;
      double nx = x + Math.cos(ang) * r, nz = z + Math.sin(ang) * r;
      line(px, y, pz, nx, y, nz, color, color, width);
      px = nx;
      pz = nz;
    }
  }

  private static void billboardCircle(double x, double y, double z, double r, int seg, int color, float width) {
    double pxx = x + rightX * r, pyy = y + rightY * r, pzz = z + rightZ * r;
    for (int i = 1; i <= seg; i++) {
      double ang = i * TAU / seg;
      double c = Math.cos(ang) * r, s = Math.sin(ang) * r;
      double nx = x + rightX * c + upX * s, ny = y + rightY * c + upY * s, nz = z + rightZ * c + upZ * s;
      line(pxx, pyy, pzz, nx, ny, nz, color, color, width);
      pxx = nx;
      pyy = ny;
      pzz = nz;
    }
  }

  /** Vertical soft strip turned to the camera, fading towards the top, with a colour from foot to top. */
  private static void softBeam(double x, double y, double z, double height, float width, int footColor, int topColor, int steps) {
    double dx = x - camX, dz = z - camZ;
    double len = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
    double sx = -dz / len * width / 2, sz = dx / len * width / 2;
    int footAlpha = footColor >>> 24;
    for (int i = 0; i < steps; i++) {
      float q1 = i / (float) steps, q2 = (i + 1) / (float) steps;
      double y1 = y + height * q1, y2 = y + height * q2;
      int col1 = mix(footColor, topColor, q1), col2 = mix(footColor, topColor, q2);
      int c1 = withAlpha(col1, Math.round(footAlpha * fall(q1))), c2 = withAlpha(col2, Math.round(footAlpha * fall(q2)));
      int e1 = col1 & 0xFFFFFF, e2 = col2 & 0xFFFFFF;
      quad(x - sx, y1, z - sz, x, y1, z, x, y2, z, x - sx, y2, z - sz, e1, c1, c2, e2);
      quad(x, y1, z, x + sx, y1, z + sz, x + sx, y2, z + sz, x, y2, z, c1, e1, e2, c2);
    }
  }

  /** Horizontal square band (soft both sides) of half-size {@code half}. */
  private static void squareBand(double x, double y, double z, double half, double width, int color) {
    if (half < 0.05) return;
    double in = Math.max(0, half - width / 2), out = half + width / 2;
    int clear = color & 0xFFFFFF;
    double[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
    for (int k = 0; k < 4; k++) {
      double[] a = corners[k], b = corners[(k + 1) % 4];
      quad(x + a[0] * in, y, z + a[1] * in, x + b[0] * in, y, z + b[1] * in, x + b[0] * half, y, z + b[1] * half, x + a[0] * half, y, z + a[1] * half, clear, clear, color, color);
      quad(x + a[0] * half, y, z + a[1] * half, x + b[0] * half, y, z + b[1] * half, x + b[0] * out, y, z + b[1] * out, x + a[0] * out, y, z + a[1] * out, color, color, clear, clear);
    }
  }

  /** A soft horizontal band wrapped around the four walls of a box. */
  private static void wallBand(double x0, double z0, double x1, double z1, double y, double height, int color) {
    int clear = color & 0xFFFFFF;
    double lo = y - height / 2, hi = y + height / 2;
    double[][] edges = {{x0, z0, x1, z0}, {x1, z0, x1, z1}, {x1, z1, x0, z1}, {x0, z1, x0, z0}};
    for (double[] e : edges) {
      quad(e[0], lo, e[1], e[2], lo, e[3], e[2], y, e[3], e[0], y, e[1], clear, clear, color, color);
      quad(e[0], y, e[1], e[2], y, e[3], e[2], hi, e[3], e[0], hi, e[1], color, color, clear, clear);
    }
  }

  private static void squareLine(double x, double y, double z, double half, int color, float width) {
    if (half < 0.05) return;
    line(x - half, y, z - half, x + half, y, z - half, color, color, width);
    line(x + half, y, z - half, x + half, y, z + half, color, color, width);
    line(x + half, y, z + half, x - half, y, z + half, color, color, width);
    line(x - half, y, z + half, x - half, y, z - half, color, color, width);
  }

  /** A tapered light ray lying on the ground, bright at the centre and fading to its tip. */
  private static void groundRay(double x, double y, double z, float ang, double length, double width, int color) {
    double dx = Math.cos(ang), dz = Math.sin(ang), px = -dz * width / 2, pz = dx * width / 2;
    double tx = x + dx * length, tz = z + dz * length;
    int clear = color & 0xFFFFFF;
    quad(x - px, y, z - pz, x, y, z, tx, y, tz, tx, y, tz, clear, color, clear, clear);
    quad(x, y, z, x + px, y, z + pz, tx, y, tz, tx, y, tz, color, clear, clear, clear);
  }

  /** A tapered ray that faces the camera, at an angle in the screen plane. */
  private static void billboardRay(double x, double y, double z, float ang, double length, double width, int color) {
    double c = Math.cos(ang), s = Math.sin(ang);
    double dX = rightX * c + upX * s, dY = rightY * c + upY * s, dZ = rightZ * c + upZ * s;
    double pX = (-rightX * s + upX * c) * width / 2, pY = (-rightY * s + upY * c) * width / 2, pZ = (-rightZ * s + upZ * c) * width / 2;
    double tx = x + dX * length, ty = y + dY * length, tz = z + dZ * length;
    int clear = color & 0xFFFFFF;
    quad(x - pX, y - pY, z - pZ, x, y, z, tx, ty, tz, tx, ty, tz, clear, color, clear, clear);
    quad(x, y, z, x + pX, y + pY, z + pZ, tx, ty, tz, tx, ty, tz, color, clear, clear, clear);
  }

  /** A soft ribbon between two points, turned to the camera (glowing centre, clear edges). */
  private static void ribbon(double x1, double y1, double z1, double x2, double y2, double z2, double width, int color) {
    double tx = x2 - x1, ty = y2 - y1, tz = z2 - z1;
    double vx = (x1 + x2) / 2 - camX, vy = (y1 + y2) / 2 - camY, vz = (z1 + z2) / 2 - camZ;
    double sx = ty * vz - tz * vy, sy = tz * vx - tx * vz, sz = tx * vy - ty * vx;
    double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
    if (len < 1.0E-6) return;
    double k = width / 2 / len;
    sx *= k;
    sy *= k;
    sz *= k;
    int clear = color & 0xFFFFFF;
    quad(x1 - sx, y1 - sy, z1 - sz, x1, y1, z1, x2, y2, z2, x2 - sx, y2 - sy, z2 - sz, clear, color, color, clear);
    quad(x1, y1, z1, x1 + sx, y1 + sy, z1 + sz, x2 + sx, y2 + sy, z2 + sz, x2, y2, z2, color, clear, clear, color);
  }

  // ---- helpers -----------------------------------------------------------------------------

  /** Top of the ground at the flag, smoothed so it does not jump while chunks load. */
  private static double ground(ClientWorld world, double x, double z, double fallback, float dt) {
    int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
    long key = ((long) bx << 32) ^ (bz & 0xFFFFFFFFL);
    int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz);
    double target = top <= world.getBottomY() ? GROUND.getOrDefault(key, fallback) : top;
    Double last = GROUND.get(key);
    double value = last == null ? target : last + (target - last) * Math.min(1, dt * 6);
    GROUND.put(key, value);
    if (GROUND.size() > 4096) GROUND.clear();
    return value;
  }

  private static float fall(float q) {
    // A bright foot, then a smooth fade to nothing at the top.
    float foot = q < 0.06F ? 1.0F : 1.0F - (q - 0.06F) / 0.94F;
    return foot * foot;
  }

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
    return withAlpha(rgb, Math.round(255 * MathHelper.clamp(alpha, 0, 1)));
  }

  private static int withAlpha(int rgb, int alpha) {
    return (MathHelper.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
  }

  private static int mix(int a, int b, float t) {
    int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
    int br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
    return Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
  }

  private static int shiftHue(int rgb, float amount) {
    float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, b = (rgb & 255) / 255F;
    float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
    float hue;
    if (max == min) hue = 0;
    else if (max == r) hue = ((g - b) / (max - min)) / 6F;
    else if (max == g) hue = ((b - r) / (max - min) + 2) / 6F;
    else hue = ((r - g) / (max - min) + 4) / 6F;
    float sat = max == 0 ? 0 : (max - min) / max;
    return MathHelper.hsvToRgb(frac(hue + amount), Math.max(0.55F, sat), Math.max(0.85F, max)) & 0xFFFFFF;
  }
}
