package dev.koth.data;

import dev.koth.render.DrawPipeline;
import org.joml.Vector4f;

public record DrawBatchKey(Vector4f scissorRect, DrawPipeline drawMode) {
}
