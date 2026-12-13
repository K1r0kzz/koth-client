package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render2DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.ShapeRenderer;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import java.awt.Color;

/**
 * Temporally smoothed cinematic screen-edge vignette with organic double-beat low-health cardiac pulse,
 * smooth exponential damage-flash decay, and subtle environmental day/night exposure adaptation.
 */
public final class Vignette extends Module {
    private final FloatSetting intensity = new FloatSetting("Intensity", 0.35f, 0.05f, 0.85f);
    private final FloatSetting edgeWidth = new FloatSetting("Edge Size", 75f, 24f, 180f);
    private final BoolSetting lowHealthPulse = new BoolSetting("Low Health Pulse", true);
    private final IntSetting lowHealthAt = new IntSetting("Low Health At", 8, 2, 18);
    private final BoolSetting hurtFlash = new BoolSetting("Damage Flash", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", true);
    private final ColorSetting color = new ColorSetting("Color", new Color(25, 35, 65, 220));
    private final Matrix4f scratchMatrix = new Matrix4f();
    private final Vector4f zeroRadii = new Vector4f(0f);

    private float smoothLow = 0f;
    private float smoothHurt = 0f;
    private float smoothAlpha = 0f;
    private long lastFrameNs = 0L;

    public Vignette() {
        super("Vignette", "Adds a temporally smooth cinematic screen-edge vignette, low-health pulse, and damage flash.", Category.Visual.ordinal());
        settings.add(intensity);
        settings.add(edgeWidth);
        settings.add(lowHealthPulse);
        settings.add(lowHealthAt);
        settings.add(hurtFlash);
        settings.add(themeColor);
        settings.add(color);
        lowHealthAt.visibleWhen(v -> lowHealthPulse.getValue());
        color.visibleWhen(v -> !themeColor.getValue());
    }

    @Subscribe
    public void onRender2D(Render2DEvent event) {
        if (mc.player == null || mc.world == null || mc.getWindow() == null) return;
        if (dev.koth.ui.mc.Overlay.visible) return;
        VisualEnvironment.update(mc);

        long nowNs = System.nanoTime();
        float dt = (lastFrameNs == 0L) ? 0.016f : MathHelper.clamp((nowNs - lastFrameNs) * 1e-9f, 0.001f, 0.08f);
        lastFrameNs = nowNs;

        float w = mc.getWindow().getScaledWidth();
        float h = mc.getWindow().getScaledHeight();
        float d = Math.min(edgeWidth.getValue(), Math.min(w, h) * 0.34f);

        float hp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        float targetLow = (lowHealthPulse.getValue() && hp <= lowHealthAt.getValue())
                ? MathHelper.clamp(1f - (hp / Math.max(1f, lowHealthAt.getValue())) * 0.45f, 0.45f, 1.0f) : 0f;
        float targetHurt = (hurtFlash.getValue() && mc.player.hurtTime > 0)
                ? MathHelper.clamp(mc.player.hurtTime / 10.0f, 0f, 1f) : 0f;

        smoothLow += (targetLow - smoothLow) * (1f - (float) Math.exp(-7.5 * dt));
        // Instant attack on hurt, silky exponential release
        if (targetHurt > smoothHurt) {
            smoothHurt = targetHurt;
        } else {
            smoothHurt += (targetHurt - smoothHurt) * (1f - (float) Math.exp(-10.0 * dt));
        }

        Color base = UiMath.resolveColor(color.getValue(), themeColor.getValue());
        Color danger = new Color(230, 38, 56);
        float dangerMix = Math.max(smoothLow * 0.92f, smoothHurt * 0.85f);
        if (dangerMix > 0.01f) {
            base = VisualFx.blend(base, danger, dangerMix);
        }

        // Organic double-beat cardiac curve at low health (monotonic VisualFx.timeSec — zero phase jumps!)
        double beatT = (VisualFx.timeSec() * 1.45) % 1.0;
        float beat1 = (float) Math.exp(-Math.pow((beatT - 0.16) * 10.0, 2.0));
        float beat2 = (float) Math.exp(-Math.pow((beatT - 0.36) * 12.0, 2.0)) * 0.65f;
        float cardiac = Math.min(1f, beat1 + beat2);

        // Subtle exposure adaptation: slightly lighter in bright outdoor noon, richer at night/underwater
        float envMul = mc.player.isSubmergedInWater() ? 1.15f : (0.88f + 0.20f * (1.0f - VisualEnvironment.dayFactor));
        float targetAlpha = intensity.getValue() * envMul
                + 0.30f * smoothLow * (0.35f + 0.65f * cardiac)
                + 0.26f * smoothHurt;
        targetAlpha = MathHelper.clamp(targetAlpha, 0.04f, 0.84f);
        smoothAlpha += (targetAlpha - smoothAlpha) * (1f - (float) Math.exp(-12.0 * dt));

        Color edge = new Color(base.getRed(), base.getGreen(), base.getBlue(), MathHelper.clamp(Math.round(255f * smoothAlpha), 0, 255));
        Color corner = new Color(base.getRed(), base.getGreen(), base.getBlue(), MathHelper.clamp(Math.round(255f * Math.min(0.95f, smoothAlpha * 1.18f)), 0, 255));
        Color clear = new Color(base.getRed(), base.getGreen(), base.getBlue(), 0);
        Matrix4f m = scratchMatrix.identity();

        ShapeRenderer.drawGradientRoundedRect(m, d, 0f, w - d, d, clear, clear, edge, edge, zeroRadii);
        ShapeRenderer.drawGradientRoundedRect(m, d, h - d, w - d, h, edge, edge, clear, clear, zeroRadii);
        ShapeRenderer.drawGradientRoundedRect(m, 0f, d, d, h - d, edge, clear, clear, edge, zeroRadii);
        ShapeRenderer.drawGradientRoundedRect(m, w - d, d, w, h - d, clear, edge, edge, clear, zeroRadii);
        ShapeRenderer.drawGradientRoundedRect(m, 0f, 0f, d, d, edge, clear, edge, corner, zeroRadii);
        ShapeRenderer.drawGradientRoundedRect(m, w - d, 0f, w, d, clear, edge, corner, edge, zeroRadii);
        ShapeRenderer.drawGradientRoundedRect(m, 0f, h - d, d, h, corner, edge, clear, edge, zeroRadii);
        ShapeRenderer.drawGradientRoundedRect(m, w - d, h - d, w, h, edge, corner, edge, clear, zeroRadii);
    }

    @Override
    public void onDisable() {
        smoothLow = smoothHurt = smoothAlpha = 0f;
        lastFrameNs = 0L;
    }
}
