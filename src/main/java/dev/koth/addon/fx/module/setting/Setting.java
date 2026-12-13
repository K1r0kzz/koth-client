package dev.koth.addon.fx.module.setting;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** A ported KothVisuals setting. Its value comes from the KOTH module card (see KothFxVisuals). */
public abstract class Setting {
   private final String name;
   private String id;
   private long revision;
   private final List<Runnable> listeners = new ArrayList<>();
   private BooleanSupplier visible = () -> true;

   protected Setting(String name) { this.name = name; this.id = name; }

   public final String id() { return this.id; }
   public final long revision() { return this.revision; }
   public final void bindId(String id) { this.id = id; }
   public final String name() { return this.name; }
   public final Setting onChange(Runnable listener) { this.listeners.add(listener); return this; }
   public final void notifyChanged() { this.revision++; for (Runnable listener : this.listeners) listener.run(); }
   public final Setting visibleWhen(BooleanSupplier condition) { this.visible = condition; return this; }
   public final boolean isVisible() { return this.visible.getAsBoolean(); }
   public final Setting privateValue() { return this; }
   public final Setting sessionOnly() { return this; }

   /** KOTH catalog row: [name, type, default, description, ...]; null when the setting has no KOTH control. */
   public List<JsonElement> kothRow() { return null; }
   /** Applies the value KOTH stores for this setting. */
   public void accept(JsonElement value) {}

   // KothVisuals serialization hooks, used internally by the list settings.
   private JsonElement defaultValue;
   public JsonElement serialize() { return null; }
   public JsonElement compact(JsonElement value) { return value; }
   protected void deserializeValue(JsonElement element) {}
   public final void deserialize(JsonElement element) { this.deserializeValue(element); }
   protected final JsonElement defaultJson() {
      if (this.defaultValue == null) this.defaultValue = this.serialize();
      return this.defaultValue;
   }
}
