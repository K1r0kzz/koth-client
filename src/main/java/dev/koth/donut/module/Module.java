package dev.koth.donut.module;

import dev.koth.combat.Port;
import dev.koth.donut.setting.Setting;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Old-client module base. On/off and settings come from KOTH (see DonutModules). */
public abstract class Module {
  public final String name;
  public final String description;
  public final ModuleCategory moduleCategory;
  public final List<Setting<?>> settings = new ArrayList<>();

  public Module(String name, String description, ModuleCategory moduleCategory) {
    this.name = name;
    this.description = description;
    this.moduleCategory = moduleCategory;
  }

  public Setting registerSetting(Setting setting) {
    setting.bind(name);
    settings.add(setting);
    return setting;
  }

  public String getName() {
    return name;
  }

  public String getDescription() {
    return description;
  }

  public ModuleCategory getModuleCategory() {
    return moduleCategory;
  }

  public List<Setting<?>> getSettings() {
    return Collections.unmodifiableList(settings);
  }

  public boolean isEnabled() {
    return Port.host() != null && Port.host().enabled(name);
  }

  public void onEnable() {}

  public void onDisable() {}

  public void onTick() {}
}
