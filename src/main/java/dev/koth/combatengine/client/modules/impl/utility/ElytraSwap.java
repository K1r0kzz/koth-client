package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HotbarKeyEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.handlers.DeferredActionQueue;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.KeybindSetting;
import dev.koth.combatengine.client.utils.items.InventoryItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Items;

public class ElytraSwap extends Module {
   private static BooleanSetting switchBack;
   private static KeybindSetting activateKey;
   private boolean swapActive;
   private boolean startedWithElytra;
   private boolean activateWasPressed;
   private int pendingHotbarSlot;
   private long pendingSlotPlayerAge;

   public ElytraSwap() {
      super(new ModuleInfo(CatalogText.literal("Elytra Swap"), CatalogText.literal("Quick elytra swap"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      this.swapActive = false;
      this.startedWithElytra = false;
      this.activateWasPressed = false;
      this.pendingHotbarSlot = -1;
      this.pendingSlotPlayerAge = -1L;
      super.postInitialize();
   }

   @Subscribe
   private void onUseKey(UseKeyEvent event) {
      if (!this.isOutsideWorld() && !client.player.isCreative()) {
         try {
            Class.forName(Screen.class.getName(), true, Screen.class.getClassLoader());
         } catch (ClassNotFoundException var4) {
            throw new IllegalStateException("Resolved class initialization failed", var4);
         }

         if (MinecraftClient.getInstance().currentScreen == null) {
            boolean pressed = activateKey.getKey().isPressed();
            if (pressed && !this.activateWasPressed && !this.swapActive) {
               this.beginSwap();
            }

            this.activateWasPressed = pressed;
            if (this.swapActive) {
               if (InventoryItems.wearsElytra() != this.startedWithElytra) {
                  DeferredActionQueue.finish(this, switchBack.getValue());
                  this.resetSwapState();
               } else if (this.holdsDesiredItem()) {
                  this.pendingHotbarSlot = -1;
                  event.addClick();
               } else if (this.pendingHotbarSlot == -1) {
                  int slot = this.findDesiredHotbarSlot();
                  if (slot == -1) {
                     DeferredActionQueue.finish(this, false);
                     this.resetSwapState();
                  } else {
                     this.pendingHotbarSlot = slot;
                     this.pendingSlotPlayerAge = client.player.age;
                  }
               }
            }
         }
      }
   }

   @Subscribe
   private void onHotbarKey(HotbarKeyEvent event) {
      if (this.pendingHotbarSlot != -1 && event.slot == this.pendingHotbarSlot) {
         if (client.player != null && client.player.age - this.pendingSlotPlayerAge <= 2L) {
            this.pendingHotbarSlot = -1;
            if (client.player.getInventory().getSelectedSlot() != event.slot && !DeferredActionQueue.select(this, event.slot, -1, false)) {
               DeferredActionQueue.finish(this, false);
               this.resetSwapState();
            } else {
               event.addClick();
            }
         } else {
            this.pendingHotbarSlot = -1;
            this.pendingSlotPlayerAge = -1L;
         }
      }
   }

   private boolean holdsDesiredItem() {
      return this.startedWithElytra ? InventoryItems.holdsChestplateInMainHand() : client.player.getMainHandStack().getItem() == Items.ELYTRA;
   }

   private int findDesiredHotbarSlot() {
      return this.startedWithElytra ? InventoryItems.findChestplateInHotbar() : InventoryItems.findStackInHotbar(ElytraSwapItems::isElytra);
   }

   private void beginSwap() {
      this.swapActive = true;
      this.startedWithElytra = InventoryItems.wearsElytra();
   }

   private void resetSwapState() {
      this.swapActive = false;
      this.startedWithElytra = false;
      this.pendingHotbarSlot = -1;
      this.pendingSlotPlayerAge = -1L;
   }

   @Override
   public void onEnable() {
      this.resetSwapState();
      this.activateWasPressed = false;
      DeferredActionQueue.finish(this, false);
      super.onEnable();
   }

   @Override
   public void onDisable() {
      this.resetSwapState();
      this.activateWasPressed = false;
      DeferredActionQueue.finish(this, false);
      super.onDisable();
   }

   public static void appendBootstrapSettings(ElytraSwap Module) {
      CatalogSettings.append(Module, switchBack);
      CatalogSettings.append(Module, activateKey);
   }

   public static void assignBootstrapSettings(ElytraSwap Module, BooleanSetting preparedSwitchBack, KeybindSetting preparedActivateKey) {
      switchBack = preparedSwitchBack;
      activateKey = preparedActivateKey;
   }
}
