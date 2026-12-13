package dev.koth.ui.preview;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Paints every preview stage in Java2D, in stage units (0..w, 0..h). The stage is two layers: {@link #back}
 * goes under the 3D player and {@link #front} over it, so cosmetics can wrap around the model (the far half
 * of a halo behind the head, the near half in front). Text is not painted here: it is returned as
 * {@link Label}s and drawn with the dashboard's own typography so it matches the rest of the GUI.
 */
public final class PreviewPainter {
    private PreviewPainter() {}

    public record Label(String text, float x, float y, int size, int color, boolean bold, boolean centered) {}

    /** How the 3D player is posed this frame. */
    public record Pose(boolean hurt, float swing, float walk, float walkAmount, float lift) {
        static final Pose STILL = new Pose(false, 0, 0, 0, 0);
    }

    /** Where the 3D player stands: centre x, feet y and pixels per block; size 0 means no player. */
    public record Placement(float cx, float feet, float size) {}

    public static final class Frame {
        public final Graphics2D g;
        public final float w, h;
        public final double t;
        public final int accent;
        public final boolean motion, world, externalSky;
        public final float yaw;
        public final Placement at;
        public final List<Label> labels;

        public Frame(Graphics2D g, float w, float h, double t, int accent, boolean motion, boolean world,
                     boolean externalSky, float yaw, Placement at, List<Label> labels) {
            this.g = g; this.w = w; this.h = h; this.t = t; this.accent = accent; this.motion = motion;
            this.world = world; this.externalSky = externalSky; this.yaw = yaw; this.at = at; this.labels = labels;
        }

        float s() { return at.size; }
        float cx() { return at.cx; }
        float feet() { return at.feet; }
        float top() { return at.feet - 1.8f * at.size; }
        float head() { return at.feet - 1.56f * at.size; }
        float chest() { return at.feet - 1.12f * at.size; }
        float waist() { return at.feet - .78f * at.size; }
        /** 1 when the player faces you, -1 when turned away. */
        float facing() { return (float) Math.cos(Math.toRadians(yaw)); }
        /** Repeating 0..1 phase. */
        double cycle(double seconds) { return ((t / seconds) % 1 + 1) % 1; }
        int cycleIndex(double seconds) { return (int) Math.floor(t / seconds); }
        void label(String text, float x, float y, int size, int color, boolean bold) { labels.add(new Label(text, x, y, size, color, bold, true)); }
        void labelLeft(String text, float x, float y, int size, int color, boolean bold) { labels.add(new Label(text, x, y, size, color, bold, false)); }
    }

    // ---------------------------------------------------------------- placement & pose

    public static Placement placement(PreviewScene.Spec spec, float w, float h, boolean haloCloseUp) {
        return switch (spec.kind()) {
            case AVATAR, ESP -> {
                if (spec.key().equals("wingshalos")) {
                    if (haloCloseUp) { float s = Math.min(h * .52f, w * .62f); yield new Placement(w / 2, h * .62f + s * 1.1f, s); }
                    float s = Math.min(h * .24f, w / 3.4f);
                    yield new Placement(w / 2, h * .80f, s);
                }
                float s = Math.min(h * .265f, w * .40f);
                yield new Placement(w / 2, h * .80f, s);
            }
            case SKY -> new Placement(w * .30f, h * .84f, Math.min(h * .12f, w * .16f));
            default -> new Placement(0, 0, 0);
        };
    }

    public static Pose pose(PreviewScene.Spec spec, double t, boolean motion) {
        if (!motion) return Pose.STILL;
        if (BotPreview.is(spec)) return BotPreview.pose(spec, t);
        if (spec.kind() == PreviewScene.Kind.AVATAR || spec.kind() == PreviewScene.Kind.ESP) {
            if (hits(spec)) {
                double p = ((t / 1.3) % 1);
                return new Pose(p < .14, p < .3 ? (float) (p / .3) : 0, 0, 0, 0);
            }
            if (spec.has("jumpcircle", "landing", "shockwave")) {
                double p = ((t / 1.5) % 1);
                float lift = p < .45 ? (float) Math.sin(p / .45 * Math.PI) * .55f : 0;
                return new Pose(false, 0, 0, 0, lift);
            }
            if (spec.has("footstep", "breadcrumb", "trail", "contrail", "animations")) {
                return new Pose(false, 0, (float) (t * 9), .55f, 0);
            }
        }
        if (spec.kind() == PreviewScene.Kind.SKY) return new Pose(false, 0, 0, 0, 0);
        return Pose.STILL;
    }

    private static boolean hits(PreviewScene.Spec spec) {
        return spec.has("hiteffect", "hitparticle", "particles", "damagepopup", "swordslash", "critical", "killeffect",
            "hitselect", "totempop", "heatcolor", "targetesp", "healthindicator");
    }

    // ---------------------------------------------------------------- entry points

    public static void back(Frame f, PreviewScene.Spec spec) {
        switch (spec.kind()) {
            case AVATAR -> { studio(f, false); avatarBack(f, spec); }
            case ESP -> { studio(f, true); espBack(f, spec); }
            case BLOCKS -> { studio(f, true); diorama(f, spec); }
            case SKY -> skyBack(f, spec);
            case HAND -> handScene(f, spec);
            case HUD -> hudBack(f, spec);
        }
    }

    public static void front(Frame f, PreviewScene.Spec spec) {
        switch (spec.kind()) {
            case AVATAR -> avatarFront(f, spec);
            case ESP -> espFront(f, spec);
            case SKY -> skyFront(f, spec);
            case HUD -> hudFront(f, spec);
            default -> { }
        }
        vignette(f, spec.kind() == PreviewScene.Kind.SKY ? .35f : .5f);
    }

    // ---------------------------------------------------------------- shared helpers

    static Color c(int argb, float alpha) {
        int a = Math.round(((argb >>> 24) == 0 ? 255 : (argb >>> 24)) * Math.clamp(alpha, 0, 1));
        return new Color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, Math.clamp(a, 0, 255));
    }

    static int mix(int a, int b, float t) {
        t = Math.clamp(t, 0, 1);
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    static double hash(int i) {
        double v = Math.sin(i * 12.9898 + 78.233) * 43758.5453;
        return v - Math.floor(v);
    }

    static void glow(Graphics2D g, float x, float y, float r, int argb, float alpha) {
        if (r <= 0 || alpha <= 0) return;
        var tint = c(argb, alpha);
        g.setPaint(new RadialGradientPaint(x, y, r, new float[]{0, .45f, 1},
            new Color[]{tint, c(argb, alpha * .35f), c(argb, 0)}));
        g.fill(new Ellipse2D.Float(x - r, y - r, r * 2, r * 2));
    }

    static void ellipseGlow(Graphics2D g, float x, float y, float rx, float ry, int argb, float alpha) {
        var saved = g.getTransform();
        g.translate(x, y);
        g.scale(1, ry / Math.max(.01f, rx));
        glow(g, 0, 0, rx, argb, alpha);
        g.setTransform(saved);
    }

    static void stroke(Graphics2D g, float width) {
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    /** Half of a ring: the far half (back) or the near half (front). */
    static void ring(Graphics2D g, float cx, float cy, float rx, float ry, float width, Color color, boolean far) {
        stroke(g, width);
        g.setColor(color);
        g.draw(new Arc2D.Float(cx - rx, cy - ry, rx * 2, ry * 2, far ? 0 : 180, 180, Arc2D.OPEN));
    }

    static void dot(Graphics2D g, float x, float y, float r, Color color) {
        g.setColor(color);
        g.fill(new Ellipse2D.Float(x - r, y - r, r * 2, r * 2));
    }

    static void spark(Graphics2D g, float x, float y, float r, Color color) {
        stroke(g, Math.max(.8f, r * .32f));
        g.setColor(color);
        g.draw(new Line2D.Float(x - r, y, x + r, y));
        g.draw(new Line2D.Float(x, y - r, x, y + r));
    }

    static void composite(Graphics2D g, float alpha) {
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.clamp(alpha, 0, 1)));
    }

    static void image(Graphics2D g, BufferedImage image, float x, float y, float w, float h, float alpha) {
        if (image == null) return;
        var hint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        var saved = g.getComposite();
        composite(g, alpha);
        var transform = new AffineTransform(w / image.getWidth(), 0, 0, h / image.getHeight(), x, y);
        g.drawImage(image, transform, null);
        g.setComposite(saved);
        if (hint != null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);
    }

    static void vignette(Frame f, float strength) {
        var g = f.g;
        float r = Math.max(f.w, f.h) * .78f;
        g.setPaint(new RadialGradientPaint(f.w / 2, f.h * .46f, r, new float[]{.55f, 1},
            new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, Math.round(255 * strength))}));
        g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
    }

    // ---------------------------------------------------------------- studio backdrop

    /** Obsidian studio: a spotlight from above, an accent haze, a turntable disc and drifting dust. */
    static void studio(Frame f, boolean cool) {
        var g = f.g;
        int top = cool ? mix(0xFF0E1118, f.accent, .07f) : mix(0xFF15131A, f.accent, .13f);
        int bottom = cool ? 0xFF07080B : 0xFF09080C;
        g.setPaint(new GradientPaint(0, 0, c(top, 1), 0, f.h, c(bottom, 1)));
        g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
        float cx = f.at.size > 0 ? f.cx() : f.w / 2;
        float floor = f.at.size > 0 ? f.feet() : f.h * .78f;
        float s = f.at.size > 0 ? f.s() : f.w * .22f;
        // Spotlight cone and accent haze.
        g.setPaint(new RadialGradientPaint(cx, -f.h * .08f, f.h * .95f, new float[]{0, .5f, 1},
            new Color[]{c(0xFFFFFFFF, .085f), c(0xFFFFFFFF, .025f), c(0xFFFFFFFF, 0)}));
        g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
        float breathe = f.motion ? .5f + .5f * (float) Math.sin(f.t * 1.4) : .5f;
        glow(g, cx, floor - s * .95f, s * 1.7f, f.accent, .10f + .05f * breathe);
        // Floor: perspective grid fading into the horizon.
        float horizon = floor - s * .55f;
        var clip = g.getClip();
        g.clip(new Rectangle2D.Float(0, horizon, f.w, f.h - horizon));
        stroke(g, .7f);
        for (int i = 1; i <= 9; i++) {
            float p = (float) Math.pow(i / 9f, 1.8);
            float y = horizon + (f.h - horizon) * p;
            g.setColor(c(cool ? 0xFF6FA8E8 : f.accent, .035f + .05f * p));
            g.draw(new Line2D.Float(0, y, f.w, y));
        }
        for (int i = -8; i <= 8; i++) {
            g.setColor(c(cool ? 0xFF6FA8E8 : f.accent, .045f));
            g.draw(new Line2D.Float(cx + i * s * .18f, horizon, cx + i * s * 1.25f, f.h));
        }
        g.setClip(clip);
        g.setPaint(new GradientPaint(0, horizon - 2, c(top, 1), 0, horizon + s * .35f, c(top, 0)));
        g.fill(new Rectangle2D.Float(0, horizon - 2, f.w, s * .35f + 2));
        if (f.at.size > 0) turntable(f, cool);
        // Dust drifting up through the light.
        if (f.motion) {
            for (int i = 0; i < 16; i++) {
                double life = (f.t * (.05 + hash(i) * .07) + hash(i + 40)) % 1;
                float x = (float) (cx + (hash(i + 7) - .5) * f.w * .9 + Math.sin(f.t * .6 + i) * 6);
                float y = (float) (floor + s * .2f - life * f.h * .85);
                dot(g, x, y, .6f + (float) hash(i + 3) * .9f, c(0xFFFFFFFF, (float) Math.sin(life * Math.PI) * .22f));
            }
        }
    }

    /** The disc the player stands on; its tick marks turn with the player. */
    static void turntable(Frame f, boolean cool) {
        var g = f.g;
        float cx = f.cx(), y = f.feet(), s = f.s();
        float rx = s * 1.02f, ry = s * .24f;
        g.setPaint(new RadialGradientPaint(cx, y, rx, new float[]{0, .7f, 1},
            new Color[]{c(0xFF000000, .55f), c(0xFF000000, .32f), c(0xFF000000, 0)}));
        var saved = g.getTransform();
        g.translate(cx, y);
        g.scale(1, ry / rx);
        g.fill(new Ellipse2D.Float(-rx, -rx, rx * 2, rx * 2));
        g.setTransform(saved);
        int rim = cool ? 0xFF6FA8E8 : f.accent;
        ring(g, cx, y, rx * .92f, ry * .92f, 1.1f, c(rim, .22f), true);
        ring(g, cx, y, rx * .92f, ry * .92f, 1.4f, c(rim, .55f), false);
        ring(g, cx, y, rx * .62f, ry * .62f, .8f, c(0xFFFFFFFF, .07f), true);
        ring(g, cx, y, rx * .62f, ry * .62f, .8f, c(0xFFFFFFFF, .10f), false);
        stroke(g, 1);
        for (int i = 0; i < 36; i++) {
            double a = Math.toRadians(i * 10 + f.yaw);
            float depth = (float) Math.sin(a);
            float x1 = cx + (float) Math.cos(a) * rx * .92f, y1 = y + depth * ry * .92f;
            float x2 = cx + (float) Math.cos(a) * rx * (i % 3 == 0 ? .82f : .87f), y2 = y + depth * ry * (i % 3 == 0 ? .82f : .87f);
            g.setColor(c(rim, .10f + .30f * Math.max(0, depth)));
            g.draw(new Line2D.Float(x1, y1, x2, y2));
        }
        // Contact shadow.
        ellipseGlow(g, cx, y, s * .42f, s * .09f, 0xFF000000, .65f);
    }

    // ---------------------------------------------------------------- avatar motifs

    static void avatarBack(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        float cx = f.cx(), s = f.s();
        boolean front = f.facing() > 0;
        if (spec.has("wingshalos")) return;
        if (BotPreview.is(spec)) { BotPreview.safe(f, spec, false); return; }
        if (spec.has("halo")) halo(f, spec, true);
        if (spec.has("arcane")) arcane(f);
        if (spec.has("jumpcircle")) {
            for (int i = 0; i < 3; i++) {
                double p = (f.cycle(1.5) + i / 3.0) % 1;
                float r = s * (.35f + (float) p * .9f);
                ring(g, cx, f.feet(), r, r * .24f, 1.6f, c(f.accent, (float) (1 - p) * .8f), true);
                ring(g, cx, f.feet(), r, r * .24f, 1.6f, c(f.accent, (float) (1 - p) * .8f), false);
            }
        }
        if (spec.has("landing", "shockwave")) shockwave(f, true);
        if (spec.has("orbit", "relic", "lantern")) orbiters(f, spec, false);
        if (spec.has("dragon")) dragon(f, false);
        if (spec.has("katana")) { if (front) katanas(f); }
        if (spec.has("scarf")) scarf(f, true);
        if (spec.has("tail")) tails(f);
        if (spec.has("trail", "contrail")) ribbon(f, false);
        if (spec.has("breadcrumb", "footstep")) footprints(f, spec.has("breadcrumb"));
        if (spec.has("killeffect", "lightning")) lightning(f, spec.has("neon"));
        if (spec.has("aura")) aura(f);
        if (spec.has("totem")) totemBurst(f, false);
        if (spec.has("cape") && !f.world) { if (front) cape(f); }
        if (spec.has("freelook", "cinematic")) cameraOrbit(f, false);
        if (spec.has("jellyfish")) jellyfish(f, false);
        if (generic(spec)) {
            ellipseGlow(g, cx, f.chest(), s * .9f, s * 1.2f, f.accent, .10f);
        }
    }

    static void avatarFront(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        boolean front = f.facing() > 0;
        if (spec.has("wingshalos")) return;
        if (BotPreview.is(spec)) { BotPreview.safe(f, spec, true); return; }
        if (spec.has("halo")) halo(f, spec, false);
        if (spec.has("crown")) crown(f);
        if (spec.has("horn")) horns(f);
        if (spec.has("landing", "shockwave")) shockwave(f, false);
        if (spec.has("orbit", "relic", "lantern")) orbiters(f, spec, true);
        if (spec.has("dragon")) dragon(f, true);
        if (spec.has("katana")) { if (!front) katanas(f); }
        if (spec.has("scarf")) scarf(f, false);
        if (spec.has("trail", "contrail")) ribbon(f, true);
        if (spec.has("jellyfish")) jellyfish(f, true);
        if (spec.has("totem")) totemBurst(f, true);
        if (spec.has("freelook", "cinematic")) cameraOrbit(f, true);
        if (spec.has("cape") && !f.world) { if (!front) cape(f); }
        if (hits(spec)) hitEffects(f, spec);
        if (spec.has("pharaoh") && !f.world) pharaoh(f);
        if (spec.has("chinahat") && !f.world) chinaHat(f);
        if (spec.has("character") && !f.world) f.label("Join a world to load your 3D character", f.w / 2, f.h - 22, 10, 0xFF8E8A98, false);
        if (spec.has("nameprotect")) {
            nameplate(f, "S••••••", f.head() - f.s() * .62f);
        }
        if (spec.has("skinprotect", "customskin")) {
            f.label(f.world ? "Showing your skin" : "Join a world to see your skin", f.w / 2, f.h - 22, 10, 0xFF8E8A98, false);
        }
        if (spec.has("capes") && f.world) f.label("Showing your cape", f.w / 2, f.h - 22, 10, 0xFF8E8A98, false);
        if (generic(spec)) {
            float p = (float) f.cycle(3.2);
            ring(g, f.cx(), f.feet(), f.s() * (.6f + p * .5f), f.s() * (.6f + p * .5f) * .24f, 1.2f, c(f.accent, (1 - p) * .5f), false);
        }
    }

    /** True when the module visibly does something on or around a player (not the camera, world or HUD). */
    public static boolean showsOnPlayer(PreviewScene.Spec spec) {
        if (spec.kind() == PreviewScene.Kind.ESP) return true;
        return spec.kind() == PreviewScene.Kind.AVATAR && !generic(spec) && !spec.has("freelook", "cinematic");
    }

    private static boolean generic(PreviewScene.Spec spec) {
        if (BotPreview.is(spec)) return false;
        return !spec.has("halo", "arcane", "jumpcircle", "landing", "shockwave", "orbit", "relic", "lantern", "dragon",
            "katana", "scarf", "tail", "trail", "breadcrumb", "footstep", "killeffect", "lightning", "aura", "totem",
            "cape", "freelook", "cinematic", "jellyfish", "crown", "horn", "pharaoh", "chinahat", "character",
            "nameprotect", "skinprotect", "customskin", "hiteffect", "hitparticle", "particles", "damagepopup",
            "swordslash", "critical", "hitselect", "wingshalos");
    }

    static void halo(Frame f, PreviewScene.Spec spec, boolean far) {
        var g = f.g;
        float cx = f.cx(), s = f.s();
        float bob = f.motion ? (float) Math.sin(f.t * 2.1) * s * .025f : 0;
        float cy = f.top() - s * .2f + bob, rx = s * .34f, ry = s * .085f;
        boolean prism = spec.has("prism"), crystal = spec.has("crystal");
        if (far) ellipseGlow(g, cx, cy, rx * 1.5f, ry * 3f, f.accent, .25f);
        if (prism) {
            stroke(g, s * .045f);
            for (int i = 0; i < 36; i++) {
                float a0 = i * 10f, sweep = 10.5f;
                boolean isFar = a0 < 180;
                if (isFar != far) continue;
                float hue = (float) ((i / 36.0 + f.t * .15) % 1);
                g.setColor(c(Color.HSBtoRGB(hue, .55f, 1f), .95f));
                g.draw(new Arc2D.Float(cx - rx, cy - ry, rx * 2, ry * 2, a0, sweep, Arc2D.OPEN));
            }
        } else {
            ring(g, cx, cy, rx, ry, s * .05f, c(mix(f.accent, 0xFFFFFFFF, .45f), far ? .75f : .95f), far);
            ring(g, cx, cy, rx, ry, s * .018f, c(0xFFFFFFFF, .9f), far);
        }
        if (crystal) {
            for (int i = 0; i < 8; i++) {
                double a = Math.toRadians(i * 45 + f.t * 40);
                float depth = (float) Math.sin(a);
                if ((depth < 0) != far) continue;
                float x = cx + (float) Math.cos(a) * rx, y = cy + depth * ry;
                float k = s * (.06f + .015f * depth);
                var shard = new GeneralPath();
                shard.moveTo(x, y - k * 2.2f); shard.lineTo(x + k * .7f, y); shard.lineTo(x, y + k * .9f); shard.lineTo(x - k * .7f, y); shard.closePath();
                g.setPaint(new GradientPaint(x, y - k * 2, c(0xFFFFFFFF, .95f), x, y + k, c(f.accent, .85f)));
                g.fill(shard);
            }
        }
        if (spec.has("target")) {
            ring(g, cx, cy, rx * 1.2f, ry * 1.2f, s * .03f, c(0xFFE05B5B, .9f), far);
        }
    }

    static void arcane(Frame f) {
        var g = f.g;
        float cx = f.cx(), y = f.feet(), s = f.s();
        float rx = s * .95f, ry = rx * .24f;
        double spin = f.motion ? f.t * 25 : 0;
        ellipseGlow(g, cx, y, rx * 1.1f, ry * 1.4f, f.accent, .28f);
        stroke(g, 1.3f);
        g.setColor(c(mix(f.accent, 0xFFFFFFFF, .3f), .85f));
        g.draw(new Ellipse2D.Float(cx - rx, y - ry, rx * 2, ry * 2));
        g.setColor(c(f.accent, .7f));
        g.draw(new Ellipse2D.Float(cx - rx * .8f, y - ry * .8f, rx * 1.6f, ry * 1.6f));
        // Runes between the two rings.
        stroke(g, 1);
        for (int i = 0; i < 24; i++) {
            double a = Math.toRadians(i * 15 + spin);
            float x = cx + (float) Math.cos(a) * rx * .9f, yy = y + (float) Math.sin(a) * ry * .9f;
            float k = s * .03f;
            g.setColor(c(0xFFFFFFFF, .55f + .35f * (float) Math.sin(a)));
            if (i % 3 == 0) g.draw(new Line2D.Float(x - k, yy, x + k, yy));
            else if (i % 3 == 1) g.draw(new Line2D.Float(x, yy - k * .5f, x, yy + k * .5f));
            else g.draw(new Ellipse2D.Float(x - k * .5f, yy - k * .25f, k, k * .5f));
        }
        // Hexagram.
        var star = new GeneralPath();
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(i * 60 - spin * 1.4);
            float x = cx + (float) Math.cos(a) * rx * .78f, yy = y + (float) Math.sin(a) * ry * .78f;
            double b = Math.toRadians(i * 60 + 120 - spin * 1.4);
            float x2 = cx + (float) Math.cos(b) * rx * .78f, y2 = y + (float) Math.sin(b) * ry * .78f;
            star.moveTo(x, yy); star.lineTo(x2, y2);
        }
        g.setColor(c(f.accent, .6f));
        g.draw(star);
    }

    static void shockwave(Frame f, boolean far) {
        var g = f.g;
        double p = f.cycle(1.5);
        if (p < .45) return;
        double q = (p - .45) / .55;
        float r = f.s() * (.3f + (float) q * 1.3f);
        ring(g, f.cx(), f.feet(), r, r * .24f, 2.2f * (float) (1 - q) + .6f, c(mix(f.accent, 0xFFFFFFFF, .3f), (float) (1 - q)), far);
        for (int i = 0; i < 14; i++) {
            double a = Math.toRadians(i * (360.0 / 14) + hash(i) * 12);
            float depth = (float) Math.sin(a);
            if ((depth < 0) != far) continue;
            float d = r * (.75f + .2f * (float) hash(i + 9));
            float x = f.cx() + (float) Math.cos(a) * d, y = f.feet() + depth * d * .24f - (float) (q * (1 - q)) * f.s() * .5f;
            dot(g, x, y, f.s() * .05f * (float) (1.2 - q), c(0xFFBDB6A6, (float) (1 - q) * .7f));
        }
    }

    static void orbiters(Frame f, PreviewScene.Spec spec, boolean front) {
        var g = f.g;
        float s = f.s();
        boolean lantern = spec.has("lantern"), relic = spec.has("relic");
        int n = lantern ? 3 : relic ? 4 : 9;
        float cy = lantern || relic ? f.head() : f.chest();
        float rx = s * (lantern ? .78f : relic ? .7f : .62f), ry = rx * .26f;
        double speed = lantern ? .5 : relic ? .8 : 1.6;
        for (int i = 0; i < n; i++) {
            double a = (f.motion ? f.t * speed : 0) + i * Math.PI * 2 / n;
            float depth = (float) Math.sin(a);
            if ((depth > 0) != front) continue;
            float x = f.cx() + (float) Math.cos(a) * rx;
            float y = cy + depth * ry + (lantern || relic ? (float) Math.sin(f.t * 1.7 + i) * s * .06f : 0);
            float k = 1 + depth * .18f;
            if (lantern) lantern(g, x, y, s * .13f * k, f.accent);
            else if (relic) {
                glow(g, x, y, s * .22f * k, f.accent, .35f);
                var gem = new GeneralPath();
                float r = s * .08f * k;
                gem.moveTo(x, y - r * 1.5f); gem.lineTo(x + r, y); gem.lineTo(x, y + r * 1.5f); gem.lineTo(x - r, y); gem.closePath();
                g.setPaint(new GradientPaint(x - r, y - r, c(0xFFFFFFFF, .95f), x + r, y + r, c(f.accent, .95f)));
                g.fill(gem);
            } else {
                glow(g, x, y, s * .14f * k, f.accent, .45f);
                dot(g, x, y, s * .028f * k, c(0xFFFFFFFF, .95f));
                // Short trail behind each orb.
                for (int j = 1; j <= 5; j++) {
                    double b = a - j * .09;
                    float tx = f.cx() + (float) Math.cos(b) * rx, ty = cy + (float) Math.sin(b) * ry;
                    dot(g, tx, ty, s * .02f * (1 - j / 6f), c(f.accent, .5f * (1 - j / 6f)));
                }
            }
        }
        if (spec.has("relicparticle") && front) {
            for (int i = 0; i < 14; i++) {
                double life = (f.t * .45 + hash(i)) % 1;
                float x = f.cx() + (float) (hash(i + 3) - .5) * s * 1.3f;
                float y = f.feet() - (float) life * s * 2.1f;
                spark(g, x, y, s * .03f, c(mix(f.accent, 0xFFFFD27A, .5f), (float) Math.sin(life * Math.PI)));
            }
        }
    }

    static void lantern(Graphics2D g, float x, float y, float size, int accent) {
        glow(g, x, y, size * 2.6f, 0xFF63E6FF, .40f);
        stroke(g, Math.max(.8f, size * .12f));
        g.setColor(c(0xFF2A2F38, 1));
        g.draw(new Line2D.Float(x, y - size * 1.1f, x, y - size * .7f));
        g.fill(new RoundRectangle2D.Float(x - size * .55f, y - size * .7f, size * 1.1f, size * .25f, size * .2f, size * .2f));
        g.fill(new RoundRectangle2D.Float(x - size * .55f, y + size * .55f, size * 1.1f, size * .25f, size * .2f, size * .2f));
        g.setPaint(new RadialGradientPaint(x, y, size * .7f, new float[]{0, 1}, new Color[]{c(0xFFE9FFFF, 1), c(0xFF4FD8F0, .85f)}));
        g.fill(new RoundRectangle2D.Float(x - size * .42f, y - size * .45f, size * .84f, size * 1f, size * .25f, size * .25f));
    }

    static void dragon(Frame f, boolean front) {
        var g = f.g;
        float s = f.s();
        int n = 22;
        double base = f.motion ? f.t * .9 : 0;
        for (int i = n - 1; i >= 0; i--) {
            double a = base - i * .16;
            float depth = (float) Math.sin(a);
            if ((depth > 0) != front) continue;
            float x = f.cx() + (float) Math.cos(a) * s * .78f;
            float y = f.chest() + depth * s * .2f + (float) Math.sin(a * 2 + f.t * 2) * s * .18f - (float) Math.cos(a * .5) * s * .1f;
            float r = s * (i == 0 ? .12f : .085f * (1 - i / (float) (n + 4))) * (1 + depth * .15f);
            int body = mix(f.accent, 0xFF6BE3D0, i / (float) n);
            if (i == 0) {
                glow(g, x, y, r * 3, f.accent, .4f);
                g.setPaint(new GradientPaint(x - r, y - r, c(0xFFFFFFFF, 1), x + r, y + r, c(body, 1)));
                g.fill(new Ellipse2D.Float(x - r * 1.2f, y - r, r * 2.4f, r * 2));
                dot(g, x + r * .45f * (float) Math.signum(-Math.sin(a)), y - r * .2f, r * .22f, c(0xFFFFE27A, 1));
                // Horns.
                stroke(g, r * .25f);
                g.setColor(c(0xFFFFFFFF, .9f));
                g.draw(new Line2D.Float(x - r * .4f, y - r * .7f, x - r * .9f, y - r * 1.6f));
                g.draw(new Line2D.Float(x + r * .4f, y - r * .7f, x + r * .9f, y - r * 1.6f));
            } else {
                g.setColor(c(body, .55f + .4f * (1 - i / (float) n)));
                g.fill(new Ellipse2D.Float(x - r, y - r, r * 2, r * 2));
                if (i % 3 == 0) dot(g, x, y - r * .9f, r * .35f, c(0xFFFFFFFF, .7f));
            }
        }
    }

    static void katanas(Frame f) {
        var g = f.g;
        float s = f.s(), cx = f.cx();
        for (int side = -1; side <= 1; side += 2) {
            float x1 = cx - side * s * .42f, y1 = f.waist() + s * .05f;
            float x2 = cx + side * s * .55f, y2 = f.top() - s * .12f;
            double angle = Math.atan2(y2 - y1, x2 - x1);
            float len = (float) Math.hypot(x2 - x1, y2 - y1);
            var saved = g.getTransform();
            g.translate(x1, y1);
            g.rotate(angle);
            // Handle, guard, blade.
            g.setColor(c(0xFF1C1A22, 1));
            g.fill(new RoundRectangle2D.Float(0, -s * .03f, len * .28f, s * .06f, s * .03f, s * .03f));
            stroke(g, s * .012f);
            g.setColor(c(f.accent, .9f));
            for (int i = 1; i < 6; i++) g.draw(new Line2D.Float(len * .045f * i, -s * .03f, len * .045f * i + s * .02f, s * .03f));
            g.setColor(c(0xFFC9A24A, 1));
            g.fill(new Ellipse2D.Float(len * .27f, -s * .065f, s * .05f, s * .13f));
            var blade = new GeneralPath();
            blade.moveTo(len * .3f, -s * .028f); blade.lineTo(len * .98f, -s * .012f); blade.lineTo(len, s * .02f); blade.lineTo(len * .3f, s * .028f); blade.closePath();
            g.setPaint(new GradientPaint(0, -s * .03f, c(0xFFF4F6FA, 1), 0, s * .03f, c(0xFF8D96A6, 1)));
            g.fill(blade);
            g.setTransform(saved);
        }
    }

    static void scarf(Frame f, boolean far) {
        var g = f.g;
        float s = f.s(), cx = f.cx();
        float neck = f.head() + s * .24f;
        if (far) {
            var path = new GeneralPath();
            int n = 16;
            float[] xs = new float[n], ys = new float[n];
            for (int i = 0; i < n; i++) {
                float p = i / (float) (n - 1);
                xs[i] = cx + s * .12f + p * s * 1.15f;
                ys[i] = neck + p * s * .35f + (float) Math.sin(f.t * 4 - p * 5) * s * .12f * p;
            }
            float width = s * .11f;
            path.moveTo(xs[0], ys[0] - width);
            for (int i = 1; i < n; i++) path.lineTo(xs[i], ys[i] - width * (1 - i / (float) n * .4f));
            for (int i = n - 1; i >= 0; i--) path.lineTo(xs[i], ys[i] + width * (1 - i / (float) n * .4f));
            path.closePath();
            g.setPaint(new GradientPaint(cx, neck, c(mix(f.accent, 0xFFD94848, .5f), 1), cx + s * 1.2f, neck, c(f.accent, .75f)));
            g.fill(path);
        } else if (f.facing() > .2f) {
            g.setPaint(new GradientPaint(cx - s * .28f, neck, c(mix(f.accent, 0xFFD94848, .5f), 1), cx + s * .28f, neck, c(f.accent, 1)));
            g.fill(new RoundRectangle2D.Float(cx - s * .27f, neck - s * .05f, s * .54f, s * .1f, s * .05f, s * .05f));
        }
    }

    static void tails(Frame f) {
        var g = f.g;
        float s = f.s(), cx = f.cx(), y = f.waist() + s * .08f;
        for (int i = 0; i < 3; i++) {
            double sway = Math.sin(f.t * 1.6 + i * 1.1) * .25;
            double angle = Math.toRadians(-90 + (i - 1) * 32) + sway;
            float len = s * (1.05f + .1f * (i % 2));
            float tx = cx + (float) Math.cos(angle) * len, ty = y + (float) Math.sin(angle) * len * .85f;
            var tail = new GeneralPath();
            float nx = (float) -Math.sin(angle) * s * .2f, ny = (float) Math.cos(angle) * s * .2f;
            tail.moveTo(cx, y);
            tail.quadTo((cx + tx) / 2 + nx * 1.6f, (y + ty) / 2 + ny * 1.6f, tx, ty);
            tail.quadTo((cx + tx) / 2 - nx * .4f, (y + ty) / 2 - ny * .4f, cx, y);
            g.setPaint(new GradientPaint(cx, y, c(f.accent, .95f), tx, ty, c(0xFFFFFFFF, .95f)));
            g.fill(tail);
        }
        glow(g, cx, y - s * .4f, s * .9f, f.accent, .12f);
    }

    static void ribbon(Frame f, boolean front) {
        var g = f.g;
        float s = f.s();
        int n = 40;
        double base = f.motion ? f.t * 1.2 : 0;
        Point2D.Float prev = null;
        for (int i = 0; i < n; i++) {
            double a = base - i * .09;
            float depth = (float) Math.sin(a);
            float x = f.cx() + (float) Math.cos(a) * s * .75f;
            float y = f.waist() + depth * s * .18f + (float) Math.sin(a * 3) * s * .05f;
            var point = new Point2D.Float(x, y);
            if (prev != null && (depth > 0) == front) {
                float fade = 1 - i / (float) n;
                stroke(g, s * .07f * fade + .5f);
                g.setColor(c(mix(f.accent, 0xFFFFFFFF, .25f * fade), fade * .9f));
                g.draw(new Line2D.Float(prev, point));
            }
            prev = point;
        }
    }

    static void footprints(Frame f, boolean crumbs) {
        var g = f.g;
        float s = f.s();
        for (int i = 0; i < 9; i++) {
            double p = ((f.motion ? f.t * .35 : 0) + i / 9.0) % 1;
            double a = Math.toRadians(200 - p * 140);
            float x = f.cx() + (float) Math.cos(a) * s * 1.05f + (i % 2 == 0 ? -1 : 1) * s * .05f;
            float y = f.feet() + (float) Math.sin(a) * s * .24f;
            float alpha = (float) Math.sin(p * Math.PI) * .8f;
            if (crumbs) {
                g.setColor(c(f.accent, alpha));
                g.fill(new Rectangle2D.Float(x - s * .035f, y - s * .02f, s * .07f, s * .04f));
            } else {
                g.setColor(c(0xFFE8E2D6, alpha * .6f));
                g.fill(new Ellipse2D.Float(x - s * .04f, y - s * .025f, s * .08f, s * .05f));
            }
        }
    }

    static void lightning(Frame f, boolean neon) {
        var g = f.g;
        double p = f.cycle(2.4);
        if (p > .35) return;
        int seed = f.cycleIndex(2.4) * 17;
        float alpha = (float) (1 - p / .35);
        float x = f.cx() + f.s() * .55f, y = 0;
        var bolt = new GeneralPath();
        bolt.moveTo(x, y);
        float target = f.feet();
        int steps = 9;
        for (int i = 1; i <= steps; i++) {
            y = target * i / steps;
            x += (float) (hash(seed + i) - .5) * f.s() * .45f;
            if (i == steps) x = f.cx() + f.s() * .25f;
            bolt.lineTo(x, y);
        }
        int color = neon ? f.accent : 0xFFCDE6FF;
        stroke(g, f.s() * .12f);
        g.setColor(c(color, alpha * .25f));
        g.draw(bolt);
        stroke(g, f.s() * .045f);
        g.setColor(c(color, alpha * .8f));
        g.draw(bolt);
        stroke(g, f.s() * .015f);
        g.setColor(c(0xFFFFFFFF, alpha));
        g.draw(bolt);
        g.setColor(c(color, alpha * .12f));
        g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
        glow(g, f.cx() + f.s() * .25f, f.feet(), f.s() * .8f, color, alpha * .6f);
    }

    static void aura(Frame f) {
        var g = f.g;
        float s = f.s();
        ellipseGlow(g, f.cx(), f.chest(), s * .7f, s * 1.15f, f.accent, .32f);
        for (int i = 0; i < 18; i++) {
            double life = ((f.motion ? f.t * (.5 + hash(i) * .4) : 0) + hash(i + 11)) % 1;
            float x = f.cx() + (float) (hash(i + 5) - .5) * s * .9f + (float) Math.sin(f.t * 3 + i) * s * .04f;
            float y = f.feet() - (float) life * s * 2f;
            float r = s * .09f * (float) (1 - life);
            var flame = new GeneralPath();
            flame.moveTo(x, y - r * 2.2f);
            flame.quadTo(x + r, y - r * .2f, x, y + r);
            flame.quadTo(x - r, y - r * .2f, x, y - r * 2.2f);
            g.setColor(c(mix(f.accent, 0xFFFFFFFF, (float) life * .5f), (float) Math.sin(life * Math.PI) * .7f));
            g.fill(flame);
        }
    }

    static void totemBurst(Frame f, boolean front) {
        var g = f.g;
        double p = f.cycle(2.2);
        float s = f.s();
        if (!front) {
            // The spirit: a translucent figure rising out of the player.
            if (p < .7) {
                float q = (float) (p / .7);
                float y = f.chest() - q * s * .9f;
                float a = (float) Math.sin(q * Math.PI) * .45f;
                glow(g, f.cx(), y, s * .8f, 0xFFF5E27A, a * .6f);
                g.setColor(c(0xFFFFF4C2, a));
                g.fill(new RoundRectangle2D.Float(f.cx() - s * .22f, y - s * .3f, s * .44f, s * .8f, s * .2f, s * .2f));
                g.fill(new RoundRectangle2D.Float(f.cx() - s * .2f, y - s * .72f, s * .4f, s * .4f, s * .08f, s * .08f));
            }
            return;
        }
        if (p > .8) return;
        float q = (float) (p / .8);
        for (int i = 0; i < 26; i++) {
            double a = hash(i) * Math.PI * 2;
            float d = s * (.2f + q * (.8f + (float) hash(i + 30) * .6f));
            float x = f.cx() + (float) Math.cos(a) * d;
            float y = f.chest() + (float) Math.sin(a) * d * .7f + q * q * s * .6f;
            int color = i % 3 == 0 ? 0xFFF5D34A : i % 3 == 1 ? 0xFF7BE07B : 0xFFFFF7D0;
            g.setColor(c(color, (1 - q) * .95f));
            float r = s * .035f * (1 - q * .5f);
            g.fill(new Rectangle2D.Float(x - r, y - r, r * 2, r * 2));
        }
        var totem = PreviewTextures.item("totem_of_undying");
        if (totem != null && q < .6f) {
            float k = (float) Math.sin(q / .6f * Math.PI);
            float size = s * .55f * k;
            image(g, totem, f.cx() - size / 2, f.chest() - size / 2 - q * s * .5f, size, size, k);
        }
    }

    static void cape(Frame f) {
        var g = f.g;
        float s = f.s(), cx = f.cx();
        float sway = (float) Math.sin(f.t * 1.5) * s * .05f;
        var cape = new GeneralPath();
        cape.moveTo(cx - s * .26f, f.head() + s * .26f);
        cape.lineTo(cx + s * .26f, f.head() + s * .26f);
        cape.lineTo(cx + s * .3f + sway, f.feet() - s * .1f);
        cape.lineTo(cx - s * .3f + sway, f.feet() - s * .1f);
        cape.closePath();
        g.setPaint(new GradientPaint(cx, f.head(), c(f.accent, 1), cx, f.feet(), c(mix(f.accent, 0xFF000000, .5f), 1)));
        g.fill(cape);
        g.setColor(c(0xFFFFFFFF, .25f));
        stroke(g, 1);
        g.draw(cape);
    }

    static void cameraOrbit(Frame f, boolean front) {
        var g = f.g;
        float s = f.s();
        float rx = s * 1.05f, ry = s * .3f, cy = f.head();
        if (!front) {
            stroke(g, 1);
            g.setColor(c(f.accent, .25f));
            g.setStroke(new BasicStroke(1, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{3, 4}, (float) (f.t * 6)));
            g.draw(new Ellipse2D.Float(f.cx() - rx, cy - ry, rx * 2, ry * 2));
        }
        double a = f.motion ? f.t * .9 : 1;
        float depth = (float) Math.sin(a);
        if ((depth > 0) != front) return;
        float x = f.cx() + (float) Math.cos(a) * rx, y = cy + depth * ry;
        float k = s * .12f * (1 + depth * .2f);
        glow(g, x, y, k * 2.5f, f.accent, .35f);
        g.setColor(c(0xFF1A1820, 1));
        g.fill(new RoundRectangle2D.Float(x - k, y - k * .65f, k * 2, k * 1.3f, k * .4f, k * .4f));
        g.setColor(c(f.accent, 1));
        g.fill(new Ellipse2D.Float(x - k * .45f, y - k * .45f, k * .9f, k * .9f));
        dot(g, x, y, k * .2f, c(0xFFFFFFFF, .9f));
    }

    static void jellyfish(Frame f, boolean front) {
        if (!front) return;
        var g = f.g;
        float s = f.s();
        float x = f.cx() + s * .82f, y = f.head() - s * .05f + (float) Math.sin(f.t * 1.4) * s * .1f;
        float pulse = 1 + (float) Math.sin(f.t * 3) * .08f;
        float r = s * .22f * pulse;
        glow(g, x, y, r * 2.6f, f.accent, .35f);
        stroke(g, s * .02f);
        for (int i = 0; i < 5; i++) {
            float tx = x - r * .7f + i * r * .35f;
            var tentacle = new GeneralPath();
            tentacle.moveTo(tx, y);
            for (int j = 1; j <= 8; j++) {
                float yy = y + j * s * .06f;
                tentacle.lineTo(tx + (float) Math.sin(f.t * 3 + j * .8 + i) * s * .04f, yy);
            }
            g.setColor(c(mix(f.accent, 0xFFFFFFFF, .4f), .6f));
            g.draw(tentacle);
        }
        g.setPaint(new RadialGradientPaint(x, y - r * .3f, r * 1.2f, new float[]{0, 1},
            new Color[]{c(0xFFFFFFFF, .85f), c(f.accent, .55f)}));
        g.fill(new Arc2D.Float(x - r, y - r, r * 2, r * 2, 0, 180, Arc2D.CHORD));
        dot(g, x - r * .3f, y - r * .35f, r * .12f, c(0xFF1A1820, .8f));
        dot(g, x + r * .3f, y - r * .35f, r * .12f, c(0xFF1A1820, .8f));
    }

    static void crown(Frame f) {
        var g = f.g;
        float s = f.s(), cx = f.cx();
        float base = f.top() + s * .06f, w = s * .27f, h = s * .2f;
        var crown = new GeneralPath();
        crown.moveTo(cx - w, base);
        crown.lineTo(cx - w, base - h * .55f);
        crown.lineTo(cx - w * .5f, base - h * .25f);
        crown.lineTo(cx, base - h);
        crown.lineTo(cx + w * .5f, base - h * .25f);
        crown.lineTo(cx + w, base - h * .55f);
        crown.lineTo(cx + w, base);
        crown.closePath();
        glow(g, cx, base - h * .5f, s * .45f, 0xFFF5C84A, .3f);
        g.setPaint(new GradientPaint(cx, base - h, c(0xFFFFF1A8, 1), cx, base, c(0xFFC8901F, 1)));
        g.fill(crown);
        stroke(g, .8f);
        g.setColor(c(0xFF7A5512, .8f));
        g.draw(crown);
        dot(g, cx, base - h * .25f, s * .03f, c(f.accent, 1));
        dot(g, cx - w * .62f, base - h * .18f, s * .022f, c(0xFF5BC8F5, 1));
        dot(g, cx + w * .62f, base - h * .18f, s * .022f, c(0xFF5BC8F5, 1));
        float sparkle = (float) Math.max(0, Math.sin(f.t * 2.5));
        spark(g, cx + w * .5f, base - h * .8f, s * .05f * sparkle, c(0xFFFFFFFF, sparkle));
    }

    static void horns(Frame f) {
        var g = f.g;
        float s = f.s(), cx = f.cx(), y = f.top() + s * .1f;
        for (int side = -1; side <= 1; side += 2) {
            float x = cx + side * s * .2f;
            var horn = new GeneralPath();
            horn.moveTo(x - side * s * .06f, y);
            horn.curveTo(x + side * s * .2f, y - s * .05f, x + side * s * .32f, y - s * .25f, x + side * s * .2f, y - s * .42f);
            horn.curveTo(x + side * s * .2f, y - s * .25f, x + side * s * .08f, y - s * .12f, x + side * s * .05f, y + s * .02f);
            horn.closePath();
            g.setPaint(new GradientPaint(x, y, c(0xFF5A1620, 1), x + side * s * .2f, y - s * .42f, c(0xFF120A0E, 1)));
            g.fill(horn);
            stroke(g, .7f);
            g.setColor(c(0xFFE0505E, .5f));
            g.draw(horn);
        }
        glow(g, cx, y - s * .15f, s * .5f, 0xFFE0505E, .12f);
    }

    static void pharaoh(Frame f) {
        var g = f.g;
        float s = f.s(), cx = f.cx();
        float top = f.top() - s * .03f;
        var cloth = new GeneralPath();
        cloth.moveTo(cx - s * .28f, top);
        cloth.lineTo(cx + s * .28f, top);
        cloth.lineTo(cx + s * .42f, f.head() + s * .42f);
        cloth.lineTo(cx + s * .26f, f.head() + s * .42f);
        cloth.lineTo(cx + s * .26f, top + s * .12f);
        cloth.lineTo(cx - s * .26f, top + s * .12f);
        cloth.lineTo(cx - s * .26f, f.head() + s * .42f);
        cloth.lineTo(cx - s * .42f, f.head() + s * .42f);
        cloth.closePath();
        var saved = g.getClip();
        g.setColor(c(0xFFE5B547, 1));
        g.fill(cloth);
        g.clip(cloth);
        for (int i = 0; i < 12; i++) {
            g.setColor(c(0xFF1F3F8F, 1));
            g.fill(new Rectangle2D.Float(cx - s * .5f, top + i * s * .07f, s, s * .032f));
        }
        g.setClip(saved);
        // Cobra on the brow.
        g.setColor(c(0xFFF5D26A, 1));
        g.fill(new RoundRectangle2D.Float(cx - s * .03f, top - s * .07f, s * .06f, s * .16f, s * .04f, s * .04f));
        dot(g, cx, top - s * .07f, s * .045f, c(0xFFF5D26A, 1));
    }

    static void chinaHat(Frame f) {
        var g = f.g;
        float s = f.s(), cx = f.cx();
        float rim = f.top() + s * .04f, apex = f.top() - s * .3f, r = s * .58f;
        glow(g, cx, rim, r, f.accent, .18f);
        var cone = new GeneralPath();
        cone.moveTo(cx, apex);
        cone.lineTo(cx + r, rim);
        cone.quadTo(cx, rim + r * .3f, cx - r, rim);
        cone.closePath();
        g.setPaint(new GradientPaint(cx, apex, c(mix(f.accent, 0xFFFFFFFF, .35f), .85f), cx, rim, c(f.accent, .55f)));
        g.fill(cone);
        stroke(g, 1);
        g.setColor(c(0xFFFFFFFF, .5f));
        g.draw(cone);
    }

    static void hitEffects(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        double p = f.cycle(1.3);
        float s = f.s();
        int seed = f.cycleIndex(1.3);
        if (spec.has("swordslash") && p < .35) {
            float q = (float) (p / .35);
            stroke(g, s * .09f * (1 - q) + .5f);
            for (int k = 0; k < 3; k++) {
                g.setColor(c(k == 0 ? 0xFFFFFFFF : f.accent, (1 - q) * (k == 0 ? .95f : .45f)));
                float r = s * (.75f + k * .08f);
                g.draw(new Arc2D.Float(f.cx() - r, f.chest() - r * .6f, r * 2, r * 1.2f, 160 - q * 140, 110, Arc2D.OPEN));
            }
        }
        if (p < .55) {
            float q = (float) (p / .55);
            boolean crit = spec.has("critical", "hitparticle", "particles", "hiteffect", "killeffect", "hitselect");
            for (int i = 0; i < 18; i++) {
                double a = hash(seed * 31 + i) * Math.PI * 2;
                float d = s * (.25f + q * (.55f + (float) hash(i + seed) * .5f));
                float x = f.cx() + (float) Math.cos(a) * d, y = f.chest() + (float) Math.sin(a) * d * .8f + q * q * s * .3f;
                if (crit) spark(g, x, y, s * .05f * (1 - q * .6f), c(i % 2 == 0 ? 0xFFFFFFFF : mix(f.accent, 0xFFFFE27A, .4f), 1 - q));
                else dot(g, x, y, s * .03f, c(f.accent, 1 - q));
            }
        }
        if (spec.has("damagepopup", "hiteffect", "particles", "hitparticle") && p < .9) {
            float q = (float) (p / .9);
            String value = String.format(java.util.Locale.ROOT, "-%.1f", 2 + hash(seed) * 6);
            f.label(value, f.cx() + s * .55f, f.head() - q * s * .6f, 13, (int) ((1 - q) * 255) << 24 | 0xFF5B5B, true);
        }
    }

    static void nameplate(Frame f, String name, float y) {
        var g = f.g;
        float w = Math.max(70, name.length() * 7.5f + 26);
        float x = f.cx() - w / 2;
        g.setColor(c(0xFF0C0B10, .78f));
        g.fill(new RoundRectangle2D.Float(x, y - 10, w, 20, 10, 10));
        stroke(g, 1);
        g.setColor(c(f.accent, .55f));
        g.draw(new RoundRectangle2D.Float(x, y - 10, w, 20, 10, 10));
        f.label(name, f.cx(), y - 6, 11, 0xFFF3F2F6, true);
    }

    // ---------------------------------------------------------------- ESP

    static void espBack(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        float s = f.s();
        if (spec.has("chams", "shaderesp", "glowesp", "glow")) {
            float pulse = .7f + .3f * (float) Math.sin(f.t * 2.4);
            ellipseGlow(g, f.cx(), f.chest() - s * .15f, s * .55f, s * 1.1f, f.accent, .55f * pulse);
            ellipseGlow(g, f.cx(), f.head(), s * .45f, s * .45f, f.accent, .35f * pulse);
        }
        if (spec.has("crystal")) crystal(f, f.cx() - s * 1.0f, f.chest() + s * .1f);
        if (spec.has("logout")) {
            ellipseGlow(g, f.cx(), f.chest(), s * .6f, s * 1.1f, 0xFF8E8A98, .2f);
        }
    }

    static void crystal(Frame f, float x, float y) {
        var g = f.g;
        float s = f.s() * .32f;
        float bob = (float) Math.sin(f.t * 2) * s * .3f;
        glow(g, x, y + bob, s * 2.2f, f.accent, .45f);
        var saved = g.getTransform();
        g.translate(x, y + bob);
        g.rotate(f.t * 1.2);
        stroke(g, 1.3f);
        g.setColor(c(mix(f.accent, 0xFFFFFFFF, .4f), .9f));
        g.draw(new Rectangle2D.Float(-s * .6f, -s * .6f, s * 1.2f, s * 1.2f));
        g.rotate(Math.PI / 4);
        g.setColor(c(f.accent, .7f));
        g.draw(new Rectangle2D.Float(-s * .42f, -s * .42f, s * .84f, s * .84f));
        g.setTransform(saved);
        dot(g, x, y + bob, s * .2f, c(0xFFFFFFFF, .9f));
    }

    /** Corners of the player's box, turned with the model and seen from a slightly raised camera. */
    static Point2D.Float[] box(Frame f, float halfWidth, float height) {
        var points = new Point2D.Float[8];
        double yaw = Math.toRadians(f.yaw), view = Math.toRadians(8);
        int i = 0;
        for (int y = 0; y <= 1; y++) for (int corner = 0; corner < 4; corner++) {
            float x = (corner == 0 || corner == 3) ? -halfWidth : halfWidth;
            float z = corner < 2 ? -halfWidth : halfWidth;
            double rx = x * Math.cos(yaw) - z * Math.sin(yaw);
            double depth = x * Math.sin(yaw) + z * Math.cos(yaw);
            float sx = f.cx() + (float) rx * f.s();
            float sy = f.feet() - (float) (y * height * Math.cos(view) - depth * Math.sin(view)) * f.s();
            points[i++] = new Point2D.Float(sx, sy);
        }
        return points;
    }

    static void wireBox(Frame f, Point2D.Float[] p, int color, float alpha, float width, boolean dashed) {
        var g = f.g;
        if (dashed) g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{4, 4}, (float) (f.t * 10)));
        else stroke(g, width);
        g.setColor(c(color, alpha));
        for (int i = 0; i < 4; i++) {
            g.draw(new Line2D.Float(p[i], p[(i + 1) % 4]));
            g.draw(new Line2D.Float(p[4 + i], p[4 + (i + 1) % 4]));
            g.draw(new Line2D.Float(p[i], p[4 + i]));
        }
    }

    static void fillBox(Frame f, Point2D.Float[] p, int color, float alpha) {
        var g = f.g;
        g.setColor(c(color, alpha));
        int[][] faces = {{0, 1, 5, 4}, {1, 2, 6, 5}, {2, 3, 7, 6}, {3, 0, 4, 7}, {4, 5, 6, 7}};
        for (int[] face : faces) {
            var path = new GeneralPath();
            path.moveTo(p[face[0]].x, p[face[0]].y);
            for (int k = 1; k < 4; k++) path.lineTo(p[face[k]].x, p[face[k]].y);
            path.closePath();
            g.fill(path);
        }
    }

    static void espFront(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        float s = f.s();
        String name = f.world ? "You" : "Steve";
        if (spec.has("2desp", "2d")) {
            float w = s * .52f, top = f.top() - s * .08f, bottom = f.feet() + s * .04f;
            float left = f.cx() - w, right = f.cx() + w, arm = w * .45f;
            stroke(g, 3);
            g.setColor(c(0xFF000000, .5f));
            corners(g, left, top, right, bottom, arm);
            stroke(g, 1.5f);
            g.setColor(c(f.accent, 1));
            corners(g, left, top, right, bottom, arm);
            float health = .55f + .45f * (float) (.5 + .5 * Math.sin(f.t * .8));
            g.setColor(c(0xFF000000, .55f));
            g.fill(new Rectangle2D.Float(left - 7, top, 3.5f, bottom - top));
            g.setPaint(new GradientPaint(0, bottom, c(0xFFE05B5B, 1), 0, top, c(0xFF5BE08A, 1)));
            g.fill(new Rectangle2D.Float(left - 7, bottom - (bottom - top) * health, 3.5f, (bottom - top) * health));
            f.label(name, f.cx(), top - 17, 12, 0xFFF3F2F6, true);
            f.label("6.4m", f.cx(), bottom + 5, 10, 0xFF8E8A98, false);
            return;
        }
        if (spec.has("hitbox")) {
            var inner = box(f, .3f, 1.8f);
            wireBox(f, inner, 0xFFFFFFFF, .35f, 1, false);
            float grow = .3f + .1f * (float) Math.sin(f.t * 2);
            var outer = box(f, .3f + grow, 1.8f + grow);
            fillBox(f, outer, f.accent, .05f);
            wireBox(f, outer, f.accent, .95f, 1.4f, true);
            f.label(String.format(java.util.Locale.ROOT, "+%.2f", grow), f.cx() + s * .9f, f.chest(), 10, 0xFF8E8A98, false);
            return;
        }
        if (spec.has("nametag")) {
            float y = f.top() - s * .3f;
            var gplate = f.g;
            float w = 132;
            gplate.setColor(c(0xFF0C0B10, .8f));
            gplate.fill(new RoundRectangle2D.Float(f.cx() - w / 2, y - 12, w, 24, 8, 8));
            stroke(gplate, 1);
            gplate.setColor(c(f.accent, .6f));
            gplate.draw(new RoundRectangle2D.Float(f.cx() - w / 2, y - 12, w, 24, 8, 8));
            f.labelLeft(name, f.cx() - w / 2 + 10, y - 6, 11, 0xFFF3F2F6, true);
            f.labelLeft("20", f.cx() + w / 2 - 50, y - 6, 11, 0xFF5BE08A, true);
            f.labelLeft("24ms", f.cx() + w / 2 - 32, y - 6, 10, 0xFF8E8A98, false);
            return;
        }
        if (spec.has("healthindicator")) {
            float y = f.top() - s * .22f, w = s * .9f;
            g.setColor(c(0xFF000000, .6f));
            g.fill(new RoundRectangle2D.Float(f.cx() - w / 2, y, w, 5, 5, 5));
            float health = (float) (.35 + .65 * (1 - f.cycle(1.3) * .3));
            g.setPaint(new GradientPaint(f.cx() - w / 2, y, c(0xFFE05B5B, 1), f.cx() + w / 2, y, c(0xFF5BE08A, 1)));
            g.fill(new RoundRectangle2D.Float(f.cx() - w / 2, y, w * health, 5, 5, 5));
            f.label(String.format(java.util.Locale.ROOT, "%.1f", health * 20), f.cx(), y - 15, 11, 0xFFF3F2F6, true);
            return;
        }
        if (spec.has("tracer")) {
            float ox = f.w / 2, oy = f.h - 4;
            g.setPaint(new GradientPaint(ox, oy, c(f.accent, .15f), f.cx(), f.chest(), c(f.accent, 1)));
            stroke(g, 1.5f);
            g.draw(new Line2D.Float(ox, oy, f.cx(), f.chest()));
            dot(g, f.cx(), f.chest(), 2.5f, c(f.accent, 1));
            for (int side = -1; side <= 1; side += 2) {
                float ex = side < 0 ? 10 : f.w - 10, ey = f.h * (side < 0 ? .3f : .45f);
                g.setPaint(new GradientPaint(ox, oy, c(0xFF6FA8E8, .1f), ex, ey, c(0xFF6FA8E8, .8f)));
                g.draw(new Line2D.Float(ox, oy, ex, ey));
                var arrow = new GeneralPath();
                arrow.moveTo(ex, ey - 5); arrow.lineTo(ex + side * 7, ey); arrow.lineTo(ex, ey + 5); arrow.closePath();
                g.setColor(c(0xFF6FA8E8, .9f));
                g.fill(arrow);
            }
            return;
        }
        if (spec.has("targetesp", "targethalo")) {
            double spin = f.t * 90;
            float rx = s * .62f, ry = rx * .26f;
            stroke(g, 2.2f);
            for (int i = 0; i < 3; i++) {
                g.setColor(c(i == 0 ? 0xFFFFFFFF : f.accent, .9f));
                g.draw(new Arc2D.Float(f.cx() - rx, f.waist() - ry, rx * 2, ry * 2, (float) spin + i * 120, 70, Arc2D.OPEN));
            }
            float bob = (float) Math.sin(f.t * 3) * s * .05f;
            float y = f.top() - s * .28f + bob;
            var marker = new GeneralPath();
            marker.moveTo(f.cx(), y + s * .12f); marker.lineTo(f.cx() + s * .08f, y); marker.lineTo(f.cx(), y - s * .05f); marker.lineTo(f.cx() - s * .08f, y); marker.closePath();
            glow(g, f.cx(), y, s * .25f, 0xFFE05B5B, .5f);
            g.setColor(c(0xFFE05B5B, 1));
            g.fill(marker);
            return;
        }
        if (spec.has("logout")) {
            var corners = box(f, .32f, 1.85f);
            wireBox(f, corners, 0xFF8E8A98, .8f, 1.2f, true);
            nameplate(f, "Steve · logged out 2m", f.top() - s * .3f);
            return;
        }
        if (spec.has("chams", "shaderesp", "glowesp")) return;
        // Generic box ESP (PlayerESP, Mob ESP, Heat Color, ...).
        int color = f.accent;
        String tag = null;
        if (spec.has("heatcolor")) {
            float d = (float) (.5 + .5 * Math.sin(f.t * .7));
            color = mix(mix(0xFFE05B5B, 0xFFF5C84A, Math.min(1, d * 2)), 0xFF5BE08A, Math.max(0, d * 2 - 1));
            tag = String.format(java.util.Locale.ROOT, "%.1fm", 3 + d * 30);
        }
        var corners = box(f, .34f, 1.9f);
        fillBox(f, corners, color, .06f);
        wireBox(f, corners, 0xFF000000, .35f, 3, false);
        wireBox(f, corners, color, .95f, 1.4f, false);
        if (tag != null) f.label(tag, f.cx(), f.top() - s * .38f, 11, color, true);
        else f.label(spec.has("mob") ? "Zombie" : name, f.cx(), f.top() - s * .38f, 11, 0xFFF3F2F6, true);
    }

    static void corners(Graphics2D g, float l, float t, float r, float b, float arm) {
        g.draw(new Line2D.Float(l, t, l + arm, t)); g.draw(new Line2D.Float(l, t, l, t + arm));
        g.draw(new Line2D.Float(r, t, r - arm, t)); g.draw(new Line2D.Float(r, t, r, t + arm));
        g.draw(new Line2D.Float(l, b, l + arm, b)); g.draw(new Line2D.Float(l, b, l, b - arm));
        g.draw(new Line2D.Float(r, b, r - arm, b)); g.draw(new Line2D.Float(r, b, r, b - arm));
    }

    // ---------------------------------------------------------------- isometric dioramas

    /** Isometric projection: +x runs down-right, +z down-left, +y up; e is one block's edge in stage units. */
    static final class Iso {
        final float ox, oy, e;
        static final float C = .8660254f, S = .5f;
        Iso(float ox, float oy, float e) { this.ox = ox; this.oy = oy; this.e = e; }
        Point2D.Float p(float x, float y, float z) { return new Point2D.Float(ox + (x - z) * e * C, oy + (x + z) * e * S - y * e); }
    }

    record Cube(int x, int y, int z, String top, String left, String right, float alpha, int tint) {}

    static void cube(Graphics2D g, Iso iso, float x, float y, float z, BufferedImage top, BufferedImage left,
                     BufferedImage right, float alpha) {
        var saved = g.getComposite();
        composite(g, alpha);
        var hint = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        float ec = iso.e * Iso.C, es = iso.e * Iso.S;
        // Left face: the z+1 side.
        var a = iso.p(x, y + 1, z + 1);
        face(g, left, a.x, a.y, ec, es, 0, iso.e, .70f);
        // Right face: the x+1 side.
        var b = iso.p(x + 1, y + 1, z + 1);
        face(g, right, b.x, b.y, ec, -es, 0, iso.e, .52f);
        var c = iso.p(x, y + 1, z);
        face(g, top, c.x, c.y, ec, es, -ec, es, 1);
        if (hint != null) g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, hint);
        g.setComposite(saved);
    }

    /** One textured face: origin, then where the texture's u and v axes go. */
    static void face(Graphics2D g, BufferedImage texture, float x, float y, float ux, float uy, float vx, float vy, float light) {
        var path = new GeneralPath();
        path.moveTo(x, y); path.lineTo(x + ux, y + uy); path.lineTo(x + ux + vx, y + uy + vy); path.lineTo(x + vx, y + vy); path.closePath();
        if (texture != null) {
            int n = texture.getWidth();
            var transform = new AffineTransform(ux / n, uy / n, vx / n, vy / n, x, y);
            g.drawImage(texture, transform, null);
        } else {
            g.setColor(new Color(0x55, 0x55, 0x5C));
            g.fill(path);
        }
        if (light < 1) {
            g.setColor(new Color(0, 0, 0, Math.round(255 * (1 - light))));
            g.fill(path);
        }
    }

    static void wire(Frame f, Iso iso, float x, float y, float z, float w, float h, float d, int color, float fill, float width) {
        var g = f.g;
        Point2D.Float[] p = {
            iso.p(x, y, z), iso.p(x + w, y, z), iso.p(x + w, y, z + d), iso.p(x, y, z + d),
            iso.p(x, y + h, z), iso.p(x + w, y + h, z), iso.p(x + w, y + h, z + d), iso.p(x, y + h, z + d)};
        if (fill > 0) {
            g.setColor(c(color, fill));
            int[][] faces = {{4, 5, 6, 7}, {3, 2, 6, 7}, {1, 2, 6, 5}};
            for (int[] face : faces) {
                var path = new GeneralPath();
                path.moveTo(p[face[0]].x, p[face[0]].y);
                for (int k = 1; k < 4; k++) path.lineTo(p[face[k]].x, p[face[k]].y);
                path.closePath();
                g.fill(path);
            }
        }
        stroke(g, width + 2);
        g.setColor(c(color, .18f));
        int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) g.draw(new Line2D.Float(p[e[0]], p[e[1]]));
        stroke(g, width);
        g.setColor(c(color, .95f));
        for (int[] e : edges) g.draw(new Line2D.Float(p[e[0]], p[e[1]]));
    }

    static BufferedImage tex(String name) {
        return switch (name) {
            case "grass_top" -> PreviewTextures.tinted("grass", PreviewTextures.block("grass_block_top"), 0x7CBD6B);
            case "leaves" -> PreviewTextures.tinted("leaves", PreviewTextures.block("oak_leaves"), 0x59AE30);
            case "water" -> PreviewTextures.tinted("water", PreviewTextures.block("water_still"), 0x3F76E4);
            default -> PreviewTextures.block(name);
        };
    }

    static void place(Graphics2D g, Iso iso, List<Cube> cubes) {
        cubes.sort((a, b) -> a.y != b.y ? Integer.compare(a.y, b.y) : Integer.compare(a.x + a.z, b.x + b.z));
        for (Cube cube : cubes) cube(g, iso, cube.x, cube.y, cube.z, tex(cube.top), tex(cube.left), tex(cube.right), cube.alpha);
    }

    static void ground(List<Cube> cubes, int n) {
        for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
            cubes.add(new Cube(x, -1, z, "dirt", "dirt", "dirt", 1, 0));
            cubes.add(new Cube(x, 0, z, "grass_top", "grass_block_side", "grass_block_side", 1, 0));
        }
    }

    static void diorama(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        int n = spec.has("chunk") ? 6 : 5;
        float e = Math.min(f.w * .80f / (2 * n * Iso.C), f.h * .5f / (n + 2.5f));
        float bob = f.motion ? (float) Math.sin(f.t * 1.1) * e * .08f : 0;
        var iso = new Iso(f.w / 2, f.h * .5f - n * e * Iso.S + e * 1.0f + bob, e);
        ellipseGlow(g, f.w / 2, iso.p(n / 2f, -1, n / 2f).y + e * .9f, n * e * .95f, n * e * .32f, 0xFF000000, .7f);
        ellipseGlow(g, f.w / 2, iso.p(n / 2f, 1, n / 2f).y, n * e * .9f, n * e * .6f, f.accent, .10f);
        var cubes = new ArrayList<Cube>();
        boolean xray = spec.has("xray", "ore", "netherite");
        if (xray) {
            for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) for (int y = -2; y <= 0; y++) {
                boolean ore = (x == 1 && y == -1 && z == 3) || (x == 3 && y == -2 && z == 1) || (x == 0 && y == 0 && z == 1) || (x == 4 && y == -1 && z == 4);
                if (ore) continue;
                String stone = y < -1 ? "deepslate" : "stone";
                cubes.add(new Cube(x, y, z, stone, stone, stone, spec.has("xray") ? .16f : .55f, 0));
            }
            place(g, iso, cubes);
            cubes.clear();
            cubes.add(new Cube(1, -1, 3, "diamond_ore", "diamond_ore", "diamond_ore", 1, 0));
            cubes.add(new Cube(3, -2, 1, "ancient_debris_top", "ancient_debris_side", "ancient_debris_side", 1, 0));
            cubes.add(new Cube(0, 0, 1, "iron_ore", "iron_ore", "iron_ore", 1, 0));
            cubes.add(new Cube(4, -1, 4, "gold_ore", "gold_ore", "gold_ore", 1, 0));
            place(g, iso, cubes);
            float pulse = .5f + .5f * (float) Math.sin(f.t * 2.5);
            wire(f, iso, 1, -1, 3, 1, 1, 1, 0xFF5BE0E0, .10f * pulse, 1.3f);
            wire(f, iso, 3, -2, 1, 1, 1, 1, 0xFFB06A4A, .10f * pulse, 1.3f);
            wire(f, iso, 0, 0, 1, 1, 1, 1, 0xFFD8AF93, .08f * pulse, 1.1f);
            wire(f, iso, 4, -1, 4, 1, 1, 1, 0xFFF5C84A, .08f * pulse, 1.1f);
            var tag = iso.p(1.5f, 0.2f, 3.5f);
            f.label("Diamond ×3", tag.x, tag.y - e * .3f, 10, 0xFF5BE0E0, true);
            return;
        }
        ground(cubes, n);
        int c = n / 2;
        boolean storage = spec.has("storage", "loot", "blockentity");
        if (storage) {
            cubes.add(new Cube(1, 1, 1, "barrel_top", "barrel_side", "barrel_side", 1, 0));
            cubes.add(new Cube(3, 1, 1, "purple_shulker_box", "purple_shulker_box", "purple_shulker_box", 1, 0));
            cubes.add(new Cube(1, 1, 3, "furnace_top", "furnace_front", "furnace_side", 1, 0));
            cubes.add(new Cube(3, 1, 3, "hopper_top", "hopper_outside", "hopper_outside", 1, 0));
        } else if (spec.has("hole")) {
            cubes.removeIf(cube -> cube.x == c && cube.z == c && cube.y == 0);
            cubes.add(new Cube(c, 0, c, "obsidian", "obsidian", "obsidian", 1, 0));
            int[][] ring = {{c - 1, c}, {c + 1, c}, {c, c - 1}, {c, c + 1}};
            for (int[] r : ring) cubes.add(new Cube(r[0], 1, r[1], r[0] == c + 1 ? "bedrock" : "obsidian", r[0] == c + 1 ? "bedrock" : "obsidian", r[0] == c + 1 ? "bedrock" : "obsidian", 1, 0));
        } else if (spec.has("spawner")) {
            cubes.add(new Cube(c, 1, c, "spawner", "spawner", "spawner", 1, 0));
            cubes.add(new Cube(c - 2, 1, c + 1, "mossy_cobblestone", "mossy_cobblestone", "mossy_cobblestone", 1, 0));
            cubes.add(new Cube(c + 1, 1, c - 2, "cobblestone", "cobblestone", "cobblestone", 1, 0));
        } else if (spec.has("explosion")) {
            cubes.add(new Cube(c, 1, c, "tnt_top", "tnt_side", "tnt_side", 1, 0));
        } else if (spec.has("water", "reflection")) {
            for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) {
                int fx = x, fz = z;
                cubes.removeIf(cube -> cube.x == fx && cube.z == fz && cube.y == 0);
                cubes.add(new Cube(x, 0, z, "water", "water", "water", .85f, 0));
            }
        } else if (spec.has("light")) {
            cubes.add(new Cube(0, 1, 0, "glowstone", "glowstone", "glowstone", 1, 0));
            cubes.add(new Cube(4, 1, 4, "cobblestone", "cobblestone", "cobblestone", 1, 0));
        } else if (!spec.has("item", "pearl", "waypoint", "chunk")) {
            cubes.add(new Cube(c, 1, c, "stone", "stone", "stone", 1, 0));
            cubes.add(new Cube(c - 1, 1, c + 1, "oak_planks", "oak_planks", "oak_planks", 1, 0));
            cubes.add(new Cube(c + 1, 1, c - 1, "cobblestone", "cobblestone", "cobblestone", 1, 0));
        }
        place(g, iso, cubes);
        float pulse = .5f + .5f * (float) Math.sin(f.t * 2.6);

        if (storage) {
            wire(f, iso, 1, 1, 1, 1, 1, 1, 0xFFE0A35B, .10f + .08f * pulse, 1.3f);
            wire(f, iso, 3, 1, 1, 1, 1, 1, 0xFFB57BE0, .10f + .08f * pulse, 1.3f);
            wire(f, iso, 1, 1, 3, 1, 1, 1, 0xFFB8B8C0, .10f + .08f * pulse, 1.3f);
            wire(f, iso, 3, 1, 3, 1, 1, 1, 0xFF8E9AA8, .10f + .08f * pulse, 1.3f);
            var tag = iso.p(2.5f, 2.6f, 2.5f);
            f.label("4 containers", tag.x, tag.y, 10, 0xFFF3F2F6, true);
        } else if (spec.has("hole")) {
            wire(f, iso, c, 1, c, 1, .06f + .94f * (spec.has("esp") ? pulse * .2f + .8f : 1), 1, 0xFF5BE08A, .22f, 1.4f);
            var tag = iso.p(c + .5f, 2.2f, c + .5f);
            f.label("Safe hole", tag.x, tag.y, 10, 0xFF5BE08A, true);
        } else if (spec.has("spawner")) {
            wire(f, iso, c, 1, c, 1, 1, 1, 0xFFE0705B, .12f + .1f * pulse, 1.4f);
            for (int i = 0; i < 8; i++) {
                double life = (f.t * .8 + hash(i)) % 1;
                var p = iso.p(c + (float) hash(i + 3), 1.2f + (float) life * 1.2f, c + (float) hash(i + 9));
                dot(g, p.x, p.y, e * .05f, c(0xFFFFB34A, (float) Math.sin(life * Math.PI) * .9f));
            }
            var tag = iso.p(c + .5f, 2.5f, c + .5f);
            f.label("Spawner · 18m", tag.x, tag.y, 10, 0xFFE0705B, true);
        } else if (spec.has("explosion")) {
            double p = f.cycle(2.2);
            var center = iso.p(c + .5f, 1.5f, c + .5f);
            float r = e * (1.6f + 1.4f * (float) p);
            g.setPaint(new RadialGradientPaint(center.x, center.y, r, new float[]{0, .8f, 1},
                new Color[]{c(0xFFFF7A3A, .05f), c(0xFFFF7A3A, .14f * (float) (1 - p)), c(0xFFFFFFFF, .5f * (float) (1 - p))}));
            g.fill(new Ellipse2D.Float(center.x - r, center.y - r, r * 2, r * 2));
            stroke(g, 1);
            g.setColor(c(0xFFFF7A3A, .7f));
            g.draw(new Ellipse2D.Float(center.x - e * 3, center.y - e * 3 * .5f, e * 6, e * 3));
            f.label(spec.has("noexplosion") ? "Explosion particles hidden" : "Blast radius 4", center.x, center.y - e * 3.4f, 10, 0xFFFF9A6A, true);
        } else if (spec.has("water", "reflection")) {
            for (int i = 0; i < 3; i++) {
                double p = (f.t * .5 + i / 3.0) % 1;
                var center = iso.p(2.5f, 1, 2.5f);
                float r = e * (.2f + (float) p * 1.4f);
                stroke(g, 1.1f);
                g.setColor(c(0xFFFFFFFF, (float) (1 - p) * .55f));
                g.draw(new Ellipse2D.Float(center.x - r, center.y - r * .5f, r * 2, r));
            }
            for (int i = 0; i < 10; i++) {
                var p = iso.p(1 + (float) hash(i) * 3, 1, 1 + (float) hash(i + 20) * 3);
                float twinkle = (float) Math.max(0, Math.sin(f.t * 3 + i * 1.7));
                spark(g, p.x, p.y, e * .07f * twinkle, c(0xFFFFFFFF, twinkle * .8f));
            }
        } else if (spec.has("light")) {
            for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
                int level = Math.max(0, 15 - (x + z) * 2);
                if (x == 4 && z == 4) continue;
                int color = mix(0xFFE05B5B, 0xFFF5D34A, level / 15f);
                var a = iso.p(x, 1.01f, z); var b = iso.p(x + 1, 1.01f, z); var cc = iso.p(x + 1, 1.01f, z + 1); var d = iso.p(x, 1.01f, z + 1);
                var face = new GeneralPath();
                face.moveTo(a.x, a.y); face.lineTo(b.x, b.y); face.lineTo(cc.x, cc.y); face.lineTo(d.x, d.y); face.closePath();
                g.setColor(c(color, .22f));
                g.fill(face);
                if ((x + z) % 2 == 0 && !(x == 0 && z == 0)) {
                    var mid = iso.p(x + .5f, 1, z + .5f);
                    f.label(String.valueOf(level), mid.x, mid.y - 5, 9, color, true);
                }
            }
            var light = iso.p(.5f, 2, .5f);
            glow(g, light.x, light.y, e * 2.2f, 0xFFF5D34A, .35f);
        } else if (spec.has("chunk")) {
            var a = iso.p(0, 1.01f, 0); var b = iso.p(3, 1.01f, 0); var cc = iso.p(3, 1.01f, 3); var d = iso.p(0, 1.01f, 3);
            var chunk = new GeneralPath();
            chunk.moveTo(a.x, a.y); chunk.lineTo(b.x, b.y); chunk.lineTo(cc.x, cc.y); chunk.lineTo(d.x, d.y); chunk.closePath();
            g.setColor(c(f.accent, .18f + .12f * pulse));
            g.fill(chunk);
            stroke(g, 1.5f);
            g.setColor(c(f.accent, .95f));
            g.draw(chunk);
            stroke(g, .8f);
            g.setColor(c(0xFFFFFFFF, .18f));
            for (int i = 0; i <= n; i += 3) {
                g.draw(new Line2D.Float(iso.p(i, 1.01f, 0), iso.p(i, 1.01f, n)));
                g.draw(new Line2D.Float(iso.p(0, 1.01f, i), iso.p(n, 1.01f, i)));
            }
            var tag = iso.p(1.5f, 1.6f, 1.5f);
            f.label(spec.has("sus") ? "Suspicious chunk" : "Chunk flagged", tag.x, tag.y, 10, 0xFFF3F2F6, true);
        } else if (spec.has("item")) {
            String[] items = {"diamond", "totem_of_undying", "netherite_ingot", "golden_apple"};
            for (int i = 0; i < items.length; i++) {
                float x = 1 + (i % 2) * 2 + .5f, z = 1 + (i / 2) * 2 + .5f;
                boolean physics = spec.has("physics");
                float lift = physics ? 1.02f : 1.25f + (float) Math.sin(f.t * 2 + i) * .1f;
                var p = iso.p(x, lift, z);
                float size = e * .65f;
                var image = PreviewTextures.item(items[i]);
                if (physics) {
                    var saved = g.getTransform();
                    g.translate(p.x, p.y);
                    g.transform(new AffineTransform(Iso.C, Iso.S, -Iso.C, Iso.S, 0, 0));
                    g.rotate(i * .7);
                    image(g, image, -size / 2, -size / 2, size, size, 1);
                    g.setTransform(saved);
                } else {
                    float spin = (float) Math.cos(f.t * 2 + i);
                    image(g, image, p.x - size / 2 * spin, p.y - size, size * spin, size, 1);
                    if (spec.has("esp")) {
                        stroke(g, 1.2f);
                        g.setColor(c(f.accent, .9f));
                        g.draw(new RoundRectangle2D.Float(p.x - size * .65f, p.y - size * 1.15f, size * 1.3f, size * 1.3f, 4, 4));
                    }
                }
            }
        } else if (spec.has("pearl")) {
            var start = iso.p(.5f, 1.6f, 4.5f);
            var end = iso.p(4.5f, 1f, .5f);
            int steps = 26;
            double p = f.cycle(1.8);
            for (int i = 0; i <= steps; i++) {
                float t = i / (float) steps;
                float x = start.x + (end.x - start.x) * t, y = start.y + (end.y - start.y) * t - (float) Math.sin(t * Math.PI) * e * 2.6f;
                if (i % 2 == 0) dot(g, x, y, 1.6f, c(f.accent, .35f + .6f * t));
                if (Math.abs(t - p) < .5f / steps) {
                    glow(g, x, y, e * .5f, 0xFF3FB59A, .5f);
                    image(g, PreviewTextures.item("ender_pearl"), x - e * .25f, y - e * .25f, e * .5f, e * .5f, 1);
                }
            }
            var a = iso.p(4, 1.01f, 0); var b = iso.p(5, 1.01f, 0); var cc = iso.p(5, 1.01f, 1); var d = iso.p(4, 1.01f, 1);
            var landing = new GeneralPath();
            landing.moveTo(a.x, a.y); landing.lineTo(b.x, b.y); landing.lineTo(cc.x, cc.y); landing.lineTo(d.x, d.y); landing.closePath();
            g.setColor(c(f.accent, .25f + .2f * pulse));
            g.fill(landing);
            g.setColor(c(f.accent, 1));
            stroke(g, 1.3f);
            g.draw(landing);
        } else if (spec.has("waypoint")) {
            var base = iso.p(3.5f, 1, 1.5f);
            g.setPaint(new GradientPaint(0, 0, c(f.accent, 0), 0, base.y, c(f.accent, .55f)));
            g.fill(new Rectangle2D.Float(base.x - e * .18f, 0, e * .36f, base.y));
            glow(g, base.x, base.y, e * .9f, f.accent, .5f);
            float y = base.y - e * 3.2f + (float) Math.sin(f.t * 2) * 3;
            var diamond = new GeneralPath();
            diamond.moveTo(base.x, y - 8); diamond.lineTo(base.x + 6, y); diamond.lineTo(base.x, y + 8); diamond.lineTo(base.x - 6, y); diamond.closePath();
            g.setColor(c(f.accent, 1));
            g.fill(diamond);
            f.label("Base · 214m", base.x, y - 24, 11, 0xFFF3F2F6, true);
        } else if (spec.has("placepreview")) {
            float alpha = .35f + .2f * pulse;
            cube(g, iso, c + 1, 1, c + 1, tex("stone"), tex("stone"), tex("stone"), alpha);
            wire(f, iso, c + 1, 1, c + 1, 1, 1, 1, f.accent, 0, 1.2f);
        } else if (spec.has("blockoverlay")) {
            var a = iso.p(c, 2.01f, c); var b = iso.p(c + 1, 2.01f, c); var cc = iso.p(c + 1, 2.01f, c + 1); var d = iso.p(c, 2.01f, c + 1);
            var top = new GeneralPath();
            top.moveTo(a.x, a.y); top.lineTo(b.x, b.y); top.lineTo(cc.x, cc.y); top.lineTo(d.x, d.y); top.closePath();
            g.setColor(c(f.accent, .35f + .25f * pulse));
            g.fill(top);
            wire(f, iso, c, 1, c, 1, 1, 1, f.accent, 0, 1.2f);
        } else if (spec.has("blockchips")) {
            double p = f.cycle(1.4);
            for (int i = 0; i < 12; i++) {
                double a = hash(i) * Math.PI * 2;
                var o = iso.p(c + .5f + (float) (Math.cos(a) * p * 1.4), 1.5f + (float) (p * (1 - p) * 3 - p * .5), c + .5f + (float) (Math.sin(a) * p * 1.4));
                g.setColor(c(i % 2 == 0 ? 0xFF8A8A8F : 0xFF6E6E73, (float) (1 - p)));
                g.fill(new Rectangle2D.Float(o.x - e * .06f, o.y - e * .06f, e * .12f, e * .12f));
            }
            wire(f, iso, c, 1, c, 1, 1, 1, 0xFFFFFFFF, 0, 1);
        } else {
            boolean highlight = spec.has("highlight");
            wire(f, iso, c, 1, c, 1, 1, 1, f.accent, highlight ? 0 : .12f + .1f * pulse, highlight ? 2.2f : 1.4f);
            if (!highlight) {
                wire(f, iso, c - 1, 1, c + 1, 1, 1, 1, 0xFFE0A35B, .1f, 1.2f);
                wire(f, iso, c + 1, 1, c - 1, 1, 1, 1, 0xFF8E9AA8, .1f, 1.2f);
            }
        }
    }

    // ---------------------------------------------------------------- sky

    static void skyBack(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        float w = f.w, h = f.h;
        if (!f.externalSky) {
            int top, horizon;
            float day = 0;
            if (spec.has("timechanger")) {
                double p = f.cycle(10);
                day = (float) (.5 + .5 * Math.sin(p * Math.PI * 2));
                top = mix(0xFF070A1C, 0xFF3D7BD8, day);
                horizon = mix(mix(0xFF2A2140, 0xFFF08A5B, (float) Math.max(0, 1 - Math.abs(day - .5) * 3)), 0xFFAFD4F5, Math.max(0, day * 1.6f - .6f));
            } else if (spec.has("rain", "weather", "wet")) {
                top = 0xFF1A1E26; horizon = 0xFF3A4150;
            } else if (spec.has("fullbright", "colorgrading", "visualperformance", "renderoptimizer", "customworld", "cleanview", "fov", "zoom", "motionblur", "depthoffield", "cinematic", "ambience", "vignette")) {
                top = 0xFF4A86D8; horizon = 0xFFBFDDF5; day = 1;
            } else if (spec.has("cosmic")) {
                top = 0xFF05040D; horizon = mix(0xFF1A0F33, f.accent, .25f);
            } else {
                top = mix(0xFF070A1C, f.accent, .08f); horizon = mix(0xFF2A2140, f.accent, .30f);
            }
            g.setPaint(new GradientPaint(0, 0, c(top, 1), 0, h * .82f, c(horizon, 1)));
            g.fill(new Rectangle2D.Float(0, 0, w, h));
            if (day < .6f) stars(f, spec.has("cosmic") ? 140 : 70, 1 - day / .6f);
            if (spec.has("timechanger")) {
                double p = f.cycle(10) * Math.PI * 2 - Math.PI / 2;
                float sx = w / 2 + (float) Math.cos(p) * w * .4f, sy = h * .78f + (float) Math.sin(p) * h * .62f;
                glow(g, sx, sy, w * .18f, 0xFFFFE6A0, .6f);
                dot(g, sx, sy, w * .045f, c(0xFFFFF4D0, 1));
                float mx = w / 2 - (float) Math.cos(p) * w * .4f, my = h * .78f - (float) Math.sin(p) * h * .62f;
                glow(g, mx, my, w * .12f, 0xFFCFE0FF, .35f);
                dot(g, mx, my, w * .035f, c(0xFFE8EEFF, 1));
                int hour = (int) ((f.cycle(10) * 24 + 6) % 24);
                f.labelLeft(String.format(java.util.Locale.ROOT, "%02d:00", hour), 12, 10, 11, 0xFFF3F2F6, true);
            } else if (day < .6f && !spec.has("rain", "weather", "wet")) {
                float mx = w * .76f, my = h * .2f;
                glow(g, mx, my, w * .2f, 0xFFCFE0FF, .22f);
                dot(g, mx, my, w * .05f, c(0xFFE8EEFF, 1));
                dot(g, mx + w * .02f, my - w * .012f, w * .045f, c(top, 1));
            } else if (day >= .6f) {
                glow(g, w * .78f, h * .18f, w * .25f, 0xFFFFF0B0, .5f);
                dot(g, w * .78f, h * .18f, w * .05f, c(0xFFFFF8E0, 1));
            }
            if (spec.has("cosmic")) {
                glow(g, w * .3f, h * .3f, w * .45f, 0xFF7A4BE0, .35f);
                glow(g, w * .7f, h * .45f, w * .35f, 0xFF3FC8C8, .25f);
                float px = w * .7f, py = h * .25f, r = w * .09f;
                g.setPaint(new GradientPaint(px - r, py - r, c(0xFFE0A0FF, 1), px + r, py + r, c(0xFF402080, 1)));
                g.fill(new Ellipse2D.Float(px - r, py - r, r * 2, r * 2));
                stroke(g, 1.6f);
                g.setColor(c(0xFFFFE0F0, .7f));
                g.draw(new Arc2D.Float(px - r * 1.9f, py - r * .45f, r * 3.8f, r * .9f, 180, 180, Arc2D.OPEN));
            }
            if (spec.has("aurora", "atmosphere")) aurora(f);
            if (spec.has("constellation")) constellations(f);
            if (spec.has("meteor")) meteors(f);
        }
        hills(f, spec);
    }

    static void stars(Frame f, int count, float alpha) {
        for (int i = 0; i < count; i++) {
            float x = (float) hash(i) * f.w, y = (float) hash(i + 500) * f.h * .7f;
            float twinkle = f.motion ? .55f + .45f * (float) Math.sin(f.t * (1 + hash(i + 9) * 2) + i) : .8f;
            float r = .5f + (float) hash(i + 77) * .9f;
            dot(f.g, x, y, r, c(0xFFFFFFFF, alpha * twinkle * (.4f + .6f * (float) hash(i + 3))));
        }
    }

    static void aurora(Frame f) {
        var g = f.g;
        for (int band = 0; band < 3; band++) {
            int color = band == 0 ? 0xFF4BE0A0 : band == 1 ? 0xFF3FC8E0 : 0xFFA06BE0;
            for (int i = 0; i < 60; i++) {
                float x = f.w * i / 59f;
                float base = f.h * (.28f + band * .07f) + (float) Math.sin(i * .18 + f.t * (.5 + band * .2) + band) * f.h * .05f;
                float height = f.h * (.12f + .08f * (float) Math.sin(i * .3 + f.t + band * 2));
                float alpha = .10f + .08f * (float) Math.sin(i * .25 - f.t * 1.3 + band);
                g.setPaint(new GradientPaint(x, base - height, c(color, 0), x, base, c(color, Math.max(0, alpha))));
                g.fill(new Rectangle2D.Float(x, base - height, f.w / 59f + 1, height));
            }
        }
    }

    static void constellations(Frame f) {
        var g = f.g;
        float[][] shape = {{.15f, .18f}, {.24f, .12f}, {.33f, .2f}, {.41f, .14f}, {.36f, .3f}, {.6f, .16f}, {.68f, .26f}, {.78f, .2f}, {.84f, .32f}, {.7f, .36f}};
        int[][] links = {{0, 1}, {1, 2}, {2, 3}, {2, 4}, {5, 6}, {6, 7}, {7, 8}, {6, 9}};
        float draw = f.motion ? (float) Math.min(1, f.cycle(6) * 2) : 1;
        stroke(g, .9f);
        for (int i = 0; i < links.length; i++) {
            float p = Math.clamp(draw * links.length - i, 0, 1);
            if (p <= 0) continue;
            float x1 = shape[links[i][0]][0] * f.w, y1 = shape[links[i][0]][1] * f.h;
            float x2 = shape[links[i][1]][0] * f.w, y2 = shape[links[i][1]][1] * f.h;
            g.setColor(c(mix(f.accent, 0xFFFFFFFF, .5f), .5f));
            g.draw(new Line2D.Float(x1, y1, x1 + (x2 - x1) * p, y1 + (y2 - y1) * p));
        }
        for (int i = 0; i < shape.length; i++) {
            float pulse = .7f + .3f * (float) Math.sin(f.t * 2 + i);
            glow(g, shape[i][0] * f.w, shape[i][1] * f.h, 7, f.accent, .5f * pulse);
            dot(g, shape[i][0] * f.w, shape[i][1] * f.h, 1.7f, c(0xFFFFFFFF, 1));
        }
    }

    static void meteors(Frame f) {
        var g = f.g;
        for (int i = 0; i < 4; i++) {
            double p = (f.t * .45 + hash(i) * 1.7) % 1.6;
            if (p > 1) continue;
            float sx = f.w * (.3f + (float) hash(i + 4) * .8f), sy = f.h * (float) hash(i + 8) * .25f;
            float x = sx - (float) p * f.w * .55f, y = sy + (float) p * f.h * .35f;
            float len = f.w * .16f;
            float alpha = (float) Math.sin(p * Math.PI);
            g.setPaint(new GradientPaint(x, y, c(0xFFFFFFFF, alpha), x + len, y - len * .63f, c(f.accent, 0)));
            stroke(g, 1.6f);
            g.draw(new Line2D.Float(x, y, x + len, y - len * .63f));
            glow(g, x, y, 5, 0xFFFFFFFF, alpha * .8f);
        }
    }

    /** Blocky layered hills; the nearest one is flat where the player stands. */
    static void hills(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        float w = f.w, h = f.h;
        boolean day = spec.has("fullbright", "colorgrading", "visualperformance", "renderoptimizer", "customworld", "cleanview", "fov", "zoom", "motionblur", "depthoffield", "cinematic", "ambience", "vignette");
        int[] colors = day ? new int[]{0xFF6E9C8A, 0xFF4E7D55, 0xFF355F38}
            : new int[]{mix(0xFF1B1830, f.accent, .12f), mix(0xFF131122, f.accent, .08f), 0xFF0B0A12};
        float block = Math.max(4, w / 34f);
        for (int layer = 0; layer < 3; layer++) {
            var path = new GeneralPath();
            float base = h * (.62f + layer * .1f);
            path.moveTo(0, h);
            for (float x = 0; x <= w + block; x += block) {
                double n = Math.sin(x * .02 + layer * 1.7) * .5 + Math.sin(x * .047 + layer * 3.1) * .3;
                float y = base - (float) n * h * (.08f - layer * .015f);
                if (layer == 2 && f.at.size > 0 && Math.abs(x - f.cx()) < f.s() * 1.3f) y = f.feet();
                y = Math.round(y / block) * block;
                if (layer == 2 && f.at.size > 0 && Math.abs(x - f.cx()) < f.s() * 1.3f) y = f.feet();
                path.lineTo(x, y);
                path.lineTo(x + block, y);
            }
            path.lineTo(w, h);
            path.closePath();
            if (spec.has("depthoffield") && layer < 2) {
                for (int k = -2; k <= 2; k++) {
                    var saved = g.getTransform();
                    g.translate(k * 1.6, 0);
                    g.setColor(c(colors[layer], .25f));
                    g.fill(path);
                    g.setTransform(saved);
                }
                continue;
            }
            g.setColor(c(colors[layer], 1));
            g.fill(path);
            if (!day && layer < 2) {
                stroke(g, 1);
                g.setColor(c(f.accent, .18f));
                g.draw(path);
            }
        }
        if (day && f.at.size > 0) {
            // Grass lip on the near hill.
            g.setColor(c(0xFF5FAE4A, 1));
            g.fill(new Rectangle2D.Float(f.cx() - f.s() * 1.3f, f.feet(), f.s() * 2.6f, block * .5f));
        }
        if (f.at.size > 0) ellipseGlow(g, f.cx(), f.feet(), f.s() * .45f, f.s() * .1f, 0xFF000000, .6f);
    }

    static void skyFront(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        if (spec.has("rain", "weather", "wet")) {
            boolean snow = spec.has("weather") && f.cycle(12) > .5;
            stroke(g, 1);
            for (int i = 0; i < (snow ? 70 : 110); i++) {
                double speed = snow ? .12 : .9;
                double life = (f.t * speed * (1 + hash(i) * .4) + hash(i + 5)) % 1;
                float x = (float) hash(i + 13) * (f.w + 40) - 20 - (snow ? (float) Math.sin(f.t + i) * 6 : (float) life * 20);
                float y = (float) life * f.h;
                if (snow) dot(g, x, y, 1.1f + (float) hash(i) * .8f, c(0xFFFFFFFF, .8f));
                else {
                    g.setColor(c(0xFFB8CCE8, .35f));
                    g.draw(new Line2D.Float(x, y, x - 3, y + 11));
                }
            }
            if (!snow) for (int i = 0; i < 8; i++) {
                double p = (f.t * 1.5 + hash(i)) % 1;
                float x = (float) hash(i + 40) * f.w, y = f.h * (.86f + (float) hash(i + 50) * .1f);
                float r = 2 + (float) p * 8;
                stroke(g, .8f);
                g.setColor(c(0xFFB8CCE8, (float) (1 - p) * .6f));
                g.draw(new Ellipse2D.Float(x - r, y - r * .3f, r * 2, r * .6f));
            }
            if (spec.has("weather")) f.labelLeft(snow ? "Snow" : "Rain", 12, 10, 11, 0xFFF3F2F6, true);
        }
        if (spec.has("firefly", "atmospheric", "pollen")) {
            boolean pollen = spec.has("pollen");
            for (int i = 0; i < 26; i++) {
                double tt = f.t * (pollen ? .25 : .4);
                float x = (float) ((hash(i) * f.w + Math.sin(tt * (1 + hash(i + 2)) + i) * 30 + (pollen ? tt * 40 : 0)) % f.w);
                float y = (float) (f.h * (.35f + hash(i + 7) * .55f) + Math.cos(tt * 1.3 + i * 2) * 14);
                float blink = pollen ? .7f : (float) Math.max(0, Math.sin(f.t * 2 + i * 1.3));
                int color = pollen ? 0xFFF5E8B0 : spec.has("atmospheric") ? 0xFFFFFFFF : 0xFFD8F57A;
                glow(g, x, y, pollen ? 4 : 8, color, blink * (pollen ? .5f : .7f));
                dot(g, x, y, pollen ? 1.1f : 1.4f, c(color, blink));
            }
        }
        if (spec.has("leaves", "sakura")) {
            boolean sakura = spec.has("sakura");
            for (int i = 0; i < 22; i++) {
                double life = (f.t * (.12 + hash(i) * .08) + hash(i + 3)) % 1;
                float x = (float) (hash(i + 9) * f.w + Math.sin(f.t * 1.2 + i) * 18 - life * 30);
                float y = (float) life * f.h;
                var saved = g.getTransform();
                g.translate(x, y);
                g.rotate(f.t * (1 + hash(i)) + i);
                int color = sakura ? (i % 2 == 0 ? 0xFFF7B5CF : 0xFFFFD6E5) : (i % 3 == 0 ? 0xFFE0A040 : i % 3 == 1 ? 0xFFC8682E : 0xFF8BBF4A);
                g.setColor(c(color, .9f));
                g.fill(new Ellipse2D.Float(-4, -2, 8, 4));
                g.setTransform(saved);
            }
        }
        if (spec.has("wind")) {
            stroke(g, 1.1f);
            for (int i = 0; i < 9; i++) {
                double life = (f.t * .5 + hash(i)) % 1;
                float y = f.h * (.2f + (float) hash(i + 6) * .6f);
                float x = (float) life * (f.w + 120) - 60;
                var gust = new GeneralPath();
                gust.moveTo(x - 50, y);
                gust.curveTo(x - 25, y - 6, x - 10, y + 6, x + 20, y - 2);
                g.setColor(c(0xFFFFFFFF, (float) Math.sin(life * Math.PI) * .35f));
                g.draw(gust);
            }
        }
        if (spec.has("mist")) {
            for (int i = 0; i < 5; i++) {
                float x = (float) ((f.t * 8 * (1 + i * .3) + hash(i) * f.w) % (f.w + 200)) - 100;
                float y = f.h * (.62f + i * .06f);
                ellipseGlow(g, x, y, f.w * .35f, f.h * .05f, 0xFFDCE2EE, .32f);
            }
        }
        if (spec.has("volumetric")) {
            float sx = f.w * .78f, sy = -f.h * .05f;
            for (int i = 0; i < 6; i++) {
                double a = Math.toRadians(100 + i * 9 + Math.sin(f.t * .5 + i) * 2);
                float len = f.h * 1.2f;
                var beam = new GeneralPath();
                beam.moveTo(sx, sy);
                beam.lineTo(sx + (float) Math.cos(a - .03) * len, sy + (float) Math.sin(a - .03) * len);
                beam.lineTo(sx + (float) Math.cos(a + .03) * len, sy + (float) Math.sin(a + .03) * len);
                beam.closePath();
                g.setPaint(new GradientPaint(sx, sy, c(0xFFFFF0C8, .22f), sx, sy + len * .8f, c(0xFFFFF0C8, 0)));
                g.fill(beam);
            }
        }
        if (spec.has("fullbright", "colorgrading", "ambience")) {
            float split = f.w * (.5f + (f.motion ? .3f * (float) Math.sin(f.t * .8) : 0));
            var clip = g.getClip();
            g.clip(new Rectangle2D.Float(0, 0, split, f.h));
            if (spec.has("fullbright")) g.setColor(c(0xFF05060C, .72f));
            else g.setColor(c(spec.has("ambience") ? 0xFF203050 : 0xFF000000, .3f));
            g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
            g.setClip(clip);
            if (spec.has("colorgrading")) {
                g.clip(new Rectangle2D.Float(split, 0, f.w - split, f.h));
                g.setPaint(new GradientPaint(0, 0, c(0xFFFF9A5A, .18f), 0, f.h, c(0xFF7A4BE0, .22f)));
                g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
                g.setClip(clip);
            }
            stroke(g, 1.5f);
            g.setColor(c(0xFFFFFFFF, .9f));
            g.draw(new Line2D.Float(split, 0, split, f.h));
            g.setColor(c(0xFF0C0B10, .85f));
            g.fill(new Ellipse2D.Float(split - 9, f.h / 2 - 9, 18, 18));
            g.setColor(c(0xFFFFFFFF, .9f));
            g.draw(new Ellipse2D.Float(split - 9, f.h / 2 - 9, 18, 18));
            f.labelLeft("Off", 10, 10, 10, 0xFFB0ACB8, true);
            f.labels.add(new Label("On", f.w - 24, 10, 10, 0xFFF3F2F6, true, false));
        }
        if (spec.has("vignette")) {
            float r = Math.max(f.w, f.h) * .7f;
            g.setPaint(new RadialGradientPaint(f.w / 2, f.h / 2, r, new float[]{.35f, 1},
                new Color[]{new Color(0, 0, 0, 0), c(mix(0xFF000000, f.accent, .2f), .85f)}));
            g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
        }
        if (spec.has("cinematic")) {
            float bar = f.h * .11f;
            g.setColor(Color.BLACK);
            g.fill(new Rectangle2D.Float(0, 0, f.w, bar));
            g.fill(new Rectangle2D.Float(0, f.h - bar, f.w, bar));
        }
        if (spec.has("motionblur")) {
            for (int i = 0; i < 14; i++) {
                float y = f.h * (float) hash(i + 2);
                float len = f.w * (.2f + (float) hash(i) * .4f);
                float x = (float) ((f.t * 260 * (1 + hash(i + 7)) + hash(i + 1) * f.w) % (f.w + len)) - len;
                g.setPaint(new GradientPaint(x, y, c(0xFFFFFFFF, 0), x + len, y, c(0xFFFFFFFF, .18f)));
                g.fill(new Rectangle2D.Float(x, y, len, 1.4f));
            }
        }
        if (spec.has("fov", "zoom")) {
            float k = spec.has("zoom") ? .55f + .35f * (float) (.5 + .5 * Math.sin(f.t * 1.2)) : .75f + .2f * (float) Math.sin(f.t * 1.2);
            float w = f.w * k, h = f.h * k;
            float x = (f.w - w) / 2, y = (f.h - h) / 2;
            stroke(g, 1.4f);
            g.setColor(c(0xFFFFFFFF, .9f));
            corners(g, x, y, x + w, y + h, Math.min(w, h) * .12f);
            f.label(spec.has("zoom") ? String.format(java.util.Locale.ROOT, "%.1f×", 1 / k) : String.format(java.util.Locale.ROOT, "FOV %d", Math.round(70 + (k - .55f) * 100)), f.w / 2, y + h + 6, 10, 0xFFF3F2F6, true);
        }
        if (spec.has("visualperformance", "renderoptimizer", "cleanview")) {
            String text = spec.has("cleanview") ? "Particles hidden" : (240 + (int) (Math.sin(f.t) * 12)) + " FPS";
            float x = f.w - 12;
            f.labels.add(new Label(text, x - text.length() * 6.5f, 10, 11, 0xFF5BE08A, true, false));
        }
    }

    // ---------------------------------------------------------------- first-person hand

    static void handScene(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        float w = f.w, h = f.h;
        g.setPaint(new GradientPaint(0, 0, c(mix(0xFF1A1724, f.accent, .1f), 1), 0, h, c(0xFF0A090D, 1)));
        g.fill(new Rectangle2D.Float(0, 0, w, h));
        glow(g, w * .4f, h * .45f, w * .7f, f.accent, .10f);
        // A soft horizon so it reads as first person.
        g.setPaint(new GradientPaint(0, h * .55f, c(0xFF000000, 0), 0, h, c(0xFF000000, .45f)));
        g.fill(new Rectangle2D.Float(0, h * .55f, w, h * .45f));
        stroke(g, 1);
        g.setColor(c(0xFFFFFFFF, .05f));
        g.draw(new Line2D.Float(0, h * .55f, w, h * .55f));
        if (spec.has("customflame", "noflame")) flames(f, spec.has("noflame"));

        boolean totem = spec.has("totem");
        double swing = 0;
        if (spec.has("swing", "animations")) {
            double p = f.cycle(1.1);
            swing = p < .45 ? Math.sin(p / .45 * Math.PI) : 0;
        }
        float inspect = spec.has("swordinspect") ? (float) Math.sin(f.t * 1.1) : 0;
        float sway = f.motion ? (float) Math.sin(f.t * 1.3) * 3 : 0;
        float pivotX = w * .98f, pivotY = h * 1.05f;
        float armLen = h * .62f, armW = w * .2f;
        double angle = Math.toRadians(-38 - swing * 38 + (spec.has("handpose", "hands") ? Math.sin(f.t * .7) * 12 : 0));
        var saved = g.getTransform();
        g.translate(pivotX + (float) swing * -w * .06f, pivotY + sway - (float) swing * h * .05f);
        g.rotate(angle - Math.PI / 2 + Math.PI / 2);
        g.rotate(Math.toRadians(-90));
        // Arm drawn along -y from the pivot.
        if (spec.has("handaura")) {
            ellipseGlow(g, 0, -armLen * .55f, armW * 1.2f, armLen * .7f, f.accent, .45f);
        }
        var skin = steveArm();
        float depth = armW * .28f;
        if (spec.has("3dhand", "handmodel", "3d")) {
            image(g, skin, -armW / 2 + depth, -armLen - depth * .5f, armW, armLen, 1);
            g.setColor(c(0xFF000000, .45f));
            g.fill(new Rectangle2D.Float(-armW / 2 + depth, -armLen - depth * .5f, armW, armLen));
        }
        if (skin != null) image(g, skin, -armW / 2, -armLen, armW, armLen, 1);
        else {
            g.setColor(c(0xFF00A8A8, 1));
            g.fill(new Rectangle2D.Float(-armW / 2, -armLen * .4f, armW, armLen * .4f));
            g.setColor(c(0xFFC69680, 1));
            g.fill(new Rectangle2D.Float(-armW / 2, -armLen, armW, armLen * .6f));
        }
        if (spec.has("handshader")) {
            var clip = g.getClip();
            g.clip(new Rectangle2D.Float(-armW / 2, -armLen, armW, armLen));
            float shift = (float) (f.t * 80 % (armLen * 2));
            g.setPaint(new GradientPaint(0, -armLen + shift - armLen, c(f.accent, .6f), 0, -armLen + shift, c(0xFF5BC8F5, .6f), true));
            g.fill(new Rectangle2D.Float(-armW / 2, -armLen, armW, armLen));
            g.setClip(clip);
        }
        stroke(g, 1);
        g.setColor(c(0xFF000000, .35f));
        g.draw(new Rectangle2D.Float(-armW / 2, -armLen, armW, armLen));
        g.setTransform(saved);

        // The held item at the hand.
        double hx = pivotX + (float) swing * -w * .06f + Math.cos(angle - Math.PI / 2) * armLen * .92;
        double hy = pivotY + sway - (float) swing * h * .05f + Math.sin(angle - Math.PI / 2) * armLen * .92;
        String itemName = totem ? "totem_of_undying" : spec.has("glint", "swordinspect", "swing", "animations") ? "netherite_sword" : null;
        if (itemName != null && !totem) {
            float size = w * .46f;
            var item = PreviewTextures.item(itemName);
            var it = g.getTransform();
            g.translate(hx, hy);
            g.rotate(angle + Math.toRadians(20));
            g.scale(inspect != 0 ? Math.max(.08, Math.abs(Math.cos(f.t * 1.1))) * Math.signum(Math.cos(f.t * 1.1) + 1e-6) : 1, 1);
            image(g, item, -size * .2f, -size * .8f, size, size, 1);
            if (spec.has("glint")) glint(f, item, -size * .2f, -size * .8f, size);
            g.setTransform(it);
        }
        if (spec.has("handaura")) {
            for (int i = 0; i < 16; i++) {
                double life = (f.t * .7 + hash(i)) % 1;
                float x = (float) hx + (float) (hash(i + 4) - .5) * w * .3f;
                float y = (float) hy - (float) life * h * .4f;
                dot(g, x, y, 1.5f, c(mix(f.accent, 0xFFFFFFFF, .4f), (float) Math.sin(life * Math.PI)));
            }
        }
        if (totem) {
            double p = f.cycle(2.4);
            float q = (float) Math.min(1, p / .7);
            float scale = (float) (Math.sin(Math.min(1, p / .35) * Math.PI / 2) * (1 - Math.max(0, (p - .55) / .45)));
            float size = w * .55f * scale;
            var item = PreviewTextures.item("totem_of_undying");
            var it = g.getTransform();
            g.translate(w / 2, h * .48f - q * h * .1f);
            g.rotate(Math.sin(p * 9) * .25 * (1 - q));
            image(g, item, -size / 2, -size / 2, size, size, Math.max(0, scale));
            g.setTransform(it);
            for (int i = 0; i < 30; i++) {
                double a = hash(i) * Math.PI * 2;
                float d = w * .1f + q * w * (.3f + (float) hash(i + 3) * .3f);
                float x = w / 2 + (float) Math.cos(a) * d, y = h * .48f + (float) Math.sin(a) * d * .8f + q * q * 30;
                g.setColor(c(i % 2 == 0 ? 0xFFF5D34A : 0xFF7BE07B, 1 - q));
                g.fill(new Rectangle2D.Float(x - 1.5f, y - 1.5f, 3, 3));
            }
        }
    }

    private static BufferedImage steveArmCache;

    /** Steve's right arm front face, read from the active skin texture. */
    static BufferedImage steveArm() {
        if (steveArmCache != null) return steveArmCache;
        try {
            var path = net.minecraft.client.util.DefaultSkinHelper.getSteve().body().texturePath();
            var resource = net.minecraft.client.MinecraftClient.getInstance().getResourceManager().getResource(path);
            if (resource.isEmpty()) return null;
            BufferedImage skin;
            try (var stream = resource.get().getInputStream()) { skin = javax.imageio.ImageIO.read(stream); }
            if (skin == null) return null;
            int unit = skin.getWidth() / 64;
            var arm = new BufferedImage(4 * unit, 12 * unit, BufferedImage.TYPE_INT_ARGB);
            var g = arm.createGraphics();
            // Right arm front: x 44..48, y 20..32; drawn upside down so the hand is at the far end.
            g.drawImage(skin, 0, 0, 4 * unit, 12 * unit, 44 * unit, 32 * unit, 48 * unit, 20 * unit, null);
            // Sleeve overlay.
            g.drawImage(skin, 0, 0, 4 * unit, 12 * unit, 44 * unit, 48 * unit, 48 * unit, 36 * unit, null);
            g.dispose();
            steveArmCache = arm;
        } catch (Exception | LinkageError ignored) {
            return null;
        }
        return steveArmCache;
    }

    static void glint(Frame f, BufferedImage item, float x, float y, float size) {
        if (item == null) return;
        int n = 64;
        var buffer = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        var b = buffer.createGraphics();
        b.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        b.drawImage(item, 0, 0, n, n, null);
        b.setComposite(AlphaComposite.SrcAtop);
        float shift = (float) ((f.t * 40) % (n * 2)) - n;
        int glint = mix(0xFF8F4BE6, f.accent, .35f);
        b.setPaint(new GradientPaint(shift, 0, c(glint, 0), shift + n * .35f, n * .35f, c(glint, .75f), true));
        b.fill(new Rectangle2D.Float(0, 0, n, n));
        b.dispose();
        image(f.g, buffer, x, y, size, size, 1);
    }

    static void flames(Frame f, boolean lowered) {
        var g = f.g;
        float base = f.h * (lowered ? 1.05f : .92f);
        for (int i = 0; i < 26; i++) {
            float x = f.w * i / 25f;
            float height = f.h * (lowered ? .12f : .28f) * (.6f + .4f * (float) Math.sin(f.t * 6 + i * 1.7));
            var flame = new GeneralPath();
            flame.moveTo(x - f.w * .05f, base);
            flame.quadTo(x - f.w * .02f, base - height * .6f, x + (float) Math.sin(f.t * 4 + i) * 4, base - height);
            flame.quadTo(x + f.w * .03f, base - height * .5f, x + f.w * .05f, base);
            flame.closePath();
            g.setPaint(new GradientPaint(x, base, c(lowered ? 0xFFFF7A3A : mix(0xFFFF7A3A, f.accent, .5f), .85f), x, base - height, c(0xFFFFE27A, .1f)));
            g.fill(flame);
        }
        if (lowered) f.label("Fire overlay lowered", f.w / 2, f.h * .78f, 10, 0xFFF3F2F6, true);
    }

    // ---------------------------------------------------------------- HUD

    static void hudBack(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        g.setPaint(new GradientPaint(0, 0, c(0xFF5D8FD0, 1), 0, f.h * .7f, c(0xFFB5D2EE, 1)));
        g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
        var none = new Placement(0, 0, 0);
        var flat = new Frame(g, f.w, f.h, f.t, f.accent, f.motion, f.world, false, 0, none, f.labels);
        hills(flat, new PreviewScene.Spec(PreviewScene.Kind.SKY, "fullbright"));
        g.setColor(c(0xFF000000, .28f));
        g.fill(new Rectangle2D.Float(0, 0, f.w, f.h));
    }

    static void hudFront(Frame f, PreviewScene.Spec spec) {
        var g = f.g;
        float w = f.w, h = f.h;
        boolean everything = spec.has("showhud", "hud") && !spec.has("spotify");
        if (spec.has("crosshair") || everything || spec.has("totemcounter")) crosshair(f, spec.has("crosshair"));
        if (everything || spec.has("vitals")) hotbar(f, true);
        if (spec.has("totemcounter")) {
            float x = w / 2 + 16, y = h / 2 + 14;
            image(g, PreviewTextures.item("totem_of_undying"), x, y, 18, 18, 1);
            int count = 12 - (int) (f.cycle(8) * 4);
            f.labelLeft("×" + count, x + 21, y + 4, 11, 0xFFF5D34A, true);
        }
        if (spec.has("spotify")) {
            float x = 12, y = 12, cw = Math.min(w - 24, 220), ch = 62;
            glass(g, x, y, cw, ch);
            g.setPaint(new GradientPaint(x + 8, y + 8, c(f.accent, 1), x + 54, y + 54, c(0xFF1DB954, 1)));
            g.fill(new RoundRectangle2D.Float(x + 8, y + 8, 46, 46, 8, 8));
            dot(g, x + 31, y + 31, 10, c(0xFF0C0B10, .85f));
            dot(g, x + 31, y + 31, 2.5f, c(0xFFFFFFFF, .8f));
            f.labelLeft("Midnight Drive", x + 62, y + 11, 11, 0xFFF3F2F6, true);
            f.labelLeft("Neon Coast", x + 62, y + 26, 10, 0xFF8E8A98, false);
            float progress = (float) f.cycle(30);
            g.setColor(c(0xFFFFFFFF, .15f));
            g.fill(new RoundRectangle2D.Float(x + 62, y + 46, cw - 72, 3, 3, 3));
            g.setColor(c(0xFF1DB954, 1));
            g.fill(new RoundRectangle2D.Float(x + 62, y + 46, (cw - 72) * progress, 3, 3, 3));
        }
        if (spec.has("notification")) {
            double p = f.cycle(4);
            float slide = (float) (p < .15 ? 1 - Math.pow(1 - p / .15, 3) : p > .85 ? 1 - Math.pow((p - .85) / .15, 3) : 1);
            float cw = Math.min(w - 24, 190), ch = 44;
            float x = w - 12 - cw * slide, y = 12;
            glass(g, x, y, cw, ch);
            g.setColor(c(f.accent, 1));
            g.fill(new RoundRectangle2D.Float(x, y, 3, ch, 3, 3));
            f.labelLeft("Wings & Halos", x + 12, y + 8, 11, 0xFFF3F2F6, true);
            f.labelLeft("Enabled", x + 12, y + 24, 10, 0xFF5BE08A, false);
        }
        if (spec.has("shulkerpreview")) {
            float cols = 9, slot = Math.min((w - 40) / cols, 20);
            float tw = slot * cols + 16, th = slot * 3 + 34;
            float x = (w - tw) / 2, y = (h - th) / 2;
            glass(g, x, y, tw, th);
            g.setColor(c(0xFFB57BE0, 1));
            stroke(g, 1);
            g.draw(new RoundRectangle2D.Float(x, y, tw, th, 8, 8));
            f.labelLeft("Shulker Box", x + 8, y + 7, 11, 0xFFE6CCFF, true);
            String[] items = {"totem_of_undying", "end_crystal", "golden_apple", "ender_pearl", "experience_bottle", "netherite_sword", "", "totem_of_undying", "obsidian",
                "golden_apple", "", "totem_of_undying", "ender_pearl", "", "end_crystal", "", "experience_bottle", "",
                "totem_of_undying", "end_crystal", "", "golden_apple", "", "ender_pearl", "totem_of_undying", "", "end_crystal"};
            for (int i = 0; i < 27; i++) {
                float sx = x + 8 + (i % 9) * slot, sy = y + 26 + (i / 9) * slot;
                g.setColor(c(0xFF000000, .35f));
                g.fill(new Rectangle2D.Float(sx + 1, sy + 1, slot - 2, slot - 2));
                if (!items[i].isEmpty()) {
                    var image = items[i].equals("obsidian") ? PreviewTextures.block("obsidian") : PreviewTextures.item(items[i]);
                    image(g, image, sx + 2, sy + 2, slot - 4, slot - 4, 1);
                }
            }
        }
        if (spec.has("pickupstreak")) {
            for (int i = 0; i < 3; i++) {
                double p = (f.t * .5 + i / 3.0) % 1;
                float y = h * .65f - (float) p * h * .3f;
                String text = i == 0 ? "+1 Diamond  ×" + (3 + i) : i == 1 ? "+4 Ender Pearl" : "+1 Totem  ×2";
                f.label(text, w / 2, y, 11, (int) ((float) Math.sin(p * Math.PI) * 255) << 24 | 0xF3F2F6, true);
            }
        }
    }

    static void glass(Graphics2D g, float x, float y, float w, float h) {
        g.setColor(c(0xFF0C0B10, .72f));
        g.fill(new RoundRectangle2D.Float(x, y, w, h, 10, 10));
        stroke(g, 1);
        g.setColor(c(0xFFFFFFFF, .12f));
        g.draw(new RoundRectangle2D.Float(x, y, w, h, 10, 10));
    }

    static void crosshair(Frame f, boolean custom) {
        var g = f.g;
        float cx = f.w / 2, cy = f.h / 2;
        double p = f.cycle(1.2);
        float kick = custom && p < .2 ? (float) Math.sin(p / .2 * Math.PI) * 4 : 0;
        float gap = (custom ? 4 : 1) + kick, len = custom ? 7 : 5, thick = custom ? 2 : 1.6f;
        int color = custom ? f.accent : 0xFFFFFFFF;
        for (int pass = 0; pass < 2; pass++) {
            g.setColor(pass == 0 ? c(0xFF000000, .6f) : c(color, 1));
            float o = pass == 0 ? 1 : 0;
            g.fill(new Rectangle2D.Float(cx - thick / 2 - o, cy - gap - len - o, thick + o * 2, len + o * 2));
            g.fill(new Rectangle2D.Float(cx - thick / 2 - o, cy + gap - o, thick + o * 2, len + o * 2));
            g.fill(new Rectangle2D.Float(cx - gap - len - o, cy - thick / 2 - o, len + o * 2, thick + o * 2));
            g.fill(new Rectangle2D.Float(cx + gap - o, cy - thick / 2 - o, len + o * 2, thick + o * 2));
        }
        if (custom) dot(g, cx, cy, 1.4f, c(0xFFFFFFFF, 1));
    }

    static void hotbar(Frame f, boolean vitals) {
        var g = f.g;
        float slot = Math.min((f.w - 24) / 9, 22);
        float bw = slot * 9, x = (f.w - bw) / 2, y = f.h - slot - 10;
        glass(g, x - 3, y - 3, bw + 6, slot + 6);
        String[] items = {"netherite_sword", "end_crystal", "obsidian", "respawn_anchor", "glowstone", "totem_of_undying", "ender_pearl", "golden_apple", "experience_bottle"};
        int selected = (int) (f.cycle(9) * 9);
        for (int i = 0; i < 9; i++) {
            float sx = x + i * slot;
            if (i == selected) {
                stroke(g, 1.5f);
                g.setColor(c(f.accent, 1));
                g.draw(new RoundRectangle2D.Float(sx, y, slot, slot, 5, 5));
            }
            BufferedImage image = switch (items[i]) {
                case "obsidian" -> PreviewTextures.block("obsidian");
                case "respawn_anchor" -> PreviewTextures.block("respawn_anchor_side4");
                case "glowstone" -> PreviewTextures.block("glowstone");
                default -> PreviewTextures.item(items[i]);
            };
            image(g, image, sx + 3, y + 3, slot - 6, slot - 6, 1);
        }
        if (vitals) {
            float hy = y - 14;
            for (int i = 0; i < 10; i++) heart(g, x + i * (bw / 20f) + 4, hy, 3.6f, i < 8 ? 0xFFE0505E : 0xFF3A2228);
            for (int i = 0; i < 10; i++) {
                g.setColor(c(i < 9 ? 0xFFC89A5B : 0xFF3A2E22, 1));
                g.fill(new RoundRectangle2D.Float(x + bw - (i + 1) * (bw / 20f), hy - 3, 6, 6, 3, 3));
            }
            g.setColor(c(0xFF000000, .5f));
            g.fill(new RoundRectangle2D.Float(x, y - 5, bw, 2.5f, 2, 2));
            g.setColor(c(0xFF7BE07B, 1));
            g.fill(new RoundRectangle2D.Float(x, y - 5, bw * .62f, 2.5f, 2, 2));
        }
    }

    static void heart(Graphics2D g, float x, float y, float r, int color) {
        var heart = new GeneralPath();
        heart.moveTo(x, y + r * .9f);
        heart.curveTo(x - r * 1.4f, y - r * .1f, x - r * .7f, y - r * 1.2f, x, y - r * .4f);
        heart.curveTo(x + r * .7f, y - r * 1.2f, x + r * 1.4f, y - r * .1f, x, y + r * .9f);
        g.setColor(c(color, 1));
        g.fill(heart);
    }

    @SuppressWarnings("unused")
    private static Shape unused(Path2D path) { return path; }
}
