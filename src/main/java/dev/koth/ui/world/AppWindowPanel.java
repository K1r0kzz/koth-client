package dev.koth.ui.world;

import dev.koth.client.KothClient;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Another program's window (Spotify, a browser...) as a panel in the world, live, next to the World GUI or in front of
 * you. The crosshair is the pointer: clicks, the wheel and hovering go to the program. The bar under the panel moves
 * it (hold left click) and sizes it (wheel). Escape while pointing at it, or its key, closes it.
 *
 * Chromium-family apps (Spotify, Discord, other Electron and WebView2 apps) ignore clicks sent to their window, so KOTH
 * clicks through their local debugging port instead; when the app was started without it, the panel offers to restart
 * the app with it.
 */
public final class AppWindowPanel {
    private static final PanelSurface SURFACE = new PanelSurface("panel/app");
    private static final double DISTANCE = 2.0, HEIGHT = 1.55, REACH = 8, LEAVE = 24;
    /** Beside the dashboard panel: this many degrees to the right of where you look. */
    private static final double SIDE_DEGREES = 40;
    private static final String SPOTIFY = "Spotify";

    private static WindowCapture capture;
    private static ClientWorld world;
    private static final PanelPose POSE = new PanelPose();
    private static int pictureWidth, pictureHeight;
    private static long openedAt;

    private static boolean pointerOn, overBar, overButton;
    private static int pointerX = -1, pointerY = -1, sentX = -1, sentY = -1;
    private static int heldButton = -1;
    private static int lastClickButton = -1, pressCount = 1;
    private static long lastClickAt;

    /** Clicks for Chromium-family apps: the connection, the try in progress, and whether the restart button shows. */
    private static ChromiumControl control;
    private static CompletableFuture<ChromiumControl> connecting;
    private static long nextConnectAt, nextSizeAt;
    private static boolean controlMissing;
    /** For the open window: how it draws, and whether KOTH can restart it with clicks. */
    private static ChromiumControl.Engine engine = ChromiumControl.Engine.NATIVE;
    private static boolean canRestart;
    /** Programs KOTH already restarted for clicks (lower case): if clicks are still off, the app refuses them. */
    private static final java.util.Set<String> RESTARTED = new java.util.HashSet<>();
    private static volatile boolean restarting;
    /** Set while waiting for a program KOTH started (Spotify) to show its window, then the panel opens on it. */
    private static String waitingFor;
    private static long waitingUntil;
    private static double buttonHalfWidth;
    /** The next open takes the old panel's place (the same program came back after a restart). */
    private static boolean keepPlaceNext;

    private AppWindowPanel() {}

    public static boolean isOpen() {
        return capture != null;
    }

    public static boolean supported() {
        return WindowCapture.supported();
    }

    /** Labels of the programs that can be shown, Spotify first (offered even when it is closed: KOTH starts it). */
    public static java.util.List<String> choices() {
        java.util.List<String> labels = new java.util.ArrayList<>(WindowCapture.windows().stream().map(WindowCapture.AppWindow::label).toList());
        if (WindowCapture.find(SPOTIFY) == null && ChromiumControl.spotifyProgram() != null) labels.add(0, SPOTIFY + " (start it)");
        return labels;
    }

    /** Opens the program chosen by its label from {@link #choices()}. */
    public static boolean openLabel(String label) {
        if (label.equals(SPOTIFY + " (start it)")) return startSpotify();
        for (WindowCapture.AppWindow window : WindowCapture.windows()) {
            if (window.label().equals(label)) {
                open(window);
                return true;
            }
        }
        return false;
    }

    /** The app key: shows the last program again (starting Spotify if needed), or closes the panel. */
    public static void toggle() {
        if (capture != null) {
            close();
            return;
        }
        var settings = KothClient.settings();
        String program = settings == null || settings.preferences.worldApp.isBlank() ? SPOTIFY : settings.preferences.worldApp;
        WindowCapture.AppWindow window = WindowCapture.find(program);
        if (window != null) {
            open(window);
            return;
        }
        if (program.equalsIgnoreCase(SPOTIFY) && startSpotify()) return;
        if (settings != null) settings.notices.add("worldapp", "Open " + program + " first: the app panel shows an open program", false);
    }

    /** Starts Spotify with clicks on and opens the panel when its window appears. */
    private static boolean startSpotify() {
        if (!ChromiumControl.launchSpotify()) return false;
        waitingFor = SPOTIFY;
        waitingUntil = System.nanoTime() + 25_000_000_000L;
        notice("Starting Spotify...");
        return true;
    }

    static void open(WindowCapture.AppWindow window) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return;
        boolean keepPlace = keepPlaceNext || capture != null && capture.window.program().equalsIgnoreCase(window.program());
        keepPlaceNext = false;
        closeCapture();
        capture = new WindowCapture(window);
        world = client.world;
        openedAt = System.nanoTime();
        pictureWidth = pictureHeight = 0;
        heldButton = -1;
        sentX = sentY = -1;
        controlMissing = false;
        nextConnectAt = 0;
        engine = WindowCapture.engine(window.hwnd());
        canRestart = engine != ChromiumControl.Engine.NATIVE && ChromiumControl.launcher(window.program(), window.path()) != null;
        if (!keepPlace) {
            var camera = client.gameRenderer.getCamera();
            POSE.scale = 1;
            POSE.place(camera.getCameraPos(), camera.getYaw() + (DashboardHologram.isOpen() ? SIDE_DEGREES : 0), DISTANCE);
        }
        var settings = KothClient.settings();
        if (settings != null) {
            settings.preferences.worldApp = window.program();
            settings.save();
        }
    }

    public static void close() {
        closeCapture();
        waitingFor = null;
        keepPlaceNext = false;
    }

    private static void closeCapture() {
        WindowCapture open = capture;
        capture = null;
        world = null;
        heldButton = -1;
        pointerOn = overBar = overButton = false;
        POSE.grabbing = false;
        if (open != null) open.close();
        if (control != null) control.close();
        control = null;
        connecting = null;
    }

    private static boolean controlled() {
        WindowCapture open = capture;
        return open != null && engine != ChromiumControl.Engine.NATIVE;
    }

    public static void tick(MinecraftClient client) {
        if (waitingFor != null && !restarting) {
            WindowCapture.AppWindow appeared = System.nanoTime() > waitingUntil ? null : WindowCapture.find(waitingFor);
            if (System.nanoTime() > waitingUntil) {
                notice(waitingFor + " did not open");
                waitingFor = null;
            } else if (appeared != null && client.world != null) {
                waitingFor = null;
                open(appeared);
            }
        }
        WindowCapture open = capture;
        if (open == null) return;
        if (client.world == null || client.player == null || client.world != world
            || client.player.getEyePos().squaredDistanceTo(POSE.center) > LEAVE * LEAVE) {
            close();
            return;
        }
        if (open.status() == WindowCapture.Status.GONE) {
            // Restarting the app closes its window; the new one takes over the same place.
            // An app that just opened may swap a splash window for its main one (Discord): wait for that too.
            if (restarting || waitingFor != null || System.nanoTime() - openedAt < 30_000_000_000L) closeCaptureKeepPlace();
            else close();
            return;
        }
        if (controlled()) keepControl();
    }

    private static void closeCaptureKeepPlace() {
        WindowCapture open = capture;
        capture = null;
        if (open != null) open.close();
        if (control != null) control.close();
        control = null;
        connecting = null;
        if (open != null) waitingFor = open.window.program();
        waitingUntil = System.nanoTime() + 25_000_000_000L;
        keepPlaceNext = true;
    }

    /** Connects to the app's debugging port, again after it drops; marks it missing when the app has none. */
    private static void keepControl() {
        long now = System.nanoTime();
        if (control != null && !control.isOpen()) {
            control = null;
            nextConnectAt = now;
        }
        if (control != null) {
            if (now > nextSizeAt) {
                nextSizeAt = now + 2_000_000_000L;
                control.refreshSize();
            }
            return;
        }
        CompletableFuture<ChromiumControl> trying = connecting;
        if (trying != null) {
            if (!trying.isDone()) return;
            connecting = null;
            ChromiumControl made = trying.exceptionally(error -> null).join();
            if (made != null && capture != null) {
                control = made;
                controlMissing = false;
                return;
            }
            if (made != null) made.close();
            controlMissing = true;
            nextConnectAt = now + 3_000_000_000L;
            return;
        }
        WindowCapture open = capture;
        if (now >= nextConnectAt && open != null) {
            connecting = ChromiumControl.connect(ChromiumControl.port(open.window.program()), open.window.title());
        }
    }

    private static void notice(String text) {
        var settings = KothClient.settings();
        if (settings != null) settings.notices.add("worldapp", text, false);
    }

    // ---- drawing ----

    public static void renderWorld(WorldRenderContext context) {
        WindowCapture open = capture;
        if (open == null) return;
        MatrixStack matrices = context.matrices();
        if (matrices == null || !(context.consumers() instanceof VertexConsumerProvider.Immediate immediate)) return;
        open.take((rgba, w, h) -> {
            SURFACE.upload(rgba, w, h);
            pictureWidth = w;
            pictureHeight = h;
        });
        POSE.baseHeight = HEIGHT;
        POSE.baseWidth = pictureHeight > 0 ? HEIGHT * pictureWidth / pictureHeight : HEIGHT * 16 / 10.0;
        MinecraftClient client = MinecraftClient.getInstance();
        updatePointer(client);
        Vec3d camera = context.worldState().cameraRenderState.pos;
        float in = (float)Math.clamp((System.nanoTime() - openedAt) / 220_000_000.0, 0, 1);
        float ease = 1 - (1 - in) * (1 - in) * (1 - in);
        double grow = .94 + .06 * ease;
        Vec3d origin = POSE.center.subtract(camera);
        if (SURFACE.ready() && pictureHeight > 0) {
            RenderLayer panel = SURFACE.layer();
            // Uploaded pictures are top row first: the top of the panel is v = 0.
            PanelSurface.quad(immediate.getBuffer(panel), matrices.peek(), origin, POSE.right.multiply(POSE.width() * grow / 2),
                POSE.up.multiply(POSE.height() * grow / 2), 0, Math.round(255 * ease));
            immediate.draw(panel);
        }
        POSE.drawBar(immediate, matrices.peek(), camera, 0, barY(), overBar, ease);
        String note = restarting ? "Restarting " + open.window.program() + "..." : switch (open.status()) {
            case STARTING -> pictureHeight > 0 ? null : "Opening " + open.window.program() + "...";
            case MINIMIZED -> open.window.program() + " is minimized: restore it to see it live";
            case GONE -> open.window.program() + " was closed";
            case LIVE -> null;
        };
        double noteY = barY() - .1;
        if (note != null) {
            POSE.drawText(matrices, immediate, camera, 0, noteY, note, false, .0055f);
            noteY -= .1;
        }
        buttonHalfWidth = 0;
        if (controlled() && controlMissing && !restarting) {
            String program = open.window.program();
            boolean refused = RESTARTED.contains(program.toLowerCase(Locale.ROOT));
            if (refused && System.nanoTime() - openedAt > 12_000_000_000L) {
                POSE.drawText(matrices, immediate, camera, 0, buttonY(), program + " does not let KOTH click in it: wheel and hover only",
                    false, .0055f);
            } else if (!refused && canRestart) {
                buttonHalfWidth = POSE.drawText(matrices, immediate, camera, 0, buttonY(),
                    "Clicks off: click here to restart " + program + " with clicks", overButton, .0055f);
            } else if (!refused) {
                POSE.drawText(matrices, immediate, camera, 0, buttonY(), "KOTH cannot click in " + program + ": wheel and hover only",
                    false, .0055f);
            }
        }
    }

    private static double barY() {
        return -POSE.height() / 2 - PanelPose.BAR_GAP;
    }

    private static double buttonY() {
        return barY() - .13;
    }

    // ---- pointer ----

    private static void updatePointer(MinecraftClient client) {
        pointerOn = overBar = overButton = false;
        WindowCapture open = capture;
        if (open == null || client.currentScreen != null) return;
        var camera = client.gameRenderer.getCamera();
        Vec3d origin = camera.getCameraPos();
        Vec3d direction = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());
        if (POSE.grabbing) {
            POSE.drag(origin, direction);
            overBar = true;
            return;
        }
        double[] local = POSE.local(origin, direction, REACH);
        overBar = POSE.overBar(local, 0, barY());
        overButton = local != null && buttonHalfWidth > 0 && Math.abs(local[0]) <= buttonHalfWidth && Math.abs(local[1] - buttonY()) <= .05;
        double[] uv = POSE.uv(local);
        if (uv == null || pictureHeight <= 0 || overBar) return;
        pointerOn = true;
        pointerX = (int)Math.min(pictureWidth - 1, uv[0] * pictureWidth);
        pointerY = (int)Math.min(pictureHeight - 1, uv[1] * pictureHeight);
        // Hover: the program sees the pointer move (a few pixels at a time, not every frame).
        if (Math.abs(pointerX - sentX) + Math.abs(pointerY - sentY) >= 2) {
            sentX = pointerX;
            sentY = pointerY;
            if (control != null) control.mouse("mouseMoved", pointerX, pointerY, pictureWidth, pictureHeight, cdpButton(heldButton), cdpButtons(), 0, 0);
            else open.mouse(WindowCapture.WM_MOUSEMOVE, heldKeys(), pointerX, pointerY, 0);
        }
    }

    private static int heldKeys() {
        return switch (heldButton) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> WindowCapture.MK_LBUTTON;
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> WindowCapture.MK_RBUTTON;
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> WindowCapture.MK_MBUTTON;
            default -> 0;
        };
    }

    private static String cdpButton(int button) {
        return switch (button) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> "left";
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> "right";
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> "middle";
            default -> "none";
        };
    }

    /** The held buttons as the DevTools bit mask (left 1, right 2, middle 4). */
    private static int cdpButtons() {
        return switch (heldButton) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> 1;
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> 2;
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> 4;
            default -> 0;
        };
    }

    // ---- input; true = the game does not see it ----

    private static boolean interactive() {
        MinecraftClient client = MinecraftClient.getInstance();
        return capture != null && client.currentScreen == null && client.player != null;
    }

    public static boolean mouseButton(MouseInput input, int action) {
        WindowCapture open = capture;
        if (!interactive()) return false;
        int button = input.button();
        if (action == GLFW.GLFW_PRESS) {
            if (heldButton >= 0 || POSE.grabbing) return true;
            if (overBar && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
                double[] local = POSE.local(camera.getCameraPos(), Vec3d.fromPolar(camera.getPitch(), camera.getYaw()), REACH);
                if (local != null) POSE.startGrab(local);
                return true;
            }
            if (overButton && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                restartForClicks();
                return true;
            }
            if (!pointerOn) return false;
            int down = switch (button) {
                case GLFW.GLFW_MOUSE_BUTTON_LEFT -> WindowCapture.WM_LBUTTONDOWN;
                case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> WindowCapture.WM_RBUTTONDOWN;
                case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> WindowCapture.WM_MBUTTONDOWN;
                default -> 0;
            };
            if (down == 0) return false;
            long now = System.nanoTime();
            int clicks = button == lastClickButton && now - lastClickAt < 400_000_000L ? 2 : 1;
            lastClickButton = button;
            lastClickAt = now;
            pressCount = clicks;
            heldButton = button;
            if (control != null) {
                control.mouse("mouseMoved", pointerX, pointerY, pictureWidth, pictureHeight, "none", 0, 0, 0);
                control.mouse("mousePressed", pointerX, pointerY, pictureWidth, pictureHeight, cdpButton(button), cdpButtons(), clicks, 0);
            } else {
                open.mouse(WindowCapture.WM_MOUSEMOVE, 0, pointerX, pointerY, 0);
                open.mouse(down, heldKeys(), pointerX, pointerY, 0);
            }
            return true;
        }
        if (action == GLFW.GLFW_RELEASE) {
            if (POSE.grabbing && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                POSE.grabbing = false;
                return true;
            }
            if (button != heldButton) return false;
            heldButton = -1;
            if (control != null) {
                control.mouse("mouseReleased", pointerX, pointerY, pictureWidth, pictureHeight, cdpButton(button), 0, pressCount, 0);
            } else {
                int up = switch (button) {
                    case GLFW.GLFW_MOUSE_BUTTON_LEFT -> WindowCapture.WM_LBUTTONUP;
                    case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> WindowCapture.WM_RBUTTONUP;
                    default -> WindowCapture.WM_MBUTTONUP;
                };
                open.mouse(up, 0, pointerX, pointerY, 0);
            }
            return true;
        }
        return false;
    }

    public static boolean scroll(double horizontal, double vertical) {
        WindowCapture open = capture;
        if (!interactive() || vertical == 0) return false;
        if (POSE.grabbing) {
            POSE.push(-vertical);
            return true;
        }
        if (overBar) {
            POSE.resize(vertical);
            return true;
        }
        if (!pointerOn) return false;
        if (control != null) control.mouse("mouseWheel", pointerX, pointerY, pictureWidth, pictureHeight, "none", cdpButtons(), 0, -vertical * 120);
        else open.mouse(WindowCapture.WM_MOUSEWHEEL, heldKeys(), pointerX, pointerY, (int)Math.round(vertical * 120));
        return true;
    }

    /** Escape while pointing at the panel closes it. */
    public static boolean key(int action, KeyInput input) {
        if (!interactive() || !(pointerOn || overBar) || action != GLFW.GLFW_PRESS || input.key() != GLFW.GLFW_KEY_ESCAPE) return false;
        close();
        return true;
    }

    /** The panel's button: the app again, now with clicks (it closes first; Spotify's music stops for a moment). */
    private static void restartForClicks() {
        WindowCapture open = capture;
        if (restarting || open == null) return;
        String program = open.window.program(), path = open.window.path();
        ChromiumControl.Engine how = engine;
        restarting = true;
        RESTARTED.add(program.toLowerCase(Locale.ROOT));
        notice("Restarting " + program + " with clicks on...");
        Thread worker = new Thread(() -> {
            try {
                if (!ChromiumControl.restart(program, path, how)) notice("Could not restart " + program);
            } finally {
                restarting = false;
            }
        }, "KOTH app restart");
        worker.setDaemon(true);
        worker.start();
        waitingFor = program;
        waitingUntil = System.nanoTime() + 30_000_000_000L;
    }

    /** For the developer check. */
    public static String debugState() {
        WindowCapture open = capture;
        return open == null ? "closed waiting=" + waitingFor : open.window.label() + " status=" + open.status() + " picture=" + pictureWidth + "x"
            + pictureHeight + " pointerOn=" + pointerOn + " at=" + pointerX + "," + pointerY + " bar=" + overBar
            + " control=" + (control != null) + " missing=" + controlMissing + " center=" + String.format(Locale.ROOT, "%.2f,%.2f,%.2f",
            POSE.center.x, POSE.center.y, POSE.center.z) + " scale=" + String.format(Locale.ROOT, "%.2f", POSE.scale);
    }

    /** For the developer check: {yaw, pitch} that look at a point of the picture (fractions, v down). */
    public static float[] debugAim(double u, double v) {
        Vec3d eye = MinecraftClient.getInstance().gameRenderer.getCamera().getCameraPos();
        Vec3d point = POSE.center.add(POSE.right.multiply((u - .5) * POSE.width())).add(POSE.up.multiply((.5 - v) * POSE.height()));
        Vec3d to = point.subtract(eye);
        float yaw = (float)Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float)Math.toDegrees(-Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
        return new float[] {yaw, pitch};
    }

    /** For the developer check: press on the bar, look elsewhere, let go. */
    public static void debugGrab(double yawDelta) {
        var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vec3d origin = camera.getCameraPos();
        double[] local = POSE.local(origin, Vec3d.fromPolar(camera.getPitch(), camera.getYaw()), REACH);
        if (local == null) return;
        POSE.startGrab(local);
        POSE.drag(origin, Vec3d.fromPolar(camera.getPitch(), camera.getYaw() + (float)yawDelta));
        POSE.grabbing = false;
    }
}
