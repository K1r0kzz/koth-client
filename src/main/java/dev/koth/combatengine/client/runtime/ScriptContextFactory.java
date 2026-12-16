package dev.koth.combatengine.client.runtime;

import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextFactory;

public final class ScriptContextFactory extends ContextFactory {
   protected Context makeContext() {
      Context context = super.makeContext();
      context.setOptimizationLevel(9);
      context.setLanguageVersion(200);
      return context;
   }
}
