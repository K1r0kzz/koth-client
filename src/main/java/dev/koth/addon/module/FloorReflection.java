package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render3DEvent;
import dev.koth.render.RenderCore;
import dev.koth.render.Shader;
import dev.koth.render.ShaderCompiler;
import dev.koth.render.SharedSceneCapture;
import dev.koth.ui.mc.StreamProofManager;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import java.awt.Color;

/**
 * Real-time Temporal Physically-Based Screen-Space Planar Floor Reflection visual module.
 * Uses {@link SharedSceneCapture} + {@link SharedSceneCapture.TemporalSsrSlot} for zero-duplication GPU capture,
 * 64-bit camera-relative Temporal SSR Reprojection, strict GL state isolation,
 * and {@link VisualEnvironment} sky/horizon IBL fallback + GGX clearcoat sun reflections.
 */
public final class FloorReflection extends Module {
    private final FloatSetting intensity = new FloatSetting("Intensity", 0.58f, 0.10f, 0.92f);
    private final FloatSetting radius = new FloatSetting("Radius", 44.0f, 12.0f, 96.0f);
    private final FloatSetting glossBlur = new FloatSetting("Softness", 0.28f, 0.0f, 1.0f);
    private final FloatSetting fresnel = new FloatSetting("Fresnel", 0.85f, 0.0f, 1.5f);
    private final FloatSetting ripples = new FloatSetting("Wet Ripples", 0.12f, 0.0f, 1.0f);
    private final BoolSetting tintEnabled = new BoolSetting("Custom Tint", false);
    private final ColorSetting tintColor = new ColorSetting("Tint Color", new Color(235, 244, 255));

    private Shader shader;
    private int uViewProjLoc = -1, uInvViewProjLoc = -1, uResolutionLoc = -1, uCamPosLoc = -1;
    private int uTimeLoc = -1, uStrengthLoc = -1, uMaxDistLoc = -1, uBlurLoc = -1;
    private int uFresnelLoc = -1, uRippleLoc = -1, uTintLoc = -1;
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

    public FloorReflection() {
        super("Floor Reflection", "Renders real-time temporally-denoised glossy mirror reflections across flat ground and arena floors.", Category.Visual.ordinal());
        settings.add(intensity);
        settings.add(radius);
        settings.add(glossBlur);
        settings.add(fresnel);
        settings.add(ripples);
        settings.add(tintEnabled);
        settings.add(tintColor);
        tintColor.visibleWhen(v -> tintEnabled.getValue());
    }

    @Override
    public void onEnable() {
        initFailed = false;
        temporalSlot.invalidate();
    }

    @Override
    public void onDisable() {
        disposeResources();
    }

    private boolean ensureShader() {
        if (initFailed) return false;
        if (shader != null) return true;
        try {
            shader = ShaderCompiler.loadProgram("shaders/floor_reflection.vert", "shaders/floor_reflection.frag", false);
            shader.setUniformInt("uColorTex", 0);
            shader.setUniformInt("uDepthTex", 1);
            shader.setUniformInt("uHistoryTex", 2);
            uViewProjLoc = shader.getUniformLocation("uViewProj");
            uInvViewProjLoc = shader.getUniformLocation("uInvViewProj");
            uResolutionLoc = shader.getUniformLocation("uResolution");
            uCamPosLoc = shader.getUniformLocation("uCamPos");
            uTimeLoc = shader.getUniformLocation("uTime");
            uStrengthLoc = shader.getUniformLocation("uStrength");
            uMaxDistLoc = shader.getUniformLocation("uMaxDist");
            uBlurLoc = shader.getUniformLocation("uBlur");
            uFresnelLoc = shader.getUniformLocation("uFresnel");
            uRippleLoc = shader.getUniformLocation("uRipple");
            uTintLoc = shader.getUniformLocation("uTint");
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
            System.err.println("[KOTH] Floor Reflection disabled safely: " + t.getMessage());
            disposeResources();
            return false;
        }
    }

    private void disposeResources() {
        temporalSlot.dispose();
        if (!RenderCore.isOpenGlAvailable()) {
            shader = null;
            return;
        }
        try {
            if (shader != null) { shader.close(); shader = null; }
        } catch (Throwable ignored) {}
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || mc.getWindow() == null) return;
        if (!RenderCore.isOpenGlAvailable()) return;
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

            viewProj.set(event.context.projection()).mul(event.context.modelView());
            invViewProj.set(viewProj).invert();

            Vec3d cam = event.context.camera().getCameraPos();
            boolean hasHist = temporalSlot.prepareMotion(cam.x, cam.y, cam.z, camDeltaBuf, prevVpBuf);

            // Pass 1: Render Temporal Floor SSR into ping-pong write FBO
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
            if (uCamPosLoc >= 0) GL20.glUniform3f(uCamPosLoc, (float) cam.x, (float) cam.y, (float) cam.z);
            if (uTimeLoc >= 0) GL20.glUniform1f(uTimeLoc, (float) VisualFx.timeSec());
            if (uStrengthLoc >= 0) GL20.glUniform1f(uStrengthLoc, intensity.getValue());
            if (uMaxDistLoc >= 0) GL20.glUniform1f(uMaxDistLoc, radius.getValue());
            if (uBlurLoc >= 0) GL20.glUniform1f(uBlurLoc, glossBlur.getValue());
            if (uFresnelLoc >= 0) GL20.glUniform1f(uFresnelLoc, fresnel.getValue());
            if (uRippleLoc >= 0) GL20.glUniform1f(uRippleLoc, ripples.getValue());
            if (uTintLoc >= 0) {
                if (tintEnabled.getValue()) {
                    Color c = tintColor.getValue();
                    GL20.glUniform3f(uTintLoc, c.getRed() / 255f, c.getGreen() / 255f, c.getBlue() / 255f);
                } else {
                    GL20.glUniform3f(uTintLoc, 1.0f, 1.0f, 1.0f);
                }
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

            // Pass 2: Composite denoised floor reflection onto Minecraft's main framebuffer
            int resolvedTex = temporalSlot.writeTex();
            SharedSceneCapture.compositeToMain(mainFbo, resolvedTex, fbW, fbH);
            temporalSlot.commitFrame(viewProj, cam.x, cam.y, cam.z);
        } catch (Throwable t) {
            initFailed = true;
            temporalSlot.invalidate();
            System.err.println("[KOTH] Floor Reflection render error: " + t.getMessage());
        } finally {
            stateGuard.restore();
        }
    }
}
