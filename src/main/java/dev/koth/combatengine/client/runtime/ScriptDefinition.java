package dev.koth.combatengine.client.runtime;

import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.settings.Setting;
import java.util.List;
import java.util.Map;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;

public record ScriptDefinition(
   String id,
   String name,
   String description,
   ModuleCategory moduleCategory,
   InputKey key,
   List<Setting> settings,
   Map<String, Function> events,
   Function onEnable,
   Function onDisable,
   Scriptable scope,
   Scriptable scriptObject
) {
}
