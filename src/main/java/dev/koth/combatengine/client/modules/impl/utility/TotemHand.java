package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.SelectedSlotEvent;
import dev.koth.combatengine.client.event.lifecycle.ScreenChangeEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.inventory.InventoryScreenSlots;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import dev.koth.combatengine.client.utils.targeting.ExplosionDamage;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.attribute.EnvironmentAttributes;

public class TotemHand extends Module {
   private static final double CRYSTAL_RANGE = 12.0;
   private static final int ANCHOR_RANGE = 10;
   private static BooleanSetting onPop;
   private static BooleanSetting predictive;
   private static BooleanSetting crystals;
   private static BooleanSetting anchors;
   private static BooleanSetting killable;
   private static IntSetting minDamage;
   private static BooleanSetting swapBackOnSafe;
   private static BooleanSetting onInventoryOpen;
   private static BooleanSetting swapBackOnClose;
   private static IntSetting inventoryChance;
   private int slotBeforeInventory;
   private int inventoryTotemSlot;
   private int predictedTotemSlot;
   private long predictionTick;
   private boolean protectingMainHand;

   public TotemHand() {
      super(
         new ModuleInfo(
            CatalogText.literal("Totem Hand"),
            CatalogText.literal("Swaps a totem into your main hand on pop, on inventory open, or when explosion damage is predicted"),
            ModuleCategory.UTILITY
         )
      );
   }

   @Override
   public void postInitialize() {
      this.slotBeforeInventory = -1;
      this.inventoryTotemSlot = -1;
      this.predictedTotemSlot = -1;
      this.predictionTick = -1L;
      crystals.setVisibilityPredicate(ignored -> predictive.getValue());
      anchors.setVisibilityPredicate(ignored -> predictive.getValue());
      killable.setVisibilityPredicate(ignored -> predictive.getValue());
      minDamage.setVisibilityPredicate(ignored -> predictive.getValue() && !killable.getValue());
      swapBackOnSafe.setVisibilityPredicate(ignored -> predictive.getValue());
      swapBackOnClose.setVisibilityPredicate(ignored -> onInventoryOpen.getValue());
      inventoryChance.setVisibilityPredicate(ignored -> onInventoryOpen.getValue());
      predictive.tooltip("Prediction");
      crystals.tooltip("Prediction");
      anchors.tooltip("Prediction");
      killable.tooltip("Prediction");
      minDamage.tooltip("Prediction");
      swapBackOnSafe.tooltip("Prediction");
   }

   @Override
   public void onEnable() {
      super.onEnable();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      this.clearInventoryRestore();
      this.clearPrediction();
   }

   private int findTotemSlot() {
      return InventoryItems.findStackInHotbar(stack -> stack.getItem() == Items.TOTEM_OF_UNDYING);
   }

   @Subscribe
   private void onPacket(PacketReceiveEvent event) {
      if (!this.isOutsideWorld() && onPop.getValue()) {
         if (event.getPacket() instanceof EntityStatusS2CPacket status) {
            if (status.getStatus() == 35) {
               Entity entity = status.getEntity(client.world);
               if (entity instanceof PlayerEntity && entity == client.player) {
                  int slot = this.findTotemSlot();
                  if (slot != -1) {
                     InventoryItems.selectHotbarSlot(slot);
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onScreenChange(ScreenChangeEvent event) {
      if (this.isOutsideWorld()) {
         this.clearInventoryRestore();
      } else if (!InventoryScreenSlots.isPlayerInventoryScreen(event.getScreen())) {
         this.restoreAfterInventory();
      } else {
         this.clearInventoryRestore();
         if (onInventoryOpen.getValue()) {
            if (!(Math.random() * 100.0 >= inventoryChance.getValue())) {
               int slot = this.findTotemSlot();
               if (slot != -1) {
                  int current = client.player.getInventory().getSelectedSlot();
                  if (swapBackOnClose.getValue() && slot != current) {
                     this.slotBeforeInventory = current;
                     this.inventoryTotemSlot = slot;
                  }

                  InventoryItems.selectHotbarSlot(slot);
               }
            }
         }
      }
   }

   private void restoreAfterInventory() {
      int previous = this.slotBeforeInventory;
      int totem = this.inventoryTotemSlot;
      this.clearInventoryRestore();
      if (swapBackOnClose.getValue()) {
         if (previous >= 0 && previous <= 8) {
            if (client.player.getInventory().getSelectedSlot() == totem) {
               InventoryItems.selectHotbarSlot(previous);
            }
         }
      }
   }

   private void clearInventoryRestore() {
      this.slotBeforeInventory = -1;
      this.inventoryTotemSlot = -1;
   }

   private void updatePrediction() {
      if (client.player.age != this.predictionTick) {
         this.predictionTick = client.player.age;
         if (predictive.getValue() && !client.player.isCreative() && !client.player.isSpectator() && this.hasDangerousExplosion()) {
            boolean holdingTotem = client.player.getMainHandStack().getItem() == Items.TOTEM_OF_UNDYING;
            this.predictedTotemSlot = holdingTotem ? -1 : this.findTotemSlot();
            this.protectingMainHand = holdingTotem || this.predictedTotemSlot != -1;
         } else {
            this.clearPrediction();
         }
      }
   }

   @Subscribe
   private void onSelectedSlot(SelectedSlotEvent event) {
      if (!this.isOutsideWorld() && this.protectingMainHand) {
         int slot = event.getSelectedSlot();
         if (slot >= 0 && slot <= 8) {
            if (client.player.getInventory().getStack(slot).getItem() != Items.TOTEM_OF_UNDYING) {
               event.cancel();
            }
         }
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (!this.isOutsideWorld()) {
         this.updatePrediction();
         if (this.predictedTotemSlot != -1 && event.slot == this.predictedTotemSlot) {
            if (DeferredActionQueue.selectedSlot() != this.predictedTotemSlot) {
               if (DeferredActionQueue.ensureSelected(this, this.predictedTotemSlot, -1, true, null)) {
                  event.addClick();
               }
            }
         }
      }
   }

   private boolean hasDangerousExplosion() {
      float threshold = killable.getValue() ? client.player.getHealth() + client.player.getAbsorptionAmount() : minDamage.getValue();
      if (crystals.getValue()) {
         for (Entity entity : client.world.getEntities()) {
            if (entity instanceof EndCrystalEntity
               && !(client.player.squaredDistanceTo(entity) > 144.0)
               && ExplosionDamage.crystalDamage(client.player, entity.getEntityPos()) >= threshold) {
               return true;
            }
         }
      }

      if (anchors.getValue()) {
         BlockPos center = client.player.getBlockPos();

         for (BlockPos pos : BlockPos.iterate(center.add(-10, -10, -10), center.add(10, 10, 10))) {
            if (client.world.getBlockState(pos).isOf(Blocks.RESPAWN_ANCHOR)
               && (Integer)client.world.getBlockState(pos).get(RespawnAnchorBlock.CHARGES) != 0
               && !(Boolean)client.world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS_GAMEPLAY, pos)
               && ExplosionDamage.anchorDamage(client.player, pos, null) >= threshold) {
               return true;
            }
         }
      }

      return false;
   }

   public boolean isProtectingMainHand() {
      return this.isEnabled() && this.protectingMainHand;
   }

   public boolean isExplosionThreatPresent() {
      if (!this.isEnabled() || this.isOutsideWorld() || !predictive.getValue()) {
         return false;
      } else {
         return !client.player.isCreative() && !client.player.isSpectator() ? this.hasDangerousExplosion() : false;
      }
   }

   private void clearPrediction() {
      this.predictedTotemSlot = -1;
      this.protectingMainHand = false;
      if (DeferredActionQueue.contains(this)) {
         DeferredActionQueue.finish(this, swapBackOnSafe.getValue());
      }
   }

   public static void appendBootstrapSettings(TotemHand Module) {
      CatalogSettings.append(Module, onPop);
      CatalogSettings.append(Module, predictive);
      CatalogSettings.append(Module, crystals);
      CatalogSettings.append(Module, anchors);
      CatalogSettings.append(Module, killable);
      CatalogSettings.append(Module, minDamage);
      CatalogSettings.append(Module, swapBackOnSafe);
      CatalogSettings.append(Module, onInventoryOpen);
      CatalogSettings.append(Module, swapBackOnClose);
      CatalogSettings.append(Module, inventoryChance);
   }

   public static void assignBootstrapSettings(
      TotemHand Module,
      BooleanSetting preparedSwapBackOnClose,
      BooleanSetting preparedAnchors,
      IntSetting preparedInventoryChance,
      BooleanSetting preparedPredictive,
      BooleanSetting preparedKillable,
      IntSetting preparedMinDamage,
      BooleanSetting preparedCrystals,
      BooleanSetting preparedOnPop,
      BooleanSetting preparedSwapBackOnSafe,
      BooleanSetting preparedOnInventoryOpen
   ) {
      swapBackOnClose = preparedSwapBackOnClose;
      anchors = preparedAnchors;
      inventoryChance = preparedInventoryChance;
      predictive = preparedPredictive;
      killable = preparedKillable;
      minDamage = preparedMinDamage;
      crystals = preparedCrystals;
      onPop = preparedOnPop;
      swapBackOnSafe = preparedSwapBackOnSafe;
      onInventoryOpen = preparedOnInventoryOpen;
   }
}
