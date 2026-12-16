package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.HandleInputEvent;
import dev.koth.combatengine.client.event.input.MouseMovementEvent;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.render.bridge.MinecraftRenderState;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.settings.IntSetting;
import dev.koth.combatengine.client.utils.MathRng;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

public class Replenish extends Module {
   private static final String TIMING_SECTION = "Timing";
   private static FloatSetting minPercent;
   private static IntSetting cursorSpeed;
   private boolean movingCursor;
   private long cursorMoveStartMillis;
   private long cursorMoveDurationMillis;
   private double cursorStartX;
   private double cursorStartY;
   private double cursorTargetX;
   private double cursorTargetY;
   private int pendingInventorySlot;

   public Replenish() {
      super(new ModuleInfo(CatalogText.literal("Replenish"), CatalogText.literal("Automatically replenishes items"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      this.movingCursor = false;
      this.cursorMoveStartMillis = 0L;
      this.cursorMoveDurationMillis = 200L;
      this.cursorStartX = 0.0;
      this.cursorStartY = 0.0;
      this.cursorTargetX = 0.0;
      this.cursorTargetY = 0.0;
      this.pendingInventorySlot = -1;
      cursorSpeed.tooltip("Timing");
   }

   @Subscribe
   private void onHandleInput(HandleInputEvent.Pre event) {
      if (!this.isOutsideWorld() && MinecraftRenderState.getScreen() instanceof InventoryScreen) {
         for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getStack(slot);
            if (!stack.isEmpty() && stack.isStackable()) {
               float percent = (float)stack.getCount() / stack.getMaxCount() * 100.0F;
               if (stack.getCount() == 1 || percent <= Math.max(minPercent.getValue(), 5.0F)) {
                  this.replenish(stack);
               }
            }
         }
      }
   }

   private void replenish(ItemStack hotbarStack) {
      for (int slot = 9; slot < 36; slot++) {
         ItemStack stack = client.player.getInventory().getStack(slot);
         if (!stack.isEmpty() && this.sameReplenishmentItem(hotbarStack, stack)) {
            int inventoryIndex = this.inventoryIndexForSlot(slot);
            this.moveCursorToSlot(slot);
            this.quickMove(inventoryIndex);
            return;
         }
      }
   }

   private boolean sameReplenishmentItem(ItemStack first, ItemStack second) {
      if (!first.getItem().equals(second.getItem())) {
         return false;
      } else {
         return first.getItem() instanceof BlockItem firstBlock && second.getItem() instanceof BlockItem secondBlock
            ? firstBlock.getBlock() == secondBlock.getBlock()
            : true;
      }
   }

   private int inventoryIndexForSlot(int slot) {
      return ((Slot)client.player.currentScreenHandler.slots.get(slot)).getIndex();
   }

   private void quickMove(int slot) {
      int syncId = client.player.currentScreenHandler.syncId;
      PlayerEntity player = client.player;
      if (player != null && client.interactionManager != null) {
         client.interactionManager.clickSlot(syncId, slot, 0, SlotActionType.QUICK_MOVE, player);
      }
   }

   private void moveCursorToSlot(int slotIndex) {
      if (MinecraftRenderState.getScreen() != null) {
         PlayerScreenHandler handler = (PlayerScreenHandler)((InventoryScreen)MinecraftRenderState.getScreen()).getScreenHandler();
         Window window = client.getWindow();
         double mouseX = client.mouse.getX();
         double mouseY = client.mouse.getY();
         int left = (window.getScaledWidth() - 176) / 2;
         int top = (window.getScaledHeight() - 166) / 2;
         Slot slot = (Slot)handler.slots.get(slotIndex);
         double targetX = left + slot.x + 8.0;
         double targetY = top + slot.y + 8.0;
         this.cursorStartX = mouseX;
         this.cursorStartY = mouseY;
         this.cursorMoveDurationMillis = 200L - cursorSpeed.getValue() * 2L;
         this.cursorTargetX = targetX;
         this.cursorTargetY = targetY;
         this.cursorMoveStartMillis = System.currentTimeMillis();
         this.movingCursor = true;
         this.pendingInventorySlot = slotIndex;
      }
   }

   @Subscribe
   private void onMouseMovement(MouseMovementEvent.Post event) {
      if (this.movingCursor) {
         if (client == null || MinecraftRenderState.getScreen() == null) {
            this.movingCursor = false;
         } else if (!(MinecraftRenderState.getScreen() instanceof InventoryScreen)) {
            this.movingCursor = false;
         } else {
            long elapsed = System.currentTimeMillis() - this.cursorMoveStartMillis;
            double progress = Math.max(0.0, Math.min(1.0, (double)elapsed / this.cursorMoveDurationMillis));
            double eased = MathRng.smoothStep(progress, 0.0, 1.0);
            double x = this.cursorStartX + (this.cursorTargetX - this.cursorStartX) * eased;
            double y = this.cursorStartY + (this.cursorTargetY - this.cursorStartY) * eased;
            Window window = client.getWindow();
            double windowX = x * window.getWidth() / window.getScaledWidth();
            double windowY = y * window.getHeight() / window.getScaledHeight();
            InputUtil.setCursorParameters(window, 212993, windowX, windowY);
            if (progress >= 1.0) {
               this.movingCursor = false;
               if (this.pendingInventorySlot >= 0) {
                  this.quickMove(this.pendingInventorySlot);
                  this.pendingInventorySlot = -1;
               }
            }
         }
      }
   }

   public static void appendBootstrapSettings(Replenish Module) {
      CatalogSettings.append(Module, minPercent);
      CatalogSettings.append(Module, cursorSpeed);
   }

   public static void assignBootstrapSettings(Replenish Module, FloatSetting preparedMinPercent, IntSetting preparedCursorSpeed) {
      minPercent = preparedMinPercent;
      cursorSpeed = preparedCursorSpeed;
   }
}
