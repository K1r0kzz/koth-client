package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.Items;

/** Pvp InstantCrossbow: swaps to a crossbow and loads it as fast as possible, then switches off. */
public final class InstantCrossbow extends PortModule {
    private int previousSlot = -1, bowSlot = -1, inventorySlot = -1;

    public InstantCrossbow() { super("Instant Crossbow"); }

    @Override public void onEnable() { swapIn(); }
    @Override public void onDisable() {
        if (mc.player != null && mc.world != null && mc.player.isAlive()) swapOut(); else clear();
        Keys.releaseUse();
    }

    @Override public void onTick() {
        if (!mc.player.isAlive()) { clear(); Keys.releaseUse(); return; }
        if (bowSlot != -1 && mc.player.getInventory().getStack(bowSlot).getItem() != Items.CROSSBOW) clear();
        if (mc.currentScreen != null) { Keys.releaseUse(); return; }
        var stack = mc.player.getMainHandStack();
        if (stack.getItem() != Items.CROSSBOW) {
            Keys.releaseUse();
            if (inventorySlot != -1 && bowSlot != -1) Inv.swapSlot(inventorySlot, bowSlot);
            clear();
            if (isEnabled()) toggle();
            return;
        }
        if (CrossbowItem.isCharged(stack)) { Keys.releaseUse(); return; }
        int pull = Math.max(1, CrossbowItem.getPullTime(stack, mc.player));
        if (mc.player.isUsingItem() && mc.player.getItemUseTime() >= pull) Keys.releaseUse();
        else mc.options.useKey.setPressed(true);
    }

    private void swapIn() {
        if (mc.player.getMainHandStack().getItem() == Items.CROSSBOW) return;
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).getItem() == Items.CROSSBOW) {
                previousSlot = Inv.selected(); bowSlot = slot; inventorySlot = -1;
                Inv.select(slot);
                return;
            }
        }
        if (!bool("From Inventory")) return;
        for (int slot = 9; slot < 36; slot++) {
            if (mc.player.getInventory().getStack(slot).getItem() == Items.CROSSBOW) {
                int current = Inv.selected();
                previousSlot = current; bowSlot = current; inventorySlot = slot;
                Inv.swapSlot(slot, current);
                return;
            }
        }
    }
    private void swapOut() {
        if (inventorySlot != -1) Inv.swapSlot(inventorySlot, bowSlot);
        else if (previousSlot != -1) Inv.select(previousSlot);
        clear();
    }
    private void clear() { previousSlot = bowSlot = inventorySlot = -1; }
}
