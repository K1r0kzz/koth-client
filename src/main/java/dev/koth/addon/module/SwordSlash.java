package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.AttackEntityEvent;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Anime / RPG 3D Glowing Energy Sword Slash Arc sweeping across your blade trajectory on attacks & swings!
 * Built with true-additive curved plasma crescents, a white-hot razor leading edge, and flying sparks.
 */
public final class SwordSlash extends Module {
    private static final class SlashArc {
        final double x, y, z;
        final double yawRad, pitchRad;
        final double rollRad;
        final boolean reverseDir;
        final double startSec;
        final boolean critStyle;

        SlashArc(double x, double y, double z, double yawRad, double pitchRad, double rollRad, boolean reverseDir, double startSec, boolean critStyle) {
            this.x = x; this.y = y; this.z = z;
            this.yawRad = yawRad; this.pitchRad = pitchRad; this.rollRad = rollRad;
            this.reverseDir = reverseDir; this.startSec = startSec; this.critStyle = critStyle;
        }
    }

    private final EnumSetting style = addEnum("Style", "Katana Crescent", new String[]{"Katana Crescent", "Twin X-Slash", "Sakura Flash", "Void Cleave", "Flame Arc", "Theme"});
    private final BoolSetting onEverySwing = new BoolSetting("On Every Swing", true);
    private final FloatSetting radius = new FloatSetting("Slash Radius", 1.75f, 0.9f, 3.2f);
    private final FloatSetting duration = new FloatSetting("Duration (s)", 0.34f, 0.14f, 0.85f);
    private final BoolSetting followPlayer = new BoolSetting("Follow Player", true);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting customColor = new ColorSetting("Custom Color", new Color(110, 215, 255, 250));

    private final List<SlashArc> slashes = new ArrayList<>();
    private int comboStep = 0;
    private double lastSpawnSec = -1.0;
    private boolean prevSwinging = false;
    private Object lastWorld = null;

    public SwordSlash() {
        super("Sword Slash", "Renders dramatic glowing anime 3D crescent energy slash waves when attacking or swinging.", Category.Visual.ordinal());
        settings.add(onEverySwing);
        settings.add(radius);
        settings.add(duration);
        settings.add(followPlayer);
        settings.add(rainbow);
        settings.add(customColor);
        customColor.visibleWhen(v -> "Theme".equals(style.getValue()) && !rainbow.getValue());
    }

    @Subscribe
    public void onAttack(AttackEntityEvent event) {
        if (mc.player == null || mc.world == null) return;
        spawnSlash(true);
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            slashes.clear();
            lastWorld = null;
            prevSwinging = false;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            slashes.clear();
        }
        boolean swinging = mc.player.handSwinging && mc.player.handSwingTicks <= 1;
        if (onEverySwing.getValue() && swinging && !prevSwinging) {
            spawnSlash(false);
        }
        prevSwinging = swinging;
    }

    private void spawnSlash(boolean isAttack) {
        double now = VisualFx.timeSec();
        if (now - lastSpawnSec < 0.095) return;
        lastSpawnSec = now;
        if (mc.player == null) return;

        VisualFx.PoseFrame pf = VisualFx.getPoseFrame(mc.player);
        double yawRad = Math.toRadians(VisualFx.lerpHeadYaw(mc.player));
        double pitchRad = Math.toRadians(VisualFx.lerpPitch(mc.player));
        double ey = pf.pos.y + pf.smoothEyeHeight - 0.14;

        double[] rolls = {Math.toRadians(22.0), Math.toRadians(-24.0), Math.toRadians(6.0), Math.toRadians(-38.0)};
        double roll = rolls[comboStep % rolls.length];
        boolean rev = (comboStep & 1) == 1;
        comboStep++;

        if (slashes.size() >= 10) slashes.remove(0);
        slashes.add(new SlashArc(pf.pos.x, ey, pf.pos.z, yawRad, pitchRad, roll, rev, now, isAttack));

        // Twin X-Slash spawns a paired counter-diagonal crescent right alongside!
        if ("Twin X-Slash".equals(style.getValue())) {
            slashes.add(new SlashArc(pf.pos.x, ey, pf.pos.z, yawRad, pitchRad, -roll - 0.18, !rev, now + 0.020, isAttack));
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || slashes.isEmpty()) return;
        double now = VisualFx.timeSec();
        double maxAge = Math.max(0.12, duration.getValue());
        VisualFx.PoseFrame pf = followPlayer.getValue() ? VisualFx.getPoseFrame(mc.player) : null;
        Vec3d playerPos = pf != null ? pf.pos : null;
        double playerEyeY = pf != null ? pf.pos.y + pf.smoothEyeHeight - 0.14 : 0.0;

        Iterator<SlashArc> it = slashes.iterator();
        while (it.hasNext()) {
            SlashArc arc = it.next();
            if (now < arc.startSec) continue;
            float t = (float) ((now - arc.startSec) / maxAge);
            if (t >= 1.0f) {
                it.remove();
                continue;
            }
            double cx = playerPos != null ? playerPos.x : arc.x;
            double cy = playerPos != null ? playerEyeY : arc.y;
            double cz = playerPos != null ? playerPos.z : arc.z;
            renderArc(event, arc, cx, cy, cz, t, now);
        }
    }

    private void renderArc(Render3DEvent event, SlashArc arc, double cx, double cy, double cz, float t, double nowSec) {
        // Basis vectors aligned to look direction + slash roll angle
        double cyaw = Math.cos(arc.yawRad), syaw = Math.sin(arc.yawRad);
        double cpitch = Math.cos(arc.pitchRad), spitch = Math.sin(arc.pitchRad);

        // Forward vector in Minecraft coordinates: (-sin(yaw)*cos(pitch), -sin(pitch), cos(yaw)*cos(pitch))
        double fx = -syaw * cpitch;
        double fy = -spitch;
        double fz = cyaw * cpitch;

        // Horizontal right vector: (-cos(yaw), 0, -sin(yaw)) -> wait: right of look = cross(fwd, up)
        // cross((-sinY*cosP, -sinP, cosY*cosP), (0, 1, 0)) = (-cosY*cosP, 0, -sinY*cosP) normalized = (-cosY, 0, -sinY)
        double rx0 = -cyaw, ry0 = 0.0, rz0 = -syaw;
        // Local up = cross(right, fwd)
        double ux0 = ry0 * fz - rz0 * fy;
        double uy0 = rz0 * fx - rx0 * fz;
        double uz0 = rx0 * fy - ry0 * fx;

        // Apply roll tilt around forward axis
        double cr = Math.cos(arc.rollRad), sr = Math.sin(arc.rollRad);
        double rx = rx0 * cr + ux0 * sr;
        double ry = ry0 * cr + uy0 * sr;
        double rz = rz0 * cr + uz0 * sr;

        // Smooth fast whip-sweep animation (easeOutCubic)
        float sweepHead = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
        float sweepTail = Math.max(0.0f, (t - 0.14f) / 0.86f);
        sweepTail = sweepTail * sweepTail;
        float fade = (1.0f - t) * (1.0f - t * 0.25f);
        if (fade <= 0.02f) return;

        Color[] pal = resolvePalette(nowSec);
        Color mainCol = pal[0];
        Color secCol = pal[1];

        double rOuter = radius.getValue() * (arc.critStyle ? 1.08 : 0.96) * (0.90 + 0.16 * sweepHead);
        double rInnerBase = rOuter * 0.56;
        double spanRad = Math.toRadians(148.0);
        int segs = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 16 : 28;

        // Offset origin slightly forward so the slash wraps cleanly in front of the player
        double ox = cx + fx * 0.18;
        double oy = cy + fy * 0.18;
        double oz = cz + fz * 0.18;

        for (int i = 0; i < segs; i++) {
            float u0 = (float) i / segs;
            float u1 = (float) (i + 1) / segs;
            if (u1 < sweepTail || u0 > sweepHead) continue;

            float c0 = Math.max(sweepTail, Math.min(sweepHead, u0));
            float c1 = Math.max(sweepTail, Math.min(sweepHead, u1));
            if (c1 - c0 <= 0.002f) continue;

            float local0 = (c0 - sweepTail) / Math.max(0.01f, sweepHead - sweepTail);
            float local1 = (c1 - sweepTail) / Math.max(0.01f, sweepHead - sweepTail);

            // Crescent thickness tapers sharply at tail & blade tip, thickest near the sweeping blade head
            double shape0 = Math.sin(local0 * Math.PI);
            double shape1 = Math.sin(local1 * Math.PI);
            double rIn0 = rOuter - (rOuter - rInnerBase) * (0.25 + 0.75 * shape0);
            double rIn1 = rOuter - (rOuter - rInnerBase) * (0.25 + 0.75 * shape1);

            double dir = arc.reverseDir ? -1.0 : 1.0;
            double a0 = dir * (-spanRad * 0.5 + c0 * spanRad);
            double a1 = dir * (-spanRad * 0.5 + c1 * spanRad);

            double ca0 = Math.cos(a0), sa0 = Math.sin(a0);
            double ca1 = Math.cos(a1), sa1 = Math.sin(a1);

            double dx0 = fx * ca0 + rx * sa0, dy0 = fy * ca0 + ry * sa0, dz0 = fz * ca0 + rz * sa0;
            double dx1 = fx * ca1 + rx * sa1, dy1 = fy * ca1 + ry * sa1, dz1 = fz * ca1 + rz * sa1;

            double o0x = ox + dx0 * rOuter, o0y = oy + dy0 * rOuter, o0z = oz + dz0 * rOuter;
            double o1x = ox + dx1 * rOuter, o1y = oy + dy1 * rOuter, o1z = oz + dz1 * rOuter;
            double i0x = ox + dx0 * rIn0, i0y = oy + dy0 * rIn0, i0z = oz + dz0 * rIn0;
            double i1x = ox + dx1 * rIn1, i1y = oy + dy1 * rIn1, i1z = oz + dz1 * rIn1;

            // Mid-blade ridge for bright inner gradient
            double m0x = ox + dx0 * (rOuter * 0.88 + rIn0 * 0.12);
            double m0y = oy + dy0 * (rOuter * 0.88 + rIn0 * 0.12);
            double m0z = oz + dz0 * (rOuter * 0.88 + rIn0 * 0.12);
            double m1x = ox + dx1 * (rOuter * 0.88 + rIn1 * 0.12);
            double m1y = oy + dy1 * (rOuter * 0.88 + rIn1 * 0.12);
            double m1z = oz + dz1 * (rOuter * 0.88 + rIn1 * 0.12);

            Color grad0 = VisualFx.blend(secCol, mainCol, local0);
            Color grad1 = VisualFx.blend(secCol, mainCol, local1);
            Color white0 = VisualFx.withAlpha(VisualFx.blend(grad0, Color.WHITE, 0.78f), Math.round(252f * fade * local0));
            Color white1 = VisualFx.withAlpha(VisualFx.blend(grad1, Color.WHITE, 0.78f), Math.round(252f * fade * local1));
            Color midC0 = VisualFx.withAlpha(grad0, Math.round(195f * fade * (float) shape0));
            Color midC1 = VisualFx.withAlpha(grad1, Math.round(195f * fade * (float) shape1));
            Color innerZero0 = VisualFx.withAlpha(secCol, 0);
            Color innerZero1 = VisualFx.withAlpha(secCol, 0);

            // Outer white-hot cutting blade strip
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    o0x, o0y, o0z, o1x, o1y, o1z,
                    m1x, m1y, m1z, m0x, m0y, m0z,
                    white0, white1, midC1, midC0, true);
            // Wide fading neon plasma wake
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    m0x, m0y, m0z, m1x, m1y, m1z,
                    i1x, i1y, i1z, i0x, i0y, i0z,
                    midC0, midC1, innerZero1, innerZero0, true);
            // Razor bright outer energy rim ribbon
            VisualFx.drawGlowRibbon3D(event, o0x, o0y, o0z, o1x, o1y, o1z,
                    0.036 * fade * local0, 0.036 * fade * local1, white0, white1, true);
        }

        // Bright spark flare riding the sweeping tip of the crescent blade + detached plasma sparks!
        double dir = arc.reverseDir ? -1.0 : 1.0;
        double tipAng = dir * (-spanRad * 0.5 + sweepHead * spanRad);
        double tx = ox + (fx * Math.cos(tipAng) + rx * Math.sin(tipAng)) * rOuter;
        double ty = oy + (fy * Math.cos(tipAng) + ry * Math.sin(tipAng)) * rOuter;
        double tz = oz + (fz * Math.cos(tipAng) + rz * Math.sin(tipAng)) * rOuter;
        VisualFx.drawGlowSprite(event, tx, ty, tz, 0.34f * fade, VisualFx.withAlpha(mainCol, Math.round(215f * fade)));
        VisualFx.drawGlowSprite(event, tx, ty, tz, 0.13f * fade, VisualFx.withAlpha(Color.WHITE, Math.round(255f * fade)));

        int sparkCount = arc.critStyle ? 7 : 4;
        for (int sp = 0; sp < sparkCount; sp++) {
            float uSp = sweepTail + (sweepHead - sweepTail) * ((sp + 0.5f) / sparkCount);
            double sAng = dir * (-spanRad * 0.5 + uSp * spanRad);
            double spreadR = rOuter * (1.02 + t * (0.28 + (sp % 3) * 0.14));
            double lift = Math.sin(sp * 2.1 + arc.rollRad) * 0.18 * t;
            double sx = ox + (fx * Math.cos(sAng) + rx * Math.sin(sAng)) * spreadR;
            double sy = oy + (fy * Math.cos(sAng) + ry * Math.sin(sAng)) * spreadR + lift;
            double sz = oz + (fz * Math.cos(sAng) + rz * Math.sin(sAng)) * spreadR;
            Color sc = (sp % 2 == 0) ? mainCol : secCol;
            VisualFx.drawGlowSprite(event, sx, sy, sz, 0.11f * fade, VisualFx.withAlpha(sc, Math.round(215f * fade)));
            VisualFx.drawGlowSprite(event, sx, sy, sz, 0.042f * fade, VisualFx.withAlpha(Color.WHITE, Math.round(240f * fade)));
        }
    }

    private Color[] resolvePalette(double nowSec) {
        if (rainbow.getValue()) {
            float h = (float) ((nowSec * 0.33) % 1.0);
            return new Color[]{Color.getHSBColor(h, 0.85f, 1.0f), Color.getHSBColor((h + 0.15f) % 1f, 0.90f, 1.0f)};
        }
        String st = style.getValue();
        if ("Sakura Flash".equals(st)) return new Color[]{new Color(255, 145, 205), new Color(255, 75, 165)};
        if ("Void Cleave".equals(st)) return new Color[]{new Color(185, 85, 255), new Color(85, 35, 225)};
        if ("Flame Arc".equals(st)) return new Color[]{new Color(255, 195, 65), new Color(255, 68, 25)};
        if ("Theme".equals(st)) {
            Color c = UiMath.resolveColor(customColor.getValue(), true);
            return new Color[]{c, c.darker()};
        }
        // Katana Crescent & Twin X-Slash: crisp electric ice-cyan to deep sapphire
        return new Color[]{new Color(95, 232, 255), new Color(72, 118, 255)};
    }

    @Override
    public void onDisable() {
        slashes.clear();
        lastWorld = null;
        prevSwinging = false;
    }
}
