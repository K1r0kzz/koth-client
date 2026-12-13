package dev.koth.donut.finder;

import dev.koth.combat.PortModule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Anti ESP Bypass: storage under Y 0 from what the server already sent. Block Entity lists the block entities of the
 * loaded chunks (exact spots); Palette checks which 16-block sections list a shulker or ender chest in their palette
 * (a column of light marks the section). Nothing is sent.
 */
public final class AntiEspBypass extends PortModule {
  public static final String NAME = "Anti ESP Bypass";

  private static final Set<Block> BAIT =
      Set.of(Blocks.VAULT, Blocks.SUSPICIOUS_SAND, Blocks.SUSPICIOUS_GRAVEL, Blocks.SCULK_SENSOR, Blocks.CALIBRATED_SCULK_SENSOR);
  private static final List<Block> SHULKERS = List.of(
      Blocks.SHULKER_BOX, Blocks.WHITE_SHULKER_BOX, Blocks.ORANGE_SHULKER_BOX, Blocks.MAGENTA_SHULKER_BOX,
      Blocks.LIGHT_BLUE_SHULKER_BOX, Blocks.YELLOW_SHULKER_BOX, Blocks.LIME_SHULKER_BOX, Blocks.PINK_SHULKER_BOX,
      Blocks.GRAY_SHULKER_BOX, Blocks.LIGHT_GRAY_SHULKER_BOX, Blocks.CYAN_SHULKER_BOX, Blocks.PURPLE_SHULKER_BOX,
      Blocks.BLUE_SHULKER_BOX, Blocks.BROWN_SHULKER_BOX, Blocks.GREEN_SHULKER_BOX, Blocks.RED_SHULKER_BOX, Blocks.BLACK_SHULKER_BOX);

  private final AtomicBoolean scanning = new AtomicBoolean();
  private ExecutorService worker;
  private volatile List<BlockSighting> marks = List.of();
  private final GemLayer gems = new GemLayer(4096);
  private final Map<Long, Block> kinds = new HashMap<>();
  private int timer;
  private net.minecraft.world.World scanWorld;
  private boolean paletteShown;
  private List<BlockSighting> lastMarks;
  private Set<Long> shown = Set.of();

  public AntiEspBypass() {
    super(NAME);
  }

  private boolean palette() {
    return is("Method", "Palette");
  }

  @Override
  public void onEnable() {
    marks = List.of();
    timer = 0;
    scanning.set(false);
    worker = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "koth-anti-esp-bypass-scan");
      thread.setDaemon(true);
      return thread;
    });
  }

  @Override
  public void onDisable() {
    if (worker != null) worker.shutdownNow();
    worker = null;
    marks = List.of();
    gems.reset();
    kinds.clear();
    lastMarks = null;
    shown = Set.of();
  }

  @Override
  public void onJoin() {
    marks = List.of();
    gems.reset();
  }

  @Override
  public void onTick() {
    if (!inGame() || worker == null || worker.isShutdown()) return;
    if (mc.world != scanWorld) {
      // New world or dimension: the old finds are not here.
      scanWorld = mc.world;
      marks = List.of();
      timer = 20;
    }
    if (++timer < 20) return;
    timer = 0;
    if (!scanning.compareAndSet(false, true)) return;
    List<WorldChunk> chunks = new ArrayList<>();
    int view = mc.options.getViewDistance().getValue();
    ChunkPos center = mc.player.getChunkPos();
    for (int x = center.x - view; x <= center.x + view; x++) {
      for (int z = center.z - view; z <= center.z + view; z++) {
        if (mc.world.isChunkLoaded(x, z)) chunks.add(mc.world.getChunk(x, z));
      }
    }
    boolean byPalette = palette();
    List<Block> blocks = new ArrayList<>();
    if (bool("Shulkers")) blocks.addAll(SHULKERS);
    if (bool("Ender Chests")) blocks.add(Blocks.ENDER_CHEST);
    try {
      worker.submit(() -> {
        try {
          marks = byPalette ? readPalettes(chunks, blocks) : readBlockEntities(chunks);
        } catch (Throwable ignored) {
        } finally {
          scanning.set(false);
        }
      });
    } catch (RuntimeException rejected) {
      scanning.set(false);
    }
  }

  private static List<BlockSighting> readBlockEntities(List<WorldChunk> chunks) {
    List<BlockSighting> out = new ArrayList<>();
    for (WorldChunk chunk : chunks) {
      for (BlockEntity entity : chunk.getBlockEntities().values()) {
        BlockPos pos = entity.getPos();
        if (pos.getY() >= 0) continue;
        Block block = chunk.getBlockState(pos).getBlock();
        if (!BAIT.contains(block)) out.add(new BlockSighting(pos.getX(), pos.getY(), pos.getZ(), block));
      }
    }
    return List.copyOf(out);
  }

  private static List<BlockSighting> readPalettes(List<WorldChunk> chunks, List<Block> blocks) {
    if (blocks.isEmpty()) return List.of();
    List<BlockSighting> out = new ArrayList<>();
    int[][] rings = rings(blocks.size());
    for (WorldChunk chunk : chunks) {
      ChunkSection[] sections = chunk.getSectionArray();
      int bottom = chunk.getBottomSectionCoord();
      ChunkPos pos = chunk.getPos();
      for (int i = 0; i < sections.length; i++) {
        ChunkSection section = sections[i];
        if (section == null) continue;
        int baseY = bottom + i << 4;
        if (baseY >= 0) continue;
        int n = 0;
        for (Block block : blocks) {
          if (!section.getBlockStateContainer().hasAny(state -> state.isOf(block))) continue;
          if (n >= rings.length) break;
          int[] spot = rings[n++];
          out.add(new BlockSighting(pos.getStartX() + 8 + spot[0] * 2, baseY + 8, pos.getStartZ() + 8 + spot[1] * 2, block));
        }
      }
    }
    return List.copyOf(out);
  }

  /** Spots around the section centre, nearest first, so several kinds in one section do not overlap. */
  private static int[][] rings(int count) {
    List<int[]> out = new ArrayList<>();
    for (int r = 0; out.size() < count; r++) {
      for (int sum = r; sum <= r * 2; sum++) {
        for (int x = -r; x <= r; x++) {
          for (int z = -r; z <= r; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) == r && Math.abs(x) + Math.abs(z) == sum) out.add(new int[] {x, z});
          }
        }
      }
    }
    return out.toArray(new int[0][]);
  }

  void prepare() {
    boolean byPalette = inGame() && palette();
    if (byPalette != paletteShown) {
      gems.reset();
      paletteShown = byPalette;
    }
    List<BlockSighting> now = inGame() ? marks : List.of();
    if (now != lastMarks) {
      lastMarks = now;
      Set<Long> found = new HashSet<>();
      kinds.clear();
      for (BlockSighting mark : now) {
        long key = BlockPos.asLong(mark.x(), mark.y(), mark.z());
        found.add(key);
        kinds.put(key, mark.block());
      }
      shown = found;
    }
    gems.update(shown);
  }

  void draw(boolean glow) {
    int c1 = color("Color") & 0xFFFFFF, c2 = color("Second Color") & 0xFFFFFF;
    int ender = color("Ender Chest Color") & 0xFFFFFF;
    boolean tracer = bool("Tracers");
    double top = mc.world == null ? 320 : mc.world.getTopYInclusive() + 1;
    for (GemLayer.Shown s : gems.all()) {
      Block block = kinds.get(s.key);
      int a = block == Blocks.ENDER_CHEST ? ender : c1;
      if (paletteShown) {
        FinderRenderer.column(glow, s.x + 0.5, s.y, s.z + 0.5, Math.min(top, s.y + 96), a, c2, s.fade, s.age, s.seed, tracer);
      } else {
        FinderRenderer.gem(glow, s.x + 0.06, s.y + 0.06, s.z + 0.06, s.x + 0.94, s.y + 0.94, s.z + 0.94, a, c2, s.fade, s.age, s.seed, tracer);
      }
    }
  }
}
