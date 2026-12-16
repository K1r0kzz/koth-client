package dev.koth.engine.config;

import dev.koth.engine.utils.MinmaxEnumType;

public class ConfigListSetting extends ConfigSetting {
   public ConfigListSetting(String settingName, String description) {
      super(settingName, description);
   }

   @Override
   public MinmaxEnumType getSettingType() {
      return MinmaxEnumType.CONFIG_LIST;
   }
}
