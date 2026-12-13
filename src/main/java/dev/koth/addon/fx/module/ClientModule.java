package dev.koth.addon.fx.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import dev.koth.addon.fx.event.Event;
import dev.koth.addon.fx.event.EventBus;
import dev.koth.addon.fx.event.EventPriority;
import dev.koth.addon.fx.event.EventType;
import dev.koth.addon.fx.event.ListenerHandle;
import dev.koth.addon.fx.event.Stage;
import dev.koth.addon.fx.module.setting.Setting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Base of the ported KothVisuals modules (same lifecycle as KothVisuals's ClientModule): switching on registers
 * the module's listeners on the event bus and calls onEnable; switching off calls onDisable and drops them.
 * KOTH decides when it is on; the HUD and keybind parts of KothVisuals's module were left out.
 */
public class ClientModule {
   private static final Logger LOGGER = LoggerFactory.getLogger("KOTH/Time");
   private final String id;
   private final String name;
   private final String description;
   private final ModuleCategory category;
   private boolean enabled, enabling, disabling, disableRequested, busRegistered;
   private final List<Setting> settings = new ArrayList<>();
   private final List<Setting> settingsView = Collections.unmodifiableList(this.settings);
   private final List<ListenerHandle<?>> ownedListeners = new ArrayList<>();

   protected ClientModule(String name, String description, ModuleCategory category) {
      this(name.toLowerCase(java.util.Locale.ROOT).replace(' ', '-'), name, description, category);
   }

   protected ClientModule(String id, String name, String description, ModuleCategory category) {
      this.id = id;
      this.name = name;
      this.description = description;
      this.category = Objects.requireNonNull(category, "category");
   }

   protected final <S extends Setting> S addSetting(S setting) { return this.addSetting(setting.name(), setting); }

   protected final <S extends Setting> S addSetting(String id, S setting) {
      setting.bindId(id);
      setting.onChange(ModuleRevision.CHANGED);
      this.settings.add(setting);
      ModuleRevision.changed();
      return setting;
   }

   public final String id() { return this.id; }
   public final String name() { return this.name; }
   public final String description() { return this.description; }
   public final ModuleCategory category() { return this.category; }
   public final List<Setting> settings() { return this.settingsView; }
   public boolean isAction() { return false; }
   public boolean persistEnabled() { return true; }
   public boolean enabledByDefault() { return false; }
   public boolean inConfigs() { return true; }

   private dev.koth.addon.fx.module.setting.BooleanSetting notifications;
   /** Adds the module's "Notifications" switch (chat messages from the module). */
   protected final dev.koth.addon.fx.module.setting.BooleanSetting usesNotifications() {
      if (this.notifications == null) this.notifications = this.addSetting("notifications", new dev.koth.addon.fx.module.setting.BooleanSetting("Notifications", true));
      return this.notifications;
   }
   public final boolean notificationsOn() { return this.notifications == null || this.notifications.get(); }
   public int settingsVersion() { return 0; }
   public void migrateSettings(int savedVersion) {}
   public void onClick() {}
   /** Also true while the dashboard previews this module on its player (see KothShowcaseForce). */
   public final boolean isEnabled() { return this.enabled || dev.koth.ui.KothShowcaseForce.forced(this); }

   /** Called by KOTH; modules that switch themselves off go through {@link #requestDisable}. */
   public final void setEnabled(boolean value) {
      if (this.enabled == value || this.disabling) return;
      this.enabled = value;
      ModuleRevision.changed();
      if (value) {
         this.enabling = true;
         this.disableRequested = false;
         try {
            this.busRegistered = EventBus.INSTANCE.register(this) > 0;
            this.onEnable();
            this.enabling = false;
            if (this.disableRequested) { this.disableRequested = false; this.setEnabled(false); }
         } catch (Throwable failure) {
            this.enabling = false;
            this.disableRequested = false;
            try { this.setEnabled(false); } catch (Throwable ignored) {}
            LOGGER.error("Failed to enable '{}'", this.name, failure);
         }
      } else {
         this.disabling = true;
         try {
            this.onDisable();
         } catch (RuntimeException failure) {
            LOGGER.error("Failed to disable '{}'", this.name, failure);
         } finally {
            this.ownedListeners.forEach(ListenerHandle::unregister);
            this.ownedListeners.clear();
            if (this.busRegistered) { this.busRegistered = false; EventBus.INSTANCE.unregister(this); }
            this.disabling = false;
         }
      }
      dev.koth.addon.fx.KothFxVisuals.switched(this, this.enabled);
   }

   public final void toggle() { this.setEnabled(!this.enabled); }

   protected final void requestDisable() {
      if (this.enabling) this.disableRequested = true;
      else this.setEnabled(false);
   }

   protected void onEnable() {}
   protected void onDisable() {}

   protected <E extends Event> void on(EventType<E> type, Consumer<E> callback) { this.on(type, Stage.PRE, EventPriority.NORMAL, callback); }
   protected <E extends Event> void on(EventType<E> type, Stage stage, Consumer<E> callback) { this.on(type, stage, EventPriority.NORMAL, callback); }
   protected <E extends Event> void on(EventType<E> type, Stage stage, EventPriority priority, Consumer<E> callback) {
      if (!this.enabled) throw new IllegalStateException("Cannot register a listener on disabled module: " + this.name);
      this.ownedListeners.add(type.listen(this, stage, priority, callback));
   }
}
