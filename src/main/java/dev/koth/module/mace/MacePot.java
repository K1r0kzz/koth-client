package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Hand;

/** Pvp MacePot: throws Speed and Strength splash potions (from the hotbar or inventory) when you lack them. */
public final class MacePot extends PortModule implements Rotation.Source {
    private final Timer delay = new Timer(), swapped = new Timer(), speedTimer = new Timer(), strengthTimer = new Timer();
    private Integer inventorySlot, hotbarSlot;

    public MacePot() { super("Mace Pot"); }

    @Override public void onEnable() { Rotations.add(this); }
    @Override public void onDisable() { Rotations.remove(this); inventorySlot = null; }

    @Override public Rotation rotation() {
        if (mc.currentScreen != null || !mc.isWindowFocused() || !delay.passed(num("Delay"))) return null;
        boolean speed = mc.player.hasStatusEffect(StatusEffects.SPEED), strength = mc.player.hasStatusEffect(StatusEffects.STRENGTH);
        if (mc.player.isOnGround()) {
            if (!speed && speedTimer.passed(300.0F)) {
                var result = potion(StatusEffects.SPEED, speedTimer);
                if (result != null || pulled) return finish(result);
            }
            if (!strength && strengthTimer.passed(300.0F)) {
                var result = potion(StatusEffects.STRENGTH, strengthTimer);
                if (result != null || pulled) return finish(result);
            }
        }
        if (speed && strength && inventorySlot != null && hotbarSlot != null) {
            Inv.swapSlot(inventorySlot, hotbarSlot);
            inventorySlot = null;
            if (bool("Auto Disable")) toggle();
        }
        return null;
    }

    private boolean pulled;
    private Rotation finish(Rotation result) { pulled = false; return result; }

    /** Throws the potion if it is in the hotbar, or pulls it from the inventory into the held slot. */
    private Rotation potion(RegistryEntry<StatusEffect> effect, Timer timer) {
        Integer hotbar = splash(0, 9, effect);
        if (hotbar != null) {
            delay.reset();
            timer.reset();
            return thrown(hotbar);
        }
        Integer inventory = splash(0, 36, effect);
        if (inventory != null) {
            pull(inventory);
            delay.reset();
            pulled = true;
        }
        return null;
    }

    private void pull(int slot) {
        if (inventorySlot == null && hotbarSlot == null) { inventorySlot = slot; hotbarSlot = Inv.selected(); }
        swapped.reset();
        Inv.swapSlot(slot, Inv.selected());
    }

    private Rotation thrown(int slot) {
        float pitch = num("Pitch") - 1.0F + RANDOM.nextFloat();
        Inv.withSlot(slot, () -> {
            float previous = mc.player.getPitch();
            mc.player.setPitch(num("Pitch") - 1.0F + RANDOM.nextFloat());
            Inv.use(Hand.MAIN_HAND);
            mc.player.setPitch(previous);
        }, true);
        return new Rotation(mc.player.getYaw(), pitch);
    }

    /** InventoryUtil.e_Integer: first splash potion of the effect between two inventory indices. */
    private static Integer splash(int from, int to, RegistryEntry<StatusEffect> effect) {
        for (int slot = from; slot < to; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.getItem() == Items.SPLASH_POTION && (effect == null || has(stack, effect))) return slot;
        }
        return null;
    }
    private static boolean has(ItemStack stack, RegistryEntry<StatusEffect> effect) {
        var contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (contents == null) return false;
        for (StatusEffectInstance instance : contents.getEffects()) if (instance.getEffectType() == effect) return true;
        return false;
    }
}
