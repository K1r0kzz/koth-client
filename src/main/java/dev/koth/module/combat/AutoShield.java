package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp AutoShield: raises your shield when a sword/mace user is about to hit you (they swung recently, are close
 * or moving at you) and lowers it to let you hit back; never blocks against axes. Shield Disable Tracker waits out
 * the 5 s cooldown after your shield is disabled.
 */
public final class AutoShield extends PortModule {
    private final Timer swing = new Timer(), attacked = new Timer(), disabled = new Timer();
    private boolean waitingDisable;
    /** Read by other modules: your shield is disabled right now. */
    public static boolean shieldDisabled;

    public AutoShield() { super("Auto Shield"); }

    @Override public void onDisable() { waitingDisable = false; shieldDisabled = false; Keys.releaseUse(); }

    @Override public void onMotion(Motion motion) {
        if (waitingDisable) {
            if (!disabled.passed(5000.0F)) { Keys.releaseUse(); return; }
            waitingDisable = false;
            shieldDisabled = false;
        }
        PlayerEntity target = Targets.closestPlayer(num("FOV"));
        if (!attacked.passed(100.0F)) return;
        if (target == null || mc.player.distanceTo(target) > num("Target Distance")) { Keys.releaseUse(); return; }
        if (!(mc.player.getMainHandStack().getItem() == Items.SHIELD || mc.player.getOffHandStack().getItem() == Items.SHIELD && !Inv.usingConsumable())) {
            Keys.releaseUse(); return;
        }
        if (mc.player.isGliding()) { Keys.releaseUse(); return; }
        if (target.getMainHandStack().getItem() instanceof AxeItem) { lower(); return; }
        if (!Inv.sword(target.getMainHandStack()) && !Inv.mace(target.getMainHandStack())) { lower(); return; }
        boolean theySwungLongAgo = swing.passed(625.0F * (0.94F - num("Sword Cooldown Correction") / 100.0F));
        if (!mc.player.isOnGround() && mc.player.fallDistance > 0.0 && mc.player.getAttackCooldownProgress(0.0F) > 0.94F) lower();
        else if (!theySwungLongAgo || !approaching(target) && !(mc.player.distanceTo(target) <= 3.0F)) {
            if (!mc.player.isOnGround() && mc.player.fallDistance <= 0.0) raise(); else lower();
        } else raise();
    }

    @Override public void onEntityStatus(LivingEntity entity, byte status) {
        if (!bool("Disable Tracker") || entity != mc.player) return;
        disabled.reset();
        waitingDisable = true;
        shieldDisabled = true;
        Keys.releaseUse();
        if (bool("Swap To Sword")) {
            for (int slot = 0; slot < 9; slot++) if (Inv.sword(mc.player.getInventory().getStack(slot))) { Inv.select(slot); break; }
        }
    }

    @Override public boolean onPacketIn(Packet<?> packet) {
        if (packet instanceof PlayerRespawnS2CPacket) { waitingDisable = false; shieldDisabled = false; }
        else if (packet instanceof EntityAnimationS2CPacket animation) {
            mc.execute(() -> {
                if (mc.world == null || mc.player == null) return;
                Entity entity = mc.world.getEntityById(animation.getEntityId());
                if (!(entity instanceof PlayerEntity)) return;
                PlayerEntity target = Targets.closestPlayer(num("FOV"));
                if (target != null && target.equals(entity)) swing.reset();
            });
        }
        return false;
    }

    @Override public boolean onAttackEntity(Entity target) {
        attacked.reset();
        return mc.player.isUsingItem();
    }

    private boolean approaching(PlayerEntity player) {
        Vec3d motion = new Vec3d(player.getX() - player.lastX, player.getY() - player.lastY, player.getZ() - player.lastZ);
        if (motion.length() < num("Movement Threshold") / 10.0F) return false;
        Vec3d towardsMe = mc.player.getEntityPos().subtract(player.getEntityPos()).normalize();
        return motion.normalize().dotProduct(towardsMe) > 0.0;
    }
    private void raise() { mc.options.useKey.setPressed(true); }
    private void lower() { mc.options.useKey.setPressed(false); }
}
