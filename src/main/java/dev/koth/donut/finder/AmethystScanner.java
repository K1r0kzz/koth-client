package dev.koth.donut.finder;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.slf4j.LoggerFactory;

/**
 * Amethyst Bypass's Light method. For each chunk that shows amethyst, it looks around the middle of the amethyst for
 * dark spots (air or clusters at block light 0) that touch air at exactly light 4 with nothing brighter around: the
 * pattern left by the light of budding amethyst's clusters inside a geode. Chunks are scanned on the given executor,
 * nearest first, within {@link #MAX_DISTANCE} chunks of you, and re-scanned every 3 seconds or when you change chunk.
 */
public final class AmethystScanner {
  public static final int MAX_DISTANCE = 32;
  private static final int MAX_SPOTS = 9000;
  private static final int[][] NEIGHBORS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

  /** Found spots per chunk, read by the renderer. */
  public final Map<ChunkPos, Set<BlockPos>> foundPositions = new ConcurrentHashMap<>();
  private final Set<Long> queuedChunks = ConcurrentHashMap.newKeySet();
  private final LinkedBlockingQueue<long[]> scanQueue = new LinkedBlockingQueue<>();
  private final AtomicBoolean scannerRunning = new AtomicBoolean();
  private final ClientWorld world;
  private final ExecutorService executor;
  private volatile boolean active = true;
  private volatile long viewCenter;
  private int tickCounter;

  public AmethystScanner(ClientWorld world, ExecutorService executor, int cx, int cz) {
    this.world = world;
    this.executor = executor;
    this.viewCenter = ChunkPos.toLong(cx, cz);
  }

  public void close() {
    active = false;
    foundPositions.clear();
    scanQueue.clear();
    queuedChunks.clear();
  }

  public void unload(int cx, int cz) {
    foundPositions.remove(new ChunkPos(cx, cz));
  }

  public static boolean inRange(int cx, int cz, int centerX, int centerZ) {
    return Math.abs((long) cx - centerX) <= MAX_DISTANCE && Math.abs((long) cz - centerZ) <= MAX_DISTANCE;
  }

  private boolean inRange(int cx, int cz) {
    long center = viewCenter;
    return inRange(cx, cz, ChunkPos.getPackedX(center), ChunkPos.getPackedZ(center));
  }

  /** Every tick with your chunk: drops chunks out of range and keeps the queue moving. */
  public void tick(int cx, int cz) {
    long center = ChunkPos.toLong(cx, cz);
    boolean moved = viewCenter != center;
    viewCenter = center;
    for (ChunkPos pos : List.copyOf(foundPositions.keySet())) if (!inRange(pos.x, pos.z)) unload(pos.x, pos.z);
    if (++tickCounter % 60 == 0 || moved) enqueueFullScan(cx, cz);
    else kick();
  }

  public void kick() {
    if (!active || scanQueue.isEmpty() || !scannerRunning.compareAndSet(false, true)) return;
    try {
      executor.submit(this::drain);
    } catch (RejectedExecutionException rejected) {
      scannerRunning.set(false);
    }
  }

  private void drain() {
    try {
      while (active) {
        long[] next = scanQueue.poll();
        if (next == null) break;
        int cx = (int) next[0], cz = (int) next[1];
        queuedChunks.remove(ChunkPos.toLong(cx, cz));
        if (!inRange(cx, cz)) continue;
        WorldChunk chunk = world.getChunkManager().getWorldChunk(cx, cz, false);
        if (chunk != null) scanChunk(chunk);
      }
    } catch (Throwable error) {
      LoggerFactory.getLogger("koth-amethyst-scan").error("Amethyst scan failed", error);
    } finally {
      scannerRunning.set(false);
      kick();
    }
  }

  private void scanChunk(WorldChunk chunk) {
    Set<BlockPos> spots = scanPositions(world, chunk);
    ChunkPos pos = chunk.getPos();
    if (!active || !inRange(pos.x, pos.z)) return;
    // The chunk may have been replaced while it was scanned.
    if (world.getChunkManager().getWorldChunk(pos.x, pos.z, false) != chunk) return;
    if (spots.isEmpty()) unload(pos.x, pos.z);
    else foundPositions.put(pos, spots);
  }

  /** Your chunk first, then ring after ring out to {@link #MAX_DISTANCE}. */
  public void enqueueFullScan(int cx, int cz) {
    viewCenter = ChunkPos.toLong(cx, cz);
    enqueueChunk(cx, cz);
    for (int r = 1; r <= MAX_DISTANCE; r++) {
      for (int d = -r; d <= r; d++) {
        enqueueChunk(cx + d, cz - r);
        enqueueChunk(cx + d, cz + r);
      }
      for (int d = -r + 1; d < r; d++) {
        enqueueChunk(cx - r, cz + d);
        enqueueChunk(cx + r, cz + d);
      }
    }
    kick();
  }

  public void enqueueChunk(int cx, int cz) {
    if (active && inRange(cx, cz) && queuedChunks.add(ChunkPos.toLong(cx, cz))) scanQueue.offer(new long[] {cx, cz});
  }

  private static boolean amethyst(BlockState state) {
    return state.isOf(Blocks.AMETHYST_BLOCK) || state.isOf(Blocks.BUDDING_AMETHYST);
  }

  /** The middle of the amethyst blocks in the chunk between Y -58 and 30 (where geodes generate), or null. */
  public static BlockPos findGeodeCenter(ClientWorld world, WorldChunk chunk) {
    ChunkSection[] sections = chunk.getSectionArray();
    int bottom = chunk.getBottomSectionCoord();
    ChunkPos pos = chunk.getPos();
    long sumX = 0, sumY = 0, sumZ = 0;
    int count = 0;
    for (int i = 0; i < sections.length; i++) {
      ChunkSection section = sections[i];
      int baseY = bottom + i << 4;
      if (section == null || baseY + 15 < -58 || baseY > 30 || !section.hasAny(AmethystScanner::amethyst)) continue;
      for (int y = 0; y < 16; y++) {
        int worldY = baseY + y;
        if (worldY < -58 || worldY > 30) continue;
        for (int z = 0; z < 16; z++) {
          for (int x = 0; x < 16; x++) {
            if (!amethyst(section.getBlockState(x, y, z))) continue;
            sumX += pos.getStartX() + x;
            sumY += worldY;
            sumZ += pos.getStartZ() + z;
            count++;
          }
        }
      }
    }
    if (count == 0) return null;
    return new BlockPos((int) (sumX / count), (int) (sumY / count), (int) (sumZ / count));
  }

  /** The dark spots around the geode middle that show the light pattern (see the class comment). */
  public static Set<BlockPos> scanPositions(ClientWorld world, WorldChunk chunk) {
    Set<BlockPos> found = new HashSet<>();
    BlockPos center = findGeodeCenter(world, chunk);
    if (center == null) return found;
    BlockPos.Mutable at = new BlockPos.Mutable();
    BlockPos.Mutable near = new BlockPos.Mutable();
    for (int dx = -8; dx <= 8; dx++) {
      for (int dy = -8; dy <= 8; dy++) {
        for (int dz = -8; dz <= 8; dz++) {
          at.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
          BlockState state = world.getBlockState(at);
          if (!(state.isOf(Blocks.AIR) || state.isOf(Blocks.AMETHYST_CLUSTER)) || world.getLightLevel(LightType.BLOCK, at) != 0) continue;
          // A neighbour of air at exactly light 4, and nothing brighter next to the spot...
          int litX = 0, litY = 0, litZ = 0;
          boolean lit = false, bright = false;
          for (int[] n : NEIGHBORS) {
            near.set(at.getX() + n[0], at.getY() + n[1], at.getZ() + n[2]);
            int light = world.getLightLevel(LightType.BLOCK, near);
            if (light > 4) {
              bright = true;
              break;
            }
            if (!lit && light == 4 && world.getBlockState(near).isOf(Blocks.AIR)) {
              lit = true;
              litX = near.getX();
              litY = near.getY();
              litZ = near.getZ();
            }
          }
          if (bright || !lit) continue;
          // ...nor next to that light-4 air.
          for (int[] n : NEIGHBORS) {
            near.set(litX + n[0], litY + n[1], litZ + n[2]);
            if (world.getLightLevel(LightType.BLOCK, near) > 4) {
              bright = true;
              break;
            }
          }
          if (bright) continue;
          found.add(at.toImmutable());
          if (found.size() >= MAX_SPOTS) return found;
        }
      }
    }
    return found;
  }
}
