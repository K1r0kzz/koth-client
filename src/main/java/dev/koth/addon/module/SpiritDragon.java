package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/**
 * Miniature luminous 3D Celestial Spirit Dragon / KothVisuals Serpent coiling gracefully around you at 240 FPS!
 * Features an articulated 24-segment glowing ribbon body, luminous dorsal fins, sculpted horned dragon head,
 * flowing whiskers, and shimmering stardust wake.
 */
public final class SpiritDragon extends Module {
    private final EnumSetting style = addEnum("Style", "Celestial Cyan", new String[]{"Celestial Cyan", "Imperial Gold", "Sakura Spirit", "Void Amethyst", "Crimson Ember", "Rainbow", "Theme"});
    private final FloatSetting scale = new FloatSetting("Scale", 1.0f, 0.5f, 1.8f);
    private final FloatSetting orbitRadius = new FloatSetting("Orbit Radius", 1.35f, 0.75f, 2.6f);
    private final FloatSetting speed = new FloatSetting("Swim Speed", 1.25f, 0.3f, 3.0f);
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final ColorSetting customColor = new ColorSetting("Custom Color", new Color(95, 225, 255, 245));

    private double anchorX, anchorY, anchorZ;
    private boolean initialized = false;
    private long lastFrameNs = 0L;
    private Object lastWorld = null;

    public SpiritDragon() {
        super("Spirit Dragon", "Luminous 3D celestial spirit dragon coiling smoothly around you with glowing fins & whiskers.", Category.Visual.ordinal());
        settings.add(scale);
        settings.add(orbitRadius);
        settings.add(speed);
        settings.add(firstPerson);
        settings.add(customColor);
        customColor.visibleWhen(v -> "Theme".equals(style.getValue()));
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || mc.options == null) {
            initialized = false;
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            initialized = false;
        }
        if (mc.options.getPerspective().isFirstPerson() && !firstPerson.getValue()) return;

        PlayerEntity player = mc.player;
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        Vec3d target = pf.pelvis.add(0.0, pf.smoothHeight * 0.32, 0.0);
        long nowNs = System.nanoTime();
        double dt = (lastFrameNs == 0L) ? 0.016 : Math.min(0.05, (nowNs - lastFrameNs) * 1e-9);
        lastFrameNs = nowNs;

        if (!initialized || target.squaredDistanceTo(anchorX, anchorY, anchorZ) > 64.0) {
            anchorX = target.x;
            anchorY = target.y;
            anchorZ = target.z;
            initialized = true;
        } else {
            double k = 1.0 - Math.exp(-5.8 * dt);
            anchorX += (target.x - anchorX) * k;
            anchorY += (target.y - anchorY) * k;
            anchorZ += (target.z - anchorZ) * k;
        }

        double tSec = VisualFx.timeSec();
        double t = tSec * 1.8 * speed.getValue();
        double sc = scale.getValue();
        double rad = orbitRadius.getValue();
        int segs = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 16 : 24;

        Color[] pal = resolvePalette(tSec);
        Color primary = pal[0];
        Color secondary = pal[1];
        Color hotWhite = VisualFx.blend(primary, Color.WHITE, 0.72f);

        // Compute smooth figure-8 helical spine positions from head (i=0) to tail tip (i=segs)
        double[] sx = new double[segs + 1];
        double[] sy = new double[segs + 1];
        double[] sz = new double[segs + 1];
        double yAmp = 0.44 * (1.0 - pf.leanFactor * 0.35);
        for (int i = 0; i <= segs; i++) {
            double lag = i * 0.135;
            double ang = t - lag;
            double rWave = rad * (1.0 + 0.18 * Math.sin(ang * 2.0));
            sx[i] = anchorX + Math.cos(ang) * rWave;
            sz[i] = anchorZ + Math.sin(ang) * rWave;
            sy[i] = anchorY + Math.sin(ang * 1.5) * yAmp + Math.cos(ang * 3.0) * 0.10;
        }

        // 1. Render glowing articulated dragon body (outer plasma aura + vibrant mid sheath + white-hot spine!)
        for (int i = 0; i < segs; i++) {
            float u0 = (float) i / segs;
            float u1 = (float) (i + 1) / segs;
            double thick0 = Math.sin(Math.pow(1.0 - u0, 0.72) * Math.PI * 0.85 + 0.15) * (1.0 - u0 * 0.82);
            double thick1 = Math.sin(Math.pow(1.0 - u1, 0.72) * Math.PI * 0.85 + 0.15) * (1.0 - u1 * 0.82);

            Color c0 = VisualFx.blend(primary, secondary, u0);
            Color c1 = VisualFx.blend(primary, secondary, u1);
            Color w0 = VisualFx.withAlpha(VisualFx.blend(c0, Color.WHITE, 0.65f), Math.round(245f * (1f - u0 * 0.55f)));
            Color w1 = VisualFx.withAlpha(VisualFx.blend(c1, Color.WHITE, 0.65f), Math.round(245f * (1f - u1 * 0.55f)));

            // Wide translucent spirit aura sheath
            VisualFx.drawGlowRibbon3D(event, sx[i], sy[i], sz[i], sx[i + 1], sy[i + 1], sz[i + 1],
                    0.135 * sc * thick0, 0.135 * sc * thick1,
                    VisualFx.withAlpha(c0, Math.round(135f * (1f - u0 * 0.5f))),
                    VisualFx.withAlpha(c1, Math.round(135f * (1f - u1 * 0.5f))), true);
            // White-hot luminous core spine
            VisualFx.drawGlowRibbon3D(event, sx[i], sy[i], sz[i], sx[i + 1], sy[i + 1], sz[i + 1],
                    0.048 * sc * thick0, 0.048 * sc * thick1, w0, w1, true);

            // Luminous flowing dorsal crest fins along the upper back
            if (i >= 1 && i <= segs - 3 && i % 2 == 0) {
                double finH = (0.14 + 0.05 * Math.sin(t * 4.0 - i)) * sc * (1.0 - u0 * 0.75);
                ShapeRenderer.drawGlowTri3D(event.context, event.renderer,
                        sx[i], sy[i], sz[i],
                        sx[i + 1], sy[i + 1], sz[i + 1],
                        (sx[i] + sx[i + 1]) * 0.5, (sy[i] + sy[i + 1]) * 0.5 + finH, (sz[i] + sz[i + 1]) * 0.5,
                        VisualFx.withAlpha(c0, 195), VisualFx.withAlpha(c1, 165), VisualFx.withAlpha(hotWhite, 220), true);
            }

            // Shimmering stardust sparkle droplets trailing off the tail
            if (i % 5 == 4) {
                float tw = 0.55f + 0.45f * (float) Math.sin(tSec * 8.0 + i * 1.9);
                VisualFx.drawGlowSprite(event, sx[i], sy[i], sz[i], (float) (0.10 * sc * (1.0 - u0 * 0.5) * tw),
                        VisualFx.withAlpha(c0, Math.round(160 * tw)));
            }
        }

        // 2. Sculpted luminous Dragon Head (forward vector from seg[1] -> seg[0])
        double fx = sx[0] - sx[1], fy = sy[0] - sy[1], fz = sz[0] - sz[1];
        double fl = Math.sqrt(fx * fx + fy * fy + fz * fz);
        if (fl > 1e-5) {
            fx /= fl; fy /= fl; fz /= fl;
            // Lateral right vector = normalize(cross(fwd, up))
            double rx = -fz, rz = fx;
            double rl = Math.hypot(rx, rz);
            if (rl > 1e-5) { rx /= rl; rz /= rl; } else { rx = 1; rz = 0; }

            // Faceted glowing dragon snout & crown crystal
            VisualFx.drawOrientedShard(event, sx[1], sy[1], sz[1], fx, fy, fz, 0.30 * sc, 0.075 * sc,
                    VisualFx.withAlpha(primary, 235), VisualFx.withAlpha(hotWhite, 250), true);

            // Twin swept-back glowing horns + flowing oriental dragon whiskers!
            for (int side = -1; side <= 1; side += 2) {
                double hx0 = sx[0] + rx * side * 0.045 * sc;
                double hy0 = sy[0] + 0.04 * sc;
                double hz0 = sz[0] + rz * side * 0.045 * sc;
                double hx1 = hx0 - fx * 0.16 * sc + rx * side * 0.08 * sc;
                double hy1 = hy0 + 0.11 * sc;
                double hz1 = hz0 - fz * 0.16 * sc + rz * side * 0.08 * sc;
                VisualFx.drawGlowRibbon3D(event, hx0, hy0, hz0, hx1, hy1, hz1,
                        0.022 * sc, 0.006 * sc, Color.WHITE, VisualFx.withAlpha(secondary, 220), true);

                // Flowing dragon whisker
                double wx0 = sx[0] + fx * 0.08 * sc + rx * side * 0.045 * sc;
                double wy0 = sy[0] - 0.01 * sc;
                double wz0 = sz[0] + fz * 0.08 * sc + rz * side * 0.045 * sc;
                double waveW = Math.sin(t * 5.0 + side) * 0.06 * sc;
                double wx1 = wx0 - fx * 0.22 * sc + rx * side * 0.16 * sc;
                double wy1 = wy0 + waveW;
                double wz1 = wz0 - fz * 0.22 * sc + rz * side * 0.16 * sc;
                VisualFx.drawGlowRibbon3D(event, wx0, wy0, wz0, wx1, wy1, wz1,
                        0.012 * sc, 0.003 * sc, VisualFx.withAlpha(hotWhite, 225), VisualFx.withAlpha(primary, 0), true);

                // Blazing dragon eye glint
                VisualFx.drawGlowSprite(event,
                        sx[0] + fx * 0.05 * sc + rx * side * 0.052 * sc,
                        sy[0] + 0.015 * sc,
                        sz[0] + fz * 0.05 * sc + rz * side * 0.052 * sc,
                        (float) (0.045 * sc), new Color(255, 255, 255, 255));
            }
        }

        // Radiant dragon head aura bloom
        VisualFx.drawGlowSprite(event, sx[0], sy[0], sz[0], (float) (0.34 * sc), VisualFx.withAlpha(primary, 145));
        VisualFx.drawGlowSprite(event, sx[0], sy[0], sz[0], (float) (0.12 * sc), new Color(255, 255, 255, 240));
    }

    private Color[] resolvePalette(double tSec) {
        String st = style.getValue();
        if ("Rainbow".equals(st)) {
            float h = (float) ((tSec * 0.24) % 1.0);
            return new Color[]{Color.getHSBColor(h, 0.85f, 1.0f), Color.getHSBColor((h + 0.22f) % 1f, 0.88f, 1.0f)};
        }
        if ("Imperial Gold".equals(st)) return new Color[]{new Color(255, 215, 92), new Color(255, 118, 35)};
        if ("Sakura Spirit".equals(st)) return new Color[]{new Color(255, 148, 212), new Color(185, 115, 255)};
        if ("Void Amethyst".equals(st)) return new Color[]{new Color(185, 88, 255), new Color(92, 55, 255)};
        if ("Crimson Ember".equals(st)) return new Color[]{new Color(255, 72, 68), new Color(255, 178, 52)};
        if ("Theme".equals(st)) {
            Color c = UiMath.resolveColor(customColor.getValue(), true);
            return new Color[]{c, VisualFx.blend(c, Color.WHITE, 0.45f)};
        }
        return new Color[]{new Color(78, 232, 255), new Color(125, 138, 255)};
    }

    @Override
    public void onDisable() {
        initialized = false;
        lastWorld = null;
        lastFrameNs = 0L;
    }
}
