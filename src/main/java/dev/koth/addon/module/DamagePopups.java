package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.client.KothVisuals;
import dev.koth.event.ClientTickEvent;
import dev.koth.event.Render2DEvent;
import dev.koth.render.MsdfFont;
import dev.koth.render.Render2D;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Spawns floating pop-bounce 2D damage and healing popups on hit entities. */
public final class DamagePopups extends Module {
    private static final class Popup {
        final double x, y, z;
        final double vx, vz;
        final float delta;
        final double startSec;
        Popup(double x, double y, double z, double vx, double vz, float delta, double startSec) {
            this.x = x; this.y = y; this.z = z;
            this.vx = vx; this.vz = vz;
            this.delta = delta; this.startSec = startSec;
        }
    }

    private final FloatSetting duration = new FloatSetting("Duration (s)", 1.1f, 0.4f, 2.5f);
    private final FloatSetting scale = new FloatSetting("Scale", 1.0f, 0.5f, 1.8f);
    private final BoolSetting playersOnly = new BoolSetting("Players Only", false);
    private final BoolSetting showHeals = new BoolSetting("Show Heals", true);
    private final Map<Integer, Float> lastHealth = new HashMap<>();
    private final Map<Integer, Float> nextHealthScratch = new HashMap<>();
    private final List<Popup> popups = new ArrayList<>();
    private final Matrix4f scratchMatrix = new Matrix4f();
    private Object lastWorld = null;

    public DamagePopups() {
        super("Damage Popups", "Shows animated bouncing damage and heal numbers on nearby hits.", Category.Visual.ordinal());
        settings.add(duration);
        settings.add(scale);
        settings.add(playersOnly);
        settings.add(showHeals);
    }

    @Subscribe
    public void onTick(ClientTickEvent event) {
        if (mc.player == null || mc.world == null) {
            lastHealth.clear();
            popups.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            lastHealth.clear();
            popups.clear();
        }
        double now = VisualFx.timeSec();
        nextHealthScratch.clear();
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity le) || e == mc.player || e.isRemoved()) continue;
            if (playersOnly.getValue() && !(e instanceof PlayerEntity)) continue;
            if (mc.player.squaredDistanceTo(e) > 36.0 * 36.0) continue;

            float hp = le.getHealth() + le.getAbsorptionAmount();
            Float prev = lastHealth.get(e.getId());
            if (prev != null) {
                float diff = hp - prev;
                if (diff < -0.25f || (showHeals.getValue() && diff > 0.4f)) {
                    if (popups.size() >= 36) popups.remove(0);
                    double ang = Math.random() * Math.PI * 2.0;
                    double drift = 0.22 + Math.random() * 0.25;
                    popups.add(new Popup(
                            e.getX() + (Math.random() - 0.5) * 0.35,
                            e.getY() + e.getHeight() * 0.78,
                            e.getZ() + (Math.random() - 0.5) * 0.35,
                            Math.cos(ang) * drift,
                            Math.sin(ang) * drift,
                            diff, now));
                }
            }
            nextHealthScratch.put(e.getId(), hp);
        }
        lastHealth.clear();
        lastHealth.putAll(nextHealthScratch);
    }

    @Subscribe
    public void onRender2D(Render2DEvent event) {
        if (mc.player == null || mc.world == null || popups.isEmpty()) return;
        if (mc.currentScreen != null || dev.koth.ui.mc.Overlay.visible) return;
        MsdfFont font = KothVisuals.fontManager != null ? KothVisuals.fontManager.getDefaultFont() : null;
        if (font == null) return;

        double now = VisualFx.timeSec();
        double maxAge = Math.max(0.25, duration.getValue());
        float baseScale = scale.getValue();

        Iterator<Popup> it = popups.iterator();
        while (it.hasNext()) {
            Popup p = it.next();
            float t = (float) ((now - p.startSec) / maxAge);
            if (t >= 1.0f) {
                it.remove();
                continue;
            }
            // Smooth parabolic ballistic arc with damped elastic pop-in
            double rise = 1.08 * t - 0.40 * t * t;
            Vec3d sp = Render2D.worldToScreen(new Vec3d(p.x + p.vx * t, p.y + rise, p.z + p.vz * t));
            if (sp.z < 0.0 || sp.z >= 1.0) continue;

            boolean heal = p.delta > 0f;
            boolean heavy = !heal && p.delta <= -6.0f;
            float popBounce = 1.0f + (float) (Math.exp(-t * 14.0) * Math.sin(t * 26.0 - 0.9) * 0.32);
            float sc = baseScale * popBounce * (heavy ? 1.18f : 1.0f);
            float alpha = MathHelper.clamp(t < 0.12f ? t / 0.12f : (1.0f - (t - 0.12f) / 0.88f), 0f, 1f);
            int a = MathHelper.clamp(Math.round(255f * alpha), 0, 255);

            String text = heal ? String.format("+%.1f", p.delta) : (heavy ? String.format("CRIT -%.1f", -p.delta) : String.format("-%.1f", -p.delta));
            Color c = heal
                    ? new Color(88, 248, 162, a)
                    : (heavy ? new Color(255, 218, 72, a) : new Color(255, 96, 108, a));
            Color shadow = new Color(0, 0, 0, Math.round(185f * alpha));

            Matrix4f m = scratchMatrix.identity().scale(sc, sc, sc);
            float tw = font.getTextWidth(text);
            float lh = font.getLineHeight();
            float tx = (float) sp.x / sc - tw * 0.5f;
            float ty = (float) sp.y / sc - lh * 0.5f;
            // Sleek miniature Liquid Glass capsule behind every hit, crit & heal popup
            float padX = heavy ? 4.4f : 3.2f, padY = heavy ? 1.8f : 1.2f;
            Color rimCol = heal
                    ? new Color(88, 248, 162, Math.round(215f * alpha))
                    : (heavy ? new Color(255, 214, 72, Math.round(235f * alpha)) : new Color(255, 96, 112, Math.round(185f * alpha)));
            HudGlass.drawPanel(event.renderer, event.context, m,
                    tx - padX, ty - padY, tw + padX * 2f, lh + padY * 2f,
                    heavy ? 3.8f : 3.0f, rimCol, alpha * (heavy ? 1.0f : 0.85f), heavy);
            font.drawText(m, text, tx + 0.8f, ty + 0.8f, shadow);
            font.drawText(m, text, tx, ty, c);
        }
    }

    @Override
    public void onDisable() {
        lastHealth.clear();
        popups.clear();
        lastWorld = null;
    }
}
