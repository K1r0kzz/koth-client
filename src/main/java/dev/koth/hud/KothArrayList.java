package dev.koth.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;
import dev.koth.client.KothClient;
import dev.koth.config.KothCatalog;
import dev.koth.config.KothSettings;
import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.util.Identifier;

/**
 * ArrayList: the enabled modules stacked in a screen corner, longest first, so the list forms a staircase.
 * <p>
 * Every name is coloured by a wave that flows down the list (theme accent, two custom colours, rainbow or one
 * static colour). Names slide in from the screen edge and fade when a module turns on, slide back out when it turns
 * off, and the rest glide to their new places. Only positions and opacity move: line sizes never animate.
 */
public final class KothArrayList implements AutoCloseable {
    public static final String NAME = "ArrayList";
    private static final String CLIENT_SETTINGS = "Client settings";
    private static final int SUFFIX_INK = 0xFFF1F1F3;
    private static final int BACKDROP = 0xFF151A24;
    private static final float SNAP = 6;

    private record Row(String key, String label, String suffix, String category, int categoryIndex) {}

    private static final class Line {
        Row row;
        boolean wanted;
        float shown;
        float y = Float.NaN;
        float x;
        int width;
        float alpha;
    }

    private final KothSettings settings;
    private final LinkedHashMap<String, Line> lines = new LinkedHashMap<>();
    private List<Row> rows = List.of();
    private KothPaint paint;
    private KothTypography type;
    private String typeFont = "";
    private long lastFrame;
    private int ticks;
    // On-screen box of the list (GUI pixels), for dragging it in chat like a HUD widget.
    private float boxX, boxY, boxW, boxH;
    private boolean boxShown, grabbed, hovered;
    private double grabX, grabY, mouseX = -1, mouseY = -1;

    public KothArrayList(KothSettings settings) {
        this.settings = settings;
    }

    public void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (ticks++ % 4 == 0) rows = KothRuntimeModules.nativeEnabled(NAME) ? collect() : List.of();
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.of("kothclient", "arraylist"), (graphics, tick) -> {
            if (KothCapture.separatingHud()) KothCapture.deferHud(() -> render(graphics));
            else render(graphics);
        });
        // In chat the list can be dragged anywhere, like the other HUD widgets. It sticks to the side and the
        // top or bottom it is closest to, so it keeps growing away from that corner as modules turn on.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenEvents.afterRender(screen).register((ignored, g, mx, my, delta) -> { mouseX = mx; mouseY = my; });
            ScreenMouseEvents.allowMouseClick(screen).register((ignored, click) -> {
                if (click.button() != 0 || !boxShown || !KothRuntimeModules.nativeEnabled(NAME) || !inside(click.x(), click.y())) return true;
                grabbed = true;
                grabX = click.x() - boxX;
                grabY = click.y() - boxY;
                return false;
            });
            ScreenMouseEvents.allowMouseDrag(screen).register((ignored, click, dx, dy) -> {
                if (!grabbed || click.button() != 0) return true;
                moveTo(screen.width, screen.height, click.x() - grabX, click.y() - grabY);
                return false;
            });
            ScreenMouseEvents.allowMouseRelease(screen).register((ignored, click) -> {
                if (!grabbed || click.button() != 0) return true;
                grabbed = false;
                settings.save();
                return false;
            });
            ScreenEvents.remove(screen).register(ignored -> {
                if (grabbed) settings.save();
                grabbed = false;
                mouseX = mouseY = -1;
            });
        });
    }

    private boolean inside(double x, double y) {
        return x >= boxX - 2 && x < boxX + boxW + 2 && y >= boxY - 2 && y < boxY + boxH + 2;
    }

    /** Places the list's box with its top-left at (left, top), snapping to the screen edges, and stores the anchor. */
    private void moveTo(int screenW, int screenH, double left, double top) {
        double x = Math.clamp(left, 0, Math.max(0, screenW - boxW)), y = Math.clamp(top, 0, Math.max(0, screenH - boxH));
        if (x < SNAP) x = 0;
        if (screenW - (x + boxW) < SNAP) x = screenW - boxW;
        if (y < SNAP) y = 0;
        if (screenH - (y + boxH) < SNAP) y = screenH - boxH;
        boolean right = x + boxW / 2 > screenW / 2.0, bottom = y + boxH / 2 > screenH / 2.0;
        double anchorX = (right ? x + boxW : x) / screenW, anchorY = (bottom ? y + boxH : y) / screenH;
        var state = settings.preferences.modules.computeIfAbsent(NAME, ignored -> new KothSettings.ModuleState());
        state.options.put("Anchor X", new JsonPrimitive(Math.round(anchorX * 10000) / 10000.0));
        state.options.put("Anchor Y", new JsonPrimitive(Math.round(anchorY * 10000) / 10000.0));
        boxX = (float)x;
        boxY = (float)y;
    }

    // ---------------------------------------------------------------- options

    private static boolean flag(String key, boolean fallback) { return KothRuntimeModules.flag(NAME, key, fallback); }
    private static String choice(String key, String fallback) { return KothRuntimeModules.choice(NAME, key, fallback); }
    private static double number(String key, double fallback, double min, double max) {
        return KothRuntimeModules.number(NAME, key, fallback, min, max);
    }

    private static int color(String key, int fallback) {
        String text = choice(key, "");
        try {
            if (!text.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) return fallback;
            int value = (int)Long.parseLong(text.substring(1), 16);
            return text.length() == 7 ? 0xFF000000 | value : value | 0xFF000000;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    // ---------------------------------------------------------------- module list

    private List<Row> collect() {
        KothCatalog base = KothClient.catalog();
        if (base == null) return List.of();
        KothCatalog catalog = KothRuntimeModules.catalog(base);
        boolean hideVisuals = flag("Hide Visuals", false);
        boolean hideUnbound = flag("Hide Unbound", false);
        boolean showMode = flag("Show Mode", true);
        boolean lower = flag("Lowercase", false);
        String style = choice("Mode Style", "Plain");
        var out = new ArrayList<Row>();
        for (var entry : catalog.modules()) {
            String name = entry.name(), category = entry.category();
            if (name.equals(NAME) || name.equals(KothRuntimeModules.SHOW_HUD) || category.equals(CLIENT_SETTINGS)
                || !KothCatalog.visible(name, category) || hideVisuals && category.equals("Visuals")) continue;
            if (!KothRuntimeModules.enabled(name)) continue;
            if (hideUnbound) {
                String key = KothRuntimeModules.moduleKey(name);
                if (key == null || key.isEmpty() || key.equals("Unbound")) continue;
            }
            String label = KothCatalog.displayName(name);
            String suffix = showMode ? mode(entry) : "";
            if (!suffix.isEmpty()) suffix = switch (style) {
                case "Brackets" -> "[" + suffix + "]";
                case "Dash" -> "- " + suffix;
                default -> suffix;
            };
            if (lower) {
                label = label.toLowerCase(Locale.ROOT);
                suffix = suffix.toLowerCase(Locale.ROOT);
            }
            out.add(new Row(name, label, suffix, category, Math.max(0, catalog.categories().indexOf(category))));
        }
        return List.copyOf(out);
    }

    /** The module's current Mode, made readable ("NORTHERN_LIGHTS" becomes "Northern Lights"); empty when none. */
    private static String mode(KothCatalog.Entry entry) {
        for (List<JsonElement> setting : entry.settings()) {
            if (setting.size() < 2) continue;
            String label = setting.get(0).getAsString(), kind = setting.get(1).getAsString();
            if (!label.equalsIgnoreCase("Mode") || !(kind.equals("select") || kind.equals("readonly") || kind.equals("number"))) continue;
            JsonElement fallback = setting.size() > 2 && setting.get(2) != null ? setting.get(2) : JsonNull.INSTANCE;
            JsonElement value = KothRuntimeModules.currentSetting(entry.name(), label, fallback);
            if (value == null || !value.isJsonPrimitive()) return "";
            var primitive = value.getAsJsonPrimitive();
            if (primitive.isBoolean()) return "";
            String text;
            if (primitive.isNumber()) {
                double number = primitive.getAsDouble();
                text = number == Math.rint(number) ? Long.toString((long) number) : String.format(Locale.ROOT, "%.1f", number);
            } else text = readable(primitive.getAsString());
            return text.length() > 22 ? "" : text;
        }
        return "";
    }

    private static String readable(String text) {
        text = text.strip();
        if (text.isEmpty() || !text.equals(text.toUpperCase(Locale.ROOT)) || text.chars().noneMatch(Character::isLetter)) return text;
        var out = new StringBuilder();
        for (String word : text.replace('_', ' ').split("\\s+")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return out.toString();
    }

    // ---------------------------------------------------------------- colour

    private record Palette(String mode, int[] stops, float speed, float spread) {
        int first() { return stops[0]; }
    }

    /** Ready-made palettes: each is a loop of colours the wave flows through. */
    private static int[] preset(String name) {
        return switch (name) {
            case "Aqua" -> new int[]{0xFF5CE1C6, 0xFF6F8DFF, 0xFF6FF0A0};
            case "Astolfo" -> new int[]{0xFFFF7AC6, 0xFFB98CFF, 0xFF7FD8FF};
            case "Ocean" -> new int[]{0xFF2E9BFF, 0xFF4FE0FF, 0xFF3C6BFF};
            case "Sunset" -> new int[]{0xFFFF5F6D, 0xFFFFC371, 0xFFFF8A5C};
            case "Mint" -> new int[]{0xFF3EF0B0, 0xFFB4FFD2, 0xFF3BD4C0};
            case "Lavender" -> new int[]{0xFFB79CFF, 0xFFE6CCFF, 0xFF8C7BFF};
            case "Fire" -> new int[]{0xFFFF3D2E, 0xFFFFB02E, 0xFFFF6A2E};
            default -> null;
        };
    }

    private Palette palette() {
        String mode = choice("Color", "Aqua");
        int accent = settings.accent() | 0xFF000000;
        int[] stops = preset(mode);
        if (stops == null) stops = switch (mode) {
            case "Custom", "Static" -> new int[]{color("Primary Color", 0xFF5EE7C4), color("Secondary Color", 0xFF7F8CFF)};
            case "Rainbow" -> new int[]{0xFFFFFFFF};
            default -> new int[]{accent, themeGlow(accent)};
        };
        return new Palette(mode, stops, (float)number("Wave Speed", 1, 0, 4), (float)number("Wave Spread", 1, .2, 4));
    }

    /**
     * The theme wave's second colour: the dashboard theme's glow colour, lifted so it reads on the HUD, or the
     * accent turned along the hue wheel when the theme's glow is unknown or too close to the accent.
     */
    private int themeGlow(int accent) {
        int glow = settings.preferences.themeGlow;
        if (glow == 0) return themePartner(accent);
        float[] hsb = Color.RGBtoHSB(glow >> 16 & 255, glow >> 8 & 255, glow & 255, null);
        int lifted = 0xFF000000 | Color.HSBtoRGB(hsb[0], Math.min(hsb[1], .85f), Math.max(hsb[2], .78f)) & 0xFFFFFF;
        int distance = Math.abs((lifted >> 16 & 255) - (accent >> 16 & 255)) + Math.abs((lifted >> 8 & 255) - (accent >> 8 & 255))
            + Math.abs((lifted & 255) - (accent & 255));
        return distance < 60 ? themePartner(accent) : lifted;
    }

    /** A second colour for the theme wave: the accent turned a little along the hue wheel and lifted. */
    private static int themePartner(int accent) {
        float[] hsb = Color.RGBtoHSB(accent >> 16 & 255, accent >> 8 & 255, accent & 255, null);
        float hue = hsb[0] + .085f;
        float saturation = Math.clamp(hsb[1] * .8f, 0f, 1f);
        float brightness = Math.clamp(Math.max(hsb[2], .82f) + .12f, 0f, 1f);
        return 0xFF000000 | Color.HSBtoRGB(hue - (float)Math.floor(hue), saturation, brightness) & 0xFFFFFF;
    }

    /** Colour at a height in the list; the wave travels downwards over time. */
    private static int colorAt(Palette palette, float y, float lineHeight, double seconds) {
        if (palette.mode.equals("Static")) return palette.first();
        if (palette.mode.equals("Rainbow")) {
            double phase = y / (lineHeight * 9 * palette.spread) - seconds * palette.speed * .1;
            float hue = (float)(phase - Math.floor(phase));
            return 0xFF000000 | Color.HSBtoRGB(1 - hue, .52f, 1f) & 0xFFFFFF;
        }
        // The colours loop: each stop blends smoothly into the next, about four names per stop.
        int count = palette.stops.length;
        double period = lineHeight * 4 * count * palette.spread;
        double phase = y / period - seconds * palette.speed * .1;
        double at = (phase - Math.floor(phase)) * count;
        int index = (int)at % count;
        float t = (float)(at - Math.floor(at));
        t = t * t * (3 - 2 * t);
        return vivid(palette.stops[index], palette.stops[(index + 1) % count], t);
    }

    /**
     * Mixes two colours in OKLCH: lightness and saturation blend evenly and the hue turns the short way round the
     * colour wheel, so yellow to lilac passes through warm pinks instead of the grey a plain RGB mix gives.
     */
    private static int vivid(int a, int b, float t) {
        double[] p = oklch(a), q = oklch(b);
        double hueA = p[2], hueB = q[2];
        if (p[1] < .02) hueA = hueB;
        if (q[1] < .02) hueB = hueA;
        double turn = hueB - hueA;
        if (turn > Math.PI) turn -= Math.PI * 2;
        if (turn < -Math.PI) turn += Math.PI * 2;
        double l = p[0] + (q[0] - p[0]) * t, c = p[1] + (q[1] - p[1]) * t, h = hueA + turn * t;
        double labA = c * Math.cos(h), labB = c * Math.sin(h);
        double l1 = l + .3963377774 * labA + .2158037573 * labB;
        double m1 = l - .1055613458 * labA - .0638541728 * labB;
        double s1 = l - .0894841775 * labA - 1.2914855480 * labB;
        l1 = l1 * l1 * l1; m1 = m1 * m1 * m1; s1 = s1 * s1 * s1;
        double r = 4.0767416621 * l1 - 3.3077115913 * m1 + .2309699292 * s1;
        double g = -1.2684380046 * l1 + 2.6097574011 * m1 - .3413193965 * s1;
        double bl = -.0041960863 * l1 - .7034186147 * m1 + 1.7076147010 * s1;
        return 0xFF000000 | encode(r) << 16 | encode(g) << 8 | encode(bl);
    }

    private static double[] oklch(int color) {
        double r = decode(color >> 16 & 255), g = decode(color >> 8 & 255), b = decode(color & 255);
        double l = Math.cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b);
        double m = Math.cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b);
        double s = Math.cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b);
        double labL = .2104542553 * l + .7936177850 * m - .0040720468 * s;
        double labA = 1.9779984951 * l - 2.4285922050 * m + .4505937099 * s;
        double labB = .0259040371 * l + .7827717662 * m - .8086757660 * s;
        return new double[]{labL, Math.hypot(labA, labB), Math.atan2(labB, labA)};
    }

    private static double decode(int channel) {
        double v = channel / 255.0;
        return v <= .04045 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4);
    }

    private static int encode(double linear) {
        double v = linear <= .0031308 ? linear * 12.92 : 1.055 * Math.pow(Math.max(0, linear), 1 / 2.4) - .055;
        return (int)Math.round(Math.clamp(v, 0, 1) * 255);
    }

    private static int lerp(int a, int b, float t) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    private static int alpha(int color, float alpha) {
        int a = Math.round(Math.clamp(alpha, 0f, 1f) * (color >>> 24));
        return a << 24 | color & 0xFFFFFF;
    }

    // ---------------------------------------------------------------- drawing

    private void render(DrawContext graphics) {
        MinecraftClient client = MinecraftClient.getInstance();
        boxShown = false;
        if (!KothRuntimeModules.nativeEnabled(NAME)) {
            lines.clear();
            lastFrame = 0;
            return;
        }
        if (client.player == null || client.currentScreen != null && !(client.currentScreen instanceof ChatScreen)) return;
        boolean chat = client.currentScreen instanceof ChatScreen;
        if (paint == null) paint = new KothPaint(client.getTextureManager(), 3).atlased();
        // DM Sans by default: geometric and round, like the classic lists. Inter matches the rest of the client.
        String fontName = choice("Font", "DM Sans");
        if (type == null || !fontName.equals(typeFont)) {
            if (type != null) type.close();
            type = fontName.equals("Inter") ? new KothTypography(client.getTextureManager(), 3)
                : new KothTypography(client.getTextureManager(), 3, KothTypography.bundled("dmsans-regular.ttf", java.awt.Font.PLAIN),
                    KothTypography.bundled("dmsans-semibold.ttf", java.awt.Font.BOLD));
            typeFont = fontName;
        }
        paint.beginFrame();
        type.beginFrame();
        if (dev.koth.hud.pill.PillHud.enabled()) {
            renderPills(graphics, client, chat);
            return;
        }

        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 : Math.min(.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        boolean motion = settings.preferences.motion && flag("Animations", true);
        float follow = motion && !grabbed ? 1 - (float)Math.exp(-dt * 15) : 1;
        float fade = motion ? dt / .24f : 1;

        // Layout options. The anchor is the corner of the list nearest its screen corner, as a screen fraction.
        float anchorFracX = (float)number("Anchor X", 1, 0, 1), anchorFracY = (float)number("Anchor Y", 0, 0, 1);
        boolean right = anchorFracX >= .5f, bottom = anchorFracY >= .5f;
        int size = (int)Math.round(number("Text Size", 10, 6, 16));
        int padY = (int)Math.round(number("Line Spacing", 1, 0, 8));
        int padX = Math.max(3, Math.round(size * .38f));
        int lineHeight = size + 3 + padY * 2;
        boolean bold = flag("Bold", false);
        String bar = choice("Bar", "None");
        int barWidth = bar.equals("None") ? 0 : 2;
        boolean outline = bar.equals("Outline");
        // Same size at every GUI scale (sized for GUI scale 2 at 1080p, growing with the window).
        float scale = (float)number("Scale", 1, .5, 2) * dev.koth.ui.KothUiScale.gui();
        float screenW = graphics.getScaledWindowWidth() / scale, screenH = graphics.getScaledWindowHeight() / scale;
        float anchorX = anchorFracX * screenW, anchorY = anchorFracY * screenH;
        boolean atEdge = right ? screenW - anchorX < 1 : anchorX < 1;

        // Sync the animated lines with the module list.
        for (Line line : lines.values()) line.wanted = false;
        for (Row row : rows) {
            Line line = lines.computeIfAbsent(row.key, key -> new Line());
            line.row = row;
            line.wanted = true;
        }
        lines.values().removeIf(line -> !line.wanted && line.shown <= 0);
        for (Line line : lines.values()) {
            Row row = line.row;
            int text = type.width(row.label, size, bold) + (row.suffix.isEmpty() ? 0 : Math.round(size * .42f) + type.width(row.suffix, size, false));
            line.width = padX * 2 + text + barWidth + (outline ? 1 : 0);
        }

        String sort = choice("Sort", "Length");
        Comparator<Line> order = switch (sort) {
            case "Alphabetical" -> Comparator.comparing(line -> line.row.label.toLowerCase(Locale.ROOT));
            case "Category" -> Comparator.<Line>comparingInt(line -> line.row.categoryIndex).thenComparing(line -> -line.width);
            default -> Comparator.<Line>comparingInt(line -> -line.width).thenComparing(line -> line.row.label);
        };
        List<Line> wanted = lines.values().stream().filter(line -> line.wanted).sorted(order).toList();
        Map<Line, Float> targets = new HashMap<>();
        for (int i = 0; i < wanted.size(); i++) {
            float y = bottom ? anchorY - (i + 1) * lineHeight : anchorY + i * lineHeight;
            targets.put(wanted.get(i), y);
        }
        for (Line line : lines.values()) {
            Float target = targets.get(line);
            if (target != null) {
                if (Float.isNaN(line.y)) line.y = target;
                line.y += (target - line.y) * follow;
                if (Math.abs(target - line.y) < .02f) line.y = target;
            }
            line.shown = Math.clamp(line.shown + (line.wanted ? fade : -fade), 0f, 1f);
            float eased = 1 - (float)Math.pow(1 - line.shown, 3);
            line.alpha = eased;
            // From the screen edge the names slide fully in; away from it they glide a short way while fading.
            float slide = (1 - eased) * (atEdge ? line.width + 6 : 18);
            line.x = right ? anchorX - line.width + slide : anchorX - slide;
        }
        List<Line> visible = new ArrayList<>(lines.values().stream().filter(line -> line.alpha > .004f && !Float.isNaN(line.y)).toList());
        visible.sort(Comparator.comparingDouble(line -> line.y));

        // Box of the settled list, used to grab it in chat. An empty list shows a placeholder there.
        int widest = 0;
        for (Line line : wanted) widest = Math.max(widest, line.width);
        boolean placeholder = wanted.isEmpty();
        if (placeholder) widest = padX * 2 + type.width(NAME, size, bold);
        float listHeight = Math.max(1, wanted.size()) * lineHeight;
        float listLeft = right ? anchorX - widest : anchorX, listTopY = bottom ? anchorY - listHeight : anchorY;
        if (!grabbed) {
            boxX = listLeft * scale;
            boxY = listTopY * scale;
        }
        boxW = widest * scale;
        boxH = listHeight * scale;
        boxShown = true;
        hovered = chat && (grabbed || inside(mouseX, mouseY));
        if (visible.isEmpty() && !chat) return;

        Palette palette = palette();
        double seconds = now / 1e9;
        float listTop = listTopY;
        String background = choice("Background", "Solid");
        float opacity = (float)number("Background Opacity", 50, 0, 100) / 100f;
        boolean glow = flag("Glow", false), shadow = flag("Text Shadow", true), perLetter = flag("Per Letter", true);

        graphics.createNewRootLayer();
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        pose.scale(scale, scale);
        try {
            for (Line line : visible) {
                Row row = line.row;
                float a = line.alpha;
                int top = colorAt(palette, line.y - listTop, lineHeight, seconds);
                int under = colorAt(palette, line.y - listTop + lineHeight, lineHeight, seconds);
                int ink = colorAt(palette, line.y - listTop + lineHeight / 2f, lineHeight, seconds);
                int w = line.width, h = lineHeight;
                pose.pushMatrix();
                pose.translate(line.x, line.y);

                // Background.
                if (opacity > 0) switch (background) {
                    case "Rounded" -> paint.fadingPanel(graphics, 0, 0, w, h - 1, Math.min(4, h / 3), BACKDROP, 0,
                        Math.round(255 * opacity * a));
                    case "Fade" -> horizontal(graphics, 0, 0, w, h, right ? alpha(BACKDROP, 0) : alpha(BACKDROP, opacity * a),
                        right ? alpha(BACKDROP, opacity * a) : alpha(BACKDROP, 0));
                    case "None" -> { }
                    default -> graphics.fill(0, 0, w, h, alpha(BACKDROP, opacity * a));
                }
                // Coloured glow rising from the screen edge.
                if (glow) {
                    int strong = alpha(ink, .20f * a), clear = alpha(ink, 0);
                    horizontal(graphics, 0, 0, w, h, right ? clear : strong, right ? strong : clear);
                }
                // Bars: on the screen edge, on the inner side, or both for the outline.
                if (barWidth > 0) {
                    int edgeX = right ? w - barWidth : 0, innerX = right ? 0 : w - barWidth;
                    if (bar.equals("Edge") || outline) graphics.fillGradient(edgeX, 0, edgeX + barWidth, h, alpha(top, a), alpha(under, a));
                    if (bar.equals("Inner")) graphics.fillGradient(innerX, 0, innerX + barWidth, h, alpha(top, a), alpha(under, a));
                    if (outline) {
                        int ox = right ? 0 : w - 1;
                        graphics.fillGradient(ox, 0, ox + 1, h, alpha(top, a), alpha(under, a));
                    }
                }
                // Name and mode.
                int textX = padX + (right ? (outline ? 1 : bar.equals("Inner") ? barWidth : 0) : (bar.equals("Edge") || outline ? barWidth : 0));
                int textY = Math.round(h / 2f - type.capMiddle(size, bold));
                int nameWidth = type.width(row.label, size, bold);
                int suffixX = textX + nameWidth + Math.round(size * .42f);
                if (shadow) {
                    pose.pushMatrix();
                    pose.translate(.6f, .6f);
                    type.draw(graphics, row.label, textX, textY, size, alpha(0xFF000000, .4f * a), bold);
                    if (!row.suffix.isEmpty()) type.draw(graphics, row.suffix, suffixX, textY, size, alpha(0xFF000000, .35f * a), false);
                    pose.popMatrix();
                }
                if (perLetter && !palette.mode.equals("Static")) {
                    // The colour flows through the letters: one smooth gradient per pixel column, word kept whole.
                    float base = line.y - listTop + lineHeight / 2f, startX = line.x + textX;
                    int lineAlpha = Math.round(255 * a);
                    type.drawShaded(graphics, row.label, textX, textY, size, bold, column -> {
                        float along = right ? startX + column : -(startX + column);
                        return lineAlpha << 24 | colorAt(palette, base + along * .25f, lineHeight, seconds) & 0xFFFFFF;
                    });
                } else type.draw(graphics, row.label, textX, textY, size, alpha(ink, a), bold);
                if (!row.suffix.isEmpty()) type.draw(graphics, row.suffix, suffixX, textY, size, alpha(SUFFIX_INK, a), false);
                pose.popMatrix();
            }
            if (outline && !visible.isEmpty()) drawOutline(graphics, visible, right, bottom, lineHeight, palette, listTop, seconds);
            if (chat) {
                if (placeholder) {
                    pose.pushMatrix();
                    pose.translate(listLeft, listTopY);
                    graphics.fill(0, 0, widest, lineHeight, alpha(BACKDROP, .55f));
                    type.draw(graphics, NAME, padX, Math.round(lineHeight / 2f - type.capMiddle(size, bold)), size, 0x99FFFFFF, bold);
                    pose.popMatrix();
                }
                // Editing frame: faint while chat is open, brighter under the mouse or while dragging.
                int frame = alpha(0xFFFFFFFF, grabbed ? .7f : hovered ? .45f : .14f);
                pose.pushMatrix();
                pose.translate(listLeft - 1, listTopY - 1);
                int fw = widest + 2, fh = Math.round(listHeight) + 2;
                graphics.fill(0, 0, fw, 1, frame);
                graphics.fill(0, fh - 1, fw, fh, frame);
                graphics.fill(0, 1, 1, fh - 1, frame);
                graphics.fill(fw - 1, 1, fw, fh - 1, frame);
                pose.popMatrix();
            }
        } finally {
            pose.popMatrix();
        }
    }

    private KothTypography pillType;

    /** Pill style: one pill per module, right-aligned to the list's anchor; only the place and the scale are yours. */
    private void renderPills(DrawContext graphics, MinecraftClient client, boolean chat) {
        if (pillType == null) pillType = new KothTypography(client.getTextureManager(), 3).atlased();
        pillType.beginFrame();
        List<String> names = dev.koth.hud.pill.PillModuleList.sample();
        float scale = (float)number("Scale", 1, .5, 2) * dev.koth.ui.KothUiScale.gui();
        float screenW = graphics.getScaledWindowWidth(), screenH = graphics.getScaledWindowHeight();
        float fracX = (float)number("Anchor X", 1, 0, 1), fracY = (float)number("Anchor Y", 0, 0, 1);
        List<String> measured = names.isEmpty() ? dev.koth.hud.pill.PillModuleList.preview().subList(0, 1) : names;
        boxW = dev.koth.hud.pill.PillModuleList.width(pillType, measured) * scale;
        boxH = dev.koth.hud.pill.PillModuleList.height(measured) * scale;
        if (!grabbed) {
            boxX = fracX >= .5f ? fracX * screenW - boxW : fracX * screenW;
            boxY = fracY >= .5f ? fracY * screenH - boxH : fracY * screenH;
        }
        boxShown = true;
        hovered = chat && (grabbed || inside(mouseX, mouseY));
        graphics.createNewRootLayer();
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(boxX + boxW, boxY);
            pose.scale(scale, scale);
            dev.koth.hud.pill.PillModuleList.draw(graphics, paint, pillType, dev.koth.hud.pill.PillHud.VIOLET, 0, names);
        } finally {
            pose.popMatrix();
        }
        if (hovered) {
            int x = Math.round(boxX), y = Math.round(boxY), r = Math.round(boxX + boxW), b = Math.round(boxY + boxH);
            int frame = alpha(0xFFFFFFFF, grabbed ? .7f : .45f);
            graphics.fill(x, y, r, y + 1, frame);
            graphics.fill(x, b - 1, r, b, frame);
            graphics.fill(x, y, x + 1, b, frame);
            graphics.fill(r - 1, y, r, b, frame);
        }
    }

    /**
     * Staircase outline: between two neighbouring names a 1-pixel step joins their inner edges, and the end of the
     * list away from the screen edge is closed across the last name.
     */
    private void drawOutline(DrawContext graphics, List<Line> visible, boolean right, boolean bottom, int lineHeight,
                             Palette palette, float listTop, double seconds) {
        var pose = graphics.getMatrices();
        for (int i = 0; i + 1 < visible.size(); i++) {
            Line upper = visible.get(i), lower = visible.get(i + 1);
            float upperInner = right ? upper.x : upper.x + upper.width;
            float lowerInner = right ? lower.x : lower.x + lower.width;
            float y = upper.y + lineHeight - 1;
            float from = Math.min(upperInner, lowerInner), to = Math.max(upperInner, lowerInner);
            step(graphics, pose, from, y, to - from + 1, alpha(colorAt(palette, y - listTop, lineHeight, seconds), Math.min(upper.alpha, lower.alpha)));
        }
        Line end = bottom ? visible.getFirst() : visible.getLast();
        float y = bottom ? end.y : end.y + lineHeight - 1;
        step(graphics, pose, end.x, y, end.width, alpha(colorAt(palette, y - listTop, lineHeight, seconds), end.alpha));
    }

    private static void step(DrawContext graphics, org.joml.Matrix3x2fStack pose, float x, float y, float length, int color) {
        if (length < .5f || (color >>> 24) == 0) return;
        pose.pushMatrix();
        pose.translate(x, y);
        graphics.fill(0, 0, Math.max(1, Math.round(length)), 1, color);
        pose.popMatrix();
    }

    /** Left-to-right gradient drawn as thin strips. */
    private static void horizontal(DrawContext graphics, int x, int y, int w, int h, int from, int to) {
        if (w <= 0 || h <= 0 || (from >>> 24) == 0 && (to >>> 24) == 0) return;
        int steps = Math.min(w, 24);
        for (int i = 0; i < steps; i++) {
            int x0 = x + w * i / steps, x1 = x + w * (i + 1) / steps;
            if (x1 <= x0) continue;
            float t = (i + .5f) / steps;
            int a = Math.round((from >>> 24) + ((to >>> 24) - (from >>> 24)) * t);
            graphics.fill(x0, y, x1, y + h, a << 24 | lerp(from, to, t) & 0xFFFFFF);
        }
    }

    @Override
    public void close() {
        if (paint != null) paint.close();
        if (type != null) type.close();
        if (pillType != null) pillType.close();
    }
}
