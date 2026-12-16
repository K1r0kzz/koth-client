package dev.koth.bots;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads the bots' own state. The bots live in the module engine (only on the runtime classpath), so their fields are
 * read by name; anything missing reads as the given fallback and never throws.
 */
public final class Peek {
  private static final Object MISSING = new Object();
  private static final Map<String, Object> FIELDS = new ConcurrentHashMap<>();
  private static final Map<String, Object> METHODS = new ConcurrentHashMap<>();

  private Peek() {}

  public static Object get(Object owner, String name) {
    if (owner == null) return null;
    Object field = FIELDS.computeIfAbsent(owner.getClass().getName() + "#" + name, key -> find(owner.getClass(), name));
    if (field == MISSING) return null;
    try {
      return ((Field) field).get(owner);
    } catch (ReflectiveOperationException | RuntimeException error) {
      return null;
    }
  }

  private static Object find(Class<?> type, String name) {
    for (Class<?> at = type; at != null && at != Object.class; at = at.getSuperclass()) {
      try {
        Field field = at.getDeclaredField(name);
        field.setAccessible(true);
        return field;
      } catch (ReflectiveOperationException | RuntimeException ignored) {
        // Look in the parent class.
      }
    }
    return MISSING;
  }

  /** Calls a method (public or private) by name and argument count; null if it is missing or fails. */
  public static Object call(Object owner, String name, Object... args) {
    if (owner == null) return null;
    Object method = METHODS.computeIfAbsent(owner.getClass().getName() + "#" + name + "/" + args.length, key -> findMethod(owner.getClass(), name, args.length));
    if (method == MISSING) return null;
    try {
      return ((Method) method).invoke(owner, args);
    } catch (ReflectiveOperationException | RuntimeException error) {
      return null;
    }
  }

  private static Object findMethod(Class<?> type, String name, int count) {
    for (Class<?> at = type; at != null && at != Object.class; at = at.getSuperclass()) {
      for (Method method : at.getDeclaredMethods()) {
        if (!method.getName().equals(name) || method.getParameterCount() != count) continue;
        try {
          method.setAccessible(true);
          return method;
        } catch (RuntimeException ignored) {
          return MISSING;
        }
      }
    }
    return MISSING;
  }

  public static int integer(Object owner, String name, int fallback) {
    return get(owner, name) instanceof Number number ? number.intValue() : fallback;
  }

  static long whole(Object owner, String name, long fallback) {
    return get(owner, name) instanceof Number number ? number.longValue() : fallback;
  }

  static double decimal(Object owner, String name, double fallback) {
    return get(owner, name) instanceof Number number ? number.doubleValue() : fallback;
  }

  static boolean flag(Object owner, String name) {
    return get(owner, name) instanceof Boolean value && value;
  }

  static String text(Object owner, String name) {
    Object value = get(owner, name);
    return value == null ? null : value.toString();
  }

  /** Number read from one of the bot's settings (a field holding an engine setting). */
  public static double setting(Object owner, String name, double fallback) {
    Object value = call(get(owner, name), "getJsonValue");
    try {
      if (value instanceof com.google.gson.JsonElement json && json.isJsonPrimitive()) return json.getAsDouble();
    } catch (RuntimeException ignored) {
      // Not a number.
    }
    return fallback;
  }

  /** On/off read from one of the bot's settings. */
  public static boolean settingOn(Object owner, String name, boolean fallback) {
    Object value = call(get(owner, name), "getJsonValue");
    try {
      if (value instanceof com.google.gson.JsonElement json && json.isJsonPrimitive()) return json.getAsBoolean();
    } catch (RuntimeException ignored) {
      // Not a boolean.
    }
    return fallback;
  }

  /** Record component or accessor of a value (records keep their fields under the same names). */
  static Object part(Object record, String name) {
    Object value = call(record, name);
    return value != null ? value : get(record, name);
  }

  /** "FLYING_TO_TARGET" -> "Flying to target". */
  static String pretty(Object state) {
    if (state == null) return null;
    String raw = state instanceof Enum<?> e ? e.name() : state.toString();
    if (raw.isBlank()) return null;
    String spaced = raw.replace('_', ' ').replaceAll("([a-z])([A-Z])", "$1 $2").trim().toLowerCase(Locale.ROOT);
    return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
  }
}
