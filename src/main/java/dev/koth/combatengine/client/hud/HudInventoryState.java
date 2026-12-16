package dev.koth.combatengine.client.hud;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;

public final class HudInventoryState {
   private static final EquipmentSlot[] ARMOR_ORDER = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private final ItemStack[] hotbar = new ItemStack[9];
   private final ItemStack[] armor = new ItemStack[4];
   private ItemStack offhand = ItemStack.EMPTY;
   private int selectedSlot;
   private float attackCooldown = 1.0F;
   private PlayerEntity player;

   public HudInventoryState() {
      this.reset();
   }

   public void update(PlayerEntity player) {
      this.player = player;
      if (player == null) {
         this.reset();
      } else {
         for (int slot = 0; slot < 9; slot++) {
            this.hotbar[slot] = player.getInventory().getStack(slot);
         }

         this.selectedSlot = Math.max(0, Math.min(8, player.getInventory().getSelectedSlot()));

         for (int slot = 0; slot < 4; slot++) {
            this.armor[slot] = player.getEquippedStack(ARMOR_ORDER[slot]);
         }

         this.offhand = player.getOffHandStack();
      }
   }

   public void reset() {
      for (int slot = 0; slot < 9; slot++) {
         this.hotbar[slot] = ItemStack.EMPTY;
      }

      for (int slot = 0; slot < 4; slot++) {
         this.armor[slot] = ItemStack.EMPTY;
      }

      this.offhand = ItemStack.EMPTY;
      this.selectedSlot = 0;
      this.attackCooldown = 1.0F;
      this.player = null;
   }

   public ItemStack hotbar(int slot) {
      return this.hotbar[slot];
   }

   public ItemStack armor(int slot) {
      return this.armor[slot];
   }

   public ItemStack offhand() {
      return this.offhand;
   }

   public int selectedSlot() {
      return this.selectedSlot;
   }

   public PlayerEntity player() {
      return this.player;
   }

   public float attackCooldown() {
      return this.attackCooldown;
   }

   public void setAttackCooldown(float value) {
      this.attackCooldown = value;
   }
}
