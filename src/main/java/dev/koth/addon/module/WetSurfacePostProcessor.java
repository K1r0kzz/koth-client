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
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

/**
 * Real-time OpenGL 3.3 Core PBR wet-ground & reflective puddle post-processor backing {@link RainModule}.
 * Shares {@link SharedSceneCapture} and {@link VisualEnvironment} for zero duplicate VRAM allocation and
 * realistic storm/sun/sky/cave-exposure integration.
 */
public final class WetSurfacePostProcessor {
    public static final class Parameters {
        public float wetness = 1.25f;
        public float puddleCoverage = 0.9f;
        public float reflectionStrength = 1.55f;
        public float maxDistance = 56.0f;
        public float rippleStrength = 0.8f;
        public float rainAmount = 1.0f;
        public boolean ripples = true;
        public int reflectionSteps = 10;
    }

    private static final WetSurfacePostProcessor INSTANCE = new WetSurfacePostProcessor();

    private Shader shader;
    private int uViewProjLoc = -1, uInvViewProjLoc = -1, uResolutionLoc = -1, uCamPosLoc = -1, uTimeLoc = -1;
    private int uWetnessLoc = -1, uPuddleCoverageLoc = -1, uReflectionStrengthLoc = -1, uMaxDistLoc = -1;
    private int uRippleStrengthLoc = -1, uRainAmountLoc = -1, uRipplesLoc = -1, uReflectionStepsLoc = -1;
    private int uSunDirLoc = -1, uSunColorLoc = -1, uSkyColorLoc = -1, uHorizonColorLoc = -1, uSkyExposureLoc = -1;
    private boolean initFailed;

    private final Matrix4f viewProj = new Matrix4f();
    private final Matrix4f invViewProj = new Matrix4f();
    private final float[] matBuf = new float[16];
    private final SharedSceneCapture.GlStateGuard stateGuard = new SharedSceneCapture.GlStateGuard();

    private WetSurfacePostProcessor() {}

    public static WetSurfacePostProcessor getInstance() {
        return INSTANCE;
    }

    public void reset() {
        initFailed = false;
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
            shader = ShaderCompiler.loadProgram("shaders/wet_surface.vert", "shaders/wet_surface.frag", false);
            shader.setUniformInt("uColorTex", 0);
            shader.setUniformInt("uDepthTex", 1);
            uViewProjLoc = shader.getUniformLocation("uViewProj");
            uInvViewProjLoc = shader.getUniformLocation("uInvViewProj");
            uResolutionLoc = shader.getUniformLocation("uResolution");
            uCamPosLoc = shader.getUniformLocation("uCamPos");
            uTimeLoc = shader.getUniformLocation("uTime");
            uWetnessLoc = shader.getUniformLocation("uWetness");
            uPuddleCoverageLoc = shader.getUniformLocation("uPuddleCoverage");
            uReflectionStrengthLoc = shader.getUniformLocation("uReflectionStrength");
            uMaxDistLoc = shader.getUniformLocation("uMaxDist");
            uRippleStrengthLoc = shader.getUniformLocation("uRippleStrength");
            uRainAmountLoc = shader.getUniformLocation("uRainAmount");
            uRipplesLoc = shader.getUniformLocation("uRipples");
            uReflectionStepsLoc = shader.getUniformLocation("uReflectionSteps");
            uSunDirLoc = shader.getUniformLocation("uSunDir");
            uSunColorLoc = shader.getUniformLocation("uSunColor");
            uSkyColorLoc = shader.getUniformLocation("uSkyColor");
            uHorizonColorLoc = shader.getUniformLocation("uHorizonColor");
            uSkyExposureLoc = shader.getUniformLocation("uSkyExposure");
            return true;
        } catch (Throwable t) {
            initFailed = true;
            System.err.println("[KOTH] WetSurfacePostProcessor shader init failed: " + t.getMessage());
            reset();
            return false;
        }
    }

    public void apply(Matrix4f viewMatrix, Matrix4f projMatrix, Parameters params) {
        if (params == null) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getWindow() == null || mc.gameRenderer == null || !RenderCore.isOpenGlAvailable()) return;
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

            if (RenderCore.worldContext != null) {
                viewProj.set(RenderCore.worldContext.projection()).mul(RenderCore.worldContext.modelView());
            } else {
                viewProj.set(projMatrix).mul(viewMatrix);
            }
            invViewProj.set(viewProj).invert();

            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, mainFbo);
            GL11.glViewport(0, 0, fbW, fbH);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDepthMask(false);
            GL11.glColorMask(true, true, true, true);
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);

            GL20.glUseProgram(shader.getProgramId());
            if (uViewProjLoc >= 0) GL20.glUniformMatrix4fv(uViewProjLoc, false, viewProj.get(matBuf));
            if (uInvViewProjLoc >= 0) GL20.glUniformMatrix4fv(uInvViewProjLoc, false, invViewProj.get(matBuf));
            if (uResolutionLoc >= 0) GL20.glUniform2f(uResolutionLoc, fbW, fbH);
            Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
            if (uCamPosLoc >= 0) GL20.glUniform3f(uCamPosLoc, (float) cam.x, (float) cam.y, (float) cam.z);
            if (uTimeLoc >= 0) GL20.glUniform1f(uTimeLoc, (float) VisualFx.timeSec());
            if (uWetnessLoc >= 0) GL20.glUniform1f(uWetnessLoc, params.wetness);
            if (uPuddleCoverageLoc >= 0) GL20.glUniform1f(uPuddleCoverageLoc, params.puddleCoverage);
            if (uReflectionStrengthLoc >= 0) GL20.glUniform1f(uReflectionStrengthLoc, params.reflectionStrength);
            if (uMaxDistLoc >= 0) GL20.glUniform1f(uMaxDistLoc, params.maxDistance);
            if (uRippleStrengthLoc >= 0) GL20.glUniform1f(uRippleStrengthLoc, params.rippleStrength);
            if (uRainAmountLoc >= 0) GL20.glUniform1f(uRainAmountLoc, params.rainAmount);
            if (uRipplesLoc >= 0) GL20.glUniform1i(uRipplesLoc, params.ripples ? 1 : 0);
            if (uReflectionStepsLoc >= 0) GL20.glUniform1i(uReflectionStepsLoc, params.reflectionSteps);
            if (uSunDirLoc >= 0) GL20.glUniform3f(uSunDirLoc, VisualEnvironment.sunDirX, VisualEnvironment.sunDirY, VisualEnvironment.sunDirZ);
            if (uSunColorLoc >= 0) GL20.glUniform3f(uSunColorLoc, VisualEnvironment.sunR, VisualEnvironment.sunG, VisualEnvironment.sunB);
            if (uSkyColorLoc >= 0) GL20.glUniform3f(uSkyColorLoc, VisualEnvironment.skyR, VisualEnvironment.skyG, VisualEnvironment.skyB);
            if (uHorizonColorLoc >= 0) GL20.glUniform3f(uHorizonColorLoc, VisualEnvironment.horizonR, VisualEnvironment.horizonG, VisualEnvironment.horizonB);
            if (uSkyExposureLoc >= 0) GL20.glUniform1f(uSkyExposureLoc, VisualEnvironment.skyExposure);

            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL33.glBindSampler(0, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, colorTex);

            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL33.glBindSampler(1, 0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTexId);

            GL30.glBindVertexArray(SharedSceneCapture.getFullscreenVao());
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
            SharedSceneCapture.markMainBufferMutated();
        } catch (Throwable t) {
            initFailed = true;
            System.err.println("[KOTH] WetSurfacePostProcessor render error: " + t.getMessage());
        } finally {
            stateGuard.restore();
        }
    }
}
