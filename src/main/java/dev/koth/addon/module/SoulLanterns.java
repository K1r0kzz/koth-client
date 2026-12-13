package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.IntSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.ShapeRenderer;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Magical floating 3D Sky Lanterns rising gently around the world with warm flickering inner flames & glowing paper shades!
 */
public final class SoulLanterns extends Module {
    private static final class Lantern {
        double x, y, z;
        final double vy, driftX, driftZ;
        final float scale;
        final float phase;
        float yaw;
        final float yawSpeed;
        float ageSec;
        final float maxAgeSec;

        Lantern(double x, double y, double z, double vy, double driftX, double driftZ, float scale, float phase, float yaw, float yawSpeed, float maxAgeSec) {
            this.x = x; this.y = y; this.z = z;
            this.vy = vy; this.driftX = driftX; this.driftZ = driftZ;
            this.scale = scale; this.phase = phase; this.yaw = yaw; this.yawSpeed = yawSpeed;
            this.maxAgeSec = maxAgeSec;
        }
    }

    private final EnumSetting style = addEnum("Style", "Festival Gold", new String[]{"Festival Gold", "Soul Cyan", "Sakura Rose", "Spirit Violet", "Rainbow", "Theme"});
    private final IntSetting count = new IntSetting("Count", 24, 6, 50);
    private final FloatSetting radius = new FloatSetting("Radius", 18.0f, 8.0f, 34.0f);
    private final FloatSetting riseSpeed = new FloatSetting("Rise Speed", 0.55f, 0.15f, 1.8f);
    private final BoolSetting innerFlame = new BoolSetting("Inner Flame", true);
    private final ColorSetting customColor = new ColorSetting("Custom Color", new Color(255, 185, 72, 240));

    private final List<Lantern> lanterns = new ArrayList<>();
    private final Random rng = new Random();
    private final double[] bxScratch = new double[4];
    private final double[] bzScratch = new double[4];
    private final double[] txScratch = new double[4];
    private final double[] tzScratch = new double[4];
    private long lastFrameNs = 0L;
    private Object lastWorld = null;

    public SoulLanterns() {
        super("Soul Lanterns", "Magical floating 3D sky lanterns drifting gently upward with warm flickering flames.", Category.Visual.ordinal());
        settings.add(count);
        settings.add(radius);
        settings.add(riseSpeed);
        settings.add(innerFlame);
        settings.add(customColor);
        customColor.visibleWhen(v -> "Theme".equals(style.getValue()));
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            lanterns.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            lanterns.clear();
        }
        if (mc.isPaused()) return;

        int cap = count.getValue();
        if ("Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality)) {
            cap = Math.min(cap, 16);
        }
        Vec3d p = mc.player.getEntityPos();
        double r = radius.getValue();

        int spawn = Math.min(2, cap - lanterns.size());
        for (int i = 0; i < spawn; i++) {
            double ang = rng.nextDouble() * Math.PI * 2.0;
            double dist = 2.5 + Math.sqrt(rng.nextDouble()) * (r - 2.5);
            double lx = p.x + Math.cos(ang) * dist;
            double lz = p.z + Math.sin(ang) * dist;
            double ly = p.y - 1.0 + rng.nextDouble() * 5.0;
            lanterns.add(new Lantern(lx, ly, lz,
                    (0.32 + rng.nextDouble() * 0.35) * riseSpeed.getValue(),
                    (rng.nextDouble() - 0.5) * 0.35,
                    (rng.nextDouble() - 0.5) * 0.35,
                    0.82f + rng.nextFloat() * 0.48f,
                    (float) (rng.nextDouble() * Math.PI * 2.0),
                    (float) (rng.nextDouble() * Math.PI * 2.0),
                    (rng.nextFloat() - 0.5f) * 0.55f,
                    14.0f + rng.nextFloat() * 10.0f));
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || lanterns.isEmpty()) return;
        long nowNs = System.nanoTime();
        float dt = (lastFrameNs == 0L) ? 0.016f : Math.min(0.05f, (nowNs - lastFrameNs) * 1e-9f);
        lastFrameNs = nowNs;
        if (mc.isPaused()) dt = 0f;

        Vec3d p = mc.player.getEntityPos();
        VisualEnvironment.update(mc);
        double tSec = VisualFx.timeSec();
        double maxDistSq = Math.pow(radius.getValue() + 10.0, 2);
        String st = style.getValue();
        float nightPop = 0.84f + 0.16f * (1.0f - VisualEnvironment.dayFactor);

        Iterator<Lantern> it = lanterns.iterator();
        while (it.hasNext()) {
            Lantern l = it.next();
            l.ageSec += dt;
            if (dt > 0f) {
                double wx = VisualEnvironment.windX(l.x, l.y, l.z, tSec) * 0.28;
                double wz = VisualEnvironment.windZ(l.x, l.y, l.z, tSec) * 0.28;
                l.x += (l.driftX + wx + Math.sin(l.ageSec * 0.85 + l.phase) * 0.18) * dt;
                l.y += (l.vy + Math.sin(l.ageSec * 1.3 + l.phase) * 0.06) * dt;
                l.z += (l.driftZ + wz + Math.cos(l.ageSec * 0.72 + l.phase) * 0.18) * dt;
                l.yaw += l.yawSpeed * dt;
            }
            double dx = l.x - p.x, dz = l.z - p.z;
            if (l.ageSec >= l.maxAgeSec || dx * dx + dz * dz > maxDistSq || l.y > p.y + 34.0) {
                it.remove();
                continue;
            }

            float life = l.ageSec / l.maxAgeSec;
            float fade = life < 0.12f ? (life / 0.12f) : (life > 0.78f ? (1f - life) / 0.22f : 1f);
            // Smooth multi-harmonic candle flame flicker (monotonic VisualFx.timeSec)
            float flicker = 0.85f + 0.10f * (float) Math.sin(tSec * 7.8 + l.phase * 3.0)
                    + 0.05f * (float) Math.sin(tSec * 15.2 + l.phase * 5.7);

            Color[] pal = resolvePalette(st, l, tSec);
            Color paperTop = VisualFx.withAlpha(pal[0], Math.round(182f * fade * nightPop));
            Color paperBot = VisualFx.withAlpha(pal[1], Math.round(235f * fade * flicker * nightPop));
            Color frameCol = VisualFx.withAlpha(new Color(45, 24, 14), Math.round(215f * fade));
            Color glowCol = VisualFx.withAlpha(pal[1], Math.round(145f * fade * flicker * nightPop));

            double sc = l.scale;
            double rBot = 0.13 * sc;
            double rTop = 0.19 * sc;
            double h = 0.36 * sc;

            // Zero-allocation 4-sided gently tapered glowing sky lantern body
            double[] bx = bxScratch, bz = bzScratch;
            double[] tx = txScratch, tz = tzScratch;
            for (int k = 0; k < 4; k++) {
                double a = l.yaw + k * (Math.PI * 0.5);
                double ca = Math.cos(a), sa = Math.sin(a);
                bx[k] = l.x + ca * rBot; bz[k] = l.z + sa * rBot;
                tx[k] = l.x + ca * rTop; tz[k] = l.z + sa * rTop;
            }

            for (int k = 0; k < 4; k++) {
                int j = (k + 1) & 3;
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        bx[k], l.y, bz[k], bx[j], l.y, bz[j],
                        tx[j], l.y + h, tz[j], tx[k], l.y + h, tz[k],
                        paperBot, paperBot, paperTop, paperTop, true);
                ShapeRenderer.drawLine3D(event.context, event.renderer, bx[k], l.y, bz[k], bx[j], l.y, bz[j], frameCol, frameCol, true);
                ShapeRenderer.drawLine3D(event.context, event.renderer, tx[k], l.y + h, tz[k], tx[j], l.y + h, tz[j], frameCol, frameCol, true);
            }

            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                    tx[0], l.y + h, tz[0], tx[1], l.y + h, tz[1],
                    tx[2], l.y + h, tz[2], tx[3], l.y + h, tz[3],
                    paperTop, paperTop, paperTop, paperTop, true);

            if (innerFlame.getValue()) {
                VisualFx.drawGlowSprite(event, l.x, l.y + h * 0.36, l.z, (float) (0.58 * sc * flicker), glowCol);
                VisualFx.drawGlowSprite(event, l.x, l.y + h * 0.24, l.z, (float) (0.14 * sc * flicker),
                        VisualFx.withAlpha(new Color(255, 250, 225), Math.round(248f * fade * flicker)));
            }
        }
    }

    private Color[] resolvePalette(String st, Lantern l, double tSec) {
        if ("Rainbow".equals(st)) {
            float h = (float) ((tSec * 0.16 + l.phase * 0.16) % 1.0);
            return new Color[]{Color.getHSBColor(h, 0.78f, 0.95f), Color.getHSBColor((h + 0.08f) % 1f, 0.65f, 1.0f)};
        }
        if ("Soul Cyan".equals(st)) return new Color[]{new Color(42, 165, 255), new Color(135, 245, 255)};
        if ("Sakura Rose".equals(st)) return new Color[]{new Color(245, 95, 165), new Color(255, 195, 225)};
        if ("Spirit Violet".equals(st)) return new Color[]{new Color(148, 72, 255), new Color(225, 155, 255)};
        if ("Theme".equals(st)) {
            Color c = UiMath.resolveColor(customColor.getValue(), true);
            return new Color[]{c.darker(), VisualFx.blend(c, Color.WHITE, 0.4f)};
        }
        // Festival Gold default: warm tangerine paper top -> bright glowing amber-gold flame base
        return new Color[]{new Color(245, 128, 34), new Color(255, 218, 108)};
    }

    @Override
    public void onDisable() {
        lanterns.clear();
        lastWorld = null;
        lastFrameNs = 0L;
    }
}
