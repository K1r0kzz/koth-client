package dev.koth.ui.menu;

import dev.koth.client.KothClient;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import dev.koth.render.KothUiTexture;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;

/**
 * The KOTH menu look shared by the title screen and every vanilla menu: a slowly drifting nebula with
 * twinkling stars, and frosted-glass buttons whose hover glow eases in and out (interruptible, frame-rate independent).
 * The nebula is painted once off the render thread and reused, so menus cost a single textured quad plus a few fills.
 */
public final class KothMenuStyle {
    public static final int INK = 0xFFF3F2F6, MUTED = 0xFF8E8A98, BASE = 0xFF0A0712;
    private static final int NEBULA_W = 480, NEBULA_H = 270;
    private static Identifier nebulaId = Identifier.of("kothclient", "menu/nebula_0");
    private static int nebulaSequence;
    private static final float[][] STARS = stars();

    private static KothPaint paint;
    private static KothTypography typography;
    private static int nebulaAccent;
    private static boolean nebulaReady;
    private static int[] nebulaPixels;
    private static KothUiTexture nebulaTexture;
    private static CompletableFuture<int[]> pending;
    private static long lastFrame;
    private static float px, py;
    private static final class Hover { float value; boolean was; long last; }
    private static final Map<Object, Hover> hover = new WeakHashMap<>();

    private KothMenuStyle() {}

    public static KothPaint paint() {
        if (paint == null) paint = new KothPaint(MinecraftClient.getInstance().getTextureManager());
        return paint;
    }

    public static KothTypography type() {
        if (typography == null) typography = new KothTypography(MinecraftClient.getInstance().getTextureManager());
        return typography;
    }

    public static int accent() { return KothClient.accent() | 0xFF000000; }

    /** Start of a frame drawn with KOTH paint (trims the texture caches). */
    public static void beginFrame() {
        paint().beginFrame();
        type().beginFrame();
    }

    // ---------------------------------------------------------------- background

    /** Nebula + stars + vignette covering the whole screen; the camera drifts and leans gently toward the cursor. */
    public static void background(DrawContext g, int width, int height, int mouseX, int mouseY) {
        background(g, width, height, mouseX, mouseY, true);
    }

    /** Rainbow mode (Konami code on the title screen): the nebula cycles through hues. Session only. */
    public static boolean rainbow;
    /** Temporary hue shift from the logo easter egg, fading back over a few seconds. */
    private static long hueShiftAt;
    public static void hueShift() { hueShiftAt = System.nanoTime(); }

    /** 0 at night, 1 at midday, from the real clock (smooth through dawn and dusk). */
    public static float daylight() {
        var now = java.time.LocalTime.now();
        double h = now.getHour() + now.getMinute() / 60.0;
        double sun = Math.sin((h - 6) / 12 * Math.PI);
        return (float)Math.clamp(sun * 1.4, 0, 1);
    }

    /** Star brightness for the time of day: full at night, dimmer by day. */
    public static float starAlpha() { return (1 - .55f * daylight()) * KothWallpapers.current().stars; }

    /**
     * Nebula, optional stars, aurora at night, a soft sky lift by day, vignette.
     * The title screen draws its own interactive stars, so it passes {@code stars = false}.
     */
    public static void background(DrawContext g, int width, int height, int mouseX, int mouseY, boolean drawStars) {
        var client = MinecraftClient.getInstance();
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0 : Math.min(.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        double t = now / 1e9;
        // Parallax target follows the cursor; damped so it glides instead of snapping.
        float tx = width > 0 ? (mouseX / (float)width - .5f) : 0, ty = height > 0 ? (mouseY / (float)height - .5f) : 0;
        float k = 1 - (float)Math.exp(-dt * 3.2f);
        px += (tx - px) * k;
        py += (ty - py) * k;

        g.fill(0, 0, width, height, BASE);
        ensureNebula();
        if (nebulaReady) {
            // Cover the screen with margin so drift + parallax never show an edge. Size is fixed per screen size.
            float cover = Math.max(width / (float)NEBULA_W, height / (float)NEBULA_H) * 1.14f;
            int w = Math.round(NEBULA_W * cover), h = Math.round(NEBULA_H * cover);
            int slackX = (w - width) / 2, slackY = (h - height) / 2;
            // Float offsets through the matrix: the drift glides sub-pixel instead of stepping a GUI pixel at a time.
            float ox = -slackX + (float)(Math.sin(t * .045) * slackX * .55 - px * slackX * .4);
            float oy = -slackY + (float)(Math.cos(t * .037) * slackY * .55 - py * slackY * .4);
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(ox, oy);
            g.drawTexture(RenderPipelines.GUI_TEXTURED, nebulaId, 0, 0, 0, 0, w, h, NEBULA_W, NEBULA_H, NEBULA_W, NEBULA_H, nebulaTint(t));
            g.getMatrices().popMatrix();
        }
        float day = daylight();
        var wallpaper = KothWallpapers.current();
        float auroraStrength = wallpaper.aurora == 1 ? 1.6f : day < .6f ? 1 - day / .6f : 0;
        if (auroraStrength > 0) aurora(g, width, height, t, auroraStrength);
        // Stars: three depth layers, each shifted by a float parallax and twinkling on its own phase.
        int accent = accent();
        float starAlpha = Math.min(1.4f, starAlpha() * wallpaper.stars);
        for (int layer = 0; layer < 3 && drawStars; layer++) {
            float lo = layer / 3f, hi = (layer + 1) / 3f, depth = (lo + hi) / 2;
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(-px * 16 * depth, -py * 11 * depth);
            for (float[] s : STARS) {
                if (s[2] < lo || s[2] >= hi && layer < 2) continue;
                float twinkle = .45f + .55f * (float)Math.pow(.5 + .5 * Math.sin(t * s[3] + s[4]), 2);
                int color = s[5] > .82f ? mix(accent, 0xFFFFFFFF, .55f) : 0xFFFFFFFF;
                float size = s[2] > .9f ? 3.4f : 2.2f + s[2];
                KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, s[0] * width, s[1] * height, size,
                    alpha(color, Math.min(1, twinkle * (.3f + .6f * s[2]) * starAlpha * 1.2f)));
            }
            g.getMatrices().popMatrix();
        }
        // By day the sky lifts slightly toward a dusty blue at the top.
        if (day > .01f) g.fillGradient(0, 0, width, height / 2, alpha(mix(accent, 0xFF6F86C9, .6f), .16f * day), 0x00000000);
        // Soft vignette, darker toward the bottom where the dock sits.
        g.fillGradient(0, 0, width, height / 3, 0x66000000, 0x00000000);
        g.fillGradient(0, height * 2 / 3, width, height, 0x00000000, 0x8C05030A);
    }

    /** Vertex tint for the nebula: white normally; cycling hues in rainbow mode or after the logo secret. */
    private static int nebulaTint(double t) {
        float shift = hueShiftAt == 0 ? 0 : 1 - ease((System.nanoTime() - hueShiftAt) / 1e9 / 6);
        if (!rainbow && shift <= 0) return 0xFFFFFFFF;
        float amount = rainbow ? .75f : .75f * shift;
        int hue = java.awt.Color.HSBtoRGB((float)(t * .08 % 1), .55f, 1f) | 0xFF000000;
        return mix(0xFFFFFFFF, hue, amount);
    }

    private static final int AURORA_W = 200, AURORA_H = 112;
    private static KothUiTexture auroraTexture;
    private static Identifier auroraId;
    private static int auroraSequence;
    private static long auroraPainted;
    private static final int[] auroraPixels = new int[AURORA_W * AURORA_H];

    /**
     * Night aurora: three translucent ribbons whose crest ripples slowly. Painted on the CPU into a small texture
     * (about 30 times a second) and drawn as one quad scaled over the screen with linear filtering, so it is smooth
     * and costs a single draw instead of thousands of thin strips.
     */
    private static void aurora(DrawContext g, int width, int height, double t, float strength) {
        if (width <= 0 || height <= 0) return;
        long now = System.nanoTime();
        var manager = MinecraftClient.getInstance().getTextureManager();
        boolean alive = auroraTexture != null && manager.getTexture(auroraId) == auroraTexture
            && auroraTexture.getGlTexture() != null && !auroraTexture.getGlTexture().isClosed();
        if (!alive) {
            auroraTexture = new KothUiTexture(() -> "KOTH menu aurora", new NativeImage(AURORA_W, AURORA_H, true));
            Identifier fresh = Identifier.of("kothclient", "menu/aurora_" + auroraSequence++);
            manager.registerTexture(fresh, auroraTexture);
            if (auroraId != null) manager.destroyTexture(auroraId);
            auroraId = fresh;
            auroraPainted = 0;
        }
        if (now - auroraPainted > 33_000_000L) {
            auroraPainted = now;
            paintAurora(width, height, t, strength);
            var image = auroraTexture.getImage();
            if (image != null) {
                for (int y = 0; y < AURORA_H; y++)
                    for (int x = 0; x < AURORA_W; x++) image.setColorArgb(x, y, auroraPixels[y * AURORA_W + x]);
                auroraTexture.upload();
            }
        }
        var m = g.getMatrices();
        m.pushMatrix();
        m.scale(width / (float)AURORA_W, height / (float)AURORA_H);
        g.drawTexture(RenderPipelines.GUI_TEXTURED, auroraId, 0, 0, 0, 0, AURORA_W, AURORA_H, AURORA_W, AURORA_H, AURORA_W, AURORA_H, 0xFFFFFFFF);
        m.popMatrix();
    }

    private static void paintAurora(int width, int height, double t, float strength) {
        int accent = accent();
        int[] colors = {mix(accent, 0xFF5BE3C2, .55f), mix(accent, 0xFF7A8CFF, .4f), accent};
        java.util.Arrays.fill(auroraPixels, 0);
        float[] r = new float[AURORA_W * AURORA_H], gr = new float[AURORA_W * AURORA_H], b = new float[AURORA_W * AURORA_H], a = new float[AURORA_W * AURORA_H];
        float toTexY = AURORA_H / (float)height;
        for (int ribbon = 0; ribbon < 3; ribbon++) {
            float base = height * (.16f + ribbon * .07f);
            float amp = 10 + ribbon * 5, len = 70 + ribbon * 25;
            double speed = .18 + ribbon * .07;
            float tail = 46 + ribbon * 10;
            int c = colors[ribbon];
            float cr = (c >> 16 & 255) / 255f, cg = (c >> 8 & 255) / 255f, cb = (c & 255) / 255f;
            for (int tx = 0; tx < AURORA_W; tx++) {
                float x = (tx + .5f) * width / AURORA_W;
                double wave = Math.sin(x / len + t * speed + ribbon * 1.7) + .5 * Math.sin(x / (len * .43) - t * speed * 1.6 + ribbon);
                float top = (base + (float)wave * amp) * toTexY;
                float shimmer = .55f + .45f * (float)Math.sin(x / 23.0 + t * .9 + ribbon * 2.1);
                float edge = Math.min(1, Math.min(x, width - x) / (width * .18f));
                float peak = Math.min(1, .10f * strength * shimmer * edge);
                float up = 10 * toTexY, down = tail * toTexY;
                int y0 = Math.max(0, (int)Math.floor(top - up)), y1 = Math.min(AURORA_H - 1, (int)Math.ceil(top + down));
                for (int ty = y0; ty <= y1; ty++) {
                    float yy = ty + .5f;
                    float k = yy < top ? 1 - (top - yy) / up : 1 - (yy - top) / down;
                    if (k <= 0) continue;
                    float alpha = peak * k;
                    int i = ty * AURORA_W + tx;
                    r[i] += cr * alpha; gr[i] += cg * alpha; b[i] += cb * alpha; a[i] += alpha;
                }
            }
        }
        for (int i = 0; i < auroraPixels.length; i++) {
            float alpha = a[i];
            if (alpha <= 0) continue;
            float inv = 1 / alpha;
            int ai = Math.min(255, Math.round(alpha * 255));
            int ri = Math.min(255, Math.round(r[i] * inv * 255)), gi = Math.min(255, Math.round(gr[i] * inv * 255)), bi = Math.min(255, Math.round(b[i] * inv * 255));
            auroraPixels[i] = ai << 24 | ri << 16 | gi << 8 | bi;
        }
    }

    private static KothWallpapers.Wallpaper nebulaWallpaper;

    private static void ensureNebula() {
        int accent = accent();
        var wallpaper = KothWallpapers.current();
        if (pending == null && (!nebulaReady || accent != nebulaAccent || wallpaper != nebulaWallpaper)) {
            int seedAccent = accent;
            pending = CompletableFuture.supplyAsync(() -> paintSky(wallpaper, seedAccent, NEBULA_W, NEBULA_H));
            nebulaAccent = accent;
            nebulaWallpaper = wallpaper;
        }
        if (pending != null && pending.isDone()) {
            int[] pixels = pending.getNow(null);
            pending = null;
            if (pixels == null) return;
            nebulaPixels = pixels;
            upload();
        }
        // The texture can be dropped behind our back (window focus change, resource reload): re-upload from the kept pixels.
        if (nebulaReady && nebulaPixels != null) {
            var textures = MinecraftClient.getInstance().getTextureManager();
            var gpu = nebulaTexture == null ? null : nebulaTexture.getGlTexture();
            if (textures.getTexture(nebulaId) != nebulaTexture || gpu == null || gpu.isClosed()) upload();
        }
    }

    private static void upload() {
        var image = new NativeImage(NEBULA_W, NEBULA_H, false);
        for (int y = 0; y < NEBULA_H; y++)
            for (int x = 0; x < NEBULA_W; x++) image.setColorArgb(x, y, nebulaPixels[y * NEBULA_W + x]);
        // A fresh id each upload: the old texture is released only after the new one is registered.
        var textures = MinecraftClient.getInstance().getTextureManager();
        Identifier previous = nebulaTexture == null ? null : nebulaId;
        nebulaId = Identifier.of("kothclient", "menu/nebula_" + ++nebulaSequence);
        nebulaTexture = new KothUiTexture(() -> "KOTH menu nebula", image);
        textures.registerTexture(nebulaId, nebulaTexture);
        if (previous != null) textures.destroyTexture(previous);
        nebulaReady = true;
    }

    /** Domain-warped value noise, tinted from a deep base toward the accent with a few bright wisps. */
    /**
     * Paints a wallpaper's sky at any size; smaller sizes sample the same noise field, so a preview looks like
     * a shrunken copy of the full wallpaper.
     */
    static int[] paintSky(KothWallpapers.Wallpaper wallpaper, int accent, int width, int height) {
        int[] out = new int[width * height];
        int[] palette = wallpaper.palette(accent);
        int deep = palette[0], mid = palette[1], glow = palette[2];
        double scale = NEBULA_W / (double)width;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                double u = x * scale / 120.0, v = y * scale / 120.0;
                double wx = fbm(u + 3.1, v + 7.7, 4), wy = fbm(u + 11.3, v + 1.9, 4);
                double n = fbm(u + 2.4 * wx, v + 2.4 * wy, 5);
                double wisps = Math.pow(Math.max(0, fbm(u * 2.1 + 5 * wx, v * 2.1 - 3 * wy, 4) - .45) * 1.8, 2);
                float cloud = (float)Math.clamp((n - .32) * 1.7, 0, 1);
                int color = mix(deep, mid, cloud * cloud);
                color = mix(color, glow, (float)Math.clamp(wisps * cloud * .8, 0, .55));
                // Very faint dust so the dark areas aren't flat.
                float dust = (float)(hash(x * 7 + 1, y * 13 + 5) * .035);
                color = mix(color, 0xFFFFFFFF, dust * cloud);
                out[y * width + x] = color;
            }
        }
        return out;
    }

    private static double fbm(double x, double y, int octaves) {
        double sum = 0, amp = .5, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x, y);
            norm += amp;
            x = x * 2.03 + 17.1;
            y = y * 2.03 - 9.4;
            amp *= .5;
        }
        return sum / norm;
    }

    private static double noise(double x, double y) {
        int ix = (int)Math.floor(x), iy = (int)Math.floor(y);
        double fx = x - ix, fy = y - iy;
        double sx = fx * fx * (3 - 2 * fx), sy = fy * fy * (3 - 2 * fy);
        double a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), d = hash(ix + 1, iy + 1);
        return a + (b - a) * sx + (c - a) * sy + (a - b - c + d) * sx * sy;
    }

    private static double hash(int x, int y) {
        int h = x * 374761393 + y * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0x7FFFFFFF) / (double)0x7FFFFFFF;
    }

    private static float[][] stars() {
        var random = new SplittableRandom(0x6B07);
        float[][] stars = new float[150][];
        for (int i = 0; i < stars.length; i++) {
            stars[i] = new float[]{(float)random.nextDouble(), (float)random.nextDouble(), (float)(.2 + .8 * Math.pow(random.nextDouble(), 2)),
                (float)(.6 + random.nextDouble() * 1.8), (float)(random.nextDouble() * Math.PI * 2), (float)random.nextDouble()};
        }
        return stars;
    }

    // ---------------------------------------------------------------- buttons

    /**
     * Eased hover amount (0..1) for a widget. Exponential damping toward the target: interruptible mid-motion,
     * about 160 ms to settle in and a touch slower out. Plays the whisper hover tick when the cursor arrives.
     */
    public static float hover(Object key, boolean hovered) {
        Hover state = hover.computeIfAbsent(key, ignored -> new Hover());
        long now = System.nanoTime();
        float dt = state.last == 0 ? 0 : Math.min(.1f, (now - state.last) / 1e9f);
        state.last = now;
        float rate = hovered ? 20 : 12;
        state.value += ((hovered ? 1 : 0) - state.value) * (1 - (float)Math.exp(-rate * dt));
        if (hovered && !state.was) dev.koth.ui.KothUiSounds.hover();
        state.was = hovered;
        return state.value;
    }

    /** A frosted-glass button plate in the KOTH style; the glow fades in through {@code paint.fadingPanel}. */
    public static void button(DrawContext g, Object key, int x, int y, int w, int h, boolean hovered, boolean focused, boolean active, float opacity) {
        if (w < 2 || h < 2 || opacity <= .01f) return;
        var paint = paint();
        int accent = accent();
        int radius = Math.min(6, h / 2);
        float glow = active ? hover(key, hovered || focused) : 0;
        int base = Math.round(255 * opacity * (active ? 1 : .55f));
        paint.fadingPanel(g, x, y, w, h, radius, 0xB8140E1E, 0x26FFFFFF, base);
        if (glow > .01f) {
            paint.fadingPanel(g, x, y, w, h, radius, alpha(mix(accent, 0xFF140E1E, .62f), .92f), alpha(accent, .85f), Math.round(255 * opacity * glow));
        }
        if (focused && !hovered) paint.fadingPanel(g, x - 1, y - 1, w + 2, h + 2, radius + 1, 0, alpha(accent, .9f), Math.round(200 * opacity));
    }

    /** The slider track and handle in the same style. */
    public static void sliderTrack(DrawContext g, Object key, int x, int y, int w, int h, boolean hovered, float opacity) {
        button(g, key, x, y, w, h, hovered, false, true, opacity);
    }

    public static void sliderHandle(DrawContext g, int x, int y, int w, int h, float opacity) {
        int accent = accent();
        paint().fadingPanel(g, x + 1, y + 2, w - 2, h - 4, 3, mix(accent, 0xFFFFFFFF, .18f), 0x40FFFFFF, Math.round(255 * opacity));
    }

    // ---------------------------------------------------------------- helpers

    public static float ease(double t) {
        t = Math.clamp(t, 0, 1);
        return (float)(1 - Math.pow(1 - t, 3));
    }

    public static float easeBack(double t) {
        t = Math.clamp(t, 0, 1);
        double c = 1.4;
        return (float)(1 + (c + 1) * Math.pow(t - 1, 3) + c * Math.pow(t - 1, 2));
    }

    public static int mix(int a, int b, float amount) { return KothPaint.mix(a, b, amount); }

    public static int alpha(int color, float opacity) {
        return (color & 0xFFFFFF) | Math.round(255 * Math.clamp(opacity, 0, 1)) << 24;
    }
}
