package dev.koth.addon.module;

import dev.koth.BoolSetting;
import dev.koth.Category;
import dev.koth.ColorSetting;
import dev.koth.FloatSetting;
import dev.koth.Module;
import dev.koth.Subscribe;
import dev.koth.client.KothVisuals;
import dev.koth.event.Render3DEvent;
import dev.koth.math.UiMath;
import dev.koth.render.Render2D;
import dev.koth.render.ShapeRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.awt.Color;

/** Renders cyber-glass glowing 3D hitboxes, luminous eye-height scanner rings, and glowing look-ray beams. */
public final class HitboxESP extends Module {
    private final FloatSetting range = new FloatSetting("Range", 32f, 4f, 80f);
    private final BoolSetting players = new BoolSetting("Players", true);
    private final BoolSetting crystals = new BoolSetting("Crystals", true);
    private final BoolSetting mobs = new BoolSetting("Mobs", false);
    private final BoolSetting fill = new BoolSetting("Fill", true);
    private final BoolSetting eyeLine = new BoolSetting("Eye Line", true);
    private final BoolSetting lookRay = new BoolSetting("Look Ray", true);
    private final BoolSetting throughWalls = new BoolSetting("Through Walls", false);
    private final BoolSetting themeColor = new BoolSetting("Theme Color", true);
    private final ColorSetting color = new ColorSetting("Color", new Color(110, 205, 255, 230));
    private final ColorSetting friendColor = new ColorSetting("Friend Color", new Color(80, 245, 175, 230));

    public HitboxESP() {
        super("Hitbox ESP", "Draws glowing cyber-glass 3D hitboxes, eye-height scanner rings and look beams.", Category.Visual.ordinal());
        settings.add(range);
        settings.add(players);
        settings.add(crystals);
        settings.add(mobs);
        settings.add(fill);
        settings.add(eyeLine);
        settings.add(lookRay);
        settings.add(throughWalls);
        settings.add(themeColor);
        settings.add(color);
        settings.add(friendColor);
        color.visibleWhen(v -> !themeColor.getValue());
    }

    @Subscribe
    public void onRender3D(Render3DEvent event) {
        if (mc.player == null || mc.world == null) return;
        double maxDistSq = range.getValue() * range.getValue();
        boolean depthTest = !throughWalls.getValue();
        Color main = UiMath.resolveColor(color.getValue(), themeColor.getValue());
        Color fCol = friendColor.getValue() != null ? friendColor.getValue() : new Color(80, 245, 175);

        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || e.isRemoved()) continue;
            double distSq = mc.player.squaredDistanceTo(e);
            if (distSq > maxDistSq) continue;
            float distFade = (float) Math.max(0.32, Math.min(1.0, 1.15 - Math.sqrt(distSq) / Math.max(8.0, range.getValue())));

            boolean isPlayer = e instanceof PlayerEntity;
            boolean isCrystal = e instanceof EndCrystalEntity;
            boolean isMob = !isPlayer && e instanceof LivingEntity;
            if ((isPlayer && !players.getValue()) || (isCrystal && !crystals.getValue())
                    || (isMob && !mobs.getValue()) || (!isPlayer && !isCrystal && !isMob)) {
                continue;
            }
            if (isPlayer && KothVisuals.botFilter != null && !KothVisuals.botFilter.isValidTarget(e)) continue;

            boolean friend = isPlayer && KothVisuals.friendManager != null && KothVisuals.friendManager.isFriend(e.getName().getString());
            float hurtFrac = (e instanceof LivingEntity le && le.hurtTime > 0) ? MathHelper.clamp(le.hurtTime / 10.0f, 0f, 1f) : 0f;
            Color c = friend ? fCol : (hurtFrac > 0.01f ? VisualFx.blend(main, new Color(255, 86, 110), hurtFrac * 0.90f) : main);
            Color hot = VisualFx.blend(c, Color.WHITE, 0.48f);
            Color line = VisualFx.withAlpha(hot, MathHelper.clamp(Math.round(c.getAlpha() * distFade), 70, 255));
            Color fillCol = VisualFx.withAlpha(c, Math.round((34f + hurtFrac * 34f) * distFade));

            Vec3d pos = Render2D.getInterpolatedPos(e);
            float hw = e.getWidth() * 0.5f;
            float h = e.getHeight();
            float x1 = (float) pos.x - hw, y1 = (float) pos.y, z1 = (float) pos.z - hw;
            float x2 = (float) pos.x + hw, y2 = (float) pos.y + h, z2 = (float) pos.z + hw;

            if (fill.getValue()) {
                ShapeRenderer.drawFilledBox(event.context, event.renderer, x1, y1, z1, x2, y2, z2, fillCol, depthTest);
            }
            ShapeRenderer.drawBoxOutline(event.context, event.renderer, x1, y1, z1, x2, y2, z2, line);

            // Glowing vertical accent corner pillars for crisp depth readability
            Color pillarTop = VisualFx.withAlpha(hot, 235);
            Color pillarBot = VisualFx.withAlpha(c, 165);
            ShapeRenderer.drawGlowLine3D(event.context, event.renderer, x1, y1, z1, x1, y2, z1, pillarBot, pillarTop, depthTest);
            ShapeRenderer.drawGlowLine3D(event.context, event.renderer, x2, y1, z1, x2, y2, z1, pillarBot, pillarTop, depthTest);
            ShapeRenderer.drawGlowLine3D(event.context, event.renderer, x2, y1, z2, x2, y2, z2, pillarBot, pillarTop, depthTest);
            ShapeRenderer.drawGlowLine3D(event.context, event.renderer, x1, y1, z2, x1, y2, z2, pillarBot, pillarTop, depthTest);

            if (eyeLine.getValue() && e instanceof LivingEntity) {
                float ey = (float) (pos.y + e.getEyeHeight(e.getPose()));
                Color eyeCol = new Color(255, 92, 118, 235);
                ShapeRenderer.drawGlowLine3D(event.context, event.renderer, x1, ey, z1, x2, ey, z1, eyeCol, eyeCol, depthTest);
                ShapeRenderer.drawGlowLine3D(event.context, event.renderer, x2, ey, z1, x2, ey, z2, eyeCol, eyeCol, depthTest);
                ShapeRenderer.drawGlowLine3D(event.context, event.renderer, x2, ey, z2, x1, ey, z2, eyeCol, eyeCol, depthTest);
                ShapeRenderer.drawGlowLine3D(event.context, event.renderer, x1, ey, z2, x1, ey, z1, eyeCol, eyeCol, depthTest);
            }

            if (lookRay.getValue() && e instanceof LivingEntity) {
                float td = VisualFx.tickDelta();
                double yawRad = Math.toRadians(MathHelper.lerpAngleDegrees(td, e.lastYaw, e.getYaw()));
                double pitchRad = Math.toRadians(MathHelper.lerp(td, e.lastPitch, e.getPitch()));
                double dx = -Math.sin(yawRad) * Math.cos(pitchRad);
                double dy = -Math.sin(pitchRad);
                double dz = Math.cos(yawRad) * Math.cos(pitchRad);
                double ex = pos.x, ey = pos.y + e.getEyeHeight(e.getPose()), ez = pos.z;
                double tx = ex + dx * 1.55, ty = ey + dy * 1.55, tz = ez + dz * 1.55;
                VisualFx.drawGlowRibbon3D(event, ex, ey, ez, tx, ty, tz, 0.014, 0.005,
                        VisualFx.withAlpha(Color.WHITE, 235), VisualFx.withAlpha(c, 190), depthTest);
                VisualFx.drawGlowSprite(event, tx, ty, tz, 0.085f, VisualFx.withAlpha(hot, 220), depthTest);
            }
        }
    }
}
