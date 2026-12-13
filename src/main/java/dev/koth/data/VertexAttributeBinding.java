package dev.koth.data;

import dev.koth.render.GlBuffer;

public record VertexAttributeBinding(GlBuffer buffer, VertexElement element, int stride, long offset) {
}
