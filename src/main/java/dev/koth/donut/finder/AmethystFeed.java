package dev.koth.donut.finder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongConsumer;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * The amethyst bypass for the Sus Chunk finders. {@link #probe} runs it on one chunk, with or without the Amethyst
 * Bypass module; when the module is on its finds are kept here per chunk (at most {@link #PER_CHUNK} spots each, the
 * same cap the Sus Chunk score uses for one geode) and every chunk whose finds change is reported to the listeners.
 */
public final class AmethystFeed {
  public static final int PER_CHUNK = 16;
  private static final Direction[] FACES = Direction.values();

  private static final List<LongConsumer> LISTENERS = new CopyOnWriteArrayList<>();
  private static volatile Map<Long, List<BlockPos>> byChunk = Map.of();
  private static Set<Long> last = Set.of();

  private AmethystFeed() {}

  /** Called with a packed ChunkPos whenever that chunk's finds change. */
  public static void listen(LongConsumer listener) {
    LISTENERS.add(listener);
  }

  /** Amethyst Bypass's finds in chunk (cx, cz); empty when there are none or it is off. */
  public static List<BlockPos> get(int cx, int cz) {
    List<BlockPos> list = byChunk.get(ChunkPos.toLong(cx, cz));
    return list == null ? List.of() : list;
  }

  /**
   * The bypass on one chunk, whether or not the Amethyst Bypass module is on: its finds there if it has any, otherwise
   * both of its ways run right here (the light pattern of budding amethyst, then the palette spot). Empty when the bypass
   * sees nothing in the chunk. At most {@link #PER_CHUNK} spots. The Sus Chunk scanner only asks for chunks its normal
   * light scan already flagged, so the bypass backs that scan up and never flags a chunk by itself.
   */
  public static List<BlockPos> probe(ClientWorld world, WorldChunk chunk) {
    ChunkPos pos = chunk.getPos();
    List<BlockPos> fed = get(pos.x, pos.z);
    if (!fed.isEmpty()) return fed;
    Set<Long> found = new LinkedHashSet<>();
    for (BlockPos spot : AmethystScanner.scanPositions(world, chunk)) {
      if (spot.getX() >> 4 == pos.x && spot.getZ() >> 4 == pos.z) found.add(spot.asLong());
    }
    BlockPos spot = paletteSpot(chunk);
    if (spot != null) found.add(spot.asLong());
    if (found.isEmpty()) return List.of();
    List<Long> keys = new ArrayList<>(found);
    keys.sort((a, b) -> Long.compare(mixed(a), mixed(b)));
    List<BlockPos> out = new ArrayList<>(Math.min(PER_CHUNK, keys.size()));
    for (int i = 0; i < keys.size() && i < PER_CHUNK; i++) out.add(BlockPos.fromLong(keys.get(i)));
    return out;
  }

  /**
   * The palette way on one chunk: the first section whose palette lists an amethyst bud, the air there touching an
   * amethyst block (a fixed pick), or the section centre when the blocks themselves are hidden. Null when no bud.
   */
  static BlockPos paletteSpot(WorldChunk chunk) {
    ChunkSection[] sections = chunk.getSectionArray();
    int bottom = chunk.getBottomSectionCoord();
    ChunkPos pos = chunk.getPos();
    BlockPos.Mutable near = new BlockPos.Mutable();
    for (int i = 0; i < sections.length; i++) {
      ChunkSection section = sections[i];
      if (section == null || section.isEmpty() || !section.hasAny(GeodeFinder::isBud)) continue;
      int baseY = bottom + i << 4;
      int bestHash = Integer.MAX_VALUE;
      BlockPos best = null;
      for (int y = 0; y < 16; y++) {
        for (int z = 0; z < 16; z++) {
          for (int x = 0; x < 16; x++) {
            if (!section.getBlockState(x, y, z).isAir()) continue;
            boolean touches = false;
            for (Direction face : FACES) {
              int nx = x + face.getOffsetX(), ny = y + face.getOffsetY(), nz = z + face.getOffsetZ();
              if (nx < 0 || nx > 15 || nz < 0 || nz > 15) continue;
              BlockState state = ny >= 0 && ny <= 15
                  ? section.getBlockState(nx, ny, nz)
                  : chunk.getBlockState(near.set(pos.getStartX() + nx, baseY + ny, pos.getStartZ() + nz));
              if (GeodeFinder.isGeode(state)) {
                touches = true;
                break;
              }
            }
            if (!touches) continue;
            int wx = pos.getStartX() + x, wy = baseY + y, wz = pos.getStartZ() + z;
            int hash = GeodeFinder.scatter(wx, wy, wz);
            if (hash < bestHash) {
              bestHash = hash;
              best = new BlockPos(wx, wy, wz);
            }
          }
        }
      }
      return best != null ? best : new BlockPos(pos.getStartX() + 8, baseY + 8, pos.getStartZ() + 8);
    }
    return null;
  }

  /** Main thread: the new finds (packed BlockPos). Does nothing when they did not change. */
  static void publish(Set<Long> finds) {
    if (finds.equals(last)) return;
    last = Set.copyOf(finds);
    Map<Long, List<Long>> grouped = new HashMap<>();
    for (long key : finds) {
      long chunk = ChunkPos.toLong(BlockPos.unpackLongX(key) >> 4, BlockPos.unpackLongZ(key) >> 4);
      grouped.computeIfAbsent(chunk, k -> new ArrayList<>()).add(key);
    }
    Map<Long, List<BlockPos>> next = new HashMap<>();
    for (Map.Entry<Long, List<Long>> entry : grouped.entrySet()) {
      List<Long> keys = entry.getValue();
      // A fixed pick, so the same finds always give the same spots.
      keys.sort((a, b) -> Long.compare(mixed(a), mixed(b)));
      List<BlockPos> spots = new ArrayList<>(Math.min(PER_CHUNK, keys.size()));
      for (int i = 0; i < keys.size() && i < PER_CHUNK; i++) spots.add(BlockPos.fromLong(keys.get(i)));
      next.put(entry.getKey(), List.copyOf(spots));
    }
    Map<Long, List<BlockPos>> before = byChunk;
    byChunk = Map.copyOf(next);
    Set<Long> changed = new HashSet<>();
    for (Map.Entry<Long, List<BlockPos>> entry : next.entrySet()) {
      if (!Objects.equals(before.get(entry.getKey()), entry.getValue())) changed.add(entry.getKey());
    }
    for (Long key : before.keySet()) if (!next.containsKey(key)) changed.add(key);
    notify(changed);
  }

  static void clear() {
    publish(Set.of());
  }

  private static void notify(Collection<Long> chunks) {
    for (long chunk : chunks) {
      for (LongConsumer listener : LISTENERS) {
        try {
          listener.accept(chunk);
        } catch (RuntimeException ignored) {
        }
      }
    }
  }

  private static long mixed(long key) {
    long h = key * 0x9E3779B97F4A7C15L;
    return h ^ h >>> 31;
  }
}
