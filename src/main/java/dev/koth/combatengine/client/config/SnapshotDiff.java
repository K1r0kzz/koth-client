package dev.koth.combatengine.client.config;

import dev.koth.combatengine.client.modules.ModuleCategory;
import java.util.Objects;
import java.util.Optional;

public record SnapshotDiff(String id, CharSequence name, ModuleCategory moduleCategory, Optional<String> keyLabel, boolean pressed) {
   public SnapshotDiff(String id, CharSequence name, ModuleCategory moduleCategory, Optional<String> keyLabel, boolean pressed) {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(name, "name");
      Objects.requireNonNull(keyLabel, "keyLabel");
      this.id = id;
      this.name = name;
      this.moduleCategory = moduleCategory;
      this.keyLabel = keyLabel;
      this.pressed = pressed;
   }
}
