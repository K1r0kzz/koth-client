package dev.koth.combatengine.client.runtime;

import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptRuntime;

public final class FontsRegistrationCompatibility {
   private FontsRegistrationCompatibility() {
   }

   public static void reportFailure() {
      try {
         throw Context.reportRuntimeError(ScriptRuntime.getMessageById("msg.bad.parms", new Object[]{"long", "addSchema"}));
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
