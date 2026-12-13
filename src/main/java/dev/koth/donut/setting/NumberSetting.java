package dev.koth.donut.setting;

import java.util.function.DoubleFunction;

public class NumberSetting extends Setting<Double> {
  public final double minimum;
  public final double maximum;
  public final double step;
  public final String suffix;
  public DoubleFunction<String> formatter;

  public NumberSetting(String name, String description, double defaultValue, double minimum, double maximum, double step) {
    this(name, description, defaultValue, minimum, maximum, step, "");
  }

  public NumberSetting(String name, String description, double defaultValue, double minimum, double maximum, double step, String suffix) {
    super(name, description, defaultValue);
    this.minimum = minimum;
    this.maximum = maximum;
    this.step = step;
    this.suffix = suffix;
  }

  public NumberSetting withFormatter(DoubleFunction<String> formatter) {
    this.formatter = formatter;
    return this;
  }

  @Override
  public Double getValue() {
    var raw = raw();
    double value;
    try {
      value = raw == null ? defaultValue : raw.getAsDouble();
    } catch (RuntimeException error) {
      value = defaultValue;
    }
    return Math.max(minimum, Math.min(maximum, value));
  }

  public float floatValue() {
    return getValue().floatValue();
  }

  public int intValue() {
    return (int) Math.round(getValue());
  }
}
