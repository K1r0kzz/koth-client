package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/**
 * Cinema-Grade Royal 3D Gold Crown:
 *  - Full 3D PoseFrame head alignment (tracks standing, sneaking, jumping, crawling, swimming, elytra, sleeping!)
 *  - Solid beveled metallic gold wall + specular top crest + glowing pearl finials + faceted jewels
 */
public final class Crown extends Module {
    private final EnumSetting style = addEnum("Style", "Royal Gold", new String[]{"Royal Gold", "Imperial", "Valkyrie", "Ice Tiara"});
    private final IntSetting points = new IntSetting("Points", 6, 4, 10);
    private final FloatSetting radius = new FloatSetting("Radius", 0.34f, 0.22f, 0.72f);
    private final FloatSetting height = new FloatSetting("Height", 0.24f, 0.12f, 0.50f);
    private final FloatSetting yOffset = new FloatSetting("Y Offset", 0.08f, -0.05f, 0.45f);
    private final FloatSetting spinSpeed = new FloatSetting("Spin Speed", 0.40f, 0.0f, 4.0f);
    private final FloatSetting bobAmount = new FloatSetting("Hover Bob", 0.028f, 0.0f, 0.14f);
    private final BoolSetting pearlsAndGems = new BoolSetting("Pearls & Gems", true);
    private final BoolSetting softGlow = new BoolSetting("Soft Glow", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting goldColor = new ColorSetting("Crown Color", new Color(255, 208, 66, 255));
    private final BoolSetting throughWalls = new BoolSetting("Through Walls", false);
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", true);

    private static final Color[] ROYAL_GEMS = {
            new Color(255, 56, 92, 255),
            new Color(56, 238, 165, 255),
            new Color(72, 198, 255, 255)
    };

    public Crown() {
        super("Crown", "Sculpted metallic 3D royal crown with glowing pearl finials, faceted jewels & additive aura.", Category.Visual.ordinal());
        settings.add(points);
        settings.add(radius);
        settings.add(height);
        settings.add(yOffset);
        settings.add(spinSpeed);
        settings.add(bobAmount);
        settings.add(pearlsAndGems);
        settings.add(softGlow);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(goldColor);
        settings.add(throughWalls);
        settings.add(firstPerson);
        settings.add(otherPlayers);
        goldColor.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue());
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || mc.options == null) return;
        boolean isFirst = mc.options.getPerspective().isFirstPerson();
        double tSec = VisualFx.timeSec();
        boolean depthTest = !throughWalls.getValue();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) {
                if (isFirst && !firstPerson.getValue()) continue;
            } else {
                if (!otherPlayers.getValue() || player.isRemoved()) continue;
                if (mc.player.squaredDistanceTo(player) > 48.0 * 48.0) continue;
            }
            renderCrown(event, player, tSec, depthTest);
        }
    }

    private static Vec3d ringPt(Vec3d base, Vec3d axA, Vec3d axB, Vec3d axU, double rad, double ang, double up) {
        double c = Math.cos(ang), s = Math.sin(ang);
        return new Vec3d(
                base.x + (axA.x * c + axB.x * s) * rad + axU.x * up,
                base.y + (axA.y * c + axB.y * s) * rad + axU.y * up,
                base.z + (axA.z * c + axB.z * s) * rad + axU.z * up
        );
    }

    private void renderCrown(Render3DEvent event, PlayerEntity player, double tSec, boolean depthTest) {
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        double bob = Math.sin(tSec * 3.2 + player.getId()) * bobAmount.getValue();
        Vec3d axA = pf.hatRight;
        Vec3d axB = pf.hatFwd;
        Vec3d axU = pf.hatUp;
        Vec3d base = pf.headTop.add(axU.multiply(yOffset.getValue() + bob));

        double r = radius.getValue();
        double h = height.getValue();
        int n = Math.max(4, points.getValue());
        double spin = tSec * 0.85 * spinSpeed.getValue();
        String st = style.getValue();

        Color main = resolveMainColor(tSec, st);
        Color darkGold = new Color(
                Math.max(0, (int) (main.getRed() * 0.64f)),
                Math.max(0, (int) (main.getGreen() * 0.56f)),
                Math.max(0, (int) (main.getBlue() * 0.38f)), 250);
        Color midGold = VisualFx.withAlpha(main, 250);
        Color brightGold = VisualFx.withAlpha(VisualFx.blend(main, Color.WHITE, 0.45f), 252);
        Color rimWhite = VisualFx.withAlpha(VisualFx.blend(main, Color.WHITE, 0.78f), 255);
        Color velvet = "Ice Tiara".equals(st) ? new Color(65, 165, 255, 145) : new Color(165, 20, 44, 175);

        double bandH = h * ("Imperial".equals(st) ? 0.44 : ("Ice Tiara".equals(st) ? 0.28 : 0.36));
        double flare = r * ("Valkyrie".equals(st) ? 1.24 : ("Ice Tiara".equals(st) ? 1.08 : 1.14));
        int sub = 4;
        int totalSegs = n * sub;

        if (softGlow.getValue()) {
            Vec3d gc = base.add(axU.multiply(h * 0.52));
            VisualFx.drawGlowSprite(event, gc.x, gc.y, gc.z, (float) (r * 2.2), VisualFx.withAlpha(main, 72), depthTest);
        }

        double rInner = r * 0.87;
        Vec3d capApex = base.add(axU.multiply(bandH * 1.18));
        for (int s = 0; s < totalSegs; s++) {
            double a0 = spin + (Math.PI * 2.0 * s) / totalSegs;
            double a1 = spin + (Math.PI * 2.0 * (s + 1)) / totalSegs;
            float f0 = (float) (s % sub) / sub;
            float f1 = (float) ((s % sub) + 1) / sub;

            double peakCurve0 = Math.pow(Math.abs(f0 - 0.5) * 2.0, "Valkyrie".equals(st) ? 1.38 : 1.85);
            double peakCurve1 = Math.pow(Math.abs(f1 - 0.5) * 2.0, "Valkyrie".equals(st) ? 1.38 : 1.85);
            double top0 = bandH + (h - bandH) * (1.0 - peakCurve0);
            double top1 = bandH + (h - bandH) * (1.0 - peakCurve1);

            double rTop0 = r + (flare - r) * (1.0 - peakCurve0);
            double rTop1 = r + (flare - r) * (1.0 - peakCurve1);

            float sheen0 = 0.5f + 0.5f * (float) Math.sin(a0 * 2.0 + tSec * 2.0);
            float sheen1 = 0.5f + 0.5f * (float) Math.sin(a1 * 2.0 + tSec * 2.0);
            Color band0 = VisualFx.blend(midGold, brightGold, sheen0 * 0.55f);
            Color band1 = VisualFx.blend(midGold, brightGold, sheen1 * 0.55f);

            Vec3d b0 = ringPt(base, axA, axB, axU, r, a0, 0.0);
            Vec3d b1 = ringPt(base, axA, axB, axU, r, a1, 0.0);
            Vec3d m0 = ringPt(base, axA, axB, axU, r, a0, bandH);
            Vec3d m1 = ringPt(base, axA, axB, axU, r, a1, bandH);
            Vec3d t0 = ringPt(base, axA, axB, axU, rTop0, a0, top0);
            Vec3d t1 = ringPt(base, axA, axB, axU, rTop1, a1, top1);

            ShapeRenderer.drawSolidQuad3D(event.context, event.renderer,
                    b0.x, b0.y, b0.z, b1.x, b1.y, b1.z, m1.x, m1.y, m1.z, m0.x, m0.y, m0.z,
                    darkGold, darkGold, band1, band0, depthTest);
            ShapeRenderer.drawSolidQuad3D(event.context, event.renderer,
                    m0.x, m0.y, m0.z, m1.x, m1.y, m1.z, t1.x, t1.y, t1.z, t0.x, t0.y, t0.z,
                    band0, band1, brightGold, brightGold, depthTest);

            Vec3d i0 = ringPt(base, axA, axB, axU, rInner, a0, 0.0);
            Vec3d i1 = ringPt(base, axA, axB, axU, rInner, a1, 0.0);
            Vec3d im0 = ringPt(base, axA, axB, axU, rInner, a0, bandH);
            Vec3d im1 = ringPt(base, axA, axB, axU, rInner, a1, bandH);
            ShapeRenderer.drawSolidQuad3D(event.context, event.renderer,
                    i1.x, i1.y, i1.z, i0.x, i0.y, i0.z, im0.x, im0.y, im0.z, im1.x, im1.y, im1.z,
                    darkGold, darkGold, velvet, velvet, depthTest);

            ShapeRenderer.drawGlowLine3D(event.context, event.renderer, b0.x, b0.y, b0.z, b1.x, b1.y, b1.z, rimWhite, rimWhite, depthTest);
            ShapeRenderer.drawGlowLine3D(event.context, event.renderer, m0.x, m0.y, m0.z, m1.x, m1.y, m1.z, brightGold, brightGold, depthTest);
            ShapeRenderer.drawGlowLine3D(event.context, event.renderer, t0.x, t0.y, t0.z, t1.x, t1.y, t1.z, rimWhite, rimWhite, depthTest);

            if ("Imperial".equals(st) || "Royal Gold".equals(st)) {
                Vec3d c0 = ringPt(base, axA, axB, axU, rInner, a0, bandH * 0.86);
                Vec3d c1 = ringPt(base, axA, axB, axU, rInner, a1, bandH * 0.86);
                ShapeRenderer.drawTri3D(event.context, event.renderer,
                        capApex.x, capApex.y, capApex.z, c0.x, c0.y, c0.z, c1.x, c1.y, c1.z,
                        VisualFx.withAlpha(velvet, 190), velvet, velvet, depthTest);
            }
        }

        if (pearlsAndGems.getValue()) {
            for (int i = 0; i < n; i++) {
                double aPeak = spin + (Math.PI * 2.0 * (i + 0.5)) / n;
                Vec3d p = ringPt(base, axA, axB, axU, flare, aPeak, h + 0.030);
                VisualFx.drawCrystal3D(event, p.x, p.y, p.z, 0.032, 0.036, 0.032,
                        Color.WHITE, new Color(255, 250, 232, 255), brightGold, depthTest);
                if (softGlow.getValue()) {
                    VisualFx.drawGlowSprite(event, p.x, p.y, p.z, 0.115f, new Color(255, 252, 230, 175), depthTest);
                }

                Vec3d g = ringPt(base, axA, axB, axU, r + 0.014, aPeak, bandH * 0.52);
                Color gem = "Ice Tiara".equals(st) ? new Color(115, 238, 255, 255) : ROYAL_GEMS[i % ROYAL_GEMS.length];
                VisualFx.drawCrystal3D(event, g.x, g.y, g.z, 0.026, 0.032, 0.026,
                        Color.WHITE, gem, gem.darker(), depthTest);
                if (softGlow.getValue()) {
                    VisualFx.drawGlowSprite(event, g.x, g.y, g.z, 0.095f, VisualFx.withAlpha(gem, 155), depthTest);
                }
            }
        }
    }

    private Color resolveMainColor(double tSec, String style) {
        if (rainbow.getValue()) {
            return Color.getHSBColor((float) ((tSec * 0.25) % 1.0), 0.85f, 1.0f);
        }
        if ("Ice Tiara".equals(style) && !themeColor.getValue()) {
            return new Color(175, 238, 255, 255);
        }
        return UiMath.resolveColor(goldColor.getValue(), themeColor.getValue());
    }
}
