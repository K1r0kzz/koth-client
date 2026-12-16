package dev.koth.ui.screen;

/**
 * Palette of the PvP GUI (Dark and Light), applied every frame before anything is drawn.
 *
 * Both modes share one elevation order: sidebar (lowest) < window < card < card hover, with a hairline border.
 * Dark lifts surfaces by lightening them; Light lifts them towards white, so the sidebar and window are soft greys
 * and cards are pure white. Text contrast (WCAG) against the card fill: ink 16.4 / 18.5, muted 7.2 / 6.6,
 * faint 4.0 / 3.7 (Dark / Light); against the window, the hover fill and the sidebar every pair stays at or above
 * 7 / 4.5 / 3.
 *
 * Only the window fill follows the Transparent setting; the sidebar, cards, panels and text stay opaque.
 */
final class PvpTheme {
    private PvpTheme() {}

    /** Accent used when the preference was never set (the reference purple). */
    static final int DEFAULT_ACCENT = 0xFFA855F7, DEFAULT_ACCENT2 = 0xFFCF2BF4;

    // ---- Dark ----
    static final int DARK_WINDOW = 0xFF0E0E10, DARK_SIDEBAR = 0xFF08080A, DARK_CARD = 0xFF161619, DARK_HOVER = 0xFF1D1D21;
    static final int DARK_BORDER = 0x12FFFFFF, DARK_LINE = 0x1AFFFFFF;
    static final int DARK_INK = 0xFFF4F4F6, DARK_MUTED = 0xFFA3A3AD, DARK_FAINT = 0xFF76767F;
    /** Toolkit tokens: control base, raised control fill (slider tracks, inputs), floating panel, popup list. */
    static final int DARK_BASE = 0xFF0C0C0E, DARK_SURFACE = 0xFF222227, DARK_PANEL = 0xFA131316, DARK_POPUP = 0xFF1A1A1E;

    // ---- Light ----
    static final int LIGHT_WINDOW = 0xFFF1F1F4, LIGHT_SIDEBAR = 0xFFE8E8ED, LIGHT_CARD = 0xFFFFFFFF, LIGHT_HOVER = 0xFFF4F4F7;
    static final int LIGHT_BORDER = 0x17000000, LIGHT_LINE = 0x1F000000;
    static final int LIGHT_INK = 0xFF131316, LIGHT_MUTED = 0xFF5C5C66, LIGHT_FAINT = 0xFF84848E;
    static final int LIGHT_BASE = 0xFFFFFFFF, LIGHT_SURFACE = 0xFFE6E6EC, LIGHT_PANEL = 0xFFFFFFFF, LIGHT_POPUP = 0xFFFFFFFF;

    /** Soft drop-shadow colours for floating panels (alpha already set; scale with {@link #shadow}). */
    static final int SHADOW_DARK = 0x73000000, SHADOW_LIGHT = 0x24141428;

    static void apply(KothPvpGui gui) {
        var prefs = gui.settings.preferences;
        boolean light = prefs.pvpLight;
        gui.light = light;
        gui.accent = prefs.pvpAccent == 0 ? DEFAULT_ACCENT : prefs.pvpAccent | 0xFF000000;
        gui.accent2 = prefs.pvpAccent2 == 0 ? DEFAULT_ACCENT2 : prefs.pvpAccent2 | 0xFF000000;

        // Transparent setting (20..100 %) -> window alpha, with a floor so text on the window stays readable.
        float opacity = Math.clamp(prefs.pvpOpacity / 100f, .2f, 1f);
        float windowAlpha = light ? .58f + .42f * opacity : .40f + .60f * opacity;

        gui.windowFill = DashboardBase.alpha(light ? LIGHT_WINDOW : DARK_WINDOW, windowAlpha);
        gui.sidebarFill = light ? LIGHT_SIDEBAR : DARK_SIDEBAR;
        gui.cardFill = light ? LIGHT_CARD : DARK_CARD;
        gui.cardHover = light ? LIGHT_HOVER : DARK_HOVER;
        gui.cardBorder = light ? LIGHT_BORDER : DARK_BORDER;
        gui.ink = light ? LIGHT_INK : DARK_INK;
        gui.muted = light ? LIGHT_MUTED : DARK_MUTED;
        gui.faint = light ? LIGHT_FAINT : DARK_FAINT;

        // Tokens the shared DashboardBase / DropdownSettings controls read (switchControl, button, field border,
        // scrollBar, popup list, colour picker). The statics are shared with the other menus, which reset them
        // every frame through applyThemeLook, so setting them here is safe.
        KothPvpGui.INK = gui.ink;
        KothPvpGui.MUTED = gui.muted;
        gui.base = light ? LIGHT_BASE : DARK_BASE;
        gui.surface = light ? LIGHT_SURFACE : DARK_SURFACE;
        gui.line = light ? LIGHT_LINE : DARK_LINE;
        gui.ambient = gui.accent;
        KothPvpGui.HAIRLINE = gui.line;
        KothPvpGui.OBSIDIAN = gui.windowFill;
        KothPvpGui.CHROME = gui.sidebarFill;
        KothPvpGui.ROW_FILL = gui.cardFill;
        KothPvpGui.ROW_HOVER = gui.cardHover;
        KothPvpGui.PANEL_FILL = light ? LIGHT_PANEL : DARK_PANEL;
        KothPvpGui.LEVEL_3 = light ? LIGHT_POPUP : DARK_POPUP;
    }

    // =====================================================================
    // Derived colours
    // =====================================================================

    /** The accent at the given alpha (0..1), e.g. .14 for a selected fill, .55 for a selected border. */
    static int tint(KothPvpGui gui, float alpha) {
        return DashboardBase.alpha(gui.accent, alpha);
    }

    /** The gradient accent ({@link KothPvpGui#accentAt}) at position t, at the given alpha. */
    static int tintAt(KothPvpGui gui, double t, float alpha) {
        return DashboardBase.alpha(gui.accentAt(t), alpha);
    }

    /** Opaque fill of a selected / enabled card: the card fill with a touch of accent. */
    static int selectedFill(KothPvpGui gui) {
        return DashboardBase.mix(gui.cardFill, gui.accent, gui.light ? .07f : .10f) | 0xFF000000;
    }

    /** Border of a selected / enabled card. */
    static int selectedBorder(KothPvpGui gui) {
        return DashboardBase.alpha(gui.accent, gui.light ? .70f : .62f);
    }

    /** Fill of an inactive control (segmented button, input, slider track) sitting on a card; hover 0..1. */
    static int controlFill(KothPvpGui gui, double hover) {
        float h = (float) Math.clamp(hover, 0, 1);
        return DashboardBase.mix(gui.light ? 0xFFEFEFF3 : 0xFF1F1F23, gui.ink, .05f * h) | 0xFF000000;
    }

    /** Readable text colour on a solid fill of the given colour (white on dark or saturated fills, ink-black otherwise). */
    static int onAccent(int fill) {
        return contrast(0xFFFFFFFF, fill) >= 3.0 ? 0xFFFFFFFF : LIGHT_INK;
    }

    /** Readable text colour on the accent itself. */
    static int onAccent(KothPvpGui gui) {
        return onAccent(gui.accent);
    }

    private static int inkKey, inkBg, inkValue;

    /**
     * The accent, pulled towards the ink colour just enough to reach 3:1 against the card fill, for accent-coloured
     * text and icons (yellow or cyan on white would otherwise be unreadable). Unchanged for most accents in Dark.
     */
    static int accentInk(KothPvpGui gui) {
        int acc = gui.accent | 0xFF000000, bg = gui.cardFill | 0xFF000000;
        if (acc == inkKey && bg == inkBg && inkValue != 0) return inkValue;
        int target = gui.ink | 0xFF000000, color = acc;
        for (int i = 1; i <= 10 && contrast(color, bg) < 3.0; i++) color = DashboardBase.mix(acc, target, i * .08f) | 0xFF000000;
        inkKey = acc;
        inkBg = bg;
        inkValue = color;
        return color;
    }

    /** Soft shadow colour for floating panels; strength 0..1 (1 = the full SHADOW_* alpha). */
    static int shadow(KothPvpGui gui, float strength) {
        int base = gui.light ? SHADOW_LIGHT : SHADOW_DARK;
        return DashboardBase.alpha(base, (base >>> 24) / 255f * Math.clamp(strength, 0f, 1f));
    }

    /** 1 px divider line between sections. */
    static int divider(KothPvpGui gui) {
        return gui.light ? 0x14000000 : 0x10FFFFFF;
    }

    // =====================================================================
    // Contrast
    // =====================================================================

    /** WCAG contrast ratio of two colours (alpha ignored), 1..21. */
    static double contrast(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + .05) / (Math.min(la, lb) + .05);
    }

    /** WCAG relative luminance of an RGB colour (alpha ignored), 0..1. */
    static double luminance(int color) {
        return .2126 * channel(color >> 16 & 0xFF) + .7152 * channel(color >> 8 & 0xFF) + .0722 * channel(color & 0xFF);
    }

    private static double channel(int value) {
        double v = value / 255.0;
        return v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4);
    }
}
