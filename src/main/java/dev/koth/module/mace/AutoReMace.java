package dev.koth.module.mace;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.Port;
import dev.koth.combat.PortModule;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Pvp AutoReMace: after a mace hit it switches Auto Elytra on, looks above the target to fly back up,
 * then looks at their head to come down for another slam.
 */
public final class AutoReMace extends PortModule {
    private final Timer timer = new Timer();
    private boolean active;
    private PlayerEntity target;

    public AutoReMace() { super("Auto Re Mace"); }

    @Override public void onFrame() {
        if (!active) return;
        if (target == null || !target.isAlive() || mc.player.distanceTo(target) > 100.0F) { active = false; return; }
        if (timer.passed(1000.0F) && (mc.player.isOnGround() || timer.passed(5000.0F))) { active = false; return; }
        if (!timer.passed(100.0F)) return;
        float smoothing = num("Rotation Smoothing") / 2.0F;
        if (!timer.passed(600.0F)) {
            if (!Port.enabled("Auto Elytra")) Port.setEnabled("Auto Elytra", true);
            Aim.smooth(Aim.to(target.getEntityPos().add(0.0, num("Above Them"), 0.0)), smoothing, 0.0F, 0.5F);
            return;
        }
        if (!timer.passed(1400.0F)) {
            Aim.smooth(Aim.to(target.getEyePos()), smoothing, 0.0F, 0.5F);
            return;
        }
        if (World.heightAboveGround(mc.player) < 1.0) active = false;
    }

    @Override public boolean onAttackEntity(Entity entity) {
        if (entity instanceof PlayerEntity player && Inv.mace(mc.player.getMainHandStack())) {
            target = player;
            active = true;
            timer.reset();
        }
        return false;
    }
}
