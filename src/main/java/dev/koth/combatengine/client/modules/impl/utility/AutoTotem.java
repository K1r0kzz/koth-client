package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.config.NameRegistry;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.lifecycle.WorldTickContextEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.WeakRefSet;
import dev.koth.combatengine.client.utils.inventory.InventoryActionScheduler;
import dev.koth.combatengine.client.utils.inventory.TemporaryItemUse;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public class AutoTotem extends Module {
   private static final CharSequence HEALTH_GROUP = CatalogText.literal("Health Swap");
   private static final CharSequence restoreItemOption = CatalogText.literal("Previous");
   private static final CharSequence restoreItemOption2 = CatalogText.literal("Shield");
   private static final int OFFHAND_SLOT = 40;
   private static final Item TOTEM = Items.TOTEM_OF_UNDYING;
   private static BooleanSetting refillHotbar;
   private static IntSetting slotToRefillTotem;
   private static BooleanSetting healthSwap;
   private static IntSetting equipBelow;
   private static IntSetting restoreAbove;
   private static ChoiceSetting restoreItem;
   private InventoryActionScheduler inventoryActions;
   private TemporaryItemUse temporaryItemUse;
   private Item replacedOffhandItem;
   private Item cachedDesiredItem;
   private long desiredItemTick;

   public AutoTotem() {
      super(new ModuleInfo(CatalogText.literal("Auto Totem"), CatalogText.literal("Automatically equips a totem in your offhand"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      this.inventoryActions = new InventoryActionScheduler(
            CatalogText.literal("Mode"), this::getTransferItem, this::getDestinationSlot, this::canRunInventoryAction, () -> true, true
         )
         .withSlotPredicate(this::isSourceSlotAllowed)
         .onTransfer(this::onInventoryTransfer);
      this.temporaryItemUse = new TemporaryItemUse(this, this::isSwapStillNeeded, this::onHandSwap);
      this.desiredItemTick = -1L;
      slotToRefillTotem.setVisibilityPredicate(ignored -> refillHotbar.getValue());
      equipBelow.setVisibilityPredicate(ignored -> healthSwap.getValue());
      restoreAbove.setVisibilityPredicate(ignored -> healthSwap.getValue());
      restoreItem.setVisibilityPredicate(ignored -> healthSwap.getValue());
      healthSwap.description(CatalogText.literal("Hold a totem only while your health is low and put your offhand item back once you heal"));
      equipBelow.description(CatalogText.literal("Swap a totem into your offhand at or below this health. Absorption is not counted"));
      restoreAbove.description(
         CatalogText.literal("Put the restore item back once your health is above this. Between the two values the offhand is left alone")
      );
      restoreItem.description(CatalogText.literal("Previous puts back whatever the totem replaced, Shield always puts a shield back"));
      if (!this.settings.contains(this.inventoryActions.getSettings().get(0))) {
         this.settings.addAll(0, this.inventoryActions.getSettings());
      }

      refillHotbar.tooltip("Appearance");
      slotToRefillTotem.tooltip("Appearance");
      healthSwap.tooltip(HEALTH_GROUP).restrict();
      equipBelow.tooltip(HEALTH_GROUP);
      restoreAbove.tooltip(HEALTH_GROUP);
      restoreItem.tooltip(HEALTH_GROUP);
   }

   @Override
   public void onEnable() {
      this.resetState();
      this.inventoryActions.reset();
      EventBus.register(this.inventoryActions);
      EventBus.register(this.temporaryItemUse);
      super.onEnable();
   }

   @Override
   public void onDisable() {
      EventBus.unregister(this.inventoryActions);
      EventBus.unregister(this.temporaryItemUse);
      this.inventoryActions.reset();
      this.temporaryItemUse.cancelAndRestore();
      this.resetState();
      super.onDisable();
   }

   public boolean shouldAllowTotemRemoval() {
      return this.temporaryItemUse.isSwapKeyActive();
   }

   @Subscribe
   private void onWorldContext(WorldTickContextEvent event) {
      this.resetState();
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (!this.isOutsideWorld() && client.interactionManager != null) {
         if (client.player.isDead()) {
            this.resetState();
         } else if (healthSwap.getValue() && !this.temporaryItemUse.isBusy()) {
            if (!WeakRefSet.hasOwners() && !this.inventoryActions.isActive()) {
               Item desired = this.getDesiredOffhandItem();
               if (desired != null) {
                  int slot = this.findSwapSlot(desired);
                  if (slot != -1) {
                     this.temporaryItemUse.beginSwap(slot, desired);
                  }
               }
            }
         }
      }
   }

   private boolean canRunInventoryAction() {
      return !this.temporaryItemUse.isBusy() && !WeakRefSet.hasOwners();
   }

   private int getDestinationSlot() {
      if (this.temporaryItemUse.isBusy()) {
         return -1;
      } else {
         Item desired = this.getDesiredOffhandItem();
         if (desired != null) {
            return this.shouldUseInventory(desired) ? 40 : -1;
         } else if (!refillHotbar.getValue()) {
            return -1;
         } else {
            int slot = slotToRefillTotem.getValue() - 1;
            return client.player.getInventory().getStack(slot).isOf(TOTEM) ? -1 : slot;
         }
      }
   }

   private boolean shouldUseInventory(Item item) {
      return this.inventoryActions.isActive() || this.findSwapSlot(item) == -1;
   }

   private Item getTransferItem() {
      if (this.isOutsideWorld()) {
         return TOTEM;
      } else {
         Item desired = this.getDesiredOffhandItem();
         return desired != null ? desired : TOTEM;
      }
   }

   private boolean isSourceSlotAllowed(int slot) {
      return healthSwap.getValue() && this.getTransferItem() == TOTEM ? slot != this.selectedSlot() : true;
   }

   private Item getDesiredOffhandItem() {
      if (this.desiredItemTick == client.player.age) {
         return this.cachedDesiredItem;
      } else {
         this.desiredItemTick = client.player.age;
         this.cachedDesiredItem = this.chooseOffhandItem();
         return this.cachedDesiredItem;
      }
   }

   private void onHandSwap(Item item) {
      this.desiredItemTick = -1L;
      this.announceTransfer(item);
   }

   private void onInventoryTransfer(int slot, Item item) {
      if (slot == 40 && healthSwap.getValue()) {
         this.announceTransfer(item);
      }
   }

   private void announceTransfer(Item item) {
      if (item == TOTEM) {
         NameRegistry.postNotification(this, CatalogText.literal("Swapped a totem into your offhand"));
      } else {
         String name = new ItemStack(item).getName().getString();
         NameRegistry.postNotification(this, new StringBuilder("Put your ").append(name).append(" back"));
      }
   }

   private Item chooseOffhandItem() {
      ItemStack offhand = client.player.getOffHandStack();
      if (!healthSwap.getValue()) {
         return offhand.isOf(TOTEM) ? null : TOTEM;
      } else if (this.shouldEquipForHealth()) {
         return this.chooseEmergencyTotem(offhand);
      } else {
         if (this.shouldRestoreForHealth() && this.replacedOffhandItem != null && offhand.isOf(this.replacedOffhandItem)) {
            this.replacedOffhandItem = null;
         }

         Item restore = this.chooseRestoreItem(offhand);
         if (restore != null) {
            return restore;
         } else {
            return this.shouldFillOffhand(offhand) && this.hasUnselectedTotem() ? TOTEM : null;
         }
      }
   }

   private Item chooseEmergencyTotem(ItemStack offhand) {
      if (!offhand.isOf(TOTEM) && this.hasUnselectedTotem()) {
         if (!offhand.isEmpty()) {
            this.replacedOffhandItem = offhand.getItem();
         }

         return TOTEM;
      } else {
         return null;
      }
   }

   private Item chooseRestoreItem(ItemStack offhand) {
      if (!this.shouldRestoreForHealth()) {
         return null;
      } else if (!offhand.isEmpty() && !offhand.isOf(TOTEM)) {
         return null;
      } else {
         Item item = restoreItem.isSelected(restoreItemOption2) ? Items.SHIELD : this.replacedOffhandItem;
         if (item != null && this.containsItem(item)) {
            return this.isTotemHandThreatPresent() ? null : item;
         } else {
            return null;
         }
      }
   }

   private boolean shouldFillOffhand(ItemStack offhand) {
      return offhand.isOf(TOTEM) ? false : this.shouldEquipForHealth() || offhand.isEmpty() && this.chooseRestoreItem(offhand) == null;
   }

   private boolean isSwapStillNeeded(Item desired) {
      if (healthSwap.getValue() && !WeakRefSet.hasOwners()) {
         ItemStack offhand = client.player.getOffHandStack();
         return desired == TOTEM ? this.shouldFillOffhand(offhand) : this.chooseRestoreItem(offhand) == desired;
      } else {
         return false;
      }
   }

   private int findSwapSlot(Item item) {
      if (healthSwap.getValue() && client.currentScreen == null) {
         if (!this.isUsingMainHand() && !this.isTotemHandProtecting()) {
            if (item != TOTEM && client.player.getMainHandStack().isOf(item)) {
               return this.selectedSlot();
            } else {
               for (int slot = 0; slot < 9; slot++) {
                  if (slot != this.selectedSlot() && client.player.getInventory().getStack(slot).isOf(item)) {
                     return slot;
                  }
               }

               return -1;
            }
         } else {
            return -1;
         }
      } else {
         return -1;
      }
   }

   private boolean shouldEquipForHealth() {
      return client.player.getHealth() <= equipBelow.getValue();
   }

   private boolean shouldRestoreForHealth() {
      return client.player.getHealth() > Math.max(restoreAbove.getValue(), equipBelow.getValue());
   }

   private boolean hasUnselectedTotem() {
      for (int slot = 0; slot < 36; slot++) {
         if (slot != this.selectedSlot() && client.player.getInventory().getStack(slot).isOf(TOTEM)) {
            return true;
         }
      }

      return false;
   }

   private boolean containsItem(Item item) {
      for (int slot = 0; slot < 36; slot++) {
         if (client.player.getInventory().getStack(slot).isOf(item)) {
            return true;
         }
      }

      return false;
   }

   private boolean isUsingMainHand() {
      return client.player.isUsingItem() && client.player.getActiveHand() == Hand.MAIN_HAND;
   }

   private boolean isTotemHandProtecting() {
      TotemHand Module = (TotemHand)KothCombatClient.ModuleManager.findFeature(TotemHand.class);
      return Module != null && Module.isProtectingMainHand();
   }

   private boolean isTotemHandThreatPresent() {
      TotemHand Module = (TotemHand)KothCombatClient.ModuleManager.findFeature(TotemHand.class);
      return Module != null && Module.isExplosionThreatPresent();
   }

   private int selectedSlot() {
      return client.player.getInventory().getSelectedSlot();
   }

   private void resetState() {
      this.temporaryItemUse.reset();
      this.replacedOffhandItem = null;
      this.cachedDesiredItem = null;
      this.desiredItemTick = -1L;
   }

   public static void appendBootstrapSettings(AutoTotem Module) {
      CatalogSettings.append(Module, refillHotbar);
      CatalogSettings.append(Module, slotToRefillTotem);
      CatalogSettings.append(Module, healthSwap);
      CatalogSettings.append(Module, equipBelow);
      CatalogSettings.append(Module, restoreAbove);
      CatalogSettings.append(Module, restoreItem);
   }

   public static CharSequence bootstrapRestoreItemOption() {
      return restoreItemOption;
   }

   public static CharSequence bootstrapRestoreItemOption2() {
      return restoreItemOption2;
   }

   public static void assignBootstrapSettings(
      AutoTotem Module,
      BooleanSetting preparedHealthSwap,
      ChoiceSetting preparedRestoreItem,
      IntSetting preparedSlotToRefillTotem,
      IntSetting preparedRestoreAbove,
      IntSetting preparedEquipBelow,
      BooleanSetting preparedRefillHotbar
   ) {
      healthSwap = preparedHealthSwap;
      restoreItem = preparedRestoreItem;
      slotToRefillTotem = preparedSlotToRefillTotem;
      restoreAbove = preparedRestoreAbove;
      equipBelow = preparedEquipBelow;
      refillHotbar = preparedRefillHotbar;
   }
}
