package dev.koth.engine.utils;

import dev.koth.engine.inventory.InventoryStackUtilsHandle;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.PlayerEntity;

public final class MouseInventoryScreen extends InventoryScreen {
   private final Object inputLockOwner;

   public boolean keyPressed(KeyInput input) {
      return this.isInputBlocked() || super.keyPressed(input);
   }

   public boolean mouseReleased(Click click) {
      return this.isInputBlocked() || super.mouseReleased(click);
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      return this.isInputBlocked() || super.mouseClicked(click, doubled);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      return this.isInputBlocked() || super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
   }

   public MouseInventoryScreen(PlayerEntity playerEntity, Object object) {
      super(playerEntity);
      this.inputLockOwner = object;
   }

   public boolean charTyped(CharInput input) {
      return this.isInputBlocked() || super.charTyped(input);
   }

   private boolean isInputBlocked() {
      return InventoryStackUtilsHandle.canFlagInventoryStackObject(this.inputLockOwner);
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      return this.isInputBlocked() || super.mouseDragged(click, offsetX, offsetY);
   }
}
