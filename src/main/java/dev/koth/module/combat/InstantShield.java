package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import net.minecraft.item.Items;

/** Pvp InstantShield: holding the Swap Key swaps to your shield (hotbar or inventory) and blocks; releasing swaps back. */
public final class InstantShield extends PortModule {
    private boolean held;
    private int previousSlot = -1, shieldSlot = -1, inventorySlot = -1;

    public InstantShield() { super("Instant Shield"); }

    @Override public void onDisable() { Keys.releaseUse(); clear(); held = false; }

    @Override public void onTick() {
        if (!mc.player.isAlive()) { clear(); Keys.releaseUse(); return; }
        if (shieldSlot != -1 && mc.player.getInventory().getStack(shieldSlot).getItem() != Items.SHIELD) clear();
        int bind = key("Swap Key");
        boolean down = bind != -1 && Keys.down(bind);
        boolean pressed = down && !held, released = !down && held;
        held = down;
        if (mc.currentScreen == null) {
            if (pressed && previousSlot == -1) swapIn();
            else if (released && previousSlot != -1) swapOut();
        }
        if (mc.currentScreen == null && inventorySlot != -1 && shieldSlot != -1 && Inv.selected() != shieldSlot) {
            Inv.swapSlot(inventorySlot, shieldSlot);
            clear();
        }
        if (mc.currentScreen == null && holdingShield()) mc.options.useKey.setPressed(true);
        else Keys.releaseUse();
    }

    private void swapIn() {
        if (mc.player.getMainHandStack().getItem() == Items.SHIELD) return;
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).getItem() == Items.SHIELD) {
                previousSlot = Inv.selected(); shieldSlot = slot; inventorySlot = -1;
                Inv.select(slot);
                return;
            }
        }
        if (!bool("From Inventory")) return;
        for (int slot = 9; slot < 36; slot++) {
            if (mc.player.getInventory().getStack(slot).getItem() == Items.SHIELD) {
                int current = Inv.selected();
                previousSlot = current; shieldSlot = current; inventorySlot = slot;
                Inv.swapSlot(slot, current);
                return;
            }
        }
    }
    private void swapOut() {
        if (inventorySlot != -1) Inv.swapSlot(inventorySlot, shieldSlot);
        else Inv.select(previousSlot);
        clear();
    }
    private void clear() { previousSlot = shieldSlot = inventorySlot = -1; }
    private boolean holdingShield() {
        return mc.player.getMainHandStack().getItem() == Items.SHIELD
            || mc.player.getOffHandStack().getItem() == Items.SHIELD && !Inv.usingConsumable();
    }
}
