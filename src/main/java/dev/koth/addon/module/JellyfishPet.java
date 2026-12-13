package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/**
 * Cinema-Grade 240FPS Luminous 3D Jellyfish Companion Pet (Photo 6):
 *  - Smooth frame-time dt spring follow (zero 20Hz tick stutter!)
 *  - Translucent pulsing glowing double-layer bell + scalloped luminous rim
 *  - Thick tapered glowing 3D ribbon tentacles + additive golden aura bloom + orbiting spirit orbs
 */
public final class JellyfishPet extends Module {
    private final FloatSetting size = new FloatSetting("Size", 1.05f, 0.5f, 1.8f);
    private final FloatSetting distance = new FloatSetting("Follow Distance", 1.15f, 0.6f, 2.5f);
    private final BoolSetting softGlow = new BoolSetting("Neon Glow", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Jelly Color", new Color(255, 232, 108, 240));
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);

    private double petX, petY, petZ;
    private boolean hasPos = false;
    private long lastFrameNs = 0L;
    private Object lastWorld = null;

    public JellyfishPet() {
        super("Jellyfish Pet", "Ultra-smooth glowing 3D jellyfish companion with pulsing bell & ribbon tentacles.", Category.Visual.ordinal());
        settings.add(size);
        settings.add(distance);
        settings.add(softGlow);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(color);
        settings.add(firstPerson);
        color.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue());
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null) {
            hasPos = false;
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            hasPos = false;
        }

        // Frame-rate independent smooth spring follow aligned to current player pose height
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(mc.player);
        double dist = distance.getValue();
        Vec3d targetPt = pf.headCenter.add(pf.right.multiply(dist)).add(pf.horizBack.multiply(0.35));
        double tx = targetPt.x;
        double ty = targetPt.y + 0.06;
        double tz = targetPt.z;

        long nowNs = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016f : MathHelper.clamp((nowNs - lastFrameNs) / 1_000_000_000f, 0.001f, 0.1f);
        lastFrameNs = nowNs;

        if (!hasPos || Math.hypot(tx - petX, tz - petZ) > 12.0) {
            petX = tx; petY = ty; petZ = tz;
            hasPos = true;
        } else {
            double kXZ = 1.0 - Math.exp(-3.4 * dt);
            double kY = 1.0 - Math.exp(-2.8 * dt);
            petX += (tx - petX) * kXZ;
            petY += (ty - petY) * kY;
            petZ += (tz - petZ) * kXZ;
        }

        if (mc.options.getPerspective().isFirstPerson() && !firstPerson.getValue()) return;

        double tSec = VisualFx.timeSec();
        double t = tSec * 3.2;
        double sc = size.getValue();
        double pulse = Math.sin(t);
        double cx = petX + Math.sin(t * 0.45) * 0.08;
        double cy = petY + Math.sin(t - 0.6) * 0.11;
        double cz = petZ + Math.cos(t * 0.45) * 0.08;

        Color main = rainbow.getValue()
                ? Color.getHSBColor((float) ((tSec * 0.20) % 1.0), 0.78f, 1.0f)
                : UiMath.resolveColor(color.getValue(), themeColor.getValue());
        Color coreWhite = VisualFx.blend(main, Color.WHITE, 0.72f);

        // Wide radiant golden bloom aura behind the jellyfish (Photo 6!)
        if (softGlow.getValue()) {
            VisualFx.drawGlowSprite(event, cx, cy + 0.09 * sc, cz, (float) (0.72 * sc), VisualFx.withAlpha(main, 110), true);
            VisualFx.drawGlowSprite(event, cx, cy + 0.12 * sc, cz, (float) (0.34 * sc), VisualFx.withAlpha(coreWhite, 155), true);
        }

        // 1. Sculpted translucent double-layered glowing dome bell (5 latitude rings x 22 longitudes)
        double rBase = (0.25 + pulse * 0.030) * sc;
        double hDome = (0.23 - pulse * 0.024) * sc;
        int rings = 5, segs = 22;

        for (int r = 0; r < rings; r++) {
            double phi0 = (Math.PI * 0.5) * r / rings;
            double phi1 = (Math.PI * 0.5) * (r + 1) / rings;
            double rad0 = Math.cos(phi0) * rBase;
            double rad1 = Math.cos(phi1) * rBase;
            double y0 = cy + Math.sin(phi0) * hDome;
            double y1 = cy + Math.sin(phi1) * hDome;

            Color c0 = VisualFx.withAlpha(VisualFx.blend(main, coreWhite, (float) r / rings), 105 + r * 24);
            Color c1 = VisualFx.withAlpha(VisualFx.blend(main, coreWhite, (float) (r + 1) / rings), 125 + r * 24);

            for (int i = 0; i < segs; i++) {
                double a0 = (Math.PI * 2.0 * i) / segs;
                double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
                double cos0 = Math.cos(a0), sin0 = Math.sin(a0);
                double cos1 = Math.cos(a1), sin1 = Math.sin(a1);
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        cx + cos0 * rad0, y0, cz + sin0 * rad0,
                        cx + cos1 * rad0, y0, cz + sin1 * rad0,
                        cx + cos1 * rad1, y1, cz + sin1 * rad1,
                        cx + cos0 * rad1, y1, cz + sin0 * rad1,
                        c0, c0, c1, c1, true);
            }
        }
        // Bright additive glowing bell rim
        VisualFx.drawVolumetricRing(event, cx, cy, cz, rBase, 0.024 * sc, 0, 0, segs,
                VisualFx.withAlpha(coreWhite, 240), VisualFx.withAlpha(main, 0), true);

        // 2. 9 Thick flowing tapered 3D ribbon tentacles hanging below the bell (exact Photo 6 look!)
        int tentacleCount = 9;
        int tSegs = 8;
        for (int k = 0; k < tentacleCount; k++) {
            double ang = (Math.PI * 2.0 * k) / tentacleCount + tSec * 0.35;
            double tr = rBase * (k % 2 == 0 ? 0.72 : 0.38);
            double px = cx + Math.cos(ang) * tr;
            double py = cy;
            double pz = cz + Math.sin(ang) * tr;
            double tLen = (k % 2 == 0 ? 0.48 : 0.36) * sc;

            for (int s = 1; s <= tSegs; s++) {
                double u0 = (double) (s - 1) / tSegs;
                double u1 = (double) s / tSegs;
                double wave = Math.sin(t * 1.45 - u1 * 3.4 + k * 0.9) * 0.072 * u1 * sc;
                double nx = cx + Math.cos(ang) * (tr + wave) + Math.sin(ang) * (wave * 0.55);
                double ny = cy - u1 * tLen;
                double nz = cz + Math.sin(ang) * (tr + wave) - Math.cos(ang) * (wave * 0.55);

                double w0 = (0.022 * (1.0 - u0 * 0.72)) * sc;
                double w1 = (0.022 * (1.0 - u1 * 0.72)) * sc;
                Color cA = VisualFx.withAlpha(VisualFx.blend(coreWhite, main, (float) u0), Math.round(215f * (1f - (float) u0 * 0.75f)));
                Color cB = VisualFx.withAlpha(main, Math.round(185f * (1f - (float) u1 * 0.85f)));
                VisualFx.drawGlowRibbon3D(event, px, py, pz, nx, ny, nz, w0, w1, cA, cB, true);
                px = nx; py = ny; pz = nz;
            }
        }

        // 3. 4 luminous orbiting micro-orbs with soft additive bloom (Photo 6!)
        for (int o = 0; o < 4; o++) {
            double oa = t * 0.92 + o * (Math.PI * 0.5);
            double ox = cx + Math.cos(oa) * (rBase * 1.42);
            double oy = cy - 0.08 * sc + Math.sin(t * 1.3 + o * 1.8) * 0.14 * sc;
            double oz = cz + Math.sin(oa) * (rBase * 1.42);
            VisualFx.drawGlowSprite(event, ox, oy, oz, (float) (0.16 * sc), VisualFx.withAlpha(main, 145), true);
            VisualFx.drawGlowSprite(event, ox, oy, oz, (float) (0.068 * sc), new Color(255, 255, 255, 245), true);
        }
    }

    @Override
    public void onDisable() {
        hasPos = false;
        lastWorld = null;
    }
}
