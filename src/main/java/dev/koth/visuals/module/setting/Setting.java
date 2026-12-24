package dev.koth.visuals.module.setting;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;
import dev.koth.visuals.annotations.Nullable;

public abstract class Setting<T> {
   private final String id;
   private final String name;
   @Nullable
   private final String description;
   private final T defaultValue;
   protected T value;
   private BooleanSupplier visible = () -> true;

   protected Setting(String id, String name, @Nullable String description, T defaultValue) {
      this.id = id;
      this.name = name;
      this.description = description;
      this.defaultValue = defaultValue;
      this.value = defaultValue;
   }

   public String id() {
      return this.id;
   }

   public String name() {
      return this.name;
   }

   @Nullable
   public String description() {
      return this.description;
   }

   public T get() {
      return this.value;
   }

   public void set(T sanitize) {
      this.value = this.sanitize(sanitize);
   }

   public T defaultValue() {
      return this.defaultValue;
   }

   public boolean isDefault() {
      return this.value.equals(this.defaultValue);
   }

   public void reset() {
      this.value = this.defaultValue;
   }

   public Setting<T> visibleWhen(BooleanSupplier booleanSupplier) {
      this.visible = booleanSupplier;
      return this;
   }

   public boolean visible() {
      return this.visible.getAsBoolean();
   }

   protected T sanitize(T sanitize) {
      return sanitize;
   }

   public abstract JsonElement save();

   public abstract void load(JsonElement save);
}
