package dev.koth.hud;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.ui.screen.KothDashboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.texture.GlTexture;
import dev.koth.client.KothClient;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.logging.LogUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.Platform;

public final class KothCapture {
    private static KothCaptureWindow overlay;
    private static GpuTexture publicFrame;
    /** The world as vanilla drew it, before KOTH's world visuals (then with the hand on top). */
    private static GpuTexture cleanFrame;
    /** Holds the frame with visuals while the clean one is being finished. */
    private static GpuTexture scratchFrame;
    private static boolean cleanValid;
    private static GpuTexture gameFrame;
    private static Runnable localHud;
    private static boolean frameActive;
    private static boolean separatingHud;
    private static boolean requested;
    private static String status = "Off";

    private KothCapture() {}

    public static boolean active() {
        return requested;
    }

    public static String status() {
        return status;
    }

    public static void toggle() {
        if (requested) {
            close();
            return;
        }
        if (Platform.get() != Platform.WINDOWS) {
            status = "Windows 10 2004 or newer required";
            return;
        }
        requested = true;
        status = "Starting";
        var window = MinecraftClient.getInstance().getWindow();
        if (window.isFullscreen()) {
            window.toggleFullscreen();
            status = "Switching Minecraft to windowed mode";
        }
    }

    public static void close() {
        requested = false;
        frameActive = false;
        gameFrame = null;
        localHud = null;
        separatingHud = false;
        releaseSurfaces();
        status = "Off";
    }

    public static void startFrame() {
        cleanValid = false;
        frameActive = false;
        gameFrame = null;
        localHud = null;
        if (!requested) return;
        long window = gameWindow();
        if (GLFW.glfwGetWindowMonitor(window) != 0) {
            if (overlay != null) overlay.hide();
            status = MinecraftClient.getInstance().getWindow().isFullscreen()
                ? "Suspended in exclusive fullscreen" : "Waiting for windowed mode";
            return;
        }
        try {
            if (overlay == null) overlay = new KothCaptureWindow(window);
            frameActive = true;
            status = "On · Windows exclusion confirmed";
        } catch (RuntimeException | LinkageError failure) {
            failed(failure);
        }
    }

    // ---- world visuals --------------------------------------------------------------------------------
    //
    // A frame-graph pass added just before Minecraft's late debug pass copies the finished vanilla world
    // (terrain, entities, water, particles, clouds, weather) into cleanFrame. Everything KOTH and the engine
    // draw after that (tracers, ESP boxes, highlights, waypoints, glow) only reaches the frame you see. The hand
    // and the vanilla HUD are drawn on both copies; the capture gets the clean one.

    /** Whether this frame should keep a clean copy of the world. */
    public static boolean wantsCleanWorld() {
        if (!frameActive) return false;
        var settings = KothClient.settings();
        return settings == null || settings.preferences.streamproofVisuals;
    }

    /** Frame-graph pass: the vanilla world is finished; keep a copy of it. */
    public static void saveCleanWorld() {
        if (!wantsCleanWorld()) return;
        try {
            GpuTexture source = mainColor();
            cleanFrame = sized(cleanFrame, source, "KOTH clean world");
            copy(source, cleanFrame);
            cleanValid = true;
        } catch (RuntimeException | LinkageError failure) {
            failed(failure);
        }
    }

    public static boolean hasCleanWorld() {
        return cleanValid && frameActive;
    }

    /** Draws the hand on the clean world as well as on the frame with visuals. */
    public static void renderHand(Runnable hand) {
        if (!hasCleanWorld()) {
            hand.run();
            return;
        }
        GpuTexture main = mainColor();
        scratchFrame = sized(scratchFrame, main, "KOTH visual frame");
        copy(main, scratchFrame);
        copy(cleanFrame, main);
        hand.run();
        copy(main, cleanFrame);
        copy(scratchFrame, main);
        hand.run();
    }

    /** Before the vanilla HUD is drawn a second time: keep the frame with visuals and put the clean world in its place. */
    public static void swapToClean() {
        GpuTexture main = mainColor();
        scratchFrame = sized(scratchFrame, main, "KOTH visual frame");
        copy(main, scratchFrame);
        copy(cleanFrame, main);
    }

    /** After the public frame was saved: back to the frame with visuals, where the KOTH HUD is drawn. */
    public static void restoreVisuals() {
        copy(scratchFrame, mainColor());
    }

    private static GpuTexture mainColor() {
        GpuTexture source = MinecraftClient.getInstance().getFramebuffer().getColorAttachment();
        if (!(source instanceof GlTexture)) throw new IllegalStateException("OpenGL framebuffer required");
        return source;
    }

    private static GpuTexture sized(GpuTexture current, GpuTexture like, String label) {
        int width = like.getWidth(0), height = like.getHeight(0);
        if (current != null && current.getWidth(0) == width && current.getHeight(0) == height) return current;
        if (current != null) current.close();
        return RenderSystem.getDevice().createTexture(() -> label, GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST,
            TextureFormat.RGBA8, width, height, 1, 1);
    }

    public static void beginHud() {
        separatingHud = frameActive;
    }

    public static void endHud() {
        separatingHud = false;
    }

    public static boolean separatingHud() {
        return separatingHud;
    }

    public static void deferHud(Runnable render) {
        localHud = render;
    }

    public static boolean isPrivateScreen(Screen screen) {
        return frameActive && (screen instanceof DashboardBase || screen instanceof KothEmoteWheelScreen);
    }

    public static boolean hasPendingHud() {
        return localHud != null;
    }

    public static boolean hasPublicFrame() {
        return gameFrame != null;
    }

    public static boolean savePublicFrame() {
        if (overlay == null) return false;
        try {
            GpuTexture source = MinecraftClient.getInstance().getFramebuffer().getColorAttachment();
            if (!(source instanceof GlTexture)) {
                throw new IllegalStateException("OpenGL framebuffer required");
            }
            int width = source.getWidth(0);
            int height = source.getHeight(0);
            if (publicFrame == null || publicFrame.getWidth(0) != width || publicFrame.getHeight(0) != height) {
                if (publicFrame != null) publicFrame.close();
                publicFrame = null;
                publicFrame = RenderSystem.getDevice().createTexture(() -> "KOTH public frame",
                    GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST,
                    TextureFormat.RGBA8, width, height, 1, 1);
            }
            copy(source, publicFrame);
            gameFrame = source;
            return true;
        } catch (RuntimeException | LinkageError failure) {
            failed(failure);
            return false;
        }
    }

    public static void submitLocalHud() {
        Runnable render = localHud;
        localHud = null;
        if (render != null) render.run();
    }

    public static void present() {
        if (overlay == null) return;
        if (gameFrame == null) {
            overlay.hide();
            return;
        }
        try {
            try {
                overlay.present(((GlTexture) gameFrame).getGlId(),
                    gameFrame.getWidth(0), gameFrame.getHeight(0));
            } finally {
                copy(publicFrame, gameFrame);
                gameFrame = null;
            }
        } catch (RuntimeException | LinkageError failure) {
            failed(failure);
        }
    }

    private static void copy(GpuTexture source, GpuTexture target) {
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            source, target, 0, 0, 0, 0, 0, source.getWidth(0), source.getHeight(0));
    }

    private static long gameWindow() {
        return MinecraftClient.getInstance().getWindow().getHandle();
    }

    private static void failed(Throwable failure) {
        requested = false;
        frameActive = false;
        releaseSurfaces();
        status = "Streamproof failed · see Minecraft log";
        LogUtils.getLogger().warn("KOTH Streamproof switched off", failure);
    }

    private static void releaseSurfaces() {
        if (overlay != null) {
            overlay.close();
            overlay = null;
        }
        if (publicFrame != null) {
            publicFrame.close();
            publicFrame = null;
        }
        if (cleanFrame != null) {
            cleanFrame.close();
            cleanFrame = null;
        }
        if (scratchFrame != null) {
            scratchFrame.close();
            scratchFrame = null;
        }
        cleanValid = false;
    }
}
