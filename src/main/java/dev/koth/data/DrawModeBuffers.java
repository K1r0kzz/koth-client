package dev.koth.data;

import dev.koth.render.GlBuffer;
import dev.koth.render.VertexArray;
import java.util.concurrent.atomic.AtomicReference;

public record DrawModeBuffers(GlBuffer vertexBuffer, GlBuffer indexBuffer, VertexArray vertexArray, AtomicReference activeBuilder) {
}
