package dev.koth.hud.pill;

import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.BasicStroke;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Crystal Aura's "Center Screen": a small pill under the crosshair with a crystal and how many are left in the hotbar.
 * The crystal turns while the module works, and its core jumps with every one that goes off. When nothing can be placed
 * the pill opens to the right and says why; reasons that only last a tick or two are never shown.
 */
public final class PillCrystals {
    private PillCrystals() {}

    private static final int HEIGHT = 16, BELOW_CROSSHAIR = 19;
    private static final int PAD_LEFT = 5, PAD_RIGHT = 7, ICON = 12, ICON_GAP = 3, LABEL_GAP = 6;
    private static final int LOW = 16;
    private static final int AMBER = 0xFFFFB547, RED = 0xFFFF6B7A, REASON = 0xFFC9C5D0;
    /** How long a reason has to last before it is shown, and how long without one before the pill closes. */
    private static final long SHOW_AFTER = 180, HIDE_AFTER = 260;
    /** Degrees per second of the crystal while the module works. A quarter turn looks like none, so it rests on those. */
    private static final float SPIN = 210;
    /** Without a target the pill steps back; its text less so, to stay readable. */
    private static final float QUIET = .7f;

    private static KothPaint paint;
    private static KothTypography type;

    private static long lastFrame;
    private static float angle, spin, pulse, opacity, width, labelAlpha;
    private static int blastSeen, countShown, countBefore;
    private static float countSlide = 1;
    private static String label, wanted;
    private static long wantedSince;

    /**
     * @param reason why no crystal is on its way, as Crystal Aura calls it, or null
     * @param working whether one is being placed or hit
     * @param blast changes with every crystal that is hit
     */
    public static void render(DrawContext g, int count, String reason, boolean working, int blast) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (paint == null) {
            paint = new KothPaint(client.getTextureManager(), 3).atlased();
            type = new KothTypography(client.getTextureManager(), 3).atlased();
        }
        paint.beginFrame();
        type.beginFrame();
        long now = System.currentTimeMillis();
        String next = name(reason);
        boolean lit = working;
        if (now - lastFrame > 500 || now < lastFrame) {
            // Hidden until now: start closed, without catching up on what happened meanwhile.
            opacity = 0;
            label = wanted = null;
            labelAlpha = pulse = spin = angle = 0;
            blastSeen = blast;
            countShown = countBefore = count;
            countSlide = 1;
            width = 0;
        }
        float seconds = Math.clamp((now - lastFrame) / 1000f, 0, .1f);
        lastFrame = now;

        if (!java.util.Objects.equals(next, wanted)) {
            wanted = next;
            wantedSince = now;
        }
        boolean settled = now - wantedSince >= (wanted == null ? HIDE_AFTER : SHOW_AFTER);
        boolean changing = settled && !java.util.Objects.equals(wanted, label);
        labelAlpha = step(labelAlpha, label != null && !changing ? 1 : 0, seconds / .1f);
        if (changing && labelAlpha <= 0) {
            label = wanted;
            changing = false;
        }

        if (count != countShown) {
            countBefore = countShown;
            countShown = count;
            countSlide = 0;
        }
        countSlide = step(countSlide, 1, seconds / .14f);
        if (blast != blastSeen) {
            blastSeen = blast;
            pulse = 1;
        }
        pulse = step(pulse, 0, seconds / .22f);
        if (!dev.koth.client.KothClient.settings().preferences.motion) {
            // Animations are off: the crystal stays still and numbers change at once.
            countSlide = 1;
            pulse = 0;
            working = false;
            width = 0;
        }
        spin = ease(spin, working ? SPIN : 0, seconds, .12f);
        if (working || spin > 20) angle += spin * seconds;
        else angle = ease(angle, (float)Math.ceil(angle / 90 - .02f) * 90, seconds, .1f);
        if (angle >= 360) angle -= 360;
        opacity = ease(opacity, "No target".equals(label) ? QUIET : 1, seconds, .12f);

        String number = Integer.toString(countShown);
        int numberX = PAD_LEFT + ICON + ICON_GAP;
        int closed = numberX + type.width(number, PillKit.TEXT, true) + PAD_RIGHT;
        int labelX = closed - PAD_RIGHT + LABEL_GAP * 2;
        float open = closed;
        if (label != null) open = labelX + type.width(label, PillKit.SMALL, false) + PAD_RIGHT;
        width = width == 0 ? open : ease(width, open, seconds, .06f);

        // Whole screen pixels, so that edges and letters stay sharp while the pill opens.
        float pixels = Math.max(1, (float)client.getWindow().getScaleFactor());
        float w = snap(width, pixels);
        float x = snap(g.getScaledWindowWidth() / 2f - w / 2, pixels);
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(x, snap(g.getScaledWindowHeight() / 2f + BELOW_CROSSHAIR, pixels));
        pill(g, w, fade(PillTheme.fill(), opacity));

        float inkOpacity = opacity * (1.45f - .45f * opacity);
        crystal(g, PAD_LEFT + ICON / 2f, HEIGHT / 2f, lit, inkOpacity);
        int ink = count == 0 ? RED : count <= LOW ? AMBER : PillTheme.ink();
        float slide = countSlide * countSlide * (3 - 2 * countSlide);
        float way = countShown < countBefore ? 1 : -1;
        if (slide < 1) text(g, Integer.toString(countBefore), numberX, way * 4 * slide, PillKit.TEXT, true, fade(ink, inkOpacity * (1 - slide)), pixels);
        text(g, number, numberX, -way * 4 * (1 - slide), PillKit.TEXT, true, fade(ink, inkOpacity * slide), pixels);

        // The words only come once there is room for them.
        float room = label == null ? 0 : Math.clamp(1 - (open - width) / 8, 0, 1);
        float shown = inkOpacity * labelAlpha * room;
        if (shown > 0) {
            PillKit.dot(g, paint, labelX - LABEL_GAP, HEIGHT / 2f, 2, fade(PillTheme.dot(), shown));
            text(g, label, labelX, 0, PillKit.SMALL, false, fade(tone(label), shown), pixels);
        }
        pose.popMatrix();
    }

    /** A frame and a core, like the crystal itself. */
    private static void crystal(DrawContext g, float cx, float cy, boolean working, float shown) {
        var pose = g.getMatrices();
        int frame = working ? PillTheme.ink() : PillTheme.muted();
        int core = working || pulse > 0 ? PillTheme.accent() : PillTheme.muted();
        pose.pushMatrix();
        pose.translate(cx, cy);
        pose.rotate((float)Math.toRadians(angle));
        PillKit.shape(g, paint, "pill/crystal/frame", -ICON / 2, -ICON / 2, ICON, ICON, fade(frame, shown), (g2, s) -> {
            g2.scale(s, s);
            g2.rotate(Math.PI / 4, ICON / 2d, ICON / 2d);
            g2.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(new RoundRectangle2D.Double(ICON / 2d - 3.1, ICON / 2d - 3.1, 6.2, 6.2, 1.6, 1.6));
        });
        float size = 1 + .4f * pulse * pulse;
        pose.scale(size, size);
        PillKit.shape(g, paint, "pill/crystal/core", -3, -3, 6, 6, fade(KothPaint.mix(core, PillTheme.light(), pulse), shown), (g2, s) -> {
            g2.scale(s, s);
            g2.rotate(Math.PI / 4, 3, 3);
            g2.fill(new RoundRectangle2D.Double(1.7, 1.7, 2.6, 2.6, .7, .7));
        });
        pose.popMatrix();
    }

    /** The pill in three parts that do not overlap: any width at the cost of one picture. */
    private static void pill(DrawContext g, float w, int color) {
        int cap = HEIGHT / 2;
        var pose = g.getMatrices();
        end(g, false, color);
        pose.pushMatrix();
        pose.translate(cap, 0);
        pose.scale(w - HEIGHT, 1);
        g.fill(0, 0, 1, HEIGHT, color);
        pose.popMatrix();
        pose.pushMatrix();
        pose.translate(w - cap, 0);
        end(g, true, color);
        pose.popMatrix();
    }

    private static void end(DrawContext g, boolean right, int color) {
        PillKit.shape(g, paint, right ? "pill/crystal/right" : "pill/crystal/left", 0, 0, HEIGHT / 2, HEIGHT, color, (g2, s) -> {
            Path2D half = new Path2D.Double(new Ellipse2D.Double(right ? -HEIGHT * s / 2 : 0, 0, HEIGHT * s, HEIGHT * s));
            g2.fill(half);
        });
    }

    /** Text with its capitals centred on the pill, {@code shift} units lower. */
    private static void text(DrawContext g, String value, int x, float shift, int size, boolean bold, int color, float pixels) {
        if ((color >>> 24) == 0) return;
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(0, snap(HEIGHT / 2f - type.capMiddle(size, bold), pixels) + shift);
        type.draw(g, value, x, 0, size, color, bold);
        pose.popMatrix();
    }

    /** What the player reads for Crystal Aura's own short names. */
    private static String name(String reason) {
        if (reason == null) return null;
        return switch (reason) {
            case "no target" -> "No target";
            case "no crystal" -> "No crystals";
            case "no obby", "no obsidian" -> "No obsidian";
            case "no placement block" -> "No base";
            case "no place", "no candidate" -> "No spot";
            case "out range" -> "Out of range";
            case "low eff" -> "Low damage";
            case "blocked" -> "Blocked";
            case "blocking" -> "Shield up";
            case "loot" -> "Saving loot";
            case "anchor" -> "Anchor";
            case "totem" -> "Totem";
            default -> reason.isEmpty() ? null : Character.toUpperCase(reason.charAt(0)) + reason.substring(1);
        };
    }

    private static int tone(String label) {
        return switch (label) {
            case "Anchor", "Totem", "Saving loot" -> PillTheme.ink();
            case "No crystals", "No obsidian" -> AMBER;
            default -> REASON;
        };
    }

    private static float step(float value, float target, float amount) {
        return value < target ? Math.min(target, value + amount) : Math.max(target, value - amount);
    }

    /** Moves towards the target at the same speed at any frame rate. */
    private static float ease(float value, float target, float seconds, float time) {
        float next = target + (value - target) * (float)Math.exp(-seconds / time);
        return Math.abs(next - target) < .01f ? target : next;
    }

    private static float snap(float value, float pixels) { return Math.round(value * pixels) / pixels; }

    private static int fade(int color, float amount) {
        return Math.round((color >>> 24) * Math.clamp(amount, 0, 1)) << 24 | color & 0xFFFFFF;
    }
}
