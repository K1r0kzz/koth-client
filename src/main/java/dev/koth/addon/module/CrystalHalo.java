package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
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
 * Cinema-Grade Iridescent Crystal Ring Halo behind the back aligned to full 3D PoseFrame.
 */
public final class CrystalHalo extends Module {
    private final IntSetting shards = new IntSetting("Crystals", 10, 4, 16);
    private final FloatSetting radius = new FloatSetting("Radius", 0.70f, 0.35f, 1.3f);
    private final FloatSetting spinSpeed = new FloatSetting("Spin Speed", 0.9f, 0.0f, 4.0f);
    private final BoolSetting softGlow = new BoolSetting("Soft Glow", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Crystal Color", new Color(175, 242, 255, 245));
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", false);

    public CrystalHalo() {
        super("Crystal Ring", "Rotating glowing double ring with floating iridescent 3D crystal shards behind your back.", Category.Visual.ordinal());
        settings.add(shards);
        settings.add(radius);
        settings.add(spinSpeed);
        settings.add(softGlow);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(color);
        settings.add(firstPerson);
        settings.add(otherPlayers);
        color.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue());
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
            renderCrystalRing(event, player, tSec);
        }
    }

    private void renderCrystalRing(Render3DEvent event, PlayerEntity player, double tSec) {
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        if (pf.sleeping) return;

        Vec3d axA = pf.left;
        Vec3d axB = pf.torsoUp;
        Vec3d center = pf.back.add(pf.torsoBack.multiply(0.14)).add(axB.multiply(Math.sin(tSec * 2.4) * 0.03));

        double rOuter = radius.getValue();
        double rInner = rOuter * 0.68;
        double spin = tSec * 1.05 * spinSpeed.getValue();

        Color main = resolveColor(tSec, 0f);
        Color whiteCore = VisualFx.withAlpha(VisualFx.blend(main, Color.WHITE, 0.72f), 245);
        Color glowFade = VisualFx.withAlpha(main, 0);

        int segs = 52;
        VisualFx.drawVolumetricRingInBasis(event, center, axA, axB, rInner, 0.048, segs, VisualFx.withAlpha(main, 120), glowFade, true);
        VisualFx.drawVolumetricRingInBasis(event, center, axA, axB, rInner, 0.015, segs, whiteCore, whiteCore, true);

        int dashPhase = (int) (tSec * 8.33);
        double rMid = (rOuter + rInner) * 0.5 + 0.055;
        for (int i = 0; i < segs; i++) {
            double a0 = (Math.PI * 2.0 * i) / segs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
            Vec3d d0 = axA.multiply(Math.cos(a0)).add(axB.multiply(Math.sin(a0)));
            Vec3d d1 = axA.multiply(Math.cos(a1)).add(axB.multiply(Math.sin(a1)));

            Vec3d o0 = center.add(d0.multiply(rOuter));
            Vec3d o1 = center.add(d1.multiply(rOuter));
            ShapeRenderer.drawGlowLine3D(event.context, event.renderer,
                    o0.x, o0.y, o0.z, o1.x, o1.y, o1.z,
                    VisualFx.withAlpha(main, 165), VisualFx.withAlpha(main, 165), true);
            if (((i + dashPhase) % 4) != 0) {
                Vec3d m0 = center.add(d0.multiply(rMid));
                Vec3d m1 = center.add(d1.multiply(rMid));
                ShapeRenderer.drawGlowLine3D(event.context, event.renderer,
                        m0.x, m0.y, m0.z, m1.x, m1.y, m1.z,
                        VisualFx.withAlpha(whiteCore, 125), VisualFx.withAlpha(whiteCore, 125), true);
            }
        }

        int n = shards.getValue();
        for (int k = 0; k < n; k++) {
            double ang = spin + (Math.PI * 2.0 * k) / n;
            Vec3d dir = axA.multiply(Math.cos(ang)).add(axB.multiply(Math.sin(ang)));
            double pulse = 0.045 * Math.sin(tSec * 3.8 + k * 1.15);
            double rBase = rOuter - 0.065 + pulse;
            Vec3d bPt = center.add(dir.multiply(rBase));

            Color cShard = rainbow.getValue()
                    ? resolveColor(tSec, (float) k / n)
                    : VisualFx.blend(main, switch (k % 3) {
                        case 0 -> new Color(155, 240, 255);
                        case 1 -> new Color(220, 178, 255);
                        default -> new Color(160, 255, 232);
                    }, 0.45f);
            Color baseC = VisualFx.withAlpha(Color.WHITE, 250);
            Color tipC = VisualFx.withAlpha(cShard, 242);

            VisualFx.drawOrientedShard(event, bPt.x, bPt.y, bPt.z, dir.x, dir.y, dir.z, 0.26, 0.046, baseC, tipC, true);
            if (softGlow.getValue()) {
                Vec3d gp = bPt.add(dir.multiply(0.12));
                VisualFx.drawGlowSprite(event, gp.x, gp.y, gp.z, 0.17f, VisualFx.withAlpha(cShard, 135), true);
                VisualFx.drawGlowSprite(event, gp.x, gp.y, gp.z, 0.065f, new Color(255, 255, 255, 200), true);
            }
        }
    }

    private Color resolveColor(double tSec, float off) {
        if (rainbow.getValue()) return Color.getHSBColor((float) ((tSec * 0.22 + off) % 1.0), 0.62f, 1.0f);
        return UiMath.resolveColor(color.getValue(), themeColor.getValue());
    }
}
