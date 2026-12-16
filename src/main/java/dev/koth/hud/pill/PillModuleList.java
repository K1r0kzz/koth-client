package dev.koth.hud.pill;

import dev.koth.client.KothClient;
import dev.koth.config.KothCatalog;
import dev.koth.hud.KothArrayList;
import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;

/**
 * Enabled-module list of the pill HUD: one dark pill per module, stacked from the top-right corner, longest first.
 * Each pill's rounded right end runs 1 unit past the screen edge. Modules slide in from the right and fade in when
 * enabled, slide out and fade when disabled, and the remaining rows glide to their new slots.
 */
public final class PillModuleList {
    private PillModuleList() {}

    /** Measured: 15 units tall, 18 units pitch, text 7.25 units from the pill's left edge (7 here). */
    public static final int HEIGHT = 15;
    public static final int PITCH = 18;
    public static final int PAD = 6;
    /** The pill's right end lies this far past the screen edge, so its rounding is partly cut. */
    public static final int OVERHANG = 1;
    public static final int SIZE = PillKit.SMALL;
    /** Measured fill: ~84% opaque over the sky and the terrain, near black. */
    public static final int FILL = 0xD70A090D;
    /** Text alpha applied to the accent (the observed strokes are a darker violet than the opaque accent). */
    private static final int TEXT_ALPHA = 0xB4;

    private static final float ENTER_SECONDS = .28f, EXIT_SECONDS = .22f, GLIDE_RATE = 16f;

    private static final class Row {
        final String name;
        int width;
        float shown;
        float y = Float.NaN;
        boolean wanted;

        Row(String name) { this.name = name; }
    }

    private static final HashMap<String, Row> ROWS = new HashMap<>();
    private static final ArrayList<Row> ORDER = new ArrayList<>();
    private static long lastFrame;

    // ---- layout -----------------------------------------------------------------------------------------------------

    /** Width of the widest pill on screen (the part left of the screen edge), in GUI units. */
    public static int width(KothTypography type, List<String> names) {
        int widest = 0;
        for (String name : names) widest = Math.max(widest, type.width(name, SIZE, false) + PAD * 2 + 1 - OVERHANG);
        return widest;
    }

    public static int height(List<String> names) {
        return names.isEmpty() ? 0 : (names.size() - 1) * PITCH + HEIGHT;
    }

    // ---- drawing ----------------------------------------------------------------------------------------------------

    /**
     * Draws the list with its top at y = 0 and its right side at {@code screenWidth} in the current pose. Rows are
     * animated by module name across calls, so pass the same live list every frame.
     */
    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent, int screenWidth, List<String> names) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 : Math.min(.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;

        for (Row row : ROWS.values()) row.wanted = false;
        for (String name : names) {
            Row row = ROWS.computeIfAbsent(name, Row::new);
            row.wanted = true;
            row.width = type.width(name, SIZE, false);
        }
        ROWS.values().removeIf(row -> !row.wanted && row.shown <= 0);

        ORDER.clear();
        ORDER.addAll(ROWS.values());
        ORDER.sort((a, b) -> a.width != b.width ? Integer.compare(b.width, a.width) : a.name.compareTo(b.name));

        // Leaving rows keep their slot while they slide out; the others close the gap once they are gone.
        float follow = 1 - (float)Math.exp(-dt * GLIDE_RATE);
        int slot = 0;
        for (Row row : ORDER) {
            float target = slot * PITCH;
            if (Float.isNaN(row.y)) row.y = target;
            else row.y += (target - row.y) * follow;
            if (Math.abs(target - row.y) < .01f) row.y = target;
            row.shown = row.wanted ? Math.min(1, row.shown + dt / ENTER_SECONDS) : Math.max(0, row.shown - dt / EXIT_SECONDS);
            slot++;
        }

        var pose = g.getMatrices();
        for (Row row : ORDER) {
            if (row.shown <= 0) continue;
            float eased = row.wanted ? easeOut(row.shown) : row.shown * row.shown;
            int w = row.width + PAD * 2 + 1;
            int x = screenWidth + OVERHANG - w;
            float slide = (1 - eased) * (w - OVERHANG + 4);
            pose.pushMatrix();
            pose.translate(slide, row.y);
            PillKit.pill(g, paint, x, 0, w, HEIGHT, scaleAlpha(FILL, eased));
            int ink = (accent & 0xFFFFFF) | Math.round(TEXT_ALPHA * eased) << 24;
            int textY = Math.round(HEIGHT / 2f - type.capMiddle(SIZE, false));
            if ((ink >>> 24) > 0) type.draw(g, row.name, x + PAD, textY, SIZE, ink, false);
            pose.popMatrix();
        }
    }

    private static float easeOut(float t) {
        float u = 1 - t;
        return 1 - u * u * u;
    }

    private static int scaleAlpha(int color, float factor) {
        return Math.round((color >>> 24) * factor) << 24 | color & 0xFFFFFF;
    }

    // ---- data -------------------------------------------------------------------------------------------------------

    private static List<String> sampled = List.of();
    private static long sampledAt;

    /**
     * Display names of the enabled modules, filtered like the ArrayList module (hides itself, Show HUD, client
     * settings, invisible entries and its Hide Visuals / Hide Unbound / Lowercase options). Refreshed at most every
     * 50 ms; returns the cached list in between.
     */
    public static List<String> sample() {
        long now = System.nanoTime();
        if (now - sampledAt < 50_000_000L && sampledAt != 0) return sampled;
        sampledAt = now;
        KothCatalog base = KothClient.catalog();
        if (base == null) return sampled = List.of();
        KothCatalog catalog = KothRuntimeModules.catalog(base);
        boolean hideVisuals = KothRuntimeModules.flag(KothArrayList.NAME, "Hide Visuals", false);
        boolean hideUnbound = KothRuntimeModules.flag(KothArrayList.NAME, "Hide Unbound", false);
        boolean lower = KothRuntimeModules.flag(KothArrayList.NAME, "Lowercase", false);
        var out = new ArrayList<String>();
        for (var entry : catalog.modules()) {
            String name = entry.name(), category = entry.category();
            if (name.equals(KothArrayList.NAME) || name.equals(KothRuntimeModules.SHOW_HUD) || category.equals("Client settings")
                || !KothCatalog.visible(name, category) || hideVisuals && category.equals("Visuals")) continue;
            if (!KothRuntimeModules.enabled(name)) continue;
            if (hideUnbound) {
                String key = KothRuntimeModules.moduleKey(name);
                if (key == null || key.isEmpty() || key.equals("Unbound")) continue;
            }
            String label = KothCatalog.displayName(name);
            out.add(lower ? label.toLowerCase(Locale.ROOT) : label);
        }
        if (!out.equals(sampled)) sampled = List.copyOf(out);
        return sampled;
    }

    private static final List<String> PREVIEW = List.of("Resource Pack Bypass", "Auto Shield Break", "Swing Animations",
        "Anti Packet Kick", "No Miss Delay", "Skeleton ESP", "Hand Chams", "Aspect Ratio", "Soul Effects", "Trajectories",
        "Jump Circle", "Auto Totem");

    /** The modules of the reference screenshot, for the HUD editor when nothing is enabled. */
    public static List<String> preview() { return PREVIEW; }
}
