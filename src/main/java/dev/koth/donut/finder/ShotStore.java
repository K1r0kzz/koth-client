package dev.koth.donut.finder;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.ChunkPos;

/**
 * Player Bypass's fingerprints: per chunk, the raw block-state ids of sections 6 to 23 (Y -16 to 127), and which chunks
 * have one worth comparing. A chunk that comes back empty three times in a row is not fingerprinted again.
 */
public final class ShotStore {
  /** First and last section kept (inclusive). */
  static final int FIRST_SECTION = 6, LAST_SECTION = 23;
  private static final int AIR = Block.getRawIdFromState(Blocks.AIR.getDefaultState());
  private static final int EMPTY_LIMIT = 3;

  private final Map<Long, int[][]> shots = new ConcurrentHashMap<>();
  private final Set<Long> covered = ConcurrentHashMap.newKeySet();
  private final Map<Long, Integer> empty = new ConcurrentHashMap<>();
  private final AtomicInteger revision = new AtomicInteger();

  /**
   * Stores a chunk's fingerprint. Returns 1 when it has blocks (save it), -1 when a chunk that had blocks is now empty
   * (delete it from the file), 0 when nothing changed for the file.
   */
  public int put(int cx, int cz, int[][] shot) {
    long key = ChunkPos.toLong(cx, cz);
    boolean had = covered.contains(key);
    shots.put(key, shot);
    if (hasSections(shot)) {
      if (covered.add(key)) revision.incrementAndGet();
      empty.remove(key);
      return 1;
    }
    if (covered.remove(key)) revision.incrementAndGet();
    empty.merge(key, 1, Integer::sum);
    return had ? -1 : 0;
  }

  private static boolean hasSections(int[][] shot) {
    for (int i = FIRST_SECTION; i <= LAST_SECTION && i < shot.length; i++) if (shot[i] != null) return true;
    return false;
  }

  /** Only air in the kept sections. */
  private static boolean blank(int[][] shot) {
    for (int i = FIRST_SECTION; i <= LAST_SECTION && i < shot.length; i++) {
      int[] cells = shot[i];
      if (cells == null) continue;
      for (int id : cells) if (id != AIR) return false;
    }
    return true;
  }

  public void drop(long key) {
    boolean changed = shots.remove(key) != null;
    changed |= covered.remove(key);
    changed |= empty.remove(key) != null;
    if (changed) revision.incrementAndGet();
  }

  public Set<Long> covered() {
    return covered;
  }

  public int revision() {
    return revision.get();
  }

  /** From the file: keeps what is already in memory. */
  void loadShot(long key, int[][] shot) {
    if (shots.putIfAbsent(key, shot) == null && !blank(shot) && covered.add(key)) revision.incrementAndGet();
  }

  void removeShot(long key) {
    boolean changed = shots.remove(key) != null;
    changed |= covered.remove(key);
    if (changed) revision.incrementAndGet();
  }

  public boolean exhausted(long key) {
    return empty.getOrDefault(key, 0) >= EMPTY_LIMIT;
  }

  /**
   * True when the chunk changed since its fingerprint in a way that only happens while it ticks. A section missing on
   * one side counts as air.
   */
  public boolean ticked(int cx, int cz, int[][] now) {
    int[][] before = shots.get(ChunkPos.toLong(cx, cz));
    if (before == null || blank(before)) return false;
    for (int i = FIRST_SECTION; i <= LAST_SECTION; i++) {
      int[] old = i < before.length ? before[i] : null;
      int[] fresh = i < now.length ? now[i] : null;
      if (old == null && fresh == null) continue;
      if (old != null && fresh != null) {
        if (Arrays.equals(old, fresh)) continue;
        for (int c = 0; c < old.length; c++) if (old[c] != fresh[c] && PlayerBypass.isTickMark(old[c], fresh[c])) return true;
      } else {
        int length = old != null ? old.length : fresh.length;
        for (int c = 0; c < length; c++) {
          int from = old != null ? old[c] : AIR, to = fresh != null ? fresh[c] : AIR;
          if (from != to && PlayerBypass.isTickMark(from, to)) return true;
        }
      }
    }
    return false;
  }

  public boolean holds(long key) {
    return covered.contains(key);
  }

  public void wipe() {
    shots.clear();
    covered.clear();
    empty.clear();
    revision.incrementAndGet();
  }

  Set<Map.Entry<Long, int[][]>> shotEntries() {
    return shots.entrySet();
  }
}
