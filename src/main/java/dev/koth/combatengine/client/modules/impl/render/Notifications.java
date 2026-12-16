package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.settings.FloatSetting;
import dev.koth.combatengine.client.ui.UiSize;

public class Notifications extends HudElement {
   private FloatSetting duration;

   public Notifications() {
      super(
         new ModuleInfo(CatalogText.literal("Notifications"), CatalogText.literal("Timed client event messages"), ModuleCategory.RENDER),
         HudElementType.NOTIFICATIONS
      );
   }

   @Override
   public UiSize measure(HudElementLayout layout) {
      return HudRenderer.INSTANCE.measureElement(layout, HudElementType.NOTIFICATIONS);
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer.INSTANCE.drawNotifications(layout);
   }

   @Override
   public void postInitialize() {
      super.postInitialize();
      this.duration.onChange(this::onDurationChanged);
      HudRenderer.INSTANCE.setNotificationDuration(this.duration.getValue());
      this.duration.tooltip("Timing");
   }

   private void onDurationChanged() {
      HudRenderer.INSTANCE.setNotificationDuration(this.duration.getValue());
   }

   public static void appendBootstrapSettings(Notifications Module) {
      CatalogSettings.append(Module, Module.duration);
   }

   public static void assignBootstrapSettings(Notifications Module, FloatSetting preparedDuration) {
      Module.duration = preparedDuration;
   }
}
