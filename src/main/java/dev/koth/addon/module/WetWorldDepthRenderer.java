package dev.koth.addon.module;

import dev.koth.render.RenderCore;
import dev.koth.render.Shader;
import dev.koth.render.ShaderCompiler;
import dev.koth.render.SharedSceneCapture;
import dev.koth.ui.mc.StreamProofManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import java.awt.Color;

/**
 * Real-time OpenGL 3.3 Core Temporal PBR Screen-Space Wet World renderer backing {@link WetWorldModule}.
 * Uses {@link SharedSceneCapture} + {@link SharedSceneCapture.TemporalSsrSlot} for zero-duplication GPU capture,
 * 64-bit camera-relative Temporal SSR Reprojection & denoising, deterministic GL state isolation,
 * and live {@link VisualEnvironment} sun/moon/sky/lightning/cave-exposure lighting.
 */
public final class WetWorldDepthRenderer {
    private static final WetWorldDepthRenderer INSTANCE = new WetWorldDepthRenderer();

    private Shader shader;
    private int uViewProjLoc = -1, uInvViewProjLoc = -1, uResolutionLoc = -1, uCamPosLoc = -1;
    private int uReflectionStrengthLoc = -1, uDarkeningLoc = -1, uTimeLoc = -1, uQualityLoc = -1;
    private int uRipplesLoc = -1, uRippleSpeedLoc = -1, uRainGradLoc = -1;
    private int uFogStartLoc = -1, uFogEndLoc = -1, uFogOverrideLoc = -1, uFogColorLoc = -1;
    private int uSunDirLoc = -1, uSunColorLoc = -1, uSkyColorLoc = -1, uHorizonColorLoc = -1, uSkyExposureLoc = -1;
    private int uPrevViewProjLoc = -1, uCamDeltaLoc = -1, uHasHistoryLoc = -1, uFrameIndexLoc = -1;
    private boolean initFailed;

    private final Matrix4f viewProj = new Matrix4f();
    private final Matrix4f invViewProj = new Matrix4f();
    private final float[] matBuf = new float[16];
    private final float[] prevVpBuf = new float[16];
    private final float[] camDeltaBuf = new float[3];
    private final SharedSceneCapture.TemporalSsrSlot temporalSlot = new SharedSceneCapture.TemporalSsrSlot();
    private final SharedSceneCapture.GlStateGuard stateGuard = new SharedSceneCapture.GlStateGuard();

    private WetWorldDepthRenderer() {}

    public static WetWorldDepthRenderer getInstance() {
        return INSTANCE;
    }

    public void cleanupCopies() {
        initFailed = false;
        temporalSlot.dispose();
        if (!RenderCore.isOpenGlAvailable()) {
            shader = null;
            return;
        }
        try {
            if (shader != null) { shader.close(); shader = null; }
        } catch (Throwable ignored) {}
    }

    private boolean ensureShader() {
        if (initFailed) return false;
        if (shader != null) return true;
        try {
            shader = ShaderCompiler.loadProgram("shaders/wet_world.vert", "shaders/wet_world.frag", false);
            shader.setUniformInt("uColorTex", 0);
            shader.setUniformInt("uDepthTex", 1);
            shader.setUniformInt("uHistoryTex", 2);
            uViewProjLoc = shader.getUniformLocation("uViewProj");
            uInvViewProjLoc = shader.getUniformLocation("uInvViewProj");
            uResolutionLoc = shader.getUniformLocation("uResolution");
            uCamPosLoc = shader.getUniformLocation("uCamPos");
            uReflectionStrengthLoc = shader.getUniformLocation("uReflectionStrength");
            uDarkeningLoc = shader.getUniformLocation("uDarkening");
            uTimeLoc = shader.getUniformLocation("uTime");
            uQualityLoc = shader.getUniformLocation("uQuality");
            uRipplesLoc = shader.getUniformLocation("uRipples");
            uRippleSpeedLoc = shader.getUniformLocation("uRippleSpeed");
            uRainGradLoc = shader.getUniformLocation("uRainGrad");
            uFogStartLoc = shader.getUniformLocation("uFogStart");
            uFogEndLoc = shader.getUniformLocation("uFogEnd");
            uFogOverrideLoc = shader.getUniformLocation("uFogOverride");
            uFogColorLoc = shader.getUniformLocation("uFogColor");
            uSunDirLoc = shader.getUniformLocation("uSunDir");
            uSunColorLoc = shader.getUniformLocation("uSunColor");
            uSkyColorLoc = shader.getUniformLocation("uSkyColor");
            uHorizonColorLoc = shader.getUniformLocation("uHorizonColor");
            uSkyExposureLoc = shader.getUniformLocation("uSkyExposure");
            uPrevViewProjLoc = shader.getUniformLocation("uPrevViewProj");
            uCamDeltaLoc = shader.getUniformLocation("uCamDelta");
            uHasHistoryLoc = shader.getUniformLocation("uHasHistory");
            uFrameIndexLoc = shader.getUniformLocation("uFrameIndex");
            return true;
        } catch (Throwable t) {
            initFailed = true;
            System.err.println("[KOTH] WetWorldDepthRenderer shader init failed: " + t.getMessage());
            cleanupCopies();
            return false;
        }
    }

    public static void render(
            Matrix4f projMatrix,
            Matrix4f invProjMatrix,
            Matrix4f viewRotation,
            Vec3d camPos,
            float fov,
            float reflectionStrength,
            float darkening,
            float time,
            int qualityIndex,
            boolean ripples,
            float rippleSpeed,
            float rainGrad,
            float fogStart,
            float fogEnd,
            float fogOverride,
            Color fogColor,
            float fogAlpha
    ) {
        INSTANCE.renderInternal(
                projMatrix, viewRotation, camPos, reflectionStrength, darkening, time,
                qualityIndex, ripples, rippleSpeed, rainGrad, fogStart, fogEnd, fogOverride, fogColor, fogAlpha
        );
    }

    private void renderInternal(
            Matrix4f projMatrix,
            Matrix4f viewRotation,
            Vec3d camPos,
            float reflectionStrength,
            float darkening,
            float time,
            int qualityIndex,
            boolean ripples,
            float rippleSpeed,
            float rainGrad,
            float fogStart,
            float fogEnd,
            float fogOverride,
            Color fogColor,
            float fogAlpha
    ) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || !RenderCore.isOpenGlAvailable()) return;
        if (StreamProofManager.shouldHideMainWorldShaders()) return;

        int fbW = mc.getWindow().getFramebufferWidth();
        int fbH = mc.getWindow().getFramebufferHeight();
        if (fbW <= 0 || fbH <= 0) return;

        int mainFbo = RenderCore.getMainFramebufferId();
        int depthTexId = RenderCore.getMainDepthTextureId();
        if (mainFbo == 0 || depthTexId == 0) return;

        VisualEnvironment.update(mc);
        stateGuard.capture();
        try {
            if (!ensureShader()) return;
            int colorTex = SharedSceneCapture.captureMainColor(mainFbo, fbW, fbH, false);
            if (colorTex == 0) return;
            if (!temporalSlot.ensure(fbW, fbH, mc.world)) return;

            if (RenderCore.worldContext != null) {
                viewProj.set(RenderCore.worldContext.projection()).mul(RenderCore.worldContext.modelView());
            } else {
                viewProj.set(projMatrix).mul(viewRotation);
            }
            invViewProj.set(viewProj).invert();

            boolean hasHist = temporalSlot.prepareMotion(camPos.x, camPos.y, camPos.z, camDeltaBuf, prevVpBuf);

            // Pass 1: Render Temporal PBR SSR cleanly into ping-pong write FBO (zero blend, hardware clear)
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, temporalSlot.writeFbo());
            GL11.glViewport(0, 0, fbW, fbH);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDepthMask(false);
            GL11.glColorMask(true, true, true, true);
            GL11.glClearColor(0f, 0f, 0f, 0f);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

            GL20.glUseProgram(shader.getProgramId());
            if (uViewProjLoc >= 0) GL20.glUniformMatrix4fv(uViewProjLoc, false, viewProj.get(matBuf));
            if (uInvViewProjLoc >= 0) GL20.glUniformMatrix4fv(uInvViewProjLoc, false, invViewProj.get(matBuf));
            if (uResolutionLoc >= 0) GL20.glUniform2f(uResolutionLoc, fbW, fbH);
            if (uCamPosLoc >= 0) GL20.glUniform3f(uCamPosLoc, (float) camPos.x, (float) camPos.y, (float) camPos.z);
            if (uReflectionStrengthLoc >= 0) GL20.glUniform1f(uReflectionStrengthLoc, reflectionStrength);
            if (uDarkeningLoc >= 0) GL20.glUniform1f(uDarkeningLoc, darkening);
            if (uTimeLoc >= 0) GL20.glUniform1f(uTimeLoc, time);
            if (uQualityLoc >= 0) GL20.glUniform1i(uQualityLoc, qualityIndex);
            if (uRipplesLoc >= 0) GL20.glUniform1i(uRipplesLoc, ripples ? 1 : 0);
            if (uRippleSpeedLoc >= 0) GL20.glUniform1f(uRippleSpeedLoc, rippleSpeed);
            if (uRainGradLoc >= 0) GL20.glUniform1f(uRainGradLoc, rainGrad);
            if (uFogStartLoc >= 0) GL20.glUniform1f(uFogStartLoc, fogStart);
            if (uFogEndLoc >= 0) GL20.glUniform1f(uFogEndLoc, fogEnd);
            if (uFogOverrideLoc >= 0) GL20.glUniform1f(uFogOverrideLoc, fogOverride);
            if (uFogColorLoc >= 0) {
                Color fc = fogColor != null ? fogColor : new Color(0, 0, 0, 0);
                GL20.glUniform4f(uFogColorLoc, fc.getRed() / 255f, fc.getGreen() / 255f, fc.getBlue() / 255f, (fc.getAlpha() / 255f) * fogAlpha);
            }
            if (uSunDirLoc >= 0) GL20.glUniform3f(uSunDirLoc, VisualEnvironment.sunDirX, VisualEnvironment.sunDirY, VisualEnvironment.sunDirZ);
            if (uSunColorLoc >= 0) GL20.glUniform3f(uSunColorLoc, VisualEnvironment.sunR, VisualEnvironment.sunG, VisualEnvironment.sunB);
            if (uSkyColorLoc >= 0) GL20.glUniform3f(uSkyColorLoc, VisualEnvironment.skyR, VisualEnvironment.skyG, VisualEnvironment.skyB);
            if (uHorizonColorLoc >= 0) GL20.glUniform3f(uHorizonColorLoc, VisualEnvironment.horizonR, VisualEnvironment.horizonG, VisualEnvironment.horizonB);
            if (uSkyExposureLoc >= 0) GL20.glUniform1f(uSkyExposureLoc, VisualEnvironment.skyExposure);
            if (uPrevViewProjLoc >= 0) GL20.glUniformMatrix4fv(uPrevViewProjLoc, false, hasHist ? prevVpBuf : matBuf);
            if (uCamDeltaLoc >= 0) GL20.glUniform3f(uCamDeltaLoc, camDeltaBuf[0], camDeltaBuf[1], camDeltaBuf[2]);
            if (uHasHistoryLoc >= 0) GL20.glUniform1i(uHasHistoryLoc, hasHist ? 1 : 0);
            if (uFrameIndexLoc >= 0) GL20.glUniform1i(uFrameIndexLoc, temporalSlot.frameIndex());

            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL33.glBindSampler(0, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, colorTex);

            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL33.glBindSampler(1, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTexId);

            GL13.glActiveTexture(GL13.GL_TEXTURE2);
            GL33.glBindSampler(2, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, temporalSlot.historyTex());

            GL30.glBindVertexArray(SharedSceneCapture.getFullscreenVao());
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);

            // Pass 2: Composite denoised Wet World result cleanly onto Minecraft's main framebuffer
            int resolvedTex = temporalSlot.writeTex();
            SharedSceneCapture.compositeToMain(mainFbo, resolvedTex, fbW, fbH);
            temporalSlot.commitFrame(viewProj, camPos.x, camPos.y, camPos.z);
        } catch (Throwable t) {
            initFailed = true;
            temporalSlot.invalidate();
            System.err.println("[KOTH] WetWorldDepthRenderer render error: " + t.getMessage());
        } finally {
            stateGuard.restore();
        }
    }
}
