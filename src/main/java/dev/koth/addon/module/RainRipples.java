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
import dev.koth.render.ShapeRenderer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Physically-paced 240Hz delta-time volumetric Rain Streaks + concentric capillary Ground Puddle Ripples.
 * Integrates live wind gusts, sky lighting temperature, and smooth heightmap splash mechanics.
 */
public final class RainRipples extends Module {
    private static final class RainDrop {
        double x, y, z, vy, slantX, slantZ, length;
        RainDrop(double x, double y, double z, double vy, double slantX, double slantZ, double length) {
            this.x = x; this.y = y; this.z = z; this.vy = vy;
            this.slantX = slantX; this.slantZ = slantZ; this.length = length;
        }
    }

    private static final class GroundRipple {
        final double x, y, z;
        final double startSec;
        final float maxRadius;
        final float durationSec;
        GroundRipple(double x, double y, double z, double startSec, float maxRadius, float durationSec) {
            this.x = x; this.y = y; this.z = z; this.startSec = startSec;
            this.maxRadius = maxRadius; this.durationSec = durationSec;
        }
    }

    private final IntSetting intensity = new IntSetting("Intensity", 65, 15, 140);
    private final FloatSetting radius = new FloatSetting("Radius", 16f, 6f, 28f);
    private final FloatSetting fallSpeed = new FloatSetting("Fall Speed", 1.15f, 0.4f, 2.5f);
    private final BoolSetting groundRipples = new BoolSetting("Ground Ripples", true);
    private final BoolSetting wetSheen = new BoolSetting("Wet Ground Sheen", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final ColorSetting rainColor = new ColorSetting("Rain Color", new Color(205, 232, 255, 200));

    private final Random rng = new Random();
    private final List<RainDrop> drops = new ArrayList<>();
    private final List<GroundRipple> ripples = new ArrayList<>();
    private Object lastWorld = null;
    private long lastFrameNs = 0L;

    public RainRipples() {
        super("Rain Ripples", "Cinematic delta-time volumetric rain streaks & glossy concentric ground puddle ripples.", Category.Visual.ordinal());
        settings.add(intensity);
        settings.add(radius);
        settings.add(fallSpeed);
        settings.add(groundRipples);
        settings.add(wetSheen);
        settings.add(themeColor);
        settings.add(rainColor);
        rainColor.visibleWhen(v -> !themeColor.getValue());
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            drops.clear();
            ripples.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            drops.clear();
            ripples.clear();
        }
        if (mc.isPaused()) return;
        Vec3d p = mc.player.getEntityPos();
        double r = radius.getValue();
        double speedSec = fallSpeed.getValue() * 14.5;
        double nowSec = VisualFx.timeSec();

        int maxDrops = intensity.getValue();
        if ("Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality)) {
            maxDrops = Math.min(maxDrops, 45);
        }

        double windX = VisualEnvironment.windX(p.x, p.y, p.z, nowSec) * 0.72;
        double windZ = VisualEnvironment.windZ(p.x, p.y, p.z, nowSec) * 0.72;

        int toSpawn = Math.min(12, maxDrops - drops.size());
        for (int i = 0; i < toSpawn; i++) {
            double ang = rng.nextDouble() * Math.PI * 2.0;
            double dist = Math.sqrt(rng.nextDouble()) * r;
            double sx = p.x + Math.cos(ang) * dist;
            double sz = p.z + Math.sin(ang) * dist;
            double sy = p.y + 8.5 + rng.nextDouble() * 14.5;
            drops.add(new RainDrop(sx, sy, sz, speedSec * (0.86 + rng.nextDouble() * 0.32),
                    windX + (rng.nextDouble() - 0.5) * 0.25,
                    windZ + (rng.nextDouble() - 0.5) * 0.25,
                    0.72 + rng.nextDouble() * 0.80));
        }

        if (groundRipples.getValue()) {
            int rippleTarget = Math.min(90, maxDrops);
            for (int i = 0; i < 4 && ripples.size() < rippleTarget; i++) {
                double ang = rng.nextDouble() * Math.PI * 2.0;
                double dist = 0.8 + Math.sqrt(rng.nextDouble()) * Math.min(r, 15.0);
                double rx = p.x + Math.cos(ang) * dist;
                double rz = p.z + Math.sin(ang) * dist;
                BlockPos bp = BlockPos.ofFloored(rx, p.y, rz);
                int topY = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, bp.getX(), bp.getZ());
                if (Math.abs(topY - p.y) <= 8.0) {
                    ripples.add(new GroundRipple(rx, topY + 0.018, rz, nowSec,
                            0.36f + rng.nextFloat() * 0.52f, 0.56f + rng.nextFloat() * 0.44f));
                }
            }
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null) return;
        VisualEnvironment.update(mc);
        long nowNs = System.nanoTime();
        float dt = (lastFrameNs == 0L) ? 0.016f : MathHelper.clamp((nowNs - lastFrameNs) * 1e-9f, 0.0f, 0.05f);
        lastFrameNs = nowNs;
        if (mc.isPaused()) dt = 0f;

        double nowSec = VisualFx.timeSec();
        Vec3d p = mc.player.getEntityPos();
        double r = radius.getValue();

        // Advance falling rain streaks smoothly at full monitor refresh rate (zero 20Hz stutter)
        if (dt > 0f) {
            Iterator<RainDrop> dit = drops.iterator();
            while (dit.hasNext()) {
                RainDrop d = dit.next();
                d.x += d.slantX * dt;
                d.y -= d.vy * dt;
                d.z += d.slantZ * dt;
                int topY = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(d.x), (int) Math.floor(d.z));
                if (d.y <= topY) {
                    if (groundRipples.getValue() && ripples.size() < 96 && Math.hypot(d.x - p.x, d.z - p.z) <= r) {
                        ripples.add(new GroundRipple(d.x, topY + 0.018, d.z, nowSec,
                                0.34f + rng.nextFloat() * 0.48f, 0.54f + rng.nextFloat() * 0.40f));
                    }
                    dit.remove();
                } else if (Math.abs(d.x - p.x) > r + 4.5 || Math.abs(d.z - p.z) > r + 4.5 || d.y < p.y - 16.0) {
                    dit.remove();
                }
            }
            ripples.removeIf(rp -> nowSec - rp.startSec >= rp.durationSec);
        }

        Color rawBase = UiMath.resolveColor(rainColor.getValue(), themeColor.getValue());
        // Harmonize droplets softly with sunset/night sky lighting temperature
        Color base = themeColor.getValue() ? rawBase : VisualEnvironment.tintWithEnvironment(rawBase, 0.28f);
        float lightMod = 0.65f + 0.35f * VisualEnvironment.dayFactor + VisualEnvironment.lightningFlash * 0.45f;

        // 1. Subtle wet specular ground sheen under player
        if (wetSheen.getValue()) {
            int topY = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(p.x), (int) Math.floor(p.z));
            if (Math.abs(topY - p.y) <= 3.0) {
                ShapeRenderer.drawGlowDisc3D(event.context, event.renderer,
                        (float) p.x, topY + 0.012f, (float) p.z, 10.5f,
                        VisualFx.withAlpha(base, MathHelper.clamp(Math.round(34f * lightMod), 10, 68)),
                        VisualFx.withAlpha(base, 0), true);
            }
        }

        // 2. Smooth velocity-aligned volumetric rain streaks
        Color topFade = VisualFx.withAlpha(base, 0);
        Color botBright = VisualFx.withAlpha(VisualFx.blend(base, Color.WHITE, 0.52f),
                MathHelper.clamp(Math.round(188f * lightMod), 60, 235));
        for (int i = 0, n = drops.size(); i < n; i++) {
            RainDrop d = drops.get(i);
            double tailScale = d.length / Math.max(1.0, d.vy);
            VisualFx.drawGlowRibbon3D(event,
                    d.x - d.slantX * tailScale, d.y + d.length, d.z - d.slantZ * tailScale,
                    d.x, d.y, d.z,
                    0.007, 0.020, topFade, botBright, true);
        }

        // 3. Concentric dispersive capillary puddle ripples + micro splash crown
        if (groundRipples.getValue()) {
            int segs = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 14 : 24;
            Color edgeZero = VisualFx.withAlpha(base, 0);
            for (int i = 0, n = ripples.size(); i < n; i++) {
                GroundRipple rp = ripples.get(i);
                float t = (float) ((nowSec - rp.startSec) / rp.durationSec);
                if (t < 0f || t >= 1f) continue;
                float fade = (1f - t) * (1f - t);

                if (t < 0.22f) {
                    float sf = 1f - (t / 0.22f);
                    float rise = (float) (t * 0.95 - t * t * 3.2);
                    VisualFx.drawGlowSprite(event, rp.x, rp.y + 0.025 + Math.max(0f, rise), rp.z, 0.062f * sf,
                            VisualFx.withAlpha(Color.WHITE, Math.round(180f * sf)));
                }

                double r1 = 0.04 + rp.maxRadius * Math.sqrt(t);
                Color c1 = VisualFx.withAlpha(VisualFx.blend(base, Color.WHITE, 0.45f), Math.round(178f * fade));
                VisualFx.drawVolumetricRing(event, rp.x, rp.y, rp.z, r1, 0.022 * (0.55 + 0.45 * fade), 0, 0, segs, c1, edgeZero, true);

                if (t > 0.16f) {
                    double r2 = 0.03 + rp.maxRadius * Math.sqrt(t - 0.16f) * 0.72;
                    Color c2 = VisualFx.withAlpha(base, Math.round(130f * fade));
                    VisualFx.drawVolumetricRing(event, rp.x, rp.y + 0.002, rp.z, r2, 0.016 * fade, 0, 0, segs, c2, edgeZero, true);
                }

                if (t > 0.34f) {
                    double r3 = 0.025 + rp.maxRadius * Math.sqrt(t - 0.34f) * 0.45;
                    Color c3 = VisualFx.withAlpha(VisualFx.blend(base, Color.WHITE, 0.25f), Math.round(92f * fade));
                    VisualFx.drawVolumetricRing(event, rp.x, rp.y + 0.004, rp.z, r3, 0.011 * fade, 0, 0, segs, c3, edgeZero, true);
                }
            }
        }
    }

    @Override
    public void onDisable() {
        drops.clear();
        ripples.clear();
        lastWorld = null;
        lastFrameNs = 0L;
    }
}
