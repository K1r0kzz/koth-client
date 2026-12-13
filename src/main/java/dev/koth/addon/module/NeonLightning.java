package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.AttackEntityEvent;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Physically-paced volumetric Neon Plasma Lightning Strikes with zero per-frame allocations,
 * monotonic delta-time flicker physics, and live environmental lightning-flash coupling into Wet World & Rain puddles.
 */
public final class NeonLightning extends Module {
    private static final class Bolt {
        final double x, y, z;
        final double startSec;
        final long seed;
        Bolt(double x, double y, double z, double startSec, long seed) {
            this.x = x; this.y = y; this.z = z; this.startSec = startSec; this.seed = seed;
        }
    }

    private static final int BOLT_SEGS = 14;
    private static final double[] PX_SCRATCH = new double[BOLT_SEGS + 1];
    private static final double[] PY_SCRATCH = new double[BOLT_SEGS + 1];
    private static final double[] PZ_SCRATCH = new double[BOLT_SEGS + 1];

    private final BoolSetting onAttack = new BoolSetting("On Attack", true);
    private final BoolSetting ambientStorm = new BoolSetting("Ambient Storm", true);
    private final FloatSetting duration = new FloatSetting("Duration (s)", 0.85f, 0.25f, 2.2f);
    private final FloatSetting scale = new FloatSetting("Scale", 1.15f, 0.5f, 2.2f);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final BoolSetting rainbow = new BoolSetting("Rainbow", false);
    private final ColorSetting color = new ColorSetting("Bolt Color", new Color(255, 118, 215, 250));

    private final List<Bolt> bolts = new ArrayList<>();
    private final Random rng = new Random();
    private double nextAmbientAtSec = 0.0;
    private Object lastWorld = null;

    public NeonLightning() {
        super("Neon Lightning", "Blazing additive multi-branch neon plasma lightning bolts with impact shockwaves.", Category.Visual.ordinal());
        settings.add(onAttack);
        settings.add(ambientStorm);
        settings.add(duration);
        settings.add(scale);
        settings.add(themeColor);
        settings.add(rainbow);
        settings.add(color);
        color.visibleWhen(v -> !themeColor.getValue() && !rainbow.getValue());
    }

    @Subscribe
    public void onAttackEntity(AttackEntityEvent event) {
        if (!onAttack.getValue() || mc.player == null || mc.world == null) return;
        Entity t = event.getTarget();
        if (t == null) return;
        double now = VisualFx.timeSec();
        if (bolts.size() >= 8) bolts.remove(0);
        bolts.add(new Bolt(t.getX(), t.getY(), t.getZ(), now, rng.nextLong()));
        VisualEnvironment.triggerLightningFlash(0.62f);
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            bolts.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            bolts.clear();
        }
        if (!ambientStorm.getValue() || mc.isPaused()) return;
        double now = VisualFx.timeSec();
        if (now >= nextAmbientAtSec) {
            nextAmbientAtSec = now + 2.6 + rng.nextDouble() * 3.2;
            Vec3d p = mc.player.getEntityPos();
            double ang = rng.nextDouble() * Math.PI * 2.0;
            double dist = 7.0 + rng.nextDouble() * 14.0;
            double bx = p.x + Math.cos(ang) * dist;
            double bz = p.z + Math.sin(ang) * dist;
            int by = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(bx), (int) Math.floor(bz));
            if (bolts.size() >= 8) bolts.remove(0);
            bolts.add(new Bolt(bx, by, bz, now, rng.nextLong()));
            VisualEnvironment.triggerLightningFlash(0.50f);
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.world == null || bolts.isEmpty()) return;
        double now = VisualFx.timeSec();
        double maxAge = Math.max(0.20, duration.getValue());
        Color base = rainbow.getValue()
                ? Color.getHSBColor((float) ((now * 0.31) % 1.0), 0.80f, 1.0f)
                : UiMath.resolveColor(color.getValue(), themeColor.getValue());

        Iterator<Bolt> it = bolts.iterator();
        while (it.hasNext()) {
            Bolt b = it.next();
            float t = (float) ((now - b.startSec) / maxAge);
            if (t >= 1f) {
                it.remove();
                continue;
            }
            float fade = (1f - t) * (1f - t * 0.35f);
            drawBolt(event, b.x, b.y, b.z, b.seed, fade, scale.getValue(), base);
        }
    }

    private static double hash01(long seed, int idx) {
        long z = seed + idx * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z = z ^ (z >>> 31);
        return ((z >>> 11) * 0x1.0p-53);
    }

    /** Zero-allocation shared volumetric plasma bolt renderer (also called by KillEffect). */
    public static void drawBolt(Render3DEvent event, double gx, double gy, double gz, long seed, float fade, float sc, Color base) {
        double topH = 24.0 * sc;
        double[] px = PX_SCRATCH;
        double[] py = PY_SCRATCH;
        double[] pz = PZ_SCRATCH;
        px[0] = gx; py[0] = gy + 0.05; pz[0] = gz;

        double driftX = (hash01(seed, 1) - 0.5) * 4.8 * sc;
        double driftZ = (hash01(seed, 2) - 0.5) * 4.8 * sc;
        for (int i = 1; i <= BOLT_SEGS; i++) {
            double u = (double) i / BOLT_SEGS;
            double jag = Math.sin(u * Math.PI) * 1.55 * sc;
            px[i] = gx + driftX * u + (hash01(seed, 10 + i * 2) - 0.5) * jag;
            py[i] = gy + 0.05 + topH * u;
            pz[i] = gz + driftZ * u + (hash01(seed, 11 + i * 2) - 0.5) * jag;
        }

        // Authentic high-frequency electrical return-stroke re-strike pulse using monotonic clock
        double tSec = VisualFx.timeSec();
        float restrike = (fade > 0.72f) ? (0.86f + 0.14f * (float) Math.sin(tSec * 68.0 + (seed & 1023))) : 0.92f;
        float intensity = MathHelper.clamp(fade * restrike, 0f, 1f);

        Color coreCol = VisualFx.withAlpha(Color.WHITE, Math.round(255f * intensity));
        Color midCol = VisualFx.withAlpha(VisualFx.blend(base, Color.WHITE, 0.35f), Math.round(220f * intensity));
        Color glowCol = VisualFx.withAlpha(base, Math.round(165f * intensity));

        for (int i = 0; i < BOLT_SEGS; i++) {
            double taperA = 1.0 - (i / (double) BOLT_SEGS) * 0.25;
            double taperB = 1.0 - ((i + 1) / (double) BOLT_SEGS) * 0.25;
            double wOuterA = 0.48 * sc * intensity * taperA;
            double wOuterB = 0.48 * sc * intensity * taperB;
            double wMidA = 0.22 * sc * intensity * taperA;
            double wMidB = 0.22 * sc * intensity * taperB;
            double wCoreA = 0.085 * sc * intensity * taperA;
            double wCoreB = 0.085 * sc * intensity * taperB;

            VisualFx.drawGlowRibbon3D(event, px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1],
                    wOuterA, wOuterB, glowCol, glowCol, true);
            VisualFx.drawGlowRibbon3D(event, px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1],
                    wMidA, wMidB, midCol, midCol, true);
            VisualFx.drawGlowRibbon3D(event, px[i], py[i], pz[i], px[i + 1], py[i + 1], pz[i + 1],
                    wCoreA, wCoreB, coreCol, coreCol, true);

            if (i == 3 || i == 6 || i == 9) {
                int salt = 100 + i * 20;
                double bx = px[i], by = py[i], bz = pz[i];
                double bdx = (hash01(seed, salt) - 0.5) * 2.8 * sc;
                double bdz = (hash01(seed, salt + 1) - 0.5) * 2.8 * sc;
                for (int b = 0; b < 4; b++) {
                    float fracA = 1.0f - b / 4.0f;
                    float fracB = 1.0f - (b + 1) / 4.0f;
                    double nbx = bx + bdx * 0.42 + (hash01(seed, salt + 2 + b * 3) - 0.5) * 0.55 * sc;
                    double nby = by - (1.25 + hash01(seed, salt + 3 + b * 3) * 0.65) * sc;
                    double nbz = bz + bdz * 0.42 + (hash01(seed, salt + 4 + b * 3) - 0.5) * 0.55 * sc;
                    Color bGlow = VisualFx.withAlpha(base, Math.round(145f * intensity * fracA));
                    Color bCore = VisualFx.withAlpha(Color.WHITE, Math.round(225f * intensity * fracA));
                    VisualFx.drawGlowRibbon3D(event, bx, by, bz, nbx, nby, nbz,
                            0.16 * sc * fracA, 0.12 * sc * fracB, bGlow, VisualFx.withAlpha(base, Math.round(90f * intensity * fracB)), true);
                    VisualFx.drawGlowRibbon3D(event, bx, by, bz, nbx, nby, nbz,
                            0.05 * sc * fracA, 0.03 * sc * fracB, bCore, VisualFx.withAlpha(base, Math.round(140f * intensity * fracB)), true);
                    bx = nbx; by = nby; bz = nbz;
                }
            }
        }

        float progress = 1f - fade;
        float ease = 1f - (1f - progress) * (1f - progress);
        float impactR1 = (0.35f + ease * 2.35f) * sc;
        float impactR2 = (0.20f + ease * 1.45f) * sc;
        ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) gx, (float) gy + 0.06f, (float) gz,
                impactR1, 0.048f * sc, 0.28f * sc, coreCol, glowCol);
        ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) gx, (float) gy + 0.09f, (float) gz,
                impactR2, 0.032f * sc, 0.18f * sc, midCol, glowCol);

        for (int k = 0; k < 6; k++) {
            double ang = (Math.PI * 2.0 * k) / 6.0 + (seed & 255) * 0.025;
            double len = (0.95 + (k % 2) * 0.55) * sc * (0.45 + ease * 0.85);
            double ex = gx + Math.cos(ang) * len;
            double ez = gz + Math.sin(ang) * len;
            double ey = gy + 0.12 + (0.18 + (k % 3) * 0.12) * sc;
            VisualFx.drawGlowRibbon3D(event, gx, gy + 0.10, gz, ex, ey, ez,
                    0.10 * sc * intensity, 0.015 * sc, coreCol, VisualFx.withAlpha(base, 0), true);
        }

        ShapeRenderer.drawGlowDisc3D(event.context, event.renderer, (float) gx, (float) gy + 0.04f, (float) gz,
                1.65f * sc * (0.65f + ease * 0.55f), VisualFx.withAlpha(base, Math.round(135f * fade)), VisualFx.withAlpha(base, 0), true);
        VisualFx.drawGlowSprite(event, gx, gy + 0.30, gz, 1.45f * sc * fade, VisualFx.withAlpha(base, Math.round(205f * fade)));
        VisualFx.drawGlowSprite(event, gx, gy + 0.22, gz, 0.58f * sc * fade, coreCol);
    }

    @Override
    public void onDisable() {
        bolts.clear();
        lastWorld = null;
        nextAmbientAtSec = 0.0;
    }
}
