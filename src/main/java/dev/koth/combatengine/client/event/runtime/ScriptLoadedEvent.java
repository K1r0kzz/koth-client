package dev.koth.combatengine.client.event.runtime;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.runtime.ScriptFeature;

public class ScriptLoadedEvent extends Event {
   private final ScriptFeature Module;
   private final String scriptName;

   public ScriptLoadedEvent(ScriptFeature Module, String scriptName) {
      this.Module = Module;
      this.scriptName = scriptName;
   }

   public ScriptFeature getFeature() {
      return this.Module;
   }

   public String getScriptName() {
      return this.scriptName;
   }
}
