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
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/**
 * Rotating true-additive 3D Magic Summoning / Rune Circle hovering smoothly beneath the player's feet.
 * Features double concentric additive rings, counter-rotating inscribed hexagram/octagram geometry,
 * outer arcane tick runes, floating 3D corner crystals, and rising luminous magic motes.
 */
public final class ArcaneCircle extends Module {
    private final EnumSetting style = addEnum("Style", "Celestial", new String[]{"Celestial", "Crimson Demon", "Golden Seraph", "Cyber Matrix", "Rainbow", "Theme"});
    private final EnumSetting sigil = addEnum("Sigil", "Hexagram", new String[]{"Hexagram", "Pentagram", "Octagram"});
    private final FloatSetting radius = new FloatSetting("Radius", 1.15f, 0.55f, 2.4f);
    private final FloatSetting spinSpeed = new FloatSetting("Spin Speed", 1.0f, 0.0f, 3.5f);
    private final BoolSetting crystals = new BoolSetting("Corner Crystals", true);
    private final BoolSetting risingMotes = new BoolSetting("Rising Motes", true);
    private final BoolSetting firstPerson = new BoolSetting("First Person", true);
    private final BoolSetting otherPlayers = new BoolSetting("Other Players", false);
    private final ColorSetting customColor = new ColorSetting("Custom Color", new Color(115, 205, 255, 240));

    public ArcaneCircle() {
        super("Arcane Circle", "Glowing rotating 3D magic rune circle under your feet with inscribed sigils & rising motes.", Category.Visual.ordinal());
        settings.add(radius);
        settings.add(spinSpeed);
        settings.add(crystals);
        settings.add(risingMotes);
        settings.add(firstPerson);
        settings.add(otherPlayers);
        settings.add(customColor);
        customColor.visibleWhen(v -> "Theme".equals(style.getValue()));
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || mc.options == null) return;
        boolean isFirst = mc.options.getPerspective().isFirstPerson();
        double tSec = VisualFx.timeSec();
        int segs = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 32 : 56;

        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player == mc.player) {
                if (isFirst && !firstPerson.getValue()) continue;
            } else {
                if (!otherPlayers.getValue() || player.isRemoved()) continue;
                if (mc.player.squaredDistanceTo(player) > 48.0 * 48.0) continue;
            }
            renderCircle(event, player, tSec, segs);
        }
    }

    private void renderCircle(Render3DEvent event, PlayerEntity player, double tSec, int segs) {
        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(player);
        Vec3d pos = pf.pos;
        double t = tSec * 1.2 * spinSpeed.getValue() + player.getId();
        double pulse = 1.0 + Math.sin(tSec * 3.2 + player.getId()) * 0.035;
        double r = radius.getValue() * pulse;
        double y = pos.y + 0.035;

        Color[] pal = resolvePalette(tSec);
        Color primary = pal[0];
        Color secondary = pal[1];
        Color hotCore = VisualFx.blend(primary, Color.WHITE, 0.72f);
        Color zero = VisualFx.withAlpha(primary, 0);

        // 1. Soft additive ground aura glow pool
        ShapeRenderer.drawGlowDisc3D(event.context, event.renderer, (float) pos.x, (float) y - 0.01f, (float) pos.z,
                (float) (r * 1.18), VisualFx.withAlpha(primary, 42), zero, true);

        // 2. Outer double concentric rune rings + inner core ring + twin orbiting energy comets
        VisualFx.drawVolumetricRing(event, pos.x, y, pos.z, r, 0.075, 0, 0, segs, VisualFx.withAlpha(primary, 115), zero, true);
        VisualFx.drawVolumetricRing(event, pos.x, y, pos.z, r, 0.018, 0, 0, segs, VisualFx.withAlpha(hotCore, 248), VisualFx.withAlpha(primary, 95), true);
        VisualFx.drawVolumetricRing(event, pos.x, y, pos.z, r * 0.84, 0.014, 0, 0, segs, VisualFx.withAlpha(secondary, 220), VisualFx.withAlpha(secondary, 0), true);
        VisualFx.drawVolumetricRing(event, pos.x, y, pos.z, r * 0.42, 0.016, 0, 0, segs, VisualFx.withAlpha(hotCore, 215), zero, true);

        // Twin glowing orbital comet arcs racing around the outer perimeter
        for (int comet = 0; comet < 2; comet++) {
            double cAng = t * 1.55 + comet * Math.PI;
            double cRad = r * 1.03;
            double px = pos.x + Math.cos(cAng) * cRad;
            double pz = pos.z + Math.sin(cAng) * cRad;
            Color cCol = (comet == 0) ? primary : secondary;
            VisualFx.drawGlowSprite(event, px, y + 0.02, pz, 0.16f, VisualFx.withAlpha(cCol, 210));
            VisualFx.drawGlowSprite(event, px, y + 0.02, pz, 0.065f, new Color(255, 255, 255, 250));
            for (int s = 1; s <= 5; s++) {
                double pa = cAng - s * 0.12;
                double nx = pos.x + Math.cos(pa) * cRad;
                double nz = pos.z + Math.sin(pa) * cRad;
                float fA = 1f - (s - 1) / 5f;
                float fB = 1f - s / 5f;
                VisualFx.drawGlowRibbon3D(event, px, y + 0.02, pz, nx, y + 0.02, nz,
                        0.024 * fA, 0.024 * fB,
                        VisualFx.withAlpha(cCol, Math.round(210 * fA)),
                        VisualFx.withAlpha(cCol, Math.round(210 * fB)), true);
                px = nx;
                pz = nz;
            }
        }

        // 3. Rotating arcane rune ticks between outer ring & inner band (16 rune segments)
        int runes = 16;
        for (int i = 0; i < runes; i++) {
            double ang = -t * 0.85 + (Math.PI * 2.0 * i) / runes;
            double rIn = r * 0.855;
            double rOut = r * 0.985;
            Color rc = (i % 2 == 0) ? VisualFx.withAlpha(hotCore, 225) : VisualFx.withAlpha(secondary, 195);
            VisualFx.drawGlowRibbon3D(event,
                    pos.x + Math.cos(ang) * rIn, y + 0.004, pos.z + Math.sin(ang) * rIn,
                    pos.x + Math.cos(ang) * rOut, y + 0.004, pos.z + Math.sin(ang) * rOut,
                    0.016, 0.016, rc, rc, true);
        }

        // 4. Inscribed glowing star sigil (Hexagram / Pentagram / Octagram)
        String sMode = sigil.getValue();
        double sigR = r * 0.83;
        Color sigGlow = VisualFx.withAlpha(primary, 150);
        Color sigWhite = VisualFx.withAlpha(hotCore, 245);

        if ("Pentagram".equals(sMode)) {
            drawStarPolygon(event, pos.x, y + 0.006, pos.z, sigR, 5, 2, t * 0.75, sigGlow, sigWhite);
        } else if ("Octagram".equals(sMode)) {
            drawStarPolygon(event, pos.x, y + 0.006, pos.z, sigR, 4, 1, t * 0.65, sigGlow, sigWhite);
            drawStarPolygon(event, pos.x, y + 0.006, pos.z, sigR, 4, 1, t * 0.65 + Math.PI / 4.0, VisualFx.withAlpha(secondary, 165), sigWhite);
        } else {
            // Hexagram: two interlocking equilateral triangles
            drawStarPolygon(event, pos.x, y + 0.006, pos.z, sigR, 3, 1, t * 0.70, sigGlow, sigWhite);
            drawStarPolygon(event, pos.x, y + 0.006, pos.z, sigR, 3, 1, t * 0.70 + Math.PI, VisualFx.withAlpha(secondary, 165), sigWhite);
        }

        // 5. Floating faceted 3D arcane crystals orbiting the vertices
        if (crystals.getValue()) {
            int pts = "Pentagram".equals(sMode) ? 5 : ("Octagram".equals(sMode) ? 4 : 6);
            for (int k = 0; k < pts; k++) {
                double a = t * 0.70 + (Math.PI * 2.0 * k) / pts;
                double cx = pos.x + Math.cos(a) * sigR;
                double cz = pos.z + Math.sin(a) * sigR;
                double cy = y + 0.14 + Math.sin(tSec * 4.0 + k * 1.4) * 0.045;
                Color cc = (k % 2 == 0) ? primary : secondary;
                VisualFx.drawCrystal3D(event, cx, cy, cz, 0.036, 0.085, 0.036,
                        Color.WHITE, VisualFx.withAlpha(cc, 225), VisualFx.withAlpha(cc.darker(), 210), true);
                VisualFx.drawGlowSprite(event, cx, cy, cz, 0.14f, VisualFx.withAlpha(cc, 155));
                VisualFx.drawGlowSprite(event, cx, cy, cz, 0.05f, new Color(255, 255, 255, 240));
            }
        }

        // 6. Rising vertical luminous magic motes drifting upward from the circle rim
        if (risingMotes.getValue()) {
            int moteCount = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 6 : 12;
            for (int m = 0; m < moteCount; m++) {
                double cycle = (tSec * 0.55 + m * 0.37) % 1.0;
                double ang = (Math.PI * 2.0 * m) / moteCount + t * 0.45 + cycle * 0.85;
                double mr = r * (0.72 + (m % 3) * 0.11);
                double mx = pos.x + Math.cos(ang) * mr;
                double mz = pos.z + Math.sin(ang) * mr;
                double my = y + cycle * Math.max(0.75, pf.smoothHeight * 0.92);
                float fade = (float) Math.sin(cycle * Math.PI);
                Color mcCol = (m % 2 == 0) ? primary : secondary;
                VisualFx.drawGlowSprite(event, mx, my, mz, 0.09f * fade, VisualFx.withAlpha(mcCol, Math.round(185 * fade)));
                VisualFx.drawGlowSprite(event, mx, my, mz, 0.035f * fade, VisualFx.withAlpha(Color.WHITE, Math.round(235 * fade)));
            }
        }
    }

    private static void drawStarPolygon(Render3DEvent event, double cx, double cy, double cz,
                                        double r, int vertices, int step, double rot, Color glowCol, Color coreCol) {
        for (int i = 0; i < vertices; i++) {
            double a0 = rot + (Math.PI * 2.0 * i) / vertices;
            double a1 = rot + (Math.PI * 2.0 * ((i + step) % vertices)) / vertices;
            double x0 = cx + Math.cos(a0) * r, z0 = cz + Math.sin(a0) * r;
            double x1 = cx + Math.cos(a1) * r, z1 = cz + Math.sin(a1) * r;
            VisualFx.drawGlowRibbon3D(event, x0, cy, z0, x1, cy, z1, 0.042, 0.042, glowCol, glowCol, true);
            VisualFx.drawGlowRibbon3D(event, x0, cy, z0, x1, cy, z1, 0.014, 0.014, coreCol, coreCol, true);
        }
    }

    private Color[] resolvePalette(double tSec) {
        String st = style.getValue();
        if ("Rainbow".equals(st)) {
            float h = (float) ((tSec * 0.22) % 1.0);
            return new Color[]{Color.getHSBColor(h, 0.86f, 1.0f), Color.getHSBColor((h + 0.16f) % 1f, 0.86f, 1.0f)};
        }
        if ("Crimson Demon".equals(st)) {
            return new Color[]{new Color(255, 45, 78), new Color(255, 138, 42)};
        }
        if ("Golden Seraph".equals(st)) {
            return new Color[]{new Color(255, 212, 92), new Color(255, 245, 195)};
        }
        if ("Cyber Matrix".equals(st)) {
            return new Color[]{new Color(38, 255, 175), new Color(64, 210, 255)};
        }
        if ("Theme".equals(st)) {
            Color c = UiMath.resolveColor(customColor.getValue(), true);
            return new Color[]{c, VisualFx.blend(c, Color.WHITE, 0.4f)};
        }
        // Celestial default: luminous azure + ethereal orchid violet
        return new Color[]{new Color(88, 205, 255), new Color(195, 118, 255)};
    }
}
