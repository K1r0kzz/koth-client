package dev.koth.combatengine.client.gui;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.gui.dashboard.DashboardController;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

public final class DashboardScreen extends ClientScreen {
   private static boolean sharedControlState;
   private static final String SCREEN_TITLE = "KOTH";
   private static final String AUTOSAVE_PROFILE = "_autosave";

   public static void setSharedControlState(boolean state) {
      sharedControlState = state;
   }

   public static boolean getSharedControlState() {
      return sharedControlState;
   }

   public static boolean isSharedControlStateClear() {
      boolean state = getSharedControlState();
      return !state;
   }

   public DashboardScreen() {
      super(Text.literal("KOTH"));
   }

   protected void init() {
      super.init();
      EventBus.register(this);
      DashboardController.INSTANCE.onScreenOpened();
   }

   public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
      DashboardController.INSTANCE.mouseMoved(this.toUiX(mouseX), this.toUiY(mouseY));
   }

   public boolean mouseClicked(Click click, boolean doubled) {
      return DashboardController.INSTANCE.mouseClicked(this.toUiX((float)click.x()), this.toUiY((float)click.y()), click.button())
         || super.mouseClicked(click, doubled);
   }

   public boolean mouseDragged(Click click, double offsetX, double offsetY) {
      return DashboardController.INSTANCE.mouseDragged(this.toUiX((float)click.x()), this.toUiY((float)click.y()), click.button())
         || super.mouseDragged(click, offsetX, offsetY);
   }

   public boolean mouseReleased(Click click) {
      return DashboardController.INSTANCE.mouseReleased(this.toUiX((float)click.x()), this.toUiY((float)click.y()), click.button())
         || super.mouseReleased(click);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      return DashboardController.INSTANCE.mouseScrolled(this.toUiX((float)mouseX), this.toUiY((float)mouseY), verticalAmount)
         || super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
   }

   public boolean keyPressed(KeyInput input) {
      return DashboardController.INSTANCE.keyPressed(input.key(), input.scancode(), input.modifiers()) || super.keyPressed(input);
   }

   public boolean charTyped(CharInput input) {
      return DashboardController.INSTANCE.charTyped(input.codepoint()) || super.charTyped(input);
   }

   public void removed() {
      super.removed();
      EventBus.unregister(this);
      if (KothCombatClient.ModuleConfig != null) {
         KothCombatClient.ModuleConfig.saveAsync("_autosave");
      }
   }

   public boolean shouldPause() {
      return false;
   }

   static {
      setSharedControlState(true);
   }
}
