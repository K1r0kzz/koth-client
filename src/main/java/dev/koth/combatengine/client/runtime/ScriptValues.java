package dev.koth.combatengine.client.runtime;

import org.mozilla.javascript.Undefined;

public final class ScriptValues {
   private ScriptValues() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   public static boolean toBoolean(Object value) {
      if (value instanceof Boolean flag) {
         return flag;
      } else if (value instanceof Number number) {
         return number.doubleValue() != 0.0;
      } else {
         return value instanceof String text ? !text.isEmpty() : value != null && value != Undefined.instance;
      }
   }
}
