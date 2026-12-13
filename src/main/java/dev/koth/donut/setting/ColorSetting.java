package dev.koth.donut.setting;

/** Colour row of the KOTH menu ("#RRGGBB"), read the same way ported modules read colours. */
public class ColorSetting extends Setting<Integer> {
  public ColorSetting(String name, String description, int defaultValue) {
    super(name, description, defaultValue);
  }

  @Override
  public Integer getValue() {
    var raw = raw();
    if (raw == null) return defaultValue;
    try {
      String text = raw.getAsString().replace("#", "").trim();
      long parsed = Long.parseLong(text, 16);
      return text.length() <= 6 ? (int) (0xFF000000L | parsed) : (int) parsed;
    } catch (RuntimeException error) {
      return defaultValue;
    }
  }

  /** The colour without its alpha. */
  public int rgb() {
    return getValue() & 0xFFFFFF;
  }
}
