package dev.koth.combatengine.client.modules.impl.world;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.ClientPlayerInteractionManagerAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import java.util.Optional;
import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntry.Reference;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

public class AttributeMine extends Module {
   private BlockPos lastTarget;
   private int pendingToolSlot;
   private int switchDelay;

   public AttributeMine() {
      super(new ModuleInfo(CatalogText.literal("Attribute Mine"), CatalogText.literal("Technique to mine faster"), ModuleCategory.WORLD));
   }

   @Override
   public void postInitialize() {
      this.lastTarget = null;
      this.pendingToolSlot = -1;
      this.switchDelay = 0;
      super.postInitialize();
   }

   @Subscribe
   private void onHandleInput(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld()) {
         if (this.pendingToolSlot != -1) {
            this.switchDelay--;
            if (this.switchDelay <= 0) {
               client.player.getInventory().setSelectedSlot(this.pendingToolSlot);
               ((ClientPlayerInteractionManagerAccessor)client.interactionManager).invokeSyncSelectedSlot();
               this.pendingToolSlot = -1;
            }
         } else if (!client.options.attackKey.isPressed()) {
            this.lastTarget = null;
         } else if (client.crosshairTarget instanceof BlockHitResult hit) {
            BlockPos var8 = hit.getBlockPos();
            BlockState state = client.world.getBlockState(var8);
            if (state.isAir()) {
               this.lastTarget = null;
            } else if (!var8.equals(this.lastTarget)) {
               this.lastTarget = var8;
               int efficiencySlot = this.findHighestEfficiencySlot();
               int fastestSlot = this.findFastestToolSlot(state);
               if (efficiencySlot != -1) {
                  PlayerInventory inventory = client.player.getInventory();
                  inventory.setSelectedSlot(efficiencySlot);
                  ((ClientPlayerInteractionManagerAccessor)client.interactionManager).invokeSyncSelectedSlot();
                  if (fastestSlot != -1 && fastestSlot != efficiencySlot) {
                     this.pendingToolSlot = fastestSlot;
                     this.switchDelay = 2;
                  }
               }
            }
         } else {
            this.lastTarget = null;
         }
      }
   }

   private int findHighestEfficiencySlot() {
      PlayerInventory inventory = client.player.getInventory();
      int bestSlot = -1;
      int bestLevel = 0;
      Optional<Reference<Enchantment>> efficiency = client.world.getRegistryManager().getOptionalEntry(Enchantments.EFFICIENCY);
      if (efficiency.isEmpty()) {
         return -1;
      } else {
         for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (!stack.isEmpty()) {
               int level = EnchantmentHelper.getLevel((RegistryEntry)efficiency.get(), stack);
               if (level > bestLevel) {
                  bestLevel = level;
                  bestSlot = slot;
               }
            }
         }

         return bestSlot;
      }
   }

   private int findFastestToolSlot(BlockState state) {
      PlayerInventory inventory = client.player.getInventory();
      int bestSlot = -1;
      float bestSpeed = 1.0F;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = inventory.getStack(slot);
         if (!stack.isEmpty()) {
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
               bestSpeed = speed;
               bestSlot = slot;
            }
         }
      }

      return bestSlot;
   }
}
