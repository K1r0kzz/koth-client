package dev.koth.data;

import dev.koth.render.GlRenderPassBuilder;
import dev.koth.render.RenderStateElement;
import java.util.function.IntSupplier;

public record FramebufferBindState(IntSupplier framebuffer) implements RenderStateElement {
    public FramebufferBindState(int framebufferId) {
        this(() -> framebufferId);
    }

    @Override
    public void configure(GlRenderPassBuilder drawContext) {
        drawContext.setFramebuffer(this.framebuffer.getAsInt());
    }
}
