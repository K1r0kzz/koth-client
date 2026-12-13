package dev.koth.render;

import dev.koth.data.DrawBatchKey;

public interface DrawCommand {
    void emitVertices(dev.koth.world.MeshBuilder builder, float depth);

    DrawBatchKey getBatchKey();
}
