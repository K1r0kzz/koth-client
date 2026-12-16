package dev.koth.combatengine.client.modules.impl.world;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import java.util.Optional;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntry.Reference;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

public class AutoTool extends Module {
   private static BooleanSetting switchBack;
   private static BooleanSetting requireClick;
   private static BooleanSetting requireShift;
   private int previousSlot;

   public AutoTool() {
      super(new ModuleInfo(CatalogText.literal("Auto Tool"), CatalogText.literal("Automatically selects best tool"), ModuleCategory.WORLD));
   }

   @Override
   public void postInitialize() {
      this.previousSlot = -1;
      super.postInitialize();
   }

   @Subscribe
   public void onHandleInput(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld()) {
         if (client.crosshairTarget instanceof BlockHitResult hit
            && !client.world.getBlockState(hit.getBlockPos()).isAir()
            && (!requireClick.getValue() || client.options.attackKey.isPressed())
            && (!requireShift.getValue() || client.options.sneakKey.isPressed())) {
            int bestSlot = this.findBestToolSlot(hit.getBlockPos());
            if (bestSlot != -1) {
               if (this.previousSlot == -1) {
                  this.previousSlot = client.player.getInventory().getSelectedSlot();
               }

               client.player.getInventory().setSelectedSlot(bestSlot);
            } else if (switchBack.getValue() && this.previousSlot != -1) {
               client.player.getInventory().setSelectedSlot(this.previousSlot);
               this.previousSlot = -1;
            }
         } else if (switchBack.getValue() && this.previousSlot != -1) {
            client.player.getInventory().setSelectedSlot(this.previousSlot);
            this.previousSlot = -1;
         }
      }
   }

   private int findBestToolSlot(BlockPos position) {
      int bestSlot = -1;
      float bestSpeed = 1.0F;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = client.player.getInventory().getStack(slot);
         if (!stack.isEmpty()) {
            float speed = this.miningSpeed(stack, position);
            if (speed > bestSpeed) {
               bestSpeed = speed;
               bestSlot = slot;
            }
         }
      }

      return bestSlot;
   }

   private float miningSpeed(ItemStack stack, BlockPos position) {
      if (stack.isEmpty()) {
         return 0.0F;
      } else {
         float speed = stack.getMiningSpeedMultiplier(client.world.getBlockState(position));
         if (speed > 1.0F) {
            Optional<Reference<Enchantment>> efficiency = client.world.getRegistryManager().getOptionalEntry(Enchantments.EFFICIENCY);
            if (efficiency.isPresent()) {
               int level = EnchantmentHelper.getLevel((RegistryEntry)efficiency.get(), stack);
               if (level > 0) {
                  speed += level * level + 1;
               }
            }
         }

         return speed;
      }
   }

   public static void appendBootstrapSettings(AutoTool Module) {
      CatalogSettings.append(Module, switchBack);
      CatalogSettings.append(Module, requireClick);
      CatalogSettings.append(Module, requireShift);
   }

   public static void assignBootstrapSettings(
      AutoTool Module, BooleanSetting preparedRequireClick, BooleanSetting preparedSwitchBack, BooleanSetting preparedRequireShift
   ) {
      requireClick = preparedRequireClick;
      switchBack = preparedSwitchBack;
      requireShift = preparedRequireShift;
   }
}
