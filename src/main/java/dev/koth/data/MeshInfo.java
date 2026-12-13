package dev.koth.data;

import dev.koth.render.VertexLayout;

public record MeshInfo(VertexLayout layout, int vertexCount, int indexCount) {
}
