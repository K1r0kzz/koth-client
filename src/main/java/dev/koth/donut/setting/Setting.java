package dev.koth.donut.setting;

import com.google.gson.JsonElement;
import dev.koth.combat.Port;
import java.util.function.BooleanSupplier;

/** Old-client setting, now read live from the KOTH menu (the row with the same name). */
public abstract class Setting<T> {
  public final String name;
  public final String description;
  protected final T defaultValue;
  protected String owner;
  private BooleanSupplier visibility = () -> true;

  protected Setting(String name, String description, T defaultValue) {
    this.name = name;
    this.description = description;
    this.defaultValue = defaultValue;
  }

  /** Called by Module.registerSetting with the module's KOTH name. */
  public void bind(String owner) {
    this.owner = owner;
  }

  protected final JsonElement raw() {
    if (Port.host() == null || owner == null) return null;
    try {
      JsonElement value = Port.host().value(owner, name);
      return value == null || value.isJsonNull() ? null : value;
    } catch (RuntimeException error) {
      return null;
    }
  }

  public abstract T getValue();

  public String getName() {
    return name;
  }

  public void setVisibilityCondition(BooleanSupplier condition) {
    this.visibility = condition;
  }

  public boolean isVisible() {
    return visibility.getAsBoolean();
  }
}
