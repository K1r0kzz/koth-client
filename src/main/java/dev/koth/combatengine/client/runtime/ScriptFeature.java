package dev.koth.combatengine.client.runtime;

import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleInfo;
import org.mozilla.javascript.Function;

public class ScriptFeature extends Module {
   private final ScriptDefinition definition;
   private final ScriptEngine engine;
   private final ScriptCallbacks callbacks;

   public ScriptFeature(ScriptDefinition definition, ScriptEngine engine) {
      super(new ModuleInfo(definition.name(), definition.description(), definition.moduleCategory(), definition.key()));
      this.definition = definition;
      this.engine = engine;
      this.callbacks = new ScriptCallbacks(engine, definition);
   }

   @Override
   public void initSettings() {
      this.settings.clear();
      this.settings.addAll(this.definition.settings());
   }

   @Override
   public void onEnable() {
      super.onEnable();
      this.callbacks.register();
      this.invokeHook("enable", this.definition.onEnable());
   }

   @Override
   public void onDisable() {
      this.invokeHook("disable", this.definition.onDisable());
      this.callbacks.unregister();
      super.onDisable();
   }

   public String getScriptId() {
      return this.definition.id();
   }

   private void invokeHook(String name, Function hook) {
      if (hook != null) {
         try {
            this.engine.call(hook, this.definition.scope(), this.definition.scriptObject(), new Object[0]);
         } catch (Exception var4) {
            ScriptErrorReporter.report(ScriptEngine.LOGGER, this.definition.id(), "'" + name + "' hook", var4);
         }
      }
   }
}
