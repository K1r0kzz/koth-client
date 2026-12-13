package dev.koth.data;

import dev.koth.render.GlRenderPass;
import dev.koth.render.RenderStateElement;
import java.util.function.Consumer;

public record UniformCallbackState(Consumer callback) implements RenderStateElement {
    @Override
    public void apply(GlRenderPass renderPass) {
        this.callback.accept(ProgramUniforms.of(renderPass.shader.getProgramId()));
    }

    @Override
    public boolean allowsDuplicates() {
        return true;
    }
}
