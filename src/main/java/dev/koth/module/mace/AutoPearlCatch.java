package dev.koth.module.mace;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp AutoPearlCatch: throws a pearl straight up, then a wind charge under you so you fly up and catch it.
 * The throws use an exclusive server-side rotation that is confirmed by a movement packet before each use.
 */
public final class AutoPearlCatch extends PortModule implements Rotation.Source {
    private static final float GIVE_UP = 1500.0F;
    private final Timer timer = new Timer();
    private boolean pearlThrown, chargeThrown, lookedUp, chargeReady;
    private float startPitch;
    private Rotation locked;
    private boolean lockConfirmed, applied, used, usedConfirmed, finishAfterUse;
    private Object world;
    private int lastUseAge = Integer.MIN_VALUE;

    public AutoPearlCatch() { super("Auto Pearl Catch"); }

    @Override public void onEnable() { Rotations.add(this); reset(); }
    @Override public void onDisable() {
        releaseLock();
        world = null;
        lastUseAge = Integer.MIN_VALUE;
        Rotations.remove(this);
    }
    @Override public void onJoin() { lastUseAge = Integer.MIN_VALUE; reset(); }

    @Override public void onFrame() {
        if (world != mc.world) reset();
        if (!bool("Legit Rotate")) return;
        if (usingItem()) { pause(); return; }
        float smoothing = num("Smoothing") / 2.0F;
        if (!pearlThrown) {
            if (Aim.smoothPitch(new Rotation(mc.player.getYaw(), -90.0F), smoothing, 0.0F, 0.2F)) lookedUp = true;
            return;
        }
        if (!timer.passed(moving() ? num("Moving Delay") : num("Wind Charge Delay"))) return;
        if (chargeThrown) {
            if (used) return;
            if (Aim.smoothPitch(new Rotation(mc.player.getYaw(), startPitch), smoothing, 0.0F, 0.2F)) toggle();
        } else chargeReady = true;
    }

    @Override public Rotation rotation() {
        if (world != mc.world) reset();
        boolean using = usingItem();
        if (!Rotations.canRotate()) { reset(); return null; }
        if (using) { pause(); return !used && !usedConfirmed ? null : locked; }
        if (locked != null && (used || usedConfirmed)) return locked;
        if (!mc.isWindowFocused() || mc.currentScreen != null) {
            if (!used && !usedConfirmed) releaseLock();
            return null;
        }
        int pearl = pearlThrown ? -1 : slot(Items.ENDER_PEARL);
        int charge = slot(Items.WIND_CHARGE);
        if (!pearlThrown && pearl == -1 || charge == -1) { toggle(); return null; }
        if (bool("Legit Rotate")) {
            if (lookedUp) {
                var rotation = lock(new Rotation(mc.player.getYaw(), -90.0F));
                if (use(pearl)) { pearlThrown = true; lookedUp = false; timer.reset(); }
                return rotation;
            }
            if (chargeReady) {
                if (ownPearl() != null) {
                    var rotation = lock(new Rotation(mc.player.getYaw(), -90.0F + forwardSpeed() * 1.6F));
                    if (use(charge)) { chargeThrown = true; chargeReady = false; }
                    return new Rotation(rotation.yaw, rotation.pitch);
                }
                if (gaveUp()) toggle();
            }
            return null;
        }
        if (!pearlThrown) {
            var rotation = lock(new Rotation(mc.player.getYaw(), -90.0F));
            if (use(pearl)) { pearlThrown = true; timer.reset(); }
            return rotation;
        }
        if (!timer.passed(moving() ? num("Moving Delay") : num("Wind Charge Delay"))) return new Rotation(mc.player.getYaw(), -90.0F);
        if (ownPearl() != null) {
            var rotation = lock(new Rotation(mc.player.getYaw(), -90.0F + forwardSpeed() * 1.6F));
            if (use(charge)) finishAfterUse = true;
            return new Rotation(rotation.yaw, rotation.pitch);
        }
        if (gaveUp()) toggle();
        return null;
    }

    @Override public void onMotion(Motion motion) {
        if (locked == null) return;
        if (motion.pre) {
            if (!Rotations.claim(this, locked)) applied = false;
            else { motion.set(locked.yaw, locked.pitch); applied = true; }
        } else if (applied) {
            applied = false;
            if (!Rotations.holds(this)) return;
            if (used) { used = false; usedConfirmed = true; }
            else if (usedConfirmed) {
                usedConfirmed = false;
                boolean finish = finishAfterUse;
                releaseLock();
                if (finish && isEnabled()) toggle();
            } else lockConfirmed = true;
        }
    }

    /** Your newest pearl in the world (falls back to the first pearl entity if it is yours). */
    private EnderPearlEntity ownPearl() {
        EnderPearlEntity newest = null;
        int age = Integer.MAX_VALUE;
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof EnderPearlEntity pearl && pearl.getOwner() == mc.player && pearl.age < age) { age = pearl.age; newest = pearl; }
        }
        if (newest == null) {
            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof EnderPearlEntity pearl) { if (pearl.getOwner() == mc.player) newest = pearl; break; }
            }
        }
        return newest;
    }

    private float forwardSpeed() {
        Vec3d velocity = mc.player.getVelocity();
        double yaw = Math.toRadians(mc.player.getYaw());
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0.0, Math.cos(yaw)).normalize();
        return (float)(velocity.x * forward.x + velocity.z * forward.z);
    }
    private boolean moving() { return mc.player.getVelocity().x != 0.0 || mc.player.getVelocity().z != 0.0; }
    private boolean gaveUp() { return timer.passed(Math.max(num("Wind Charge Delay"), num("Moving Delay")) + GIVE_UP); }

    /** True while you use an item yourself (and for one tick after). */
    private boolean usingItem() {
        int age = mc.player.age;
        if (mc.player.isUsingItem() || mc.options.useKey.isPressed()) { lastUseAge = age; return true; }
        if (lastUseAge == Integer.MIN_VALUE) return false;
        int since = age - lastUseAge;
        if (since >= 0 && since <= 1) return true;
        lastUseAge = Integer.MIN_VALUE;
        return false;
    }
    private void pause() {
        if (!used && !usedConfirmed) releaseLock();
        lookedUp = false;
        chargeReady = false;
    }

    private Rotation lock(Rotation rotation) {
        if (locked == null) {
            locked = new Rotation(rotation.yaw, rotation.pitch);
            lockConfirmed = false; applied = false; used = false;
        }
        Rotations.claim(this, locked);
        return locked;
    }
    /** Uses the item in a slot with the locked rotation, once the server has seen that rotation. */
    private boolean use(int slot) {
        if (locked == null || !lockConfirmed || used || Rotations.actedThisTick()) return false;
        Inv.select(slot);
        float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
        boolean accepted;
        try {
            mc.player.setYaw(locked.yaw);
            mc.player.setPitch(locked.pitch);
            accepted = mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND).isAccepted();
            Rotations.acted();
            used = true;
            if (accepted) mc.player.swingHand(Hand.MAIN_HAND);
        } finally {
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
        }
        return accepted;
    }
    private void releaseLock() {
        Rotations.release(this);
        locked = null;
        lockConfirmed = applied = used = usedConfirmed = finishAfterUse = false;
    }
    private void reset() {
        boolean worldChanged = world != mc.world;
        releaseLock();
        pearlThrown = chargeThrown = lookedUp = chargeReady = false;
        timer.reset();
        world = mc.world;
        if (worldChanged) lastUseAge = Integer.MIN_VALUE;
        if (mc.player != null) startPitch = mc.player.getPitch();
    }
    private int slot(net.minecraft.item.Item item) {
        for (int slot = 0; slot < 9; slot++) {
            var stack = mc.player.getInventory().getStack(slot);
            if (!stack.isEmpty() && stack.getItem() == item) return slot;
        }
        return -1;
    }
}
