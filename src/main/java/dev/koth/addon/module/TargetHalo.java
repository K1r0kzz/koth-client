package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.client.KothVisuals;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/** Dual counter-oscillating true-additive 3D plasma helix aura, glowing skirt & comet-tailed orbs around target. */
public final class TargetHalo extends Module {
    private final FloatSetting range = new FloatSetting("Range", 18f, 3f, 40f);
    private final FloatSetting ringScale = new FloatSetting("Ring Scale", 1.15f, 0.5f, 2.2f);
    private final FloatSetting speed = new FloatSetting("Speed", 1.8f, 0.3f, 5.0f);
    private final BoolSetting healthColor = new BoolSetting("Health Color", false);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", true);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Color", new Color(110, 210, 255, 225));

    public TargetHalo() {
        super("Target Halo", "Dual additive 3D plasma helix wave, light skirt & orbiting orbs around your target.", Category.Visual.ordinal());
        settings.add(range);
        settings.add(ringScale);
        settings.add(speed);
        settings.add(healthColor);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(color);
        color.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue() && !healthColor.getValue());
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null) return;
        PlayerEntity target = null;
        double bestDistSq = range.getValue() * range.getValue();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || p.isRemoved() || !p.isAlive()) continue;
            if (KothVisuals.botFilter != null && !KothVisuals.botFilter.isValidTarget(p)) continue;
            if (KothVisuals.friendManager != null && KothVisuals.friendManager.isFriend(p.getName().getString())) continue;
            double dSq = mc.player.squaredDistanceTo(p);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                target = p;
            }
        }
        if (target == null) return;

        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(target);
        Vec3d pos = pf.pos;
        double tSec = VisualFx.timeSec();
        float h = (float) Math.max(0.55, pf.smoothHeight);
        float r = target.getWidth() * 0.94f * ringScale.getValue();
        double t = tSec * 2.6 * speed.getValue();
        double waveSin = Math.sin(t);
        float waveY = (float) (pos.y + h * (0.5 + 0.44 * waveSin));
        float tailMag = Math.min(0.44f, h * 0.30f);
        float tailDir = Math.cos(t) >= 0 ? -tailMag : tailMag;
        float tailY = MathHelper.clamp(waveY + tailDir, (float) pos.y + 0.02f, (float) pos.y + h + 0.12f);

        Color c;
        if (healthColor.getValue()) {
            float hpRatio = MathHelper.clamp((target.getHealth() + target.getAbsorptionAmount()) / Math.max(1f, target.getMaxHealth()), 0f, 1f);
            c = new Color(Math.round(240 * (1f - hpRatio) + 60 * hpRatio), Math.round(65 * (1f - hpRatio) + 240 * hpRatio), 105);
        } else if (rainbow.getValue()) {
            c = Color.getHSBColor((float) ((tSec * 0.28) % 1.0), 0.85f, 1.0f);
        } else {
            c = UiMath.resolveColor(color.getValue(), themeColor.getValue());
        }

        // Dynamic combat hit-flash surge whenever the target takes damage
        float hurtSurge = target.hurtTime > 0 ? MathHelper.clamp(target.hurtTime / 10.0f, 0f, 1f) : 0f;
        if (hurtSurge > 0.01f) {
            c = VisualFx.blend(c, new Color(255, 86, 118), hurtSurge * 0.65f);
            r *= (1.0f + hurtSurge * 0.10f);
        }

        Color bright = VisualFx.withAlpha(VisualFx.blend(c, Color.WHITE, 0.58f + hurtSurge * 0.30f), 252);
        Color soft = VisualFx.withAlpha(c, 165);
        Color skirtTop = VisualFx.withAlpha(c, 145);
        Color skirtBot = VisualFx.withAlpha(c, 0);

        // True additive glowing plasma skirt trailing behind the oscillating scanning ring
        int segs = 40;
        for (int i = 0; i < segs; i++) {
            double a0 = (Math.PI * 2.0 * i) / segs;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segs;
            double x0 = pos.x + Math.cos(a0) * r, z0 = pos.z + Math.sin(a0) * r;
            double x1 = pos.x + Math.cos(a1) * r, z1 = pos.z + Math.sin(a1) * r;
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    x0, waveY, z0, x1, waveY, z1,
                    x1, tailY, z1, x0, tailY, z0,
                    skirtTop, skirtTop, skirtBot, skirtBot, true);
        }

        // Primary blazing scanning ring + tilted counter-oscillating aura ring + ground anchor ring
        ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) pos.x, waveY, (float) pos.z, r, 0.032f, 0.20f, bright, soft);
        VisualFx.drawVolumetricRing(event, pos.x, pos.y + h * 0.5, pos.z, r * 1.05, 0.025,
                Math.sin(t * 0.7) * 0.45, Math.cos(t * 0.7) * 0.45, 40,
                VisualFx.withAlpha(c, 185), VisualFx.withAlpha(c, 0), true);
        ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) pos.x, (float) pos.y + 0.03f, (float) pos.z, r * 1.08f, 0.020f, 0.14f, Color.WHITE, soft);

        // 3 luminous orbiting plasma spheres with volumetric comet tails
        for (int k = 0; k < 3; k++) {
            double ang = t * 1.45 + k * (Math.PI * 2.0 / 3.0);
            double ox = pos.x + Math.cos(ang) * r;
            double oz = pos.z + Math.sin(ang) * r;
            double px = ox, pz = oz;
            for (int s = 1; s <= 5; s++) {
                double pa = ang - s * 0.14;
                double nx = pos.x + Math.cos(pa) * r;
                double nz = pos.z + Math.sin(pa) * r;
                float fA = 1f - (s - 1) / 5f;
                float fB = 1f - s / 5f;
                VisualFx.drawGlowRibbon3D(event, px, waveY, pz, nx, waveY, nz,
                        0.034 * fA, 0.034 * fB,
                        VisualFx.withAlpha(c, Math.round(215 * fA)),
                        VisualFx.withAlpha(c, Math.round(215 * fB)), true);
                px = nx; pz = nz;
            }
            VisualFx.drawGlowSprite(event, ox, waveY, oz, 0.17f, VisualFx.withAlpha(c, 215));
            VisualFx.drawGlowSprite(event, ox, waveY, oz, 0.068f, Color.WHITE);
        }
    }
}
