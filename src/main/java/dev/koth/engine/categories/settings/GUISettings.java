package dev.koth.engine.categories.settings;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.ModuleConfigAutosave;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.PngIcons;

public class GUISettings extends Module {
   private static final String SIDEBAR_COLLAPSED = "sidebarCollapsed";
   private static GUISettings singleton;
   private final BooleanSetting booleanBase = new BooleanSetting("3D GUI", "Open the menu as a floating panel in the world", false);
   private final BooleanSetting reducedMotion = new BooleanSetting(
      "Reduced Motion", "Shorten window transitions and skip the staggered sidebar entrance", false
   );
   private int dropdownTheme;

   public int dropdownTheme() {
      return this.dropdownTheme;
   }

   public void setDropdownTheme(int theme) {
      int bounded = Math.clamp((long)theme, 0, 3);
      if (this.dropdownTheme != bounded) {
         this.dropdownTheme = bounded;
         ModuleConfigAutosave.updateFlag2();
      }
   }

   public static boolean isInstanceBase() {
      return singleton != null && singleton.booleanBase.isEnabled();
   }

   public static boolean isReducedMotion() {
      return singleton != null && singleton.reducedMotion.isEnabled();
   }

   @Override
   public void onDisable() {
      this.toggle();
   }

   @Override
   public void loadExtraData(JsonElement json) {
      if (json != null && json.isJsonObject()) {
         JsonObject jsonObject = json.getAsJsonObject();
         JsonElement asjsonobject = jsonObject.get("sidebarCollapsed");
         if (asjsonobject != null && asjsonobject.isJsonPrimitive() && asjsonobject.getAsJsonPrimitive().isBoolean()) {
            PngIcons.getInstance().handle(asjsonobject.getAsBoolean());
         }

         JsonElement theme = jsonObject.get("dropdownTheme");
         if (theme != null && theme.isJsonPrimitive() && theme.getAsJsonPrimitive().isNumber()) {
            this.dropdownTheme = Math.clamp((long)theme.getAsInt(), 0, 3);
         }
      }
   }

   public GUISettings() {
      super("GUI Settings", IconsPngType.SETTING);
      this.addSettings(new ConfigSetting[]{this.booleanBase, this.reducedMotion});
      this.setBindKey(344);
      this.setEnabled(true);
      singleton = this;
   }

   @Override
   public void setBindKey(int ilIiValue) {
      super.setBindKey(ilIiValue < 0 ? 344 : ilIiValue);
   }

   @Override
   public boolean isHiddenModule() {
      return true;
   }

   @Override
   public JsonElement saveExtraData() {
      JsonObject jsonObject = new JsonObject();
      jsonObject.addProperty("sidebarCollapsed", PngIcons.getInstance().isBooleanValue());
      jsonObject.addProperty("dropdownTheme", this.dropdownTheme);
      return jsonObject;
   }
}
