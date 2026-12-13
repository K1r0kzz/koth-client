package dev.koth.addon.module;

import dev.koth.data.CameraMatrices;
import dev.koth.render.BlurredRoundedRectShader;
import dev.koth.render.BufferSource;
import dev.koth.render.RoundedRectShader;
import dev.koth.render.ShapeRenderer;
import dev.koth.ui.aurora.AuroraState;
import org.joml.Matrix4f;

import java.awt.Color;

/**
 * Unified Apple-visionOS / Liquid Glass 2D HUD surface renderer for Render2D shader widgets.
 * Renders layered depth shadow, live frosted backdrop blur, translucent refractive glass fill,
 * curved top specular sheen, hairline inner glass bevel, and luminous accent rim with minimal allocations.
 */
public final class HudGlass {
    private HudGlass() {}

    private static final Color SHADOW_DEEP = new Color(3, 5, 11, 52);
    private static final Color SHADOW_SOFT = new Color(4, 6, 12, 86);
    private static final Color GLASS_BODY_BLUR = new Color(11, 15, 27, 124);
    private static final Color GLASS_BODY_SOLID = new Color(12, 16, 28, 184);
    private static final Color TOP_SHEEN_WIDE = new Color(255, 255, 255, 18);
    private static final Color TOP_SHEEN_CRISP = new Color(255, 255, 255, 30);
    private static final Color INNER_BEVEL = new Color(255, 255, 255, 44);
    private static final Color HAIRLINE_DIV = new Color(255, 255, 255, 46);
    private static final Color SLOT_WELL = new Color(255, 255, 255, 18);

    public static void drawPanel(BufferSource buffers, CameraMatrices context, Matrix4f m,
                                 float x, float y, float w, float h, float radius,
                                 Color accent, float alpha, boolean blur) {
        if (alpha <= 0.02f || w <= 1f || h <= 1f) return;
        float r = Math.min(radius, Math.min(w, h) * 0.48f);
        boolean doBlur = blur && !"Performance".equalsIgnoreCase(AuroraState.visualQuality) && alpha > 0.20f;
        float glowMul = Math.max(0.4f, Math.min(1.8f, AuroraState.borderGlowStrength));

        // 1. Dual-tier ambient elevation shadow beneath the floating crystal glass
        RoundedRectShader.drawRoundedRect(buffers, context, m,
                x - 2.0f, y + 2.0f, w + 4.0f, h + 3.4f,
                scaleA(SHADOW_DEEP, alpha), r + 2.2f);
        RoundedRectShader.drawRoundedRect(buffers, context, m,
                x - 1.1f, y + 1.1f, w + 2.2f, h + 1.8f,
                scaleA(SHADOW_SOFT, alpha), r + 1.3f);

        // 2. Iridescent outer Liquid Glass luminous halo
        if (AuroraState.liquidEffects && accent != null) {
            RoundedRectShader.drawRoundedRect(buffers, context, m,
                    x - 2.2f, y - 2.2f, w + 4.4f, h + 4.4f,
                    new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), clampByte(18f * alpha * glowMul)), r + 2.4f);
            RoundedRectShader.drawRoundedRect(buffers, context, m,
                    x - 1.2f, y - 1.2f, w + 2.4f, h + 2.4f,
                    new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), clampByte(30f * alpha * glowMul)), r + 1.4f);
        }

        // 3. Real live frosted backdrop blur
        if (doBlur) {
            BlurredRoundedRectShader.drawBlurredRect(buffers, context, m, x, y, w, h, 6, r);
        }

        // 4. Translucent crystal obsidian-glass body (clearer over live blur for VisionOS vibrancy)
        Color body = doBlur ? GLASS_BODY_BLUR : GLASS_BODY_SOLID;
        RoundedRectShader.drawRoundedRect(buffers, context, m, x, y, w, h, scaleA(body, alpha), r);

        // 5. Dual-stage top crystal meniscus + subtle bottom caustic accent bounce
        if (w > 6f && h > 6f) {
            float inR = Math.max(1.2f, r - 1.0f);
            float sheen1 = Math.max(3.0f, Math.min(h * 0.46f, 12.0f));
            float sheen2 = Math.max(1.8f, Math.min(h * 0.22f, 5.5f));
            RoundedRectShader.drawRoundedRect(buffers, context, m,
                    x + 1.0f, y + 0.8f, w - 2.0f, sheen1, scaleA(TOP_SHEEN_WIDE, alpha), inR);
            RoundedRectShader.drawRoundedRect(buffers, context, m,
                    x + 1.2f, y + 0.8f, w - 2.4f, sheen2, scaleA(TOP_SHEEN_CRISP, alpha), inR);
            if (accent != null && h > 10f && AuroraState.liquidEffects) {
                float botH = Math.max(2.2f, Math.min(h * 0.28f, 6.5f));
                RoundedRectShader.drawRoundedRect(buffers, context, m,
                        x + 1.2f, y + h - botH - 0.8f, w - 2.4f, botH,
                        new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), clampByte(22f * alpha * glowMul)), inR);
            }
        }

        // 6. Crisp hairline inner glass bevel + luminous outer Fresnel rim
        if (w > 4f && h > 4f) {
            ShapeRenderer.drawRoundedRectOutline(buffers, context, m,
                    x + 0.85f, y + 0.85f, x + w - 0.85f, y + h - 0.85f,
                    scaleA(INNER_BEVEL, alpha), Math.max(1.0f, r - 0.85f), 0.72f);
        }
        Color rim = accent != null
                ? new Color(Math.min(255, accent.getRed() + 36), Math.min(255, accent.getGreen() + 36), Math.min(255, accent.getBlue() + 40), clampByte(168f * alpha))
                : new Color(225, 236, 255, clampByte(108f * alpha));
        ShapeRenderer.drawRoundedRectOutline(buffers, context, m, x, y, x + w, y + h, rim, r, 1.0f);
    }

    public static void drawInsetWell(BufferSource buffers, CameraMatrices context, Matrix4f m,
                                     float x, float y, float w, float h, float radius, float alpha) {
        RoundedRectShader.drawRoundedRect(buffers, context, m, x, y, w, h, scaleA(SLOT_WELL, alpha), radius);
    }

    public static void drawDivider(BufferSource buffers, CameraMatrices context, Matrix4f m,
                                   float x, float y, float w, float h, float alpha) {
        RoundedRectShader.drawRoundedRect(buffers, context, m, x, y, w, h, scaleA(HAIRLINE_DIV, alpha), 0.4f);
    }

    private static Color scaleA(Color c, float alpha) {
        if (alpha >= 0.995f) return c;
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), clampByte(c.getAlpha() * alpha));
    }

    private static int clampByte(float v) {
        int i = Math.round(v);
        return i < 0 ? 0 : (i > 255 ? 255 : i);
    }
}
