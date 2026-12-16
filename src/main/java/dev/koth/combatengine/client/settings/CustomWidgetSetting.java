package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.hud.ItemHudLayout;
import dev.koth.combatengine.client.settings.ui.SettingWidgetRenderer;
import java.util.function.IntSupplier;

public class CustomWidgetSetting extends Setting {
   private final SettingWidgetRenderer renderer;
   private final float height;
   private final IntSupplier columnCount;
   private int layoutIndex;

   public CustomWidgetSetting(CharSequence label, float height, SettingWidgetRenderer renderer, IntSupplier columnCount) {
      super(label);
      this.height = height;
      this.renderer = renderer;
      this.columnCount = columnCount;
   }

   public CustomWidgetSetting(CharSequence label, float height, SettingWidgetRenderer renderer) {
      this(label, height, renderer, null);
   }

   public int getColumnCount() {
      return this.columnCount == null ? 1 : Math.max(1, this.columnCount.getAsInt());
   }

   public void render(ItemHudLayout context) {
      this.renderer.render(context);
   }

   public float getHeight() {
      return this.height;
   }

   public int getLayoutIndex() {
      return this.layoutIndex;
   }

   public void setLayoutIndex(int index) {
      this.layoutIndex = index;
   }

   @Override
   public String getTypeId() {
      return "preview";
   }
}
