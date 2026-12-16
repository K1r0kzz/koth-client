package dev.koth.module;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.MinecraftClient;
import org.slf4j.LoggerFactory;

/** Binds Target ESP to its original support runtime. Predict Double Hand is owned by the Pvp port. */
public final class KothImportedModules {
    public static final String PREDICT = "Predict Double Hand";
    public static final String TARGET = "Target ESP";
    private static final Map<String, Module> modules = new LinkedHashMap<>();
    private static Field externalRendererActive;
    private static boolean targetEnabled;

    private KothImportedModules() {}

    public static void discover() {
        if (!FabricLoader.getInstance().isModLoaded("kothcombat")) return;
        try {
            var combat = FabricLoader.getInstance().getModContainer("kothcombat");
            var parent = combat.flatMap(ModContainer::getContainingMod);
            // Bundled: nested in the engine (old release jar) or compiled into KOTH itself (one-src build, "provides").
            boolean bundled = parent.isPresent() && parent.get().getMetadata().getId().equals("kothengine")
                || combat.isPresent() && !combat.get().getMetadata().getId().equals("kothcombat");
            if (bundled) {
                externalRendererActive = Class.forName("dev.koth.combatengine.client.KothCombatClient")
                    .getField("externalRendererActive");
            }
            var manager = Class.forName("dev.koth.combatengine.client.modules.ModuleManager");
            for (Object instance : (Iterable<?>) manager.getMethod("allFeatures").invoke(null)) {
                if (instance.getClass().getSimpleName().equals("TotemHand")) {
                    instance.getClass().getMethod("setEnabled",boolean.class).invoke(instance,false);
                    continue;
                }
                String name = switch (instance.getClass().getSimpleName()) {
                    case "TargetESP" -> TARGET;
                    default -> null;
                };
                if (name != null) modules.put(name, new Module(instance, name.equals(PREDICT)));
            }
        } catch (ReflectiveOperationException | LinkageError failure) {
            LoggerFactory.getLogger("KOTH").warn("Could not bind combat engine modules", failure);
        }
    }

    public static boolean has(String name) {
        return modules.containsKey(name);
    }

    public static boolean needsBackdrop() {
        if (externalRendererActive == null) return true;
        var client = MinecraftClient.getInstance();
        var screen = client == null ? null : client.currentScreen;
        if (screen != null && screen.getClass().getName().startsWith("dev.koth.combatengine.client.gui.")) return true;
        try {
            return externalRendererActive.getBoolean(null);
        } catch (IllegalAccessException failure) {
            return true;
        }
    }

    public static boolean needsWorldPass() {
        return targetEnabled || needsBackdrop();
    }

    public static void synchronize(KothSettings settings) {
        for (var entry : modules.entrySet()) {
            var state = settings.preferences.modules.get(entry.getKey());
            try {
                boolean enabled = entry.getValue().sync(state);
                if (entry.getKey().equals(TARGET)) targetEnabled = enabled;
            } catch (ReflectiveOperationException | RuntimeException failure) {
                if (!entry.getValue().reported) {
                    entry.getValue().reported = true;
                    LoggerFactory.getLogger("KOTH").warn("Could not update {}", entry.getKey(), failure);
                }
            }
        }
    }

    private static final class Module {
        private final Object instance;
        private final Method isEnabled;
        private final Method setEnabled;
        private final Map<String, Control> controls = new LinkedHashMap<>();
        private boolean reported;

        public Module(Object instance, boolean predictive) throws ReflectiveOperationException {
            this.instance = instance;
            Class<?> type = instance.getClass();
            isEnabled = type.getMethod("isEnabled");
            setEnabled = type.getMethod("setEnabled", boolean.class);
            for (Object option : (Iterable<?>) type.getField("settings").get(instance)) {
                Class<?> setting = option.getClass();
                String name = (String) setting.getMethod("getName").invoke(option);
                Method setter = switch (setting.getSimpleName()) {
                    case "BooleanSetting" -> setting.getMethod("setValue", boolean.class);
                    case "IntSetting" -> setting.getMethod("setValue", int.class);
                    case "ColorSetting" -> setting.getMethod("setArgb", int.class);
                    case "ChoiceSetting" -> setting.getMethod("setValue", CharSequence.class);
                    default -> null;
                };
                if (setter == null) continue;
                JsonPrimitive fallback = switch (setting.getSimpleName()) {
                    case "BooleanSetting" -> new JsonPrimitive(predictive && (name.equals("Predictive") || name.equals("Killable"))
                        || (boolean) setting.getMethod("getValue").invoke(option));
                    case "IntSetting" -> new JsonPrimitive((int) setting.getMethod("getValue").invoke(option));
                    case "ColorSetting" -> new JsonPrimitive(String.format(Locale.ROOT, "#%06X",
                        (int) setting.getMethod("getRgb").invoke(option)));
                    default -> new JsonPrimitive(setting.getMethod("getValue").invoke(option).toString());
                };
                controls.put(name, new Control(option, setter, fallback));
            }
        }

        public boolean sync(KothSettings.ModuleState state) throws ReflectiveOperationException {
            for (var option : controls.entrySet()) {
                var control = option.getValue();
                var value = state == null ? null : state.options.get(option.getKey());
                control.apply(value == null || !value.isJsonPrimitive() ? control.fallback : value);
            }
            boolean desired = state != null && state.enabled;
            boolean active = (boolean) isEnabled.invoke(instance);
            if (active == desired) return active;
            setEnabled.invoke(instance, desired);
            return (boolean) isEnabled.invoke(instance);
        }
    }

    private static final class Control {
        private final Object target;
        private final Method setter;
        private final JsonPrimitive fallback;
        private JsonElement last;

        public Control(Object target, Method setter, JsonPrimitive fallback) {
            this.target = target;
            this.setter = setter;
            this.fallback = fallback;
        }

        public void apply(JsonElement value) throws ReflectiveOperationException {
            if (value.equals(last)) return;
            Class<?> argument = setter.getParameterTypes()[0];
            Object converted;
            if (argument == boolean.class) converted = value.getAsBoolean();
            else if (setter.getName().equals("setArgb")) {
                String hex = value.getAsString();
                if (!hex.matches("#[0-9a-fA-F]{6}")) return;
                converted = 0xc8000000 | Integer.parseInt(hex.substring(1), 16);
            } else if (argument == int.class) converted = value.getAsInt();
            else converted = value.getAsString();
            setter.invoke(target, converted);
            last = value;
        }
    }
}
