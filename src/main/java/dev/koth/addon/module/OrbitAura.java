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
 * Floating translucent rotating 3D Energy Cube Aura with inner tesseract core (Photo 9)
 * & Orbiting Luminous Star Orbs with volumetric plasma trails (Photo 1).
 */
public final class OrbitAura extends Module {
    private final EnumSetting mode = addEnum("Mode", "Both", new String[]{"Both", "Glow Cube", "Star Orbs"});
    private final FloatSetting scale = new FloatSetting("Scale", 1.0f, 0.5f, 2.0f);
    private final FloatSetting speed = new FloatSetting("Speed", 1.2f, 0.2f, 3.5f);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Color", new Color(155, 195, 255, 225));
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);

    private static final int[][] CUBE_EDGES = {
            {0, 1}, {1, 2}, {2, 3}, {3, 0},
            {4, 5}, {5, 6}, {6, 7}, {7, 4},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };
    private static final int[][] CUBE_FACES = {
            {0, 1, 2, 3}, {4, 5, 6, 7},
            {0, 1, 5, 4}, {2, 3, 7, 6},
            {1, 2, 6, 5}, {3, 0, 4, 7}
    };

    public OrbitAura() {
        super("Orbit Aura", "Translucent rotating 3D energy cube with glowing core & orbiting spirit orbs.", Category.Visual.ordinal());
        settings.add(scale);
        settings.add(speed);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(color);
        settings.add(firstPerson);
        color.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue());
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || mc.options == null) return;
        if (mc.options.getPerspective().isFirstPerson() && !firstPerson.getValue()) return;

        PlayerEntity player = mc.player;
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        double tSec = VisualFx.timeSec();
        double t = tSec * 1.8 * speed.getValue();
        double sc = scale.getValue();
        String m = mode.getValue();

        Color main = rainbow.getValue()
                ? Color.getHSBColor((float) ((tSec * 0.25) % 1.0), 0.78f, 1.0f)
                : UiMath.resolveColor(color.getValue(), themeColor.getValue());

        if ("Glow Cube".equals(m) || "Both".equals(m)) {
            drawFloatingCube(event, pf, t, sc, main);
        }
        if ("Star Orbs".equals(m) || "Both".equals(m)) {
            drawOrbitingOrbs(event, pf, t, sc, main);
        }
    }

    /** Translucent glowing rotating glass cube + inner counter-rotating core hovering smoothly behind shoulder. */
    private void drawFloatingCube(Render3DEvent event, VisualFx.PoseFrame pf, double t, double sc, Color main) {
        Vec3d c = pf.shoulder
                .add(pf.torsoBack.multiply(0.36 * sc))
                .add(pf.right.multiply(0.28 * sc))
                .add(0.0, Math.sin(t * 1.4) * 0.06, 0.0);
        double cx = c.x, cy = c.y, cz = c.z;

        // Outer glass cube with glowing additive ribbon edges
        double[][] v = buildCubeVerts(cx, cy, cz, 0.23 * sc, t * 0.9, t * 1.25, t * 0.6);
        Color faceFill = VisualFx.withAlpha(main, 42);
        Color edgeOuter = VisualFx.withAlpha(main, 165);
        Color edgeCore = VisualFx.withAlpha(VisualFx.blend(main, Color.WHITE, 0.72f), 250);

        for (int[] f : CUBE_FACES) {
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    v[f[0]][0], v[f[0]][1], v[f[0]][2],
                    v[f[1]][0], v[f[1]][1], v[f[1]][2],
                    v[f[2]][0], v[f[2]][1], v[f[2]][2],
                    v[f[3]][0], v[f[3]][1], v[f[3]][2],
                    faceFill, faceFill, faceFill, faceFill, true);
        }
        for (int[] e : CUBE_EDGES) {
            VisualFx.drawGlowRibbon3D(event,
                    v[e[0]][0], v[e[0]][1], v[e[0]][2],
                    v[e[1]][0], v[e[1]][1], v[e[1]][2],
                    0.018 * sc, 0.018 * sc, edgeOuter, edgeOuter, true);
            VisualFx.drawGlowRibbon3D(event,
                    v[e[0]][0], v[e[0]][1], v[e[0]][2],
                    v[e[1]][0], v[e[1]][1], v[e[1]][2],
                    0.0075 * sc, 0.0075 * sc, edgeCore, edgeCore, true);
        }

        // Counter-rotating inner holographic core cube!
        double[][] inner = buildCubeVerts(cx, cy, cz, 0.105 * sc, -t * 1.45, -t * 1.05, t * 1.2);
        Color innerCol = VisualFx.withAlpha(Color.WHITE, 235);
        for (int[] e : CUBE_EDGES) {
            VisualFx.drawGlowRibbon3D(event,
                    inner[e[0]][0], inner[e[0]][1], inner[e[0]][2],
                    inner[e[1]][0], inner[e[1]][1], inner[e[1]][2],
                    0.008 * sc, 0.008 * sc, innerCol, innerCol, true);
        }

        // Dual-layer radiant core bloom
        VisualFx.drawGlowSprite(event, cx, cy, cz, (float) (0.56 * sc), VisualFx.withAlpha(main, 95));
        VisualFx.drawGlowSprite(event, cx, cy, cz, (float) (0.18 * sc), new Color(255, 255, 255, 215));
    }

    private static double[][] buildCubeVerts(double cx, double cy, double cz, double half, double ax, double ay, double az) {
        double cxA = Math.cos(ax), sxA = Math.sin(ax);
        double cyA = Math.cos(ay), syA = Math.sin(ay);
        double czA = Math.cos(az), szA = Math.sin(az);
        double[][] v = new double[8][3];
        int idx = 0;
        for (int s1 = -1; s1 <= 1; s1 += 2) {
            double[][] ring = {{-1, s1, -1}, {1, s1, -1}, {1, s1, 1}, {-1, s1, 1}};
            for (double[] pt : ring) {
                double x = pt[0] * half, y = pt[1] * half, z = pt[2] * half;
                double y1 = y * cxA - z * sxA, z1 = y * sxA + z * cxA;
                double x2 = x * cyA + z1 * syA, z2 = -x * syA + z1 * cyA;
                double x3 = x2 * czA - y1 * szA, y3 = x2 * szA + y1 * czA;
                v[idx][0] = cx + x3; v[idx][1] = cy + y3; v[idx][2] = cz + z2;
                idx++;
            }
        }
        return v;
    }

    /** Luminous cyan/gold spirit orbs orbiting smoothly around the player's current torso center. */
    private void drawOrbitingOrbs(Render3DEvent event, VisualFx.PoseFrame pf, double t, double sc, Color main) {
        Vec3d center = pf.pelvis.add(pf.torsoUp.multiply(0.24));
        int count = 4;
        for (int k = 0; k < count; k++) {
            double dir = (k % 2 == 0) ? 1.0 : -1.0;
            double baseAng = t * (k % 2 == 0 ? 1.35 : -1.15) + k * (Math.PI * 2.0 / count);
            double r = (0.68 + (k % 2) * 0.16) * sc;
            double tilt = (k % 2 == 0 ? 0.34 : -0.30) * (1.0 - pf.leanFactor * 0.45);
            Color oc = (k % 2 == 0) ? new Color(82, 228, 255) : new Color(255, 215, 102);
            if (rainbow.getValue() || themeColor.getValue()) oc = main;

            double ox = center.x + Math.cos(baseAng) * r;
            double oy = center.y + Math.sin(baseAng) * tilt + Math.sin(t + k * 1.7) * 0.14;
            double oz = center.z + Math.sin(baseAng) * r;

            double px = ox, py = oy, pz = oz;
            int tailSegs = 10;
            for (int s = 1; s <= tailSegs; s++) {
                double aPrev = baseAng - dir * s * 0.11;
                double nx = center.x + Math.cos(aPrev) * r;
                double ny = center.y + Math.sin(aPrev) * tilt + Math.sin(t - s * 0.06 + k * 1.7) * 0.14;
                double nz = center.z + Math.sin(aPrev) * r;
                float tfA = 1f - (s - 1) / (float) tailSegs;
                float tfB = 1f - s / (float) tailSegs;
                VisualFx.drawGlowRibbon3D(event, px, py, pz, nx, ny, nz,
                        0.032 * sc * tfA, 0.032 * sc * tfB,
                        VisualFx.withAlpha(oc, Math.round(215 * tfA)),
                        VisualFx.withAlpha(oc, Math.round(215 * tfB)), true);
                px = nx; py = ny; pz = nz;
            }
            VisualFx.drawGlowSprite(event, ox, oy, oz, (float) (0.20 * sc), VisualFx.withAlpha(oc, 175));
            VisualFx.drawGlowSprite(event, ox, oy, oz, (float) (0.072 * sc), new Color(255, 255, 255, 250));
        }
    }
}
