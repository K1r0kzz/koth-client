package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.registry.RegistryKeys;

/** Pvp BreachSwap: swaps from a sword to your best Breach mace right before a hit, then back. */
public final class BreachSwap extends PortModule {
    private int previousSlot = -1;
    private int wait;

    public BreachSwap() { super("Breach Swap"); }

    @Override public void onTick() {
        if (wait == 0) {
            if (previousSlot != -1) { Inv.select(previousSlot); previousSlot = -1; }
        } else wait--;
    }

    @Override public void onPreAttack() { trySwap(); }
    @Override public boolean onAttackKey() { trySwap(); return false; }

    private void trySwap() {
        if (RANDOM.nextFloat() * 100.0F > num("Chance")) wait = 1;
        if (wait > 0 || mc.player.fallDistance > 1.5) return;
        if (previousSlot != -1 || !Inv.sword(mc.player.getMainHandStack())) return;
        previousSlot = Inv.selected();
        int slot = bestMace();
        if (slot != -1) { Inv.select(slot); wait = 1; }
    }

    private int bestMace() {
        int best = -1, bestLevel = -1;
        for (int slot = 0; slot <= 8; slot++) {
            if (!Inv.mace(mc.player.getInventory().getStack(slot))) continue;
            int level = breach(slot);
            if (level > bestLevel) { bestLevel = level; best = slot; }
        }
        return best;
    }

    private int breach(int slot) {
        var stack = mc.player.getInventory().getStack(slot);
        if (stack == null) return 0;
        var entry = mc.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(Enchantments.BREACH);
        return entry.map(e -> EnchantmentHelper.getLevel(e, stack)).orElse(0);
    }
}
