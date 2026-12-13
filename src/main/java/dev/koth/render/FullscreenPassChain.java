package dev.koth.render;

import dev.koth.data.QueuedRenderPass;
import dev.koth.type.GlPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

public class FullscreenPassChain {
    private static final GlBuffer QUAD_VERTICES = (GlBuffer)RenderCore.callOnRenderThread((java.util.function.Supplier)GlBuffer::create);
    private static final GlBuffer QUAD_INDICES = (GlBuffer)RenderCore.callOnRenderThread((java.util.function.Supplier)GlBuffer::create);
    private static final VertexArray QUAD_VAO = VertexArray.forBuffer(QUAD_VERTICES, VertexLayouts.POSITION_UV);
    private final List passes = new ArrayList();

    public FullscreenPassChain addPass(Shader shader, Consumer setup, int targetFramebuffer) {
        return this.addDynamicPass(shader, setup, (IntSupplier)() -> targetFramebuffer);
    }

    public FullscreenPassChain addDynamicPass(Shader shader, Consumer setup, IntSupplier targetSupplier) {
        this.passes.add(new QueuedRenderPass(GlRenderPass.builder().setFramebufferSupplier(targetSupplier).setShader(shader).build(), setup));
        return this;
    }

    public void render() {
        int prevRead = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] prevVp = new int[4];
        org.lwjgl.opengl.GL11.glGetIntegerv(org.lwjgl.opengl.GL11.GL_VIEWPORT, prevVp);
        boolean depthWas = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
        boolean cullWas = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_CULL_FACE);
        boolean scissorWas = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
        boolean blendWas = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_BLEND);
        boolean depthMaskWas = org.lwjgl.opengl.GL11.glGetBoolean(org.lwjgl.opengl.GL11.GL_DEPTH_WRITEMASK);
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        int fbW = mc != null && mc.getWindow() != null ? mc.getWindow().getFramebufferWidth() : prevVp[2];
        int fbH = mc != null && mc.getWindow() != null ? mc.getWindow().getFramebufferHeight() : prevVp[3];
        try {
            org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
            org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_CULL_FACE);
            org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
            org.lwjgl.opengl.GL11.glDepthMask(false);
            org.lwjgl.opengl.GL11.glColorMask(true, true, true, true);
            if (fbW > 0 && fbH > 0) {
                org.lwjgl.opengl.GL11.glViewport(0, 0, fbW, fbH);
            }
            for (QueuedRenderPass entry : (Iterable<QueuedRenderPass>)(this.passes)) {
                GlRenderPass pass = entry.renderPass();
                pass.begin();
                entry.drawCallback().accept(pass);
                pass.drawIndexed(QUAD_VAO, QUAD_INDICES, 4, 6);
            }
        } finally {
            org.lwjgl.opengl.GL11.glViewport(prevVp[0], prevVp[1], prevVp[2], prevVp[3]);
            org.lwjgl.opengl.GL11.glDepthMask(depthMaskWas);
            if (depthWas) org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST); else org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
            if (cullWas) org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_CULL_FACE); else org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_CULL_FACE);
            if (scissorWas) org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST); else org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
            if (blendWas) org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_BLEND); else org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_BLEND);
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER, prevRead);
            org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
        }
    }

    static {
        long[] bufferSizes = new long[]{4L, 24L};
        QUAD_VERTICES.allocate(35044, bufferSizes[0] * VertexLayouts.POSITION_UV.stride);
        QUAD_INDICES.allocate(35044, bufferSizes[1]);

        try (MappedMeshBuilder builder = new MappedMeshBuilder(VertexLayouts.POSITION_UV, QUAD_VERTICES, QUAD_INDICES)) {
            builder.appendPosition(-1.0F, 1.0F, 1.0F).appendFloats(new float[]{0.0F, 1.0F}).appendPosition(-1.0F, -1.0F, 1.0F).appendFloats(new float[]{0.0F, 0.0F}).appendPosition(1.0F, -1.0F, 1.0F).appendFloats(new float[]{1.0F, 0.0F}).appendPosition(1.0F, 1.0F, 1.0F).appendFloats(new float[]{1.0F, 1.0F});
            builder.generateIndices(GlPrimitive.QUADS);
        }
    }
}
