package dev.koth.donut.finder;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Amethyst Bypass's Bypass method: reads the block palettes the server sent. In each chunk around you, the first
 * 16-block section whose palette lists an amethyst bud is scanned for air touching an amethyst block; one of those
 * spots (picked by a fixed hash, so it does not jump around) marks the geode, or the section centre when the blocks
 * themselves are hidden. Chunks are worked through a little every tick (about 1 ms), changed chunks first.
 */
public final class GeodeFinder {
  private static final Direction[] FACES = Direction.values();
  private static final int MAX_RADIUS = 32;
  private static final int CELLS = 4096;
  private static final int CELLS_PER_STEP = 64;
  private static final int STEPS_PER_TICK = 128;
  private static final long BUDGET_NANOS = 1_000_000L;
  /** More changed chunks than this at once (a whole view): just rescan everything. */
  private static final int MAX_INCOMING = 4225;
  private static final int RESCAN_TICKS = 20;
  /** Changed chunks are picked before the ring scan, but at most this many in a row while the ring has work. */
  private static final int URGENT_STREAK = 4;

  private final Map<ChunkPos, long[]> found = new HashMap<>();
  private final ArrayDeque<ChunkPos> queue = new ArrayDeque<>();
  private final LinkedHashSet<ChunkPos> urgent = new LinkedHashSet<>();
  /** Chunks reported changed (main thread); guarded by itself. */
  private final LinkedHashSet<ChunkPos> incoming = new LinkedHashSet<>();
  /** Changed chunks are looked at again two ticks later too, once their neighbours have arrived. */
  private final Map<ChunkPos, Integer> settle = new HashMap<>();
  private final LongArrayList pending = new LongArrayList();
  private final BlockPos.Mutable at = new BlockPos.Mutable();
  private final BlockPos.Mutable neighbor = new BlockPos.Mutable();
  private volatile ClientWorld world;
  private volatile boolean rescan;
  private WorldChunk current;
  private int section, cell, cooldown;
  private int centerX, centerZ, radius;
  private int tick, urgentStreak;
  private int bestHash;
  private long bestPosition;
  private boolean hasBest, currentChanged;

  public void clear() {
    synchronized (incoming) {
      world = null;
      incoming.clear();
    }
    current = null;
    found.clear();
    queue.clear();
    urgent.clear();
    settle.clear();
    pending.clear();
    cooldown = 0;
    cell = 0;
    section = 0;
    rescan = false;
    urgentStreak = 0;
    tick = 0;
    currentChanged = false;
  }

  /** Found spots per chunk (packed BlockPos). */
  public Map<ChunkPos, long[]> results() {
    return found;
  }

  /** A chunk (and so its neighbours' edges) changed: look at it again soon. */
  public void requestChunk(ClientWorld world, int cx, int cz) {
    synchronized (incoming) {
      if (world == null || world != this.world) return;
      if (incoming.size() >= MAX_INCOMING) {
        rescan = true;
        return;
      }
      incoming.add(new ChunkPos(cx, cz));
      incoming.add(new ChunkPos(cx - 1, cz));
      incoming.add(new ChunkPos(cx + 1, cz));
      incoming.add(new ChunkPos(cx, cz - 1));
      incoming.add(new ChunkPos(cx, cz + 1));
    }
  }

  /** One tick of work around chunk (cx, cz). Returns true when the results changed. */
  public boolean advance(ClientWorld world, int cx, int cz, int wantedRadius) {
    boolean changed = false;
    if (this.world != world) {
      clear();
      this.world = world;
      changed = true;
    }
    if (world == null) return changed;
    tick++;
    if (cooldown > 0) cooldown--;
    int r = Math.max(0, Math.min(MAX_RADIUS, wantedRadius));
    if (cx != centerX || cz != centerZ || r != radius) {
      queue.clear();
      rescan = true;
    }
    centerX = cx;
    centerZ = cz;
    radius = r;

    changed |= found.keySet().removeIf(pos -> !inView(pos) || !world.isChunkLoaded(pos.x, pos.z));
    if (current != null && (!inView(current.getPos()) || loaded(current.getPos()) != current)) current = null;

    synchronized (incoming) {
      for (ChunkPos pos : incoming) {
        if (!inView(pos)) continue;
        prioritize(pos, true);
        settle.putIfAbsent(pos, tick + 2);
      }
      incoming.clear();
    }
    Iterator<Map.Entry<ChunkPos, Integer>> settling = settle.entrySet().iterator();
    while (settling.hasNext()) {
      Map.Entry<ChunkPos, Integer> entry = settling.next();
      if (!inView(entry.getKey())) {
        settling.remove();
      } else if (entry.getValue() <= tick) {
        prioritize(entry.getKey(), false);
        settling.remove();
      }
    }
    urgent.removeIf(pos -> !inView(pos));

    if (queue.isEmpty() && (rescan || cooldown == 0)) {
      rescan = false;
      cooldown = RESCAN_TICKS;
      for (int ring = 0; ring <= radius; ring++) {
        for (int d = -ring; d <= ring; d++) {
          enqueue(cx + d, cz - ring);
          if (ring != 0) enqueue(cx + d, cz + ring);
        }
        for (int d = -ring + 1; d < ring; d++) {
          enqueue(cx - ring, cz + d);
          enqueue(cx + ring, cz + d);
        }
      }
    }

    long deadline = System.nanoTime() + BUDGET_NANOS;
    int steps = 0;
    while (System.nanoTime() < deadline && ++steps <= STEPS_PER_TICK) {
      if (current == null && !startNext()) break;
      if (current == null) continue;
      ChunkSection[] sections = current.getSectionArray();
      if (section < sections.length) {
        scanSection(sections[section], current.getPos(), (current.getBottomSectionCoord() + section) * 16, sections.length);
        continue;
      }
      // Chunk done. If it changed while being scanned it is already queued again, so keep the old result for now.
      ChunkPos pos = current.getPos();
      if (!currentChanged && !hasQueuedChange(pos)) {
        long[] hits = pending.toLongArray();
        long[] before = hits.length == 0 ? found.remove(pos) : found.put(pos, hits);
        changed |= !Arrays.equals(before == null ? new long[0] : before, hits);
      }
      current = null;
    }
    return changed;
  }

  /** Picks the next chunk to scan. False when there is nothing left this tick. */
  private boolean startNext() {
    ChunkPos next;
    if (!urgent.isEmpty() && (urgentStreak < URGENT_STREAK || queue.isEmpty())) {
      Iterator<ChunkPos> iterator = urgent.iterator();
      next = iterator.next();
      iterator.remove();
      queue.remove(next);
      urgentStreak++;
    } else {
      next = queue.pollFirst();
      urgentStreak = 0;
    }
    if (next == null) return false;
    if (!inView(next)) return true;
    current = loaded(next);
    if (current == null) return true;
    cell = 0;
    section = 0;
    pending.clear();
    currentChanged = false;
    hasBest = false;
    bestHash = Integer.MAX_VALUE;
    return true;
  }

  /** Up to 64 cells of one section; the first section with buds ends the chunk with one spot. */
  private void scanSection(ChunkSection blocks, ChunkPos pos, int baseY, int sectionCount) {
    if (blocks == null) {
      section++;
      cell = 0;
      return;
    }
    if (cell == 0 && !blocks.hasAny(GeodeFinder::isBud)) {
      section++;
      return;
    }
    int end = Math.min(CELLS, cell + CELLS_PER_STEP);
    for (; cell < end; cell++) {
      int x = cell & 15, z = cell >> 4 & 15, y = cell >> 8;
      if (!blocks.getBlockState(x, y, z).isAir()) continue;
      at.set(pos.getStartX() + x, baseY + y, pos.getStartZ() + z);
      if (!touchesGeode(pos)) continue;
      int hash = scatter(at.getX(), at.getY(), at.getZ());
      if (hash < bestHash) {
        bestHash = hash;
        bestPosition = at.asLong();
        hasBest = true;
      }
    }
    if (cell == CELLS) {
      pending.add(hasBest ? bestPosition : BlockPos.asLong(pos.getStartX() + 8, baseY + 8, pos.getStartZ() + 8));
      section = sectionCount;
      cell = 0;
    }
  }

  /** An amethyst block or budding amethyst next to {@link #at}, inside the same chunk. */
  private boolean touchesGeode(ChunkPos pos) {
    for (Direction face : FACES) {
      neighbor.set(at.getX() + face.getOffsetX(), at.getY() + face.getOffsetY(), at.getZ() + face.getOffsetZ());
      if (neighbor.getX() >> 4 != pos.x || neighbor.getZ() >> 4 != pos.z || world.isOutOfHeightLimit(neighbor)) continue;
      if (isGeode(world.getBlockState(neighbor))) return true;
    }
    return false;
  }

  private void enqueue(int cx, int cz) {
    if (world.isChunkLoaded(cx, cz)) queue.addLast(new ChunkPos(cx, cz));
  }

  private void prioritize(ChunkPos pos, boolean changedNow) {
    urgent.add(pos);
    if (changedNow && current != null && current.getPos().equals(pos)) currentChanged = true;
  }

  private boolean hasQueuedChange(ChunkPos pos) {
    synchronized (incoming) {
      return incoming.contains(pos);
    }
  }

  private WorldChunk loaded(ChunkPos pos) {
    return world.getChunkManager().getWorldChunk(pos.x, pos.z, false);
  }

  private boolean inView(ChunkPos pos) {
    return Math.abs((long) pos.x - centerX) <= radius && Math.abs((long) pos.z - centerZ) <= radius;
  }

  static boolean isBud(BlockState state) {
    return state.isOf(Blocks.SMALL_AMETHYST_BUD) || state.isOf(Blocks.MEDIUM_AMETHYST_BUD) || state.isOf(Blocks.LARGE_AMETHYST_BUD);
  }

  static boolean isGeode(BlockState state) {
    return state.isOf(Blocks.AMETHYST_BLOCK) || state.isOf(Blocks.BUDDING_AMETHYST);
  }

  /** A fixed 0..99 hash of a block position. */
  static int scatter(int x, int y, int z) {
    long h = x * -7046029254386353131L ^ y * -4417276706812531889L ^ z * 1609587929392839161L;
    h = (h ^ h >>> 29) * -4658895280553007687L;
    return (int) Math.floorMod(h ^ h >>> 32, 100L);
  }
}
