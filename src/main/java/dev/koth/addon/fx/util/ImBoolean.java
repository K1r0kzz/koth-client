package dev.koth.addon.fx.util;

/** Mutable boolean used by ported list settings (stands in for ImGui's ImBoolean, which KOTH does not ship). */
public final class ImBoolean {
   private boolean value;
   public ImBoolean() {}
   public ImBoolean(boolean value) { this.value = value; }
   public boolean get() { return this.value; }
   public void set(boolean value) { this.value = value; }
}
