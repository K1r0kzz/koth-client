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
import net.minecraft.world.Heightmap;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Atmospheric 3D tumbling Cherry Blossom Petals, Snowflakes, Autumn Leaves, or Neon Embers drifting on the wind!
 * Smooth 240 FPS frame-time animation with independent 3D spin & soft glowing shimmer.
 */
public final class SakuraPetals extends Module {
    private static final class Petal {
        double x, y, z;
        double vx, vy, vz;
        double rotX, rotY, rotZ;
        double vRotX, vRotY, vRotZ;
        final float size;
        final float phase;
        final int variant;
        float ageSec;
        final float maxAgeSec;

        Petal(double x, double y, double z, double vx, double vy, double vz, float size, float phase, int variant, float maxAgeSec, Random r) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vy = vy; this.vz = vz;
            this.size = size; this.phase = phase; this.variant = variant; this.maxAgeSec = maxAgeSec;
            this.rotX = r.nextDouble() * Math.PI * 2.0;
            this.rotY = r.nextDouble() * Math.PI * 2.0;
            this.rotZ = r.nextDouble() * Math.PI * 2.0;
            this.vRotX = (r.nextDouble() - 0.5) * 3.8;
            this.vRotY = (r.nextDouble() - 0.5) * 4.2;
            this.vRotZ = (r.nextDouble() - 0.5) * 3.2;
        }
    }

    private final EnumSetting mode = addEnum("Season", "Sakura", new String[]{"Sakura", "Snowflakes", "Autumn Leaves", "Neon Embers", "Theme"});
    private final IntSetting count = new IntSetting("Density", 75, 20, 160);
    private final FloatSetting radius = new FloatSetting("Radius", 12.0f, 5.0f, 22.0f);
    private final FloatSetting wind = new FloatSetting("Wind Speed", 1.0f, 0.1f, 3.0f);
    private final BoolSetting glowShimmer = new BoolSetting("Soft Shimmer", true);
    private final ColorSetting customColor = new ColorSetting("Custom Color", new Color(255, 165, 205, 245));

    private final List<Petal> petals = new ArrayList<>();
    private final Random rng = new Random();
    private long lastFrameNs = 0L;
    private Object lastWorld = null;

    public SakuraPetals() {
        super("Sakura Petals", "3D tumbling cherry blossom petals, snowflakes, autumn leaves, or rising neon embers.", Category.Visual.ordinal());
        settings.add(count);
        settings.add(radius);
        settings.add(wind);
        settings.add(glowShimmer);
        settings.add(customColor);
        customColor.visibleWhen(v -> "Theme".equals(mode.getValue()));
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            petals.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            petals.clear();
        }
        if (mc.isPaused()) return;

        int cap = count.getValue();
        if ("Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality)) {
            cap = Math.min(cap, 45);
        }
        Vec3d p = mc.player.getEntityPos();
        double r = radius.getValue();
        boolean embers = "Neon Embers".equals(mode.getValue());

        int toSpawn = Math.min(4, cap - petals.size());
        for (int i = 0; i < toSpawn; i++) {
            double ang = rng.nextDouble() * Math.PI * 2.0;
            double dist = Math.sqrt(rng.nextDouble()) * r;
            double sx = p.x + Math.cos(ang) * dist;
            double sz = p.z + Math.sin(ang) * dist;
            double sy = embers ? (p.y - 0.5 + rng.nextDouble() * 3.5) : (p.y + 3.5 + rng.nextDouble() * 9.5);
            double vy = embers ? (0.45 + rng.nextDouble() * 0.65) : -(0.55 + rng.nextDouble() * 0.65);
            petals.add(new Petal(sx, sy, sz,
                    0.35 + rng.nextDouble() * 0.45, vy, 0.18 + (rng.nextDouble() - 0.5) * 0.35,
                    0.055f + rng.nextFloat() * 0.048f,
                    (float) (rng.nextDouble() * Math.PI * 2.0),
                    rng.nextInt(3),
                    6.0f + rng.nextFloat() * 5.0f, rng));
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null || petals.isEmpty()) return;
        long nowNs = System.nanoTime();
        float dt = (lastFrameNs == 0L) ? 0.016f : Math.min(0.05f, (nowNs - lastFrameNs) * 1e-9f);
        lastFrameNs = nowNs;
        if (mc.isPaused()) dt = 0f;

        Vec3d p = mc.player.getEntityPos();
        VisualEnvironment.update(mc);
        double tSec = VisualFx.timeSec();
        double maxR = radius.getValue() + 3.5;
        double maxRSq = maxR * maxR;
        double w = wind.getValue();
        String m = mode.getValue();
        boolean embers = "Neon Embers".equals(m);
        boolean snow = "Snowflakes".equals(m);

        Iterator<Petal> it = petals.iterator();
        while (it.hasNext()) {
            Petal pt = it.next();
            pt.ageSec += dt;
            if (dt > 0f) {
                double curlX = VisualEnvironment.windX(pt.x, pt.y, pt.z, tSec) * 0.72 * w;
                double curlZ = VisualEnvironment.windZ(pt.x, pt.y, pt.z, tSec) * 0.72 * w;
                double flutterY = VisualEnvironment.windY(pt.x, pt.y, pt.z, tSec) * 0.35 * w;
                double sway = Math.sin(pt.ageSec * 2.1 + pt.phase) * 0.38 * w;
                double swayZ = Math.cos(pt.ageSec * 1.7 + pt.phase) * 0.32 * w;
                pt.x += (pt.vx * 0.55 * w + curlX + sway) * dt;
                pt.y += (pt.vy + flutterY) * dt;
                pt.z += (pt.vz * 0.55 * w + curlZ + swayZ) * dt;
                pt.rotX += pt.vRotX * dt;
                pt.rotY += pt.vRotY * dt;
                pt.rotZ += pt.vRotZ * dt;
            }

            double dx = pt.x - p.x, dz = pt.z - p.z;
            int groundY = mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(pt.x), (int) Math.floor(pt.z));
            if (pt.ageSec >= pt.maxAgeSec || dx * dx + dz * dz > maxRSq || (!embers && pt.y <= groundY + 0.02)) {
                it.remove();
                continue;
            }

            float life = pt.ageSec / pt.maxAgeSec;
            float fade = life < 0.12f ? life / 0.12f : (life > 0.78f ? (1f - life) / 0.22f : 1f);
            Color rawBase = resolvePetalColor(m, pt.variant);
            // Warm golden-hour / twilight environmental harmonization for natural petals & snowflakes
            Color base = embers ? rawBase : VisualEnvironment.tintWithEnvironment(rawBase, 0.18f + 0.20f * VisualEnvironment.sunsetFactor);
            Color tip = VisualFx.blend(base, Color.WHITE, snow ? 0.85f : 0.48f);

            if (embers) {
                // Rising glowing fire/neon embers with dual-layer additive glow
                VisualFx.drawGlowSprite(event, pt.x, pt.y, pt.z, pt.size * 2.2f, VisualFx.withAlpha(base, Math.round(205f * fade)));
                VisualFx.drawGlowSprite(event, pt.x, pt.y, pt.z, pt.size * 0.85f, VisualFx.withAlpha(Color.WHITE, Math.round(245f * fade)));
                continue;
            }

            // Build 3D tumbled diamond/petal quad around (pt.x, pt.y, pt.z)
            double cx = Math.cos(pt.rotX), sx = Math.sin(pt.rotX);
            double cy = Math.cos(pt.rotY), sy = Math.sin(pt.rotY);
            double sLen = pt.size * (snow ? 1.0 : 1.45);
            double sWid = pt.size * (snow ? 1.0 : 0.85);

            // Local axis u (length) and v (width) rotated in 3D
            double ux = cy * sLen, uy = sy * sx * sLen, uz = sy * cx * sLen;
            double vx = 0, vy = cx * sWid, vz = -sx * sWid;

            Color cBase = VisualFx.withAlpha(base, Math.round(230f * fade));
            Color cTip = VisualFx.withAlpha(tip, Math.round(240f * fade));

            if (snow) {
                ShapeRenderer.drawGlowQuad3D(event.context, event.renderer,
                        pt.x - ux, pt.y - uy, pt.z - uz,
                        pt.x + vx, pt.y + vy, pt.z + vz,
                        pt.x + ux, pt.y + uy, pt.z + uz,
                        pt.x - vx, pt.y - vy, pt.z - vz,
                        cTip, cBase, cTip, cBase, true);
            } else {
                ShapeRenderer.drawQuad3D(event.context, event.renderer,
                        pt.x - ux, pt.y - uy, pt.z - uz,
                        pt.x + vx, pt.y + vy, pt.z + vz,
                        pt.x + ux, pt.y + uy, pt.z + uz,
                        pt.x - vx, pt.y - vy, pt.z - vz,
                        cBase, cTip, cTip, cBase, true);
            }

            if (glowShimmer.getValue() && (pt.variant == 0 || snow)) {
                VisualFx.drawGlowSprite(event, pt.x, pt.y, pt.z, pt.size * 1.45f, VisualFx.withAlpha(tip, Math.round(95f * fade)));
            }
        }
    }

    private Color resolvePetalColor(String m, int variant) {
        if ("Snowflakes".equals(m)) {
            return variant == 0 ? new Color(225, 245, 255) : Color.WHITE;
        }
        if ("Autumn Leaves".equals(m)) {
            return switch (variant) {
                case 0 -> new Color(245, 118, 35);
                case 1 -> new Color(228, 52, 42);
                default -> new Color(255, 195, 58);
            };
        }
        if ("Neon Embers".equals(m)) {
            return switch (variant) {
                case 0 -> new Color(255, 115, 38);
                case 1 -> new Color(255, 208, 65);
                default -> new Color(255, 65, 125);
            };
        }
        if ("Theme".equals(m)) {
            return UiMath.resolveColor(customColor.getValue(), true);
        }
        // Sakura cherry blossoms: delicate pastel pinks & ivory blush
        return switch (variant) {
            case 0 -> new Color(255, 168, 212);
            case 1 -> new Color(255, 205, 230);
            default -> new Color(255, 128, 186);
        };
    }

    @Override
    public void onDisable() {
        petals.clear();
        lastWorld = null;
        lastFrameNs = 0L;
    }
}
