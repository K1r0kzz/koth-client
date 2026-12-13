package dev.koth.data;

import dev.koth.render.GlRenderPassBuilder;
import dev.koth.render.Shader;
import dev.koth.render.RenderStateElement;

public record ShaderBindState(Shader shader) implements RenderStateElement {
    @Override
    public void configure(GlRenderPassBuilder drawContext) {
        drawContext.setShader(this.shader);
    }
}
