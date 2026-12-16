package dev.koth.combatengine.client.config;

import dev.koth.combatengine.client.modules.ModuleCategory;
import java.util.Objects;

public record SnapshotEntry(String id, CharSequence name, ModuleCategory moduleCategory, String keyLabel, boolean enabled, boolean pressed) {
   public SnapshotEntry(String id, CharSequence name, ModuleCategory moduleCategory, String keyLabel, boolean enabled, boolean pressed) {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(name, "name");
      Objects.requireNonNull(keyLabel, "keyLabel");
      this.id = id;
      this.name = name;
      this.moduleCategory = moduleCategory;
      this.keyLabel = keyLabel;
      this.enabled = enabled;
      this.pressed = pressed;
   }
}
