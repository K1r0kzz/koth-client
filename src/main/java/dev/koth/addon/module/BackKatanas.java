package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/**
 * True 3D Extruded Twin Crossed Back Katanas:
 *  - Full 3D PoseFrame torso alignment (lies flush across your back in standing, sneaking, crawling, swimming & elytra!)
 *  - Solid 3D rectangular curved scabbards + gold trim + golden Tsuba handguards + wrapped hilts + blade sparkles
 */
public final class BackKatanas extends Module {
    private final EnumSetting style = addEnum("Style", "Gold Obsidian", new String[]{"Gold Obsidian", "Cyber Neon", "Crimson Blood", "Theme"});
    private final FloatSetting scale = new FloatSetting("Scale", 1.08f, 0.6f, 1.8f);
    private final BoolSetting sparkles = new BoolSetting("Sparkles", true);
    private final ColorSetting accentColor = new ColorSetting("Trim Color", new Color(255, 218, 96, 255));
    private final BoolSetting firstPerson = new BoolSetting("First Person", false);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", false);

    public BackKatanas() {
        super("Back Katanas", "True 3D extruded twin crossed katanas with golden tsuba guards, wrapped hilts & sparkles.", Category.Visual.ordinal());
        settings.add(scale);
        settings.add(sparkles);
        settings.add(accentColor);
        settings.add(firstPerson);
        settings.add(otherPlayers);
        accentColor.visibleWhen(v -> "Gold Obsidian".equals(style.getValue()));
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
            renderKatanas(event, player, tSec);
        }
    }

    private void renderKatanas(Render3DEvent event, PlayerEntity player, double tSec) {
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        if (pf.sleeping) return;

        Vec3d center = pf.back;
        Vec3d right = pf.left;
        Vec3d up = pf.torsoUp;
        Vec3d back = pf.torsoBack;
        double sc = scale.getValue();

        Color trim = resolveTrim();
        Color bodyFront = resolveBody();
        Color bodySide = VisualFx.blend(bodyFront, trim, 0.42f);
        Color bodyBack = bodyFront.darker();
        Color highlight = VisualFx.blend(trim, Color.WHITE, 0.55f);

        for (int s = -1; s <= 1; s += 2) {
            double depthOff = (s < 0) ? 0.0 : 0.036 * sc;
            Vec3d origin = center.add(back.multiply(depthOff));

            double angle = Math.toRadians(41.0 * s);
            double sa = Math.sin(angle), ca = Math.cos(angle);
            // Blade axis d and perpendicular width axis w live purely in the torso (right, up) plane!
            Vec3d d = right.multiply(sa).add(up.multiply(ca));
            Vec3d wAxis = right.multiply(ca).add(up.multiply(-sa));

            double bladeBottom = -0.60 * sc;
            double tsubaPos = 0.27 * sc;
            double hiltTop = 0.62 * sc;
            double halfW = 0.027 * sc;
            double halfT = 0.014 * sc;
            Vec3d wVec = wAxis.multiply(halfW);
            Vec3d tVec = back.multiply(halfT);

            // 1. Curved 3D extruded Saya (scabbard) + gleaming golden ridge lines
            int segs = 7;
            for (int i = 0; i < segs; i++) {
                double u0 = (double) i / segs;
                double u1 = (double) (i + 1) / segs;
                double l0 = bladeBottom + (tsubaPos - bladeBottom) * u0;
                double l1 = bladeBottom + (tsubaPos - bladeBottom) * u1;
                double curv0 = Math.sin(u0 * Math.PI) * 0.028 * sc * s;
                double curv1 = Math.sin(u1 * Math.PI) * 0.028 * sc * s;

                Vec3d p0 = origin.add(d.multiply(l0)).add(wAxis.multiply(curv0));
                Vec3d p1 = origin.add(d.multiply(l1)).add(wAxis.multiply(curv1));

                float glint = 0.5f + 0.5f * (float) Math.sin(tSec * 4.0 - u0 * 5.0);
                Color edgeCol = VisualFx.blend(trim, highlight, glint * 0.7f);

                VisualFx.drawSolidBar3D(event, p0.x, p0.y, p0.z, p1.x, p1.y, p1.z,
                        wVec.x, wVec.y, wVec.z, tVec.x, tVec.y, tVec.z,
                        bodyFront, bodySide, bodyBack, true);
                Vec3d lEdge0 = p0.subtract(wVec).add(tVec);
                Vec3d lEdge1 = p1.subtract(wVec).add(tVec);
                Vec3d rEdge0 = p0.add(wVec).add(tVec);
                Vec3d rEdge1 = p1.add(wVec).add(tVec);
                ShapeRenderer.drawGlowLine3D(event.context, event.renderer,
                        lEdge0.x, lEdge0.y, lEdge0.z, lEdge1.x, lEdge1.y, lEdge1.z, edgeCol, highlight, true);
                ShapeRenderer.drawGlowLine3D(event.context, event.renderer,
                        rEdge0.x, rEdge0.y, rEdge0.z, rEdge1.x, rEdge1.y, rEdge1.z, highlight, edgeCol, true);
            }
            // Golden Kojiri bottom scabbard tip cap
            Vec3d tip = origin.add(d.multiply(bladeBottom));
            VisualFx.drawCrystal3D(event, tip.x, tip.y, tip.z, 0.024 * sc, 0.024 * sc, 0.024 * sc, highlight, trim, trim.darker(), true);

            // 2. Solid 3D Sculpted Golden Tsuba Handguard
            Vec3d g0 = origin.add(d.multiply(tsubaPos - 0.018 * sc));
            Vec3d g1 = origin.add(d.multiply(tsubaPos + 0.018 * sc));
            Vec3d gW = wAxis.multiply(0.095 * sc);
            Vec3d gT = back.multiply(0.024 * sc);
            VisualFx.drawSolidBar3D(event, g0.x, g0.y, g0.z, g1.x, g1.y, g1.z,
                    gW.x, gW.y, gW.z, gT.x, gT.y, gT.z,
                    highlight, trim, trim.darker(), true);

            // 3. 3D Wrapped Tsuka Hilt + Golden Diamond Bands + Pommel Cap
            Vec3d h0 = origin.add(d.multiply(tsubaPos + 0.018 * sc));
            Vec3d h1 = origin.add(d.multiply(hiltTop));
            Vec3d hwVec = wAxis.multiply(halfW * 0.82);
            Vec3d htVec = back.multiply(halfT * 0.9);
            VisualFx.drawSolidBar3D(event, h0.x, h0.y, h0.z, h1.x, h1.y, h1.z,
                    hwVec.x, hwVec.y, hwVec.z, htVec.x, htVec.y, htVec.z,
                    bodyFront.darker(), trim, bodyBack, true);
            for (int w = 1; w <= 5; w++) {
                Vec3d wp = h0.lerp(h1, w / 6.0);
                Vec3d wa = wp.subtract(hwVec).add(tVec);
                Vec3d wb = wp.add(hwVec).add(tVec);
                ShapeRenderer.drawGlowLine3D(event.context, event.renderer,
                        wa.x, wa.y, wa.z, wb.x, wb.y, wb.z, trim, highlight, true);
            }
            VisualFx.drawCrystal3D(event, h1.x, h1.y, h1.z, 0.026 * sc, 0.026 * sc, 0.026 * sc, Color.WHITE, highlight, trim, true);
            VisualFx.drawGlowSprite(event, h1.x, h1.y, h1.z, 0.085f * (float) sc, VisualFx.withAlpha(highlight, 130), true);

            // 4. Shimmering white & golden sparkles around the crossed blades
            if (sparkles.getValue()) {
                for (int sp = 0; sp < 4; sp++) {
                    double p = (tSec * 1.4 + sp * 0.29 + (s < 0 ? 0.0 : 0.5)) % 1.0;
                    double sl = bladeBottom + (tsubaPos - bladeBottom) * (0.12 + sp * 0.26);
                    Vec3d spPt = origin.add(d.multiply(sl))
                            .add(wAxis.multiply(Math.sin(tSec * 4.0 + sp * 2.1) * 0.16 * sc))
                            .add(up.multiply(Math.cos(tSec * 3.0 + sp) * 0.06 * sc))
                            .add(back.multiply(0.05 + p * 0.09));
                    int a = Math.round((float) (Math.sin(p * Math.PI) * 235.0));
                    VisualFx.drawGlowSprite(event, spPt.x, spPt.y, spPt.z, 0.068f * (float) sc, VisualFx.withAlpha(highlight, a), true);
                    VisualFx.drawGlowSprite(event, spPt.x, spPt.y, spPt.z, 0.028f * (float) sc, VisualFx.withAlpha(Color.WHITE, a), true);
                }
            }
        }
    }

    private Color resolveTrim() {
        return switch (style.getValue()) {
            case "Cyber Neon" -> new Color(85, 240, 255, 255);
            case "Crimson Blood" -> new Color(255, 65, 85, 255);
            case "Theme" -> UiMath.accentBrighter(255);
            default -> accentColor.getValue() != null ? accentColor.getValue() : new Color(255, 218, 96, 255);
        };
    }

    private Color resolveBody() {
        return switch (style.getValue()) {
            case "Cyber Neon" -> new Color(22, 32, 54, 252);
            case "Crimson Blood" -> new Color(36, 14, 18, 252);
            case "Theme" -> new Color(24, 24, 34, 252);
            default -> new Color(28, 24, 20, 252);
        };
    }
}
