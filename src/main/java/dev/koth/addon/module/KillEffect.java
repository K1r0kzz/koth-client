package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.EnumSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.player.PlayerEntity;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Spawns a blazing true-additive Neon Lightning bolt, Nova shockwave, or volumetric Plasma Pillar on player kills. */
public final class KillEffect extends Module {
    private static final class TrackedPlayer {
        double x, y, z;
        boolean alive;
        TrackedPlayer(double x, double y, double z, boolean alive) {
            this.x = x; this.y = y; this.z = z; this.alive = alive;
        }
    }

    private static final class KillBurst {
        final double x, y, z;
        final double startSec;
        final long seed;
        KillBurst(double x, double y, double z, double startSec, long seed) {
            this.x = x; this.y = y; this.z = z; this.startSec = startSec; this.seed = seed;
        }
    }

    private final EnumSetting style = addEnum("Style", "Lightning Nova", new String[]{"Lightning Nova", "Nova", "Shockwave", "Pillar"});
    private final FloatSetting duration = new FloatSetting("Duration (s)", 1.6f, 0.4f, 4.0f);
    private final FloatSetting scale = new FloatSetting("Scale", 1.35f, 0.5f, 2.5f);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", false);
    private final ColorSetting color = new ColorSetting("Color", new Color(255, 118, 215, 248));
    private final Map<UUID, TrackedPlayer> tracked = new HashMap<>();
    private final List<KillBurst> bursts = new ArrayList<>();
    private Object lastWorld = null;

    public KillEffect() {
        super("Kill Effect", "Plays a blazing additive neon lightning bolt, shockwave, or volumetric pillar on player kills.", Category.Visual.ordinal());
        settings.add(duration);
        settings.add(scale);
        settings.add(themeColor);
        settings.add(color);
        color.visibleWhen(v -> !themeColor.getValue());
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            tracked.clear();
            bursts.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            tracked.clear();
            bursts.clear();
        }
        double now = VisualFx.timeSec();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player) continue;
            UUID id = p.getUuid();
            boolean alive = p.isAlive() && p.getHealth() > 0.0f && !p.isDead();
            TrackedPlayer prev = tracked.get(id);
            if (prev != null && prev.alive && !alive) {
                if (bursts.size() >= 12) bursts.remove(0);
                bursts.add(new KillBurst(p.getX(), p.getY(), p.getZ(), now, Double.doubleToLongBits(now) ^ id.getLeastSignificantBits()));
                if ("Lightning Nova".equals(style.getValue())) {
                    VisualEnvironment.triggerLightningFlash(0.65f);
                }
            }
            tracked.put(id, new TrackedPlayer(p.getX(), p.getY(), p.getZ(), alive));
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.world == null || bursts.isEmpty()) return;
        double now = VisualFx.timeSec();
        double maxAge = Math.max(0.30, duration.getValue());
        Color base = UiMath.resolveColor(color.getValue(), themeColor.getValue());
        Color hot = VisualFx.blend(base, Color.WHITE, 0.55f);
        float sc = scale.getValue();
        String st = style.getValue();

        Iterator<KillBurst> it = bursts.iterator();
        while (it.hasNext()) {
            KillBurst b = it.next();
            float t = (float) ((now - b.startSec) / maxAge);
            if (t >= 1.0f) {
                it.remove();
                continue;
            }
            float ease = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
            float fade = (1.0f - t) * (1.0f - t * 0.25f);
            Color ringCol = VisualFx.withAlpha(hot, Math.round(248f * fade));
            Color glowCol = VisualFx.withAlpha(base, Math.round(165f * fade));

            if ("Lightning Nova".equals(st)) {
                NeonLightning.drawBolt(event, b.x, b.y, b.z, b.seed, fade, sc, base);
            }
            if ("Shockwave".equals(st) || "Nova".equals(st) || "Lightning Nova".equals(st)) {
                float r1 = (0.35f + ease * 3.1f) * sc;
                ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) b.x, (float) b.y + 0.06f, (float) b.z, r1, 0.040f, 0.24f, ringCol, glowCol);
                if (t > 0.12f) {
                    float t2 = (t - 0.12f) / 0.88f;
                    float r2 = (0.25f + (1f - (1f - t2) * (1f - t2)) * 2.25f) * sc;
                    float f2 = (1f - t2);
                    ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) b.x, (float) b.y + 0.12f, (float) b.z, r2, 0.025f, 0.15f,
                            VisualFx.withAlpha(Color.WHITE, Math.round(230f * f2)), VisualFx.withAlpha(base, Math.round(120f * f2)));
                }
            }
            if ("Pillar".equals(st) || "Nova".equals(st)) {
                // Smooth 12-sided volumetric additive sky-beam cylinder + white-hot inner core!
                double outerR = Math.max(0.06, 0.52 * (1.0 - t * 0.72) * sc);
                double innerR = outerR * 0.42;
                double pillarH = (4.5 + ease * 11.5) * sc;
                int sides = 12;
                Color botOuter = VisualFx.withAlpha(base, Math.round(150f * fade));
                Color topZero = VisualFx.withAlpha(base, 0);
                Color botCore = VisualFx.withAlpha(Color.WHITE, Math.round(220f * fade));
                for (int i = 0; i < sides; i++) {
                    double a0 = (Math.PI * 2.0 * i) / sides;
                    double a1 = (Math.PI * 2.0 * (i + 1)) / sides;
                    double c0 = Math.cos(a0), s0 = Math.sin(a0);
                    double c1 = Math.cos(a1), s1 = Math.sin(a1);
                    ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                            b.x + c0 * outerR, b.y, b.z + s0 * outerR,
                            b.x + c1 * outerR, b.y, b.z + s1 * outerR,
                            b.x + c1 * outerR * 0.65, b.y + pillarH, b.z + s1 * outerR * 0.65,
                            b.x + c0 * outerR * 0.65, b.y + pillarH, b.z + s0 * outerR * 0.65,
                            botOuter, botOuter, topZero, topZero, true);
                    ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                            b.x + c0 * innerR, b.y, b.z + s0 * innerR,
                            b.x + c1 * innerR, b.y, b.z + s1 * innerR,
                            b.x + c1 * innerR * 0.45, b.y + pillarH * 0.85, b.z + s1 * innerR * 0.45,
                            b.x + c0 * innerR * 0.45, b.y + pillarH * 0.85, b.z + s0 * innerR * 0.45,
                            botCore, botCore, topZero, topZero, true);
                }
                VisualFx.drawGlowSprite(event, b.x, b.y + 0.45, b.z, 1.25f * sc * fade, VisualFx.withAlpha(base, Math.round(195f * fade)));
                VisualFx.drawGlowSprite(event, b.x, b.y + 0.35, b.z, 0.52f * sc * fade, VisualFx.withAlpha(Color.WHITE, Math.round(240f * fade)));
            }

            // 16 rising luminous burst sparks spiraling upward on every kill style!
            int sparkCount = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 8 : 16;
            for (int k = 0; k < sparkCount; k++) {
                double ang = ((b.seed + k * 2654435761L) & 0xFFFF) / 65535.0 * Math.PI * 2.0 + t * 1.4;
                double rad = (0.35 + (k % 5) * 0.28) * ease * sc * 1.5;
                double rise = (0.9 + (k % 4) * 0.65) * ease * sc * 2.0;
                double sx = b.x + Math.cos(ang) * rad;
                double sy = b.y + 0.15 + rise;
                double sz = b.z + Math.sin(ang) * rad;
                Color spC = (k % 2 == 0) ? hot : base;
                VisualFx.drawGlowSprite(event, sx, sy, sz, 0.14f * fade * sc, VisualFx.withAlpha(spC, Math.round(215f * fade)));
                VisualFx.drawGlowSprite(event, sx, sy, sz, 0.05f * fade * sc, VisualFx.withAlpha(Color.WHITE, Math.round(240f * fade)));
            }
        }
    }

    @Override
    public void onDisable() {
        tracked.clear();
        bursts.clear();
        lastWorld = null;
    }
}
