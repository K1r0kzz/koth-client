package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Pvp HitFix: holds back hits that would be wasted (target still in hurt time, or in the air with Only On
 * Ground) and lands them as soon as they count.
 */
public final class HitFix extends PortModule implements Rotation.Source {
    private final Timer timer = new Timer();
    private boolean pending, attacking;
    private PlayerEntity target;

    public HitFix() { super("Hit Fix"); }

    @Override public void onEnable() { pending = false; target = null; attacking = false; Rotations.add(this); }
    @Override public void onDisable() { pending = false; target = null; attacking = false; Rotations.remove(this); }

    /** Whether hitting this player now would be wasted. */
    private boolean hold(PlayerEntity player) {
        if (player == null) return false;
        if (bool("Weapon Only") && !Inv.sword(mc.player.getMainHandStack())) return false;
        if (bool("Damage Tick") && player.hurtTime != 0) return true;
        return bool("Only On Ground") && World.heightAboveGround(player) > 0.3F;
    }
    private PlayerEntity aimed() {
        HitResult hit = mc.crosshairTarget;
        if (hit == null || hit.getType() != HitResult.Type.ENTITY || !(hit instanceof EntityHitResult entityHit)) return null;
        return entityHit.getEntity() instanceof PlayerEntity player ? player : null;
    }
    private boolean defer(boolean alreadyPending) {
        if (mc.currentScreen != null || !mc.isWindowFocused()) return false;
        PlayerEntity player = aimed();
        if (player == null || !(alreadyPending || hold(player))) return false;
        pending = true;
        target = player;
        timer.reset();
        return true;
    }

    @Override public boolean onSwing(boolean pre) {
        if (!pre || attacking) return false;
        return defer(false);
    }
    @Override public boolean onAttackEntity(Entity entity) { return !attacking && defer(pending); }
    @Override public boolean onResetCooldown() { return !attacking && defer(pending); }

    @Override public Rotation rotation() {
        if (!pending || mc.player.isUsingItem()) return null;
        PlayerEntity player = target != null && target.isAlive() ? target : Targets.closestPlayer();
        if (player == null || mc.player.distanceTo(player) > 3.0F || !mc.player.canSee(player)) { pending = false; target = null; return null; }
        if (hold(player)) return null;
        if (timer.passed(1000.0F)) { pending = false; target = null; return null; }
        Rotation look = Aim.to(player.getEyePos());
        pending = false;
        target = null;
        Port.preAttack();
        attacking = true;
        Inv.attack(player);
        attacking = false;
        return look;
    }
}
