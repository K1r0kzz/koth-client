package dev.koth.combat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PotionItem;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;

/** Pvp InventoryUtil + InventoryUtil2 (hotbar, slots and vanilla interactions). */
public final class Inv {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private Inv() {}

    // ---- item classes ------------------------------------------------------------------------
    public static boolean sword(ItemStack stack) {
        Item item = stack.getItem();
        return item == Items.DIAMOND_SWORD || item == Items.NETHERITE_SWORD || item == Items.IRON_SWORD
            || item == Items.GOLDEN_SWORD || item == Items.STONE_SWORD || item == Items.WOODEN_SWORD;
    }
    public static boolean axe(ItemStack stack) {
        Item item = stack.getItem();
        return item == Items.DIAMOND_AXE || item == Items.NETHERITE_AXE || item == Items.IRON_AXE
            || item == Items.GOLDEN_AXE || item == Items.STONE_AXE || item == Items.WOODEN_AXE;
    }
    public static boolean pickaxe(ItemStack stack) {
        Item item = stack.getItem();
        return item == Items.DIAMOND_PICKAXE || item == Items.NETHERITE_PICKAXE || item == Items.IRON_PICKAXE
            || item == Items.GOLDEN_PICKAXE || item == Items.STONE_PICKAXE || item == Items.WOODEN_PICKAXE;
    }
    public static boolean mace(ItemStack stack) { return stack.getItem().equals(Items.MACE); }
    public static boolean windCharge(ItemStack stack) { return stack.getItem().equals(Items.WIND_CHARGE); }

    /** Enchantment level by key, also for enchanted books (ExtendedReach.c / InstantLunge.c). */
    public static int level(ItemStack stack, net.minecraft.registry.RegistryKey<net.minecraft.enchantment.Enchantment> key) {
        if (stack.isEmpty()) return 0;
        var enchantments = stack.getItem() == Items.ENCHANTED_BOOK
            ? stack.getOrDefault(DataComponentTypes.STORED_ENCHANTMENTS, net.minecraft.component.type.ItemEnchantmentsComponent.DEFAULT)
            : stack.getEnchantments();
        for (var entry : enchantments.getEnchantmentEntries()) if (entry.getKey().matchesKey(key)) return entry.getIntValue();
        return 0;
    }

    // ---- hotbar ------------------------------------------------------------------------------
    public static int selected() { return mc.player.getInventory().getSelectedSlot(); }
    /**
     * Holds a hotbar slot. A ported module only gets it when no stronger module owns the hotbar (see {@link Hotbar});
     * returns whether the slot is held now.
     */
    public static boolean select(int slot) {
        if (slot < 0 || slot > 8) return false;
        int now = selected();
        if (!Hotbar.claim(slot, now)) return false;
        if (slot != now) mc.player.getInventory().setSelectedSlot(slot);
        return true;
    }
    /** Sends the selected hotbar slot to the server immediately (syncSelectedSlot). */
    public static void sync() {
        try { ((dev.koth.mixin.InteractionManagerAccessor)mc.interactionManager).kothPort$syncSelectedSlot(); } catch (Throwable ignored) {}
    }
    /** NetworkUtil.a: sends a packet straight to the server. */
    public static void send(net.minecraft.network.packet.Packet<?> packet) { mc.player.networkHandler.sendPacket(packet); }
    public static Item mainItem() { return mc.player.getMainHandStack().getItem(); }
    public static boolean holding(Item item) { return mc.player.getMainHandStack().getItem() == item; }
    public static boolean offhand(Item item) { return mc.player.getOffHandStack().getItem() == item; }

    /** First hotbar slot holding the item, or null. */
    public static Integer find(Item item) {
        for (int slot = 0; slot <= 8; slot++) if (mc.player.getInventory().getStack(slot).getItem() == item) return slot;
        return null;
    }
    public static Integer find(Block block) { return find(block.asItem()); }
    /** First hotbar slot that is neither the item nor empty. */
    public static Integer findOther(Item item) {
        for (int slot = 0; slot <= 8; slot++) {
            Item current = mc.player.getInventory().getStack(slot).getItem();
            if (current != item && current != Items.AIR) return slot;
        }
        return null;
    }
    public static Integer findMace() {
        for (int slot = 0; slot <= 8; slot++) if (mace(mc.player.getInventory().getStack(slot))) return slot;
        return null;
    }
    /** Every inventory slot (0..35, or 9..35 without the hotbar) holding the item. */
    public static List<Integer> all(Item item, boolean hotbar) {
        var slots = new ArrayList<Integer>();
        for (int slot = hotbar ? 0 : 9; slot <= 35; slot++) if (mc.player.getInventory().getStack(slot).getItem() == item) slots.add(slot);
        return slots;
    }
    /** Selects the item's hotbar slot (InventoryUtil.h). */
    public static boolean swap(Item item) {
        Integer slot = find(item);
        return slot != null && select(slot);
    }
    public static boolean swap(Block block) { return swap(block.asItem()); }
    /** Selects slot, runs action and optionally switches back (InventoryUtil.b_void__). */
    public static void withSlot(int slot, Runnable action, boolean back) {
        int previous = selected();
        if (!select(slot)) return;
        action.run();
        if (back) select(previous);
    }
    public static boolean withItem(Item item, Runnable action, boolean back) {
        Integer slot = find(item);
        if (slot == null) return false;
        withSlot(slot, action, back);
        return true;
    }
    public static boolean withItem(Block block, Runnable action, boolean back) { return withItem(block.asItem(), action, back); }

    // ---- container clicks --------------------------------------------------------------------
    /** InventoryUtil.e: clicks a slot of the open handler. Returns whether the inventory screen is open. */
    public static boolean click(int slot, int button, SlotActionType type) {
        if (mc.currentScreen instanceof InventoryScreen screen) {
            mc.interactionManager.clickSlot(screen.getScreenHandler().syncId, slot, button, type, mc.player);
            return true;
        }
        mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, slot, button, type, mc.player);
        return false;
    }
    /** InventoryUtil.f: swaps a container slot with a hotbar button. */
    public static boolean swapSlot(int slot, int hotbarButton) { return click(slot, hotbarButton, SlotActionType.SWAP); }

    // ---- interactions (InventoryUtil2) -------------------------------------------------------
    public static boolean interactBlock(BlockHitResult hit) { return interactBlock(hit, Hand.MAIN_HAND); }
    public static boolean interactBlock(BlockHitResult hit, Hand hand) {
        if (Hotbar.blocked() || Rotations.held()) return false;
        ActionResult result = mc.interactionManager.interactBlock(mc.player, hand, hit);
        if (!mc.player.isSpectator()) Rotations.acted();
        if (result.isAccepted()) { mc.player.swingHand(hand); return true; }
        return false;
    }
    public static void attack(Entity target) {
        if (Hotbar.blocked() || Rotations.held() || dev.koth.combatengine.client.modules.impl.utility.PearlCatch.threwThisTick()) return;
        // With Displace on, a hit on the crosshair entity goes through it like a real click (it may delay and redirect it).
        if (dev.koth.module.mace.EngineModule.engineTakesHit(target)) { Rotations.acted(); return; }
        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
        Rotations.acted();
    }
    public static boolean use(Hand hand) {
        if (Hotbar.blocked() || Rotations.held()) return false;
        ActionResult result = mc.interactionManager.interactItem(mc.player, hand);
        if (!mc.player.isSpectator()) Rotations.acted();
        if (result.isAccepted()) { mc.player.swingHand(Hand.MAIN_HAND); return true; }
        return false;
    }
    public static float reach(boolean creative) { return creative ? 5.0F : 4.5F; }
    public static float reach() { return reach(mc.player.isCreative()); }
    public static boolean blocking() {
        return mc.player.isUsingItem() && (mc.player.getMainHandStack().getItem() == Items.SHIELD
            || mc.player.getOffHandStack().getItem() == Items.SHIELD && !usingConsumable());
    }
    /** InventoryUtil2.e: main hand holds something you use (food, potion, pearl...). */
    public static boolean usingConsumable() {
        var stack = mc.player.getMainHandStack();
        Item item = stack.getItem();
        return stack.get(DataComponentTypes.FOOD) != null || item instanceof PotionItem || item == Items.SNOWBALL
            || item == Items.EGG || item == Items.ENDER_PEARL || item == Items.EXPERIENCE_BOTTLE
            || item == Items.SPLASH_POTION || item == Items.LINGERING_POTION;
    }
}
