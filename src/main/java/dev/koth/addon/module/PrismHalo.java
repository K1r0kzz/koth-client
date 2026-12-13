package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/** Sleek dual-ring angled additive glowing Prism/Golden Halo aligned smoothly to PoseFrame in every pose. */
public final class PrismHalo extends Module {
    private final FloatSetting radius = new FloatSetting("Radius", 0.36f, 0.20f, 0.72f);
    private final FloatSetting yOffset = new FloatSetting("Y Offset", 0.20f, 0.05f, 0.55f);
    private final FloatSetting speed = new FloatSetting("Anim Speed", 1.1f, 0.1f, 3.5f);
    private final BoolSetting golden = new BoolSetting("Golden Mode", true);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Color", new Color(165, 195, 255, 245));
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", true);

    public PrismHalo() {
        super("Prism Halo", "Sleek tilted double-ring additive golden/prism halo hovering cleanly above the head.", Category.Visual.ordinal());
        settings.add(radius);
        settings.add(yOffset);
        settings.add(speed);
        settings.add(golden);
        settings.add(rainbow);
        settings.add(color);
        settings.add(firstPerson);
        settings.add(otherPlayers);
        color.visibleWhen(v -> !golden.getValue() && !rainbow.getValue());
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
            VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
            double t = tSec * 2.2 * speed.getValue() + player.getId();
            Vec3d axA = pf.hatRight;
            Vec3d axB = pf.hatFwd;
            Vec3d axU = pf.hatUp;
            Vec3d center = pf.headTop.add(axU.multiply(yOffset.getValue() + Math.sin(t) * 0.022));
            double r = radius.getValue();

            Color main = rainbow.getValue()
                    ? Color.getHSBColor((float) ((tSec * 0.24) % 1.0), 0.78f, 1.0f)
                    : (golden.getValue() ? new Color(255, 212, 112) : UiMath.resolveColor(color.getValue(), false));
            Color whiteCore = VisualFx.blend(main, Color.WHITE, 0.72f);
            Color zeroEdge = VisualFx.withAlpha(main, 0);

            double tilt1 = Math.toRadians(11.5);
            double tilt2 = Math.toRadians(-9.5);
            double tx1 = tilt1 * Math.cos(t * 0.4), tz1 = tilt1 * Math.sin(t * 0.4);
            double tx2 = tilt2 * Math.sin(t * 0.45), tz2 = tilt2 * Math.cos(t * 0.45);

            Vec3d r1A = axA.multiply(Math.cos(tz1)).add(axU.multiply(Math.sin(tz1))).normalize();
            Vec3d r1B = axB.multiply(Math.cos(tx1)).add(axU.multiply(Math.sin(tx1))).normalize();
            r1B = r1B.subtract(r1A.multiply(r1B.dotProduct(r1A))).normalize();

            Vec3d r2A = axA.multiply(Math.cos(tz2)).add(axU.multiply(Math.sin(tz2))).normalize();
            Vec3d r2B = axB.multiply(Math.cos(tx2)).add(axU.multiply(Math.sin(tx2))).normalize();
            r2B = r2B.subtract(r2A.multiply(r2B.dotProduct(r2A))).normalize();

            Vec3d c1 = center.add(axU.multiply(0.024));
            Vec3d c2 = center.add(axU.multiply(-0.014));

            VisualFx.drawVolumetricRingInBasis(event, c1, r1A, r1B, r, 0.056, 46, VisualFx.withAlpha(main, 110), zeroEdge, true);
            VisualFx.drawVolumetricRingInBasis(event, c1, r1A, r1B, r, 0.017, 46, VisualFx.withAlpha(whiteCore, 250), VisualFx.withAlpha(main, 115), true);

            VisualFx.drawVolumetricRingInBasis(event, c2, r2A, r2B, r * 0.90, 0.044, 46, VisualFx.withAlpha(main, 95), zeroEdge, true);
            VisualFx.drawVolumetricRingInBasis(event, c2, r2A, r2B, r * 0.90, 0.014, 46, VisualFx.withAlpha(whiteCore, 235), VisualFx.withAlpha(main, 95), true);

            for (int k = 0; k < 3; k++) {
                double ga = t * 1.4 + k * (Math.PI * 2.0 / 3.0);
                Vec3d gp = c1.add(r1A.multiply(Math.cos(ga) * r)).add(r1B.multiply(Math.sin(ga) * r));
                float twinkle = 0.65f + 0.35f * (float) Math.sin(tSec * 8.0 + k * 2.1);
                VisualFx.drawGlowSprite(event, gp.x, gp.y, gp.z, 0.09f * twinkle, VisualFx.withAlpha(main, 165));
                VisualFx.drawGlowSprite(event, gp.x, gp.y, gp.z, 0.036f * twinkle, new Color(255, 255, 255, 250));
            }

            VisualFx.drawGlowSprite(event, center.x, center.y, center.z, (float) (r * 1.55), VisualFx.withAlpha(main, 58));
        }
    }
}
