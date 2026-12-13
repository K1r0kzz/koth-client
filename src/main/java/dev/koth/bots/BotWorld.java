package dev.koth.bots;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import dev.koth.bots.BotSuite.Kind;
import dev.koth.donut.VertexConsumerSupport4;
import java.lang.reflect.Constructor;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * The bots in the world, in KOTH's look: everything glows (additive light) and shows through walls.
 * <ul>
 *   <li>Area Miner: an energy field around the area, pylons on the corners, a lit layer with a scan line sweeping
 *       over it and the path ahead as a ribbon with light flowing along it.</li>
 *   <li>Builder: the schematic hologram in KOTH colours, a frame and floor grid around what is left to build, a scan
 *       plane rising through it, twinkling blocks still to place, and the restock chests marked with crystals.</li>
 *   <li>Elytra Pilot: the route as one smooth strip of light with pulses and arrows running to the destination, and a beacon:
 *       a tall two-tone beam, a hexagon landing pad, ripples and motes spiralling up.</li>
 *   <li>Elytra Finder: a smaller beacon on its target and crystals over the structures it already knows.</li>
 *   <li>Villager Trade: a halo over every villager, a ring at its feet and a soft aura, tinted by its trade state.</li>
 *   <li>Spawner Protect: your safe range as a ring around you, and the spawner it mines boxed in light.</li>
 * </ul>
 */
final class BotWorld {
  private static final float TAU = (float) (Math.PI * 2);

  private static final RenderPipeline GLOW_PIPELINE =
      RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
          .withLocation("kothclient/pipeline/bot_glow")
          .withCull(false)
          .withBlend(BlendFunction.LIGHTNING)
          .withDepthWrite(false)
          .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
          .build();
  private static final RenderLayer GLOW =
      RenderLayer.of("kothclient:bot_glow", RenderSetup.builder(GLOW_PIPELINE).translucent().build());
  private static final RenderPipeline LINE_PIPELINE =
      RenderPipeline.builder(RenderPipelines.RENDERTYPE_LINES_SNIPPET)
          .withLocation("kothclient/pipeline/bot_lines")
          .withBlend(BlendFunction.LIGHTNING)
          .withDepthWrite(false)
          .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
          .build();
  private static final RenderLayer LINES =
      RenderLayer.of("kothclient:bot_lines", RenderSetup.builder(LINE_PIPELINE).build());

  private static VertexConsumer buffer;
  private static MatrixStack.Entry entry;
  private static double camX, camY, camZ;
  private static float rightX, rightY, rightZ, upX, upY, upZ;
  private static long lastFrame;
  private static double clock;
  private static long frameDrawn;

  /** One frame of what each bot shows, read once and drawn in both passes. */
  private record Scene(Miner miner, Builder builder, Beacon pilot, Beacon finder, List<Vec3d> structures,
                       List<Halo> villagers, Guard spawner) {}

  private record Miner(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int layer, boolean area, List<Vec3d> path) {}

  private record Builder(Box bounds, List<Vec3d> pending, List<BlockPos> chests) {}

  private record Beacon(Vec3d at, List<Vec3d> route, int c1, int c2, double height, double scale) {}

  private record Halo(Box box, int color) {}

  private record Guard(Vec3d center, double range, BlockPos target, boolean panic) {}

  private BotWorld() {}

  static void render(WorldRenderContext context) {
    MinecraftClient client = MinecraftClient.getInstance();
    ClientWorld world = client.world;
    MatrixStack matrices = context.matrices();
    if (world == null || client.player == null || matrices == null || !(context.consumers() instanceof Immediate immediate)) return;
    long now = System.nanoTime();
    float dt = lastFrame == 0 ? 0.016F : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
    lastFrame = now;
    clock += dt;
    try {
      Scene scene = read(world);
      if (scene == null) return;
      Vec3d camera = context.worldState().cameraRenderState.pos;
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
      float t = (float) clock;
      entry = matrices.peek();
      buffer = immediate.getBuffer(GLOW);
      draw(scene, t, true);
      buffer = immediate.getBuffer(LINES);
      draw(scene, t, false);
      immediate.draw(GLOW);
      immediate.draw(LINES);
    } catch (RuntimeException error) {
      // A bot changed shape: leave its drawing to the engine.
    } finally {
      buffer = null;
    }
  }

  // ---- reading ---------------------------------------------------------------------------------

  private static Scene read(ClientWorld world) {
    Miner miner = null;
    Builder builder = null;
    Beacon pilot = null, finder = null;
    List<Vec3d> structures = List.of();
    List<Halo> villagers = List.of();
    Guard spawner = null;
    boolean any = false;

    Object bot = on(Kind.AREA_MINER);
    if (bot != null) {
      any = true;
      if (Peek.flag(bot, "areaDefined")) {
        List<Vec3d> path = new ArrayList<>();
        if (Peek.settingOn(bot, "showPath", true) && Peek.get(bot, "previewPathBlocks") instanceof Collection<?> blocks)
          for (Object block : blocks) if (block instanceof BlockPos pos && path.size() < 600) path.add(Vec3d.ofCenter(pos));
        miner = new Miner(Peek.integer(bot, "areaMinX", 0), Peek.integer(bot, "areaMinY", 0), Peek.integer(bot, "areaMinZ", 0),
            Peek.integer(bot, "areaMaxX", 0), Peek.integer(bot, "areaMaxY", 0), Peek.integer(bot, "areaMaxZ", 0),
            Peek.integer(bot, "focusLayerY", Integer.MIN_VALUE), Peek.settingOn(bot, "showArea", true), path);
        BotSuite.worldDrawn(Kind.AREA_MINER);
      }
    }

    bot = on(Kind.BUILDER);
    if (bot != null) {
      any = true;
      builder = builder(world, bot);
    }

    bot = on(Kind.ELYTRA_PILOT);
    if (bot != null) {
      any = true;
      Object scene = Peek.get(bot, "scene");
      if (scene != null) {
        BotSuite.worldDrawn(Kind.ELYTRA_PILOT);
        if (Peek.flag(scene, "destinationActive")) {
          double x = Peek.decimal(scene, "destinationX", 0), y = Peek.decimal(scene, "destinationY", Double.NaN), z = Peek.decimal(scene, "destinationZ", 0);
          List<Vec3d> route = new ArrayList<>();
          if (Peek.get(scene, "routePoints") instanceof double[] points) {
            int count = Math.min(Peek.integer(scene, "routePointCount", 0), points.length / 3);
            for (int i = 0; i < count; i++) route.add(new Vec3d(points[i * 3], points[i * 3 + 1], points[i * 3 + 2]));
          }
          pilot = new Beacon(new Vec3d(x, ground(world, x, y, z), z), route, Kind.ELYTRA_PILOT.color, Kind.ELYTRA_PILOT.color2, 170, 1);
        }
      }
    }

    bot = on(Kind.ELYTRA_FINDER);
    if (bot != null) {
      any = true;
      Vec3d target = null;
      for (String name : new String[] {"landingSpot", "cityTargetVec", "nearestShipBlockCenter", "fallbackTargetPos"})
        if (target == null && Peek.get(bot, name) instanceof Vec3d vec) target = vec;
      if (target != null)
        finder = new Beacon(new Vec3d(target.x, ground(world, target.x, target.y, target.z), target.z), List.of(),
            Kind.ELYTRA_FINDER.color, Kind.ELYTRA_FINDER.color2, 90, 0.75);
      if (Peek.get(bot, "knownStructurePositions") instanceof Collection<?> known) {
        List<Vec3d> list = new ArrayList<>();
        for (Object o : known) if (o instanceof Vec3d vec) list.add(vec);
        list.sort(Comparator.comparingDouble(v -> v.squaredDistanceTo(camX, camY, camZ)));
        structures = list.subList(0, Math.min(48, list.size()));
      }
    }

    bot = on(Kind.VILLAGER_TRADE);
    if (bot != null) {
      any = true;
      villagers = villagers(bot);
    }

    bot = on(Kind.SPAWNER_PROTECT);
    if (bot != null) {
      any = true;
      MinecraftClient client = MinecraftClient.getInstance();
      BlockPos target = Peek.get(bot, "targetSpawnerPos") instanceof BlockPos pos ? pos
          : Peek.get(bot, "breakingPos") instanceof BlockPos pos2 ? pos2 : null;
      spawner = new Guard(client.player.getEntityPos(), Peek.setting(bot, "detectRange", 0), target, target != null);
    }
    if (!any) return null;
    return new Scene(miner, builder, pilot, finder, structures, villagers, spawner);
  }

  private static Object on(Kind kind) {
    Object bot = BotSuite.instance(kind);
    return bot != null && BotSuite.enabled(bot) ? bot : null;
  }

  private static Builder builder(ClientWorld world, Object bot) {
    Box bounds = null;
    List<Vec3d> pending = new ArrayList<>();
    if (Peek.call(Peek.get(bot, "blockStateHelper"), "getItems") instanceof Collection<?> items && !items.isEmpty()) {
      double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
      List<BlockPos> near = new ArrayList<>();
      int seen = 0;
      for (Object item : items) {
        if (!(item instanceof BlockPos pos) || seen++ > 20000) continue;
        minX = Math.min(minX, pos.getX());
        minY = Math.min(minY, pos.getY());
        minZ = Math.min(minZ, pos.getZ());
        maxX = Math.max(maxX, pos.getX() + 1);
        maxY = Math.max(maxY, pos.getY() + 1);
        maxZ = Math.max(maxZ, pos.getZ() + 1);
        if (pos.getSquaredDistance(camX, camY, camZ) < 48 * 48) near.add(pos);
      }
      if (minX <= maxX) bounds = new Box(minX, minY, minZ, maxX, maxY, maxZ);
      near.sort(Comparator.comparingDouble(p -> p.getSquaredDistance(camX, camY, camZ)));
      for (int i = 0; i < Math.min(70, near.size()); i++) pending.add(Vec3d.ofCenter(near.get(i)));
    }
    if (bounds != null) frameDrawn = System.nanoTime();
    List<BlockPos> chests = new ArrayList<>();
    if (Peek.settingOn(bot, "showRestockContainers", true)) {
      Object entries = Peek.call(Peek.get(bot, "restockSources"), "getEntriesSnapshot");
      Object positions = entries == null ? null : Peek.call(bot, "getPositionsForDimension", entries, world.getRegistryKey().getValue().toString());
      if (positions instanceof Collection<?> set) {
        double reach = Peek.setting(bot, "restockRenderDistance", 64);
        for (Object o : set) if (o instanceof BlockPos pos && pos.getSquaredDistance(camX, camY, camZ) < reach * reach) chests.add(pos);
        BotSuite.worldDrawn(Kind.BUILDER);
      }
    } else {
      BotSuite.worldDrawn(Kind.BUILDER);
    }
    return new Builder(bounds, pending, chests);
  }

  private static List<Halo> villagers(Object bot) {
    if (!Peek.settingOn(bot, "villagerEsp", true)) {
      BotSuite.worldDrawn(Kind.VILLAGER_TRADE);
      return List.of();
    }
    Object all = Peek.call(Peek.get(bot, "villagerEntityHelper"), "getAllVillagers");
    if (!(all instanceof Collection<?> tracked)) return List.of();
    Object targets = Peek.call(bot, "getRunnableTargets");
    List<Halo> list = new ArrayList<>();
    for (Object villager : tracked) {
      if (!(Peek.call(bot, "getVillagerBox", villager) instanceof Box box)) continue;
      if (box.getCenter().squaredDistanceTo(camX, camY, camZ) > 96 * 96) continue;
      Object rule = Peek.call(bot, "findMatchingTarget", villager, targets);
      int color = Peek.call(bot, "getVillagerBoxColor", villager, rule, Boolean.FALSE) instanceof Integer c ? c : Kind.VILLAGER_TRADE.color;
      list.add(new Halo(box, color & 0xFFFFFF));
    }
    BotSuite.worldDrawn(Kind.VILLAGER_TRADE);
    return list;
  }

  private static double ground(ClientWorld world, double x, double y, double z) {
    if (!Double.isNaN(y) && y > world.getBottomY() + 1) return y;
    int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(x), MathHelper.floor(z));
    if (top > world.getBottomY()) return top;
    MinecraftClient client = MinecraftClient.getInstance();
    return client.player == null ? 64 : client.player.getY();
  }

  // ---- the Builder's hologram colours ------------------------------------------------------------

  private static final int CORRECT = 0x5EF2C6, MISSING = 0x7AA8FF, WRONG_BLOCK = 0xFF5A7A, WRONG_STATE = 0xFFB347, EXTRA = 0xC28BFF;

  static Object restyleBuild(Object settings) {
    if (settings == null || !settings.getClass().isRecord()) return settings;
    try {
      RecordComponent[] parts = settings.getClass().getRecordComponents();
      Object[] values = new Object[parts.length];
      Class<?>[] types = new Class<?>[parts.length];
      boolean frame = frameDrawn != 0 && System.nanoTime() - frameDrawn < 1_500_000_000L;
      for (int i = 0; i < parts.length; i++) {
        RecordComponent part = parts[i];
        part.getAccessor().setAccessible(true);
        Object value = part.getAccessor().invoke(settings);
        types[i] = part.getType();
        values[i] = switch (part.getName()) {
          case "correctColor" -> recolor(value, CORRECT);
          case "missingColor" -> recolor(value, MISSING);
          case "wrongBlockColor" -> recolor(value, WRONG_BLOCK);
          case "wrongStateColor" -> recolor(value, WRONG_STATE);
          case "extraColor" -> recolor(value, EXTRA);
          // KOTH draws its own frame around the build while it can see it.
          case "showBox", "showOrigin" -> frame ? Boolean.FALSE : value;
          default -> value;
        };
      }
      Constructor<?> make = settings.getClass().getDeclaredConstructor(types);
      make.setAccessible(true);
      return make.newInstance(values);
    } catch (ReflectiveOperationException | RuntimeException error) {
      return settings;
    }
  }

  private static Object recolor(Object value, int rgb) {
    if (!(value instanceof Integer old)) return value;
    int alpha = old >>> 24;
    return (alpha == 0 ? 0xFF000000 : old & 0xFF000000) | rgb;
  }

  // ---- drawing -----------------------------------------------------------------------------------

  private static void draw(Scene s, float t, boolean glow) {
    if (s.miner() != null) miner(s.miner(), t, glow);
    if (s.builder() != null) builder(s.builder(), t, glow);
    if (s.pilot() != null) beacon(s.pilot(), t, glow, true);
    if (s.finder() != null) beacon(s.finder(), t, glow, false);
    int i = 0;
    for (Vec3d at : s.structures()) crystal(at.x, at.y + 3, at.z, 1.1, Kind.ELYTRA_FINDER.color, Kind.ELYTRA_FINDER.color2, t + i++ * 0.7F, glow);
    for (Halo halo : s.villagers()) halo(halo, t, glow);
    if (s.spawner() != null) guard(s.spawner(), t, glow);
  }

  // Area Miner -------------------------------------------------------------------------------------

  private static void miner(Miner m, float t, boolean glow) {
    Kind k = Kind.AREA_MINER;
    int c1 = k.color, c2 = k.color2;
    double x0 = m.minX(), y0 = m.minY(), z0 = m.minZ(), x1 = m.maxX() + 1, y1 = m.maxY() + 1, z1 = m.maxZ() + 1;
    if (m.area()) {
      if (glow) {
        // Energy field on the walls: bright at the floor, fading up.
        fieldWalls(x0, y0, z0, x1, y1, z1, argb(c1, 0.10F), argb(c2, 0.0F));
        for (double[] c : corners(x0, z0, x1, z1)) {
          softBeam(c[0], y0, c[1], (y1 - y0) + 3, 0.7F, argb(c1, 0.55F), argb(c2, 0.55F), 10);
          disc(c[0], y0 + 0.02, c[1], 0.9, argb(c1, 0.5F), argb(c1, 0), 16);
        }
      } else {
        boxEdges(x0, y0, z0, x1, y1, z1, argb(c1, 0.85F), argb(c2, 0.85F), 2.2F);
        for (double[] c : corners(x0, z0, x1, z1)) cornerBracket(c[0], y1, c[1], x0, z0, x1, z1, argb(0xFFFFFF, 0.7F));
      }
      if (m.layer() >= m.minY() && m.layer() <= m.maxY()) {
        double ly = m.layer() + 1.02;
        float pulse = 0.65F + 0.35F * MathHelper.sin(t * 3);
        if (glow) {
          plane(x0, ly, z0, x1, z1, argb(c1, 0.07F * pulse));
          wallBand(x0, z0, x1, z1, ly - 0.5, 1.2, argb(c1, 0.35F * pulse));
          // Scan line sweeping across the layer and back.
          double sweep = x0 + (x1 - x0) * (0.5 - 0.5 * Math.cos(t * 1.1));
          scanStrip(sweep, ly, z0, z1, 1.6, argb(mix(c1, 0xFFFFFF, 0.35F), 0.55F));
        } else {
          rect(x0, ly, z0, x1, z1, argb(mix(c1, 0xFFFFFF, 0.4F), 0.95F), 2.6F);
          double sweep = x0 + (x1 - x0) * (0.5 - 0.5 * Math.cos(t * 1.1));
          line(sweep, ly, z0, sweep, ly, z1, argb(0xFFFFFF, 0.85F), argb(0xFFFFFF, 0.85F), 2.4F);
        }
      }
    }
    trail(m.path(), c1, c2, t, glow, DIG);
  }

  /** How a trail looks: its width, how close to the camera it starts to fade, and its light pulses. */
  private record Trail(double width, double near, double pulseGap, double pulseSpeed, boolean arrows) {}

  private static final Trail ROUTE = new Trail(0.85, 12, 28, 16, true);
  private static final Trail DIG = new Trail(0.42, 2.5, 7, 5, false);

  /**
   * A route drawn as one continuous, smoothed strip of light: a soft aura, a body and a bright core, all turned to the
   * camera with shared edges (no seams between pieces). Pulses of light run along it, arrows float towards the end, the
   * part already behind you dims, and it fades out close to the camera so it never covers your view.
   */
  private static void trail(List<Vec3d> raw, int c1, int c2, float t, boolean glow, Trail style) {
    int n = raw.size();
    if (n < 2) return;
    double[] at = new double[n];
    for (int i = 1; i < n; i++) at[i] = at[i - 1] + raw.get(i).distanceTo(raw.get(i - 1));
    double total = at[n - 1];
    if (total < 0.5) return;
    // Where along the route the camera is.
    double here = 0, best = Double.MAX_VALUE;
    for (int i = 1; i < n; i++) {
      Vec3d a = raw.get(i - 1), b = raw.get(i);
      double len = at[i] - at[i - 1];
      double q = len < 1.0E-6 ? 0
          : MathHelper.clamp(((camX - a.x) * (b.x - a.x) + (camY - a.y) * (b.y - a.y) + (camZ - a.z) * (b.z - a.z)) / (len * len), 0, 1);
      double d2 = sq(a.x + (b.x - a.x) * q - camX) + sq(a.y + (b.y - a.y) * q - camY) + sq(a.z + (b.z - a.z) * q - camZ);
      if (d2 < best) {
        best = d2;
        here = at[i - 1] + len * q;
      }
    }
    double from = Math.max(0, here - 160), to = Math.min(total, here + 640);
    double step = Math.max(style.width() * 1.6, (to - from) / 520);
    int count = (int) Math.ceil((to - from) / step) + 1;
    if (count < 2) return;
    double[] px = new double[count], py = new double[count], pz = new double[count], pd = new double[count];
    int seg = 1;
    for (int k = 0; k < count; k++) {
      double d = Math.min(to, from + k * step);
      while (seg < n - 1 && at[seg] < d) seg++;
      double q = MathHelper.clamp((d - at[seg - 1]) / Math.max(1.0E-6, at[seg] - at[seg - 1]), 0, 1);
      Vec3d p0 = raw.get(Math.max(0, seg - 2)), p1 = raw.get(seg - 1), p2 = raw.get(seg), p3 = raw.get(Math.min(n - 1, seg + 1));
      px[k] = spline(p0.x, p1.x, p2.x, p3.x, q);
      py[k] = spline(p0.y, p1.y, p2.y, p3.y, q);
      pz[k] = spline(p0.z, p1.z, p2.z, p3.z, q);
      pd[k] = d;
    }
    // Per point: camera-facing side, width, colour, strength and pulse.
    double[] sx = new double[count], sy = new double[count], sz = new double[count], w = new double[count];
    float[] alpha = new float[count], pulse = new float[count];
    int[] col = new int[count];
    double sigma = Math.max(step * 1.2, style.pulseGap() * 0.07);
    double lx = 0, ly = 0, lz = 0;
    for (int k = 0; k < count; k++) {
      int k0 = Math.max(0, k - 1), k1 = Math.min(count - 1, k + 1);
      double tx = px[k1] - px[k0], ty = py[k1] - py[k0], tz = pz[k1] - pz[k0];
      double tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
      if (tl < 1.0E-6) {
        tx = 1;
        tl = 1;
      }
      tx /= tl;
      ty /= tl;
      tz /= tl;
      double vx = px[k] - camX, vy = py[k] - camY, vz = pz[k] - camZ;
      double dc = Math.sqrt(vx * vx + vy * vy + vz * vz);
      double cx = ty * vz - tz * vy, cy = tz * vx - tx * vz, cz = tx * vy - ty * vx;
      double cl = Math.sqrt(cx * cx + cy * cy + cz * cz);
      if (cl < 1.0E-3 * Math.max(1, dc)) {
        // Looking straight down the route: any side works, keep it steady.
        cx = ty * upZ - tz * upY;
        cy = tz * upX - tx * upZ;
        cz = tx * upY - ty * upX;
        cl = Math.max(1.0E-6, Math.sqrt(cx * cx + cy * cy + cz * cz));
      }
      cx /= cl;
      cy /= cl;
      cz /= cl;
      if (k > 0 && cx * lx + cy * ly + cz * lz < 0) {
        cx = -cx;
        cy = -cy;
        cz = -cz;
      }
      sx[k] = lx = cx;
      sy[k] = ly = cy;
      sz[k] = lz = cz;
      w[k] = style.width() * Math.min(7, 1 + dc / 45);
      double d = pd[k];
      float near = smooth((float) ((dc - style.near() * 0.35) / style.near()));
      float far = 1 - smooth((float) ((dc - 380) / 260));
      float behind = d >= here ? 1 : (float) ((1 - 0.65 * smooth((float) ((here - d) / 12))) * (1 - smooth((float) ((here - d) / 160))));
      float ends = smooth((float) (d / 3)) * smooth((float) ((total - d) / 2));
      alpha[k] = near * far * behind * ends;
      double off = (d - t * style.pulseSpeed()) / style.pulseGap();
      double dd = (off - Math.floor(off) - 0.5) * style.pulseGap();
      pulse[k] = (float) Math.exp(-dd * dd / (2 * sigma * sigma));
      col[k] = mix(c1, c2, (float) (d / total));
    }
    if (glow) {
      int[] layer = new int[count];
      for (int k = 0; k < count; k++) layer[k] = argb(col[k], (0.09F + 0.2F * pulse[k]) * alpha[k]);
      strip(px, py, pz, sx, sy, sz, w, 2.8, layer, count);
      for (int k = 0; k < count; k++) layer[k] = argb(col[k], (0.34F + 0.42F * pulse[k]) * alpha[k]);
      strip(px, py, pz, sx, sy, sz, w, 1.0, layer, count);
      for (int k = 0; k < count; k++) layer[k] = argb(mix(col[k], 0xFFFFFF, 0.5F + 0.35F * pulse[k]), (0.7F + 0.3F * pulse[k]) * alpha[k]);
      strip(px, py, pz, sx, sy, sz, w, 0.26, layer, count);
    } else {
      for (int k = 1; k < count; k++) {
        if (alpha[k - 1] <= 0.01F && alpha[k] <= 0.01F) continue;
        int a = argb(mix(col[k - 1], 0xFFFFFF, 0.3F), (0.45F + 0.5F * pulse[k - 1]) * alpha[k - 1]);
        int b = argb(mix(col[k], 0xFFFFFF, 0.3F), (0.45F + 0.5F * pulse[k]) * alpha[k]);
        line(px[k - 1], py[k - 1], pz[k - 1], px[k], py[k], pz[k], a, b, 1.6F + 1.4F * Math.max(pulse[k - 1], pulse[k]));
      }
    }
    if (style.arrows()) {
      // Arrows floating towards the destination.
      double gap = style.pulseGap() * 1.1, offset = (t * style.pulseSpeed() * 0.45) % gap;
      for (double d = Math.floor((here + 10 - offset) / gap + 1) * gap + offset; d < Math.min(total - 8, here + 340); d += gap) {
        int k = (int) Math.round((d - from) / step);
        if (k < 1 || k >= count - 1 || alpha[k] <= 0.02F) continue;
        double tx = px[k + 1] - px[k - 1], ty = py[k + 1] - py[k - 1], tz = pz[k + 1] - pz[k - 1];
        double tl = Math.max(1.0E-6, Math.sqrt(tx * tx + ty * ty + tz * tz));
        double sc = w[k] * 1.25;
        tx = tx / tl * sc;
        ty = ty / tl * sc;
        tz = tz / tl * sc;
        double hx = px[k] + tx * 0.7, hy = py[k] + ty * 0.7, hz = pz[k] + tz * 0.7;
        double ax = px[k] - tx * 0.5, ay = py[k] - ty * 0.5, az = pz[k] - tz * 0.5;
        double ox = sx[k] * sc * 0.95, oy = sy[k] * sc * 0.95, oz = sz[k] * sc * 0.95;
        int c = mix(col[k], 0xFFFFFF, 0.45F);
        if (glow) {
          ribbon(ax - ox, ay - oy, az - oz, hx, hy, hz, sc * 0.32, argb(c, 0.75F * alpha[k]));
          ribbon(ax + ox, ay + oy, az + oz, hx, hy, hz, sc * 0.32, argb(c, 0.75F * alpha[k]));
        } else {
          line(ax - ox, ay - oy, az - oz, hx, hy, hz, argb(c, 0.95F * alpha[k]), argb(0xFFFFFF, alpha[k]), 2F);
          line(ax + ox, ay + oy, az + oz, hx, hy, hz, argb(c, 0.95F * alpha[k]), argb(0xFFFFFF, alpha[k]), 2F);
        }
      }
    } else if (to >= total - 0.01) {
      Vec3d end = raw.get(n - 1);
      float wave = frac(t * 0.8F);
      if (glow) band(end.x, end.y - 0.45, end.z, 0.4 + wave * 1.6, 0.35, argb(c2, 0.6F * (1 - wave)), 24);
      else circle(end.x, end.y - 0.45, end.z, 0.8, 24, argb(c2, 0.9F), 2, 0, 1);
    }
  }

  /** One camera-facing strip through the points, bright down the middle and clear at the edges. */
  private static void strip(double[] px, double[] py, double[] pz, double[] sx, double[] sy, double[] sz, double[] w, double scale,
                            int[] color, int count) {
    for (int k = 1; k < count; k++) {
      int a = color[k - 1], b = color[k];
      if ((a >>> 24) == 0 && (b >>> 24) == 0) continue;
      double h0 = w[k - 1] * scale / 2, h1 = w[k] * scale / 2;
      double x0 = px[k - 1], y0 = py[k - 1], z0 = pz[k - 1], x1 = px[k], y1 = py[k], z1 = pz[k];
      double ox0 = sx[k - 1] * h0, oy0 = sy[k - 1] * h0, oz0 = sz[k - 1] * h0, ox1 = sx[k] * h1, oy1 = sy[k] * h1, oz1 = sz[k] * h1;
      int ca = a & 0xFFFFFF, cb = b & 0xFFFFFF;
      quad(x0 - ox0, y0 - oy0, z0 - oz0, x0, y0, z0, x1, y1, z1, x1 - ox1, y1 - oy1, z1 - oz1, ca, a, b, cb);
      quad(x0, y0, z0, x0 + ox0, y0 + oy0, z0 + oz0, x1 + ox1, y1 + oy1, z1 + oz1, x1, y1, z1, a, ca, cb, b);
    }
  }

  /** Catmull-Rom: a smooth curve through the route's points. */
  private static double spline(double p0, double p1, double p2, double p3, double q) {
    double q2 = q * q, q3 = q2 * q;
    return 0.5 * (2 * p1 + (p2 - p0) * q + (2 * p0 - 5 * p1 + 4 * p2 - p3) * q2 + (3 * p1 - p0 - 3 * p2 + p3) * q3);
  }

  // Builder ----------------------------------------------------------------------------------------

  private static void builder(Builder b, float t, boolean glow) {
    Kind k = Kind.BUILDER;
    int c1 = k.color, c2 = k.color2;
    Box box = b.bounds();
    if (box != null) {
      double x0 = box.minX, y0 = box.minY, z0 = box.minZ, x1 = box.maxX, y1 = box.maxY, z1 = box.maxZ;
      double rise = y0 + (y1 - y0 + 1) * frac(t * 0.22F) - 0.5;
      if (glow) {
        plane(x0, y0 + 0.02, z0, x1, z1, argb(c1, 0.05F));
        fieldWalls(x0, y0, z0, x1, y1, z1, argb(c2, 0.06F), argb(c1, 0.0F));
        if (rise > y0 && rise < y1) {
          plane(x0, rise, z0, x1, z1, argb(c1, 0.09F));
          wallBand(x0, z0, x1, z1, rise, 0.9, argb(mix(c1, 0xFFFFFF, 0.3F), 0.4F));
        }
        for (double[] c : corners(x0, z0, x1, z1)) softBeam(c[0], y0, c[1], (y1 - y0) + 2, 0.5F, argb(c1, 0.45F), argb(c2, 0.45F), 8);
      } else {
        boxEdges(x0, y0, z0, x1, y1, z1, argb(c1, 0.8F), argb(c2, 0.8F), 2F);
        floorGrid(x0, y0 + 0.03, z0, x1, z1, argb(c1, 0.22F));
        for (double[] c : corners(x0, z0, x1, z1)) {
          cornerBracket(c[0], y0 + 0.03, c[1], x0, z0, x1, z1, argb(0xFFFFFF, 0.8F));
          cornerBracket(c[0], y1, c[1], x0, z0, x1, z1, argb(0xFFFFFF, 0.6F));
        }
        if (rise > y0 && rise < y1) rect(x0, rise, z0, x1, z1, argb(mix(c1, 0xFFFFFF, 0.4F), 0.9F), 2.2F);
      }
    }
    // Blocks still to place, twinkling.
    int i = 0;
    for (Vec3d p : b.pending()) {
      float tw = 0.5F + 0.5F * MathHelper.sin(t * 3.2F + hash(i++ * 7.31F) * TAU);
      if (glow) billboardDisc(p.x, p.y, p.z, 0.32 + 0.12 * tw, argb(mix(c1, 0xFFFFFF, 0.5F), 0.55F * tw), argb(c1, 0), 10);
    }
    // Restock chests: an outlined block with a crystal floating over it.
    i = 0;
    for (BlockPos pos : b.chests()) {
      double x = pos.getX(), y = pos.getY(), z = pos.getZ();
      if (glow) disc(x + 0.5, y + 0.02, z + 0.5, 1.1, argb(c2, 0.35F), argb(c2, 0), 18);
      else boxEdges(x, y, z, x + 1, y + 1, z + 1, argb(c2, 0.9F), argb(c1, 0.9F), 2F);
      crystal(x + 0.5, y + 1.9 + 0.15 * MathHelper.sin(t * 2 + i), z + 0.5, 0.35, c2, c1, t + i++, glow);
    }
  }

  // Elytra Pilot / Finder ------------------------------------------------------------------------------

  private static void beacon(Beacon b, float t, boolean glow, boolean pilot) {
    Vec3d at = b.at();
    int c1 = b.c1(), c2 = b.c2();
    double dist = Math.sqrt(sq(at.x - camX) + sq(at.z - camZ));
    // Grows a little with distance so it stays visible, but never into a wall of light.
    double s = b.scale() * MathHelper.clamp(dist / 90, 1, 6);
    double h = b.height() * MathHelper.clamp(dist / 260, 1, 3);
    double x = at.x, y = at.y + 0.05, z = at.z;
    int light1 = mix(c1, 0xFFFFFF, 0.55F), light2 = mix(c2, 0xFFFFFF, 0.55F);
    float breathe = 0.85F + 0.15F * MathHelper.sin(t * 2.2F);
    if (!b.route().isEmpty()) trail(b.route(), c1, c2, t, glow, ROUTE);
    if (glow) {
      // The beam: a faint wide aura, the body and a thin white-hot core.
      softBeam(x, y, z, h, (float) (2.8 * s), argb(c1, 0.15F * breathe), argb(c2, 0.15F), 28);
      softBeam(x, y, z, h * 0.85, (float) (0.95 * s), argb(c1, 0.5F), argb(c2, 0.45F), 28);
      softBeam(x, y, z, h * 0.7, (float) (0.24 * s), argb(light1, 0.95F), argb(light2, 0.85F), 24);
      // Energy rising up the beam.
      for (int i = 0; i < 4; i++) {
        float q = frac(t * 0.3F + i / 4F);
        float a = MathHelper.sin(q * (float) Math.PI);
        beamPulse(x, y + q * h * 0.7, z, 7 * s, 0.75 * s, argb(light1, 0.65F * a));
      }
      // Landing pad: a soft pool of light, a bright ring and a slowly turning hexagon.
      disc(x, y, z, 3.6 * s, argb(c1, 0.24F * breathe), argb(c2, 0), 48);
      band(x, y + 0.01, z, 2.3 * s, 0.22 * s, argb(light1, 0.75F), 64);
      hexBand(x, y + 0.01, z, 3.4 * s, 0.26 * s, t * 0.2F, argb(c2, 0.5F));
      for (int i = 0; i < 2; i++) {
        float wave = frac(t * 0.3F + i / 2F);
        band(x, y + 0.02, z, (2.4 + wave * 8) * s, 0.5 * s, argb(mix(c1, c2, wave), 0.42F * (1 - wave) * (1 - wave)), 72);
      }
      // A ring climbing the beam.
      float q = frac(t * 0.22F);
      band(x, y + q * h * 0.45, z, (1.1 + 0.5 * q) * s, 0.2 * s, argb(mix(light1, c2, q), 0.6F * (1 - q)), 48);
      // A few sparks spiralling up.
      for (int i = 0; i < 8; i++) {
        float m = frac(t * 0.1F + i / 8F);
        float ang = t * 1.2F + i * 2.39996F;
        double r = (0.9 + 0.5 * MathHelper.sin(t * 0.7F + i)) * s;
        billboardDisc(x + Math.cos(ang) * r, y + m * h * 0.5, z + Math.sin(ang) * r, 0.18 * s,
            argb(mix(mix(c1, c2, m), 0xFFFFFF, 0.5F), 0.85F * MathHelper.sin(m * (float) Math.PI)), argb(c1, 0), 10);
      }
    } else {
      circle(x, y + 0.03, z, 2.3 * s, 64, argb(light1, 0.95F), 2.4F, 0, 1);
      hexLine(x, y + 0.03, z, 3.4 * s, t * 0.2F, argb(c2, 0.8F), 1.8F);
      for (int i = 0; i < 3; i++) {
        float a1 = -t * 0.45F + i * TAU / 3;
        arc(x, y + 0.04, z, 4.4 * s, a1, a1 + 1.1F, 16, argb(c1, 0.85F), 2F);
      }
      line(x, y, z, x, y + h * 0.6, z, argb(light1, 0.9F), argb(c2, 0), 2F);
    }
    if (pilot) crystal(x, y + 2.4 * s + 0.25 * MathHelper.sin(t * 2), z, 0.7 * s, c1, c2, t, glow);
  }

  /** A short soft glow standing in the beam, bright in its middle. */
  private static void beamPulse(double x, double y, double z, double length, double width, int color) {
    if ((color >>> 24) == 0) return;
    double dx = x - camX, dz = z - camZ;
    double len = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
    double sx = -dz / len * width / 2, sz = dx / len * width / 2;
    int clear = color & 0xFFFFFF;
    double ym = y + length / 2, y2 = y + length;
    quad(x - sx, y, z - sz, x, y, z, x, ym, z, x - sx, ym, z - sz, clear, clear, color, clear);
    quad(x, y, z, x + sx, y, z + sz, x + sx, ym, z + sz, x, ym, z, clear, clear, clear, color);
    quad(x - sx, ym, z - sz, x, ym, z, x, y2, z, x - sx, y2, z - sz, clear, color, clear, clear);
    quad(x, ym, z, x + sx, ym, z + sz, x + sx, y2, z + sz, x, y2, z, color, clear, clear, clear);
  }

  // Villager Trade -------------------------------------------------------------------------------------

  private static void halo(Halo v, float t, boolean glow) {
    Box b = v.box();
    int c = v.color();
    double x = (b.minX + b.maxX) / 2, z = (b.minZ + b.maxZ) / 2, foot = b.minY + 0.03, head = b.maxY + 0.35 + 0.08 * MathHelper.sin(t * 2.3F + (float) x);
    double r = Math.max(0.45, (b.maxX - b.minX) * 0.75);
    if (glow) {
      disc(x, foot, z, r * 1.5, argb(c, 0.35F), argb(c, 0), 20);
      softBeam(x, b.minY, z, b.maxY - b.minY + 0.6, (float) (r * 2.2), argb(c, 0.16F), argb(mix(c, 0xFFFFFF, 0.3F), 0.16F), 6);
      band(x, head, z, r * 0.8, 0.22, argb(mix(c, 0xFFFFFF, 0.3F), 0.85F), 28);
    } else {
      circle(x, foot, z, r * 1.25, 32, argb(c, 0.9F), 2F, 0, 1);
      for (int i = 0; i < 3; i++) {
        float a1 = t * 1.2F + i * TAU / 3;
        arc(x, foot, z, r * 1.55, a1, a1 + 0.9F, 6, argb(mix(c, 0xFFFFFF, 0.4F), 0.8F), 1.8F);
      }
      circle(x, head, z, r * 0.8, 28, argb(mix(c, 0xFFFFFF, 0.45F), 0.95F), 2.2F, 0, 1);
    }
  }

  // Spawner Protect ---------------------------------------------------------------------------------------

  private static void guard(Guard g, float t, boolean glow) {
    Kind k = Kind.SPAWNER_PROTECT;
    int c1 = k.color, c2 = k.color2;
    Vec3d p = g.center();
    double y = p.y + 0.05;
    if (g.range() > 0.5) {
      double r = g.range();
      if (glow) {
        band(p.x, y, p.z, r, 0.8, argb(c2, 0.35F), 96);
        float wave = frac(t * 0.4F);
        band(p.x, y, p.z, r * wave, 0.5, argb(c1, 0.25F * (1 - wave)), 72);
      } else {
        for (int i = 0; i < 24; i++) {
          float a1 = t * 0.3F + i * TAU / 24;
          arc(p.x, y, p.z, r, a1, a1 + TAU / 48, 3, argb(mix(c2, c1, i % 2), 0.85F), 2F);
        }
      }
    }
    BlockPos target = g.target();
    if (target != null) {
      double x = target.getX(), ty = target.getY(), z = target.getZ();
      float pulse = 0.6F + 0.4F * MathHelper.sin(t * 7);
      if (glow) {
        cubeGlow(x, ty, z, argb(c1, 0.2F * pulse));
        softBeam(x + 0.5, ty + 1, z + 0.5, 10, 0.9F, argb(c1, 0.6F), argb(c2, 0.6F), 10);
        float wave = frac(t * 1.2F);
        band(x + 0.5, ty + 0.02, z + 0.5, 0.6 + wave * 2.2, 0.4, argb(c1, 0.6F * (1 - wave)), 32);
      } else {
        boxEdges(x - 0.02, ty - 0.02, z - 0.02, x + 1.02, ty + 1.02, z + 1.02, argb(mix(c1, 0xFFFFFF, 0.3F), 0.95F), argb(c2, 0.95F), 2.6F);
        for (int i = 0; i < 2; i++) {
          float a1 = t * (i == 0 ? 2.2F : -1.6F);
          arc(x + 0.5, ty + 0.5, z + 0.5, 1.05 + i * 0.3, a1, a1 + TAU * 0.6F, 16, argb(i == 0 ? c1 : c2, 0.85F), 2F);
        }
      }
    }
  }

  // ---- shapes ----------------------------------------------------------------------------------------

  /** A floating octahedron: soft faces in the glow pass, lit edges in the line pass. */
  private static void crystal(double cx, double cy, double cz, double size, int c1, int c2, float t, boolean glow) {
    double spin = t * 1.3;
    double[][] pts = new double[6][];
    for (int k = 0; k < 4; k++) {
      double ang = spin + k * Math.PI / 2;
      pts[k] = new double[] {cx + Math.cos(ang) * size * 0.7, cy, cz + Math.sin(ang) * size * 0.7};
    }
    pts[4] = new double[] {cx, cy + size * 1.3, cz};
    pts[5] = new double[] {cx, cy - size * 1.3, cz};
    if (glow) {
      billboardDisc(cx, cy, cz, size * 2.2, argb(c1, 0.3F), argb(c1, 0), 16);
      int f = argb(c1, 0.2F), f2 = argb(c2, 0.2F);
      for (int k = 0; k < 4; k++) {
        double[] a = pts[k], b = pts[(k + 1) % 4];
        quad(pts[4][0], pts[4][1], pts[4][2], pts[4][0], pts[4][1], pts[4][2], b[0], b[1], b[2], a[0], a[1], a[2], f, f, f2, f2);
        quad(pts[5][0], pts[5][1], pts[5][2], pts[5][0], pts[5][1], pts[5][2], b[0], b[1], b[2], a[0], a[1], a[2], f2, f2, f, f);
      }
    } else {
      int e = argb(mix(c1, 0xFFFFFF, 0.5F), 0.95F), e2 = argb(c2, 0.8F);
      for (int k = 0; k < 4; k++) {
        double[] a = pts[k], b = pts[(k + 1) % 4];
        line(a[0], a[1], a[2], b[0], b[1], b[2], e2, e2, 1.6F);
        line(pts[4][0], pts[4][1], pts[4][2], a[0], a[1], a[2], e, e2, 1.8F);
        line(pts[5][0], pts[5][1], pts[5][2], a[0], a[1], a[2], e, e2, 1.8F);
      }
    }
  }

  private static double[][] corners(double x0, double z0, double x1, double z1) {
    return new double[][] {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
  }

  /** Short L-shaped bright bracket on a box corner, pointing along both edges. */
  private static void cornerBracket(double x, double y, double z, double x0, double z0, double x1, double z1, int color) {
    double len = Math.min(1.6, Math.min(x1 - x0, z1 - z0) * 0.25);
    double dx = x == x0 ? len : -len, dz = z == z0 ? len : -len;
    line(x, y, z, x + dx, y, z, color, color, 3.2F);
    line(x, y, z, x, y, z + dz, color, color, 3.2F);
  }

  private static void boxEdges(double x0, double y0, double z0, double x1, double y1, double z1, int bottom, int top, float width) {
    double[][] c = corners(x0, z0, x1, z1);
    for (int k = 0; k < 4; k++) {
      double[] a = c[k], b = c[(k + 1) % 4];
      line(a[0], y0, a[1], b[0], y0, b[1], bottom, bottom, width);
      line(a[0], y1, a[1], b[0], y1, b[1], top, top, width);
      line(a[0], y0, a[1], a[0], y1, a[1], bottom, top, width);
    }
  }

  private static void rect(double x0, double y, double z0, double x1, double z1, int color, float width) {
    line(x0, y, z0, x1, y, z0, color, color, width);
    line(x1, y, z0, x1, y, z1, color, color, width);
    line(x1, y, z1, x0, y, z1, color, color, width);
    line(x0, y, z1, x0, y, z0, color, color, width);
  }

  private static void floorGrid(double x0, double y, double z0, double x1, double z1, int color) {
    double step = Math.max(1, Math.ceil(Math.max(x1 - x0, z1 - z0) / 48));
    for (double x = x0 + step; x < x1; x += step) line(x, y, z0, x, y, z1, color, color, 1F);
    for (double z = z0 + step; z < z1; z += step) line(x0, y, z, x1, y, z, color, color, 1F);
  }

  private static void plane(double x0, double y, double z0, double x1, double z1, int color) {
    quad(x0, y, z0, x1, y, z0, x1, y, z1, x0, y, z1, color, color, color, color);
  }

  /** Light on the four walls, from {@code bottom} at the floor to {@code top} at the ceiling. */
  private static void fieldWalls(double x0, double y0, double z0, double x1, double y1, double z1, int bottom, int top) {
    double[][] c = corners(x0, z0, x1, z1);
    for (int k = 0; k < 4; k++) {
      double[] a = c[k], b = c[(k + 1) % 4];
      quad(a[0], y0, a[1], b[0], y0, b[1], b[0], y1, b[1], a[0], y1, a[1], bottom, bottom, top, top);
    }
  }

  /** A soft band of light wrapped around the four walls at height {@code y}. */
  private static void wallBand(double x0, double z0, double x1, double z1, double y, double height, int color) {
    int clear = color & 0xFFFFFF;
    double lo = y - height / 2, hi = y + height / 2;
    double[][] c = corners(x0, z0, x1, z1);
    for (int k = 0; k < 4; k++) {
      double[] a = c[k], b = c[(k + 1) % 4];
      quad(a[0], lo, a[1], b[0], lo, b[1], b[0], y, b[1], a[0], y, a[1], clear, clear, color, color);
      quad(a[0], y, a[1], b[0], y, b[1], b[0], hi, b[1], a[0], hi, a[1], color, color, clear, clear);
    }
  }

  /** A soft strip of light across the layer (along Z) at {@code x}. */
  private static void scanStrip(double x, double y, double z0, double z1, double width, int color) {
    int clear = color & 0xFFFFFF;
    quad(x - width / 2, y, z0, x, y, z0, x, y, z1, x - width / 2, y, z1, clear, color, color, clear);
    quad(x, y, z0, x + width / 2, y, z0, x + width / 2, y, z1, x, y, z1, color, clear, clear, color);
  }

  private static void cubeGlow(double x, double y, double z, int color) {
    double x1 = x + 1, y1 = y + 1, z1 = z + 1;
    quad(x, y, z, x1, y, z, x1, y1, z, x, y1, z, color, color, color, color);
    quad(x, y, z1, x1, y, z1, x1, y1, z1, x, y1, z1, color, color, color, color);
    quad(x, y, z, x, y, z1, x, y1, z1, x, y1, z, color, color, color, color);
    quad(x1, y, z, x1, y, z1, x1, y1, z1, x1, y1, z, color, color, color, color);
    quad(x, y1, z, x1, y1, z, x1, y1, z1, x, y1, z1, color, color, color, color);
  }

  private static void hexBand(double x, double y, double z, double r, double width, float rot, int color) {
    double in = Math.max(0, r - width / 2), out = r + width / 2;
    int clear = color & 0xFFFFFF;
    for (int i = 0; i < 6; i++) {
      double a1 = rot + i * TAU / 6, a2 = rot + (i + 1) * TAU / 6;
      double c1 = Math.cos(a1), s1 = Math.sin(a1), c2 = Math.cos(a2), s2 = Math.sin(a2);
      quad(x + c1 * in, y, z + s1 * in, x + c2 * in, y, z + s2 * in, x + c2 * r, y, z + s2 * r, x + c1 * r, y, z + s1 * r, clear, clear, color, color);
      quad(x + c1 * r, y, z + s1 * r, x + c2 * r, y, z + s2 * r, x + c2 * out, y, z + s2 * out, x + c1 * out, y, z + s1 * out, color, color, clear, clear);
    }
  }

  private static void hexLine(double x, double y, double z, double r, float rot, int color, float width) {
    for (int i = 0; i < 6; i++) {
      double a1 = rot + i * TAU / 6, a2 = rot + (i + 1) * TAU / 6;
      line(x + Math.cos(a1) * r, y, z + Math.sin(a1) * r, x + Math.cos(a2) * r, y, z + Math.sin(a2) * r, color, color, width);
    }
  }

  // ---- primitives (camera-relative vertices) --------------------------------------------------------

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

  private static void disc(double x, double y, double z, double r, int center, int edge, int seg) {
    for (int i = 0; i < seg; i++) {
      double a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
      quad(x, y, z, x, y, z, x + Math.cos(a2) * r, y, z + Math.sin(a2) * r, x + Math.cos(a1) * r, y, z + Math.sin(a1) * r,
          center, center, edge, edge);
    }
  }

  private static void band(double x, double y, double z, double r, double width, int color, int seg) {
    if ((color >>> 24) == 0 || r <= 0) return;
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

  /** Vertical soft strip turned to the camera, from {@code foot} colour to {@code top} colour, fading upwards. */
  private static void softBeam(double x, double y, double z, double height, float width, int foot, int top, int steps) {
    double dx = x - camX, dz = z - camZ;
    double len = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
    double sx = -dz / len * width / 2, sz = dx / len * width / 2;
    int footAlpha = foot >>> 24;
    for (int i = 0; i < steps; i++) {
      float q1 = i / (float) steps, q2 = (i + 1) / (float) steps;
      double y1 = y + height * q1, y2 = y + height * q2;
      int col1 = mix(foot, top, q1), col2 = mix(foot, top, q2);
      int c1 = withAlpha(col1, Math.round(footAlpha * fall(q1))), c2 = withAlpha(col2, Math.round(footAlpha * fall(q2)));
      int e1 = col1 & 0xFFFFFF, e2 = col2 & 0xFFFFFF;
      quad(x - sx, y1, z - sz, x, y1, z, x, y2, z, x - sx, y2, z - sz, e1, c1, c2, e2);
      quad(x, y1, z, x + sx, y1, z + sz, x + sx, y2, z + sz, x, y2, z, c1, e1, e2, c2);
    }
  }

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

  // ---- helpers ------------------------------------------------------------------------------------

  private static float fall(float q) {
    float foot = q < 0.06F ? 1.0F : 1.0F - (q - 0.06F) / 0.94F;
    return foot * foot;
  }

  private static float smooth(float v) {
    v = MathHelper.clamp(v, 0, 1);
    return v * v * (3 - 2 * v);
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

  /** Mixes two colours, alpha included. */
  private static int mix(int a, int b, float t) {
    t = MathHelper.clamp(t, 0, 1);
    int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
    int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
    return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8
        | Math.round(ab + (bb - ab) * t);
  }
}
