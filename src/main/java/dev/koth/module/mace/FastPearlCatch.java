package dev.koth.module.mace;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp FastPearlCatch: pearl + wind charge catch at fixed angles. Swap mode swaps hotbar slots;
 * Offhand mode moves the wind charge to the offhand so both throws happen back to back.
 */
public final class FastPearlCatch extends PortModule implements Rotation.Source {
    private enum Stage { PREP, PEARL, WIND, RESTORE }
    private final Timer timer = new Timer();
    private boolean pearlThrown, chargeThrown, lookedUp, chargeReady;
    private float startPitch, startYaw;
    private Rotation locked;
    private boolean lockConfirmed, applied, used, finishAfterUse;
    private Object world;
    private int lastUseAge = Integer.MIN_VALUE;
    private Stage stage = Stage.PREP;
    private int startSlot, offhandSlot = -1;

    public FastPearlCatch() { super("Fast Pearl Catch"); }

    @Override public void onEnable() { Rotations.add(this); reset(); }
    @Override public void onDisable() { releaseLock(); world = null; lastUseAge = Integer.MIN_VALUE; Rotations.remove(this); }
    @Override public void onJoin() { lastUseAge = Integer.MIN_VALUE; reset(); }

    private boolean legitSwap() { return bool("Legit Rotate") && is("Mode", "Swap"); }

    @Override public void onFrame() {
        if (world != mc.world) reset();
        if (!legitSwap()) return;
        if (usingItem()) { pause(); return; }
        float smoothing = num("Smoothing") / 2.0F;
        if (!pearlThrown) {
            if (Aim.smooth(new Rotation(startYaw, -num("Pearl Angle")), smoothing, 0.0F, 0.2F)) lookedUp = true;
        } else if (chargeThrown) {
            if (used) return;
            if (Aim.smooth(new Rotation(startYaw, startPitch), smoothing, 0.0F, 0.2F)) toggle();
        } else chargeReady = true;
    }

    @Override public Rotation rotation() {
        if (world != mc.world) reset();
        boolean using = usingItem();
        if (!Rotations.canRotate()) { reset(); return null; }
        if (using) { pause(); return used ? locked : null; }
        if (locked != null && used) return locked;
        if (!mc.isWindowFocused() || mc.currentScreen != null) { if (!used) releaseLock(); return null; }
        if (legitSwap()) {
            int pearl = pearlThrown ? -1 : slot(Items.ENDER_PEARL), charge = slot(Items.WIND_CHARGE);
            if (!pearlThrown && pearl == -1 || charge == -1) { toggle(); return null; }
            if (lookedUp) {
                var rotation = lock(new Rotation(startYaw, -num("Pearl Angle")));
                if (use(pearl, Hand.MAIN_HAND)) { pearlThrown = true; lookedUp = false; timer.reset(); }
                return rotation;
            }
            if (chargeReady) {
                if (ownPearl() != null) {
                    var rotation = lock(new Rotation(startYaw, -num("Wind Charge Angle") + forwardSpeed() * 1.6F));
                    if (use(charge, Hand.MAIN_HAND)) {
                        chargeThrown = true;
                        chargeReady = false;
                        if (bool("Swap Back") && startSlot != charge) Inv.select(startSlot);
                    }
                    return new Rotation(rotation.yaw, rotation.pitch);
                }
                if (gaveUp()) toggle();
            }
            return null;
        }
        if (is("Mode", "Offhand")) return offhand();
        int pearl = pearlThrown ? -1 : slot(Items.ENDER_PEARL), charge = slot(Items.WIND_CHARGE);
        if (!pearlThrown && pearl == -1 || charge == -1) { toggle(); return null; }
        if (!pearlThrown) {
            var rotation = lock(new Rotation(startYaw, -num("Pearl Angle")));
            if (use(pearl, Hand.MAIN_HAND)) { pearlThrown = true; timer.reset(); }
            return rotation;
        }
        if (ownPearl() != null) {
            var rotation = lock(new Rotation(startYaw, -num("Wind Charge Angle") + forwardSpeed() * 1.6F));
            if (use(charge, Hand.MAIN_HAND)) {
                if (bool("Swap Back") && startSlot != charge) Inv.select(startSlot);
                finishAfterUse = true;
            }
            return new Rotation(rotation.yaw, rotation.pitch);
        }
        if (gaveUp()) toggle();
        return null;
    }

    private Rotation offhand() {
        switch (stage) {
            case PREP -> {
                if (Rotations.actedThisTick()) return null;
                int pearl = slot(Items.ENDER_PEARL), charge = slot(Items.WIND_CHARGE);
                boolean chargeInOffhand = Inv.offhand(Items.WIND_CHARGE);
                if (pearl == -1 || !chargeInOffhand && charge == -1) { toggle(); return null; }
                startSlot = Inv.selected();
                offhandSlot = -1;
                if (!chargeInOffhand) {
                    if (Inv.selected() != charge) { Inv.select(charge); Inv.sync(); }
                    swapOffhand();
                    offhandSlot = charge;
                }
                if (Inv.selected() != pearl) { Inv.select(pearl); Inv.sync(); }
                Rotations.acted();
                stage = Stage.PEARL;
                return lock(new Rotation(startYaw, -num("Offhand Pearl Angle")));
            }
            case PEARL -> {
                int pearl = slot(Items.ENDER_PEARL);
                if (pearl == -1) { toggle(); return null; }
                var rotation = lock(new Rotation(startYaw, -num("Offhand Pearl Angle")));
                if (use(pearl, Hand.MAIN_HAND)) { timer.reset(); stage = Stage.WIND; }
                return rotation;
            }
            case WIND -> {
                if (ownPearlStrict() == null) { if (gaveUp1500()) toggle(); return null; }
                var rotation = lock(new Rotation(startYaw, -num("Offhand Wind Charge Angle") + forwardSpeed() * 1.6F));
                if (!Inv.offhand(Items.WIND_CHARGE)) {
                    if (gaveUp1500()) toggle();
                    return new Rotation(rotation.yaw, rotation.pitch);
                }
                if (use(-1, Hand.OFF_HAND)) stage = Stage.RESTORE;
                return new Rotation(rotation.yaw, rotation.pitch);
            }
            case RESTORE -> {
                if (Rotations.actedThisTick()) return null;
                if (offhandSlot != -1) {
                    if (Inv.selected() != offhandSlot) { Inv.select(offhandSlot); Inv.sync(); }
                    swapOffhand();
                }
                if (Inv.selected() != startSlot) { Inv.select(startSlot); Inv.sync(); }
                Rotations.acted();
                toggle();
                return null;
            }
        }
        return null;
    }

    private void swapOffhand() {
        Inv.send(new PlayerActionC2SPacket(PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
    }

    @Override public void onMotion(Motion motion) {
        if (locked == null) return;
        if (motion.pre) {
            if (!Rotations.claim(this, locked)) applied = false;
            else { motion.set(locked.yaw, locked.pitch); applied = true; }
        } else if (applied) {
            applied = false;
            if (!Rotations.holds(this)) return;
            if (used) {
                boolean finish = finishAfterUse;
                releaseLock();
                if (finish && isEnabled()) toggle();
            } else lockConfirmed = true;
        }
    }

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
    private EnderPearlEntity ownPearlStrict() {
        EnderPearlEntity newest = null;
        int age = Integer.MAX_VALUE;
        for (Entity entity : mc.world.getEntities()) {
            if (entity instanceof EnderPearlEntity pearl && pearl.getOwner() == mc.player && pearl.age < age) { age = pearl.age; newest = pearl; }
        }
        if (newest == null) {
            for (Entity entity : mc.world.getEntities()) {
                if (entity instanceof EnderPearlEntity pearl && pearl.getOwner() == mc.player) return pearl;
            }
        }
        return newest;
    }

    private float forwardSpeed() {
        Vec3d velocity = mc.player.getVelocity();
        double yaw = Math.toRadians(startYaw);
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0.0, Math.cos(yaw)).normalize();
        return (float)(velocity.x * forward.x + velocity.z * forward.z);
    }
    private boolean gaveUp() { return timer.passed(1500.0F); }
    private boolean gaveUp1500() { return timer.passed(1500.0F); }

    private boolean usingItem() {
        int age = mc.player.age;
        if (mc.player.isUsingItem() || mc.options.useKey.isPressed()) { lastUseAge = age; return true; }
        if (lastUseAge == Integer.MIN_VALUE) return false;
        int since = age - lastUseAge;
        if (since >= 0 && since <= 1) return true;
        lastUseAge = Integer.MIN_VALUE;
        return false;
    }
    private void pause() { if (!used) releaseLock(); lookedUp = false; chargeReady = false; }

    private Rotation lock(Rotation rotation) {
        if (locked == null) {
            locked = new Rotation(rotation.yaw, rotation.pitch);
            lockConfirmed = false; applied = false; used = false;
        }
        Rotations.claim(this, locked);
        return locked;
    }
    private boolean use(int slot, Hand hand) {
        if (locked == null || !lockConfirmed || used || Rotations.actedThisTick()) return false;
        if (slot >= 0) Inv.select(slot);
        float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
        boolean accepted;
        try {
            mc.player.setYaw(locked.yaw);
            mc.player.setPitch(locked.pitch);
            accepted = mc.interactionManager.interactItem(mc.player, hand).isAccepted();
            Rotations.acted();
            used = true;
            if (accepted) mc.player.swingHand(hand);
        } finally {
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
        }
        return accepted;
    }
    private void releaseLock() {
        Rotations.release(this);
        locked = null;
        lockConfirmed = applied = used = finishAfterUse = false;
    }
    private void reset() {
        boolean worldChanged = world != mc.world;
        releaseLock();
        pearlThrown = chargeThrown = lookedUp = chargeReady = false;
        stage = Stage.PREP;
        offhandSlot = -1;
        timer.reset();
        world = mc.world;
        if (worldChanged) lastUseAge = Integer.MIN_VALUE;
        if (mc.player != null) { startPitch = mc.player.getPitch(); startYaw = mc.player.getYaw(); startSlot = Inv.selected(); }
    }
    private int slot(Item item) {
        for (int slot = 0; slot < 9; slot++) {
            var stack = mc.player.getInventory().getStack(slot);
            if (!stack.isEmpty() && stack.getItem() == item) return slot;
        }
        return -1;
    }
}
