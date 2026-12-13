package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.event.ExplosionEvent;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.ShapeRenderer;
import net.minecraft.util.math.MathHelper;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Highlights explosions with dual shockwave rings, glowing flash core, and rising ember sparks. */
public final class ExplosionVisualizer extends Module {
    private static final class Blast {
        final double x, y, z;
        final float power;
        final double startSec;
        final long seed;
        Blast(double x, double y, double z, float power, double startSec) {
            this.x = x; this.y = y; this.z = z; this.power = power; this.startSec = startSec;
            this.seed = Double.doubleToLongBits(x * 31.0 + z * 17.0) ^ Double.doubleToLongBits(startSec * 997.0);
        }
    }

    private final FloatSetting duration = new FloatSetting("Duration (s)", 1.4f, 0.3f, 5.0f);
    private final BoolSetting fillBox = new BoolSetting("Core Flash", true);
    private final BoolSetting embers = new BoolSetting("Ember Sparks", true);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", true);
    private final ColorSetting color = new ColorSetting("Color", new Color(255, 130, 50, 225));
    private final List<Blast> blasts = new ArrayList<>();
    private Object lastWorld = null;

    public ExplosionVisualizer() {
        super("Explosion Visualizer", "Marks explosions with dual shockwave rings, core flash and rising sparks.", Category.Visual.ordinal());
        settings.add(duration);
        settings.add(fillBox);
        settings.add(embers);
        settings.add(themeColor);
        settings.add(color);
        color.visibleWhen(v -> !themeColor.getValue());
    }

    @Subscribe
    public void onExplosion(ExplosionEvent event) {
        if (!isEnabled()) return;
        mc.execute(() -> {
            if (!isEnabled() || mc.world == null) return;
            if (blasts.size() >= 20) blasts.remove(0);
            blasts.add(new Blast(event.x, event.y, event.z, Math.max(1f, event.power), VisualFx.timeSec()));
        });
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.world == null) {
            blasts.clear();
            lastWorld = null;
            return;
        }
        if (lastWorld != mc.world) {
            lastWorld = mc.world;
            blasts.clear();
            return;
        }
        if (blasts.isEmpty()) return;

        double nowSec = VisualFx.timeSec();
        double maxAge = Math.max(0.20, duration.getValue());
        Color base = UiMath.resolveColor(color.getValue(), themeColor.getValue());
        Color whiteHot = new Color(255, 250, 232);
        Color emberWarm = VisualFx.blend(base, new Color(255, 165, 58), 0.45f);

        Iterator<Blast> it = blasts.iterator();
        while (it.hasNext()) {
            Blast b = it.next();
            float t = (float) ((nowSec - b.startSec) / maxAge);
            if (t >= 1.0f) {
                it.remove();
                continue;
            }
            float ease = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
            float fade = (1.0f - t) * (1.0f - t * 0.35f);
            float maxR = Math.min(6.0f, b.power * 0.72f);
            // Physically-inspired thermal blackbody cooling: white-hot flash -> warm plasma -> base accent
            Color hot = t < 0.25f
                    ? VisualFx.blend(whiteHot, emberWarm, t / 0.25f)
                    : VisualFx.blend(emberWarm, base, MathHelper.clamp((t - 0.25f) / 0.55f, 0f, 1f));

            // Primary fast outer shockwave ring
            float r1 = 0.35f + ease * maxR;
            Color line1 = VisualFx.withAlpha(hot, Math.round(235f * fade));
            Color glow1 = VisualFx.withAlpha(base, Math.round(135f * fade));
            ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) b.x, (float) b.y + 0.06f, (float) b.z, r1, 0.032f, 0.18f, line1, glow1);

            // Secondary trailing inner wave
            if (t > 0.08f) {
                float t2 = MathHelper.clamp((t - 0.08f) / 0.92f, 0f, 1f);
                float r2 = 0.20f + (1f - (1f - t2) * (1f - t2)) * maxR * 0.68f;
                float fade2 = (1f - t2) * 0.75f;
                ShapeRenderer.drawGlowRing(event.context, event.renderer, (float) b.x, (float) b.y + 0.12f, (float) b.z,
                        r2, 0.020f, 0.12f, VisualFx.withAlpha(base, Math.round(180f * fade2)), VisualFx.withAlpha(base, Math.round(80f * fade2)));
            }

            // Glowing faceted core crystal + soft billboard flash
            if (fillBox.getValue()) {
                float coreFade = Math.max(0f, 1f - t * 1.45f);
                if (coreFade > 0.02f) {
                    float cr = 0.32f * (1f - t * 0.45f);
                    VisualFx.drawCrystal3D(event, b.x, b.y + 0.15, b.z, cr, cr * 1.25, cr,
                            VisualFx.withAlpha(hot, Math.round(215f * coreFade)),
                            VisualFx.withAlpha(base, Math.round(150f * coreFade)),
                            VisualFx.withAlpha(base.darker(), Math.round(120f * coreFade)), true);
                    VisualFx.drawGlowSprite(event, b.x, b.y + 0.2, b.z, 0.95f * (0.6f + t * 0.8f),
                            VisualFx.withAlpha(hot, Math.round(170f * coreFade)));
                }
            }

            // Rising deterministic ember sparks
            if (embers.getValue()) {
                int count = "Performance".equalsIgnoreCase(dev.koth.ui.aurora.AuroraState.visualQuality) ? 5 : 10;
                for (int i = 0; i < count; i++) {
                    double ang = ((b.seed + i * 2654435761L) & 0xFFFF) / 65535.0 * Math.PI * 2.0;
                    double rad = (0.35 + ((i * 37) % 10) * 0.16) * ease * Math.min(2.6, maxR * 0.55);
                    double rise = (0.4 + ((i * 53) % 10) * 0.18) * t * 2.2 - 0.55 * t * t;
                    double sx = b.x + Math.cos(ang) * rad;
                    double sy = b.y + 0.15 + rise;
                    double sz = b.z + Math.sin(ang) * rad;
                    VisualFx.drawGlowSprite(event, sx, sy, sz, 0.16f * (1f - t * 0.5f),
                            VisualFx.withAlpha((i & 1) == 0 ? hot : base, Math.round(210f * fade)));
                }
            }
        }
    }

    @Override
    public void onDisable() {
        blasts.clear();
        lastWorld = null;
    }
}
