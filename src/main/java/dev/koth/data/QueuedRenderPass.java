package dev.koth.data;

import dev.koth.render.GlRenderPass;
import java.util.function.Consumer;

public record QueuedRenderPass(GlRenderPass renderPass, Consumer drawCallback) {
}
