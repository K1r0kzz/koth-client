package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.PacketReceiveEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.math.MathHelper;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Spawns an ascending holographic soul specter with expanding shockwaves & spiraling embers on totem pops. */
public final class TotemPopChams extends Module {
    private static final class PopGhost {
        final double x, y, z;
        final float width, height;
        final double spawnSec;
        final long seed;
        PopGhost(double x, double y, double z, float width, float height, double spawnSec) {
            this.x = x; this.y = y; this.z = z;
            this.width = width; this.height = height; this.spawnSec = spawnSec;
            this.seed = Double.doubleToLongBits(x * 19.0 + z * 37.0) ^ Double.doubleToLongBits(spawnSec * 991.0);
        }
    }

    private final FloatSetting duration = new FloatSetting("Duration (s)", 1.7f, 0.4f, 4.0f);
    private final FloatSetting floatSpeed = new FloatSetting("Float Speed", 1.15f, 0.0f, 3.0f);
    private final BoolSetting expand = new BoolSetting("Expand Fade", true);
    private final BoolSetting throughWalls = new BoolSetting("Through Walls", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", true);
    private final ColorSetting color = new ColorSetting("Color", new Color(90, 240, 200, 210));
    private final List<PopGhost> ghosts = new ArrayList<>();
    private Object lastWorld = null;

    public TotemPopChams() {
        super("Totem Pop Chams", "Spawns a luminous rising soul hologram with shockwaves & embers when a totem pops.", Category.Visual.ordinal());
        settings.add(duration);
        settings.add(floatSpeed);
        settings.add(expand);
        settings.add(throughWalls);
        settings.add(themeColor);
        settings.add(color);
        color.visibleWhen(v -> !themeColor.getValue());
    }

    @Subscribe
    public void onPacketReceive(PacketReceiveEvent event) {
        if (event.getPacket() instanceof EntityStatusS2CPacket pkt && pkt.getStatus() == 35) {
            mc.execute(() -> {
                if (mc.world == null) return;
                if (pkt.getEntity(mc.world) instanceof PlayerEntity player) {
                    if (ghosts.size() >= 16) ghosts.remove(0);
                    ghosts.add(new PopGhost(player.getX(), player.getY(), player.getZ(),
                            player.getWidth(), player.getHeight(), VisualFx.timeSec()));
                }
            });
        }
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.world == null) {
            ghosts.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            ghosts.clear();
            return;
        }
        if (ghosts.isEmpty()) return;

        double now = VisualFx.timeSec();
        double maxAge = Math.max(0.25, duration.getValue());
        Color base = UiMath.resolveColor(color.getValue(), themeColor.getValue());
        Color hot = VisualFx.blend(base, Color.WHITE, 0.58f);
        boolean depthTest = !throughWalls.getValue();
        boolean perf = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality);

        Iterator<PopGhost> it = ghosts.iterator();
        while (it.hasNext()) {
            PopGhost g = it.next();
            float t = (float) ((now - g.spawnSec) / maxAge);
            if (t >= 1.0f) {
                it.remove();
                continue;
            }
            float ease = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
            float fade = (1.0f - t) * (1.0f - t * 0.3f);
            double lift = ease * 1.65 * floatSpeed.getValue();
            double grow = expand.getValue() ? ease * 0.24 : 0.0;
            float hw = (float) (g.width * 0.5 + grow);
            float yMin = (float) (g.y + lift);
            float yMax = (float) (g.y + g.height + lift + grow * 0.6);

            // Expanding ground shockwave ring at the totem pop origin
            float ringR = 0.45f + ease * 1.95f;
            ShapeRenderer.drawGlowRing(event.context, event.renderer,
                    (float) g.x, (float) g.y + 0.05f, (float) g.z,
                    ringR, 0.032f, 0.20f,
                    VisualFx.withAlpha(hot, Math.round(235f * fade)),
                    VisualFx.withAlpha(base, Math.round(135f * fade)));

            // Rising holographic soul glass body: vertical Fresnel gradient faces + glowing corner pillars
            float x1 = (float) g.x - hw, z1 = (float) g.z - hw;
            float x2 = (float) g.x + hw, z2 = (float) g.z + hw;
            Color botGrad = VisualFx.withAlpha(base, MathHelper.clamp(Math.round(92f * fade), 0, 255));
            Color topGrad = VisualFx.withAlpha(hot, MathHelper.clamp(Math.round(145f * fade), 0, 255));
            Color line = VisualFx.withAlpha(hot, MathHelper.clamp(Math.round(235f * fade), 0, 255));
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer, x1, yMin, z1, x2, yMin, z1, x2, yMax, z1, x1, yMax, z1, botGrad, botGrad, topGrad, topGrad, depthTest);
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer, x2, yMin, z1, x2, yMin, z2, x2, yMax, z2, x2, yMax, z1, botGrad, botGrad, topGrad, topGrad, depthTest);
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer, x2, yMin, z2, x1, yMin, z2, x1, yMax, z2, x2, yMax, z2, botGrad, botGrad, topGrad, topGrad, depthTest);
            ShapeRenderer.drawGlowQuad3D(event.context, event.renderer, x1, yMin, z2, x1, yMin, z1, x1, yMax, z1, x1, yMax, z2, botGrad, botGrad, topGrad, topGrad, depthTest);
            ShapeRenderer.drawBoxOutline(event.context, event.renderer, x1, yMin, z1, x2, yMax, z2, line);

            // Ascending halo ring around ghost's head + radiant soul core bloom
            VisualFx.drawVolumetricRing(event, g.x, yMax + 0.14, g.z, hw * 1.05, 0.028, 0.0, 0.0, 28,
                    VisualFx.withAlpha(hot, Math.round(215f * fade)), VisualFx.withAlpha(base, 0), depthTest);
            VisualFx.drawGlowSprite(event, g.x, (yMin + yMax) * 0.5, g.z, 0.72f * fade, VisualFx.withAlpha(base, Math.round(135f * fade)), depthTest);

            // Spiraling golden/theme soul ember sparks rising around the pop
            if (!perf) {
                for (int k = 0; k < 8; k++) {
                    double ang = ((g.seed + k * 2654435761L) & 0xFFFF) / 65535.0 * Math.PI * 2.0 + t * 3.8;
                    double rad = hw + 0.18 + ease * 0.55;
                    double sx = g.x + Math.cos(ang) * rad;
                    double sy = yMin + (k / 8.0) * (yMax - yMin) + ease * 0.55;
                    double sz = g.z + Math.sin(ang) * rad;
                    Color spCol = (k & 1) == 0 ? new Color(255, 224, 110) : hot;
                    VisualFx.drawGlowSprite(event, sx, sy, sz, 0.11f * fade, VisualFx.withAlpha(spCol, Math.round(210f * fade)), depthTest);
                    VisualFx.drawGlowSprite(event, sx, sy, sz, 0.042f * fade, VisualFx.withAlpha(Color.WHITE, Math.round(235f * fade)), depthTest);
                }
            }
        }
    }

    @Override
    public void onDisable() {
        ghosts.clear();
        lastWorld = null;
    }
}
