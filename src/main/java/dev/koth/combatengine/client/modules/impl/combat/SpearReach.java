package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.interaction.HandSwingEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.utils.CooldownTimer;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.items.ItemProperties;
import dev.koth.combatengine.client.utils.targeting.EntityRaycasts;
import dev.koth.combatengine.client.utils.targeting.WeaponAttributes;
import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.hit.EntityHitResult;

public class SpearReach extends Module {
   private static BooleanSetting paperMCSupport;
   private static ItemListSetting itemWhitelist;
   private static HotbarSlotsSetting hotbarWhitelist;
   private static final int SWAP_DURATION_TICKS = 1;
   private CooldownTimer swapTimer;
   private boolean awaitingRestore;
   private static String[] sharedControlState;

   public SpearReach() {
      super(new ModuleInfo(CatalogText.literal("Spear Reach"), CatalogText.literal("Swaps to spears for increased reach"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.swapTimer = new CooldownTimer();
      this.awaitingRestore = false;
      itemWhitelist.tooltip("Conditions");
      hotbarWhitelist.tooltip("Conditions");
   }

   private int findSpearSlot() {
      try {
         Class.forName(MinecraftClient.class.getName(), true, MinecraftClient.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      return client.player == null ? -1 : InventoryItems.findStackInHotbar(SpearReach::isSelectableSpear);
   }

   private static boolean isSelectableSpear(ItemStack stack) {
      String[] controlState = readSharedControlState();
      if (controlState == null && stack.isEmpty()) {
         return false;
      } else {
         try {
            Class.forName(Item.class.getName(), true, Item.class.getClassLoader());
         } catch (ClassNotFoundException var5) {
            throw new IllegalStateException("Resolved class initialization failed", var5);
         }

         if (!InventoryItems.isSpear(stack.getItem())) {
            return false;
         } else {
            try {
               Class.forName(ItemStack.class.getName(), true, ItemStack.class.getClassLoader());
            } catch (ClassNotFoundException var4) {
               throw new IllegalStateException("Resolved class initialization failed", var4);
            }

            try {
               Class.forName(RegistryKey.class.getName(), true, RegistryKey.class.getClassLoader());
            } catch (ClassNotFoundException var3) {
               throw new IllegalStateException("Resolved class initialization failed", var3);
            }

            boolean hasLunge = ItemProperties.hasEnchantment(stack, Enchantments.LUNGE);
            return controlState != null ? hasLunge : !hasLunge;
         }
      }
   }

   private boolean isHoldingSelectableSpear() {
      String[] controlState = readSharedControlState();
      if (controlState == null && client.player == null) {
         return false;
      } else {
         ItemStack stack = client.player.getMainHandStack();
         if (controlState == null && stack.isEmpty()) {
            return false;
         } else if (!InventoryItems.isSpear(stack.getItem())) {
            return false;
         } else {
            boolean hasLunge = ItemProperties.hasEnchantment(stack, Enchantments.LUNGE);
            return controlState != null ? hasLunge : !hasLunge;
         }
      }
   }

   @Subscribe
   public final void onAttackAttempt(AttackAttemptEvent event) {
      String[] controlState = readSharedControlState();
      if (controlState != null || this.findExtendedReachTarget() != null) {
         int spearSlot = this.findSpearSlot();
         if (controlState == null) {
            if (spearSlot == -1) {
               return;
            }

            int selectedSlot = client.player.getInventory().getSelectedSlot();
            if (selectedSlot == spearSlot) {
               return;
            }

            if (!DeferredActionQueue.select(this, spearSlot, 1, true, () -> this.awaitingRestore = false)) {
               return;
            }
         } else if (spearSlot == 0) {
            return;
         }

         this.swapTimer.reset();
         this.awaitingRestore = true;
         event.cancel();
         WeaponAttributes.performPiercingAttack();
      }
   }

   @Subscribe
   public void onHandSwing(HandSwingEvent event) {
      if (paperMCSupport.getValue() && event.getPlayer() == client.player) {
         WeaponAttributes.recordSwingTick(client.player);
      }
   }

   @Subscribe
   public void onClientTick(ClientTickEvent event) {
      String[] controlState = readSharedControlState();
      if (controlState == null) {
         if (this.isOutsideWorld()) {
            return;
         }

         if (!this.awaitingRestore) {
            return;
         }

         if (!this.swapTimer.hasElapsedTicks(1)) {
            return;
         }

         DeferredActionQueue.finish(this);
      }

      this.awaitingRestore = false;
   }

   public ItemStack getReachStack() {
      String[] controlState = readSharedControlState();
      boolean gate = this.isEnabled();
      if (controlState == null) {
         if (!gate) {
            return ItemStack.EMPTY;
         }

         gate = paperMCSupport.getValue();
         if (!gate) {
            return ItemStack.EMPTY;
         }

         gate = this.isOutsideWorld();
      }

      if (gate) {
         return ItemStack.EMPTY;
      } else {
         int slot = this.findSpearSlot();
         return slot == -1 ? ItemStack.EMPTY : client.player.getInventory().getStack(slot);
      }
   }

   @Override
   public void onDisable() {
      DeferredActionQueue.finish(this);
      this.awaitingRestore = false;
   }

   public EntityHitResult findExtendedReachTarget() {
      String[] controlState = readSharedControlState();
      if (controlState == null && !this.isEnabled()) {
         return null;
      } else if (this.isOutsideWorld()) {
         return null;
      } else if (MinecraftClient.getInstance().currentScreen != null) {
         return null;
      } else {
         boolean gate = client.isPaused();
         int slot;
         if (controlState == null) {
            if (gate) {
               return null;
            }

            if (this.isHoldingSelectableSpear()) {
               return null;
            }

            if (!itemWhitelist.acceptsHeldItem()) {
               return null;
            }

            if (!hotbarWhitelist.permitsCurrentSlot()) {
               return null;
            }

            if (EntityRaycasts.hasNormalReachTarget(client.player)) {
               return null;
            }

            slot = this.findSpearSlot();
         } else {
            slot = gate ? 1 : 0;
         }

         if (slot == -1) {
            return null;
         } else {
            ItemStack spear = client.player.getInventory().getStack(slot);
            EntityHitResult hit = EntityRaycasts.raycastWithStackRange(client.player, spear);
            if (hit == null) {
               return null;
            } else {
               boolean paperSupport = paperMCSupport.getValue();
               if (controlState != null) {
                  if (paperSupport) {
                     return null;
                  }
               } else if (paperSupport && WeaponAttributes.remainingCooldownSeconds(client.player, spear, 1.0F) > 0.0) {
                  return null;
               }

               return hit;
            }
         }
      }
   }

   public static boolean hasPendingSwap() {
      try {
         Class.forName(Class.class.getName(), true, Class.class.getClassLoader());
      } catch (ClassNotFoundException var1) {
         throw new IllegalStateException("Resolved class initialization failed", var1);
      }

      return DeferredActionQueue.contains(SpearReach.class);
   }

   public static String[] readSharedControlState() {
      return sharedControlState;
   }

   public static void writeSharedControlState(String[] value) {
      sharedControlState = value;
   }

   public static void appendBootstrapSettings(SpearReach Module) {
      CatalogSettings.append(Module, paperMCSupport);
      CatalogSettings.append(Module, itemWhitelist);
      CatalogSettings.append(Module, hotbarWhitelist);
   }

   public static void assignBootstrapSettings(
      SpearReach Module, BooleanSetting preparedPaperMCSupport, HotbarSlotsSetting preparedHotbarWhitelist, ItemListSetting preparedItemWhitelist
   ) {
      paperMCSupport = preparedPaperMCSupport;
      hotbarWhitelist = preparedHotbarWhitelist;
      itemWhitelist = preparedItemWhitelist;
   }

   static {
      writeSharedControlState(null);
   }
}
