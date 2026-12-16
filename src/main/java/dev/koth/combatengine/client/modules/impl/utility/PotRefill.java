package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.mixin.accessor.HandledScreenAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

public class PotRefill extends Module {
   private static final CharSequence HOVER = CatalogText.literal("Hover");
   private static final CharSequence SHIFT_LEFT_CLICK = CatalogText.literal("ShiftLMB");
   private static final CharSequence AUTO = CatalogText.literal("Auto");
   private static ChoiceSetting mode;
   private static BooleanSetting refillBuffPotions;
   private static FloatRangeSetting delay;
   private CooldownTimer refillTimer;

   public PotRefill() {
      super(new ModuleInfo(CatalogText.literal("Pot Refill"), CatalogText.literal("Automatically refills potions"), ModuleCategory.UTILITY));
   }

   public static void appendBootstrapSettings(PotRefill Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, refillBuffPotions);
      CatalogSettings.append(Module, delay);
   }

   public static CharSequence bootstrapModeOption3() {
      return HOVER;
   }

   public static CharSequence bootstrapModeOption() {
      return SHIFT_LEFT_CLICK;
   }

   public static CharSequence bootstrapModeOption2() {
      return AUTO;
   }

   public static void assignBootstrapSettings(
      PotRefill Module, ChoiceSetting preparedMode, BooleanSetting preparedRefillBuffPotions, FloatRangeSetting preparedDelay
   ) {
      mode = preparedMode;
      refillBuffPotions = preparedRefillBuffPotions;
      delay = preparedDelay;
   }

   @Override
   public void postInitialize() {
      this.refillTimer = new CooldownTimer();
      refillBuffPotions.tooltip("Appearance");
      delay.tooltip("Timing");
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (!this.isOutsideWorld()) {
         if (MinecraftClient.getInstance().currentScreen instanceof InventoryScreen inventory) {
            if (mode.isSelected(HOVER)) {
               this.refillHovered(inventory);
            } else if (mode.isSelected(SHIFT_LEFT_CLICK)) {
               this.refillShiftClicked(inventory);
            } else if (mode.isSelected(AUTO)) {
               this.refillAutomatically(inventory);
            }
         }
      }
   }

   private void refillHovered(InventoryScreen inventory) {
      Slot slot = ((HandledScreenAccessor)inventory).getFocusedSlot();
      if (slot != null) {
         ItemStack stack = slot.getStack();
         if (this.shouldRefill(stack)) {
            if (!this.isHotbarIndex(slot.getIndex())) {
               int destination = this.findEmptyHotbarSlot();
               if (destination != -1) {
                  if (this.refillTimer.hasElapsedMillis((double)delay.sampleGaussian())) {
                     this.refillTimer.reset();
                     swapIntoHotbar(((PlayerScreenHandler)inventory.getScreenHandler()).syncId, slot.getIndex(), destination, client.player);
                  }
               }
            }
         }
      }
   }

   private void refillShiftClicked(InventoryScreen inventory) {
      Slot slot = ((HandledScreenAccessor)inventory).getFocusedSlot();
      if (slot != null) {
         if (InputKey.LEFT_SHIFT.isPressed()) {
            if (InputKey.MOUSE_LEFT.isPressed()) {
               ItemStack stack = slot.getStack();
               if (this.shouldRefill(stack)) {
                  if (!this.isHotbarIndex(slot.getIndex())) {
                     int destination = this.findEmptyHotbarSlot();
                     if (destination != -1) {
                        if (this.refillTimer.hasElapsedMillis((double)delay.sampleGaussian())) {
                           this.refillTimer.reset();
                           swapIntoHotbar(((PlayerScreenHandler)inventory.getScreenHandler()).syncId, slot.getIndex(), destination, client.player);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private void refillAutomatically(InventoryScreen inventory) {
      if (this.refillTimer.hasElapsedMillis((double)delay.sampleGaussian())) {
         this.refillTimer.reset();

         for (int slot = 9; slot < 45; slot++) {
            ItemStack stack = ((PlayerScreenHandler)inventory.getScreenHandler()).getSlot(slot).getStack();
            if (this.shouldRefill(stack)) {
               int destination = this.findEmptyHotbarSlot();
               if (destination != -1) {
                  swapIntoHotbar(((PlayerScreenHandler)inventory.getScreenHandler()).syncId, slot, destination, client.player);
                  break;
               }
            }
         }
      }
   }

   private boolean isSplashPotion(ItemStack stack) {
      return stack.getItem() == Items.SPLASH_POTION;
   }

   private boolean shouldRefill(ItemStack stack) {
      if (this.isSplashPotion(stack) && client.player != null) {
         PotionContentsComponent contents = (PotionContentsComponent)stack.get(DataComponentTypes.POTION_CONTENTS);
         if (contents == null) {
            return false;
         } else {
            for (StatusEffectInstance instance : contents.getEffects()) {
               RegistryEntry<StatusEffect> entry = instance.getEffectType();
               StatusEffect effect = (StatusEffect)entry.value();
               if (this.isInstant(effect) && effect.isBeneficial()) {
                  return true;
               }

               if (refillBuffPotions.getValue()
                  && effect.isBeneficial()
                  && !this.isInstant(effect)
                  && !client.player.hasStatusEffect(entry)
                  && !this.hotbarHasEffect(entry)) {
                  return true;
               }
            }

            return false;
         }
      } else {
         return false;
      }
   }

   private boolean hotbarHasEffect(RegistryEntry<StatusEffect> effect) {
      for (int slot = 0; slot < 9; slot++) {
         if (this.containsBuffEffect(client.player.getInventory().getStack(slot), effect)) {
            return true;
         }
      }

      return false;
   }

   private boolean containsBuffEffect(ItemStack stack, RegistryEntry<StatusEffect> wanted) {
      if (!this.isSplashPotion(stack)) {
         return false;
      } else {
         PotionContentsComponent contents = (PotionContentsComponent)stack.get(DataComponentTypes.POTION_CONTENTS);
         if (contents == null) {
            return false;
         } else {
            for (StatusEffectInstance instance : contents.getEffects()) {
               RegistryEntry<StatusEffect> entry = instance.getEffectType();
               StatusEffect effect = (StatusEffect)entry.value();
               if (effect.isBeneficial() && !this.isInstant(effect) && entry.equals(wanted)) {
                  return true;
               }
            }

            return false;
         }
      }
   }

   private boolean isHotbarIndex(int slot) {
      return slot >= 0 && slot <= 8;
   }

   private int findEmptyHotbarSlot() {
      for (int slot = 0; slot < 9; slot++) {
         if (client.player.getInventory().getStack(slot).isEmpty()) {
            return slot;
         }
      }

      return -1;
   }

   private boolean isInstant(StatusEffect effect) {
      return effect.isInstant();
   }

   private static void swapIntoHotbar(int syncId, int source, int destination, PlayerEntity player) {
      if (player != null) {
         if (client.interactionManager != null) {
            client.interactionManager.clickSlot(syncId, source, destination, SlotActionType.SWAP, player);
         }
      }
   }
}
