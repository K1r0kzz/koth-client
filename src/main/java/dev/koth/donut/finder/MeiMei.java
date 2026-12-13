package dev.koth.donut.finder;

import dev.koth.combat.PortModule;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider.Immediate;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.LightData;
import net.minecraft.network.packet.s2c.play.LightUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.UnloadChunkS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.chunk.light.ChunkLightingView;

/**
 * Mei Mei: a few light checks in one, from what the server already sends. A chunk is marked when the server sends it
 * with a section of sky light that is completely dark between Y -64 and 47 (persistent; high suspicion when the block
 * layer at Y -63 holds something that is not natural deepslate, ore, cave or geode), or when the server's light for a
 * chunk with such an unusual bottom differs from the light this client worked out itself (for 30 seconds). It only
 * looks while you are at Y 40 or above, and starts 10 seconds after you join. Finds are rare. Nothing is sent.
 */
public final class MeiMei extends PortModule {
  public static final String NAME = "Mei Mei";

  private static final Identifier PICTURE = Identifier.of("kothclient", "textures/finder/mei_mei.png");
  /** Width / height of the picture. */
  private static final double PICTURE_ASPECT = 384.0 / 512.0;
  private static final double PLATE_Y = 63.0;
  private static final double MIN_PLAYER_Y = 40.0;
  private static final long TTL_TICKS = 600L;
  private static final long WARMUP_MS = 10_000L;
  private static final long HIGH_NOTICE_MS = 180_000L;
  private static final long LOW_NOTICE_MS = 300_000L;
  private static final int ZERO_SKY_FIRST_SECTION = -4;
  private static final int ZERO_SKY_LAST_SECTION = 2;
  private static final int PROBE_Y = -63;
  private static final int MAX_SHOWN = 32;
  private static final Map<Block, Boolean> NATURAL = new ConcurrentHashMap<>();

  /** Light of one chunk: a 64-bit hash per light array (block arrays first, then sky), as the server or client last had it. */
  private static final class Light {
    final int bottom, sections;
    final long[] hash;
    final BitSet has = new BitSet();
    final BitSet zero = new BitSet();

    Light(int bottom, int sections) {
      this.bottom = bottom;
      this.sections = sections;
      this.hash = new long[(sections + 2) * 2];
    }
  }

  private static final class Mark {
    final int cx, cz;
    double angle;
    boolean high, transientMark;
    long expiryTick;

    Mark(int cx, int cz) {
      this.cx = cx;
      this.cz = cz;
    }
  }

  /** A mark as drawn: fades in and out on its own. */
  private static final class Shown {
    final int cx, cz;
    final float seed;
    double angle;
    boolean high, live;
    float fade, age;

    Shown(int cx, int cz) {
      this.cx = cx;
      this.cz = cz;
      this.seed = FinderRenderer.seed(ChunkPos.toLong(cx, cz));
    }
  }

  private final Map<Long, Light> lights = new HashMap<>();
  private final Map<Long, Boolean> unusual = new HashMap<>();
  private final Map<Long, Mark> marks = new HashMap<>();
  private final Map<Long, Shown> shown = new HashMap<>();
  private final LinkedHashSet<ChunkPos> dirty = new LinkedHashSet<>();
  private final ArrayDeque<ChunkPos> sweep = new ArrayDeque<>();
  private ClientWorld world;
  private volatile int worldBottom, worldSections;
  private long tick, startMs;
  private int sweepX = Integer.MIN_VALUE, sweepZ, sweepRange;
  private long lastHighNotice = Long.MIN_VALUE / 2, lastLowNotice = Long.MIN_VALUE / 2;

  public MeiMei() {
    super(NAME);
  }

  private void reset(ClientWorld next) {
    world = next;
    lights.clear();
    unusual.clear();
    marks.clear();
    synchronized (dirty) {
      dirty.clear();
    }
    sweep.clear();
    sweepX = Integer.MIN_VALUE;
    tick = 0;
    startMs = System.currentTimeMillis();
    worldBottom = next == null ? 0 : next.getBottomSectionCoord();
    worldSections = next == null ? 0 : next.countVerticalSections();
  }

  @Override
  public void onEnable() {
    reset(mc.world);
  }

  @Override
  public void onDisable() {
    reset(null);
    shown.clear();
    plates.reset();
    hotPlates.reset();
    groups = List.of();
  }

  @Override
  public void onJoin() {
    reset(mc.world);
  }

  // ---- server data ---------------------------------------------------------------------------------------

  /** Netty thread: the light the server sent, hashed here and handled on the main thread. */
  void packet(Packet<?> packet) {
    int sections = worldSections, bottom = worldBottom;
    if (sections < 1 || sections > 64) return;
    if (packet instanceof UnloadChunkS2CPacket unload) {
      ChunkPos pos = unload.pos();
      mc.execute(() -> forget(ChunkPos.toLong(pos.x, pos.z)));
      return;
    }
    int cx, cz;
    boolean fromChunkData;
    LightData data;
    if (packet instanceof ChunkDataS2CPacket chunk) {
      cx = chunk.getChunkX();
      cz = chunk.getChunkZ();
      fromChunkData = true;
      data = chunk.getLightData();
    } else if (packet instanceof LightUpdateS2CPacket update) {
      cx = update.getChunkX();
      cz = update.getChunkZ();
      fromChunkData = false;
      data = update.getData();
    } else {
      return;
    }
    Light sent = new Light(bottom, sections);
    read(data.getInitedBlock(), data.getBlockNibbles(), sent, 0);
    read(data.getInitedSky(), data.getSkyNibbles(), sent, sections + 2);
    mc.execute(() -> {
      if (isEnabled() && world == mc.world && world != null) lighting(cx, cz, sent, fromChunkData);
    });
    if (fromChunkData) {
      synchronized (dirty) {
        dirty.add(new ChunkPos(cx, cz));
      }
    }
  }

  private static void read(BitSet inited, List<byte[]> nibbles, Light into, int base) {
    int count = into.sections + 2, n = 0;
    for (int i = inited.nextSetBit(0); i >= 0 && i < count; i = inited.nextSetBit(i + 1)) {
      byte[] array = n < nibbles.size() ? nibbles.get(n) : null;
      n++;
      if (array == null || array.length != 2048) continue;
      into.hash[base + i] = hash(array);
      into.has.set(base + i);
      if (isZero(array)) into.zero.set(base + i);
    }
  }

  /** A chunk arrived or a block changed in it: look at its bottom and its light again soon. */
  void dirty(int cx, int cz) {
    synchronized (dirty) {
      dirty.add(new ChunkPos(cx, cz));
    }
  }

  private void forget(long key) {
    lights.remove(key);
    unusual.remove(key);
    marks.remove(key);
  }

  private void lighting(int cx, int cz, Light sent, boolean fromChunkData) {
    long key = ChunkPos.toLong(cx, cz);
    Light known = lights.get(key);
    if (known != null && (known.bottom != sent.bottom || known.sections != sent.sections)) known = null;
    Light next = known == null ? new Light(sent.bottom, sent.sections) : known;
    boolean changed = false;
    for (int i = sent.has.nextSetBit(0); i >= 0; i = sent.has.nextSetBit(i + 1)) {
      if (!fromChunkData && next.has.get(i) && next.hash[i] != sent.hash[i]) changed = true;
      next.hash[i] = sent.hash[i];
      next.has.set(i);
      next.zero.set(i, sent.zero.get(i));
    }
    lights.put(key, next);
    if (!active(cx, cz)) return;
    if (zeroSky(next) || changed) score(cx, cz, !changed);
  }

  private static boolean zeroSky(Light light) {
    int skyBase = light.sections + 2;
    for (int i = 1; i <= light.sections; i++) {
      int section = light.bottom + i - 1;
      if (section >= ZERO_SKY_FIRST_SECTION && section <= ZERO_SKY_LAST_SECTION && light.zero.get(skyBase + i)) return true;
    }
    return false;
  }

  // ---- this client's own view ----------------------------------------------------------------------------

  private int range() {
    return Math.max(0, Math.min(32, mc.options.getViewDistance().getValue())) + 4;
  }

  private boolean active(int cx, int cz) {
    if (mc.player == null || world == null) return false;
    ChunkPos center = mc.player.getChunkPos();
    int range = range();
    return Math.abs(cx - center.x) <= range && Math.abs(cz - center.z) <= range
        && world.getChunkManager().getWorldChunk(cx, cz, false) != null;
  }

  /** Reads the chunk's bottom layer and the block light this client worked out for it. */
  private void capture(WorldChunk chunk) {
    ChunkPos pos = chunk.getPos();
    long key = pos.toLong();
    unusual.put(key, unusualBottom(chunk));
    int bottom = chunk.getBottomSectionCoord(), sections = chunk.getSectionArray().length;
    Light light = lights.get(key);
    if (light == null || light.bottom != bottom || light.sections != sections) {
      light = new Light(bottom, sections);
      lights.put(key, light);
    }
    ChunkLightingView block = world.getChunkManager().getLightingProvider().get(LightType.BLOCK);
    for (int s = 0; s < sections; s++) {
      ChunkNibbleArray array = block.getLightSection(ChunkSectionPos.from(pos.x, bottom + s, pos.z));
      if (array == null) continue;
      light.hash[1 + s] = hash(array.asByteArray());
      light.has.set(1 + s);
    }
  }

  /** Anything at Y -63 that is not deepslate, tuff, bedrock, ore, cave or geode. */
  private static boolean unusualBottom(WorldChunk chunk) {
    int index = Math.floorDiv(PROBE_Y, 16) - chunk.getBottomSectionCoord();
    ChunkSection[] sections = chunk.getSectionArray();
    if (index < 0 || index >= sections.length) return false;
    ChunkSection section = sections[index];
    if (section == null || section.isEmpty()) return false;
    int y = Math.floorMod(PROBE_Y, 16);
    for (int z = 0; z < 16; z++) {
      for (int x = 0; x < 16; x++) {
        if (!natural(section.getBlockState(x, y, z))) return true;
      }
    }
    return false;
  }

  private static boolean natural(BlockState state) {
    return NATURAL.computeIfAbsent(state.getBlock(), block -> {
      Identifier id = Registries.BLOCK.getId(block);
      if (!id.getNamespace().equals("minecraft")) return false;
      String path = id.getPath();
      return path.startsWith("deepslate") || path.startsWith("amethyst") || path.endsWith("_ore")
          || path.equals("bedrock") || path.equals("lava") || path.equals("tuff") || path.equals("cave_air")
          || path.equals("air") || path.equals("water") || path.equals("calcite") || path.equals("smooth_basalt")
          || path.equals("dripstone_block");
    });
  }

  private void score(int cx, int cz, boolean zeroSkyOnly) {
    if (mc.player == null || mc.player.getY() < MIN_PLAYER_Y || System.currentTimeMillis() - startMs < WARMUP_MS) return;
    long key = ChunkPos.toLong(cx, cz);
    // Only chunks already looked at (as in the original): the light that comes with a chunk as it loads is dark
    // underground almost everywhere, so it only counts once the chunk was read before.
    Boolean odd = unusual.get(key);
    if (odd == null) return;
    boolean high, persistent;
    if (zeroSkyOnly) {
      persistent = true;
      high = odd;
    } else {
      if (!odd) return;
      persistent = false;
      high = false;
    }
    // The picture faces you as you were when it was found (a quarter turn at a time).
    double dx = mc.player.getX() - (cx * 16.0 + 8.0), dz = mc.player.getZ() - (cz * 16.0 + 8.0);
    int quarter = Math.floorMod((int) Math.floor(Math.atan2(dx, dz) / (Math.PI / 2) + 0.5), 4);
    Mark mark = marks.get(key);
    boolean created = mark == null;
    if (created) {
      mark = new Mark(cx, cz);
      marks.put(key, mark);
    }
    boolean upgraded = !created && high && !mark.high;
    mark.angle = quarter * (Math.PI / 2);
    mark.high |= high;
    mark.transientMark = created ? !persistent : mark.transientMark && !persistent;
    mark.expiryTick = tick + TTL_TICKS;
    if ((created || upgraded) && bool("Notify") && noticeAllowed(mark.high)) {
      notice(mark.high ? "Mei Mei: chunk found, high suspicion" : "Mei Mei: chunk found");
    }
  }

  private boolean noticeAllowed(boolean high) {
    long now = System.currentTimeMillis();
    if (high) {
      if (now - lastHighNotice < HIGH_NOTICE_MS) return false;
      lastHighNotice = now;
    } else {
      if (now - lastLowNotice < LOW_NOTICE_MS) return false;
      lastLowNotice = now;
    }
    return true;
  }

  @Override
  public void onTick() {
    if (!inGame()) return;
    if (world != mc.world) reset(mc.world);
    tick++;
    ChunkPos center = mc.player.getChunkPos();
    int range = range();
    marks.values().removeIf(m -> (m.transientMark && m.expiryTick <= tick) || !active(m.cx, m.cz));
    if (tick % 40 == 0) {
      lights.keySet().removeIf(key -> !active(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)));
      unusual.keySet().removeIf(key -> !lights.containsKey(key));
    }
    if (sweep.isEmpty() || sweepX != center.x || sweepZ != center.z || sweepRange != range) {
      sweepX = center.x;
      sweepZ = center.z;
      sweepRange = range;
      sweep.clear();
      for (int r = 0; r <= range; r++) {
        for (int dx = -r; dx <= r; dx++) {
          for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) == r) sweep.addLast(new ChunkPos(center.x + dx, center.z + dz));
          }
        }
      }
    }
    long deadline = System.nanoTime() + 1_000_000L;
    for (int i = 0; i < 64 && System.nanoTime() < deadline; i++) {
      ChunkPos next;
      synchronized (dirty) {
        if (dirty.isEmpty()) next = sweep.pollFirst();
        else {
          Iterator<ChunkPos> it = dirty.iterator();
          next = it.next();
          it.remove();
        }
      }
      if (next == null) break;
      if (Math.abs(next.x - center.x) > range || Math.abs(next.z - center.z) > range) continue;
      WorldChunk chunk = world.getChunkManager().getWorldChunk(next.x, next.z, false);
      if (chunk != null) capture(chunk);
    }
  }

  // ---- drawing -------------------------------------------------------------------------------------------

  /** Finds whose plates touch, drawn as one: one picture in the middle, high when any of them is. */
  private record Group(double x, double z, double angle, boolean high, float fade, float age, float seed) {}

  private final ZoneLayer plates = new ZoneLayer().fixedY(PLATE_Y);
  private final ZoneLayer hotPlates = new ZoneLayer().fixedY(PLATE_Y);
  private List<Group> groups = List.of();

  /** Once per frame: which marks to draw, fading in and out, merged into zones and groups. */
  void prepare() {
    float dt = FinderRenderer.delta();
    for (Shown s : shown.values()) s.live = false;
    if (inGame() && world == mc.world) {
      int view = Math.min(mc.options.getViewDistance().getValue(), 32);
      ChunkPos center = mc.player.getChunkPos();
      List<Mark> near = new ArrayList<>();
      for (Mark m : marks.values()) {
        if (Math.abs(m.cx - center.x) <= view && Math.abs(m.cz - center.z) <= view) near.add(m);
      }
      double px = mc.player.getX(), pz = mc.player.getZ();
      near.sort((a, b) -> Double.compare(distance(a.cx, a.cz, px, pz), distance(b.cx, b.cz, px, pz)));
      for (int i = 0; i < near.size() && i < MAX_SHOWN; i++) {
        Mark m = near.get(i);
        Shown s = shown.computeIfAbsent(ChunkPos.toLong(m.cx, m.cz), k -> new Shown(m.cx, m.cz));
        s.live = true;
        s.angle = m.angle;
        s.high = m.high;
      }
    }
    Iterator<Shown> it = shown.values().iterator();
    while (it.hasNext()) {
      Shown s = it.next();
      s.age += dt;
      s.fade = MathHelper.clamp(s.fade + (s.live ? dt * 1.6F : -dt * 2.2F), 0, 1);
      if (!s.live && s.fade <= 0) it.remove();
    }
    // Each find lights the 3 x 3 chunks around it; touching plates become one zone (high ones in their own colour).
    java.util.Set<Long> hot = new java.util.HashSet<>(), calm = new java.util.HashSet<>();
    for (Shown s : shown.values()) {
      if (!s.live) continue;
      for (int dx = -1; dx <= 1; dx++) {
        for (int dz = -1; dz <= 1; dz++) (s.high ? hot : calm).add(ChunkPos.toLong(s.cx + dx, s.cz + dz));
      }
    }
    calm.removeAll(hot);
    hotPlates.update(hot);
    plates.update(calm);
    groups = group(new ArrayList<>(shown.values()));
  }

  /** Puts together the finds whose plates share an edge (as the zones merge them). */
  private static List<Group> group(List<Shown> all) {
    int n = all.size();
    int[] parent = new int[n];
    for (int i = 0; i < n; i++) parent[i] = i;
    for (int i = 0; i < n; i++) {
      for (int k = i + 1; k < n; k++) {
        int dx = Math.abs(all.get(i).cx - all.get(k).cx), dz = Math.abs(all.get(i).cz - all.get(k).cz);
        if ((dx <= 3 && dz <= 2) || (dx <= 2 && dz <= 3)) parent[root(parent, i)] = root(parent, k);
      }
    }
    Map<Integer, List<Shown>> byRoot = new HashMap<>();
    for (int i = 0; i < n; i++) byRoot.computeIfAbsent(root(parent, i), r -> new ArrayList<>()).add(all.get(i));
    List<Group> out = new ArrayList<>();
    for (List<Shown> members : byRoot.values()) {
      double sx = 0, sz = 0;
      float fade = 0, age = Float.MAX_VALUE;
      boolean high = false;
      for (Shown s : members) {
        sx += s.cx * 16.0 + 8.0;
        sz += s.cz * 16.0 + 8.0;
        fade = Math.max(fade, s.fade);
        age = Math.min(age, s.age);
        high |= s.high;
      }
      double x = sx / members.size(), z = sz / members.size();
      // The picture keeps the way the find nearest the middle faces.
      Shown middle = members.get(0);
      for (Shown s : members) if (distance(s.cx, s.cz, x, z) < distance(middle.cx, middle.cz, x, z)) middle = s;
      out.add(new Group(x, z, middle.angle, high, fade, age, middle.seed));
    }
    return out;
  }

  private static int root(int[] parent, int i) {
    while (parent[i] != i) i = parent[i] = parent[parent[i]];
    return i;
  }

  private static double distance(int cx, int cz, double px, double pz) {
    double dx = cx * 16.0 + 8.0 - px, dz = cz * 16.0 + 8.0 - pz;
    return dx * dx + dz * dz;
  }

  /** The zones, and for each group a soft pool under its picture, its tracer and, when high, a beam. */
  void draw(boolean glow) {
    int c1 = color("Color") & 0xFFFFFF, c2 = color("Second Color") & 0xFFFFFF, hot = color("High Color") & 0xFFFFFF;
    int hotSoft = FinderRenderer.mix(hot, c2, 0.35F);
    plates.draw(glow, c1, c2, false);
    hotPlates.draw(glow, hot, hotSoft, true);
    boolean tracer = bool("Tracers");
    float t = FinderRenderer.time();
    for (Group g : groups) {
      float a = FinderRenderer.ease(g.fade());
      if (a <= 0.01F) continue;
      int main = g.high() ? hot : c1, soft = g.high() ? hotSoft : c2;
      double y = PLATE_Y;
      if (glow) {
        float pulse = 0.8F + 0.2F * MathHelper.sin(t * 2.0F + g.seed() * FinderRenderer.TAU);
        FinderRenderer.disc(g.x(), y + 0.08, g.z(), 26, FinderRenderer.argb(main, 0.22F * a * pulse), FinderRenderer.argb(soft, 0), 48);
      } else if (tracer) {
        FinderRenderer.tracer(g.x(), y + 0.12, g.z(), main, a);
      }
      if (g.high()) FinderRenderer.column(glow, g.x(), y, g.z(), y + 72, hot, c2, g.fade(), g.age(), g.seed(), false);
    }
  }

  /** One picture per group, seen through the ground, a little clearer the farther away you are. */
  void drawPictures(Immediate immediate, MatrixStack matrices, Vec3d camera) {
    if (groups.isEmpty()) return;
    RenderLayer layer = RenderLayers.textSeeThrough(PICTURE);
    VertexConsumer buffer = immediate.getBuffer(layer);
    MatrixStack.Entry entry = matrices.peek();
    float t = FinderRenderer.time();
    double scale = 38.0 / Math.max(PICTURE_ASPECT, 1.0);
    double halfW = PICTURE_ASPECT * scale * 0.5, halfH = scale * 0.5;
    double y = PLATE_Y + 0.14;
    for (Group g : groups) {
      float a = FinderRenderer.ease(g.fade());
      if (a <= 0.01F) continue;
      double x = g.x(), z = g.z();
      double far = Math.hypot(Math.max(0, Math.abs(camera.x - x) - halfW), Math.max(0, Math.abs(camera.z - z) - halfH));
      far = Math.hypot(far, camera.y - y);
      float clear = (float) (0.62 + 0.38 * MathHelper.clamp(far / 11.0, 0, 1));
      // It grows in when found.
      double grow = g.age() < 0.6F ? FinderRenderer.ease(g.age() / 0.6F) : 1;
      float shine = 0.9F + 0.1F * MathHelper.sin(t * 1.6F + g.seed() * FinderRenderer.TAU);
      int tint = FinderRenderer.argb(FinderRenderer.mix(0xFFFFFF, 0xF2F2F2, 1 - shine), clear * a);
      double cos = Math.cos(g.angle()), sin = Math.sin(g.angle());
      double[] px = new double[4], pz = new double[4];
      float[] u = {0, 1, 1, 0}, v = {0, 0, 1, 1};
      for (int i = 0; i < 4; i++) {
        double along = (i == 0 || i == 3 ? -halfW : halfW) * grow, across = (i < 2 ? -halfH : halfH) * grow;
        px[i] = x + cos * along + sin * across;
        pz[i] = z - sin * along + cos * across;
      }
      // Both faces, so it shows from above and from below.
      for (int i = 0; i < 4; i++) picture(buffer, entry, camera, px[i], y, pz[i], tint, u[i], v[i]);
      for (int i = 3; i >= 0; i--) picture(buffer, entry, camera, px[i], y, pz[i], tint, u[i], v[i]);
    }
    immediate.draw(layer);
  }

  private static void picture(VertexConsumer buffer, MatrixStack.Entry entry, Vec3d camera, double x, double y, double z,
                              int color, float u, float v) {
    buffer.vertex(entry, (float) (x - camera.x), (float) (y - camera.y), (float) (z - camera.z))
        .color(color)
        .texture(u, v)
        .light(LightmapTextureManager.MAX_LIGHT_COORDINATE);
  }

  // ---- helpers -------------------------------------------------------------------------------------------

  private static long hash(byte[] array) {
    long h = 0xCBF29CE484222325L;
    for (byte b : array) {
      h ^= b;
      h *= 0x100000001B3L;
    }
    return h;
  }

  private static boolean isZero(byte[] array) {
    for (byte b : array) if (b != 0) return false;
    return true;
  }
}
