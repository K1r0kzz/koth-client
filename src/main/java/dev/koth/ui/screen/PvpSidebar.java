package dev.koth.ui.screen;

import dev.koth.ui.KothMinecraftProfile;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;

/**
 * The PvP GUI's left rail: logo, FEATURES and OTHERS pages, and the profile at the bottom.
 *
 * <p>Collapsed it is a 64 px column of icons; hovered, the frame widens it (pushing the content) and the labels fade
 * and slide in. Every icon, the logo and the avatar sit at a fixed x centred in the 64 px column, so nothing moves
 * sideways while the rail opens, and nothing moves vertically between the two states. All metrics are on the 4 px
 * grid of {@link KothPvpGui}. Text is laid out for the fully open width and only clipped by the rail while it opens,
 * so labels never re-truncate (no jitter) during the transition.
 */
final class PvpSidebar {
    // ---- layout (logical pixels, relative to the sidebar's top-left); all multiples of GRID ----
    private static final int RAIL = KothPvpGui.SIDEBAR_COLLAPSED;          // 64
    private static final int OPEN = KothPvpGui.SIDEBAR_EXPANDED;           // 214
    private static final int CENTER_X = RAIL / 2;                          // 32: the axis of icons, logo, avatar
    private static final int HEADER_H = 64;                                // logo block, divider at its bottom
    private static final int LOGO = 32, LOGO_Y = 16;                       // logo centre: (32, 32)
    private static final int TEXT_X = 60;                                  // header and profile text
    private static final int FEATURES_LABEL_CY = 84;
    private static final int FEATURES_TOP = 96;
    private static final int SECTION_GAP = 28;                             // OTHERS label + its space before the rows
    private static final int INSET = 8;                                    // row pill inset from the rail edges
    private static final int ICON = 18, ICON_X = CENTER_X - ICON / 2;      // 23 (Lucide icons, 18 px)
    private static final int LABEL_X = 52;
    private static final int ROW_GAP = 4;
    private static final int PITCH_MAX = 40, PITCH_MIN = 24;               // row 36 (normal) .. 20 (short windows)
    private static final int PROFILE_H = 64, AVATAR = 32;                  // avatar centre: 32 above the bottom
    private static final int ROW_TYPE = KothPvpGui.TYPE_BODY + 1;          // 13
    private static final int BRAND_TYPE = KothPvpGui.TYPE_HEADING + 3;     // 18
    private static final int SLIDE = 8;                                    // label slide-in distance

    private static final String VERSION = dev.koth.KothEdition.versionName();

    private final KothPvpGui gui;
    private final Map<String, Double> states = new HashMap<>();
    private final Map<Integer, Integer> capMiddles = new HashMap<>();
    /** Last drawn top of the selection pill, to know which edge leads while it glides. */
    private double pillTop = Double.NaN;

    PvpSidebar(KothPvpGui gui) {
        this.gui = gui;
    }

    void draw(DashboardBase.Box box) {
        if (box == null || box.w < 2 || box.h < 2) return;
        // Expansion as drawn (the frame already eased the width): 0 collapsed .. 1 fully open.
        float open = (float) Math.clamp((box.w - RAIL) / (double) (OPEN - RAIL), 0, 1);
        // Labels start once there is room for them and are fully in just before the rail stops.
        float labels = smooth(.28f, .95f, open);

        drawRail(box);

        DashboardBase.Box outer = gui.hitClip;
        gui.clip(box);
        try {
            drawHeader(box, labels);
            drawPages(box, labels);
            drawProfile(box, labels);
        } finally {
            gui.unclip();
            gui.hitClip = outer;
        }
    }

    // =====================================================================
    // Rail
    // =====================================================================

    private void drawRail(DashboardBase.Box box) {
        int r = KothPvpGui.WINDOW_RADIUS;
        int fill = gui.sidebarFill;
        int border = gui.light ? 0x18000000 : 0x14FFFFFF;
        // Rounded on the left (matching the window), square on the right where it meets the content.
        // Fixed-size plate for the rounded left edge (one cached texture while the rail animates); the fills square it off.
        gui.plate(new DashboardBase.Box(box.x, box.y, Math.min(box.w, r * 2 + 2), box.h), r, fill, fill, border);
        gui.fill(box.x + r, box.y + 1, box.w - r, box.h - 2, fill);
        gui.fill(box.x + r, box.y, box.w - r, 1, border);
        gui.fill(box.x + r, box.bottom() - 1, box.w - r, 1, border);
        // Hairline between the rail and the content.
        gui.fill(box.right() - 1, box.y + 1, 1, box.h - 2, gui.light ? 0x14000000 : 0x0EFFFFFF);
    }

    private int hairline() {
        return DashboardBase.alpha(gui.ink, gui.light ? .08f : .07f);
    }

    // =====================================================================
    // Header: logo, name, version
    // =====================================================================

    private void drawHeader(DashboardBase.Box box, float labels) {
        int lx = box.x + CENTER_X - LOGO / 2, ly = box.y + LOGO_Y;
        // Brand badge: the KOTH mark in white on an accent tile with a soft accent glow.
        int badgeFill = gui.accentAt(0) | 0xFF000000;
        gui.softGlow(lx + LOGO / 2, ly + LOGO / 2 + 2, LOGO * 2, badgeFill, 60);
        gui.plate(new DashboardBase.Box(lx, ly, LOGO, LOGO), 9, badgeFill, badgeFill, DashboardBase.alpha(0xFFFFFFFF, .16f));
        int mark = 20, inset = (LOGO - mark) / 2;
        // With the Christmas hat the mark moves a little down and right, so the hat sits inside the badge.
        int nudge = dev.koth.ui.KothFestiveLogo.season() ? 2 : 0;
        int markX = lx + inset + nudge / 2, markY = ly + inset + nudge;
        gui.graphics.drawTexture(RenderPipelines.GUI_TEXTURED, DashboardBase.LOGO, markX, markY, 0, 0, mark, mark,
            128, 128, 128, 128, gui.faded(PvpTheme.onAccent(badgeFill)));
        dev.koth.ui.KothFestiveLogo.hat(gui.graphics, markX, markY, mark, gui.fade);

        if (labels > .01f) {
            int tx = box.x + TEXT_X - slide(labels);
            int room = OPEN - TEXT_X - 12;
            int cy = ly + LOGO / 2;
            text(gui.fit("KOTH Client", room, BRAND_TYPE, true), tx, cy - 7, BRAND_TYPE, DashboardBase.alpha(gui.ink, labels), true);
            String prefix = "Version: ";
            int small = KothPvpGui.TYPE_LABEL;
            text(prefix, tx, cy + 9, small, DashboardBase.alpha(gui.muted, labels), false);
            text(VERSION, tx + gui.textWidth(prefix, small, false), cy + 9, small,
                DashboardBase.alpha(accentText(gui.accentAt(0)), labels), true);
        }

        // Divider under the header: 40 px centred in the collapsed rail, full width when open.
        gui.fill(box.x + 12, box.y + HEADER_H, box.w - 24, 1, hairline());
    }

    // =====================================================================
    // Pages
    // =====================================================================

    /** Row pitch for this rail height: 40 normally, tighter (on the 4 px grid) on short windows. */
    private static int pitch(int height) {
        int room = height - FEATURES_TOP - SECTION_GAP - PROFILE_H - 12;
        int count = KothPvpGui.FEATURES.size() + KothPvpGui.OTHERS.size();
        int fit = room / Math.max(1, count) / KothPvpGui.GRID * KothPvpGui.GRID;
        return Math.clamp(fit, PITCH_MIN, PITCH_MAX);
    }

    private void drawPages(DashboardBase.Box box, float labels) {
        int pitch = pitch(box.h);
        int rowH = pitch - ROW_GAP;
        int featuresEnd = FEATURES_TOP + KothPvpGui.FEATURES.size() * pitch;
        int othersLabel = featuresEnd + 16;
        int othersTop = featuresEnd + SECTION_GAP;

        // Selection pill first (under the rows), gliding to the selected row.
        int index = KothPvpGui.FEATURES.indexOf(gui.page);
        int target = index >= 0 ? FEATURES_TOP + index * pitch : -1;
        if (index < 0 && (index = KothPvpGui.OTHERS.indexOf(gui.page)) >= 0) target = othersTop + index * pitch;
        if (target >= 0) drawSelection(box, box.y + target, rowH);

        sectionLabel(box, "FEATURES", box.y + FEATURES_LABEL_CY, labels, false);
        int y = box.y + FEATURES_TOP;
        for (String name : KothPvpGui.FEATURES) {
            row(box, name, y, rowH, labels);
            y += pitch;
        }
        sectionLabel(box, "OTHERS", box.y + othersLabel, labels, true);
        y = box.y + othersTop;
        for (String name : KothPvpGui.OTHERS) {
            row(box, name, y, rowH, labels);
            y += pitch;
        }
    }

    /**
     * The highlight pill behind the selected row. Its leading edge moves faster than its trailing edge, so it
     * stretches a little on the way and settles back to the row height.
     */
    private void drawSelection(DashboardBase.Box box, int targetTop, int rowH) {
        boolean down = Double.isNaN(pillTop) || targetTop >= pillTop;
        double top = gui.glide("pvpSidebar.pillTop", targetTop, down ? 15 : 26);
        double bottom = gui.glide("pvpSidebar.pillBottom", targetTop + rowH, down ? 26 : 15);
        pillTop = top;
        int y0 = (int) Math.round(top), y1 = (int) Math.round(bottom);
        if (y1 - y0 < 4) return;

        var pill = new DashboardBase.Box(box.x + INSET, y0, box.w - INSET * 2, y1 - y0);
        float strength = gui.light ? .13f : .17f;
        int first = gui.accentAt(0), second = gui.accentAt(1);
        gui.plate(pill, KothPvpGui.RADIUS_PILL, DashboardBase.alpha(first, strength), DashboardBase.alpha(second, strength),
            DashboardBase.alpha(first, gui.light ? .30f : .26f));

        // Indicator tab on the rail's left edge, centred on the pill (clipped by the rail, so only 3 px show).
        int bar = Math.min(16, pill.h - 12);
        if (bar > 2) {
            var tab = new DashboardBase.Box(box.x - 3, pill.y + (pill.h - bar) / 2, 6, bar);
            gui.plate(tab, 3, first, second, 0);
        }
    }

    private void sectionLabel(DashboardBase.Box box, String label, int cy, float labels, boolean dashWhenCollapsed) {
        // Collapsed, a short dash marks where a section starts; it hands over to the label as the rail opens.
        if (dashWhenCollapsed && labels < .99f) {
            gui.fill(box.x + CENTER_X - 8, cy, 16, 1, DashboardBase.alpha(gui.ink, (gui.light ? .12f : .10f) * (1 - labels)));
        }
        if (labels <= .01f) return;
        int size = KothPvpGui.TYPE_MICRO;
        int color = DashboardBase.alpha(gui.faint, labels);
        int top = cy - capMiddle(size, true);
        int cursor = box.x + 16 - slide(labels);
        // Letter-spaced small caps (1 px tracking).
        for (int i = 0; i < label.length(); i++) {
            String letter = label.substring(i, i + 1);
            gui.text(letter, cursor, top, size, color, true);
            cursor += gui.textWidth(letter, size, true) + 1;
        }
    }

    private void row(DashboardBase.Box box, String name, int y, int h, float labels) {
        var pill = new DashboardBase.Box(box.x + INSET, y, box.w - INSET * 2, h);
        boolean selected = name.equals(gui.page);
        boolean hovered = pill.has(gui.mouseX, gui.mouseY) && gui.popup == null && gui.colorPicker == null;
        float hover = (float) gui.ease(states, "pvpSidebar.hover." + name, hovered ? 1 : 0, 18);
        float chosen = (float) gui.ease(states, "pvpSidebar.selected." + name, selected ? 1 : 0, 16);

        // Soft hover wash (fades out on the selected row, which already has the accent pill).
        float wash = hover * (1 - chosen) * (gui.light ? .05f : .06f);
        if (wash > .003f) {
            int color = DashboardBase.alpha(gui.ink, wash);
            gui.plate(pill, KothPvpGui.RADIUS_PILL, color, color, 0);
        }

        int rest = DashboardBase.mix(gui.muted, gui.ink, gui.light ? .20f : .35f);
        int hoverTint = DashboardBase.mix(rest, gui.ink, hover) | 0xFF000000;
        int iconTint = DashboardBase.mix(hoverTint, accentText(gui.accentAt(0)), chosen) | 0xFF000000;
        int cy = y + h / 2;
        int ix = box.x + ICON_X, iy = cy - ICON / 2;
        pageIcon(name.toLowerCase(Locale.ROOT), ix, iy, iconTint);

        if (labels > .01f) {
            int lx = box.x + LABEL_X - slide(labels);
            int room = OPEN - INSET - 8 - LABEL_X;
            // Regular and bold cross-fade so the weight change on selection is smooth too.
            float regular = labels * (1 - chosen), bold = labels * chosen;
            int textTint = DashboardBase.mix(hoverTint, gui.ink, chosen) | 0xFF000000;
            if (regular > .01f) text(gui.fit(name, room, ROW_TYPE, false), lx, cy, ROW_TYPE, DashboardBase.alpha(textTint, regular), false);
            if (bold > .01f) text(gui.fit(name, room, ROW_TYPE, true), lx, cy, ROW_TYPE, DashboardBase.alpha(gui.ink, bold), true);
        }

        gui.tap(pill, () -> gui.setPage(name), null);
    }

    // =====================================================================
    // Profile
    // =====================================================================

    private void drawProfile(DashboardBase.Box box, float labels) {
        var prefs = gui.settings.preferences;
        String name = username();
        gui.fill(box.x + 12, box.bottom() - PROFILE_H, box.w - 24, 1, hairline());

        int ax = box.x + CENTER_X - AVATAR / 2;
        int ay = box.bottom() - PROFILE_H / 2 - AVATAR / 2;
        var avatar = new DashboardBase.Box(ax, ay, AVATAR, AVATAR);
        if (!drawSkin(avatar)) {
            int top = gui.accentAt(0);
            int bottom = prefs.pvpGradient ? gui.accentAt(1) : DashboardBase.mix(gui.accent, 0xFF000000, .25f);
            gui.plate(avatar, AVATAR / 2, top, bottom, 0);
            String initial = name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
            int size = KothPvpGui.TYPE_HEADING;
            int iw = gui.textWidth(initial, size, true);
            text(initial, ax + (AVATAR - iw) / 2, ay + AVATAR / 2, size, onColor(top), true);
        }

        // Status dot with a ring in the rail's colour.
        boolean online = false;
        try {
            online = !KothMinecraftProfile.offline() || prefs.minecraftName != null && !prefs.minecraftName.isBlank();
        } catch (RuntimeException ignored) {
            // No session yet: show offline.
        }
        int ring = 12, dot = 8;
        var ringBox = new DashboardBase.Box(ax + AVATAR - ring + 2, ay + AVATAR - ring + 2, ring, ring);
        gui.plate(ringBox, ring / 2, gui.sidebarFill, gui.sidebarFill, 0);
        int status = online ? 0xFF22C55E : DashboardBase.mix(gui.muted, gui.sidebarFill, .2f);
        gui.plate(new DashboardBase.Box(ringBox.x + 2, ringBox.y + 2, dot, dot), dot / 2, status, status, 0);

        if (labels > .01f) {
            int tx = box.x + TEXT_X - slide(labels);
            int cy = ay + AVATAR / 2;
            int room = OPEN - TEXT_X - 12;
            text(gui.fit(name, room, ROW_TYPE, true), tx, cy - 7, ROW_TYPE, DashboardBase.alpha(gui.ink, labels), true);
            text(gui.fit(subtitle(online), room, KothPvpGui.TYPE_LABEL, false), tx, cy + 8, KothPvpGui.TYPE_LABEL,
                DashboardBase.alpha(gui.muted, labels), false);
        }
    }

    /** The player's face, masked to a circle; false when it cannot be drawn (then the caller draws an initial). */
    private boolean drawSkin(DashboardBase.Box avatar) {
        // The circular mask is painted in the rail colour, so it only works on an opaque rail.
        if ((gui.sidebarFill >>> 24) != 0xFF) return false;
        // The skin cannot fade, so the initial stands in while the GUI opens or closes.
        if (gui.fade < 1f) return false;
        try {
            var skin = KothMinecraftProfile.skin(gui.settings.preferences.minecraftName);
            if (skin == null) return false;
            net.minecraft.client.gui.PlayerSkinDrawer.draw(gui.graphics, skin, avatar.x, avatar.y, avatar.w);
        } catch (RuntimeException unavailable) {
            return false;
        }
        int px = pixels(AVATAR);
        gui.bitmap("pvpSidebar/avatarMask/" + px, avatar.x, avatar.y, AVATAR, AVATAR,
            gui.sidebarFill, () -> paintCircle(px, false));
        gui.bitmap("pvpSidebar/avatarRing/" + px, avatar.x, avatar.y, AVATAR, AVATAR,
            DashboardBase.alpha(gui.ink, gui.light ? .16f : .14f), () -> paintCircle(px, true));
        return true;
    }

    private String subtitle(boolean online) {
        String override = gui.settings.preferences.minecraftName;
        if (override != null && !override.isBlank()) {
            try {
                return KothMinecraftProfile.detail(override);
            } catch (RuntimeException ignored) {
                // Fall through.
            }
        }
        return online ? "Signed in" : "Offline session";
    }

    private String username() {
        String name = null;
        try {
            name = KothMinecraftProfile.name(gui.settings.preferences.minecraftName);
        } catch (RuntimeException ignored) {
            // No session yet: fall back below.
        }
        if (name == null || name.isBlank()) {
            try {
                var client = MinecraftClient.getInstance();
                if (client != null && client.getSession() != null) name = client.getSession().getUsername();
            } catch (RuntimeException ignored) {
                // Keep the fallback.
            }
        }
        return name == null || name.isBlank() ? "Player" : name.strip();
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    /** Draws text vertically centred on {@code cy} (centre of the capital letters). */
    private void text(String value, int x, int cy, int size, int color, boolean bold) {
        if (value == null || value.isEmpty() || (color >>> 24) == 0) return;
        gui.text(value, x, cy - capMiddle(size, bold), size, color, bold);
    }

    private int capMiddle(int size, boolean bold) {
        return capMiddles.computeIfAbsent(size * 2 + (bold ? 1 : 0), key -> Math.round(gui.typography.capMiddle(size, bold)));
    }

    private static int slide(float labels) {
        return Math.round(SLIDE * (1 - labels));
    }

    private static float smooth(float from, float to, float value) {
        float t = Math.clamp((value - from) / (to - from), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** The accent, nudged towards the text colour so it stays readable on the rail in both Light and Dark. */
    private int accentText(int accent) {
        return DashboardBase.mix(accent, gui.ink, gui.light ? .15f : .20f) | 0xFF000000;
    }

    /** Dark or light ink for text on a coloured fill, by the fill's luminance. */
    private int onColor(int fill) {
        int r = fill >> 16 & 0xFF, g = fill >> 8 & 0xFF, b = fill & 0xFF;
        double luminance = .299 * r + .587 * g + .114 * b;
        return luminance > 165 ? 0xFF111114 : 0xFFFFFFFF;
    }

    /** Pixel size for a bitmap drawn over {@code units} logical pixels (the screen's real resolution, capped). */
    private int pixels(int units) {
        int framebuffer = 0;
        try {
            var client = MinecraftClient.getInstance();
            if (client != null && client.getWindow() != null) framebuffer = client.getWindow().getFramebufferWidth();
        } catch (RuntimeException ignored) {
            // Fall back to one pixel per unit.
        }
        double scale = framebuffer > 0 && gui.screenWidth > 0 ? framebuffer / (double) gui.screenWidth : 1;
        return Math.clamp(Math.round(units * (float) scale), units, units * 4);
    }

    /**
     * White antialiased circle pictures: the mask (opaque outside the circle, clear inside) that rounds the square
     * skin face, or a 1 unit ring along the circle's edge.
     */
    private static BufferedImage paintCircle(int px, boolean ring) {
        var image = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        double c = px / 2.0, r = px / 2.0, stroke = Math.max(1, px / (double) AVATAR);
        for (int y = 0; y < px; y++) {
            for (int x = 0; x < px; x++) {
                double d = Math.hypot(x + .5 - c, y + .5 - c);
                double inside = Math.clamp(r - d + .5, 0, 1);
                double a = ring ? inside * Math.clamp(d - (r - stroke) + .5, 0, 1) : 1 - inside;
                int alpha = (int) Math.round(255 * a);
                if (alpha > 0) image.setRGB(x, y, alpha << 24 | 0xFFFFFF);
            }
        }
        return image;
    }

    /**
     * Page icons: white Lucide line icons (ISC licence) bundled as 96 px PNGs in
     * assets/kothclient/textures/gui/pvp/, shrunk once to the screen's pixel size and tinted. Falls back to the
     * painted outline icons when a PNG is missing.
     */
    private void pageIcon(String kind, int x, int y, int tint) {
        int px = pixels(ICON);
        gui.bitmap("pvpSidebar/png/" + kind + "/" + px, x, y, ICON, ICON, tint, () -> loadIcon(kind, px));
    }

    private static BufferedImage loadIcon(String kind, int px) {
        try (var input = PvpSidebar.class.getResourceAsStream("/assets/kothclient/textures/gui/pvp/" + kind + ".png")) {
            if (input != null) {
                BufferedImage source = javax.imageio.ImageIO.read(input);
                if (source != null) return shrink(source, px);
            }
        } catch (java.io.IOException ignored) {
            // Painted fallback below.
        }
        return paintIcon(kind, px);
    }

    /** Halves with bilinear filtering until close, then one last step: clean edges at any pixel size. */
    private static BufferedImage shrink(BufferedImage source, int px) {
        BufferedImage current = source;
        int size = current.getWidth();
        while (size / 2 >= px) {
            size /= 2;
            current = scaled(current, size);
        }
        return size == px ? current : scaled(current, px);
    }

    private static BufferedImage scaled(BufferedImage source, int size) {
        var out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(source, 0, 0, size, size, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    /** White outline icons drawn on a 24 unit grid (2 unit strokes), scaled to {@code px} pixels. */
    private static BufferedImage paintIcon(String kind, int px) {
        var image = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.scale(px / 24.0, px / 24.0);
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (kind) {
                case "client settings" -> {
                    // Three sliders.
                    double[][] lines = {{14, 4, 21, 4}, {3, 4, 10, 4}, {12, 12, 21, 12}, {3, 12, 8, 12}, {16, 20, 21, 20}, {3, 20, 12, 20},
                        {14, 2, 14, 6}, {8, 10, 8, 14}, {16, 18, 16, 22}};
                    for (double[] line : lines) g.draw(new Line2D.Double(line[0], line[1], line[2], line[3]));
                }
                case "configs" -> {
                    // Two stacked cards: the back one peeks out above and to the left of the front one.
                    var back = new Path2D.Double();
                    back.moveTo(5, 15);
                    back.lineTo(4, 15);
                    back.curveTo(2.9, 15, 2, 14.1, 2, 13);
                    back.lineTo(2, 4);
                    back.curveTo(2, 2.9, 2.9, 2, 4, 2);
                    back.lineTo(13, 2);
                    back.curveTo(14.1, 2, 15, 2.9, 15, 4);
                    back.lineTo(15, 5);
                    g.draw(back);
                    g.draw(new RoundRectangle2D.Double(9, 9, 13, 13, 4, 4));
                }
                case "friends" -> {
                    g.draw(new Ellipse2D.Double(5, 3, 8, 8));
                    var body = new Path2D.Double();
                    body.moveTo(16, 21);
                    body.lineTo(16, 19);
                    body.curveTo(16, 16.79, 14.21, 15, 12, 15);
                    body.lineTo(6, 15);
                    body.curveTo(3.79, 15, 2, 16.79, 2, 19);
                    body.lineTo(2, 21);
                    g.draw(body);
                    g.draw(new Arc2D.Double(11, 3, 8, 8, 75.5, -151, Arc2D.OPEN));
                    var shoulder = new Path2D.Double();
                    shoulder.moveTo(22, 21);
                    shoulder.lineTo(22, 19);
                    shoulder.curveTo(22, 17.2, 20.8, 15.6, 19, 15.13);
                    g.draw(shoulder);
                }
                case "themes" -> {
                    // Paint brush: handle with ferrule, bristles, and the stroke line across them.
                    var handle = new Path2D.Double();
                    handle.moveTo(18.37, 2.63);
                    handle.lineTo(14, 7);
                    handle.lineTo(12.41, 5.41);
                    handle.curveTo(11.63, 4.63, 10.37, 4.63, 9.59, 5.41);
                    handle.lineTo(8, 7);
                    handle.lineTo(17, 16);
                    handle.lineTo(18.59, 14.41);
                    handle.curveTo(19.37, 13.63, 19.37, 12.37, 18.59, 11.59);
                    handle.lineTo(17, 10);
                    handle.lineTo(21.37, 5.63);
                    handle.append(new Arc2D.Double(19.87 - 2.12, 4.13 - 2.12, 4.24, 4.24, -45, 180, Arc2D.OPEN), true);
                    handle.closePath();
                    g.draw(handle);
                    var bristles = new Path2D.Double();
                    bristles.moveTo(9, 8);
                    bristles.curveTo(7, 11, 5, 11.5, 2, 12);
                    bristles.lineTo(10, 22);
                    bristles.curveTo(12, 21, 16, 17, 16, 15);
                    g.draw(bristles);
                    g.draw(new Line2D.Double(14.5, 17.5, 4.5, 15));
                }
                default -> {
                    // Unknown page: a simple rounded square so the row is never blank.
                    g.draw(new RoundRectangle2D.Double(4, 4, 16, 16, 6, 6));
                }
            }
        } finally {
            g.dispose();
        }
        return image;
    }
}
