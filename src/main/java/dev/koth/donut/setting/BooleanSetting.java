package dev.koth.donut.setting;

public class BooleanSetting extends Setting<Boolean> {
  public BooleanSetting(String name, String description, boolean defaultValue) {
    super(name, description, defaultValue);
  }

  @Override
  public Boolean getValue() {
    var raw = raw();
    try {
      return raw == null ? defaultValue : raw.getAsBoolean();
    } catch (RuntimeException error) {
      return defaultValue;
    }
  }
}
