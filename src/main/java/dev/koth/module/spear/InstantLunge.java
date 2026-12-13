package dev.koth.module.spear;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Timer;
import dev.koth.module.mace.EngineModule;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;

/**
 * Pvp InstantLunge: swaps to your Lunge spear and lunges instantly, then optionally swaps back. Works with Auto Mace:
 * it waits while the combat engine is swapping, and doesn't swap back if Auto Mace / Mace Swap moved to the mace.
 */
public final class InstantLunge extends PortModule {
    private final Range backDelay = range("Swap Back Delay");
    private final Timer timer = new Timer();
    private int previousSlot = -1;
    /** Ticks spent waiting to swap back, and waiting for the stab charge. Both are bounded so the module never hangs. */
    private int backTicks, chargeTicks;
    private static final int MAX_BACK_TICKS = 40, MAX_CHARGE_TICKS = 40;

    public InstantLunge() { super("Instant Lunge"); }

    @Override public void onEnable() { previousSlot = -1; backTicks = chargeTicks = 0; }

    @Override public void onTick() {
        int spear = lungeSlot();
        if (previousSlot != -1) {
            backTicks++;
            // A stuck engine queue must not keep the spear in hand forever.
            if (timer.passed(backDelay) && (!EngineModule.engineSwapping() || backTicks > MAX_BACK_TICKS)) {
                // Auto Mace / Mace Swap moved off the spear meanwhile: keep their slot instead of swapping back over it.
                // Inv.select is refused while a stronger module owns the hotbar (Hotbar.claim): retry next tick
                // instead of dropping the swap back, which left the spear selected.
                if (spear != -1 && Inv.selected() == spear && !Inv.select(previousSlot) && backTicks <= MAX_BACK_TICKS) return;
                previousSlot = -1;
                toggle();
            }
            return;
        }
        if (spear == -1 || mc.player.isUsingItem() || mc.player.getHungerManager().getFoodLevel() < 6
            || EngineModule.engineSwapping()) return;
        // The server checks the stab's charge with 5 ticks of leeway (isBelowMinimumAttackCharge(stack, 5)), vanilla's
        // doAttack with none. A slot change does not reset the charge until the next player tick, on either side.
        if (bool("Early Stab") && mc.player.isBelowMinimumAttackCharge(mc.player.getInventory().getStack(spear), 5)) {
            if (++chargeTicks > MAX_CHARGE_TICKS) toggle();
            return;
        }
        if (Inv.selected() == spear) {
            // Grim PacketOrderB (clients before 26.3): a STAB needs its swing before the next packet; vanilla's
            // attackWithPiercingWeapon also syncs the slot first, so send it the same way as the swap path.
            var held = mc.player.getMainHandStack().get(DataComponentTypes.PIERCING_WEAPON);
            if (held != null && !mc.interactionManager.isFlyingLocked()) {
                mc.interactionManager.attackWithPiercingWeapon(held);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
            toggle();
            return;
        }
        int origin = Inv.selected();
        // Refused by a stronger module's hotbar hold: try again next tick rather than stab with its item.
        if (!Inv.select(spear)) { if (++chargeTicks > MAX_CHARGE_TICKS) toggle(); return; }
        previousSlot = origin;
        var weapon = mc.player.getMainHandStack().get(DataComponentTypes.PIERCING_WEAPON);
        if (weapon != null && !mc.interactionManager.isFlyingLocked()) {
            mc.interactionManager.attackWithPiercingWeapon(weapon);
            mc.player.swingHand(Hand.MAIN_HAND);
        }
        if (!bool("Swap Back")) { previousSlot = -1; toggle(); }
        else { timer.reset(); backDelay.reroll(); backTicks = 0; }
    }

    private static int lungeSlot() {
        for (int slot = 0; slot < 9; slot++) {
            var stack = mc.player.getInventory().getStack(slot);
            if (stack.isIn(ItemTags.SPEARS) && Inv.level(stack, Enchantments.LUNGE) > 0) return slot;
        }
        return -1;
    }
}
