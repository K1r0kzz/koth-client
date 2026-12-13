package dev.koth.donut;

import dev.koth.combat.Port;
import dev.koth.donut.module.AntiEspEspModule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Looks at Y -63 of every loaded chunk around you, a few chunks per tick. Under DonutSMP's anti-ESP that layer is all
 * deepslate (or air); anything else means the chunk was sent unmasked. Runs on the game thread, so it never reads a
 * chunk while it is being replaced.
 */
public final class AntiEspScanner {
  private static final int LAYER = -63;
  private static final int PER_TICK = 48;

  private final Set<Long> flagged = new HashSet<>();
  private final List<Long> queue = new ArrayList<>();
  private ClientWorld world;
  private int cursor;
  private boolean firstPass = true;
  private int foundThisPass;
  private long lastFound;

  public void reset() {
    flagged.clear();
    queue.clear();
    cursor = 0;
    world = null;
    firstPass = true;
    foundThisPass = 0;
  }

  /** The unmasked chunks (packed chunk positions); read on the game thread. */
  public Set<Long> flagged() {
    return flagged;
  }

  public void tick(AntiEspEspModule module) {
    MinecraftClient client = MinecraftClient.getInstance();
    ClientWorld current = client.world;
    if (current == null || client.player == null) {
      reset();
      return;
    }
    if (current != world) {
      reset();
      world = current;
    }
    // Only the Overworld has its floor at Y -64.
    if (current.getBottomY() != -64) {
      flagged.clear();
      return;
    }
    flagged.removeIf(key -> !current.isChunkLoaded(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key)));
    if (cursor >= queue.size()) finishPass(module, client);
    BlockPos.Mutable pos = new BlockPos.Mutable();
    for (int done = 0; done < PER_TICK && cursor < queue.size(); done++) {
      long key = queue.get(cursor++);
      int cx = ChunkPos.getPackedX(key), cz = ChunkPos.getPackedZ(key);
      if (!current.isChunkLoaded(cx, cz)) continue;
      if (unmasked(current.getChunk(cx, cz), cx, cz, pos)) {
        if (flagged.add(key)) {
          foundThisPass++;
          lastFound = key;
        }
      } else {
        flagged.remove(key);
      }
    }
  }

  private static boolean unmasked(WorldChunk chunk, int cx, int cz, BlockPos.Mutable pos) {
    for (int x = 0; x < 16; x++) {
      for (int z = 0; z < 16; z++) {
        BlockState state = chunk.getBlockState(pos.set(cx * 16 + x, LAYER, cz * 16 + z));
        if (!state.isAir() && !state.isOf(Blocks.DEEPSLATE)) return true;
      }
    }
    return false;
  }

  /** Starts a new pass over the loaded chunks, nearest first, and reports what the last pass found. */
  private void finishPass(AntiEspEspModule module, MinecraftClient client) {
    if (!queue.isEmpty()) {
      if (!firstPass && foundThisPass > 0 && module.notifySetting.getValue() && Port.host() != null) {
        String message = foundThisPass == 1
            ? "Unmasked chunk · X " + (ChunkPos.getPackedX(lastFound) * 16 + 8) + "  Z " + (ChunkPos.getPackedZ(lastFound) * 16 + 8)
            : foundThisPass + " new unmasked chunks";
        Port.host().notify(module.name, message);
      } else if (firstPass && !flagged.isEmpty() && module.notifySetting.getValue() && Port.host() != null) {
        Port.host().notify(module.name, flagged.size() == 1 ? "1 unmasked chunk around you" : flagged.size() + " unmasked chunks around you");
      }
      firstPass = false;
    }
    foundThisPass = 0;
    queue.clear();
    cursor = 0;
    int radius = client.options.getClampedViewDistance() + 1;
    ChunkPos center = client.player.getChunkPos();
    for (int dx = -radius; dx <= radius; dx++)
      for (int dz = -radius; dz <= radius; dz++) queue.add(ChunkPos.toLong(center.x + dx, center.z + dz));
    queue.sort(Comparator.comparingInt(key -> {
      int ddx = ChunkPos.getPackedX(key) - center.x, ddz = ChunkPos.getPackedZ(key) - center.z;
      return ddx * ddx + ddz * ddz;
    }));
  }
}
