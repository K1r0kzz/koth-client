package dev.koth.combatengine.client.modules.impl.internals;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.InputPacketEvent;
import dev.koth.combatengine.client.event.interaction.AttackAttemptEvent;
import dev.koth.combatengine.client.event.interaction.BlockBreakingEvent;
import dev.koth.combatengine.client.event.interaction.HandInteractEvent;
import dev.koth.combatengine.client.event.interaction.ItemUseEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.impl.utility.AutoTotem;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.list.RegistryEntryGroup;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.items.ItemGroups;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;

public class Prevent extends Module {
   private static BooleanSetting noAirHits;
   private static ItemListSetting preventWithItemList;
   private static BooleanSetting noMining;
   private static ItemListSetting preventWithItemList2;
   private static BooleanSetting anchorCharge;
   private static BooleanSetting eChestOpen;
   private static BooleanSetting onObsidian;
   public static BooleanSetting untotem;
   public static BooleanSetting inInventory;
   public static BooleanSetting inHotbar;
   private static BooleanSetting noShieldWithBlocks;
   private static String noAirHitsTooltip;
   private static String airItemsTooltip;
   private static String noMiningTooltip;
   private static String miningItemsTooltip;
   private static String anchorTooltip;
   private static String interactionTooltip;
   private static String untotemTooltip;
   private static String totemLocationsTooltip;

   public Prevent() {
      super(new ModuleInfo(CatalogText.literal("Prevent"), CatalogText.literal("Prevents certain actions"), ModuleCategory.INTERNALS));
   }

   @Override
   public void postInitialize() {
      preventWithItemList.setVisibilityPredicate(ignored -> noAirHits.getValue());
      preventWithItemList2.setVisibilityPredicate(ignored -> noMining.getValue());
      onObsidian.setVisibilityPredicate(ignored -> eChestOpen.getValue());
      inInventory.setVisibilityPredicate(ignored -> untotem.getValue());
      inHotbar.setVisibilityPredicate(ignored -> untotem.getValue());
      if (noAirHitsTooltip == null) {
         noAirHitsTooltip = "Attacking";
      }

      noAirHits.tooltip(noAirHitsTooltip);
      if (airItemsTooltip == null) {
         airItemsTooltip = "Attacking";
      }

      preventWithItemList.tooltip(airItemsTooltip);
      if (noMiningTooltip == null) {
         noMiningTooltip = "Mining";
      }

      noMining.tooltip(noMiningTooltip);
      if (miningItemsTooltip == null) {
         miningItemsTooltip = "Mining";
      }

      preventWithItemList2.tooltip(miningItemsTooltip);
      if (anchorTooltip == null) {
         anchorTooltip = "Interact";
      }

      anchorCharge.tooltip(anchorTooltip);
      if (interactionTooltip == null) {
         interactionTooltip = "Interact";
      }

      eChestOpen.tooltip(interactionTooltip);
      onObsidian.tooltip(interactionTooltip);
      noShieldWithBlocks.tooltip(interactionTooltip);
      if (untotemTooltip == null) {
         untotemTooltip = "Totem";
      }

      untotem.tooltip(untotemTooltip);
      if (totemLocationsTooltip == null) {
         totemLocationsTooltip = "Totem";
      }

      inInventory.tooltip(totemLocationsTooltip);
      inHotbar.tooltip(totemLocationsTooltip);
   }

   @Subscribe
   private void preventAirAttack(AttackAttemptEvent event) {
      if (!this.isOutsideWorld() && client.crosshairTarget != null) {
         if (client.crosshairTarget.getType() == Type.MISS) {
            if (noAirHits.getValue() && !this.isAllowedItemContext(preventWithItemList)) {
               event.cancel();
            }
         }
      }
   }

   @Subscribe
   private void preventBlockAttack(AttackAttemptEvent event) {
      if (!this.isOutsideWorld() && client.crosshairTarget != null) {
         if (client.crosshairTarget.getType() == Type.BLOCK) {
            if (noMining.getValue() && !this.isAllowedItemContext(preventWithItemList2)) {
               event.cancel();
            }
         }
      }
   }

   @Subscribe
   private void preventBlockBreaking(BlockBreakingEvent.Pre event) {
      if (!this.isOutsideWorld() && noMining.getValue()) {
         if (!this.isAllowedItemContext(preventWithItemList2)) {
            if (client.crosshairTarget != null && client.crosshairTarget.getType() == Type.BLOCK) {
               event.cancel();
            }
         }
      }
   }

   @Subscribe
   private void preventExtraAnchorCharge(ItemUseEvent.Pre event) {
      if (!this.isOutsideWorld() && anchorCharge.getValue()) {
         if (client.crosshairTarget != null && client.crosshairTarget.getType() == Type.BLOCK) {
            if (client.crosshairTarget instanceof BlockHitResult hit) {
               BlockPos position = hit.getBlockPos();
               if (client.world.getBlockState(position).getBlock() == Blocks.RESPAWN_ANCHOR
                  && (Integer)client.world.getBlockState(position).get(RespawnAnchorBlock.CHARGES) != 0
                  && InventoryItems.holdsInMainHand(Items.GLOWSTONE)) {
                  event.cancel();
               }
            }
         }
      }
   }

   @Subscribe
   private void preventEnderChestOpen(ItemUseEvent.Pre event) {
      if (!this.isOutsideWorld() && eChestOpen.getValue()) {
         if (client.crosshairTarget != null && client.crosshairTarget.getType() == Type.BLOCK) {
            if (client.crosshairTarget instanceof BlockHitResult hit) {
               BlockPos position = hit.getBlockPos();
               if (client.world.getBlockState(position).getBlock() != Blocks.ENDER_CHEST) {
                  return;
               }

               if (onObsidian.getValue()) {
                  if (client.world.getBlockState(position.down()).getBlock() == Blocks.OBSIDIAN) {
                     event.cancel();
                  }
               } else {
                  event.cancel();
               }
            }
         }
      }
   }

   @Subscribe
   private void preventShieldUseWithBlocks(HandInteractEvent.Pre event) {
      if (!this.isOutsideWorld() && noShieldWithBlocks.getValue()) {
         if (event.getHand() == Hand.OFF_HAND) {
            if (client.player.getOffHandStack().isOf(Items.SHIELD)) {
               if (client.player.getMainHandStack().getItem() instanceof BlockItem) {
                  if (client.crosshairTarget != null && client.crosshairTarget.getType() == Type.BLOCK) {
                     event.cancel();
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void preventTotemHotbarRemoval(InputPacketEvent event) {
      if (!this.isOutsideWorld() && untotem.getValue() && inHotbar.getValue()) {
         AutoTotem autoTotem = (AutoTotem)KothCombatClient.ModuleManager.findFeature(AutoTotem.class);
         if (autoTotem == null || !autoTotem.shouldAllowTotemRemoval()) {
            if (client.player.getOffHandStack().getItem() == Items.TOTEM_OF_UNDYING) {
               event.cancel();
            }
         }
      }
   }

   private boolean isAllowedItemContext(ItemListSetting preventedItems) {
      if (preventedItems.getSelectedCount() == 0) {
         return false;
      } else {
         ItemStack stack = InventoryItems.mainHandStack();
         Item item = stack.isEmpty() ? Items.AIR : stack.getItem();
         if (preventedItems.isEntrySelected(item)) {
            return false;
         } else if (ItemGroups.swords().matches(item) && this.hasSelectedItemInGroup(preventedItems, ItemGroups.swords())) {
            return false;
         } else if (ItemGroups.axes().matches(item) && this.hasSelectedItemInGroup(preventedItems, ItemGroups.axes())) {
            return false;
         } else {
            return ItemGroups.mace().matches(item) && this.hasSelectedItemInGroup(preventedItems, ItemGroups.mace())
               ? false
               : item != Items.AIR || !this.hasSelectedItemInGroup(preventedItems, ItemGroups.fists());
         }
      }
   }

   private boolean hasSelectedItemInGroup(ItemListSetting selectedItems, RegistryEntryGroup<Item> group) {
      for (Item item : Registries.ITEM) {
         if (group.matches(item) && selectedItems.isEntrySelected(item)) {
            return true;
         }
      }

      return false;
   }

   public static void appendBootstrapSettings(Prevent Module) {
      CatalogSettings.append(Module, noAirHits);
      CatalogSettings.append(Module, preventWithItemList);
      CatalogSettings.append(Module, noMining);
      CatalogSettings.append(Module, preventWithItemList2);
      CatalogSettings.append(Module, anchorCharge);
      CatalogSettings.append(Module, eChestOpen);
      CatalogSettings.append(Module, onObsidian);
      CatalogSettings.append(Module, untotem);
      CatalogSettings.append(Module, inInventory);
      CatalogSettings.append(Module, inHotbar);
      CatalogSettings.append(Module, noShieldWithBlocks);
   }

   public static void assignBootstrapSettings(
      Prevent Module,
      ItemListSetting preparedPreventWithItemList,
      BooleanSetting preparedNoAirHits,
      BooleanSetting preparedNoShieldWithBlocks,
      BooleanSetting preparedInHotbar,
      BooleanSetting preparedUntotem,
      BooleanSetting preparedOnObsidian,
      ItemListSetting preparedPreventWithItemList2,
      BooleanSetting preparedNoMining,
      BooleanSetting preparedEChestOpen,
      BooleanSetting preparedInInventory,
      BooleanSetting preparedAnchorCharge
   ) {
      preventWithItemList = preparedPreventWithItemList;
      noAirHits = preparedNoAirHits;
      noShieldWithBlocks = preparedNoShieldWithBlocks;
      inHotbar = preparedInHotbar;
      untotem = preparedUntotem;
      onObsidian = preparedOnObsidian;
      preventWithItemList2 = preparedPreventWithItemList2;
      noMining = preparedNoMining;
      eChestOpen = preparedEChestOpen;
      inInventory = preparedInInventory;
      anchorCharge = preparedAnchorCharge;
   }
}
