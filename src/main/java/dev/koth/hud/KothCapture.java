package dev.koth.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.logging.LogUtils;
import dev.koth.client.KothClient;
import dev.koth.mixin.StreamproofFramebufferAccessor;
import dev.koth.mixin.StreamproofWindowAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.Platform;

/**
 * Streamproof: the player sees KOTH, recordings and streams see vanilla Minecraft.
 *
 * <p>Each frame is drawn twice where it differs. The public frame is the vanilla world (before KOTH's world visuals
 * when "hide world visuals" is on), the vanilla hand and screen effects, and the vanilla HUD and screens, drawn by a
 * second GUI renderer while every KOTH hook stands aside ({@link #publicPass()}). The private frame is Minecraft's
 * own frame with everything. The game window presents the public frame, so window capture, display capture and
 * the game-capture hooks of OBS and Discord all record it. The private frame goes to {@link KothDCompOverlay}, a
 * DirectComposition surface over the game window that never presents through a swap chain and that Windows
 * excludes from capture.
 */
public final class KothCapture {
    private static final StackWalker WALKER = StackWalker.getInstance();

    private static KothCaptureSurface overlay;
    private static GpuTexture publicColor;
    private static GpuTextureView publicView;
    private static boolean publicValid;
    private static boolean frameActive;
    private static boolean publicPass;
    private static boolean requested;
    private static boolean cursorHidden;
    private static GpuTexture swappedColor;
    private static GpuTextureView swappedView;
    private static AutoCloseable publicGui;
    private static String status = "Off";

    private KothCapture() {}

    public static boolean active() {
        return requested;
    }

    public static String status() {
        return status;
    }

    /** True while the public frame is being drawn: every KOTH hook must draw nothing and change nothing. */
    public static boolean publicPass() {
        return publicPass;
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
        stopClientSounds();
        refreshWindow();
    }

    public static void close() {
        requested = false;
        frameActive = false;
        publicPass = false;
        restoreCursor();
        releaseSurfaces();
        status = "Off";
        refreshWindow();
    }

    // ---- frame lifecycle -------------------------------------------------------------------------------------

    /** Start of {@code GameRenderer.render}. */
    public static void startFrame() {
        publicValid = false;
        frameActive = false;
        publicPass = false;
        if (!requested) {
            restoreCursor();
            return;
        }
        var client = MinecraftClient.getInstance();
        long window = client.getWindow().getHandle();
        if (GLFW.glfwGetWindowMonitor(window) != 0) {
            // Exclusive fullscreen leaves no room for an overlay; streamproof runs it borderless instead.
            if (overlay != null) overlay.hide();
            status = "Switching to borderless fullscreen";
            refreshWindow();
            return;
        }
        if (overlay == null && !openOverlay(window)) return;
        frameActive = true;
        updateCursor(client);
    }

    private static boolean openOverlay(long window) {
        try {
            var surface = new KothDCompOverlay(window);
            overlay = surface;
            status = "On · hidden from OBS, Discord and screen capture";
            LogUtils.getLogger().info("KOTH Streamproof: overlay on {}", surface.adapter());
            return true;
        } catch (RuntimeException | LinkageError failure) {
            LogUtils.getLogger().warn("KOTH Streamproof: DirectComposition unavailable, using the compatibility window", failure);
        }
        try {
            overlay = new KothCaptureWindow(window);
            status = "On · compatibility mode: in OBS use Window Capture";
            return true;
        } catch (RuntimeException | LinkageError failure) {
            failed(failure);
            return false;
        }
    }

    // ---- world --------------------------------------------------------------------------------------------------

    /** Whether this frame keeps the world from before KOTH's world visuals. */
    public static boolean wantsCleanWorld() {
        if (!frameActive) return false;
        var settings = KothClient.settings();
        return settings == null || settings.preferences.streamproofVisuals;
    }

    /** Frame-graph pass right before the late debug pass: the vanilla world is finished. */
    public static void saveCleanWorld() {
        if (!wantsCleanWorld()) return;
        try {
            copyMainToPublic();
        } catch (RuntimeException | LinkageError failure) {
            failed(failure);
        }
    }

    /**
     * The hand goes on the public world too, drawn with every KOTH hand hook standing aside. Minecraft only queues
     * the hand here and draws it with the screen effects, so the public copy is flushed while the public frame is
     * bound, and anything queued before belongs to the private frame.
     */
    public static void renderHand(Runnable hand, Runnable flush) {
        if (!publicValid) {
            hand.run();
            return;
        }
        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
        flush.run();
        drawOnPublic(() -> {
            hand.run();
            flush.run();
        });
        RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(main.getDepthAttachment(), 1.0);
        hand.run();
    }

    /** Fire, water, suffocation and the totem animation, on the public world too. */
    public static void renderScreenEffects(Runnable effects, Runnable flush) {
        if (publicValid) {
            flush.run();
            drawOnPublic(() -> {
                effects.run();
                flush.run();
            });
        }
        effects.run();
    }

    // ---- GUI ---------------------------------------------------------------------------------------------------

    /**
     * Before Minecraft extracts its GUI: from here until {@link #endPublicGui()} the main framebuffer draws into the
     * public frame, and KOTH hooks stand aside. Returns false when this frame has no public pass.
     */
    public static boolean beginPublicGui() {
        if (!frameActive) return false;
        try {
            if (!publicValid) copyMainToPublic();
            swapIn();
            publicPass = true;
            return true;
        } catch (RuntimeException | LinkageError failure) {
            failed(failure);
            return false;
        }
    }

    public static void endPublicGui() {
        publicPass = false;
        swapOut();
    }

    /** The renderer for the public GUI, kept apart so its buffers never wait on the main one. */
    public static AutoCloseable publicGuiRenderer() {
        return publicGui;
    }

    public static void setPublicGuiRenderer(AutoCloseable renderer) {
        publicGui = renderer;
    }

    /** KOTH's own screens and overlays stay out of the public frame. */
    public static boolean isPrivate(Object screenOrOverlay) {
        return screenOrOverlay != null && screenOrOverlay.getClass().getName().startsWith("dev.koth.");
    }

    public static boolean isPrivateScreen(Screen screen) {
        return frameActive && isPrivate(screen);
    }

    // ---- presentation ------------------------------------------------------------------------------------------

    /**
     * Replaces {@code Framebuffer.blitToScreen()}: the private frame goes to the overlay, the game window gets the
     * public one. Returns false when the frame should be presented as usual.
     */
    public static boolean present(Framebuffer main) {
        if (!frameActive || !publicValid || overlay == null) {
            if (overlay != null) overlay.hide();
            return false;
        }
        GpuTextureView shown = publicView;
        GpuTexture color = main.getColorAttachment();
        try {
            if (!(color instanceof GlTexture texture)) throw new IllegalStateException("OpenGL framebuffer required");
            overlay.present(texture.getGlId(), color.getWidth(0), color.getHeight(0));
        } catch (RuntimeException | LinkageError failure) {
            // Even on failure this frame shows only the public image: nothing private reaches the window.
            RenderSystem.getDevice().createCommandEncoder().presentTexture(shown);
            failed(failure);
            return true;
        }
        RenderSystem.getDevice().createCommandEncoder().presentTexture(shown);
        return true;
    }

    // ---- cursor ------------------------------------------------------------------------------------------------

    /** With a KOTH screen open the system cursor would move over an empty stream; it is drawn privately instead. */
    private static void updateCursor(MinecraftClient client) {
        long window = client.getWindow().getHandle();
        boolean want = isPrivate(client.currentScreen) || isPrivate(client.getOverlay());
        int mode = GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR);
        if (want && mode == GLFW.GLFW_CURSOR_NORMAL) {
            GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
            cursorHidden = true;
        } else if (!want && cursorHidden) {
            restoreCursor();
        } else if (mode == GLFW.GLFW_CURSOR_DISABLED) {
            cursorHidden = false;
        }
    }

    private static void restoreCursor() {
        if (!cursorHidden) return;
        cursorHidden = false;
        var client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return;
        long window = client.getWindow().getHandle();
        if (GLFW.glfwGetInputMode(window, GLFW.GLFW_CURSOR) == GLFW.GLFW_CURSOR_HIDDEN) {
            GLFW.glfwSetInputMode(window, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        }
    }

    private static final String[] ARROW = {
        "B", "BB", "BWB", "BWWB", "BWWWB", "BWWWWB", "BWWWWWB", "BWWWWWWB", "BWWWWWWWB", "BWWWWWWWWB",
        "BWWWWWWWWWB", "BWWWWWWBBBBB", "BWWWBWWB", "BWWBBWWB", "BWB.BWWB", "BB..BWWB", "B....BWWB",
        ".....BWWB", "......BB"
    };

    /** Draws the arrow on the private frame, at the real mouse position, in screen pixels. */
    public static void drawPrivateCursor(DrawContext context) {
        if (!cursorHidden || !frameActive || publicPass) return;
        var client = MinecraftClient.getInstance();
        var window = client.getWindow();
        float scale = (float) window.getScaleFactor();
        int size = Math.max(1, Math.round(window.getFramebufferHeight() / 1080f));
        int x = (int) client.mouse.getX();
        int y = (int) client.mouse.getY();
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.scale(1f / scale, 1f / scale);
        for (int row = 0; row < ARROW.length; row++) {
            String line = ARROW[row];
            for (int column = 0; column < line.length(); ) {
                char c = line.charAt(column);
                int end = column;
                while (end < line.length() && line.charAt(end) == c) end++;
                if (c != '.') {
                    int color = c == 'B' ? 0xFF000000 : 0xFFFFFFFF;
                    context.fill(x + column * size, y + row * size, x + end * size, y + (row + 1) * size, color);
                }
                column = end;
            }
        }
        matrices.popMatrix();
    }

    // ---- sound -------------------------------------------------------------------------------------------------

    /** KOTH's own sounds (clicks, alerts, theme music, hit sounds) stay silent: a stream hears the whole game. */
    public static boolean muteClientSounds() {
        return requested;
    }

    /** Whether {@code sound} comes from KOTH rather than from the game. Only asked while muting. */
    public static boolean isClientSound(SoundInstance sound) {
        Identifier id = sound.getId();
        if (id != null && id.getNamespace().startsWith("koth")) return true;
        var client = MinecraftClient.getInstance();
        SoundCategory category = sound.getCategory();
        if ((category == SoundCategory.UI || category == SoundCategory.MASTER)
            && (isPrivate(client.currentScreen) || isPrivate(client.getOverlay()))) {
            return true;
        }
        return WALKER.walk(frames -> frames
            .filter(frame -> !soundPlumbing(frame))
            .findFirst()
            .map(frame -> frame.getClassName().startsWith("dev.koth.") || frame.getMethodName().contains("koth"))
            .orElse(false));
    }

    /**
     * Whether a chat or action-bar line comes from KOTH. FakePay and FakeStats write theirs to be seen on the
     * recording, so those stay public.
     */
    public static boolean isClientChat() {
        return WALKER.walk(frames -> {
            Boolean client = null;
            for (var iterator = frames.iterator(); iterator.hasNext(); ) {
                var frame = iterator.next();
                String type = frame.getClassName();
                if (type.endsWith(".FakePay") || type.endsWith(".FakeStats")) return false;
                if (client == null && !chatPlumbing(frame)) {
                    client = type.startsWith("dev.koth.") || frame.getMethodName().contains("koth");
                    if (!client) return false;
                }
            }
            return client != null && client;
        });
    }

    /** Whether the widget being built comes from KOTH code rather than from a vanilla screen. */
    public static boolean isClientWidget() {
        return WALKER.walk(frames -> frames
            .filter(frame -> !widgetPlumbing(frame))
            .findFirst()
            .map(frame -> frame.getClassName().startsWith("dev.koth.") || frame.getMethodName().contains("koth"))
            .orElse(false));
    }

    private static boolean widgetPlumbing(StackWalker.StackFrame frame) {
        String type = frame.getClassName();
        String method = frame.getMethodName();
        if (type.equals(KothCapture.class.getName()) || method.contains("kothStreamproof$")) return true;
        if (type.startsWith("java.") || type.startsWith("jdk.")) return true;
        if (type.startsWith("net.minecraft.client.gui.widget.")) return true;
        return type.startsWith("net.minecraft.") && method.equals("<init>");
    }

    private static boolean chatPlumbing(StackWalker.StackFrame frame) {
        String type = frame.getClassName();
        String method = frame.getMethodName();
        if (type.equals(KothCapture.class.getName()) || method.contains("kothStreamproof$")) return true;
        if (type.startsWith("java.") || type.startsWith("jdk.")) return true;
        if (type.equals("net.minecraft.client.gui.hud.ChatHud")) return !method.contains("koth");
        return type.startsWith("net.minecraft.") && (method.equals("sendMessage") || method.equals("setOverlayMessage"));
    }

    /** Frames between a caller and the sound system: the walker looks past them to who asked for the sound. */
    private static boolean soundPlumbing(StackWalker.StackFrame frame) {
        String type = frame.getClassName();
        String method = frame.getMethodName();
        if (type.equals(KothCapture.class.getName()) || method.contains("kothStreamproof$")) return true;
        if (type.startsWith("java.") || type.startsWith("jdk.")) return true;
        if (type.startsWith("net.minecraft.client.sound.")) return !method.contains("koth");
        return type.startsWith("net.minecraft.") && method.startsWith("play");
    }

    private static void stopClientSounds() {
        if (!muteClientSounds()) return;
        var client = MinecraftClient.getInstance();
        var sounds = client == null ? null : client.getSoundManager();
        if (sounds == null) return;
        for (Identifier id : java.util.List.copyOf(sounds.getKeys())) {
            if (id.getNamespace().startsWith("koth")) sounds.stopSounds(id, null);
        }
    }

    // ---- window ------------------------------------------------------------------------------------------------

    /** Title back to vanilla while on; exclusive fullscreen becomes borderless while on and returns when off. */
    private static void refreshWindow() {
        var client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return;
        client.updateWindowTitle();
        var window = client.getWindow();
        boolean exclusive = GLFW.glfwGetWindowMonitor(window.getHandle()) != 0;
        if (window.isFullscreen() && exclusive == requested) {
            ((StreamproofWindowAccessor) (Object) window).koth$updateWindowRegion();
        }
    }

    /** {@code Window.updateWindowRegion} asks this before entering fullscreen. */
    public static boolean borderlessFullscreen() {
        return requested;
    }

    // ---- textures ----------------------------------------------------------------------------------------------

    private static void copyMainToPublic() {
        GpuTexture main = MinecraftClient.getInstance().getFramebuffer().getColorAttachment();
        if (!(main instanceof GlTexture)) throw new IllegalStateException("OpenGL framebuffer required");
        ensurePublic(main.getWidth(0), main.getHeight(0));
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            main, publicColor, 0, 0, 0, 0, 0, main.getWidth(0), main.getHeight(0));
        publicValid = true;
    }

    private static void ensurePublic(int width, int height) {
        if (publicColor != null && publicColor.getWidth(0) == width && publicColor.getHeight(0) == height) return;
        releasePublic();
        var device = RenderSystem.getDevice();
        publicColor = device.createTexture(() -> "KOTH streamproof public frame",
            GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING
                | GpuTexture.USAGE_RENDER_ATTACHMENT,
            TextureFormat.RGBA8, width, height, 1, 1);
        publicView = device.createTextureView(publicColor);
    }

    private static void drawOnPublic(Runnable draw) {
        swapIn();
        publicPass = true;
        try {
            draw.run();
        } finally {
            publicPass = false;
            swapOut();
        }
    }

    /** Points the main framebuffer at the public frame. Its depth buffer stays shared. */
    private static void swapIn() {
        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();
        var access = (StreamproofFramebufferAccessor) main;
        swappedColor = main.getColorAttachment();
        swappedView = main.getColorAttachmentView();
        access.koth$setColorAttachment(publicColor);
        access.koth$setColorAttachmentView(publicView);
    }

    private static void swapOut() {
        if (swappedColor == null) return;
        var access = (StreamproofFramebufferAccessor) MinecraftClient.getInstance().getFramebuffer();
        access.koth$setColorAttachment(swappedColor);
        access.koth$setColorAttachmentView(swappedView);
        swappedColor = null;
        swappedView = null;
    }

    private static void failed(Throwable failure) {
        publicPass = false;
        swapOut();
        requested = false;
        frameActive = false;
        restoreCursor();
        releaseSurfaces();
        status = "Could not start · see Minecraft log";
        LogUtils.getLogger().warn("KOTH Streamproof switched off", failure);
        refreshWindow();
    }

    private static void releasePublic() {
        if (publicView != null) publicView.close();
        if (publicColor != null) publicColor.close();
        publicView = null;
        publicColor = null;
        publicValid = false;
    }

    private static void releaseSurfaces() {
        if (overlay != null) {
            try {
                overlay.close();
            } catch (RuntimeException | LinkageError failure) {
                LogUtils.getLogger().warn("KOTH Streamproof: closing the overlay failed", failure);
            }
            overlay = null;
        }
        if (publicGui != null) {
            try {
                publicGui.close();
            } catch (Exception failure) {
                LogUtils.getLogger().warn("KOTH Streamproof: closing the public GUI renderer failed", failure);
            }
            publicGui = null;
        }
        releasePublic();
    }
}
