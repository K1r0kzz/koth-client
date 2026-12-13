package dev.koth.donut.finder;

import dev.koth.combat.PortModule;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

/**
 * Amethyst Bypass: shows amethyst from the chunk data the server already sent. Bypass reads the block palettes and
 * keeps the geode shells that look real; Light reads the light the budding amethyst gives off. Nothing is sent.
 * While it is on, the Sus Chunk finders get its finds through {@link AmethystFeed}.
 */
public final class AmethystBypass extends PortModule {
  public static final String NAME = "Amethyst Bypass";

  private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
    Thread thread = new Thread(task, "koth-amethyst-scan");
    thread.setDaemon(true);
    thread.setPriority(4);
    return thread;
  });
  private final GeodeFinder palette = new GeodeFinder();
  private final GemLayer gems = new GemLayer(4096);
  private volatile AmethystScanner light;
  private ClientWorld scanWorld;
  private long[] hits = new long[0];
  /** What to show, worked out once per tick (packed BlockPos). */
  private volatile Set<Long> shown = Set.of();
  private String lastMethod = "";

  public AmethystBypass() {
    super(NAME);
  }

  private boolean lightMode() {
    return is("Method", "Light");
  }

  private void clear() {
    AmethystScanner scanner = light;
    if (scanner != null) scanner.close();
    light = null;
    palette.clear();
    hits = new long[0];
    shown = Set.of();
    AmethystFeed.clear();
  }

  private void restart() {
    clear();
    scanWorld = mc.world;
    if (scanWorld != null && mc.player != null && lightMode()) {
      ChunkPos center = mc.player.getChunkPos();
      AmethystScanner scanner = new AmethystScanner(scanWorld, executor, center.x, center.z);
      light = scanner;
      scanner.enqueueFullScan(center.x, center.z);
    }
  }

  /** A chunk arrived or a block changed in it: scan it again. */
  void dirty(int cx, int cz) {
    if (mc.world == null || mc.world != scanWorld) return;
    AmethystScanner scanner = light;
    if (scanner != null) {
      scanner.enqueueChunk(cx, cz);
      scanner.kick();
    }
    palette.requestChunk(mc.world, cx, cz);
  }

  void unloaded(int cx, int cz) {
    if (mc.world == null || mc.world != scanWorld) return;
    AmethystScanner scanner = light;
    if (scanner != null) scanner.unload(cx, cz);
    palette.requestChunk(mc.world, cx, cz);
  }

  @Override
  public void onEnable() {
    lastMethod = inGame() ? mode("Method") : "";
    restart();
  }

  @Override
  public void onDisable() {
    clear();
    gems.reset();
    scanWorld = null;
  }

  @Override
  public void onJoin() {
    restart();
  }

  @Override
  public void onTick() {
    if (!inGame()) return;
    String method = mode("Method");
    if (scanWorld != mc.world || !method.equals(lastMethod)) {
      lastMethod = method;
      restart();
    }
    ChunkPos center = mc.player.getChunkPos();
    if (lightMode()) {
      if (light == null) restart();
      AmethystScanner scanner = light;
      if (scanner != null) scanner.tick(center.x, center.z);
    } else if (palette.advance(mc.world, center.x, center.z, 32)) {
      hits = unique(palette.results());
    }
    shown = collect(center);
    // The Sus Chunk finders see these finds too.
    AmethystFeed.publish(shown);
  }

  private static long[] unique(Map<ChunkPos, long[]> results) {
    LongOpenHashSet set = new LongOpenHashSet();
    for (long[] list : results.values()) for (long key : list) set.add(key);
    return set.toLongArray();
  }

  /** Once per frame: fades the finds in and out. */
  void prepare() {
    gems.update(inGame() && mc.world == scanWorld ? shown : Set.of());
  }

  /** The finds within range of you. */
  private Set<Long> collect(ChunkPos center) {
    Set<Long> found = new HashSet<>();
    AmethystScanner scanner = light;
    if (lightMode()) {
      if (scanner != null) {
        for (Set<BlockPos> set : scanner.foundPositions.values()) {
          for (BlockPos pos : set) {
            if (AmethystScanner.inRange(pos.getX() >> 4, pos.getZ() >> 4, center.x, center.z)) found.add(pos.asLong());
          }
        }
      }
    } else {
      for (long key : hits) {
        int x = BlockPos.unpackLongX(key), z = BlockPos.unpackLongZ(key);
        if (mc.world.isChunkLoaded(x >> 4, z >> 4) && AmethystScanner.inRange(x >> 4, z >> 4, center.x, center.z)) found.add(key);
      }
    }
    return found;
  }

  void draw(boolean glow) {
    int c1 = color("Color") & 0xFFFFFF, c2 = color("Second Color") & 0xFFFFFF;
    boolean tracer = bool("Tracer");
    for (GemLayer.Shown s : gems.all()) {
      FinderRenderer.gem(glow, s.x + 0.22, s.y + 0.22, s.z + 0.22, s.x + 0.78, s.y + 0.78, s.z + 0.78, c1, c2, s.fade, s.age, s.seed, tracer);
    }
  }
}
