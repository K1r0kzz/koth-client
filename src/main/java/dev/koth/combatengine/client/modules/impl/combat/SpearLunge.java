package dev.koth.combatengine.client.modules.impl.combat;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.interaction.HandSwingEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ChoiceSetting;
import dev.koth.combatengine.client.settings.HotbarSlotsSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.targeting.WeaponAttributes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;

public class SpearLunge extends Module {
   private static final CharSequence VANILLA = CatalogText.literal("Vanilla");
   private static final CharSequence ATTACK = CatalogText.literal("Attack");
   private static final CharSequence KEYPRESS = CatalogText.literal("Keypress");
   private static final CharSequence SLOT = CatalogText.literal("Slot");
   private static final CharSequence ITEM = CatalogText.literal("Item");
   private static final CharSequence PAPER = CatalogText.literal("Paper");
   private static ChoiceSetting mode;
   private static BooleanSetting silent;
   private static ChoiceSetting cooldown;
   private static IntSetting cooldownPercent;
   private static ItemListSetting itemWhitelist;
   private static HotbarSlotsSetting hotbarWhitelist;
   private static KeybindSetting activateKey;
   private static ChoiceSetting returnTo;
   private static HotbarSlotsSetting returnSlots;
   private static ItemListSetting returnItems;
   private boolean activationKeyWasPressed;
   private static String cooldownTooltip;
   private static String cooldownPercentTooltip;
   private static String itemWhitelistTooltip;
   private static String hotbarWhitelistTooltip;
   private static String returnToTooltip;
   private static String returnFiltersTooltip;

   public SpearLunge() {
      super(new ModuleInfo(CatalogText.literal("Spear Lunge"), CatalogText.literal("Uses the spear's lunge ability to move quickly"), ModuleCategory.COMBAT));
   }

   @Override
   public void postInitialize() {
      this.activationKeyWasPressed = false;
      cooldownPercent.setVisibilityPredicate(ignored -> cooldown.isSelected(VANILLA));
      itemWhitelist.setVisibilityPredicate(ignored -> mode.isSelected(ATTACK));
      hotbarWhitelist.setVisibilityPredicate(ignored -> mode.isSelected(ATTACK));
      activateKey.setVisibilityPredicate(ignored -> mode.isSelected(KEYPRESS));
      returnSlots.setVisibilityPredicate(ignored -> returnTo.isSelected(SLOT));
      returnItems.setVisibilityPredicate(ignored -> returnTo.isSelected(ITEM));
      if (cooldownTooltip == null) {
         cooldownTooltip = "Timing";
      }

      cooldown.tooltip(cooldownTooltip);
      if (cooldownPercentTooltip == null) {
         cooldownPercentTooltip = "Timing";
      }

      cooldownPercent.tooltip(cooldownPercentTooltip);
      if (itemWhitelistTooltip == null) {
         itemWhitelistTooltip = "Conditions";
      }

      itemWhitelist.tooltip(itemWhitelistTooltip);
      if (hotbarWhitelistTooltip == null) {
         hotbarWhitelistTooltip = "Conditions";
      }

      hotbarWhitelist.tooltip(hotbarWhitelistTooltip);
      if (returnToTooltip == null) {
         returnToTooltip = "Return";
      }

      returnTo.tooltip(returnToTooltip);
      if (returnFiltersTooltip == null) {
         returnFiltersTooltip = "Return";
      }

      returnSlots.tooltip(returnFiltersTooltip);
      returnItems.tooltip(returnFiltersTooltip);
   }

   private int findLungeSpearSlot() {
      return InventoryItems.findItemWithEnchantmentInHotbar(stack -> InventoryItems.isSpear(stack.getItem()), Enchantments.LUNGE, false);
   }

   private boolean holdsLungeSpear() {
      if (client.player == null) {
         return false;
      } else {
         ItemStack stack = client.player.getMainHandStack();
         return !stack.isEmpty() && InventoryItems.isSpear(stack.getItem()) && InventoryItems.hasEnchantment(stack, Enchantments.LUNGE);
      }
   }

   @Subscribe
   public final void onAttackAttempt(AttackAttemptEvent event) {
      if (mode.isSelected(ATTACK)) {
         if (!this.isOutsideWorld() && this.isEnabled()) {
            if (MinecraftRenderState.getScreen() == null && !client.isPaused()) {
               if (!this.holdsLungeSpear()) {
                  if (itemWhitelist.acceptsHeldItem() && hotbarWhitelist.permitsCurrentSlot()) {
                     if (this.tryActivate()) {
                        event.cancel();
                        WeaponAttributes.performPiercingAttack();
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   public void onHandleInput(HandleInputEvent.Pre event) {
      if (mode.isSelected(KEYPRESS)) {
         if (!this.isOutsideWorld() && this.isEnabled()) {
            if (MinecraftRenderState.getScreen() == null && !client.isPaused()) {
               boolean pressed = activateKey.getKey().isPressed();
               if (pressed && !this.activationKeyWasPressed) {
                  if (this.holdsLungeSpear()) {
                     this.activationKeyWasPressed = true;
                     return;
                  }

                  if (this.tryActivate()) {
                     WeaponAttributes.performPiercingAttack();
                  }
               }

               this.activationKeyWasPressed = pressed;
            }
         }
      }
   }

   private boolean tryActivate() {
      if (DeferredActionQueue.hasPendingActions()) {
         return false;
      } else {
         int spearSlot = this.findLungeSpearSlot();
         if (spearSlot == -1) {
            return false;
         } else {
            if (cooldown.isSelected(VANILLA)) {
               if (client.player.getAttackCooldownProgress(0.0F) < cooldownPercent.getValue() / 100.0F) {
                  return false;
               }
            } else if (cooldown.isSelected(PAPER)) {
               ItemStack spear = client.player.getInventory().getStack(spearSlot);
               if (WeaponAttributes.remainingCooldownSeconds(client.player, spear, 0.0F) > 0.0) {
                  return false;
               }
            }

            return client.player.getInventory().getSelectedSlot() == spearSlot
               ? false
               : DeferredActionQueue.select(this, spearSlot, silent.getValue() ? 0 : 1, true, this::applyReturnSlot);
         }
      }
   }

   @Subscribe
   public void onHandSwing(HandSwingEvent event) {
      if (event.getPlayer() == client.player) {
         WeaponAttributes.recordSwingTick(client.player);
      }
   }

   private void applyReturnSlot() {
      int slot;
      if (returnTo.isSelected(SLOT)) {
         slot = returnSlots.chooseSelectedSlot();
      } else if (returnTo.isSelected(ITEM)) {
         slot = InventoryItems.findStackInHotbar(stack -> returnItems.isEntrySelected(stack.getItem()));
      } else {
         slot = -1;
      }

      if (slot != -1) {
         InventoryItems.selectHotbarSlot(slot);
      }
   }

   public ItemStack getPaperCooldownSpear() {
      if (this.isEnabled() && cooldown.isSelected(PAPER) && !this.isOutsideWorld()) {
         int slot = this.findLungeSpearSlot();
         return slot == -1 ? ItemStack.EMPTY : client.player.getInventory().getStack(slot);
      } else {
         return ItemStack.EMPTY;
      }
   }

   @Override
   public void onDisable() {
      DeferredActionQueue.finish(this);
      this.activationKeyWasPressed = false;
   }

   public static void appendBootstrapSettings(SpearLunge Module) {
      CatalogSettings.append(Module, mode);
      CatalogSettings.append(Module, silent);
      CatalogSettings.append(Module, cooldown);
      CatalogSettings.append(Module, cooldownPercent);
      CatalogSettings.append(Module, itemWhitelist);
      CatalogSettings.append(Module, hotbarWhitelist);
      CatalogSettings.append(Module, activateKey);
      CatalogSettings.append(Module, returnTo);
      CatalogSettings.append(Module, returnSlots);
      CatalogSettings.append(Module, returnItems);
   }

   public static void assignBootstrapSettings(
      SpearLunge Module,
      ChoiceSetting preparedCooldown,
      KeybindSetting preparedActivateKey,
      ChoiceSetting preparedMode,
      ItemListSetting preparedReturnItems,
      IntSetting preparedCooldownPercent,
      HotbarSlotsSetting preparedHotbarWhitelist,
      ItemListSetting preparedItemWhitelist,
      BooleanSetting preparedSilent,
      HotbarSlotsSetting preparedReturnSlots,
      ChoiceSetting preparedReturnTo
   ) {
      cooldown = preparedCooldown;
      activateKey = preparedActivateKey;
      mode = preparedMode;
      returnItems = preparedReturnItems;
      cooldownPercent = preparedCooldownPercent;
      hotbarWhitelist = preparedHotbarWhitelist;
      itemWhitelist = preparedItemWhitelist;
      silent = preparedSilent;
      returnSlots = preparedReturnSlots;
      returnTo = preparedReturnTo;
   }
}
