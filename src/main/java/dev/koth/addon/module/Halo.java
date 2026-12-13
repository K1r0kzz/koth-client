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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/** Volumetric additive glowing double-ring angelic/prism halo aligned smoothly to PoseFrame in every pose. */
public final class Halo extends Module {
    private final EnumSetting style = addEnum("Style", "Prism Double", new String[]{"Prism Double", "Golden Angel", "Neon Ring"});
    private final FloatSetting radius = new FloatSetting("Radius", 0.42f, 0.22f, 0.85f);
    private final FloatSetting tilt = new FloatSetting("Tilt", 10f, 0f, 35f);
    private final IntSetting orbiters = new IntSetting("Orbiters", 4, 0, 8);
    private final FloatSetting speed = new FloatSetting("Speed", 1.4f, 0.1f, 4.0f);
    private final BoolSetting softGlow = new BoolSetting("Soft Glow", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Color", new Color(255, 224, 128, 240));
    private final BoolSetting throughWalls = new BoolSetting("Through Walls", false);
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", true);

    public Halo() {
        super("Halo", "Volumetric additive double-ring halo with prism bloom and comet-tailed light motes.", Category.Visual.ordinal());
        settings.add(radius);
        settings.add(tilt);
        settings.add(orbiters);
        settings.add(speed);
        settings.add(softGlow);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(color);
        settings.add(throughWalls);
        settings.add(firstPerson);
        settings.add(otherPlayers);
        color.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue());
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || mc.options == null) return;
        boolean isFirst = mc.options.getPerspective().isFirstPerson();
        double tSec = VisualFx.timeSec();
        boolean depthTest = !throughWalls.getValue();
        int segs = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 26 : 48;

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) {
                if (isFirst && !firstPerson.getValue()) continue;
            } else {
                if (!otherPlayers.getValue() || player.isRemoved()) continue;
                if (mc.player.squaredDistanceTo(player) > 48.0 * 48.0) continue;
            }
            renderHalo(event, player, tSec, segs, depthTest);
        }
    }

    private void renderHalo(Render3DEvent event, PlayerEntity player, double tSec, int segs, boolean depthTest) {
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        double bob = Math.sin(tSec * 3.2 + player.getId()) * 0.032;
        Vec3d axA = pf.hatRight;
        Vec3d axB = pf.hatFwd;
        Vec3d axU = pf.hatUp;
        Vec3d center = pf.headTop.add(axU.multiply(0.22 + bob));

        double r = radius.getValue();
        double phase = tSec * 1.6 * speed.getValue();
        double tiltRad = Math.toRadians(tilt.getValue());
        String st = style.getValue();

        Color main = resolveColor(tSec, st, 0f);
        Color coreWhite = VisualFx.blend(main, Color.WHITE, 0.68f);
        Color outerEdge = VisualFx.withAlpha(main, 0);

        double tx = Math.sin(phase * 0.65) * tiltRad;
        double tz = Math.cos(phase * 0.65) * tiltRad;

        // Build tilted orthonormal ring axes inside the head frame
        Vec3d ringA = axA.multiply(Math.cos(tz)).add(axU.multiply(Math.sin(tz))).normalize();
        Vec3d ringB = axB.multiply(Math.cos(tx)).add(axU.multiply(Math.sin(tx))).normalize();
        // Re-orthogonalize ringB against ringA
        ringB = ringB.subtract(ringA.multiply(ringB.dotProduct(ringA))).normalize();

        VisualFx.drawVolumetricRingInBasis(event, center, ringA, ringB, r, 0.068, segs, VisualFx.withAlpha(main, 125), outerEdge, depthTest);
        VisualFx.drawVolumetricRingInBasis(event, center, ringA, ringB, r, 0.019, segs, VisualFx.withAlpha(coreWhite, 250), VisualFx.withAlpha(main, 125), depthTest);

        if (!"Neon Ring".equals(st)) {
            Color sec = "Prism Double".equals(st) ? VisualFx.blend(main, new Color(155, 195, 255), 0.45f) : main;
            Vec3d ring2A = axA.multiply(Math.cos(-tz * 0.85)).add(axU.multiply(Math.sin(-tz * 0.85))).normalize();
            Vec3d ring2B = axB.multiply(Math.cos(-tx * 0.85)).add(axU.multiply(Math.sin(-tx * 0.85))).normalize();
            ring2B = ring2B.subtract(ring2A.multiply(ring2B.dotProduct(ring2A))).normalize();
            Vec3d c2 = center.add(axU.multiply(0.035));
            VisualFx.drawVolumetricRingInBasis(event, c2, ring2A, ring2B, r * 0.84, 0.044, segs,
                    VisualFx.withAlpha(sec, 95), VisualFx.withAlpha(sec, 0), depthTest);
            VisualFx.drawVolumetricRingInBasis(event, c2, ring2A, ring2B, r * 0.84, 0.015, segs,
                    VisualFx.withAlpha(VisualFx.blend(sec, Color.WHITE, 0.6f), 235), VisualFx.withAlpha(sec, 0), depthTest);
        }

        if (softGlow.getValue()) {
            VisualFx.drawGlowSprite(event, center.x, center.y, center.z, (float) (r * 1.6), VisualFx.withAlpha(main, 54), depthTest);
            VisualFx.drawGlowSprite(event, center.x, center.y, center.z, (float) (r * 0.48), VisualFx.withAlpha(coreWhite, 82), depthTest);
            // Subtle vertical angelic light shaft rising softly from halo center
            Vec3d shaftTop = center.add(axU.multiply(0.42 * r));
            VisualFx.drawGlowRibbon3D(event, center.x, center.y, center.z, shaftTop.x, shaftTop.y, shaftTop.z,
                    0.026, 0.004, VisualFx.withAlpha(coreWhite, 120), VisualFx.withAlpha(main, 0), depthTest);
        }

        int count = orbiters.getValue();
        for (int k = 0; k < count; k++) {
            double oa = phase * 1.55 + (Math.PI * 2.0 * k) / Math.max(1, count);
            double orbR = r * 1.07;
            Vec3d oPt = center.add(ringA.multiply(Math.cos(oa) * orbR)).add(ringB.multiply(Math.sin(oa) * orbR));
            Color oc = rainbow.getValue() ? resolveColor(tSec, st, (float) k / Math.max(1, count)) : coreWhite;

            Vec3d prev = oPt;
            for (int s = 1; s <= 5; s++) {
                double pa = oa - s * 0.14;
                Vec3d next = center.add(ringA.multiply(Math.cos(pa) * orbR)).add(ringB.multiply(Math.sin(pa) * orbR));
                float fA = 1f - (s - 1) / 5f;
                float fB = 1f - s / 5f;
                VisualFx.drawGlowRibbon3D(event, prev.x, prev.y, prev.z, next.x, next.y, next.z,
                        0.022 * fA, 0.022 * fB,
                        VisualFx.withAlpha(oc, Math.round(180 * fA)),
                        VisualFx.withAlpha(oc, Math.round(180 * fB)), depthTest);
                prev = next;
            }
            if (softGlow.getValue()) {
                VisualFx.drawGlowSprite(event, oPt.x, oPt.y, oPt.z, 0.105f, VisualFx.withAlpha(oc, 215), depthTest);
                VisualFx.drawGlowSprite(event, oPt.x, oPt.y, oPt.z, 0.046f, new Color(255, 255, 255, 248), depthTest);
            }
        }
    }

    private Color resolveColor(double tSec, String st, float offset) {
        if (rainbow.getValue()) {
            return Color.getHSBColor((float) (((tSec * 0.24) + offset) % 1.0), 0.82f, 1.0f);
        }
        if ("Prism Double".equals(st) && !themeColor.getValue()) {
            float wave = (float) (Math.sin(tSec * 2.0 + offset * 6.28) * 0.5 + 0.5);
            return VisualFx.blend(new Color(145, 195, 255), new Color(215, 145, 255), wave);
        }
        return UiMath.resolveColor(color.getValue(), themeColor.getValue());
    }
}
