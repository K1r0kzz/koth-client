package dev.koth.combatengine.client.runtime;

import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.runtime.api.SettingApi;
import dev.koth.combatengine.client.settings.Setting;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.Scriptable;

public final class ScriptDefinitionParser {
   private ScriptDefinitionParser() {
   }

   public static ScriptDefinition parse(Scriptable scope, String id) {
      NativeObject script = readScript(scope, id);
      if (script == null) {
         return null;
      } else {
         ModuleCategory moduleCategory = parseCategory(id, ScriptProperties.string(script, "ModuleCategory", "UTILITY"));
         if (moduleCategory == null) {
            return null;
         } else {
            Scriptable events = ScriptProperties.object(script, "events");
            return new ScriptDefinition(
               id,
               ScriptProperties.string(script, "name", id),
               ScriptProperties.string(script, "description", ""),
               moduleCategory,
               InputKey.parse(ScriptProperties.string(script, "key", "")),
               readSettings(ScriptProperties.object(script, "settings")),
               readEvents(events, id),
               ScriptProperties.function(events, "enable"),
               ScriptProperties.function(events, "disable"),
               scope,
               script
            );
         }
      }
   }

   private static NativeObject readScript(Scriptable scope, String id) {
      if (scope.get("script", scope) instanceof NativeObject script) {
         return script;
      } else {
         ScriptErrorReporter.report(ScriptEngine.LOGGER, id, "must define a 'script' object");
         return null;
      }
   }

   private static List<Setting> readSettings(Scriptable object) {
      List<Setting> settings = new ArrayList<>();
      if (object == null) {
         return settings;
      } else {
         for (Object id : object.getIds()) {
            if (ScriptProperties.property(object, id) instanceof SettingApi wrapper) {
               settings.add(wrapper.getSetting());
            }
         }

         return settings;
      }
   }

   private static Map<String, Function> readEvents(Scriptable events, String id) {
      Map<String, Function> callbacks = new LinkedHashMap<>();
      if (events == null) {
         return callbacks;
      } else {
         for (Object eventId : events.getIds()) {
            String name = String.valueOf(eventId);
            if (ScriptProperties.property(events, eventId) instanceof Function callback) {
               if (ScriptCallbacks.eventNames().contains(name)) {
                  callbacks.put(name, callback);
               } else if (!name.equals("enable") && !name.equals("disable")) {
                  ScriptEngine.LOGGER.warn("[{}] unknown event '{}' ignored", id, name);
               }
            }
         }

         return callbacks;
      }
   }

   private static ModuleCategory parseCategory(String id, String name) {
      String var2 = name.toUpperCase();

      return switch (var2) {
         case "COMBAT" -> ModuleCategory.COMBAT;
         case "MOVEMENT" -> ModuleCategory.MOVEMENT;
         case "RENDER" -> ModuleCategory.RENDER;
         case "WORLD" -> ModuleCategory.WORLD;
         case "UTILITY" -> ModuleCategory.UTILITY;
         default -> {
            ScriptErrorReporter.report(ScriptEngine.LOGGER, id, "unknown ModuleCategory '" + name + "'");
            yield null;
         }
      };
   }
}
