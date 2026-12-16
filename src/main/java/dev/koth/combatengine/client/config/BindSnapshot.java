package dev.koth.combatengine.client.config;

import dev.koth.combatengine.client.keyboard.BindMode;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.Module;
import java.util.Objects;

public record BindSnapshot(Module Module, String id, CharSequence label, boolean enabled, InputKey binding, BindMode mode, boolean pressed) {
   public BindSnapshot(Module Module, String id, CharSequence label, boolean enabled, InputKey binding, BindMode mode, boolean pressed) {
      Objects.requireNonNull(Module, "Module");
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(label, "label");
      Objects.requireNonNull(binding, "binding");
      Objects.requireNonNull(mode, "mode");
      this.Module = Module;
      this.id = id;
      this.label = label;
      this.enabled = enabled;
      this.binding = binding;
      this.mode = mode;
      this.pressed = pressed;
   }
}
