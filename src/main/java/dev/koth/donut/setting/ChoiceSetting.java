package dev.koth.donut.setting;

import java.util.Arrays;

public class ChoiceSetting extends Setting<String> {
  public final String[] options;

  public ChoiceSetting(String name, String description, String defaultValue, String[] options) {
    super(name, description, defaultValue);
    this.options = options;
  }

  @Override
  public String getValue() {
    var raw = raw();
    try {
      String value = raw == null ? defaultValue : raw.getAsString();
      return Arrays.asList(options).contains(value) ? value : defaultValue;
    } catch (RuntimeException error) {
      return defaultValue;
    }
  }

  public boolean isSelected(String option) {
    return getValue().equals(option);
  }
}
