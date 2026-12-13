package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Luminous true-additive glowing 3D energy ribbon trail with radiant light wall & floating sparkle nodes. */
public final class Breadcrumbs extends Module {
    private static final class Crumb {
        final double x, y, z;
        final double timeSec;
        Crumb(double x, double y, double z, double timeSec) {
            this.x = x; this.y = y; this.z = z; this.timeSec = timeSec;
        }
    }

    private final IntSetting maxPoints = new IntSetting("Max Points", 180, 20, 400);
    private final FloatSetting fadeSeconds = new FloatSetting("Fade Time (s)", 4.5f, 1.0f, 15.0f);
    private final FloatSetting minStep = new FloatSetting("Min Step", 0.16f, 0.08f, 1.0f);
    private final BoolSetting glowRibbon = new BoolSetting("Glow Ribbon", true);
    private final BoolSetting nodeSparks = new BoolSetting("Node Glow", true);
    private final BoolSetting throughWalls = new BoolSetting("Through Walls", false);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", true);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Color", new Color(110, 210, 255, 220));
    private final List<Crumb> crumbs = new ArrayList<>();
    private Object lastWorld = null;

    public Breadcrumbs() {
        super("Breadcrumbs", "Draws a smooth true-additive glowing 3D energy light-ribbon trail along your path.", Category.Visual.ordinal());
        settings.add(maxPoints);
        settings.add(fadeSeconds);
        settings.add(minStep);
        settings.add(glowRibbon);
        settings.add(nodeSparks);
        settings.add(throughWalls);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(color);
        color.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue());
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            crumbs.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            crumbs.clear();
        }
        double now = VisualFx.timeSec();
        double maxAge = Math.max(0.5, fadeSeconds.getValue());
        Iterator<Crumb> it = crumbs.iterator();
        while (it.hasNext()) {
            if (now - it.next().timeSec > maxAge) it.remove();
            else break;
        }
        Vec3d pos = mc.player.getEntityPos();
        if (crumbs.isEmpty()) {
            crumbs.add(new Crumb(pos.x, pos.y + 0.10, pos.z, now));
        } else {
            Crumb last = crumbs.get(crumbs.size() - 1);
            double dx = pos.x - last.x, dy = (pos.y + 0.10) - last.y, dz = pos.z - last.z;
            double stepSq = minStep.getValue() * minStep.getValue();
            if (dx * dx + dy * dy + dz * dz > 64.0) {
                crumbs.clear();
                crumbs.add(new Crumb(pos.x, pos.y + 0.10, pos.z, now));
            } else if (dx * dx + dy * dy + dz * dz >= stepSq) {
                crumbs.add(new Crumb(pos.x, pos.y + 0.10, pos.z, now));
                int cap = maxPoints.getValue();
                if ("Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality)) {
                    cap = Math.min(cap, 90);
                }
                while (crumbs.size() > cap) crumbs.remove(0);
            }
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || crumbs.size() < 2) return;
        double now = VisualFx.timeSec();
        double maxAge = Math.max(0.25, fadeSeconds.getValue());
        boolean depthTest = !throughWalls.getValue();
        Color base = UiMath.resolveColor(color.getValue(), themeColor.getValue());

        for (int i = 1, n = crumbs.size(); i < n; i++) {
            Crumb a = crumbs.get(i - 1);
            Crumb b = crumbs.get(i);
            float rawA = MathHelper.clamp(1.0f - (float) ((now - a.timeSec) / maxAge), 0f, 1f);
            float rawB = MathHelper.clamp(1.0f - (float) ((now - b.timeSec) / maxAge), 0f, 1f);
            float fa = rawA * (float) Math.sqrt(rawA);
            float fb = rawB * (float) Math.sqrt(rawB);
            if (fa <= 0.02f && fb <= 0.02f) continue;

            Color ca = rainbow.getValue() ? Color.getHSBColor((float) (((i - 1) * 0.022 + now * 0.25) % 1.0), 0.84f, 1f) : base;
            Color cb = rainbow.getValue() ? Color.getHSBColor((float) ((i * 0.022 + now * 0.25) % 1.0), 0.84f, 1f) : base;
            Color coreA = VisualFx.withAlpha(VisualFx.blend(ca, Color.WHITE, 0.58f), Math.round(245f * fa));
            Color coreB = VisualFx.withAlpha(VisualFx.blend(cb, Color.WHITE, 0.58f), Math.round(245f * fb));

            // Volumetric glowing spine beam
            VisualFx.drawGlowRibbon3D(event, a.x, a.y, a.z, b.x, b.y, b.z,
                    0.032 * fa, 0.032 * fb, coreA, coreB, depthTest);

            // Rising translucent additive aurora light wall (dual-tier luminous curtain)
            if (glowRibbon.getValue()) {
                double hA = 0.44 * fa, hB = 0.44 * fb;
                Color midA = VisualFx.blend(ca, Color.WHITE, 0.25f);
                Color midB = VisualFx.blend(cb, Color.WHITE, 0.25f);
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        a.x, a.y, a.z, b.x, b.y, b.z,
                        b.x, b.y + hB, b.z, a.x, a.y + hA, a.z,
                        VisualFx.withAlpha(midA, Math.round(135f * fa)),
                        VisualFx.withAlpha(midB, Math.round(135f * fb)),
                        VisualFx.withAlpha(cb, 0), VisualFx.withAlpha(ca, 0), depthTest);
            }
            if (nodeSparks.getValue() && i % 5 == 0 && fb > 0.22f) {
                VisualFx.drawGlowSprite(event, b.x, b.y + 0.06, b.z, 0.13f * fb, VisualFx.withAlpha(cb, Math.round(175f * fb)), depthTest);
                VisualFx.drawGlowSprite(event, b.x, b.y + 0.06, b.z, 0.048f * fb, VisualFx.withAlpha(Color.WHITE, Math.round(230f * fb)), depthTest);
            }
        }

        // Smooth live tip connection + glowing live foot anchor flare
        Crumb tip = crumbs.get(crumbs.size() - 1);
        Vec3d pPos = Render2D.getInterpolatedPos(mc.player);
        VisualFx.drawGlowRibbon3D(event, tip.x, tip.y, tip.z, pPos.x, pPos.y + 0.10, pPos.z,
                0.034, 0.026, VisualFx.withAlpha(VisualFx.blend(base, Color.WHITE, 0.58f), 245), Color.WHITE, depthTest);
        VisualFx.drawGlowSprite(event, pPos.x, pPos.y + 0.10, pPos.z, 0.22f, VisualFx.withAlpha(base, 145), depthTest);
        VisualFx.drawGlowSprite(event, pPos.x, pPos.y + 0.10, pPos.z, 0.08f, new Color(255, 255, 255, 215), depthTest);
    }

    @Override
    public void onDisable() {
        crumbs.clear();
        lastWorld = null;
    }
}
