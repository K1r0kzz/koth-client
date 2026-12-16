package dev.koth.combatengine.client.config;

import dev.koth.combatengine.client.modules.Module;
import java.util.Objects;

public record AssignmentHistory(long sequence, Module Module, CharSequence label, boolean enabled, long timestampNanos, CharSequence suffix) {
   public AssignmentHistory(long sequence, Module Module, CharSequence label, boolean enabled, long timestampNanos, CharSequence suffix) {
      Objects.requireNonNull(Module, "Module");
      Objects.requireNonNull(label, "label");
      this.sequence = sequence;
      this.Module = Module;
      this.label = label;
      this.enabled = enabled;
      this.timestampNanos = timestampNanos;
      this.suffix = suffix;
   }

   public AssignmentHistory(long sequence, Module Module, CharSequence label, boolean enabled, long timestampNanos) {
      this(sequence, Module, label, enabled, timestampNanos, null);
   }
}
