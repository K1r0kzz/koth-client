package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Targets;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.util.hit.HitResult;

/** Pvp NoMissDelay: swinging at air with a sword or axe no longer resets your attack cooldown. */
public final class NoMissDelay extends PortModule {
    private boolean allowMiss;

    public NoMissDelay() { super("No Miss Delay"); }

    private boolean missWithWeapon() {
        HitResult hit = mc.crosshairTarget;
        return hit != null && (Inv.sword(mc.player.getMainHandStack()) || mc.player.getMainHandStack().getItem() instanceof AxeItem)
            && hit.getType() == HitResult.Type.MISS;
    }

    @Override public boolean onResetCooldown() {
        if (!missWithWeapon()) return false;
        if (bool("In Combat Only") && !inCombat()) { allowMiss = true; return false; }
        allowMiss = Aim.rand(1, 100) <= integer("Humanize %");
        return !allowMiss;
    }

    @Override public boolean onSwing(boolean pre) {
        if (pre || !missWithWeapon() || allowMiss) return false;
        mc.player.handSwinging = false;
        return true;
    }

    private boolean inCombat() {
        float range = num("Range"), squared = range * range;
        for (PlayerEntity player : mc.world.getPlayers()) {
            if (player != mc.player && player.isAlive() && Targets.valid(player) && !Targets.friend(player)
                && mc.player.squaredDistanceTo(player) <= squared) return true;
        }
        return false;
    }
}
