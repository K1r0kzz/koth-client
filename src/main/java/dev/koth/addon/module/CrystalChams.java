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
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/** Cinema-grade dual counter-rotating additive 3D energy crystal cage, core bloom, base aura & sparks. */
public final class CrystalChams extends Module {
    private final FloatSetting range = new FloatSetting("Range", 48f, 8f, 96f);
    private final FloatSetting scale = new FloatSetting("Scale", 1.15f, 0.5f, 2.0f);
    private final FloatSetting spinSpeed = new FloatSetting("Spin Speed", 1.4f, 0.0f, 4.0f);
    private final BoolSetting fill = new BoolSetting("Glow Fill", true);
    private final BoolSetting baseRing = new BoolSetting("Base Ring", true);
    private final BoolSetting throughWalls = new BoolSetting("Through Walls", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", true);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Color", new Color(210, 90, 255, 195));
    private final double[] vxScratch = new double[4];
    private final double[] vzScratch = new double[4];
    private final double[] ixScratch = new double[4];
    private final double[] izScratch = new double[4];

    public CrystalChams() {
        super("Crystal Chams", "Enhances End Crystals with a dual rotating 3D additive energy cage, core bloom and aura.", Category.Visual.ordinal());
        settings.add(range);
        settings.add(scale);
        settings.add(spinSpeed);
        settings.add(fill);
        settings.add(baseRing);
        settings.add(throughWalls);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(color);
        color.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue());
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null) return;
        double maxDistSq = range.getValue() * range.getValue();
        double tSec = VisualFx.timeSec();
        boolean depthTest = !throughWalls.getValue();
        boolean perf = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality);
        float sc = scale.getValue();
        double spin = tSec * 1.65 * spinSpeed.getValue();

        Color baseCol = resolveColor(tSec);
        Color hot = VisualFx.blend(baseCol, Color.WHITE, 0.58f);
        Color wireCol = VisualFx.withAlpha(hot, 240);
        Color edgeCol = VisualFx.withAlpha(baseCol, 200);
        Color fillCol = VisualFx.withAlpha(baseCol, 72);
        Color topCol = VisualFx.withAlpha(hot, 128);

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EndCrystalEntity crystal) || crystal.isRemoved()) continue;
            double distSq = mc.player.squaredDistanceTo(crystal);
            if (distSq > maxDistSq) continue;
            float distFade = (float) Math.max(0.28, Math.min(1.0, 1.15 - Math.sqrt(distSq) / Math.max(8.0, range.getValue())));

            Color dWire = VisualFx.withAlpha(hot, Math.round(240f * distFade));
            Color dEdge = VisualFx.withAlpha(baseCol, Math.round(200f * distFade));
            Color dFill = VisualFx.withAlpha(baseCol, Math.round(70f * distFade));
            Color dTop = VisualFx.withAlpha(hot, Math.round(126f * distFade));

            Vec3d pos = Render2D.getInterpolatedPos(crystal);
            double bob = Math.sin(tSec * 3.8 + crystal.getId()) * 0.09;
            double cy = pos.y + 1.08 + bob;
            double r = 0.64 * sc;
            double h = 0.88 * sc;

            // Zero-allocation outer glowing octahedral prism cage
            double[] vx = vxScratch;
            double[] vz = vzScratch;
            for (int i = 0; i < 4; i++) {
                double a = spin + (Math.PI * 0.5 * i);
                vx[i] = pos.x + Math.cos(a) * r;
                vz[i] = pos.z + Math.sin(a) * r;
            }

            for (int i = 0; i < 4; i++) {
                int j = (i + 1) & 3;
                if (fill.getValue()) {
                    ShapeRenderer.drawGlowTri3D(event.context, event.renderer,
                            pos.x, cy + h, pos.z, vx[i], cy, vz[i], vx[j], cy, vz[j],
                            dTop, dFill, dFill, depthTest);
                    ShapeRenderer.drawGlowTri3D(event.context, event.renderer,
                            pos.x, cy - h, pos.z, vx[j], cy, vz[j], vx[i], cy, vz[i],
                            dTop, dFill, dFill, depthTest);
                }
                VisualFx.drawGlowRibbon3D(event, vx[i], cy, vz[i], vx[j], cy, vz[j], 0.017 * sc, 0.017 * sc, dWire, dEdge, depthTest);
                VisualFx.drawGlowRibbon3D(event, pos.x, cy + h, pos.z, vx[i], cy, vz[i], 0.014 * sc, 0.016 * sc, VisualFx.withAlpha(Color.WHITE, Math.round(240f * distFade)), dWire, depthTest);
                VisualFx.drawGlowRibbon3D(event, pos.x, cy - h, pos.z, vx[i], cy, vz[i], 0.014 * sc, 0.016 * sc, VisualFx.withAlpha(Color.WHITE, Math.round(240f * distFade)), dEdge, depthTest);
            }

            // Counter-rotating inner diamond core + radiant core bloom
            if (!perf) {
                double ir = r * 0.46;
                double ih = h * 0.48;
                double innerSpin = -spin * 1.45;
                double[] ix = ixScratch;
                double[] iz = izScratch;
                for (int i = 0; i < 4; i++) {
                    double a = innerSpin + (Math.PI * 0.5 * i);
                    ix[i] = pos.x + Math.cos(a) * ir;
                    iz[i] = pos.z + Math.sin(a) * ir;
                }
                Color innerW = VisualFx.withAlpha(Color.WHITE, Math.round(245f * distFade));
                Color innerH = VisualFx.withAlpha(hot, Math.round(215f * distFade));
                for (int i = 0; i < 4; i++) {
                    int j = (i + 1) & 3;
                    ShapeRenderer.drawGlowLine3D(event.context, event.renderer, ix[i], cy, iz[i], ix[j], cy, iz[j], innerW, innerH, depthTest);
                    ShapeRenderer.drawGlowLine3D(event.context, event.renderer, pos.x, cy + ih, pos.z, ix[i], cy, iz[i], innerW, innerH, depthTest);
                    ShapeRenderer.drawGlowLine3D(event.context, event.renderer, pos.x, cy - ih, pos.z, ix[i], cy, iz[i], innerW, innerH, depthTest);
                }
                VisualFx.drawGlowSprite(event, pos.x, cy, pos.z, 0.52f * sc, VisualFx.withAlpha(baseCol, Math.round(115f * distFade)), depthTest);
                VisualFx.drawGlowSprite(event, pos.x, cy, pos.z, 0.20f * sc, VisualFx.withAlpha(Color.WHITE, Math.round(215f * distFade)), depthTest);
            }

            if (baseRing.getValue()) {
                float pulse = 0.94f + 0.08f * (float) Math.sin(tSec * 4.2 + crystal.getId());
                ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) pos.x, (float) pos.y + 0.04f, (float) pos.z,
                        0.76f * sc * pulse, 0.028f, 0.18f, VisualFx.withAlpha(hot, Math.round(225f * distFade)), VisualFx.withAlpha(baseCol, Math.round(125f * distFade)));
                if (!perf) {
                    VisualFx.drawVolumetricRing(event, pos.x, cy, pos.z, 0.80 * sc, 0.022,
                            Math.sin(spin * 0.6) * 0.55, Math.cos(spin * 0.6) * 0.55, 32,
                            VisualFx.withAlpha(hot, Math.round(175f * distFade)), VisualFx.withAlpha(baseCol, 0), depthTest);
                }
            }
        }
    }

    private Color resolveColor(double tSec) {
        if (rainbow.getValue()) return Color.getHSBColor((float) ((tSec * 0.28) % 1.0), 0.86f, 1.0f);
        return UiMath.resolveColor(color.getValue(), themeColor.getValue());
    }
}
