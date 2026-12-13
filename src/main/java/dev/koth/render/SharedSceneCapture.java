package dev.koth.render;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import java.nio.ByteBuffer;

/**
 * Centralized OpenGL 3.3 Core screen-space capture, temporal ping-pong history buffer management,
 * fullscreen alpha-composite pass, and deterministic GL state isolation.
 *
 * Eliminates duplicate full-resolution copy FBOs/textures across screen-space visual passes
 * (WetWorld, Rain WetSurface, FloorReflection), supports true temporal SSR reprojection with
 * 64-bit camera-relative motion vectors, validates framebuffer completeness, handles resize/world
 * switches cleanly, and restores all modified GL state even on exceptions.
 */
public final class SharedSceneCapture {
    private SharedSceneCapture() {}

    private static int copyFbo = 0;
    private static int copyColorTex = 0;
    private static int fullscreenVao = 0;
    private static int texW = 0;
    private static int texH = 0;
    private static long lastCaptureFrame = Long.MIN_VALUE;

    private static Shader compositeShader = null;
    private static boolean compositeFailed = false;

    /**
     * Reusable ping-pong temporal history slot for screen-space SSR / post-processing passes.
     * Tracks double-precision previous camera position & ViewProjection matrix for zero-jitter
     * camera-relative reprojection even at large world coordinates.
     */
    public static final class TemporalSsrSlot {
        private final int[] fbos = new int[2];
        private final int[] texs = new int[2];
        private int w = 0, h = 0;
        private int writeIdx = 0;
        private boolean hasHistory = false;
        private int frameIndex = 0;
        private Object lastWorldRef = null;

        private final Matrix4f prevViewProj = new Matrix4f();
        private double prevCamX = 0.0, prevCamY = 0.0, prevCamZ = 0.0;

        public boolean ensure(int width, int height, Object worldRef) {
            if (width <= 0 || height <= 0) return false;
            if (worldRef != lastWorldRef) {
                lastWorldRef = worldRef;
                hasHistory = false;
            }
            if (fbos[0] == 0 || texs[0] == 0 || w != width || h != height) {
                dispose();
                w = width;
                h = height;
                for (int i = 0; i < 2; i++) {
                    fbos[i] = GL30.glGenFramebuffers();
                    texs[i] = GL11.glGenTextures();
                    GL11.glBindTexture(GL11.GL_TEXTURE_2D, texs[i]);
                    GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

                    GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbos[i]);
                    GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texs[i], 0);
                    int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
                    if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                        dispose();
                        throw new IllegalStateException("Incomplete TemporalSsrSlot FBO: 0x" + Integer.toHexString(status));
                    }
                    GL11.glClearColor(0f, 0f, 0f, 0f);
                    GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
                }
                hasHistory = false;
            }
            return true;
        }

        public int writeFbo() { return fbos[writeIdx]; }
        public int writeTex() { return texs[writeIdx]; }
        public int historyTex() { return texs[writeIdx ^ 1]; }
        public int frameIndex() { return frameIndex; }

        /**
         * Returns true if valid temporal history exists for this camera pose (auto-rejects teleports > 8 blocks).
         * Fills camDeltaOut[0..2] with exact float32 (currCam - prevCam) computed in float64!
         */
        public boolean prepareMotion(double camX, double camY, double camZ, float[] camDeltaOut, float[] prevVpOut) {
            if (!hasHistory) {
                camDeltaOut[0] = camDeltaOut[1] = camDeltaOut[2] = 0f;
                return false;
            }
            double dx = camX - prevCamX;
            double dy = camY - prevCamY;
            double dz = camZ - prevCamZ;
            if (dx * dx + dy * dy + dz * dz > 64.0) {
                hasHistory = false;
                camDeltaOut[0] = camDeltaOut[1] = camDeltaOut[2] = 0f;
                return false;
            }
            camDeltaOut[0] = (float) dx;
            camDeltaOut[1] = (float) dy;
            camDeltaOut[2] = (float) dz;
            prevViewProj.get(prevVpOut);
            return true;
        }

        /** Advances ping-pong buffers and snapshots current camera pose & ViewProjection for next frame. */
        public void commitFrame(Matrix4f currViewProj, double camX, double camY, double camZ) {
            prevViewProj.set(currViewProj);
            prevCamX = camX;
            prevCamY = camY;
            prevCamZ = camZ;
            hasHistory = true;
            writeIdx ^= 1;
            frameIndex = (frameIndex + 1) & 0x3FFF;
        }

        public void invalidate() {
            hasHistory = false;
        }

        public void dispose() {
            hasHistory = false;
            lastWorldRef = null;
            if (!RenderCore.isOpenGlAvailable()) {
                fbos[0] = fbos[1] = texs[0] = texs[1] = w = h = 0;
                return;
            }
            try {
                for (int i = 0; i < 2; i++) {
                    if (texs[i] != 0) { GL11.glDeleteTextures(texs[i]); texs[i] = 0; }
                    if (fbos[i] != 0) { GL30.glDeleteFramebuffers(fbos[i]); fbos[i] = 0; }
                }
            } catch (Throwable ignored) {}
            w = h = 0;
        }
    }

    /** Captures and deterministically restores all OpenGL state modified by screen-space visual passes. */
    public static final class GlStateGuard {
        private final int[] viewport = new int[4];
        private final int[] colorMask = new int[4];
        private int prevReadFbo, prevDrawFbo, prevProg, prevVao, prevActiveTex;
        private int prevTex0, prevSampler0, prevTex1, prevSampler1, prevTex2, prevSampler2;
        private boolean prevDepth, prevCull, prevScissor, prevBlend, prevDepthMask;
        private int prevBlendSrcRgb, prevBlendDstRgb, prevBlendSrcA, prevBlendDstA;

        public void capture() {
            prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            prevProg = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
            prevVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            prevTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            prevSampler0 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            prevTex1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            prevSampler1 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
            GL13.glActiveTexture(GL13.GL_TEXTURE2);
            prevTex2 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            prevSampler2 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
            prevDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            prevScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
            prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
            prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
            GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, colorMask);
            prevBlendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
            prevBlendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
            prevBlendSrcA = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
            prevBlendDstA = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        }

        public void restore() {
            GL30.glBindVertexArray(prevVao);
            GL20.glUseProgram(prevProg);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex0);
            GL33.glBindSampler(0, prevSampler0);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex1);
            GL33.glBindSampler(1, prevSampler1);
            GL13.glActiveTexture(GL13.GL_TEXTURE2);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex2);
            GL33.glBindSampler(2, prevSampler2);
            GL13.glActiveTexture(prevActiveTex);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GL11.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            GL11.glDepthMask(prevDepthMask);
            GL11.glColorMask(colorMask[0] != 0, colorMask[1] != 0, colorMask[2] != 0, colorMask[3] != 0);
            GL14.glBlendFuncSeparate(prevBlendSrcRgb, prevBlendDstRgb, prevBlendSrcA, prevBlendDstA);
            if (prevDepth) GL11.glEnable(GL11.GL_DEPTH_TEST); else GL11.glDisable(GL11.GL_DEPTH_TEST);
            if (prevCull) GL11.glEnable(GL11.GL_CULL_FACE); else GL11.glDisable(GL11.GL_CULL_FACE);
            if (prevScissor) GL11.glEnable(GL11.GL_SCISSOR_TEST); else GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (prevBlend) GL11.glEnable(GL11.GL_BLEND); else GL11.glDisable(GL11.GL_BLEND);
        }
    }

    /** Ensures the shared color texture + FBO + fullscreen VAO exist at (w, h). */
    public static boolean ensureResources(int w, int h) {
        if (w <= 0 || h <= 0) return false;
        if (fullscreenVao == 0) {
            fullscreenVao = GL30.glGenVertexArrays();
        }
        if (copyFbo == 0 || copyColorTex == 0 || texW != w || texH != h) {
            if (copyFbo == 0) copyFbo = GL30.glGenFramebuffers();
            if (copyColorTex != 0) GL11.glDeleteTextures(copyColorTex);
            copyColorTex = GL11.glGenTextures();
            texW = w;
            texH = h;
            lastCaptureFrame = Long.MIN_VALUE;

            GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyColorTex);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, copyFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, copyColorTex, 0);
            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                throw new IllegalStateException("Incomplete SharedSceneCapture FBO: 0x" + Integer.toHexString(status));
            }
        }
        return true;
    }

    /** Copies mainFbo's color buffer into the shared texture (deduplicated per RenderCore frame). */
    public static int captureMainColor(int mainFbo, int w, int h, boolean forceFresh) {
        if (!ensureResources(w, h)) return 0;
        long frame = RenderCore.getFrameCount();
        if (forceFresh || lastCaptureFrame != frame) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainFbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copyFbo);
            GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            lastCaptureFrame = frame;
        }
        return copyColorTex;
    }

    /** Composites a resolved RGBA texture cleanly onto mainFbo using standard alpha blending. */
    public static void compositeToMain(int mainFbo, int srcTex, int w, int h) {
        if (compositeFailed || srcTex == 0) return;
        if (compositeShader == null) {
            try {
                compositeShader = ShaderCompiler.loadProgram("shaders/temporal_composite.vert", "shaders/temporal_composite.frag", false);
                compositeShader.setUniformInt("uTex", 0);
            } catch (Throwable t) {
                compositeFailed = true;
                System.err.println("[KOTH] Temporal composite shader failed: " + t.getMessage());
                return;
            }
        }
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, mainFbo);
        GL11.glViewport(0, 0, w, h);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(false);
        GL11.glColorMask(true, true, true, true);
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);

        GL20.glUseProgram(compositeShader.getProgramId());
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL33.glBindSampler(0, 0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, srcTex);

        GL30.glBindVertexArray(getFullscreenVao());
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        markMainBufferMutated();
    }

    /** Invalidates the per-frame capture cache after a pass mutates mainFbo so chained passes see updated pixels. */
    public static void markMainBufferMutated() {
        lastCaptureFrame = Long.MIN_VALUE;
    }

    public static int getFullscreenVao() {
        if (fullscreenVao == 0) fullscreenVao = GL30.glGenVertexArrays();
        return fullscreenVao;
    }

    public static void dispose() {
        lastCaptureFrame = Long.MIN_VALUE;
        compositeFailed = false;
        if (!RenderCore.isOpenGlAvailable()) {
            copyFbo = copyColorTex = fullscreenVao = texW = texH = 0;
            compositeShader = null;
            return;
        }
        try {
            if (copyColorTex != 0) { GL11.glDeleteTextures(copyColorTex); copyColorTex = 0; }
            if (copyFbo != 0) { GL30.glDeleteFramebuffers(copyFbo); copyFbo = 0; }
            if (fullscreenVao != 0) { GL30.glDeleteVertexArrays(fullscreenVao); fullscreenVao = 0; }
            if (compositeShader != null) { compositeShader.close(); compositeShader = null; }
        } catch (Throwable ignored) {}
        texW = 0;
        texH = 0;
    }
}
