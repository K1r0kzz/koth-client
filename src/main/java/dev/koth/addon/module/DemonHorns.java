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
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/**
 * Sculpted 3D curved Demon / Oni / Dragon / Void Crystal Horns smoothly tracking full 3D PoseFrame head!
 * Works seamlessly while standing, sneaking, jumping, crawling/lying, swimming, elytra gliding & sleeping.
 */
public final class DemonHorns extends Module {
    private final EnumSetting style = addEnum("Style", "Crimson Oni", new String[]{"Crimson Oni", "Void Crystal", "Golden Dragon", "Frost Demon", "Cyber Neon", "Theme"});
    private final FloatSetting scale = new FloatSetting("Scale", 1.0f, 0.5f, 1.8f);
    private final BoolSetting glowTips = new BoolSetting("Glowing Tips", true);
    private final BoolSetting runeVeins = new BoolSetting("Rune Glow", true);
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", true);
    private final ColorSetting customColor = new ColorSetting("Custom Color", new Color(255, 58, 82, 250));

    public DemonHorns() {
        super("Demon Horns", "Sculpted 3D curved oni/dragon horns mounted smoothly to your head with glowing rune veins & tips.", Category.Visual.ordinal());
        settings.add(scale);
        settings.add(glowTips);
        settings.add(runeVeins);
        settings.add(firstPerson);
        settings.add(otherPlayers);
        settings.add(customColor);
        customColor.visibleWhen(v -> "Theme".equals(style.getValue()));
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || mc.options == null) return;
        boolean isFirst = mc.options.getPerspective().isFirstPerson();
        double tSec = VisualFx.timeSec();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) {
                if (isFirst && !firstPerson.getValue()) continue;
            } else {
                if (!otherPlayers.getValue() || player.isRemoved()) continue;
                if (mc.player.squaredDistanceTo(player) > 48.0 * 48.0) continue;
            }
            renderHorns(event, player, tSec);
        }
    }

    private void renderHorns(Render3DEvent event, PlayerEntity player, double tSec) {
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        Vec3d pivot = pf.neck;
        Vec3d rAx = pf.headRight;
        Vec3d uAx = pf.headUp;
        Vec3d fAx = pf.headFwd;

        double rx = rAx.x, ry = rAx.y, rz = rAx.z;
        double ux = uAx.x, uy = uAx.y, uz = uAx.z;
        double fx = fAx.x, fy = fAx.y, fz = fAx.z;

        Color[] pal = resolvePalette(tSec);
        Color baseDark = pal[0];
        Color midCol = pal[1];
        Color glowTip = pal[2];
        double sc = scale.getValue();

        int segs = 7;
        int sides = 6;
        for (int side = -1; side <= 1; side += 2) {
            double[] cx = new double[segs + 1];
            double[] cyArr = new double[segs + 1];
            double[] cz = new double[segs + 1];
            double[] rad = new double[segs + 1];

            for (int i = 0; i <= segs; i++) {
                double u = (double) i / segs;
                double localR = side * (0.175 + 0.175 * Math.pow(u, 0.85) - 0.045 * Math.pow(u, 2.4)) * sc;
                double localU = (0.375 + 0.36 * Math.pow(u, 1.12)) * sc;
                double localF = (0.065 - 0.12 * Math.sin(u * Math.PI * 0.85) + 0.18 * Math.pow(u, 2.0)) * sc;

                cx[i] = pivot.x + rx * localR + ux * localU + fx * localF;
                cyArr[i] = pivot.y + ry * localR + uy * localU + fy * localF;
                cz[i] = pivot.z + rz * localR + uz * localU + fz * localF;
                rad[i] = (0.062 * Math.pow(1.0 - u, 0.82) + 0.005) * sc;
            }

            for (int i = 0; i < segs; i++) {
                float u0 = (float) i / segs;
                float u1 = (float) (i + 1) / segs;
                double dx = cx[i + 1] - cx[i], dy = cyArr[i + 1] - cyArr[i], dz = cz[i + 1] - cz[i];
                double dl = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dl < 1e-6) continue;
                dx /= dl; dy /= dl; dz /= dl;

                double ax = dy * fz - dz * fy, ay = dz * fx - dx * fz, az = dx * fy - dy * fx;
                double al = Math.sqrt(ax * ax + ay * ay + az * az);
                if (al < 1e-5) { ax = rx; ay = ry; az = rz; al = 1.0; }
                ax /= al; ay /= al; az /= al;
                double bx = dy * az - dz * ay, by = dz * ax - dx * az, bz = dx * ay - dy * ax;

                Color c0 = u0 < 0.55f ? VisualFx.blend(baseDark, midCol, u0 / 0.55f) : VisualFx.blend(midCol, glowTip, (u0 - 0.55f) / 0.45f);
                Color c1 = u1 < 0.55f ? VisualFx.blend(baseDark, midCol, u1 / 0.55f) : VisualFx.blend(midCol, glowTip, (u1 - 0.55f) / 0.45f);

                for (int s = 0; s < sides; s++) {
                    double a0 = (Math.PI * 2.0 * s) / sides;
                    double a1 = (Math.PI * 2.0 * (s + 1)) / sides;
                    double ca0 = Math.cos(a0), sa0 = Math.sin(a0);
                    double ca1 = Math.cos(a1), sa1 = Math.sin(a1);

                    double p0x = cx[i] + (ax * ca0 + bx * sa0) * rad[i];
                    double p0y = cyArr[i] + (ay * ca0 + by * sa0) * rad[i];
                    double p0z = cz[i] + (az * ca0 + bz * sa0) * rad[i];

                    double p1x = cx[i] + (ax * ca1 + bx * sa1) * rad[i];
                    double p1y = cyArr[i] + (ay * ca1 + by * sa1) * rad[i];
                    double p1z = cz[i] + (az * ca1 + bz * sa1) * rad[i];

                    double q1x = cx[i + 1] + (ax * ca1 + bx * sa1) * rad[i + 1];
                    double q1y = cyArr[i + 1] + (ay * ca1 + by * sa1) * rad[i + 1];
                    double q1z = cz[i + 1] + (az * ca1 + bz * sa1) * rad[i + 1];

                    double q0x = cx[i + 1] + (ax * ca0 + bx * sa0) * rad[i + 1];
                    double q0y = cyArr[i + 1] + (ay * ca0 + by * sa0) * rad[i + 1];
                    double q0z = cz[i + 1] + (az * ca0 + bz * sa0) * rad[i + 1];

                    float facet = (s == 0 || s == 1) ? 1.0f : ((s == 2 || s == 5) ? 0.78f : 0.58f);
                    Color fc0 = shade(c0, facet);
                    Color fc1 = shade(c1, facet);

                    ShapeRenderer.drawSolidQuad3D(event.context, event.renderer,
                            p0x, p0y, p0z, p1x, p1y, p1z, q1x, q1y, q1z, q0x, q0y, q0z,
                            fc0, fc0, fc1, fc1, true);
                }

                if (runeVeins.getValue() && i >= 1) {
                    float pulse = 0.72f + 0.28f * (float) Math.sin(tSec * 5.0 - i * 0.7);
                    VisualFx.drawGlowRibbon3D(event, cx[i], cyArr[i], cz[i], cx[i + 1], cyArr[i + 1], cz[i + 1],
                            0.016 * sc * (0.6 + 0.5 * u0), 0.016 * sc * (0.6 + 0.5 * u1),
                            VisualFx.withAlpha(glowTip, Math.round(165 * pulse * u0)),
                            VisualFx.withAlpha(VisualFx.blend(glowTip, Color.WHITE, 0.45f), Math.round(215 * pulse * u1)), true);
                }
            }

            if (glowTips.getValue()) {
                float pulse = 0.85f + 0.15f * (float) Math.sin(tSec * 6.0 + side);
                VisualFx.drawGlowSprite(event, cx[segs], cyArr[segs], cz[segs], (float) (0.14 * sc * pulse), VisualFx.withAlpha(glowTip, 185));
                VisualFx.drawGlowSprite(event, cx[segs], cyArr[segs], cz[segs], (float) (0.052 * sc * pulse), new Color(255, 255, 255, 248));
            }
        }
    }

    private static Color shade(Color c, float mul) {
        return new Color(
                MathHelper.clamp(Math.round(c.getRed() * mul), 0, 255),
                MathHelper.clamp(Math.round(c.getGreen() * mul), 0, 255),
                MathHelper.clamp(Math.round(c.getBlue() * mul), 0, 255),
                255
        );
    }

    private Color[] resolvePalette(double tSec) {
        String st = style.getValue();
        if ("Void Crystal".equals(st)) {
            return new Color[]{new Color(26, 12, 48), new Color(115, 42, 215), new Color(215, 130, 255)};
        }
        if ("Golden Dragon".equals(st)) {
            return new Color[]{new Color(95, 58, 12), new Color(235, 178, 42), new Color(255, 242, 165)};
        }
        if ("Frost Demon".equals(st)) {
            return new Color[]{new Color(18, 48, 86), new Color(72, 195, 255), new Color(215, 248, 255)};
        }
        if ("Cyber Neon".equals(st)) {
            float wave = (float) (Math.sin(tSec * 2.5) * 0.5 + 0.5);
            Color glow = VisualFx.blend(new Color(42, 245, 255), new Color(255, 65, 215), wave);
            return new Color[]{new Color(18, 22, 34), new Color(55, 68, 110), glow};
        }
        if ("Theme".equals(st)) {
            Color c = UiMath.resolveColor(customColor.getValue(), true);
            return new Color[]{c.darker().darker(), c, VisualFx.blend(c, Color.WHITE, 0.55f)};
        }
        return new Color[]{new Color(28, 14, 18), new Color(178, 24, 38), new Color(255, 110, 62)};
    }
}
