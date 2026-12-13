package dev.koth.module.mace;

import dev.koth.combat.Aim;
import dev.koth.combat.Flags;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.WindChargeEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Pvp WindChargeAura: hits enemy wind charges flying at you so they blow up away from you. */
public final class WindChargeAura extends PortModule implements Rotation.Source {
    private final Timer timer = new Timer();

    public WindChargeAura() { super("Wind Charge Aura"); }

    @Override public void onEnable() { Rotations.add(this); }
    @Override public void onDisable() { Rotations.remove(this); }

    @Override public Rotation rotation() {
        if (mc.player.isUsingItem() || bool("In Air Only") && mc.player.isOnGround()) return null;
        if (Flags.obbyCrystalBusy || Rotations.actedThisTick()) return null;
        boolean waiting = !timer.passed(100.0F);
        Entity charge = closestCharge();
        if (charge == null) return null;
        Vec3d center = charge.getBoundingBox().getCenter();
        Rotation rotation = Rotations.limitedTowards(center);
        if (bool("Humanized Aim") && !rotation.flag) rotation = Aim.jitter(rotation, center);
        float maxYaw = num("Max Yaw") * 2.0F;
        if (rotation.yaw - mc.player.getYaw() > maxYaw || rotation.yaw - mc.player.getYaw() < -maxYaw) return null;
        if (!mc.player.canSee(charge) || distance(charge) > num("Reach") || waiting) return null;
        if (rotation.flag) return rotation;
        Inv.attack(charge);
        timer.reset();
        return rotation;
    }

    private Entity closestCharge() {
        WindChargeEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof WindChargeEntity charge && charge.isAlive() && charge.getOwner() != mc.player) {
                Vec3d center = charge.getBoundingBox().getCenter();
                double distance = mc.player.squaredDistanceTo(center.x, center.y, center.z);
                if (!(Math.sqrt(distance) > 5.0) && distance < bestDistance) { best = charge; bestDistance = distance; }
            }
        }
        return best;
    }

    private double distance(Entity entity) {
        Vec3d eyes = mc.player.getEyePos();
        var box = entity.getBoundingBox();
        double x = eyes.x - MathHelper.clamp(eyes.x, box.minX, box.maxX);
        double y = eyes.y - MathHelper.clamp(eyes.y, box.minY, box.maxY);
        double z = eyes.z - MathHelper.clamp(eyes.z, box.minZ, box.maxZ);
        return Math.sqrt(x * x + y * y + z * z);
    }
}
