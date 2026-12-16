package dev.koth.combatengine.client.runtime;

import dev.koth.combatengine.client.runtime.api.ChatApi;
import dev.koth.combatengine.client.runtime.api.ConsoleApi;
import dev.koth.combatengine.client.runtime.api.MinecraftApi;
import dev.koth.combatengine.client.runtime.api.SettingApi;
import dev.koth.combatengine.client.runtime.api.SettingsApi;
import java.util.Set;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ScriptEngine {
   public static final Logger LOGGER = LoggerFactory.getLogger("kothcombat/script");
   private static final String[] LISTED_PACKAGE_PREFIXES = new String[]{
      "dev.koth.combatengine.client.script.api.",
      "dev.koth.combatengine.client.event.impl.",
      "dev.koth.combatengine.client.draw2d.",
      "dev.koth.combatengine.client.draw3d."
   };
   private static final Set<String> LISTED_CLASSES = Set.of(
      "java.lang.Object",
      "java.lang.String",
      "java.lang.CharSequence",
      "java.lang.Number",
      "java.lang.Boolean",
      "java.lang.Character",
      "java.lang.Byte",
      "java.lang.Short",
      "java.lang.Integer",
      "java.lang.Long",
      "java.lang.Float",
      "java.lang.Double"
   );
   private final RhinoScriptRuntime runtime;

   public ScriptEngine() {
      ScriptContextFactory factory = new ScriptContextFactory();
      ScriptableObject scope = (ScriptableObject)factory.call(context -> {
         ScriptableObject shared = context.initStandardObjects();
         RhinoScopes.defineApi(context, shared, ConsoleApi.class, "console");
         RhinoScopes.defineApi(context, shared, SettingsApi.class, "settings");
         FontsRegistrationCompatibility.reportFailure();
         RhinoScopes.defineApi(context, shared, ChatApi.class, "chat");
         RhinoScopes.defineApi(context, shared, MinecraftApi.class, "minecraft");
         ScriptableObject.putProperty(shared, "mc", ScriptableObject.getProperty(shared, "minecraft"));
         SettingApi.register(shared);
         return shared;
      });
      this.runtime = new RhinoScriptRuntime(
         factory, scope, (sourceName, exception) -> ScriptErrorReporter.report(LOGGER, sourceName, "threw during load", exception)
      );
   }

   public Scriptable run(String source, String sourceName) {
      return this.runtime.run(source, sourceName);
   }

   public Object call(Function function, Scriptable scope, Scriptable receiver, Object[] arguments) {
      return this.runtime.call(function, scope, receiver, arguments);
   }

   private static boolean isListedJavaClass(String className) {
      if (LISTED_CLASSES.contains(className)) {
         return true;
      } else {
         for (String prefix : LISTED_PACKAGE_PREFIXES) {
            if (className.startsWith(prefix)) {
               return true;
            }
         }

         return false;
      }
   }
}
