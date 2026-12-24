package dev.koth.visuals.module;

import dev.koth.visuals.utility.account.AccessGate;
import dev.koth.visuals.EditionGate;
import dev.koth.visuals.gui.StudioPanel;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import dev.koth.visuals.annotations.Nullable;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.KeybindSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.module.setting.Setting;
public class Module {
   public static final int NO_KEY = -1;
   private final String id;
   private final String name;
   private final String description;
   private final String icon;
   private final ModuleCategory category;
   private final List<Setting<?>> settings = new ArrayList<>();
   private final Map<Setting<?>, String> sections = new IdentityHashMap<>();
   @Nullable
   private String pendingSection;
   private final boolean toggleable;
   private final boolean inEdition;
   private boolean enabled;
   private boolean onByDefault;
   private boolean previewing;
   private int key = -1;

   public Module(String id, String name, String description, String icon, ModuleCategory category) {
      this(id, name, description, icon, category, true);
   }

   protected Module(String id, String name, String description, String icon, ModuleCategory category, boolean toggleable) {
      this.id = id;
      this.name = name;
      this.description = description;
      this.icon = icon;
      this.category = EditionGate.placed(category);
      this.toggleable = toggleable;
      this.inEdition = EditionGate.allows(id);
   }

   public final String id() {
      return this.id;
   }

   public final String name() {
      return this.name;
   }

   public final String description() {
      return this.description;
   }

   public final String icon() {
      return this.icon;
   }

   public final ModuleCategory category() {
      return this.category;
   }

   public final boolean toggleable() {
      return this.toggleable;
   }

   public final boolean enabled() {
      return this.toggleable && this.inEdition && (this.enabled || this.previewing) && AccessGate.allows();
   }

   public final boolean switchedOn() {
      return this.toggleable && this.enabled;
   }

   public final void setEnabled(boolean enabled) {
      if (this.toggleable && this.enabled != enabled) {
         boolean otherEnabled = this.enabled();
         this.enabled = enabled;
         this.changed(otherEnabled);
      }
   }

   public final void setPreviewing(boolean previewing) {
      if (this.toggleable && this.previewing != previewing) {
         boolean enabled = this.enabled();
         this.previewing = previewing;
         this.changed(enabled);
      }
   }

   public final void licenceChanged(boolean enabled) {
      this.changed(enabled);
   }

   private void changed(boolean enabled) {
      if (this.enabled() != enabled) {
         if (this.enabled()) {
            this.onEnable();
         } else {
            this.onDisable();
         }
      }
   }

   public final void toggle() {
      this.setEnabled(!this.enabled);
   }

   public final int key() {
      return this.key;
   }

   public boolean keybindToggles() {
      return true;
   }

   @Nullable
   public StudioPanel studio() {
      return null;
   }

   public final void setKey(int key) {
      this.key = key;
   }

   public final List<Setting<?>> settings() {
      return Collections.unmodifiableList(this.settings);
   }

   @Nullable
   public final Setting<?> setting(String text) {
      for (Setting setting : this.settings) {
         if (setting.id().equals(text)) {
            return setting;
         }
      }

      return null;
   }

   @Nullable
   public final String sectionBefore(Setting<?> setting) {
      return this.sections.get(setting);
   }

   protected final void enabledByDefault() {
      this.enabled = true;
      this.onByDefault = true;
   }

   public final boolean onByDefault() {
      return this.onByDefault;
   }

   protected void onEnable() {
   }

   protected void onDisable() {
   }

   protected <S extends Setting<?>> S add(S add) {
      this.settings.add(add);
      if (this.pendingSection != null) {
         this.sections.put(add, this.pendingSection);
         this.pendingSection = null;
      }

      return add;
   }

   protected final Module section(String pendingSection) {
      this.pendingSection = pendingSection;
      return this;
   }

   public BooleanSetting bool(String id, String title, @Nullable String description, boolean defaultValue) {
      return this.add(new BooleanSetting(id, title, description, defaultValue));
   }

   public NumberSetting number(String id, String name, @Nullable String description, double x, double min, double max, double step, NumberSetting.NumberFormat numberFormat) {
      return this.add(new NumberSetting(id, name, description, x, min, max, step, numberFormat));
   }

   public ModeSetting mode(String id, String name, @Nullable String description, String defaultValue, String... entries) {
      return this.add(new ModeSetting(id, name, description, defaultValue, List.of(entries)));
   }

   public ColorSetting color(String id, String name, @Nullable String description, int defaultValue, boolean alpha) {
      return this.add(new ColorSetting(id, name, description, defaultValue, alpha));
   }

   public KeybindSetting keybind(String id, String name, @Nullable String description) {
      return this.add(new KeybindSetting(id, name, description));
   }
}
