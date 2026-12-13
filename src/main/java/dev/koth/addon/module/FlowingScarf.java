package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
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
 * Animated 3D Cloth-Physics Neck Scarf aligned to PoseFrame:
 *  - Wraps smoothly around neck in Standing, Sneaking, Crawling/Lying, Swimming & Elytra Gliding
 *  - Uses smoothly filtered velocity (zero jump/land cloth snaps!)
 */
public final class FlowingScarf extends Module {
    private final FloatSetting tailLength = new FloatSetting("Tail Length", 0.78f, 0.3f, 1.5f);
    private final FloatSetting windStrength = new FloatSetting("Wind", 1.15f, 0.1f, 3.0f);
    private final BoolSetting goldTrim = new BoolSetting("Edge Trim", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Scarf Color", new Color(228, 34, 48, 252));
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", false);

    public FlowingScarf() {
        super("Flowing Scarf", "3D sculpted neck scarf with twin flowing wind-rippled cloth tails reacting to movement.", Category.Visual.ordinal());
        settings.add(tailLength);
        settings.add(windStrength);
        settings.add(goldTrim);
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
        VisualEnvironment.update(mc);
        boolean isFirst = mc.options.getPerspective().isFirstPerson();
        double tSec = VisualFx.timeSec();

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) {
                if (isFirst && !firstPerson.getValue()) continue;
            } else {
                if (!otherPlayers.getValue() || player.isRemoved()) continue;
                if (mc.player.squaredDistanceTo(player) > 48.0 * 48.0) continue;
            }
            renderScarf(event, player, tSec);
        }
    }

    private void renderScarf(Render3DEvent event, PlayerEntity player, double tSec) {
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        if (pf.sleeping) return;

        Vec3d neck = pf.neck;
        Vec3d right = pf.left;
        Vec3d up = pf.torsoUp;
        Vec3d fwd = pf.torsoFwd;
        Vec3d back = pf.torsoBack;

        Color main = rainbow.getValue()
                ? Color.getHSBColor((float) ((tSec * 0.24) % 1.0), 0.85f, 0.95f)
                : UiMath.resolveColor(color.getValue(), themeColor.getValue());
        Color dark = new Color(Math.max(0, (int) (main.getRed() * 0.56f)), Math.max(0, (int) (main.getGreen() * 0.56f)), Math.max(0, (int) (main.getBlue() * 0.56f)), 255);
        Color mid = new Color(main.getRed(), main.getGreen(), main.getBlue(), 255);
        Color bright = VisualFx.withAlpha(VisualFx.blend(main, Color.WHITE, 0.24f), 255);
        Color trim = goldTrim.getValue() ? new Color(255, 215, 118, 255) : dark;

        // 1. Snug sculpted 3D pleated collar wrapped cleanly around the neck in full 3D torso basis
        double rxOuter = 0.265, rzOuter = 0.175, rxTop = 0.245, rzTop = 0.155, hCollar = 0.105;
        int cSegs = 20;
        for (int i = 0; i < cSegs; i++) {
            double a0 = (Math.PI * 2.0 * i) / cSegs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / cSegs;
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);

            Vec3d b0 = neck.add(right.multiply(c0 * rxOuter)).add(fwd.multiply(s0 * rzOuter)).add(up.multiply(-hCollar));
            Vec3d b1 = neck.add(right.multiply(c1 * rxOuter)).add(fwd.multiply(s1 * rzOuter)).add(up.multiply(-hCollar));
            Vec3d t0 = neck.add(right.multiply(c0 * rxTop)).add(fwd.multiply(s0 * rzTop));
            Vec3d t1 = neck.add(right.multiply(c1 * rxTop)).add(fwd.multiply(s1 * rzTop));

            Color shade = (i % 2 == 0) ? bright : mid;
            ShapeRenderer.drawSolidQuad3D(event.context, event.renderer,
                    b0.x, b0.y, b0.z, b1.x, b1.y, b1.z, t1.x, t1.y, t1.z, t0.x, t0.y, t0.z,
                    dark, dark, shade, shade, true);
            if (goldTrim.getValue()) {
                Vec3d tr0 = b0.add(up.multiply(0.005));
                Vec3d tr1 = b1.add(up.multiply(0.005));
                ShapeRenderer.drawLine3D(event.context, event.renderer,
                        tr0.x, tr0.y, tr0.z, tr1.x, tr1.y, tr1.z, trim, trim, true);
            }
        }

        double speed = pf.smoothSpeed;
        double vy = MathHelper.clamp(pf.smoothVy, -0.45, 0.45);
        // Couple scarf flutter smoothly with live atmospheric wind gusts & rainstorms
        double stormGust = 1.0 + VisualEnvironment.rainGrad * 0.42 + VisualEnvironment.thunderGrad * 0.25;
        double wind = windStrength.getValue() * stormGust;
        double t = tSec * 4.8 * wind;
        double len = tailLength.getValue();

        // Stream axis blends naturally from down+back when standing to trailing along -torsoUp (behind the back!) when crawling/gliding
        Vec3d downDir = up.multiply(-1.0);
        Vec3d trailDir = back.multiply(1.0 - pf.leanFactor * 0.65).add(downDir.multiply(pf.leanFactor * 0.65)).normalize();

        Vec3d anchor1 = neck.add(back.multiply(0.175)).add(right.multiply(0.085)).add(up.multiply(-0.065));
        drawClothTail(event, anchor1, trailDir, downDir, right, back,
                len, 0.072, speed, vy, t, 0.0, wind, pf.leanFactor, 12, mid, bright, dark, trim);

        Vec3d anchor2 = neck.add(back.multiply(0.175)).add(right.multiply(-0.075)).add(up.multiply(-0.070));
        drawClothTail(event, anchor2, trailDir, downDir, right, back,
                len * 0.72, 0.058, speed, vy, t, 1.9, wind * 1.15, pf.leanFactor, 10, mid, bright, dark, trim);
    }

    private void drawClothTail(Render3DEvent event,
                               Vec3d anchor, Vec3d trailDir, Vec3d downDir, Vec3d right, Vec3d back,
                               double len, double halfW, double speed, double vy, double t, double phaseOffset, double wind, double lean,
                               int segs, Color mid, Color bright, Color dark, Color trim) {
        Vec3d prev = anchor;
        for (int s = 1; s <= segs; s++) {
            double u0 = (double) (s - 1) / segs;
            double u = (double) s / segs;
            double flutter = Math.sin(t + phaseOffset - u * 4.5) * (0.048 + speed * 0.28) * u * wind;
            double liftWave = Math.cos(t * 0.8 + phaseOffset - u * 3.8) * (0.025 + speed * 0.12) * u;
            double blowBack = u * (0.08 + Math.min(0.82, speed * 3.0) + lean * 0.48) + liftWave;
            double drop = u * len * Math.max(0.32, 1.0 - speed * 1.45 - lean * 0.55) + MathHelper.clamp(-vy * 0.28 * u, -0.16, 0.22);

            Vec3d next = anchor
                    .add(trailDir.multiply(blowBack))
                    .add(downDir.multiply(drop))
                    .add(right.multiply(flutter + u * 0.035))
                    .add(back.multiply(lean * 0.08 * u + Math.cos(t + phaseOffset - u * 3.5) * 0.022 * u));

            double w0 = halfW * (1.0 - u0 * 0.22);
            double w1 = halfW * (1.0 - u * 0.22);

            float foldLight = 0.5f + 0.5f * (float) Math.sin(t + phaseOffset - u * 4.5);
            Color c0 = VisualFx.blend(mid, bright, foldLight * 0.75f);
            Color c1 = (s == segs) ? dark : VisualFx.blend(dark, mid, 0.55f + foldLight * 0.45f);

            Vec3d pL = prev.subtract(right.multiply(w0));
            Vec3d pR = prev.add(right.multiply(w0));
            Vec3d nL = next.subtract(right.multiply(w1));
            Vec3d nR = next.add(right.multiply(w1));

            ShapeRenderer.drawSolidQuad3D(event.context, event.renderer,
                    pL.x, pL.y, pL.z, pR.x, pR.y, pR.z, nR.x, nR.y, nR.z, nL.x, nL.y, nL.z,
                    c0, c0, c1, c1, true);
            ShapeRenderer.drawLine3D(event.context, event.renderer, pL.x, pL.y, pL.z, nL.x, nL.y, nL.z, trim, trim, true);
            ShapeRenderer.drawLine3D(event.context, event.renderer, pR.x, pR.y, pR.z, nR.x, nR.y, nR.z, trim, trim, true);
            if (s == segs) {
                ShapeRenderer.drawLine3D(event.context, event.renderer, nL.x, nL.y, nL.z, nR.x, nR.y, nR.z, trim, trim, true);
            }
            prev = next;
        }
    }
}
