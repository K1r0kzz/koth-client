package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import com.google.gson.JsonElement;
import dev.koth.client.KothClient;
import dev.koth.config.KothSettings;
import dev.koth.render.KothTypography;
import dev.koth.ui.KothUiScale;
import dev.koth.ui.KothUiSounds;
import java.awt.BasicStroke;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Setup wizard: five short steps (look, interface, quality, keys and sound, summary) in a window over the menu.
 * Every choice applies at once, so the wizard itself takes on the theme and typeface as you pick them. Esc skips it
 * at any time; Settings › Run setup again opens it later. Laid out in 1080p units and scaled with the window.
 */
public final class KothSetupWizard extends Screen {
    private static final Identifier LOGO = Identifier.of("kothclient", "textures/gui/summit.png");
    private static final String[] RAIL = {"Look", "Interface", "Quality", "Keys and sound", "Ready"};
    private static final String[] RAIL_TEXT = {"Theme and typeface", "Dashboard, Dropdown or Orbit", "Glass, blur and motion",
        "Menu key and volume", "Check and open"};
    private static final String[] STYLES = {"Dashboard", "Dropdown", "Orbit"};
    private static final String[] STYLE_TEXT = {
        "A sidebar of categories and module cards, with search and a live preview.",
        "Category columns you can drag anywhere on the screen.",
        "Categories on a ring. Scroll or drag to turn it, Enter to open."};
    private static final String[] QUALITY = {"Performance", "Balanced", "Ultra"};
    private static final String[] QUALITY_TEXT = {"For lower-end PCs", "Smooth on most PCs", "Every effect on"};
    private static final String[] FEATURES = {"Background blur", "Glass panels", "Ambient light", "Animations"};
    private static final boolean[][] QUALITY_FEATURES = {
        {false, false, false, false}, {false, true, false, true}, {true, true, true, true}};
    private static final int STEPS = RAIL.length;
    private static final long STEP_NS = 420_000_000L, OPEN_NS = 480_000_000L, CLOSE_NS = 240_000_000L;
    private static final int WHITE = 0xFFFFFFFF;

    private record Hit(String key, int x, int y, int w, int h, Runnable action) {
        boolean has(double px, double py) { return px >= x && py >= y && px < x + w && py < y + h; }
    }

    private record Slider(String key, int x, int y, int w, int h, double min, double max, double step, DoubleConsumer set) {}

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();
    private final Map<String, KothTypography> specimens = new HashMap<>();
    private final Map<String, Float> eased = new HashMap<>();
    private Slider dragging;
    private int step, previous = -1, direction = 1, reached;
    private boolean capturing, ghost, openAfter;
    private long openedAt, stepAt, closingAt, lastFrame, keySetAt;
    private float railY = Float.NaN, frameSeconds;
    private int shownAccent, surface;
    private DrawContext g;
    private int sw = 1920, sh = 1080, mx, my;
    private float unitX = 1, unitY = 1;
    private double ppu = 1;

    public KothSetupWizard(Screen parent) {
        super(Text.literal("KOTH Setup"));
        this.parent = parent;
    }

    @Override protected void init() { if (openedAt == 0) KothUiSounds.panelOpen(); }
    @Override public boolean shouldPause() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    /** Autotest: jump straight to a step without sound or animation. */
    public void showStep(int index) {
        step = Math.clamp(index, 0, STEPS - 1);
        reached = Math.max(reached, step);
        previous = -1;
        stepAt = System.nanoTime() - STEP_NS;
    }

    /** Autotest: move to a step the way Continue and Back do, with the slide. */
    public void goTo(int index) { go(index); }

    private static KothSettings settings() { return KothClient.settings(); }

    // =====================================================================================================
    // Frame
    // =====================================================================================================

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        beginFrame();
        if (client != null && client.world != null) {
            super.renderBackground(context, mouseX, mouseY, delta);
            context.fill(0, 0, width, height, 0x8C05030A);
        } else {
            background(context, width, height, mouseX, mouseY);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        var settings = settings();
        if (settings == null) { client.setScreen(parent); return; }
        g = context;
        long now = System.nanoTime();
        if (openedAt == 0) openedAt = stepAt = now;
        frameSeconds = lastFrame == 0 ? 0 : (float) Math.min(.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        if (closingAt != 0 && now - closingAt >= CLOSE_NS) { leave(); return; }

        int fbW = Math.max(1, client.getWindow().getFramebufferWidth()), fbH = Math.max(1, client.getWindow().getFramebufferHeight());
        float ui = KothUiScale.resolution(fbW, fbH);
        sw = Math.max(320, Math.round(fbW / ui));
        sh = Math.max(240, Math.round(fbH / ui));
        unitX = (float) width / sw;
        unitY = (float) height / sh;
        ppu = fbW / (double) sw;
        mx = (int) (mouseX / unitX);
        my = (int) (mouseY / unitY);
        type().family(settings.preferences.uiFont);
        for (var specimen : specimens.values()) specimen.beginFrame();
        hits.clear();
        sliders.clear();

        // The accent glides to a new theme instead of snapping.
        int target = accent();
        shownAccent = shownAccent == 0 ? target : mix(shownAccent, target, 1 - (float) Math.exp(-frameSeconds * 11));
        surface = mix(0xFF0B0911, shownAccent, .035f);

        float open = ease((now - openedAt) / (double) OPEN_NS);
        float close = closingAt == 0 ? 0 : ease((now - closingAt) / (double) CLOSE_NS);
        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.scale(unitX, unitY);
            drawWindow(settings, open * (1 - close), open, close);
        } finally {
            pose.popMatrix();
        }
    }

    private void drawWindow(KothSettings settings, float fade, float open, float close) {
        var paint = paint();
        int ww = Math.min(1180, sw - 80), wh = Math.min(700, sh - 80);
        int wx = (sw - ww) / 2, wy = (sh - wh) / 2;
        int op = Math.round(255 * fade);
        var pose = g.getMatrices();
        pose.pushMatrix();
        float scale = .965f + .035f * open - .015f * close;
        pose.translate(sw / 2f, sh / 2f + 12 * (1 - open));
        pose.scale(scale, scale);
        pose.translate(-sw / 2f, -sh / 2f);

        // Depth from a soft shadow under the window, then the window itself.
        for (int i = 3; i >= 1; i--) {
            paint.fadingPanel(g, wx - 8 * i, wy - 8 * i + 14, ww + 16 * i, wh + 16 * i, 22 + 8 * i, alpha(0xFF000000, .09f), 0, op);
        }
        paint.glassCard(g, wx, wy, ww, wh, 22, alpha(surface, .98f), alpha(surface, .95f), alpha(WHITE, .11f), op);

        boolean rail = ww >= 960;
        int rw = rail ? 300 : 0;
        if (rail) drawRail(wx, wy, rw, wh, fade);

        int cx = wx + rw + (rail ? 56 : 40), cw = ww - rw - (rail ? 112 : 80);
        int top = wy + 50;
        int footerY = wy + wh - 46 - 44;
        int bodyY = top + 104, bodyH = footerY - 30 - bodyY;
        float t = ease((System.nanoTime() - stepAt) / (double) STEP_NS);
        if (previous >= 0 && previous != step && t < 1) {
            ghost = true;
            float out = (1 - t) * (1 - t);
            pose.pushMatrix();
            pose.translate(-direction * 32 * t, 0);
            drawStep(settings, previous, cx, top, cw, bodyY, bodyH, fade * out);
            pose.popMatrix();
            ghost = false;
        }
        pose.pushMatrix();
        pose.translate(direction * 44 * (1 - t), 0);
        drawStep(settings, step, cx, top, cw, bodyY, bodyH, fade * t);
        pose.popMatrix();

        drawFooter(settings, cx, cw, footerY, fade);
        pose.popMatrix();
    }

    // =====================================================================================================
    // Rail: brand, the five steps, how to leave
    // =====================================================================================================

    private void drawRail(int wx, int wy, int rw, int wh, float fade) {
        var paint = paint();
        var type = type();
        int accent = shownAccent;
        int op = Math.round(255 * fade);
        g.fill(wx + rw, wy + 26, wx + rw + 1, wy + wh - 26, alpha(WHITE, .07f * fade));

        int bx = wx + 32, by = wy + 34;
        g.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, bx, by, 0, 0, 32, 32, 128, 128, 128, 128, alpha(WHITE, fade));
        type.draw(g, "KOTH", bx + 44, by + 7, 19, alpha(INK, fade), true);
        type.draw(g, "Setup", bx + 44 + type.width("KOTH", 19, true) + 7, by + 7, 19, alpha(MUTED, fade), false);

        int listY = wy + 128, rowH = Math.clamp((wh - 128 - 110) / STEPS, 52, 84);
        float target = listY + step * rowH;
        railY = Float.isNaN(railY) ? target : railY + (target - railY) * (1 - (float) Math.exp(-frameSeconds * 13));
        paint.fadingPanel(g, wx + 18, Math.round(railY) - 15, rw - 36, 60, 14, alpha(WHITE, .045f), alpha(WHITE, .05f), op);

        for (int i = 0; i < STEPS; i++) {
            int y = listY + i * rowH;
            int dot = 30, dx = wx + 34, dy = y - 1;
            if (i < STEPS - 1) {
                float lit = eased("rail.line." + i, i < step);
                int line = mix(mix(surface, WHITE, .10f), accent, .8f * lit);
                g.fill(dx + dot / 2 - 1, dy + dot + 7, dx + dot / 2 + 1, y + rowH - 9, alpha(line, fade));
            }
            boolean done = i < step, current = i == step;
            float d = eased("rail.done." + i, done), c = eased("rail.current." + i, current);
            int fill = mix(mix(surface, WHITE, .02f), accent, d);
            fill = mix(fill, mix(surface, accent, .2f), c * (1 - d));
            int border = mix(mix(surface, WHITE, .2f), accent, Math.max(c, d));
            paint.fadingPanel(g, dx, dy, dot, dot, dot / 2, fill, border, op);
            if (d > .02f) {
                vector("check@" + dot, dx, dy, dot, dot, alpha(readable(accent), fade * d), pen -> check(pen, dot, dot, 2.6f));
            }
            if (d < .98f) {
                String number = String.valueOf(i + 1);
                int color = mix(MUTED, mix(accent, INK, .35f), c);
                type.draw(g, number, dx + dot / 2 - type.width(number, 13, true) / 2, dy + 8, 13, alpha(color, fade * (1 - d)), true);
            }
            boolean clickable = i <= reached && i != step;
            boolean hovered = clickable && !ghost && inside(wx + 18, y - 15, rw - 36, 60);
            float hv = hover("setup.rail." + i, hovered);
            int titleColor = current ? INK : mix(i <= reached ? mix(INK, MUTED, .3f) : MUTED, INK, hv);
            type.draw(g, RAIL[i], dx + dot + 16, y + 1, 15, alpha(titleColor, fade), current);
            type.draw(g, RAIL_TEXT[i], dx + dot + 16, y + 21, 12, alpha(MUTED, fade * (current ? 1 : .75f)), false);
            int index = i;
            if (clickable) hit("setup.rail." + i, wx + 18, y - 15, rw - 36, 60, () -> go(index));
        }

        type.draw(g, "Esc skips setup.", wx + 34, wy + wh - 62, 12, alpha(MUTED, fade), false);
        type.draw(g, "Run it again any time from Settings.", wx + 34, wy + wh - 43, 12, alpha(MUTED, .7f * fade), false);
    }

    // =====================================================================================================
    // Steps
    // =====================================================================================================

    private void drawStep(KothSettings settings, int index, int x, int y, int w, int bodyY, int bodyH, float fade) {
        if (fade <= .01f) return;
        float body = ghost ? fade : fade * ease((System.nanoTime() - stepAt - 70_000_000L) / (double) STEP_NS);
        float rise = ghost ? 0 : 10 * (1 - ease((System.nanoTime() - stepAt - 70_000_000L) / (double) STEP_NS));
        var type = type();
        var prefs = settings.preferences;
        String title = switch (index) {
            case 0 -> "Welcome, " + playerName();
            case 1 -> "Choose a layout";
            case 2 -> "Quality";
            case 3 -> "Keys and sound";
            default -> "You're all set";
        };
        String subtitle = switch (index) {
            case 0 -> "Pick a theme and a typeface. Everything here can be changed later in Settings.";
            case 1 -> "Three ways to reach the same modules. The menu key opens the one you pick.";
            case 2 -> "How much glass, blur and motion the interface uses.";
            case 3 -> "The key that opens KOTH, and how loud the interface is.";
            default -> "Here is what you picked. Click a row to change it.";
        };
        int titleX = x;
        if (index == STEPS - 1) {
            // A check that pops in once, beside the title.
            float pop = easeBack((System.nanoTime() - stepAt - 120_000_000L) / 380_000_000.0);
            int size = 40;
            var pose = g.getMatrices();
            pose.pushMatrix();
            pose.translate(x + size / 2f, y + size / 2f - 1);
            pose.scale(Math.max(.01f, pop), Math.max(.01f, pop));
            paint().fadingPanel(g, -size / 2, -size / 2, size, size, size / 2, shownAccent, 0, Math.round(255 * fade));
            vector("check@" + size, -size / 2, -size / 2, size, size, alpha(readable(shownAccent), fade), pen -> check(pen, size, size, 3.4f));
            pose.popMatrix();
            titleX += size + 16;
        }
        type.heading(g, title, titleX, y, 34, alpha(INK, fade));
        type.draw(g, subtitle, x, y + 52, 15, alpha(MUTED, fade), false);
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(0, rise);
        switch (index) {
            case 0 -> look(settings, x, bodyY, w, bodyH, body);
            case 1 -> layouts(settings, x, bodyY, w, bodyH, body);
            case 2 -> quality(settings, x, bodyY, w, bodyH, body);
            case 3 -> keys(settings, x, bodyY, w, bodyH, body);
            default -> summary(settings, x, bodyY, w, bodyH, body);
        }
        pose.popMatrix();
    }

    // ---- 1. Look ------------------------------------------------------------------------------------------

    private void look(KothSettings settings, int x, int y, int w, int h, float fade) {
        var paint = paint();
        var type = type();
        var prefs = settings.preferences;
        int op = Math.round(255 * fade);
        var themes = themes();
        int cols = 4, gap = 12;
        int gridH = h - 84;
        int rows = Math.max(1, (themes.size() + cols - 1) / cols);
        int cw = (w - gap * (cols - 1)) / cols, ch = Math.clamp((gridH - gap * (rows - 1)) / rows, 52, 92);
        for (int i = 0; i < themes.size(); i++) {
            var entry = themes.get(i);
            var palette = entry.getValue();
            String key = entry.getKey();
            int tAccent = hex(palette, 1, shownAccent), bg = hex(palette, 3, 0xFF0B0A0E), card = hex(palette, 4, 0xFF1A1820);
            int px = x + (i % cols) * (cw + gap), baseY = y + (i / cols) * (ch + gap);
            boolean selected = key.equals(prefs.dashboardTheme);
            float hv = hover("setup.theme." + key, inside(px, baseY, cw, ch));
            int py = baseY - Math.round(2 * hv);
            float sel = eased("setup.theme.sel." + key, selected);
            if (sel > .01f) {
                paint.fadingPanel(g, px - 4, py - 4, cw + 8, ch + 8, 16, 0, alpha(tAccent, sel), op);
                paint.fadingPanel(g, px - 3, py - 3, cw + 6, ch + 6, 15, 0, alpha(tAccent, .55f * sel), op);
            }
            paint.fadingPanel(g, px, py, cw, ch, 12, mix(bg, card, .55f + .3f * hv), alpha(WHITE, .06f + .1f * hv), op);
            // A switch and a slider in the theme's own colours.
            int sx = px + 14, sy = py + 14;
            paint.fadingPanel(g, sx, sy, 30, 16, 8, tAccent, 0, op);
            paint.fadingPanel(g, sx + 16, sy + 2, 12, 12, 6, readable(tAccent) == WHITE ? WHITE : bg, 0, op);
            int tx = sx + 42, tw = cw - 42 - 28;
            if (tw > 20) {
                paint.fadingPanel(g, tx, sy + 6, tw, 4, 2, mix(card, WHITE, .14f), 0, op);
                int filled = Math.round(tw * .62f);
                paint.fadingPanel(g, tx, sy + 6, filled, 4, 2, tAccent, 0, op);
                paint.fadingPanel(g, tx + filled - 5, sy + 3, 10, 10, 5, WHITE, 0, op);
            }
            String name = palette.isEmpty() ? key : palette.getFirst().getAsString();
            if (name.startsWith("KOTH ")) name = name.substring(5);
            type.draw(g, type.fit(name, cw - 52, 13, true), px + 14, py + ch - 26, 13, alpha(INK, fade), true);
            if (sel > .01f) {
                int b = 18, bxp = px + cw - 14 - b, byp = py + ch - 14 - b + 2;
                paint.fadingPanel(g, bxp, byp, b, b, b / 2, alpha(tAccent, sel), 0, op);
                vector("check@" + b, bxp, byp, b, b, alpha(readable(tAccent), fade * sel), pen -> check(pen, b, b, 2f));
            }
            hit("setup.theme." + key, px, baseY, cw, ch, () -> applyTheme(settings, key, tAccent));
        }

        // Typeface: each choice written in its own face.
        int fy = y + rows * ch + (rows - 1) * gap + 26;
        type.draw(g, "Typeface", x, fy + 15, 15, alpha(INK, fade), true);
        int chipX = x + type.width("Typeface", 15, true) + 28, chipW = Math.min(170, (x + w - chipX - 2 * 10) / 3), chipH = 46;
        for (int i = 0; i < KothTypography.FAMILIES.size(); i++) {
            String family = KothTypography.FAMILIES.get(i);
            int px = chipX + i * (chipW + 10);
            boolean selected = family.equals(prefs.uiFont);
            float hv = hover("setup.font." + family, inside(px, fy, chipW, chipH));
            float sel = eased("setup.font.sel." + family, selected);
            int fill = mix(mix(surface, WHITE, .04f + .03f * hv), shownAccent, .16f * sel);
            int border = mix(mix(surface, WHITE, .1f + .1f * hv), shownAccent, sel);
            paint.fadingPanel(g, px, fy, chipW, chipH, 12, fill, border, op);
            var face = specimen(family);
            String label = family.equals("System") ? "System" : family;
            int lift = family.equals("System") ? 2 : 0;
            face.draw(g, label, px + chipW / 2 - face.width(label, 16, false) / 2, fy + 14 - lift, 16, alpha(INK, fade), false);
            hit("setup.font." + family, px, fy, chipW, chipH, () -> { prefs.uiFont = family; settings.save(); });
        }
    }

    // ---- 2. Interface -------------------------------------------------------------------------------------

    private void layouts(KothSettings settings, int x, int y, int w, int h, float fade) {
        var paint = paint();
        var type = type();
        var prefs = settings.preferences;
        int op = Math.round(255 * fade);
        int gap = 18, cw = (w - gap * 2) / 3, ch = Math.min(h - 6, 396);
        for (int i = 0; i < STYLES.length; i++) {
            String style = STYLES[i];
            int px = x + i * (cw + gap);
            boolean selected = style.equals(prefs.guiStyle);
            float hv = hover("setup.style." + style, inside(px, y, cw, ch));
            float sel = eased("setup.style.sel." + style, selected);
            card(px, y, cw, ch, hv, sel, op);
            int vx = px + 14, vy = y + 14, vw = cw - 28, vh = Math.max(90, ch - 162);
            paint.fadingPanel(g, vx, vy, vw, vh, 12, mix(surface, 0xFF000000, .35f), alpha(WHITE, .05f), op);
            switch (i) {
                case 0 -> previewDashboard(vx, vy, vw, vh, fade, sel);
                case 1 -> previewDropdown(vx, vy, vw, vh, fade, sel);
                default -> previewOrbit(vx, vy, vw, vh, fade, sel);
            }
            type.draw(g, style, px + 20, vy + vh + 22, 18, alpha(INK, fade), true);
            int ty = vy + vh + 50;
            for (String line : wrap(STYLE_TEXT[i], cw - 40, 13)) {
                type.draw(g, line, px + 20, ty, 13, alpha(MUTED, fade), false);
                ty += 20;
            }
            badge(px + cw - 20 - 22, vy + vh + 20, 22, sel, fade);
            hit("setup.style." + style, px, y, cw, ch, () -> { prefs.guiStyle = style; settings.save(); });
        }
    }

    private void previewDashboard(int x, int y, int w, int h, float fade, float sel) {
        var paint = paint();
        int op = Math.round(255 * fade);
        int accent = shownAccent;
        int side = Math.round(w * .24f);
        paint.fadingPanel(g, x + 10, y + 10, side, h - 20, 8, mix(surface, WHITE, .05f), 0, op);
        for (int r = 0; r < 6; r++) {
            int color = r == 1 ? mix(mix(surface, WHITE, .2f), accent, .4f + .6f * sel) : mix(surface, WHITE, .16f);
            paint.fadingPanel(g, x + 18, y + 22 + r * 18, side - 22 - (r % 3) * 6, 6, 3, color, 0, op);
        }
        int gx = x + side + 18, gw = w - side - 28, cardW = (gw - 8) / 2, cardH = (h - 20 - 16) / 3;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 2; c++) {
                int px = gx + c * (cardW + 8), py = y + 10 + r * (cardH + 8);
                boolean lit = r == 0 && c == 0;
                paint.fadingPanel(g, px, py, cardW, cardH, 7, mix(surface, WHITE, .05f),
                    lit ? alpha(accent, .4f + .5f * sel) : alpha(WHITE, .05f), op);
                paint.fadingPanel(g, px + 8, py + 9, 8, 8, 4, lit ? accent : mix(surface, WHITE, .2f), 0, op);
                paint.fadingPanel(g, px + 22, py + 10, Math.max(4, cardW - 44), 5, 2, mix(surface, WHITE, .2f), 0, op);
                paint.fadingPanel(g, px + 8, py + 24, Math.max(4, cardW - 30), 4, 2, mix(surface, WHITE, .1f), 0, op);
            }
        }
    }

    private void previewDropdown(int x, int y, int w, int h, float fade, float sel) {
        var paint = paint();
        int op = Math.round(255 * fade);
        int accent = shownAccent;
        int colW = (w - 20 - 16) / 3;
        int[] rows = {Math.max(3, (h - 60) / 16), Math.max(2, (h - 60) / 16 - 2), Math.max(2, (h - 60) / 16 - 1)};
        for (int c = 0; c < 3; c++) {
            int px = x + 10 + c * (colW + 8), py = y + 12 + (c == 1 ? 10 : 0);
            int colH = 22 + rows[c] * 16 + 6;
            paint.fadingPanel(g, px, py, colW, colH, 8, mix(surface, WHITE, .05f), alpha(WHITE, .05f), op);
            paint.fadingPanel(g, px + 8, py + 8, colW / 2, 6, 3, mix(surface, WHITE, .3f), 0, op);
            for (int r = 0; r < rows[c]; r++) {
                boolean on = (c == 0 && r == 1) || (c == 2 && r == 3);
                int color = on ? mix(mix(surface, WHITE, .2f), accent, .45f + .55f * sel) : mix(surface, WHITE, .12f);
                paint.fadingPanel(g, px + 8, py + 24 + r * 16, colW - 16 - (r % 2) * 10, 8, 4, color, 0, op);
            }
        }
    }

    private void previewOrbit(int x, int y, int w, int h, float fade, float sel) {
        var paint = paint();
        int op = Math.round(255 * fade);
        int accent = shownAccent;
        float cx = x + w / 2f, cy = y + h * .47f, rx = w * .38f, ry = h * .2f;
        vector("setup-orbit@" + w + "x" + h, x, y, w, h, alpha(WHITE, .5f * fade), pen -> {
            for (int i = 0; i < 90; i++) {
                double a = i * 2 * Math.PI / 90, depth = (Math.sin(a) + 1) / 2;
                double size = 1.1 + 1.1 * depth;
                pen.setColor(new java.awt.Color(1f, 1f, 1f, (float) (.25 + .5 * depth)));
                pen.fill(new Ellipse2D.Double(w / 2.0 + rx * Math.cos(a) - size / 2, h * .47 + ry * Math.sin(a) - size / 2, size, size));
            }
        });
        int nodes = 7;
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < nodes; i++) {
                double a = Math.PI / 2 + i * 2 * Math.PI / nodes;
                double depth = (Math.sin(a) + 1) / 2;
                if ((depth < .5) != (pass == 0)) continue;
                int d = (int) Math.round(10 + 14 * depth);
                int nx = Math.round(cx + rx * (float) Math.cos(a)) - d / 2, ny = Math.round(cy + ry * (float) Math.sin(a)) - d / 2;
                boolean front = i == 0;
                int fill = front ? mix(mix(surface, WHITE, .25f), accent, .5f + .5f * sel) : mix(surface, WHITE, (float) (.08 + .14 * depth));
                paint.fadingPanel(g, nx, ny, d, d, d / 2, fill, alpha(WHITE, .08f), op);
            }
            if (pass == 0) {
                int core = 42;
                paint.fadingPanel(g, Math.round(cx) - core / 2, Math.round(cy) - core / 2 - 6, core, core, core / 2,
                    mix(surface, WHITE, .08f), alpha(mix(WHITE, accent, .5f), .2f), op);
                g.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, Math.round(cx) - 11, Math.round(cy) - 17, 0, 0, 22, 22, 128, 128, 128, 128,
                    alpha(WHITE, .9f * fade));
            }
        }
    }

    // ---- 3. Quality ---------------------------------------------------------------------------------------

    private void quality(KothSettings settings, int x, int y, int w, int h, float fade) {
        var type = type();
        var prefs = settings.preferences;
        int current = currentQuality(prefs);
        int gap = 18, cw = (w - gap * 2) / 3, ch = Math.min(h - 100, 246);
        for (int i = 0; i < QUALITY.length; i++) {
            int px = x + i * (cw + gap);
            float hv = hover("setup.quality." + i, inside(px, y, cw, ch));
            float sel = eased("setup.quality.sel." + i, i == current);
            card(px, y, cw, ch, hv, sel, Math.round(255 * fade));
            type.draw(g, QUALITY[i], px + 22, y + 22, 18, alpha(INK, fade), true);
            type.draw(g, QUALITY_TEXT[i], px + 22, y + 48, 13, alpha(MUTED, fade), false);
            badge(px + cw - 22 - 22, y + 22, 22, sel, fade);
            g.fill(px + 22, y + 80, px + cw - 22, y + 81, alpha(WHITE, .07f * fade));
            for (int f = 0; f < FEATURES.length; f++) {
                int ry = y + 98 + f * 34;
                boolean on = QUALITY_FEATURES[i][f];
                if (on) {
                    int s = 18;
                    vector("tick@" + s, px + 22, ry - 1, s, s, alpha(shownAccent, fade), pen -> check(pen, s, s, 2.2f));
                } else {
                    g.fill(px + 26, ry + 8, px + 36, ry + 10, alpha(MUTED, .6f * fade));
                }
                type.draw(g, FEATURES[f], px + 52, ry + 1, 14, alpha(on ? INK : MUTED, fade * (on ? 1 : .8f)), false);
            }
            int index = i;
            hit("setup.quality." + i, px, y, cw, ch, () -> { applyQuality(prefs, index); settings.save(); });
        }
        int ry = y + ch + 34;
        toggleRow("setup.fpsguard", x, ry, w, "FPS guard",
            "Under " + prefs.fpsGuardThreshold + " FPS for 2 seconds, blur, particles and glows pause until it recovers.",
            prefs.fpsGuard, fade, () -> { prefs.fpsGuard = !prefs.fpsGuard; settings.save(); });
    }

    // ---- 4. Keys and sound --------------------------------------------------------------------------------

    private void keys(KothSettings settings, int x, int y, int w, int h, float fade) {
        var paint = paint();
        var type = type();
        var prefs = settings.preferences;
        int op = Math.round(255 * fade);
        int accent = shownAccent;
        var binding = openBinding();
        String key = binding == null ? "Right Shift" : binding.getBoundKeyLocalizedText().getString();

        // A keycap: a lighter side below and a top that dips when a key is set.
        int kw = 290, kh = 104, kx = x, ky = y + 15;
        boolean hovered = inside(kx, ky, kw, kh + 8);
        float hv = hover("setup.key", hovered);
        float cap = eased("setup.key.capture", capturing);
        double since = (System.nanoTime() - keySetAt) / 1e9;
        float dip = keySetAt == 0 || since > .26 ? 0 : (float) Math.sin(Math.PI * since / .26);
        int press = Math.round(2 * hv + 5 * dip + 3 * cap);
        paint.fadingPanel(g, kx, ky + 8, kw, kh, 18, mix(surface, WHITE, .035f), alpha(WHITE, .05f), op);
        int top = mix(mix(surface, WHITE, .08f + .03f * hv), accent, .1f * cap);
        int rim = alpha(mix(WHITE, accent, cap), .1f + .06f * hv + .8f * cap);
        paint.fadingPanel(g, kx, ky + press, kw, kh, 18, top, rim, op);
        if (capturing) {
            String wait = "Press a key";
            type.draw(g, wait, kx + kw / 2 - type.width(wait, 20, true) / 2, ky + press + kh / 2 - 11, 20, alpha(accent, fade), true);
        } else {
            String label = type.fit(key, kw - 40, 30, true);
            type.draw(g, label, kx + kw / 2 - type.width(label, 30, true) / 2, ky + press + kh / 2 - 17, 30, alpha(INK, fade), true);
        }
        hit("setup.key", kx, ky, kw, kh + 8, () -> capturing = !capturing);
        keyboard(x + w - 330, y, 330, boundCode(binding), fade);

        int ty = y + 164;
        type.draw(g, "Opens KOTH from anywhere in the game", x, ty, 15, alpha(INK, fade), true);
        String note = capturing ? "Press the key you want. Esc keeps " + key + "."
            : "Click the key, then press the one you want. F7, outlined on the map, always opens KOTH too.";
        type.draw(g, type.fit(note, w, 13, false), x, ty + 25, 13, alpha(MUTED, fade), false);

        int sy = y + 240;
        g.fill(x, sy - 22, x + w, sy - 21, alpha(WHITE, .07f * fade));
        type.draw(g, "Interface sounds", x, sy, 15, alpha(INK, fade), true);
        type.draw(g, "Clicks, ticks and switches. Plays a click when you let go.", x, sy + 24, 13, alpha(MUTED, fade), false);
        String value = prefs.uiVolume == 0 ? "Off" : prefs.uiVolume + "%";
        type.draw(g, value, x + w - type.width(value, 15, true), sy, 15, alpha(INK, fade), true);
        slider("setup.volume", x, sy + 52, w, prefs.uiVolume, 0, 200, 5, fade, next -> prefs.uiVolume = (int) Math.round(next));
        toggleRow("setup.haptics", x, sy + 102, w, "Tactile sounds",
            "Slider detents, snap clicks and soft chimes while you change settings.",
            prefs.dropdownAudioHaptics, fade, () -> { prefs.dropdownAudioHaptics = !prefs.dropdownAudioHaptics; settings.save(); });
    }

    /** Keyboard rows as {GLFW key, width in quarter keys}; key 0 is a gap. Every row is 60 quarters wide. */
    private static final int[][][] KEYBOARD = {
        {{256, 4}, {0, 4}, {290, 4}, {291, 4}, {292, 4}, {293, 4}, {0, 2}, {294, 4}, {295, 4}, {296, 4}, {297, 4}, {0, 2},
            {298, 4}, {299, 4}, {300, 4}, {301, 4}},
        {{96, 4}, {49, 4}, {50, 4}, {51, 4}, {52, 4}, {53, 4}, {54, 4}, {55, 4}, {56, 4}, {57, 4}, {48, 4}, {45, 4}, {61, 4}, {259, 8}},
        {{258, 6}, {81, 4}, {87, 4}, {69, 4}, {82, 4}, {84, 4}, {89, 4}, {85, 4}, {73, 4}, {79, 4}, {80, 4}, {91, 4}, {93, 4}, {92, 6}},
        {{280, 7}, {65, 4}, {83, 4}, {68, 4}, {70, 4}, {71, 4}, {72, 4}, {74, 4}, {75, 4}, {76, 4}, {59, 4}, {39, 4}, {257, 9}},
        {{340, 9}, {90, 4}, {88, 4}, {67, 4}, {86, 4}, {66, 4}, {78, 4}, {77, 4}, {44, 4}, {46, 4}, {47, 4}, {344, 11}},
        {{341, 5}, {343, 5}, {342, 5}, {32, 25}, {346, 5}, {347, 5}, {348, 5}, {345, 5}}};

    /** A small map of the keyboard: the menu key lit in the accent, F7 outlined (it always opens KOTH). */
    private void keyboard(int x, int y, int w, int bound, float fade) {
        var paint = paint();
        int op = Math.round(255 * fade);
        float q = w / 60f;
        int gap = 3;
        float rowY = y;
        for (int r = 0; r < KEYBOARD.length; r++) {
            float rowH = r == 0 ? 3 * q : 4 * q;
            int at = 0;
            for (int[] k : KEYBOARD[r]) {
                int code = k[0], span = k[1];
                if (code != 0) {
                    int kx = Math.round(x + at * q), kyy = Math.round(rowY);
                    int kw = Math.round(x + (at + span) * q) - kx - gap, kh = Math.round(rowH) - gap;
                    float lit = eased("setup.kb." + code, code == bound);
                    int fill = mix(mix(surface, WHITE, .075f), shownAccent, lit);
                    int border = code == GLFW.GLFW_KEY_F7 && lit < .5f ? alpha(shownAccent, .75f) : 0;
                    paint.fadingPanel(g, kx, kyy, kw, kh, 4, fill, border, op);
                }
                at += span;
            }
            rowY += rowH + (r == 0 ? 2 * q : 0);
        }
    }

    /** The GLFW key the menu key is bound to, or -1 for a mouse button or nothing. */
    private static int boundCode(KeyBinding binding) {
        if (binding == null) return GLFW.GLFW_KEY_RIGHT_SHIFT;
        try {
            var key = InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey());
            return key.getCategory() == InputUtil.Type.KEYSYM ? key.getCode() : -1;
        } catch (RuntimeException unknown) {
            return -1;
        }
    }

    // ---- 5. Ready -----------------------------------------------------------------------------------------

    private void summary(KothSettings settings, int x, int y, int w, int h, float fade) {
        var paint = paint();
        var type = type();
        var prefs = settings.preferences;
        int op = Math.round(255 * fade);
        var binding = openBinding();
        String themeName = prefs.dashboardTheme;
        int themeAccent = shownAccent;
        for (var entry : themes()) {
            if (!entry.getKey().equals(prefs.dashboardTheme)) continue;
            if (!entry.getValue().isEmpty()) themeName = entry.getValue().getFirst().getAsString();
            if (themeName.startsWith("KOTH ")) themeName = themeName.substring(5);
            themeAccent = hex(entry.getValue(), 1, shownAccent);
        }
        String[][] rows = {
            {"Theme", themeName, "0"},
            {"Typeface", prefs.uiFont, "0"},
            {"Interface", prefs.guiStyle, "1"},
            {"Quality", QUALITY[currentQuality(prefs)], "2"},
            {"Menu key", binding == null ? "Right Shift" : binding.getBoundKeyLocalizedText().getString(), "3"},
            {"Interface sounds", prefs.uiVolume == 0 ? "Off" : prefs.uiVolume + "%", "3"}};
        int rowH = Math.min(54, (h - 8) / rows.length), ph = rowH * rows.length;
        paint.fadingPanel(g, x, y, w, ph, 16, mix(surface, WHITE, .03f), alpha(WHITE, .07f), op);
        for (int i = 0; i < rows.length; i++) {
            int ry = y + i * rowH;
            if (i > 0) g.fill(x + 20, ry, x + w - 20, ry + 1, alpha(WHITE, .06f * fade));
            float hv = hover("setup.summary." + i, inside(x, ry, w, rowH));
            if (hv > .01f) paint.fadingPanel(g, x + 6, ry + 4, w - 12, rowH - 8, 11, alpha(WHITE, .035f * hv), 0, op);
            int ty = ry + rowH / 2 - 8;
            type.draw(g, rows[i][0], x + 22, ty, 14, alpha(MUTED, fade), false);
            String change = "Change";
            int changeW = type.width(change, 13, false);
            type.draw(g, change, x + w - 22 - changeW, ty + 1, 13, alpha(shownAccent, fade * hv), false);
            int vx = x + w - 22 - Math.round((changeW + 18) * hv);
            String value = rows[i][1];
            if (i == 1) {
                var face = specimen(value);
                vx -= face.width(value, 15, true);
                face.draw(g, value, vx, ty, 15, alpha(INK, fade), true);
            } else {
                vx -= type.width(value, 15, true);
                type.draw(g, value, vx, ty, 15, alpha(INK, fade), true);
            }
            if (i == 0) paint.fadingPanel(g, vx - 24, ty + 1, 14, 14, 7, themeAccent, alpha(WHITE, .2f), op);
            int target = Integer.parseInt(rows[i][2]);
            hit("setup.summary." + i, x, ry, w, rowH, () -> go(target));
        }
    }

    // =====================================================================================================
    // Footer
    // =====================================================================================================

    private void drawFooter(KothSettings settings, int x, int w, int y, float fade) {
        var type = type();
        int h = 46;
        String style = settings.preferences.guiStyle;
        String nextLabel = step == STEPS - 1 ? "Open " + style : "Continue";
        int nextW = Math.max(160, type.width(nextLabel, 15, true) + 56), nx = x + w - nextW;
        primary("setup.next", nextLabel, nx, y, nextW, h, fade, this::next);
        int left = x;
        if (step > 0) {
            ghostButton("setup.back", "Back", x, y, 112, h, fade, () -> go(step - 1));
            left += 112 + 18;
        }
        String count = (step + 1) + " of " + STEPS;
        type.draw(g, count, left, y + h / 2 - 7, 13, alpha(MUTED, fade), false);
        if (step == STEPS - 1) {
            ghostButton("setup.close", "Close", nx - 14 - 112, y, 112, h, fade, () -> finish(false));
        } else {
            String hint = "Enter to continue";
            type.draw(g, hint, nx - 22 - type.width(hint, 13, false), y + h / 2 - 7, 13, alpha(MUTED, .8f * fade), false);
        }
    }

    private void primary(String key, String label, int x, int y, int w, int h, float fade, Runnable action) {
        var paint = paint();
        int op = Math.round(255 * fade);
        float hv = hover(key, inside(x, y, w, h));
        int fill = mix(shownAccent, WHITE, .1f * hv);
        paint.fadingPanel(g, x, y, w, h, 14, fill, alpha(WHITE, .18f), op);
        var type = type();
        type.draw(g, label, x + w / 2 - type.width(label, 15, true) / 2, y + h / 2 - 8, 15, alpha(readable(fill), fade), true);
        hit(key, x, y, w, h, action);
    }

    private void ghostButton(String key, String label, int x, int y, int w, int h, float fade, Runnable action) {
        var paint = paint();
        int op = Math.round(255 * fade);
        float hv = hover(key, inside(x, y, w, h));
        paint.fadingPanel(g, x, y, w, h, 14, mix(surface, WHITE, .04f + .04f * hv), alpha(WHITE, .1f + .1f * hv), op);
        var type = type();
        type.draw(g, label, x + w / 2 - type.width(label, 15, false) / 2, y + h / 2 - 8, 15, alpha(INK, fade), false);
        hit(key, x, y, w, h, action);
    }

    // =====================================================================================================
    // Pieces
    // =====================================================================================================

    /** A choice card: a ring in the accent when chosen, a lighter rim on hover. */
    private void card(int x, int y, int w, int h, float hover, float selected, int op) {
        var paint = paint();
        if (selected > .01f) paint.fadingPanel(g, x - 3, y - 3, w + 6, h + 6, 19, 0, alpha(shownAccent, selected), op);
        int fill = mix(mix(surface, WHITE, .035f + .02f * hover), shownAccent, .05f * selected);
        paint.fadingPanel(g, x, y, w, h, 16, fill, alpha(WHITE, .07f + .09f * hover), op);
    }

    /** The round check of a chosen card. */
    private void badge(int x, int y, int size, float selected, float fade) {
        if (selected <= .01f) {
            paint().fadingPanel(g, x, y, size, size, size / 2, 0, alpha(WHITE, .16f), Math.round(255 * fade));
            return;
        }
        paint().fadingPanel(g, x, y, size, size, size / 2, alpha(shownAccent, selected), 0, Math.round(255 * fade));
        vector("check@" + size, x, y, size, size, alpha(readable(shownAccent), fade * selected), pen -> check(pen, size, size, 2.2f));
    }

    private void toggleRow(String key, int x, int y, int w, String title, String text, boolean on, float fade, Runnable flip) {
        var paint = paint();
        var type = type();
        int op = Math.round(255 * fade);
        float hv = hover(key, inside(x - 14, y - 12, w + 28, 62));
        if (hv > .01f) paint.fadingPanel(g, x - 14, y - 12, w + 28, 62, 12, alpha(WHITE, .03f * hv), 0, op);
        type.draw(g, title, x, y, 15, alpha(INK, fade), true);
        type.draw(g, type.fit(text, w - 90, 13, false), x, y + 24, 13, alpha(MUTED, fade), false);
        float k = eased(key + ".on", on);
        int tw = 48, th = 28, tx = x + w - tw, ty = y + 5;
        int track = mix(mix(surface, WHITE, .14f + .04f * hv), shownAccent, k);
        paint.fadingPanel(g, tx, ty, tw, th, th / 2, track, 0, op);
        int knob = 22;
        paint.fadingPanel(g, tx + 3 + Math.round(k * (tw - knob - 6)), ty + 3, knob, knob, knob / 2, WHITE, 0, op);
        hit(key, x - 14, y - 12, w + 28, 62, flip);
    }

    private void slider(String key, int x, int y, int w, double value, double min, double max, double step, float fade, DoubleConsumer set) {
        var paint = paint();
        int op = Math.round(255 * fade);
        boolean active = dragging != null && dragging.key().equals(key);
        float hv = hover(key, active || inside(x - 6, y - 10, w + 12, 26));
        float p = (float) Math.clamp((value - min) / (max - min), 0, 1);
        paint.fadingPanel(g, x, y, w, 6, 3, mix(surface, WHITE, .12f), 0, op);
        int filled = Math.round(w * p);
        if (filled > 0) paint.fadingPanel(g, x, y, Math.max(6, filled), 6, 3, shownAccent, 0, op);
        int knob = 20 + Math.round(2 * hv);
        paint.fadingPanel(g, x + filled - knob / 2, y + 3 - knob / 2, knob, knob, knob / 2, WHITE, alpha(0xFF000000, .2f), op);
        if (!ghost) sliders.add(new Slider(key, x - 6, y - 12, w + 12, 30, min, max, step, set));
    }

    private void hit(String key, int x, int y, int w, int h, Runnable action) {
        if (!ghost) hits.add(new Hit(key, x, y, w, h, action));
    }

    private boolean inside(int x, int y, int w, int h) {
        return !ghost && closingAt == 0 && dragging == null && mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** Eased 0..1 for a state, about 200 ms each way. */
    private float eased(String key, boolean on) {
        float value = eased.getOrDefault(key, on ? 1f : 0f);
        if (!ghost) {
            value += ((on ? 1 : 0) - value) * (1 - (float) Math.exp(-frameSeconds * 15));
            if (Math.abs((on ? 1 : 0) - value) < .002f) value = on ? 1 : 0;
            eased.put(key, value);
        }
        return value;
    }

    /** Text colour that reads on {@code background}: near-black on light accents, white otherwise. */
    private static int readable(int background) {
        double r = (background >> 16 & 255) / 255.0, gr = (background >> 8 & 255) / 255.0, b = (background & 255) / 255.0;
        double luminance = .2126 * r + .7152 * gr + .0722 * b;
        return luminance > .62 ? 0xFF111014 : WHITE;
    }

    private KothTypography specimen(String family) {
        return specimens.computeIfAbsent(family, name -> {
            var face = new KothTypography(client.getTextureManager());
            face.family(name);
            return face;
        });
    }

    private List<String> wrap(String text, int max, int size) {
        var type = type();
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (type.width(candidate, size, false) > max && !line.isEmpty()) {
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
            return name == null || name.isBlank() ? "player" : name;
        } catch (RuntimeException missing) {
            return "player";
        }
    }

    // ---- antialiased shapes -------------------------------------------------------------------------------

    /** A white shape painted with Java2D antialiasing at the window's pixel density, cached and drawn tinted. */
    private void vector(String name, int x, int y, int w, int h, int color, Consumer<Graphics2D> painter) {
        if ((color >>> 24) == 0 || w < 1 || h < 1) return;
        int pw = Math.max(1, (int) Math.ceil(w * ppu)), ph = Math.max(1, (int) Math.ceil(h * ppu));
        paint().bitmap(g, "setup-vector:" + name + ":" + pw + "x" + ph, x, y, w, h, color, () -> {
            var bitmap = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
            var pen = bitmap.createGraphics();
            try {
                pen.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                pen.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                pen.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                pen.scale(pw / (double) w, ph / (double) h);
                pen.setColor(java.awt.Color.WHITE);
                painter.accept(pen);
            } finally {
                pen.dispose();
            }
            return bitmap;
        });
    }

    private static void check(Graphics2D pen, float w, float h, float stroke) {
        pen.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        var path = new Path2D.Float();
        path.moveTo(w * .28f, h * .53f);
        path.lineTo(w * .44f, h * .68f);
        path.lineTo(w * .73f, h * .36f);
        pen.draw(path);
    }

    // =====================================================================================================
    // Choices
    // =====================================================================================================

    /** The signature themes, or the first sixteen if the catalog has none. */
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

    private static void applyTheme(KothSettings settings, String key, int color) {
        var prefs = settings.preferences;
        prefs.dashboardTheme = key;
        prefs.dashboardAccent = color;
        prefs.customAccent = 0;
        settings.save();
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

    /** Up and Down walk through the choices of the step. */
    private void cycle(int delta) {
        var settings = settings();
        if (settings == null) return;
        var prefs = settings.preferences;
        switch (step) {
            case 0 -> {
                var themes = themes();
                if (themes.isEmpty()) return;
                int at = 0;
                for (int i = 0; i < themes.size(); i++) if (themes.get(i).getKey().equals(prefs.dashboardTheme)) at = i;
                var next = themes.get(Math.floorMod(at + delta, themes.size()));
                applyTheme(settings, next.getKey(), hex(next.getValue(), 1, accent()));
            }
            case 1 -> {
                int at = java.util.Arrays.asList(STYLES).indexOf(prefs.guiStyle);
                prefs.guiStyle = STYLES[Math.floorMod(at + delta, STYLES.length)];
                settings.save();
            }
            case 2 -> {
                applyQuality(prefs, Math.floorMod(currentQuality(prefs) + delta, QUALITY.length));
                settings.save();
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
        if (step >= STEPS - 1) finish(true);
        else go(step + 1);
    }

    private void go(int target) {
        target = Math.clamp(target, 0, STEPS - 1);
        if (target == step || closingAt != 0) return;
        capturing = false;
        dragging = null;
        previous = step;
        direction = target > step ? 1 : -1;
        step = target;
        reached = Math.max(reached, step);
        stepAt = System.nanoTime();
        KothUiSounds.category();
    }

    private void finish(boolean open) {
        if (closingAt != 0) return;
        capturing = false;
        dragging = null;
        openAfter = open;
        var settings = settings();
        if (settings != null) {
            settings.preferences.onboarded = true;
            settings.save();
        }
        closingAt = System.nanoTime();
        KothUiSounds.panelClose();
    }

    /** After the close animation: back to where it came from, or into the chosen menu. */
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
            case "Dropdown" -> KothClient.openDropdown(root);
            default -> KothClient.openDashboard(root);
        }
        if (client.currentScreen == this) client.setScreen(root);
    }

    @Override
    public void removed() {
        for (var specimen : specimens.values()) specimen.close();
        specimens.clear();
        super.removed();
    }

    // =====================================================================================================
    // Input
    // =====================================================================================================

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closingAt != 0) return true;
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(click, doubled);
        double x = click.x() / unitX, y = click.y() / unitY;
        for (int i = sliders.size() - 1; i >= 0; i--) {
            Slider slider = sliders.get(i);
            if (x < slider.x() || y < slider.y() || x >= slider.x() + slider.w() || y >= slider.y() + slider.h()) continue;
            capturing = false;
            dragging = slider;
            drag(x);
            return true;
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!hit.has(x, y)) continue;
            if (!hit.key().equals("setup.key")) capturing = false;
            boolean moves = hit.key().equals("setup.next") || hit.key().equals("setup.back") || hit.key().equals("setup.close")
                || hit.key().startsWith("setup.rail.") || hit.key().startsWith("setup.summary.");
            if (!moves) KothUiSounds.click();
            hit.action().run();
            return true;
        }
        capturing = false;
        return true;
    }

    private void drag(double x) {
        Slider slider = dragging;
        if (slider == null) return;
        double p = Math.clamp((x - slider.x() - 6) / Math.max(1, slider.w() - 12), 0, 1);
        double value = slider.min() + p * (slider.max() - slider.min());
        value = Math.round(value / slider.step()) * slider.step();
        slider.set().accept(Math.clamp(value, slider.min(), slider.max()));
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging != null) {
            drag(click.x() / unitX);
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) {
            dragging = null;
            var settings = settings();
            if (settings != null) settings.save();
            KothUiSounds.click();
            return true;
        }
        return super.mouseReleased(click);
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
                keySetAt = System.nanoTime();
                KothUiSounds.keyLatch();
            }
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> finish(false);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_RIGHT -> next();
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_BACKSPACE -> go(step - 1);
            case GLFW.GLFW_KEY_UP -> cycle(-1);
            case GLFW.GLFW_KEY_DOWN -> cycle(1);
            default -> { return super.keyPressed(input); }
        }
        return true;
    }
}
