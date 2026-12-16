package dev.koth.combatengine.client.gui;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.settings.Setting;
import net.minecraft.client.MinecraftClient;

public class ScreenManager implements MinecraftAccess {
   public static Setting focusedSetting = null;
   private DashboardScreen dashboardScreen;

   public void initialize() {
      this.dashboardScreen = new DashboardScreen();
   }

   public void open() {
      if (!KothCombatClient.eventsDisabled) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (client != null) {
            if (this.dashboardScreen == null) {
               this.dashboardScreen = new DashboardScreen();
            }

            if (KothCombatClient.ensureRenderResources()) {
               client.setScreen(this.dashboardScreen);
            }
         }
      }
   }

   public boolean isOpen() {
      MinecraftClient client = MinecraftClient.getInstance();
      return client != null && this.dashboardScreen != null && client.currentScreen == this.dashboardScreen;
   }

   public void close() {
      focusedSetting = null;
      MinecraftClient client = MinecraftClient.getInstance();
      if (client != null) {
         client.setScreen(null);
      }
   }

   public void destroy() {
      this.close();
      this.dashboardScreen = null;
   }
}
