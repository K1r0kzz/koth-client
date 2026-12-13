package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.World;
import net.minecraft.entity.Entity;
import net.minecraft.item.AxeItem;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp SilentAim: when you swing at air (or a block with a sword) near a target, the hit is redirected with a
 * server-side rotation to the closest body part. Continuous Tracking keeps the server aim on the target.
 */
public final class SilentAim extends PortModule implements Rotation.Source {
    private static final String[] PARTS = {"Head", "Neck", "Chest", "Waist", "Thighs", "Legs"};
    private static final double[] HEIGHTS = {0.95, 0.85, 0.7, 0.55, 0.35, 0.1};
    private Entity pendingTarget;
    private boolean pending, attacking;
    private Vec3d dot;

    public SilentAim() { super("Silent Aim"); }

    @Override public void onEnable() { reset(); Rotations.add(this); }
    @Override public void onDisable() { reset(); Rotations.remove(this); }
    private void reset() { dot = null; pendingTarget = null; pending = false; attacking = false; }

    private boolean killAuraOn() { return Port.enabled("Kill Aura"); }
    private boolean weaponOk() {
        var stack = mc.player.getMainHandStack();
        return Inv.sword(stack) || stack.getItem() instanceof AxeItem || Inv.mace(stack) || !bool("Weapon Only");
    }
    private boolean outside(Rotation rotation) {
        return Math.abs(Aim.wrap(rotation.yaw - mc.player.getYaw())) > num("Max Yaw") || Math.abs(rotation.pitch - mc.player.getPitch()) > num("Max Pitch");
    }
    private Entity target() {
        Entity entity = bool("Player Only") ? Targets.closestPlayer() : Targets.closestEntity();
        return entity != null && entity.isAlive() && !(mc.player.distanceTo(entity) > 3.0F) && mc.player.canSee(entity) && !World.webBetween(entity) ? entity : null;
    }
    private boolean missing() {
        HitResult hit = mc.crosshairTarget;
        return hit != null && (hit.getType() == HitResult.Type.MISS || hit.getType() == HitResult.Type.BLOCK && Inv.sword(mc.player.getMainHandStack()));
    }

    @Override public boolean onSwing(boolean pre) {
        if (!pre || attacking || mc.currentScreen != null || !mc.isWindowFocused() || killAuraOn() || !weaponOk() || !missing()) return false;
        Entity entity = target();
        if (entity == null || outside(Aim.to(aimPoint(entity)))) return false;
        pendingTarget = entity;
        pending = true;
        return true;
    }
    @Override public boolean onBlockBreaking() {
        if (mc.currentScreen != null || !mc.isWindowFocused() || killAuraOn()) return false;
        HitResult hit = mc.crosshairTarget;
        if (hit == null || hit.getType() != HitResult.Type.BLOCK || !Inv.sword(mc.player.getMainHandStack())) return false;
        Entity entity = target();
        return entity != null && !outside(Aim.to(aimPoint(entity)));
    }

    @Override public Rotation rotation() {
        Entity entity = pendingTarget;
        pendingTarget = null;
        if (entity != null && !entity.isAlive()) entity = null;
        if (killAuraOn()) { pending = false; dot = null; return null; }
        if (bool("Continuous Tracking")) {
            if (entity == null) entity = target();
            Rotation rotation = entity != null ? aimAt(entity) : null;
            if (rotation != null) {
                dot = aimPoint(entity);
                if (pending) { pending = false; hit(entity); }
                return rotation;
            }
            dot = null;
        }
        if (!pending) return null;
        pending = false;
        if (entity == null) return null;
        Rotation rotation = aimAt(entity);
        if (rotation == null) return null;
        dot = aimPoint(entity);
        hit(entity);
        return rotation;
    }
    private Rotation aimAt(Entity entity) {
        if (!weaponOk()) return null;
        if (!bool("Continuous Tracking") && !missing()) return null;
        if (entity == null || !entity.isAlive() || mc.player.distanceTo(entity) > 3.0F || !mc.player.canSee(entity) || World.webBetween(entity)) return null;
        Rotation rotation = Aim.to(aimPoint(entity));
        return outside(rotation) ? null : rotation;
    }
    private void hit(Entity entity) {
        Port.preAttack();
        attacking = true;
        Inv.attack(entity);
        attacking = false;
    }
    private Vec3d aimPoint(Entity entity) {
        Vec3d eyes = mc.player.getEyePos();
        Box box = entity.getBoundingBox();
        double height = box.maxY - box.minY;
        if (height <= 0.0) return entity.getEyePos();
        double x = MathHelper.clamp(eyes.x, box.minX, box.maxX), z = MathHelper.clamp(eyes.z, box.minZ, box.maxZ);
        double horizontal = (eyes.x - x) * (eyes.x - x) + (eyes.z - z) * (eyes.z - z), best = Double.POSITIVE_INFINITY;
        Vec3d point = null;
        for (int i = 0; i < PARTS.length; i++) {
            if (!multi("Aim Points", PARTS[i])) continue;
            double y = box.minY + HEIGHTS[i] * height, dy = eyes.y - y, distance = horizontal + dy * dy;
            if (distance < best) { best = distance; point = new Vec3d(x, y, z); }
        }
        return point != null ? point : entity.getEyePos();
    }

    @Override public void onRenderWorld(float tickDelta) {
        if (!bool("Render Dot") || dot == null) return;
        float size = num("Dot Size");
        int color = color("Dot Color");
        int outline = (Math.min(255, ((color >>> 24) & 255) + 55) << 24) | (color & 0xFFFFFF);
        Render3D.box(new Box(dot.x - size, dot.y - size, dot.z - size, dot.x + size, dot.y + size, dot.z + size), 0, outline);
    }
}
