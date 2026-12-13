package dev.koth.render;

import dev.koth.data.DepthMaskState;
import dev.koth.data.BlendToggleState;
import dev.koth.data.BlendFuncState;
import dev.koth.data.ScissorState;
import dev.koth.data.UniformCallbackState;
import dev.koth.data.GlCapabilityState;
import dev.koth.data.DepthFuncState;
import dev.koth.data.FramebufferBindState;
import dev.koth.data.ShaderBindState;
import java.util.function.Consumer;

public interface RenderStateElement {
    FramebufferBindState MAIN_TARGET = new FramebufferBindState(RenderCore::getMainFramebufferId);

    default void configure(GlRenderPassBuilder passBuilder) {
    }

    default void apply(GlRenderPass pass) {
    }

    default void cleanup() {
    }

    default boolean allowsDuplicates() {
        return false;
    }

    static DepthMaskState depthMask(boolean enabled, boolean restoreEnabled) {
        return new DepthMaskState(enabled, restoreEnabled);
    }

    static DepthMaskState depthMask(boolean enabled) {
        return new DepthMaskState(enabled, enabled);
    }

    static GlCapabilityState capability(int cap, boolean enabled) {
        return new GlCapabilityState(cap, enabled);
    }

    static GlCapabilityState capability(int cap, boolean enabled, boolean restoreEnabled) {
        return new GlCapabilityState(cap, enabled, restoreEnabled);
    }

    static ShaderBindState shader(Shader program) {
        return new ShaderBindState(program);
    }

    static FramebufferBindState target(int framebufferId) {
        return new FramebufferBindState(framebufferId);
    }

    static DepthFuncState depthFunc(int func, int restoreFunc) {
        return new DepthFuncState(func, restoreFunc);
    }

    static BlendToggleState blend(boolean enabled, boolean restoreEnabled) {
        return new BlendToggleState(enabled, restoreEnabled);
    }

    static BlendFuncState blendFunc(boolean enabled, boolean restoreEnabled, int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        return new BlendFuncState(enabled, restoreEnabled, srcRgb, dstRgb, srcAlpha, dstAlpha);
    }

    static ScissorState scissor(boolean enabled, boolean restoreEnabled, int x, int y, int width, int height) {
        return new ScissorState(enabled, restoreEnabled, x, y, width, height);
    }

    static UniformCallbackState uniforms(Consumer uniformSetter) {
        return new UniformCallbackState(uniformSetter);
    }

    static RenderStateElement onApply(Consumer action) {
        return new ApplyCallbackState(action);
    }

    static RenderStateElement onConfigure(Consumer action) {
        return new ConfigureCallbackState(action);
    }
}
