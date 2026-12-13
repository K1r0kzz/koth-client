package dev.koth.world;

import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

/**
 * KothVisuals read the client chunk map's array by reflection; here the loaded chunks around the player are
 * collected through the public chunk manager instead (same chunks, same order is not needed by callers).
 */
public class ClientChunkMapAccessor {
    private final ClientChunkManager manager;
    public ClientChunkMapAccessor(ClientChunkManager manager) { this.manager = manager; }
    public AtomicReferenceArray<WorldChunk> getChunks() {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null) return new AtomicReferenceArray<>(0);
        int radius = mc.options.getViewDistance().getValue() + 2;
        int cx = mc.player.getChunkPos().x, cz = mc.player.getChunkPos().z, side = radius * 2 + 1;
        var chunks = new AtomicReferenceArray<WorldChunk>(side * side);
        int index = 0;
        for (int x = cx - radius; x <= cx + radius; x++)
            for (int z = cz - radius; z <= cz + radius; z++)
                chunks.set(index++, (WorldChunk)this.manager.getChunk(x, z, ChunkStatus.FULL, false));
        return chunks;
    }
}
