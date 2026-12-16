package dev.koth.combatengine.client.runtime;

import org.mozilla.javascript.Function;
import org.mozilla.javascript.Scriptable;

public final class ScriptProperties {
   private ScriptProperties() {
   }

   public static Function function(Scriptable object, String name) {
      if (object == null) {
         return null;
      } else {
         return object.get(name, object) instanceof Function function ? function : null;
      }
   }

   public static Object property(Scriptable object, Object id) {
      return id instanceof Number number ? object.get(number.intValue(), object) : object.get(String.valueOf(id), object);
   }

   public static Scriptable object(Scriptable object, String name) {
      return object.get(name, object) instanceof Scriptable scriptable ? scriptable : null;
   }

   public static String string(Scriptable object, String name, String fallback) {
      return object.get(name, object) instanceof String text ? text : fallback;
   }

   public static int integer(Scriptable object, String name, int fallback) {
      return object.get(name, object) instanceof Number number ? number.intValue() : fallback;
   }
}
