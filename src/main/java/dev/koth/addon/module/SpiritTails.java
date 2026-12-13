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
 * Cinema-Grade 6-Sided Sculpted 3D Spirit Fox Tails aligned to full 3D PoseFrame.
 */
public final class SpiritTails extends Module {
    private final EnumSetting palette = addEnum("Palette", "Golden Kurama", new String[]{"Golden Kurama", "Mystic Cyan", "Crimson Fox", "Theme", "Rainbow", "Custom"});
    private final IntSetting tailCount = new IntSetting("Tails", 6, 1, 9);
    private final FloatSetting length = new FloatSetting("Length", 1.22f, 0.5f, 2.2f);
    private final FloatSetting swaySpeed = new FloatSetting("Sway Speed", 1.25f, 0.2f, 3.5f);
    private final BoolSetting softGlow = new BoolSetting("Spirit Aura", true);
    private final ColorSetting baseColor = new ColorSetting("Base Color", new Color(255, 232, 108, 245));
    private final ColorSetting tipColor = new ColorSetting("Tip Color", new Color(255, 168, 52, 235));
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", false);

    public SpiritTails() {
        super("Spirit Tails", "Sculpted 6-sided glowing 3D spirit fox tails (1-9) with aura sheath & rising embers.", Category.Visual.ordinal());
        settings.add(tailCount);
        settings.add(length);
        settings.add(swaySpeed);
        settings.add(softGlow);
        settings.add(baseColor);
        settings.add(tipColor);
        settings.add(firstPerson);
        settings.add(otherPlayers);
        baseColor.visibleWhen(v -> "Custom".equals(palette.getValue()));
        tipColor.visibleWhen(v -> "Custom".equals(palette.getValue()));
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
            renderTails(event, player, tSec);
        }
    }

    private void renderTails(Render3DEvent event, PlayerEntity player, double tSec) {
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        if (pf.sleeping) return;

        Vec3d right = pf.left;
        // Stream direction smoothly aligns backward along -torsoUp when crawling/gliding, or horizBack when standing
        Vec3d backAxis = pf.horizBack.multiply(1.0 - pf.leanFactor * 0.5).add(pf.torsoUp.multiply(-pf.leanFactor * 0.5)).normalize();
        Vec3d upAxis = pf.torsoUp.multiply(1.0 - pf.leanFactor * 0.55).add(pf.torsoBack.multiply(pf.leanFactor * 0.55)).normalize();
        // Re-orthogonalize upAxis against backAxis & right
        upAxis = upAxis.subtract(backAxis.multiply(upAxis.dotProduct(backAxis))).normalize();
        Vec3d anchor = pf.pelvis.add(pf.torsoBack.multiply(0.14));

        int n = Math.max(1, tailCount.getValue());
        double len = length.getValue();
        double t = tSec * 2.8 * swaySpeed.getValue();
        double moveBoost = 1.0 + Math.min(1.25, pf.smoothSpeed * 5.0);
        int segs = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 9 : 14;
        int sides = 6;

        Color cBase = resolveBase(tSec);
        Color cTip = resolveTip(tSec);

        for (int k = 0; k < n; k++) {
            double frac = n == 1 ? 0.0 : ((double) k / (n - 1)) * 2.0 - 1.0;
            double spreadRad = Math.toRadians(frac * (58.0 - pf.leanFactor * 22.0));
            double cSp = Math.cos(spreadRad), sSp = Math.sin(spreadRad);
            Vec3d dir = backAxis.multiply(cSp).add(right.multiply(sSp)).normalize();
            Vec3d side = right.multiply(cSp).subtract(backAxis.multiply(sSp)).normalize();
            double tailPhase = t + k * 0.65;

            Vec3d[] pts = new Vec3d[segs + 1];
            double[] rad = new double[segs + 1];

            for (int s = 0; s <= segs; s++) {
                double u = (double) s / segs;
                double sway = Math.sin(tailPhase - u * 2.15) * 0.14 * u * moveBoost;
                double reach = u * len * (0.90 + 0.17 * Math.abs(frac));
                double curveU = ((-0.38 * (1.0 - pf.leanFactor * 0.7) * Math.sin(u * Math.PI * 0.70) + 0.82 * (1.0 - pf.leanFactor * 0.55) * u * u * u) * len)
                        + Math.cos(tailPhase - u * 1.6) * 0.032 * u;

                pts[s] = anchor
                        .add(dir.multiply(reach))
                        .add(side.multiply(sway))
                        .add(right.multiply(frac * 0.06))
                        .add(upAxis.multiply(curveU));
                rad[s] = (0.048 + 0.072 * Math.sin(u * Math.PI * 0.74)) * (1.0 - u * 0.95);
            }

            for (int s = 0; s < segs; s++) {
                float u0 = (float) s / segs;
                float u1 = (float) (s + 1) / segs;
                Color col0 = VisualFx.blend(cBase, cTip, u0);
                Color col1 = VisualFx.blend(cBase, cTip, u1);
                double r0 = rad[s], r1 = rad[s + 1];

                for (int f = 0; f < sides; f++) {
                    double a0 = (Math.PI * 2.0 * f) / sides;
                    double a1 = (Math.PI * 2.0 * (f + 1)) / sides;
                    double cA0 = Math.cos(a0), sA0 = Math.sin(a0);
                    double cA1 = Math.cos(a1), sA1 = Math.sin(a1);

                    float light = (float) ((sA0 + sA1) * 0.25 + 0.5);
                    Color fc0 = VisualFx.withAlpha(light > 0.5f
                            ? VisualFx.blend(col0, Color.WHITE, (light - 0.5f) * 0.85f)
                            : VisualFx.blend(col0, col0.darker(), (0.5f - light) * 1.15f), 245);
                    Color fc1 = VisualFx.withAlpha(light > 0.5f
                            ? VisualFx.blend(col1, Color.WHITE, (light - 0.5f) * 0.90f)
                            : VisualFx.blend(col1, col1.darker(), (0.5f - light) * 1.10f), 248);

                    Vec3d p0 = pts[s].add(side.multiply(cA0 * r0)).add(upAxis.multiply(sA0 * r0));
                    Vec3d p1 = pts[s].add(side.multiply(cA1 * r0)).add(upAxis.multiply(sA1 * r0));
                    Vec3d q1 = pts[s + 1].add(side.multiply(cA1 * r1)).add(upAxis.multiply(sA1 * r1));
                    Vec3d q0 = pts[s + 1].add(side.multiply(cA0 * r1)).add(upAxis.multiply(sA0 * r1));

                    ShapeRenderer.drawSolidQuad3D(event.context, event.renderer,
                            p0.x, p0.y, p0.z, p1.x, p1.y, p1.z, q1.x, q1.y, q1.z, q0.x, q0.y, q0.z,
                            fc0, fc0, fc1, fc1, true);
                }

                if (softGlow.getValue() && s >= 2) {
                    VisualFx.drawGlowRibbon3D(event,
                            pts[s].x, pts[s].y, pts[s].z, pts[s + 1].x, pts[s + 1].y, pts[s + 1].z,
                            r0 * 1.55, r1 * 1.55,
                            VisualFx.withAlpha(col0, 58), VisualFx.withAlpha(col1, 68), true);
                }
            }

            if (softGlow.getValue()) {
                Vec3d nearTip = pts[segs - 2];
                Vec3d tip = pts[segs];
                VisualFx.drawGlowSprite(event, nearTip.x, nearTip.y, nearTip.z, 0.28f, VisualFx.withAlpha(cBase, 85), true);
                VisualFx.drawGlowSprite(event, tip.x, tip.y, tip.z, 0.16f, VisualFx.withAlpha(Color.WHITE, 145), true);
                double ep = (tSec * 1.8 + k * 0.41) % 1.0;
                int ea = Math.round((float) (Math.sin(ep * Math.PI) * 185.0));
                VisualFx.drawGlowSprite(event,
                        tip.x + Math.sin(tSec * 4.0 + k) * 0.05,
                        tip.y + ep * 0.38,
                        tip.z + Math.cos(tSec * 4.0 + k) * 0.05,
                        0.07f * (1f - (float) ep * 0.5f), VisualFx.withAlpha(cBase, ea), true);
            }
        }
    }

    private Color resolveBase(double tSec) {
        return switch (palette.getValue()) {
            case "Mystic Cyan" -> new Color(110, 245, 255);
            case "Crimson Fox" -> new Color(255, 88, 92);
            case "Theme" -> UiMath.getAccentColor();
            case "Rainbow" -> Color.getHSBColor((float) ((tSec * 0.22) % 1.0), 0.82f, 1.0f);
            case "Custom" -> baseColor.getValue() != null ? baseColor.getValue() : Color.YELLOW;
            default -> new Color(255, 236, 112);
        };
    }

    private Color resolveTip(double tSec) {
        return switch (palette.getValue()) {
            case "Mystic Cyan" -> new Color(170, 118, 255);
            case "Crimson Fox" -> new Color(255, 238, 224);
            case "Theme" -> UiMath.accentBrighter(245);
            case "Rainbow" -> Color.getHSBColor((float) ((tSec * 0.22 + 0.16) % 1.0), 0.85f, 1.0f);
            case "Custom" -> tipColor.getValue() != null ? tipColor.getValue() : Color.ORANGE;
            default -> new Color(255, 168, 48);
        };
    }
}
