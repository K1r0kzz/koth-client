package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import com.google.gson.JsonElement;
import dev.koth.client.KothClient;
import dev.koth.config.KothSettings;
import dev.koth.hud.KothHud;
import dev.koth.hud.KothHud.Widget;
import dev.koth.hud.pill.PillHud;
import dev.koth.hud.pill.PillKit;
import dev.koth.hud.pill.PillMusic;
import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothTypography;
import dev.koth.ui.KothUiScale;
import dev.koth.ui.KothUiSounds;
import dev.koth.ui.screen.KothDashboard;
import dev.koth.ui.screen.KothDropdownGui;
import dev.koth.ui.screen.KothOrbitGui;
import dev.koth.ui.screen.KothPvpGui;
import dev.koth.ui.world.GuiShot;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.FlatteningPathIterator;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Setup wizard, laid out like a phone's setup assistant in light mode: a handwritten "hello" first, then one question
 * per page, each with a light grey picture band on top (the answer, live), a bold title and a grey line under it, the
 * controls, and one Continue button at the bottom. Pages push in from the side. The pages: the look (theme and
 * typeface), the layout, the HUD and the menu key; the last ends when you press that key, with a short welcome before
 * KOTH opens. The GUIs in the pictures are the real ones, drawn off screen (GuiShot) in the theme being picked. Reduce Motion sits behind the accessibility button at the top right. On a first run the effects are set
 * for this PC's graphics. Every choice applies at once; Esc or Set Up Later leaves at any time. Laid out on a 1920x1080
 * canvas scaled to fit the window.
 */
public final class KothSetupWizard extends Screen {
    private static final String NIGHT = "setup/night.jpg", SILK = "setup/silk.jpg", WORLD = "hud/world.png";
    private static final int P_HELLO = 0, P_LOOK = 1, P_LAYOUT = 2, P_HUD = 3, P_KEY = 4;
    /** Pages, the greeting included. */
    public static final int STEP_COUNT = 5;

    private static final String[] STYLES = dev.koth.KothEdition.PVP
        ? new String[]{"PvP", "Dashboard", "Dropdown", "Orbit"} : new String[]{"Dashboard", "Dropdown", "Orbit", "PvP"};
    private static final Map<String, String> STYLE_TEXT = Map.of(
        "Dashboard", "A window with your categories on the left and a card for each module.",
        "Dropdown", "A column for each category. Drag them anywhere on the screen.",
        "Orbit", "Categories on a ring you turn with the scroll wheel.",
        "PvP", "A compact window with large cards and an icon sidebar.");
    private static final String[] QUALITY = {"Performance", "Balanced", "Ultra"};

    private static final Widget[] HUD_PICKS = {Widget.ISLAND, Widget.STATUS, Widget.NETWORK, Widget.FPS, Widget.COORDINATES,
        Widget.MEDIA, Widget.RADAR, Widget.KEYSTROKES, Widget.KEYS, Widget.INVENTORY, Widget.TARGET, Widget.ARMOR,
        Widget.EFFECTS, Widget.TOTEMS, Widget.COOLDOWNS, Widget.NOTIFICATIONS};
    private static final String[] HUD_PRESETS = {"Minimal", "PvP", "Everything"};
    private static final List<Set<Widget>> PRESET_SETS = List.of(
        EnumSet.of(Widget.ISLAND, Widget.FPS, Widget.COORDINATES, Widget.NOTIFICATIONS),
        EnumSet.of(Widget.ISLAND, Widget.FPS, Widget.COORDINATES, Widget.TARGET, Widget.ARMOR, Widget.EFFECTS, Widget.TOTEMS,
            Widget.COOLDOWNS, Widget.KEYSTROKES, Widget.NOTIFICATIONS),
        EnumSet.copyOf(Arrays.asList(HUD_PICKS)));

    /** What sits in the hotbar of the HUD page's game screen. */
    private static final net.minecraft.item.Item[] KIT = {Items.NETHERITE_SWORD, Items.ENDER_PEARL, Items.OBSIDIAN, Items.END_CRYSTAL,
        Items.GOLDEN_APPLE, Items.NETHERITE_PICKAXE, Items.RESPAWN_ANCHOR, Items.GLOWSTONE, Items.TOTEM_OF_UNDYING};

    private static final float CW = 1920, CH = 1080;
    private static final int CX = 960;
    /** The grey picture band on top of each page, and the text column under it. */
    private static final int BAND_H = 520, COL_X = 580, COL_W = 760, TITLE_Y = 566, BODY_Y = 624, CONTROLS_Y = 702;
    private static final int BUTTON_Y = 912, BUTTON_H = 68, LATER_Y = 1004;
    /** The HUD page's game screen, in the HUD's own units. */
    private static final int HUD_W = 800, HUD_H = 450;
    private static final long STEP_NS = 520_000_000L, CLOSE_NS = 320_000_000L, FINALE_NS = 1_750_000_000L;
    private static final long HELLO_DELAY_NS = 350_000_000L, HELLO_NS = 3_100_000_000L;

    private static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF000000;
    private static final int LABEL = 0xFF1D1D1F, SECONDARY = 0xFF8A8A8E, BLUE = 0xFF007AFF, BLUE_HOVER = 0xFF0068DB;
    private static final int BAND = 0xFFF2F2F7, TRACK = 0xFFEEEEF0, RING = 0xFFC7C7CC, GREEN = 0xFF34C759, OFF = 0xFFE9E9EB;
    private static final int CREAM = 0xFFFFF8EC, BEZEL = 0xFF0A0A0C;

    /** The handwritten "hello", as one continuous monoline stroke in a 410x210 box. */
    private static final float HELLO_STROKE = 7.4f, HELLO_W = 410, HELLO_H = 210, HELLO_CX = 201, HELLO_CY = 104;
    /** Its curves, in writing order: two control points and an end point each. */
    private static final float[] HELLO = {
        25.5f, 180.2f, 34.2f, 174.4f, 42.8f, 166,  55, 154.1f, 67.2f, 137, 78, 120,  89.3f, 102.2f, 99.3f, 84.6f, 106.8f, 66,
        112.9f, 51, 117.5f, 35.3f, 112.8f, 26,  110, 20.5f, 104.1f, 17.3f, 99.2f, 19,  92.7f, 21.3f, 88, 32.6f, 84.2f, 44,
        78.7f, 60.5f, 74.9f, 77.2f, 71.2f, 94,  67.5f, 110.8f, 63.8f, 127.6f, 60.2f, 144,  56.8f, 159.6f, 53.4f, 174.8f, 50, 190,
        53.7f, 179.5f, 57.4f, 169.1f, 63.4f, 158,  69.3f, 147.2f, 77.4f, 135.7f, 86.6f, 132,  93.2f, 129.3f, 100.4f, 130.7f, 104, 135,
        108, 139.8f, 107.4f, 148.4f, 105.8f, 156,  104.3f, 163.2f, 102, 169.6f, 102.8f, 176,  103.6f, 181.9f, 107.1f, 187.9f, 112.2f, 189,
        117.7f, 190.2f, 125, 185.9f, 131.8f, 181,  140.3f, 174.9f, 148, 167.8f, 155.8f, 161,  162.3f, 155.3f, 168.8f, 149.7f, 170.4f, 143,
        171.8f, 137.3f, 169.6f, 130.8f, 165.2f, 129,  161, 127.3f, 154.8f, 129.8f, 150.2f, 134,  144.2f, 139.5f, 140.7f, 147.7f, 138.8f, 156,
        136.8f, 164.6f, 136.4f, 173.3f, 140, 180,  143.3f, 186.1f, 150, 190.5f, 157, 190,  164.9f, 189.4f, 173.2f, 182.5f, 181.2f, 174,
        193.1f, 161.3f, 204.2f, 145.2f, 214.4f, 128,  225.6f, 109.2f, 235.6f, 89, 243, 70,  248.8f, 55.2f, 252.9f, 41, 250, 30,
        248.2f, 23.1f, 243.5f, 17.4f, 238.4f, 18,  232.7f, 18.6f, 226.4f, 27, 221.8f, 36,  214.6f, 50, 211.2f, 65.3f, 207.6f, 82,
        203.5f, 101.1f, 199, 122, 195, 140,  192, 153.6f, 189.3f, 165.6f, 191.8f, 176,  193.5f, 183.2f, 197.7f, 189.7f, 203, 190,
        208.6f, 190.3f, 215.4f, 183.6f, 222.8f, 176,  236, 162.5f, 251.3f, 146, 263.4f, 128,  275.9f, 109.4f, 284.9f, 89.1f, 292, 70,
        297.5f, 55.1f, 301.9f, 41, 299, 30,  297.2f, 23.1f, 292.5f, 17.4f, 287.4f, 18,  281.7f, 18.6f, 275.4f, 27, 270.8f, 36,
        263.6f, 50, 260.2f, 65.3f, 256.6f, 82,  252.4f, 101.1f, 247.9f, 121.9f, 244, 140,  241.1f, 153.7f, 238.5f, 165.8f, 240.8f, 176,
        242.4f, 183.1f, 246.4f, 189.3f, 252, 190,  257.5f, 190.7f, 264.6f, 186.2f, 270.8f, 181,  278.1f, 174.9f, 284, 167.8f, 289, 160,
        293.9f, 152.4f, 297.8f, 144.1f, 304.4f, 138,  310.5f, 132.3f, 318.9f, 128.5f, 326.2f, 129,  333.6f, 129.5f, 339.8f, 134.5f, 342.8f, 141,
        346, 147.9f, 345.7f, 156.5f, 342, 165,  338.1f, 174.1f, 330.2f, 183.1f, 321.6f, 187,  314, 190.5f, 305.7f, 190.1f, 299.8f, 186,
        293.1f, 181.4f, 289.3f, 172.2f, 290.4f, 163,  291.4f, 154.1f, 297, 145.3f, 304.2f, 139,  311, 133, 319.2f, 129.3f, 327.2f, 129,
        335.7f, 128.7f, 343.9f, 132.4f, 352.6f, 132,  361.6f, 131.6f, 371.1f, 126.8f, 380.6f, 122};
    private static final float[] HELLO_X, HELLO_Y, HELLO_AT;
    private static final float HELLO_LENGTH;

    static {
        var points = new ArrayList<float[]>();
        var it = new FlatteningPathIterator(helloPath().getPathIterator(null), .15);
        float[] c = new float[6];
        while (!it.isDone()) {
            it.currentSegment(c);
            points.add(new float[]{c[0], c[1]});
            it.next();
        }
        HELLO_X = new float[points.size()];
        HELLO_Y = new float[points.size()];
        HELLO_AT = new float[points.size()];
        float length = 0;
        for (int i = 0; i < points.size(); i++) {
            HELLO_X[i] = points.get(i)[0];
            HELLO_Y[i] = points.get(i)[1];
            if (i > 0) length += (float) Math.hypot(HELLO_X[i] - HELLO_X[i - 1], HELLO_Y[i] - HELLO_Y[i - 1]);
            HELLO_AT[i] = length;
        }
        HELLO_LENGTH = length;
    }

    private static Path2D.Float helloPath() {
        var p = new Path2D.Float();
        p.moveTo(16.8f, 186);
        for (int i = 0; i < HELLO.length; i += 6) p.curveTo(HELLO[i], HELLO[i + 1], HELLO[i + 2], HELLO[i + 3], HELLO[i + 4], HELLO[i + 5]);
        return p;
    }

    private record Hit(String key, int x, int y, int w, int h, Runnable action) {
        boolean has(double px, double py) { return px >= x && py >= y && px < x + w && py < y + h; }
    }

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, KothTypography> specimens = new HashMap<>();
    private final Map<String, Float> eased = new HashMap<>();
    private int step, previous = -1, direction = 1, detectedQuality = -1;
    private boolean capturing, ghost, openAfter, started, motion = true, accessOpen;
    /** The time this frame started: everything in it moves by the same clock, even when drawing it takes long. */
    private long frameNow;
    /** Autotest: the longest frame, in ms, while a page was sliding in. */
    public double slowestSlide;
    /** Pages whose pictures are already painted at this window size. */
    private final Set<String> warmed = new HashSet<>();
    private long startedAt, stepAt, closingAt, lastFrame, pressAt;
    private String pressKey = "";
    private float frameSeconds;
    private double clock;
    /** The real GUIs, drawn off screen for the previews, by style. */
    private final Map<String, GuiShot> shots = new HashMap<>();
    private long themeAt;
    private boolean othersDue;
    private SetupKeyboard board;
    /** Where on the keyboard the last ripple started, when, and how strong it is. */
    private float rippleX, rippleY, rippleStrength;
    private long rippleAt;
    private final Set<Integer> held = new HashSet<>();
    private DrawContext g;
    private KothTypography ui;
    private int sw = 1920, sh = 1080, mx, my;
    private float unitX = 1, unitY = 1, canvas = 1, offX, offY, leftEdge, rightEdge, topEdge, bottomEdge;
    private double ppu = 1;

    public KothSetupWizard(Screen parent) {
        super(Text.literal("KOTH Setup"));
        this.parent = parent;
    }

    @Override public boolean shouldPause() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    /** Autotest: jump straight to a page without the push. */
    public void showStep(int index) {
        step = Math.clamp(index, 0, STEP_COUNT - 1);
        previous = -1;
        stepAt = System.nanoTime() - HELLO_DELAY_NS - HELLO_NS - 2_000_000_000L;
    }

    /** Autotest: move to a page the way Continue and Back do. */
    public void goTo(int index) { go(index); }

    private static KothSettings settings() { return KothClient.settings(); }

    // =====================================================================================================
    // Frame
    // =====================================================================================================

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        beginFrame();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var settings = settings();
        if (settings == null) { client.setScreen(parent); return; }
        g = context;
        long now = frameNow = System.nanoTime();
        if (!started) {
            started = true;
            startedAt = now;
            if (stepAt == 0) stepAt = now;
            decideQuality(settings);
        }
        motion = settings.preferences.motion;
        frameSeconds = lastFrame == 0 ? 0 : (float) Math.min(.1, (now - lastFrame) / 1e9);
        if (previous >= 0 && lastFrame != 0 && now - stepAt < STEP_NS) slowestSlide = Math.max(slowestSlide, (now - lastFrame) / 1e6);
        lastFrame = now;
        if (motion) clock += frameSeconds;
        long closeNs = openAfter ? FINALE_NS : CLOSE_NS;
        if (closingAt != 0 && now - closingAt >= closeNs) { leave(); return; }

        int fbW = Math.max(1, client.getWindow().getFramebufferWidth()), fbH = Math.max(1, client.getWindow().getFramebufferHeight());
        float scale = KothUiScale.resolution(fbW, fbH);
        sw = Math.max(320, Math.round(fbW / scale));
        sh = Math.max(240, Math.round(fbH / scale));
        unitX = (float) width / sw;
        unitY = (float) height / sh;
        canvas = Math.min(sw / CW, sh / CH);
        offX = (sw - CW * canvas) / 2;
        offY = (sh - CH * canvas) / 2;
        leftEdge = -offX / canvas;
        rightEdge = (sw - offX) / canvas;
        topEdge = -offY / canvas;
        bottomEdge = (sh - offY) / canvas;
        ppu = fbW / (double) sw * canvas;
        mx = (int) ((mouseX / unitX - offX) / canvas);
        my = (int) ((mouseY / unitY - offY) / canvas);
        type().family(settings.preferences.uiFont);
        for (var specimen : specimens.values()) specimen.beginFrame();
        ui = KothTypography.FAMILIES.contains("Inter") ? specimen("Inter") : type();
        hits.clear();
        previews(settings, now);

        float close = closingAt == 0 ? 0 : (float) Math.min(1, (now - closingAt) / (double) closeNs);
        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.scale(unitX, unitY);
            g.fill(0, 0, sw, sh, WHITE);
            pose.pushMatrix();
            pose.translate(offX, offY);
            pose.scale(canvas, canvas);
            pages(settings);
            chrome(settings);
            accessibility(settings);
            if (openAfter && closingAt != 0) finale(close);
            pose.popMatrix();
            if (close > 0) {
                float dark = openAfter ? ease((close - .8) / .2) : ease(close);
                g.fill(0, 0, sw, sh, alpha(BLACK, dark));
            }
        } finally {
            pose.popMatrix();
        }
    }

    /**
     * Keeps the pictures of the GUIs up to date: the chosen one is drawn while the greeting waits for it, the others
     * once the first page has settled, and all of them again after a theme or typeface change, the chosen one first.
     */
    private void previews(KothSettings settings, long now) {
        if (closingAt != 0) return;
        GuiShot first = shot(settings, settings.preferences.guiStyle);
        if (step == P_HELLO && previous < 0 && !first.settled() && now - startedAt < 2_000_000_000L) stepAt = now;
        if (step >= P_LAYOUT || step == P_LOOK && now - stepAt > 900_000_000L) {
            for (String style : STYLES) {
                if (shots.containsKey(style)) continue;
                shot(settings, style);
                break;
            }
        }
        if (othersDue && (step != P_LOOK || now - themeAt > 1_300_000_000L)) {
            othersDue = false;
            for (GuiShot shot : shots.values()) if (shot != first) shot.refresh(1_000_000_000L);
        }
    }

    private GuiShot shot(KothSettings settings, String style) {
        return shots.computeIfAbsent(style, name -> new GuiShot(name, !name.equals("PvP"), () -> {
            var catalog = KothRuntimeModules.catalog(KothClient.catalog());
            return switch (name) {
                case "Dropdown" -> new KothDropdownGui(settings, catalog, null);
                case "Orbit" -> new KothOrbitGui(settings, catalog, null);
                case "PvP" -> new KothPvpGui(settings, catalog, null);
                default -> new KothDashboard(settings, catalog, null);
            };
        }));
    }

    /** The look changed: the preview on this page follows live, the other GUIs catch up after it. */
    private void lookChanged(KothSettings settings) {
        settings.save();
        themeAt = System.nanoTime();
        othersDue = true;
        shot(settings, settings.preferences.guiStyle).refresh(1_200_000_000L);
    }

    // =====================================================================================================
    // Pages
    // =====================================================================================================

    /** The page being left slides a third of the way out under the new one, which pushes in over it with a shadow. */
    private void pages(KothSettings settings) {
        var pose = g.getMatrices();
        float t = motion ? spring((frameNow - stepAt) / (double) STEP_NS) : 1;
        float span = rightEdge - leftEdge;
        if (previous >= 0 && previous != step && t < 1) {
            ghost = true;
            pose.pushMatrix();
            pose.translate(-span * .3f * t * direction, 0);
            page(settings, previous);
            fillRect(leftEdge, topEdge, rightEdge, bottomEdge, alpha(BLACK, .1f * t));
            pose.popMatrix();
            ghost = false;
            pose.pushMatrix();
            pose.translate(span * (1 - t) * direction, 0);
            edgeShadow(direction > 0 ? leftEdge : rightEdge, direction > 0, 1 - t);
            page(settings, step);
            pose.popMatrix();
            return;
        }
        page(settings, step);
        warm(settings, span);
    }

    /**
     * Draws the next page once, out of sight, while this one is still, so its pictures are painted before it slides in.
     * The first page is prepared under the black the greeting starts from.
     */
    private void warm(KothSettings settings, float span) {
        int next = step + 1;
        if (next >= STEP_COUNT || closingAt != 0 || step != P_HELLO && frameNow - stepAt < 1_100_000_000L) return;
        if (!warmed.add(next + ":" + sw + "x" + sh + ":" + ppu)) return;
        var pose = g.getMatrices();
        ghost = true;
        pose.pushMatrix();
        try {
            pose.translate(span * 2, 0);
            page(settings, next);
        } finally {
            pose.popMatrix();
            ghost = false;
        }
    }

    private void page(KothSettings settings, int index) {
        fillRect(leftEdge, topEdge, rightEdge, bottomEdge, WHITE);
        switch (index) {
            case P_HELLO -> hello();
            case P_LOOK -> look(settings);
            case P_LAYOUT -> layout(settings);
            case P_HUD -> hud(settings);
            default -> menuKey(settings);
        }
    }

    /** The soft shadow along the leading edge of a page being pushed in. */
    private void edgeShadow(float edge, boolean leftSide, float strength) {
        if (strength <= .01f) return;
        for (int i = 0; i < 10; i++) {
            float a = .05f * strength * (1 - i / 10f);
            float x0 = leftSide ? edge - (i + 1) * 4 : edge + i * 4;
            fillRect(x0, topEdge, x0 + 4, bottomEdge, alpha(BLACK, a));
        }
    }

    private void band() {
        fillRect(leftEdge, topEdge, rightEdge, BAND_H, BAND);
    }

    /** Draws a picture standing in the band, cut off where the band ends. */
    private void inBand(Runnable draw) {
        insideDisplay((int) Math.floor(leftEdge), (int) Math.floor(topEdge),
            (int) Math.ceil(rightEdge) - (int) Math.floor(leftEdge), BAND_H - (int) Math.floor(topEdge), draw);
    }

    private void title(String text) {
        ui.draw(g, text, COL_X, TITLE_Y, 40, LABEL, true);
    }

    /** The grey text under the title; returns where it ends. */
    private int body(String text) {
        int y = BODY_Y;
        for (String line : wrap(text, COL_W, 24)) {
            ui.draw(g, line, COL_X, y, 24, SECONDARY, false);
            y += 33;
        }
        return y;
    }

    /** Where the controls start: under the body text, never above {@link #CONTROLS_Y}. */
    private static int controls(int bodyEnd) { return Math.max(CONTROLS_Y, bodyEnd + 26); }

    /** Back on the left, accessibility on the right, Continue and Set Up Later at the bottom. Hidden on the greeting. */
    private void chrome(KothSettings settings) {
        float arrive = motion && previous == P_HELLO ? spring((frameNow - stepAt) / (double) STEP_NS) : 1;
        if (arrive < 1 && step != P_HELLO) {
            eased.put("chrome", 1f);
            var pose = g.getMatrices();
            pose.pushMatrix();
            pose.translate((rightEdge - leftEdge) * (1 - arrive), 0);
            chrome(settings, 1);
            pose.popMatrix();
            return;
        }
        chrome(settings, rated("chrome", step != P_HELLO && closingAt == 0, 10));
    }

    private void chrome(KothSettings settings, float show) {
        if (show < .01f) return;
        boolean live = show > .5f;
        float backShow = rated("chrome.back", step > P_LOOK && closingAt == 0, 10);
        if (backShow > .01f) {
            int bx = 48, by = 40, d = 64;
            circleButton("nav.back", bx, by, d, backShow * show, live && backShow > .5f, () -> go(step - 1), (pen, s) -> {
                pen.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                var path = new Path2D.Float();
                path.moveTo(s * .56f, s * .32f);
                path.lineTo(s * .38f, s * .5f);
                path.lineTo(s * .56f, s * .68f);
                pen.draw(path);
            });
        }
        circleButton("nav.access", Math.round(CW) - 48 - 64, 40, 64, show, live, () -> accessOpen = !accessOpen, (pen, s) -> {
            pen.fill(new Ellipse2D.Float(s * .45f, s * .2f, s * .1f, s * .1f));
            pen.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            pen.draw(new Line2D.Float(s * .28f, s * .38f, s * .72f, s * .38f));
            pen.draw(new Line2D.Float(s * .5f, s * .38f, s * .5f, s * .58f));
            pen.draw(new Line2D.Float(s * .5f, s * .58f, s * .4f, s * .8f));
            pen.draw(new Line2D.Float(s * .5f, s * .58f, s * .6f, s * .8f));
        });

        primary("nav.next", "Continue", COL_X, BUTTON_Y, COL_W, BUTTON_H, show, live, this::next);
        String later = "Set Up Later";
        int lw = ui.width(later, 22, false);
        int lx = COL_X + COL_W / 2 - lw / 2;
        float hv = hover("nav.later", inside(lx - 16, LATER_Y - 10, lw + 32, 44));
        ui.draw(g, later, lx, LATER_Y, 22, alpha(mix(BLUE, BLUE_HOVER, hv), show), false);
        if (live) hit("nav.later", lx - 16, LATER_Y - 10, lw + 32, 44, () -> finish(false));
    }

    /** The popover behind the accessibility button: Reduce Motion. */
    private void accessibility(KothSettings settings) {
        float open = rated("access.open", accessOpen && step != P_HELLO && closingAt == 0, 16);
        if (open < .01f) return;
        var prefs = settings.preferences;
        int w = 400, h = 84, x = Math.round(CW) - 48 - w, y = 120;
        var pose = g.getMatrices();
        pose.pushMatrix();
        float s = .94f + .06f * open;
        pose.translate(x + w, y);
        pose.scale(s, s);
        pose.translate(-(x + w), -y);
        int op = Math.round(255 * open);
        shadow(x, y, w, h, 22, .05f * open);
        panel(x, y, w, h, 22, WHITE, alpha(BLACK, .06f), op);
        ui.draw(g, "Reduce Motion", x + 26, y + h / 2 - 12, 22, alpha(LABEL, open), false);
        boolean reduce = !prefs.motion;
        toggle("access.motion", x + w - 26 - 64, y + h / 2 - 19, reduce, open, () -> {
            prefs.motion = !prefs.motion;
            settings.save();
        });
        pose.popMatrix();
        if (open > .5f) hit("access.card", x, y, w, h, () -> {});
    }

    // =====================================================================================================
    // Hello
    // =====================================================================================================

    /** "hello" written out in one stroke over the wallpaper, then a line saying how to begin. */
    private void hello() {
        wallpaper();
        double since = (frameNow - stepAt - HELLO_DELAY_NS) / (double) HELLO_NS;
        float progress = motion && !ghost ? (float) Math.clamp(since, 0, 1) : 1;
        progress = (float) (.5 - .5 * Math.cos(Math.PI * progress));
        drawHello(CX, 400, 1.95f, progress, CREAM);
        float prompt = motion && !ghost ? ease((since - 1.05) * 2.2) : 1;
        String line = "Click anywhere or press Enter to begin";
        ui.draw(g, line, CX - ui.width(line, 22, false) / 2, 668 + Math.round(8 * (1 - prompt)), 22, alpha(CREAM, .82f * prompt), false);
        float dark = motion && !ghost ? 1 - ease((frameNow - startedAt) / 9e8) : 0;
        if (dark > .01f) fillRect(leftEdge, topEdge, rightEdge, bottomEdge, alpha(BLACK, dark));
    }

    /** The night wallpaper over the whole screen, drifting very slowly. */
    private void wallpaper() {
        float w = Math.max(rightEdge - leftEdge, (bottomEdge - topEdge) * 16 / 9f) * 1.05f, h = w * 9 / 16f;
        float midX = (leftEdge + rightEdge) / 2, midY = (topEdge + bottomEdge) / 2;
        float driftX = (float) Math.sin(clock * .11) * w * .016f, driftY = (float) Math.sin(clock * .083 + 1) * h * .012f;
        int iw = 1920, ih = 1080;
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(midX - w / 2 + driftX, midY - h / 2 + driftY);
        pose.scale(w / iw, h / ih);
        paint().bitmap(g, "setup-picture:" + NIGHT, 0, 0, iw, ih, WHITE, () -> resource(NIGHT));
        pose.popMatrix();
    }

    /**
     * The stroke up to {@code progress}, laid by stamping round dots along the path; once whole it is drawn as one
     * antialiased bitmap.
     */
    private void drawHello(float cx, float cy, float scale, float progress, int color) {
        float ox = cx - HELLO_CX * scale, oy = cy - HELLO_CY * scale;
        var pose = g.getMatrices();
        if (progress >= 1) {
            int w = Math.round(HELLO_W * scale), h = Math.round(HELLO_H * scale);
            pose.pushMatrix();
            pose.translate(ox, oy);
            vector("hello", 0, 0, w, h, color, ppu, pen -> {
                pen.scale(scale, scale);
                pen.setStroke(new BasicStroke(HELLO_STROKE, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                pen.draw(helloPath());
            });
            pose.popMatrix();
            return;
        }
        if (progress <= 0) return;
        float stroke = HELLO_STROKE * scale;
        int dot = (int) Math.ceil(stroke);
        float fit = stroke / dot;
        float end = HELLO_LENGTH * progress, stepLength = .8f;
        int segment = 0;
        for (float d = 0; d <= end; d += stepLength) {
            while (segment < HELLO_AT.length - 2 && HELLO_AT[segment + 1] < d) segment++;
            float length = HELLO_AT[segment + 1] - HELLO_AT[segment];
            float k = length <= 0 ? 0 : Math.clamp((d - HELLO_AT[segment]) / length, 0, 1);
            float px = HELLO_X[segment] + (HELLO_X[segment + 1] - HELLO_X[segment]) * k;
            float py = HELLO_Y[segment] + (HELLO_Y[segment + 1] - HELLO_Y[segment]) * k;
            pose.pushMatrix();
            pose.translate(ox + px * scale - stroke / 2, oy + py * scale - stroke / 2);
            pose.scale(fit, fit);
            vector("dot", 0, 0, dot, dot, color, ppu, pen -> pen.fill(new Ellipse2D.Float(0, 0, dot, dot)));
            pose.popMatrix();
        }
    }

    // =====================================================================================================
    // Look
    // =====================================================================================================

    private void look(KothSettings settings) {
        var paint = paint();
        var prefs = settings.preferences;
        band();
        boolean pvp = prefs.guiStyle.equals("PvP");
        int pw = 1200, ph = 675, px = CX - pw / 2, py = 56;
        inBand(() -> {
            display(px, py, pw, ph, 14, SILK);
            insideDisplay(px, py, pw, ph, () -> drawShot(shot(settings, prefs.guiStyle), prefs.guiStyle, px, py, pw, ph, 1.14f));
        });
        title("Choose Your Look");
        int top = controls(body("Pick a theme and a typeface for KOTH. You can change them anytime in Settings."));

        var themes = themes();
        int d = 36, gap = 12, y = top;
        String shownName = null, hoveredName = null;
        for (int i = 0; i < themes.size(); i++) {
            var entry = themes.get(i);
            String key = entry.getKey();
            int color = hex(entry.getValue(), 1, accent());
            int ox = COL_X + i * (d + gap);
            boolean selected = isTheme(prefs, key, color);
            boolean over = inside(ox - 6, y - 6, d + 12, d + 12);
            float sel = eased("look.theme.sel." + key, selected);
            if (sel > .01f) {
                int grow = Math.round(6 * sel);
                panel(ox - grow, y - grow, d + grow * 2, d + grow * 2, d / 2 + grow, color, 0, 255);
                panel(ox - grow / 2, y - grow / 2, d + grow, d + grow, d / 2 + grow / 2, WHITE, 0, 255);
            }
            panel(ox, y, d, d, d / 2, color, alpha(BLACK, .08f), 255);
            if (selected) shownName = name(entry);
            if (over) hoveredName = name(entry);
            hit("look.theme." + key, ox - 6, y - 6, d + 12, d + 12, () -> applyTheme(settings, entry));
        }
        String label = hoveredName != null ? hoveredName : shownName;
        if (label == null) label = "Your current color";
        ui.draw(g, label, COL_X, y + 52, 20, SECONDARY, false);

        var families = KothTypography.FAMILIES;
        String[] names = families.toArray(new String[0]);
        KothTypography[] faces = new KothTypography[names.length];
        for (int i = 0; i < names.length; i++) faces[i] = specimen(names[i]);
        segmented("look.font", COL_X, y + 94, COL_W, 52, names, faces, families.indexOf(pvp ? prefs.pvpFont : prefs.uiFont), index -> {
            prefs.uiFont = names[index];
            prefs.pvpFont = names[index];
            lookChanged(settings);
        });
    }

    private static String name(Map.Entry<String, List<JsonElement>> entry) {
        String name = entry.getValue().isEmpty() ? entry.getKey() : entry.getValue().getFirst().getAsString();
        return name.startsWith("KOTH ") ? name.substring(5) : name;
    }

    /** A monitor seen from the front: a thin metal rim, a black bezel and {@code picture} on the screen. */
    private void display(int x, int y, int w, int h, int bezel, String picture) {
        var paint = paint();
        int r = bezel * 2, ox = x - bezel, oy = y - bezel, ow = w + bezel * 2, oh = h + bezel * 2;
        softShadow(ox, oy, ow, oh, r, 34, 20, .2f);
        softShadow(ox, oy, ow, oh, r, 8, 3, .14f);
        panel(ox - 2, oy - 2, ow + 4, oh + 4, r + 2, 0xFFB9BAC0, 0, 255);
        panel(ox, oy, ow, oh, r, BEZEL, 0, 255);
        picture(picture, x, y, w, h, Math.max(4, bezel * .72f));
        if (bezel >= 12) panel(x + w / 2 - 3, oy + bezel / 2 - 3, 6, 6, 3, 0xFF23242A, 0, 255);
    }

    /** A GUI's picture on a display; the GUIs that are a window in the middle are shown {@code zoom} times larger. */
    private void drawShot(GuiShot shot, String style, int x, int y, int w, int h, float zoom) {
        if (shot == null) return;
        float s = style.equals("Dropdown") ? 1 : zoom;
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(x + w / 2f, y + h / 2f);
        pose.scale(s, s);
        pose.translate(-(x + w / 2f), -(y + h / 2f));
        shot.draw(g, x, y, w, h);
        pose.popMatrix();
    }

    /** Draws clipped to a display's screen. */
    private void insideDisplay(int x, int y, int w, int h, Runnable draw) {
        g.enableScissor(x, y, x + w, y + h);
        try {
            draw.run();
        } finally {
            g.disableScissor();
        }
    }

    /** A bundled picture covering the area with rounded corners, shrunk step by step so it stays clean at any size. */
    private void picture(String name, int x, int y, int w, int h, float radius) {
        int pw = Math.max(1, (int) Math.ceil(w * ppu)), ph = Math.max(1, (int) Math.ceil(h * ppu));
        float arc = (float) (radius * 2 * ppu);
        paint().bitmap(g, "setup-picture:" + name + ":" + pw + "x" + ph, x, y, w, h, WHITE, () -> {
            var source = resource(name);
            double scale = Math.max(pw / (double) source.getWidth(), ph / (double) source.getHeight());
            while (scale < .5) {
                var half = new BufferedImage(source.getWidth() / 2, source.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
                var pen = half.createGraphics();
                pen.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                pen.drawImage(source, 0, 0, half.getWidth(), half.getHeight(), null);
                pen.dispose();
                source = half;
                scale *= 2;
            }
            var result = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            var pen = result.createGraphics();
            try {
                pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                pen.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                pen.setColor(java.awt.Color.WHITE);
                pen.fill(new java.awt.geom.RoundRectangle2D.Float(0, 0, pw, ph, arc, arc));
                pen.setComposite(java.awt.AlphaComposite.SrcIn);
                int dw = (int) Math.ceil(source.getWidth() * scale), dh = (int) Math.ceil(source.getHeight() * scale);
                pen.drawImage(source, (pw - dw) / 2, (ph - dh) / 2, dw, dh, null);
            } finally {
                pen.dispose();
            }
            return result;
        });
    }

    /** A picture from assets/kothclient/textures; a flat dark one if it cannot be read. */
    private static BufferedImage resource(String name) {
        try (var stream = KothSetupWizard.class.getResourceAsStream("/assets/kothclient/textures/" + name)) {
            var read = stream == null ? null : javax.imageio.ImageIO.read(stream);
            if (read != null) {
                var image = new BufferedImage(read.getWidth(), read.getHeight(), BufferedImage.TYPE_INT_ARGB);
                var pen = image.createGraphics();
                pen.drawImage(read, 0, 0, null);
                pen.dispose();
                return image;
            }
        } catch (java.io.IOException unreadable) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Could not read the setup picture {}", name, unreadable);
        }
        var flat = new BufferedImage(16, 9, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < 16 * 9; i++) flat.setRGB(i % 16, i / 16, 0xFF12203A);
        return flat;
    }

    // =====================================================================================================
    // Layout
    // =====================================================================================================

    /** One small monitor for each GUI in the band, each with its name and a round check under it. */
    private void layout(KothSettings settings) {
        var prefs = settings.preferences;
        band();
        int n = STYLES.length, gap = 44, tw = 376, th = Math.round(tw * 9 / 16f);
        int x0 = CX - (n * tw + (n - 1) * gap) / 2, y = 112;
        var pose = g.getMatrices();
        for (int i = 0; i < n; i++) {
            String style = STYLES[i];
            int x = x0 + i * (tw + gap);
            boolean selected = style.equals(prefs.guiStyle);
            float hv = hover("layout." + i, inside(x, y, tw, th + 120));
            pose.pushMatrix();
            float s = 1 + .018f * hv - .02f * pressed("layout." + i);
            pose.translate(x + tw / 2f, y + th / 2f);
            pose.scale(s, s);
            pose.translate(-(x + tw / 2f), -(y + th / 2f));
            display(x, y, tw, th, 9, SILK);
            insideDisplay(x, y, tw, th, () -> drawShot(shots.get(style), style, x, y, tw, th, 1.28f));
            pose.popMatrix();
            ui.draw(g, style, x + tw / 2 - ui.width(style, 22, selected) / 2, y + th + 36, 22, LABEL, selected);
            radio("layout.radio." + i, x + tw / 2 - 16, y + th + 78, selected);
            hit("layout." + i, x - 9, y - 9, tw + 18, th + 124, () -> {
                prefs.guiStyle = style;
                settings.save();
            });
        }
        title("Choose a Layout");
        body(STYLE_TEXT.getOrDefault(prefs.guiStyle, "") + " Your menu key opens it, and you can switch anytime.");
    }

    // =====================================================================================================
    // HUD
    // =====================================================================================================

    private void hud(KothSettings settings) {
        var prefs = settings.preferences;
        boolean pill = PillHud.enabled();
        int preset = prefs.showHud ? currentPreset(prefs) : -1;
        band();
        int px = CX - HUD_W / 2, py = 32;
        inBand(() -> display(px, py, HUD_W, HUD_H, 13, WORLD));
        insideDisplay(px, py, HUD_W, HUD_H, () -> design(px, py, 1, () -> stageHud(prefs)));
        title("Your HUD");
        int top = controls(body(!prefs.showHud ? "The HUD is off. Choose a set to turn it on."
            : preset < 0 ? "You have your own selection. Choosing a set replaces it."
            : "Choose how much shows while you play. Place each element later in HUD Studio."));
        segmented("hud.preset", COL_X, top, 492, 52, HUD_PRESETS, null, preset, index -> applyPreset(settings, index));
        String[] styles = {PillHud.PILL, PillHud.CLASSIC};
        segmented("hud.style", COL_X + 512, top, COL_W - 512, 52, styles, null, pill ? 0 : 1, index -> {
            PillHud.style(prefs, styles[index]);
            settings.save();
        });
    }

    /** A game screen with the HUD drawn by the HUD itself at its saved places, at {@link #HUD_W}x{@link #HUD_H}. */
    private void stageHud(KothSettings.Preferences prefs) {
        var paint = paint();
        var type = type();
        boolean pill = PillHud.enabled();
        // The HUD is laid out in the game's own GUI units, so the room between the elements is the real one.
        int w = Math.clamp(client.getWindow().getScaledWidth(), 880, 1120), h = Math.round(w * HUD_H / (float) HUD_W);
        var stage = g.getMatrices();
        stage.pushMatrix();
        stage.scale(HUD_W / (float) w, HUD_W / (float) w);
        int ccx = w / 2, ccy = h / 2;
        g.fill(ccx - 5, ccy, ccx + 6, ccy + 1, alpha(WHITE, .9f));
        g.fill(ccx, ccy - 5, ccx + 1, ccy + 6, alpha(WHITE, .9f));
        hotbar(ccx, h);
        float vw = w, vh = h, k = 1;
        var taken = new ArrayList<float[]>();

        var frame = PillHud.preview(client);
        var pose = g.getMatrices();
        for (Widget widget : HUD_PICKS) {
            boolean available = pill || !PillHud.pillOnly(widget);
            var place = place(prefs, widget);
            float v = rated("hud.vis." + widget, available && !place.hidden && prefs.showHud, 11);
            if (v < .02f) continue;
            boolean drawn = pill && PillHud.handles(widget);
            int cw = drawn ? PillHud.width(widget, type, frame) : widget.width;
            int ch = drawn ? PillHud.height(widget, frame) : widget.height;
            if (cw <= 0 || ch <= 0) continue;
            float s = Math.clamp(place.scale, .6f, 1.65f) * (motion ? .9f + .1f * v : 1);
            float rest = widget == Widget.MEDIA && pill ? PillMusic.HEIGHT : ch;
            float ux = 4 + place.x * Math.max(0, vw - cw * s - 8), uy = 4 + place.y * Math.max(0, vh - rest * s - 8);
            float sx = ux * k, sy = uy * k, dw = cw * s * k, dh = ch * s * k;
            // Notifications come and go; their sample only shows where nothing else is.
            if (widget == Widget.NOTIFICATIONS) {
                boolean free = true;
                for (float[] box : taken) if (sx < box[2] && sx + dw > box[0] && sy < box[3] && sy + dh > box[1]) free = false;
                if (!free) continue;
            }
            taken.add(new float[]{sx, sy, sx + dw, sy + dh});
            pose.pushMatrix();
            pose.translate(sx + dw / 2, sy + dh / 2);
            pose.scale(k * s, k * s);
            pose.translate(-cw / 2f, -ch / 2f);
            try {
                if (drawn) {
                    PillHud.draw(g, paint, type, client, widget, frame, false);
                } else if (pill && widget == Widget.TOTEMS) {
                    paint.hudPlate(g, 0, 0, cw, ch, ch / 2, PillKit.FILL, 0x1FFFFFFF, Math.round(255 * v));
                    g.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 5, (ch - 16) / 2);
                    type.draw(g, "2", 26, ch / 2 - 7, 13, PillKit.INK, true);
                    type.draw(g, "totems", 26 + type.width("2", 13, true) + 4, ch / 2 - 6, 11, 0xFF9A96A6, false);
                } else {
                    panel(0, 0, cw, ch, 6, alpha(0xFF15121C, .85f), alpha(WHITE, .14f), Math.round(255 * v));
                    type.draw(g, type.fit(widget.title, cw - 8, 10, true), 5, ch / 2 - 6, 10, alpha(INK, v), true);
                }
            } catch (RuntimeException | AssertionError failed) {
                // A widget whose sample data is missing is left out of the preview instead of closing the wizard.
            }
            pose.popMatrix();
        }
        float off = eased("hud.off", !prefs.showHud);
        if (off > .01f) g.fill(0, 0, w, h + 1, alpha(BLACK, .4f * off));
        stage.popMatrix();
    }

    /** Minecraft's own hotbar, hearts and hunger, with a PvP kit in it. */
    private void hotbar(int cx, int h) {
        var pipeline = RenderPipelines.GUI_TEXTURED;
        int x = cx - 91, y = h - 22;
        g.drawGuiTexture(pipeline, Identifier.ofVanilla("hud/hotbar"), x, y, 182, 22);
        g.drawGuiTexture(pipeline, Identifier.ofVanilla("hud/hotbar_selection"), x - 1, y - 1, 24, 23);
        for (int i = 0; i < KIT.length; i++) g.drawItem(new ItemStack(KIT[i]), x + 3 + i * 20, y + 3);
        g.drawGuiTexture(pipeline, Identifier.ofVanilla("hud/experience_bar_background"), x, y - 7, 182, 5);
        for (int i = 0; i < 10; i++) {
            g.drawGuiTexture(pipeline, Identifier.ofVanilla("hud/heart/container"), x + i * 8, y - 17, 9, 9);
            g.drawGuiTexture(pipeline, Identifier.ofVanilla("hud/heart/full"), x + i * 8, y - 17, 9, 9);
            g.drawGuiTexture(pipeline, Identifier.ofVanilla("hud/food_empty"), x + 173 - i * 8, y - 17, 9, 9);
            g.drawGuiTexture(pipeline, Identifier.ofVanilla("hud/food_full"), x + 173 - i * 8, y - 17, 9, 9);
        }
    }

    private static KothHud.Placement place(KothSettings.Preferences prefs, Widget widget) {
        return prefs.hud.computeIfAbsent(widget, Widget::defaultPlacement);
    }

    private static int currentPreset(KothSettings.Preferences prefs) {
        boolean pill = PillHud.enabled();
        for (int i = 0; i < PRESET_SETS.size(); i++) {
            boolean match = true;
            for (Widget widget : HUD_PICKS) {
                if (!pill && PillHud.pillOnly(widget)) continue;
                if (PRESET_SETS.get(i).contains(widget) == place(prefs, widget).hidden) { match = false; break; }
            }
            if (match) return i;
        }
        return -1;
    }

    private static void applyPreset(KothSettings settings, int index) {
        var prefs = settings.preferences;
        var set = PRESET_SETS.get(Math.clamp(index, 0, PRESET_SETS.size() - 1));
        for (Widget widget : HUD_PICKS) place(prefs, widget).hidden = !set.contains(widget);
        if (!prefs.showHud) KothRuntimeModules.setEnabled(KothRuntimeModules.SHOW_HUD, true);
        settings.save();
    }

    // =====================================================================================================
    // Menu key: the last page, which ends when you press it
    // =====================================================================================================

    private void menuKey(KothSettings settings) {
        var prefs = settings.preferences;
        var binding = openBinding();
        String key = binding == null ? "Right Shift" : binding.getBoundKeyLocalizedText().getString();
        band();
        inBand(() -> keyboard(boundCode(binding), key));
        title("Open KOTH Anytime");
        int y = controls(body("Press " + key + " now to open KOTH. It works anywhere in the game, and F7 always does too.")) + 4;
        spinner(COL_X + 13, y + 13, 13, SECONDARY);
        String status = capturing ? "Press the key you want to use…" : "Waiting for " + key + "…";
        ui.draw(g, status, COL_X + 40, y + 1, 22, SECONDARY, false);

        String change = capturing ? "Cancel" : "Use a Different Key";
        int cw = ui.width(change, 22, false);
        float ch = hover("key.change", inside(COL_X - 8, y + 44, cw + 16, 40));
        ui.draw(g, change, COL_X, y + 52, 22, mix(BLUE, BLUE_HOVER, ch), false);
        hit("key.change", COL_X - 8, y + 44, cw + 16, 40, () -> capturing = !capturing);

        String effects = "Effects are set to " + QUALITY[currentQuality(prefs)] + (detectedQuality >= 0 ? " for this PC" : "")
            + ". You can change them in Settings.";
        ui.draw(g, ui.fit(effects, COL_W, 18, false), COL_X, y + 112, 18, SECONDARY, false);
    }

    /**
     * The whole keyboard. The menu key is lit in blue where it is on yours, keys you press go down on the screen too,
     * and a soft blue wave runs out from them; while you choose a new key the wave repeats from the old one.
     */
    private void keyboard(int bound, String name) {
        if (board == null) board = new SetupKeyboard();
        int bw = SetupKeyboard.WIDTH, bh = SetupKeyboard.HEIGHT, x = CX - bw / 2, y = 34;
        long now = System.nanoTime();
        softShadow(x, y, bw, bh, SetupKeyboard.RADIUS, 34, 20, .2f);
        softShadow(x, y, bw, bh, SetupKeyboard.RADIUS, 8, 3, .14f);
        painted("board", x, y, bw, bh, WHITE, board::paintBoard);

        var onBoard = board.find(bound);
        var menu = onBoard != null ? onBoard : SetupKeyboard.loose(bound, name, bw + 28, bh / 2 - 33);
        if (!ghost && capturing && (rippleAt == 0 || now - rippleAt > 1_700_000_000L)) ripple(menu, .5f);
        double since = rippleAt == 0 ? 9 : (now - rippleAt) / 1e9;
        boolean poll = !ghost && client.isWindowFocused();
        long handle = client.getWindow().getHandle();
        // A breathing glow around the menu key, so the eye finds it.
        float breath = motion && !ghost ? (float) (.5 + .5 * Math.sin(clock * (capturing ? 5 : 2.2))) : .6f;
        softShadow(x + menu.x() - 2, y + menu.y() - 2, menu.w() + 4, menu.h() + 4, 13, 9, 0, BLUE, .45f + .45f * breath);
        if (onBoard != null) cap(x, y, onBoard, 1, 1 / 64f);
        for (var key : board.keys()) {
            boolean down = poll && GLFW.glfwGetKey(handle, key.code()) == GLFW.GLFW_PRESS;
            if (poll && down && held.add(key.code())) ripple(key, .55f);
            else if (!down) held.remove(key.code());
            boolean isMenu = key == onBoard;
            float lit = eased("key.lit." + key.code(), isMenu);
            boolean latch = isMenu && openAfter && closingAt != 0;
            cap(x, y, key, lit, rated("key.down." + key.code(), down || latch, 34));
            if (since > 2 || isMenu || !motion) continue;
            double dx = key.centerX() - rippleX, dy = key.centerY() - rippleY;
            double phase = since * 1150 - Math.sqrt(dx * dx + dy * dy);
            double wave = Math.exp(-phase * phase / 9000) * Math.exp(-since * 1.7) * rippleStrength;
            if (wave > .01) panel(x + key.x(), y + key.y(), key.w(), key.h(), 11, alpha(BLUE, (float) wave), 0, 255);
        }
        if (onBoard == null) cap(x, y, menu, 1, 0);

    }

    private void ripple(SetupKeyboard.Key from, float strength) {
        rippleX = from.centerX();
        rippleY = from.centerY();
        rippleStrength = strength;
        rippleAt = System.nanoTime();
    }

    /** One key over the painted board, when it is lit or pushed in. */
    private void cap(int x, int y, SetupKeyboard.Key key, float lit, float down) {
        int stage = Math.round(down * 3);
        if (stage == 0 && lit < .01f) return;
        int b = SetupKeyboard.BLEED, kx = x + key.x() - b, ky = y + key.y() - b, kw = key.w() + b * 2, kh = key.h() + b * 2;
        for (int pass = 0; pass < 2; pass++) {
            boolean blue = pass == 1;
            if (blue ? lit < .01f : lit > .99f || stage == 0) continue;
            painted("cap:" + key.code() + ":" + key.label() + ":" + blue + ":" + stage, kx, ky, kw, kh, alpha(WHITE, blue ? lit : 1), pen -> {
                pen.translate(b - key.x(), b - key.y());
                board.paintKey(pen, key, blue, stage / 3f);
            });
        }
    }

    private static int boundCode(KeyBinding binding) {
        if (binding == null) return GLFW.GLFW_KEY_RIGHT_SHIFT;
        try {
            var key = InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey());
            return key.getCategory() == InputUtil.Type.KEYSYM ? key.getCode() : -1;
        } catch (RuntimeException unknown) {
            return -1;
        }
    }

    /** The welcome page that pushes in as the wizard hands over to KOTH, then fades to dark. */
    private void finale(float c) {
        float in = motion ? spring(c / .3) : 1;
        var pose = g.getMatrices();
        pose.pushMatrix();
        float span = rightEdge - leftEdge;
        pose.translate(span * (1 - in), 0);
        edgeShadow(leftEdge, true, 1 - in);
        wallpaper();
        float text = motion ? ease((c - .18) / .22) : 1;
        String title = "Welcome to KOTH";
        ui.draw(g, title, CX - ui.width(title, 76, true) / 2, 350 + Math.round(10 * (1 - text)), 76, alpha(CREAM, text), true);
        String line = "You're all set, " + playerName() + ".";
        float sub = motion ? ease((c - .3) / .22) : 1;
        ui.draw(g, line, CX - ui.width(line, 26, false) / 2, 462, 26, alpha(CREAM, .82f * sub), false);
        pose.popMatrix();
    }

    // =====================================================================================================
    // Controls
    // =====================================================================================================

    /** Maps a preview drawn from (0, 0) onto the page at ({@code x}, {@code y}), scaled by {@code scale}. */
    private void design(float x, float y, float scale, Runnable draw) {
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        try {
            draw.run();
        } finally {
            pose.popMatrix();
        }
    }

    /**
     * A rounded panel with an optional 1-unit border. Small ones are painted at the screen's own pixel density with
     * white under their clear pixels, so their edges stay clean on these light pages (KothPaint's tiles are made for
     * dark menus and leave a faint dark fringe there); large ones use KothPaint.
     */
    private void panel(int x, int y, int w, int h, int r, int fill, int border, int op) {
        if (op <= 0 || w < 1 || h < 1) return;
        if ((long) w * h > 200_000) { paint().fadingPanel(g, x, y, w, h, r, fill, border, op); return; }
        float arc = Math.min(r, Math.min(w, h) / 2f) * 2;
        float strength = Math.min(255, op) / 255f;
        if ((fill >>> 24) != 0) {
            vector("panel:" + w + ":" + h + ":" + r, x, y, w, h, alpha(fill, (fill >>> 24) / 255f * strength), ppu,
                pen -> pen.fill(new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, arc, arc)));
        }
        if ((border >>> 24) != 0) {
            vector("ring:" + w + ":" + h + ":" + r, x, y, w, h, alpha(border, (border >>> 24) / 255f * strength), ppu, pen -> {
                pen.setStroke(new BasicStroke(1));
                pen.draw(new java.awt.geom.RoundRectangle2D.Float(.5f, .5f, w - 1, h - 1, arc - 1, arc - 1));
            });
        }
    }

    /** A soft drop shadow under a rounded rectangle on a light page. */
    private void shadow(int x, int y, int w, int h, int r, float strength) {
        softShadow(x, y, w, h, r, 30, 16, Math.min(1, strength * 3.4f));
    }

    /**
     * A blurred shadow: the rounded rectangle painted at half resolution, box-blurred three times (close to a
     * gaussian), cached by size and drawn black at {@code strength}, {@code dy} lower than the shape.
     */
    private void softShadow(int x, int y, int w, int h, int r, int blur, int dy, float strength) {
        softShadow(x, y, w, h, r, blur, dy, BLACK, strength);
    }

    private void softShadow(int x, int y, int w, int h, int r, int blur, int dy, int color, float strength) {
        if (strength <= .005f || w < 1 || h < 1) return;
        int pad = blur * 2, bw = w + pad * 2, bh = h + pad * 2;
        float density = .5f;
        int pw = Math.max(1, Math.round(bw * density)), ph = Math.max(1, Math.round(bh * density));
        paint().bitmap(g, "setup-shadow:" + w + "x" + h + ":" + r + ":" + blur, x - pad, y - pad + dy, bw, bh, alpha(color, strength), () -> {
            var bitmap = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            var pen = bitmap.createGraphics();
            try {
                pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                pen.scale(density, density);
                pen.setColor(java.awt.Color.WHITE);
                pen.fill(new java.awt.geom.RoundRectangle2D.Float(pad, pad, w, h, r * 2f, r * 2f));
            } finally {
                pen.dispose();
            }
            int[] argb = bitmap.getRGB(0, 0, pw, ph, null, 0, pw);
            int[] a = new int[argb.length];
            for (int i = 0; i < a.length; i++) a[i] = argb[i] >>> 24;
            int radius = Math.max(1, Math.round(blur * density / 2f));
            for (int pass = 0; pass < 3; pass++) boxBlur(a, pw, ph, radius);
            for (int i = 0; i < a.length; i++) argb[i] = Math.clamp(a[i], 0, 255) << 24 | 0xFFFFFF;
            bitmap.setRGB(0, 0, pw, ph, argb, 0, pw);
            return bitmap;
        });
    }

    /** One horizontal and one vertical box blur of {@code values} (w by h), in place. */
    private static void boxBlur(int[] values, int w, int h, int radius) {
        int[] line = new int[Math.max(w, h)];
        int span = radius * 2 + 1;
        for (int y = 0; y < h; y++) {
            int sum = 0;
            for (int i = -radius; i <= radius; i++) sum += values[y * w + Math.clamp(i, 0, w - 1)];
            for (int x = 0; x < w; x++) {
                line[x] = sum / span;
                sum += values[y * w + Math.min(w - 1, x + radius + 1)] - values[y * w + Math.max(0, x - radius)];
            }
            System.arraycopy(line, 0, values, y * w, w);
        }
        for (int x = 0; x < w; x++) {
            int sum = 0;
            for (int i = -radius; i <= radius; i++) sum += values[Math.clamp(i, 0, h - 1) * w + x];
            for (int y = 0; y < h; y++) {
                line[y] = sum / span;
                sum += values[Math.min(h - 1, y + radius + 1) * w + x] - values[Math.max(0, y - radius) * w + x];
            }
            for (int y = 0; y < h; y++) values[y * w + x] = line[y];
        }
    }

    private void fillRect(float x0, float y0, float x1, float y1, int color) {
        g.fill((int) Math.floor(x0), (int) Math.floor(y0), (int) Math.ceil(x1), (int) Math.ceil(y1), color);
    }

    private void primary(String key, String label, int x, int y, int w, int h, float fade, boolean live, Runnable action) {
        var paint = paint();
        int op = Math.round(255 * fade);
        float hv = hover(key, live && inside(x, y, w, h));
        var pose = g.getMatrices();
        pose.pushMatrix();
        float s = 1 - .03f * pressed(key);
        pose.translate(x + w / 2f, y + h / 2f);
        pose.scale(s, s);
        pose.translate(-(x + w / 2f), -(y + h / 2f));
        panel(x, y, w, h, h / 2, mix(BLUE, BLUE_HOVER, hv), 0, op);
        ui.draw(g, label, x + w / 2 - ui.width(label, 24, true) / 2, Math.round(y + h / 2f - ui.capMiddle(24, true)), 24, alpha(WHITE, fade), true);
        pose.popMatrix();
        if (live) hit(key, x, y, w, h, action);
    }

    private interface Glyph { void paint(Graphics2D pen, float size); }

    /** A round white button with a thin edge and a small shadow, holding a black glyph. */
    private void circleButton(String key, int x, int y, int d, float fade, boolean live, Runnable action, Glyph glyph) {
        var paint = paint();
        int op = Math.round(255 * fade);
        float hv = hover(key, live && inside(x, y, d, d));
        var pose = g.getMatrices();
        pose.pushMatrix();
        float s = 1 - .06f * pressed(key);
        pose.translate(x + d / 2f, y + d / 2f);
        pose.scale(s, s);
        pose.translate(-(x + d / 2f), -(y + d / 2f));
        softShadow(x, y, d, d, d / 2, 12, 4, .14f * fade);
        panel(x, y, d, d, d / 2, mix(WHITE, 0xFFF0F0F2, hv), alpha(BLACK, .08f), op);
        vector("glyph." + key, x, y, d, d, alpha(LABEL, fade), ppu, pen -> glyph.paint(pen, d));
        pose.popMatrix();
        if (live) hit(key, x, y, d, d, action);
    }

    /**
     * A segmented control: a grey capsule with a white knob that glides to the picked segment. {@code faces}, when
     * given, draws each label in its own typeface. {@code selected} below 0 leaves the knob out.
     */
    private void segmented(String key, int x, int y, int w, int h, String[] labels, KothTypography[] faces, int selected, IntConsumer pick) {
        var paint = paint();
        int pad = 4, segW = (w - pad * 2) / labels.length;
        panel(x, y, w, h, h / 2, TRACK, 0, 255);
        float visible = eased(key + ".knob.on", selected >= 0);
        if (selected >= 0) {
            Float stored = eased.get(key + ".knob");
            float at = stored == null ? selected : stored + (selected - stored) * (1 - (float) Math.exp(-frameSeconds * 16));
            if (!ghost) eased.put(key + ".knob", at);
            int kx = x + pad + Math.round(at * segW), kh = h - pad * 2;
            int op = Math.round(255 * visible);
            panel(kx - 1, y + pad + 2, segW + 2, kh + 1, kh / 2, alpha(BLACK, .06f * visible), 0, 255);
            panel(kx, y + pad, segW, kh, kh / 2, WHITE, alpha(BLACK, .04f), op);
        }
        for (int i = 0; i < labels.length; i++) {
            int sx = x + pad + i * segW;
            boolean on = i == selected;
            var face = faces != null ? faces[i] : ui;
            String label = face.fit(labels[i], segW - 20, 20, on);
            face.draw(g, label, sx + segW / 2 - face.width(label, 20, on) / 2, Math.round(y + h / 2f - face.capMiddle(20, on)), 20, LABEL, on);
            int index = i;
            hit(key + "." + i, sx, y, segW, h, () -> pick.accept(index));
        }
    }

    /** A round check: blue with a white tick when chosen, an empty grey ring otherwise. */
    private void radio(String key, int x, int y, boolean on) {
        var paint = paint();
        int d = 32;
        float k = eased(key, on);
        panel(x, y, d, d, d / 2, mix(RING, BLUE, k), 0, 255);
        int inner = Math.round(2.5f + (d / 2f - 2.5f) * k);
        if (inner < d / 2) panel(x + inner, y + inner, d - inner * 2, d - inner * 2, d / 2 - inner, BAND, 0, 255);
        if (k > .05f) {
            vector("tick", x, y, d, d, alpha(WHITE, k), ppu, pen -> {
                pen.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                var path = new Path2D.Float();
                path.moveTo(d * .29f, d * .52f);
                path.lineTo(d * .44f, d * .66f);
                path.lineTo(d * .71f, d * .36f);
                pen.draw(path);
            });
        }
    }

    private void toggle(String key, int x, int y, boolean on, float fade, Runnable flip) {
        var paint = paint();
        int op = Math.round(255 * fade);
        int w = 64, h = 38;
        float k = eased(key + ".on", on);
        panel(x, y, w, h, h / 2, mix(OFF, GREEN, k), 0, op);
        int knob = 32;
        int kx = x + 3 + Math.round(k * (w - knob - 6));
        panel(kx - 1, y + 4, knob + 2, knob + 1, knob / 2, alpha(BLACK, .1f * fade), 0, 255);
        panel(kx, y + 3, knob, knob, knob / 2, WHITE, 0, op);
        if (fade > .5f) hit(key, x, y, w, h, flip);
    }

    /** The spinning activity indicator: eight spokes, the lead one darkest. */
    private void spinner(float cx, float cy, float r, int color) {
        var paint = paint();
        var pose = g.getMatrices();
        int spokes = 8;
        int lead = motion ? (int) (clock * 10) % spokes : 0;
        for (int i = 0; i < spokes; i++) {
            int age = Math.floorMod(lead - i, spokes);
            float a = .2f + .8f * (1 - age / (float) spokes);
            pose.pushMatrix();
            pose.translate(cx, cy);
            pose.rotate((float) (i * 2 * Math.PI / spokes));
            panel(-2, Math.round(-r), 4, Math.round(r * .5f), 2, alpha(color, a), 0, 255);
            pose.popMatrix();
        }
    }

    private float pressed(String key) {
        if (!key.equals(pressKey)) return 0;
        double q = (System.nanoTime() - pressAt) / 220_000_000.0;
        return q >= 1 || q < 0 ? 0 : (float) Math.sin(Math.PI * q);
    }

    /** A settle with a touch of overshoot, like a page pushed by a spring; 0..1 in, about 0..1 out. */
    private static float spring(double t) {
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        double k = 1 - Math.exp(-6.5 * t) * Math.cos(2.2 * t);
        return (float) Math.min(1, k / (1 - Math.exp(-6.5) * Math.cos(2.2)));
    }

    private void hit(String key, int x, int y, int w, int h, Runnable action) {
        if (!ghost) hits.add(new Hit(key, x, y, w, h, action));
    }

    private boolean inside(int x, int y, int w, int h) {
        return !ghost && closingAt == 0 && mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private float eased(String key, boolean on) { return rated(key, on, 15); }

    /** Eased towards 0 or 1 at {@code rate} per second (higher is quicker). */
    private float rated(String key, boolean on, float rate) {
        Float stored = eased.get(key);
        float value = stored == null ? (on ? 1f : 0f) : stored;
        if (!ghost) {
            value += ((on ? 1 : 0) - value) * (1 - (float) Math.exp(-frameSeconds * rate));
            if (Math.abs((on ? 1 : 0) - value) < .002f) value = on ? 1 : 0;
            eased.put(key, value);
        }
        return value;
    }

    private KothTypography specimen(String family) {
        return specimens.computeIfAbsent(family, name -> {
            var face = new KothTypography(client.getTextureManager());
            face.family(name);
            return face;
        });
    }

    private List<String> wrap(String text, int max, int size) {
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (ui.width(candidate, size, false) > max && !line.isEmpty()) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }

    private String playerName() {
        try {
            String name = client.getSession().getUsername();
            return name == null || name.isBlank() ? "Player" : name;
        } catch (RuntimeException missing) {
            return "Player";
        }
    }

    /** A white shape painted with Java2D antialiasing at {@code density} pixels per unit, cached and drawn tinted. */
    private void vector(String name, int x, int y, int w, int h, int color, double density, Consumer<Graphics2D> painter) {
        painted(name, x, y, w, h, color, density, pen -> {
            pen.setColor(java.awt.Color.WHITE);
            painter.accept(pen);
        });
    }

    /** A picture painted in its own colours at the screen's pixel density, cached and drawn tinted. */
    private void painted(String name, int x, int y, int w, int h, int color, Consumer<Graphics2D> painter) {
        painted(name, x, y, w, h, color, ppu, painter);
    }

    private void painted(String name, int x, int y, int w, int h, int color, double density, Consumer<Graphics2D> painter) {
        if ((color >>> 24) == 0 || w < 1 || h < 1) return;
        int pw = Math.max(1, (int) Math.ceil(w * density)), ph = Math.max(1, (int) Math.ceil(h * density));
        paint().bitmap(g, "setup-vector:" + name + ":" + pw + "x" + ph, x, y, w, h, color, () -> {
            var bitmap = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            var pen = bitmap.createGraphics();
            try {
                pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                pen.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                pen.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                pen.scale(pw / (double) w, ph / (double) h);
                painter.accept(pen);
            } finally {
                pen.dispose();
            }
            bleed(bitmap);
            return bitmap;
        });
    }

    /** Gives fully clear pixels the colour of a painted neighbour, so filtering never mixes black into an edge. */
    private static void bleed(BufferedImage bitmap) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        int[] from = bitmap.getRGB(0, 0, w, h, null, 0, w), to = from.clone();
        for (int i = 0; i < from.length; i++) {
            if (from[i] >>> 24 != 0) continue;
            int x = i % w, y = i / w, found = 0xFFFFFF;
            search:
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx, ny = y + dy;
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h || from[ny * w + nx] >>> 24 == 0) continue;
                    found = from[ny * w + nx] & 0xFFFFFF;
                    break search;
                }
            }
            to[i] = found;
        }
        bitmap.setRGB(0, 0, w, h, to, 0, w);
    }

    // =====================================================================================================
    // Choices
    // =====================================================================================================

    private static List<Map.Entry<String, List<JsonElement>>> themes() {
        var catalog = KothClient.catalog();
        var result = new ArrayList<Map.Entry<String, List<JsonElement>>>();
        if (catalog == null || catalog.themes() == null) return result;
        for (var entry : catalog.themes().entrySet()) if (entry.getKey().startsWith("sig_")) result.add(entry);
        if (result.isEmpty()) for (var entry : catalog.themes().entrySet()) if (result.size() < 16) result.add(entry);
        return result.size() > 16 ? result.subList(0, 16) : result;
    }

    private static int hex(List<JsonElement> palette, int index, int fallback) {
        try {
            return 0xFF000000 | Integer.parseInt(palette.get(index).getAsString().replace("#", "").substring(0, 6), 16);
        } catch (RuntimeException invalid) {
            return fallback;
        }
    }

    /** Whether the GUI you chose is wearing this theme (each GUI keeps its own). */
    private static boolean isTheme(KothSettings.Preferences prefs, String key, int color) {
        return switch (prefs.guiStyle) {
            case "PvP" -> (prefs.pvpAccent & 0xFFFFFF) == (color & 0xFFFFFF);
            case "Dropdown" -> key.equals(prefs.dropdownTheme);
            default -> key.equals(prefs.dashboardTheme);
        };
    }

    /** One theme for every GUI, so the look stays the same whichever layout you choose next. */
    private void applyTheme(KothSettings settings, Map.Entry<String, List<JsonElement>> theme) {
        var prefs = settings.preferences;
        String key = theme.getKey();
        int color = hex(theme.getValue(), 1, accent());
        prefs.dashboardTheme = key;
        prefs.dashboardAccent = color;
        prefs.customAccent = 0;
        prefs.dropdownTheme = key;
        prefs.dropdownAccent = color;
        prefs.dropdownCustomAccent = 0;
        prefs.pvpAccent = color;
        prefs.pvpAccent2 = mix(color, hex(theme.getValue(), 2, color), .4f) | 0xFF000000;
        lookChanged(settings);
    }

    private static int currentQuality(KothSettings.Preferences prefs) {
        if (prefs.frosted && prefs.ambient) return 2;
        return prefs.translucent ? 1 : 0;
    }

    private static void applyQuality(KothSettings.Preferences prefs, int index) {
        switch (index) {
            case 0 -> { prefs.frosted = false; prefs.translucent = false; prefs.ambient = false; prefs.motion = false; }
            case 1 -> { prefs.frosted = false; prefs.translucent = true; prefs.ambient = false; prefs.motion = true; }
            default -> { prefs.frosted = true; prefs.translucent = true; prefs.ambient = true; prefs.motion = true; }
        }
    }

    /**
     * On a first run only, sets the effects for this PC from the graphics renderer's name: software and phone GPUs get
     * Performance, integrated GPUs Balanced, the rest Ultra. Left alone when the name can't be read.
     */
    private void decideQuality(KothSettings settings) {
        var prefs = settings.preferences;
        if (prefs.onboarded) return;
        String renderer;
        try {
            renderer = String.valueOf(org.lwjgl.opengl.GL11.glGetString(org.lwjgl.opengl.GL11.GL_RENDERER)).toLowerCase(Locale.ROOT);
        } catch (Throwable unavailable) {
            return;
        }
        if (renderer.isBlank() || renderer.equals("null")) return;
        int quality;
        if (renderer.matches(".*(llvmpipe|softpipe|software|swiftshader|gl4es|mali|adreno|powervr|videocore).*")) quality = 0;
        else if (renderer.matches(".*(intel|uhd|iris|apple|zink|angle|radeon(\\(tm\\))? graphics|vega \\d+ graphics).*")) quality = 1;
        else quality = 2;
        applyQuality(prefs, quality);
        settings.save();
        detectedQuality = quality;
    }

    private void cycle(int delta) {
        var settings = settings();
        if (settings == null) return;
        var prefs = settings.preferences;
        switch (step) {
            case P_LOOK -> {
                var themes = themes();
                if (themes.isEmpty()) return;
                int at = 0;
                for (int i = 0; i < themes.size(); i++) if (isTheme(prefs, themes.get(i).getKey(), hex(themes.get(i).getValue(), 1, 0))) at = i;
                applyTheme(settings, themes.get(Math.floorMod(at + delta, themes.size())));
            }
            case P_LAYOUT -> {
                int at = Arrays.asList(STYLES).indexOf(prefs.guiStyle);
                prefs.guiStyle = STYLES[Math.floorMod(at + delta, STYLES.length)];
                settings.save();
            }
            case P_HUD -> {
                int at = currentPreset(prefs);
                applyPreset(settings, Math.floorMod((at < 0 ? (delta > 0 ? -1 : 0) : at) + delta, HUD_PRESETS.length));
            }
            default -> { return; }
        }
        KothUiSounds.click();
    }

    private KeyBinding openBinding() {
        for (KeyBinding binding : client.options.allKeys) if (binding.getId().equals("key.kothclient.open")) return binding;
        return null;
    }

    // =====================================================================================================
    // Flow
    // =====================================================================================================

    private void next() {
        if (step >= STEP_COUNT - 1) finish(true);
        else go(step + 1);
    }

    private void go(int target) {
        target = Math.clamp(target, 0, STEP_COUNT - 1);
        if (target == step || closingAt != 0) return;
        capturing = false;
        accessOpen = false;
        previous = step;
        direction = target > step ? 1 : -1;
        step = target;
        stepAt = System.nanoTime();
        // Player heads and other pictures load in the background; take them in now.
        for (GuiShot shot : shots.values()) shot.refresh(60_000_000L);
        KothUiSounds.category();
    }

    private void finish(boolean open) {
        if (closingAt != 0) return;
        capturing = false;
        accessOpen = false;
        openAfter = open;
        var settings = settings();
        if (settings != null) {
            settings.preferences.onboarded = true;
            settings.save();
        }
        closingAt = System.nanoTime();
        if (open) KothUiSounds.whoosh();
        else KothUiSounds.panelClose();
    }

    private void leave() {
        var settings = settings();
        boolean fromMenu = parent instanceof dev.koth.ui.screen.DashboardBase;
        Screen root = parent instanceof dev.koth.ui.screen.DashboardBase base ? base.returnScreen() : parent;
        if (settings == null || !(openAfter || fromMenu)) {
            client.setScreen(parent);
            return;
        }
        switch (settings.preferences.guiStyle) {
            case "Orbit" -> KothClient.openOrbit(root);
            case "PvP" -> KothClient.openPvp(root);
            case "Dropdown" -> KothClient.openDropdown(root);
            default -> KothClient.openDashboard(root);
        }
        if (client.currentScreen == this) client.setScreen(root);
    }

    @Override
    public void removed() {
        for (var specimen : specimens.values()) specimen.close();
        specimens.clear();
        for (var shot : shots.values()) shot.close();
        shots.clear();
        super.removed();
    }

    // =====================================================================================================
    // Input
    // =====================================================================================================

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closingAt != 0) return true;
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(click, doubled);
        double x = (click.x() / unitX - offX) / canvas, y = (click.y() / unitY - offY) / canvas;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!hit.has(x, y)) continue;
            if (!hit.key().startsWith("key.")) capturing = false;
            if (!hit.key().startsWith("access.") && !hit.key().equals("nav.access")) accessOpen = false;
            if (!hit.key().startsWith("nav.") && !hit.key().equals("access.card")) KothUiSounds.click();
            pressKey = hit.key();
            pressAt = System.nanoTime();
            hit.action().run();
            return true;
        }
        capturing = false;
        accessOpen = false;
        if (step == P_HELLO) go(P_LOOK);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (closingAt != 0) return true;
        if (capturing) {
            capturing = false;
            if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_UNKNOWN) {
                var binding = openBinding();
                if (binding != null) {
                    binding.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(key));
                    KeyBinding.updateKeysByCode();
                    client.options.write();
                }
                var set = board == null ? null : board.find(key);
                if (set != null) ripple(set, .9f);
                KothUiSounds.keyLatch();
            }
            return true;
        }
        if (step == P_KEY && key != GLFW.GLFW_KEY_UNKNOWN && key == boundCode(openBinding())) {
            finish(true);
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                if (accessOpen) accessOpen = false;
                else finish(false);
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_RIGHT -> {
                pressKey = "nav.next";
                pressAt = System.nanoTime();
                next();
            }
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_BACKSPACE -> {
                if (step > P_LOOK) go(step - 1);
            }
            case GLFW.GLFW_KEY_UP -> cycle(-1);
            case GLFW.GLFW_KEY_DOWN -> cycle(1);
            default -> { return super.keyPressed(input); }
        }
        return true;
    }
}
