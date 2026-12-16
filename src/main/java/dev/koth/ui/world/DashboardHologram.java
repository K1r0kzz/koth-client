package dev.koth.ui.world;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.koth.client.KothClient;
import dev.koth.config.KothSettings;
import dev.koth.ui.screen.DashboardBase;
import dev.koth.ui.screen.KothDashboard;
import dev.koth.module.KothRuntimeModules;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The Dashboard as a panel floating in the world. Each frame the dashboard is drawn into its own texture (the same
 * picture it would show on screen), and that texture is put on a quad in front of where you stood when you opened it.
 * You keep moving and looking around; the crosshair is the pointer: click, drag and scroll on the panel like a mouse.
 * Keys only go to the panel while it waits for text or a key (search, renaming, key binds) and for Escape.
 */
public final class DashboardHologram {
    private static final Logger LOG = LoggerFactory.getLogger("KOTH");
    private static final PanelSurface SURFACE = new PanelSurface("panel/dashboard");
    /** Blocks between your eyes and the panel when it opens. */
    private static final double DISTANCE = 2.15;
    /** Height in blocks of the whole picture (the dashboard window covers about two thirds of it). */
    private static final double HEIGHT = 2.25;
    /** Farthest the crosshair reaches the panel, and how far you may walk away before it closes. */
    private static final double REACH = 8, LEAVE = 24;
    /** Render targets are bottom-up: the top of the picture is v = 1. */
    private static final boolean TOP_IS_V1 = true;

    private static KothDashboard dashboard;
    private static ClientWorld world;
    /** Where the panel is; its bar (under the dashboard window) moves and sizes it. */
    private static final PanelPose POSE = new PanelPose();
    private static long openedAt;
    private static long lastToggleAt;

    private static MipFramebuffer target;
    /** Set only while the GUI renderer draws the dashboard: GuiRendererHologramMixin sends it into the texture. */
    private static Framebuffer drawing;

    private static boolean pointerOn, pointerOwned, overBar;
    private static double pointerX, pointerY, dragX, dragY;
    private static int heldButton = -1;
    private static int lastClickButton = -1;
    private static long lastClickAt;

    private DashboardHologram() {}

    public static boolean isOpen() {
        return dashboard != null;
    }

    /** The open key: opens the panel in front of you, or closes it when it is already open. */
    public static void toggle(KothSettings settings) {
        // One key press can reach here twice (the KOTH key binding and the module engine's GUI bind both open the
        // GUI); a second toggle within 300 ms is the same press and must not close what it just opened.
        long now = System.nanoTime();
        if (lastToggleAt != 0 && now - lastToggleAt < 300_000_000L) return;
        lastToggleAt = now;
        if (dashboard != null) {
            dashboard.close();
            return;
        }
        open(settings);
    }

    public static void open(KothSettings settings) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null || settings == null || KothClient.catalog() == null) return;
        if (dashboard != null) closed(dashboard);
        KothDashboard opened = new KothDashboard(settings, KothRuntimeModules.catalog(KothClient.catalog()), null);
        opened.markHologram();
        Window window = client.getWindow();
        opened.init(window.getScaledWidth(), window.getScaledHeight());
        dashboard = opened;
        world = client.world;
        openedAt = System.nanoTime();
        place(client);
        heldButton = -1;
        pointerOn = pointerOwned = overBar = false;
        POSE.grabbing = false;
    }

    /** Puts the panel straight ahead of the camera at eye height, facing you. */
    private static void place(MinecraftClient client) {
        var camera = client.gameRenderer.getCamera();
        POSE.scale = 1;
        POSE.baseHeight = HEIGHT;
        POSE.place(camera.getCameraPos(), camera.getYaw(), DISTANCE);
    }

    /** Closes the panel from outside (another GUI opened, world left). */
    public static void close() {
        if (dashboard != null) closed(dashboard);
    }

    /** The dashboard finished closing (its close animation is over). */
    public static void closed(KothDashboard which) {
        if (which != dashboard) return;
        dashboard = null;
        world = null;
        heldButton = -1;
        pointerOn = pointerOwned = overBar = false;
        POSE.grabbing = false;
        try {
            which.removed();
        } catch (RuntimeException error) {
            LOG.warn("World GUI close failed", error);
        }
    }

    /** Opens the screen Dashboard instead (from the panel's Switch GUI menu). */
    public static void switchToScreen(KothSettings settings) {
        settings.preferences.worldGui = false;
        settings.save();
        close();
        KothClient.openDashboard(null);
    }

    /** Opens the panel instead of the screen Dashboard (from the screen's Switch GUI menu). */
    public static void switchToWorld(KothSettings settings) {
        settings.preferences.worldGui = true;
        settings.save();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return;
        client.setScreen(null);
        open(settings);
    }

    public static void tick(MinecraftClient client) {
        KothDashboard shown = dashboard;
        if (shown == null) return;
        if (client.world == null || client.player == null || client.world != world
            || client.currentScreen instanceof DashboardBase
            || client.player.getEyePos().squaredDistanceTo(POSE.center) > LEAVE * LEAVE) {
            close();
            return;
        }
        guard(shown::tick);
    }

    // ---- drawing ----

    /** The framebuffer the GUI renderer draws into right now, or null for the screen. */
    public static Framebuffer drawingTarget() {
        return drawing;
    }

    /** Draws the dashboard into the panel texture; runs every frame before the world is drawn. */
    public static void renderTexture(GuiRenderer renderer, GuiRenderState state, FogRenderer fog, float delta) {
        KothDashboard shown = dashboard;
        if (shown == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) {
            close();
            return;
        }
        Window window = client.getWindow();
        int fbW = Math.max(1, window.getFramebufferWidth()), fbH = Math.max(1, window.getFramebufferHeight());
        ensureTarget(client, fbW, fbH);
        POSE.baseHeight = HEIGHT;
        POSE.baseWidth = HEIGHT * fbW / fbH;
        int scaledW = window.getScaledWidth(), scaledH = window.getScaledHeight();
        if (shown.width != scaledW || shown.height != scaledH) shown.resize(scaledW, scaledH);
        updatePointer(client, shown);
        if (heldButton >= 0 && (pointerX != dragX || pointerY != dragY)) {
            double dx = pointerX - dragX, dy = pointerY - dragY;
            dragX = pointerX;
            dragY = pointerY;
            guard(() -> shown.mouseDragged(new Click(pointerX, pointerY, new MouseInput(heldButton, 0)), dx, dy));
        }
        int mouseX = pointerOn ? (int)pointerX : -10_000, mouseY = pointerOn ? (int)pointerY : -10_000;
        state.clear();
        try {
            shown.renderWithTooltip(new DrawContext(client, state, mouseX, mouseY), mouseX, mouseY, delta);
            if (dashboard != shown) return;
            RenderSystem.getDevice().createCommandEncoder()
                .clearColorAndDepthTextures(target.getColorAttachment(), 0, target.getDepthAttachment(), 1.0);
            drawing = target;
            renderer.render(fog.getFogBuffer(FogRenderer.FogType.NONE));
            drawing = null;
            PanelSurface.generateMips(target.getColorAttachment());
        } catch (RuntimeException error) {
            LOG.warn("World GUI render failed; closing it", error);
            close();
        } finally {
            drawing = null;
            state.clear();
        }
    }

    private static void ensureTarget(MinecraftClient client, int w, int h) {
        if (target == null) target = new MipFramebuffer("KOTH world GUI", w, h);
        else if (target.textureWidth != w || target.textureHeight != h) target.resize(w, h);
        SURFACE.show(target.getColorAttachment(), target.sampledView());
    }

    /** Draws the panel quad in the world (after the main world pass). */
    public static void renderWorld(WorldRenderContext context) {
        if (dashboard == null || target == null) return;
        MatrixStack matrices = context.matrices();
        if (matrices == null || !(context.consumers() instanceof VertexConsumerProvider.Immediate immediate)) return;
        Vec3d camera = context.worldState().cameraRenderState.pos;
        // Opening: the panel grows in from 94% and fades in over 220 ms.
        float in = (float)Math.clamp((System.nanoTime() - openedAt) / 220_000_000.0, 0, 1);
        float ease = 1 - (1 - in) * (1 - in) * (1 - in);
        double scale = .94 + .06 * ease;
        int alpha = Math.round(255 * ease);
        Vec3d halfRight = POSE.right.multiply(POSE.width() * scale / 2), halfUp = POSE.up.multiply(POSE.height() * scale / 2);
        if (!SURFACE.ready()) return;
        RenderLayer panel = SURFACE.layer();
        PanelSurface.quad(immediate.getBuffer(panel), matrices.peek(), POSE.center.subtract(camera), halfRight, halfUp,
            TOP_IS_V1 ? 1 : 0, alpha);
        immediate.draw(panel);
        double[] bar = bar();
        POSE.drawBar(immediate, matrices.peek(), camera, bar[0], bar[1], overBar, ease);
    }

    /** The grab bar's centre in blocks from the panel centre: under the dashboard window. */
    private static double[] bar() {
        KothDashboard shown = dashboard;
        float[] frame = shown == null ? null : shown.hologramFrame();
        if (frame == null) return new double[] {0, -POSE.height() / 2 - PanelPose.BAR_GAP};
        return new double[] {((frame[0] + frame[2]) / 2 - .5) * POSE.width(), (.5 - frame[3]) * POSE.height() - PanelPose.BAR_GAP};
    }

    /** Where the panel is, for placing an app panel beside it: centre, right axis, half width. */
    static Vec3d center() {
        return POSE.center;
    }

    static Vec3d right() {
        return POSE.right;
    }

    static double halfWidth() {
        return POSE.width() / 2;
    }

    // ---- pointer ----

    /** Where the crosshair ray meets the panel, in the dashboard's (GUI-scaled) coordinates. */
    private static void updatePointer(MinecraftClient client, KothDashboard shown) {
        pointerOn = pointerOwned = overBar = false;
        if (client.currentScreen != null) return;
        var camera = client.gameRenderer.getCamera();
        Vec3d origin = camera.getCameraPos();
        Vec3d direction = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
        if (POSE.grabbing) {
            POSE.drag(origin, direction);
            overBar = true;
            return;
        }
        double[] local = POSE.local(origin, direction, REACH);
        double[] bar = bar();
        overBar = POSE.overBar(local, bar[0], bar[1]);
        double[] uv = POSE.uv(local);
        if (uv == null || overBar) return;
        pointerX = uv[0] * shown.width;
        pointerY = uv[1] * shown.height;
        pointerOn = true;
        pointerOwned = shown.hologramOwns(pointerX, pointerY);
    }

    /** For the developer check: press on the bar, look {@code yawDelta} degrees aside, let go. */
    public static void debugGrab(double yawDelta) {
        var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d origin = camera.getCameraPos();
        double[] local = POSE.local(origin, Vec3d.fromPolar(camera.getPitch(), camera.getYaw()), REACH);
        if (local == null) return;
        POSE.startGrab(local);
        POSE.drag(origin, Vec3d.fromPolar(camera.getPitch(), camera.getYaw() + (float)yawDelta));
        POSE.grabbing = false;
    }

    /** For the developer check: where the crosshair is on the panel. */
    public static String debugState() {
        return "open=" + (dashboard != null) + " pointerOn=" + pointerOn + " owned=" + pointerOwned + " bar=" + overBar
            + " center=" + String.format(java.util.Locale.ROOT, "%.2f,%.2f,%.2f", POSE.center.x, POSE.center.y, POSE.center.z)
            + " scale=" + String.format(java.util.Locale.ROOT, "%.2f", POSE.scale)
            + " at=" + Math.round(pointerX) + "," + Math.round(pointerY) + " held=" + heldButton;
    }

    // ---- input (from HologramMouseMixin / HologramKeyboardMixin); true = the game does not see it ----

    private static boolean interactive() {
        MinecraftClient client = MinecraftClient.getInstance();
        return dashboard != null && client.currentScreen == null && client.player != null;
    }

    public static boolean mouseButton(MouseInput input, int action) {
        KothDashboard shown = dashboard;
        if (!interactive()) return false;
        int button = input.button();
        if (action == GLFW.GLFW_PRESS) {
            if (POSE.grabbing) return true;
            if (overBar && heldButton < 0 && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
                double[] local = POSE.local(camera.getCameraPos(), Vec3d.fromPolar(camera.getPitch(), camera.getYaw()), REACH);
                if (local != null) POSE.startGrab(local);
                return true;
            }
            if (!pointerOwned || heldButton >= 0) return heldButton >= 0;
            long now = System.nanoTime();
            boolean twice = button == lastClickButton && now - lastClickAt < 250_000_000L;
            lastClickButton = button;
            lastClickAt = now;
            heldButton = button;
            dragX = pointerX;
            dragY = pointerY;
            guard(() -> shown.mouseClicked(new Click(pointerX, pointerY, input), twice));
            return true;
        }
        if (action == GLFW.GLFW_RELEASE && POSE.grabbing && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            POSE.grabbing = false;
            return true;
        }
        if (action == GLFW.GLFW_RELEASE && button == heldButton) {
            heldButton = -1;
            guard(() -> shown.mouseReleased(new Click(pointerX, pointerY, input)));
            return true;
        }
        return false;
    }

    public static boolean scroll(double horizontal, double vertical) {
        KothDashboard shown = dashboard;
        if (!interactive()) return false;
        if (POSE.grabbing) {
            POSE.push(-vertical);
            return true;
        }
        if (overBar) {
            POSE.resize(vertical);
            return true;
        }
        if (!pointerOwned) return false;
        guard(() -> shown.mouseScrolled(pointerX, pointerY, horizontal, vertical));
        return true;
    }

    public static boolean key(int action, KeyInput input) {
        KothDashboard shown = dashboard;
        if (!interactive()) return false;
        boolean typing = shown.wantsKeyboard();
        if (action == GLFW.GLFW_RELEASE) {
            // Releases always reach the game too, so no movement key stays held.
            if (typing) guard(() -> shown.keyReleased(input));
            return false;
        }
        if (typing || input.key() == GLFW.GLFW_KEY_ESCAPE) {
            guard(() -> shown.keyPressed(input));
            return true;
        }
        return false;
    }

    public static boolean character(CharInput input) {
        KothDashboard shown = dashboard;
        if (!interactive() || !shown.wantsKeyboard()) return false;
        guard(() -> shown.charTyped(input));
        return true;
    }

    private static void guard(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException error) {
            LOG.warn("World GUI input failed", error);
        }
    }
}
