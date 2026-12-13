package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;

/**
 * Pvp AutoShieldBreaker (shown as Auto Shield Disabler): swaps to an axe and hits a blocking player to disable
 * their shield, then swaps back. On Hit only acts when you attack; Automatic acts by itself.
 */
public final class AutoShieldBreaker extends PortModule implements Rotation.Source {
    private final Range hitDelay = range("Hit Delay"), cooldown = range("Break Cooldown");
    private final Timer cooldownTimer = new Timer(), hitTimer = new Timer(), swapTimer = new Timer();
    private int backSlot = -1, inventorySlot = -1;
    private boolean swapped;

    public AutoShieldBreaker() { super("Auto Shield Disabler"); }

    @Override public void onEnable() { Rotations.add(this); }
    @Override public void onDisable() { Rotations.remove(this); backSlot = inventorySlot = -1; swapped = false; }

    private static boolean shielding(PlayerEntity player) { return player.isUsingItem() && player.getActiveItem().getItem() == Items.SHIELD; }
    private int axe(int from, int to) {
        for (int slot = from; slot <= to; slot++) if (mc.player.getInventory().getStack(slot).getItem() instanceof AxeItem) return slot;
        return -1;
    }

    @Override public void onMotion(Motion motion) {
        if (!motion.pre) return;
        if (!mc.player.isAlive()) { backSlot = inventorySlot = -1; swapped = false; return; }
        if (mc.player.fallDistance > 2.0) return;
        if (swapped && swapTimer.passed(hitDelay.rolled() + 400.0F)) swapped = false;
        if (backSlot != -1 && !swapped && mc.currentScreen == null && !Inv.usingConsumable()) {
            if (bool("Swap Back")) {
                if (inventorySlot != -1) Inv.swapSlot(inventorySlot, backSlot); else Inv.select(backSlot);
            }
            backSlot = inventorySlot = -1;
        }
        if (mc.targetedEntity instanceof PlayerEntity player) breakShield(player);
    }

    @Override public boolean onAttackKey() {
        if (!is("Mode", "On Hit") || mc.currentScreen != null || !mc.isWindowFocused()) return false;
        if (!(mc.targetedEntity instanceof PlayerEntity player) || Targets.friend(player) || !Targets.valid(player) || !shielding(player)) return false;
        int slot = axe(0, 8);
        if (slot != -1) { if (backSlot == -1) { backSlot = Inv.selected(); inventorySlot = -1; } Inv.select(slot); }
        return false;
    }

    @Override public Rotation rotation() {
        if (!bool("Silent Aim") || mc.player.fallDistance > 2.0) return null;
        PlayerEntity target = Targets.closestPlayer(num("Max Yaw"));
        if (target == null || mc.player.distanceTo(target) > 3.0F || !mc.player.canSee(target) || !Targets.valid(target)) return null;
        Rotation look = Aim.to(target.getEyePos());
        if (Math.abs(MathHelper.wrapDegrees(look.yaw - mc.player.getYaw())) > num("Max Yaw")) return null;
        return breakShield(target) ? look : null;
    }

    private boolean breakShield(PlayerEntity player) {
        if (mc.player.fallDistance > 2.0 || mc.currentScreen != null || !mc.isWindowFocused() || Inv.usingConsumable() || mc.player.isUsingItem()) return false;
        if (!(Aim.rand(0, 100) <= num("Chance")) || !cooldownTimer.passed(cooldown)) return false;
        if (!is("Mode", "Automatic") || Targets.friend(player) || !Targets.valid(player) || !shielding(player)) return false;
        if (!(mc.player.getMainHandStack().getItem() instanceof AxeItem)) {
            if (swapped) return false;
            int slot = axe(0, 8);
            if (slot != -1) { backSlot = Inv.selected(); inventorySlot = -1; Inv.select(slot); swapped = true; swapTimer.reset(); }
            else if (bool("From Inventory")) {
                int stored = axe(9, 35);
                if (stored != -1) { backSlot = Inv.selected(); inventorySlot = stored; Inv.swapSlot(stored, backSlot); swapped = true; swapTimer.reset(); }
            }
            hitTimer.reset();
            hitDelay.reroll();
            return false;
        }
        if (!hitTimer.passed(hitDelay)) return false;
        Inv.attack(player);
        if (bool("Stun")) Inv.attack(player);
        notice("Broke target's shield!");
        swapped = false;
        cooldownTimer.reset();
        cooldown.reroll();
        return true;
    }
}
