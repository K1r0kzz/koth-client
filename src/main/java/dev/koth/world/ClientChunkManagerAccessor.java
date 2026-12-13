package dev.koth.world;

import net.minecraft.client.world.ClientChunkManager;

/** KothVisuals accessor; the chunk map is vanilla-private, so the manager itself is handed on. */
public class ClientChunkManagerAccessor {
    private final ClientChunkManager chunkManager;
    public ClientChunkManagerAccessor(ClientChunkManager manager) { this.chunkManager = manager; }
    public ClientChunkManager getChunkMap() { return this.chunkManager; }
}
