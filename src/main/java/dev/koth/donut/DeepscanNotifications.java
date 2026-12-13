package dev.koth.donut;

import dev.koth.combat.Port;
import dev.koth.donut.module.ModuleManager;

/** Deepscan's messages, shown as normal KOTH notifications. */
public final class DeepscanNotifications {
  private static String last;
  private static long lastAt;

  private DeepscanNotifications() {}

  /** Deepscan switched on. KOTH already shows that the module is on, so nothing extra is said. */
  public static void update() {
    last = null;
  }

  /** A chunk was found. */
  public static void apply(int x, int z, int sources) {
    notice("Chunk found · X " + x + "  Z " + z + " · " + sources + (sources == 1 ? " source" : " sources"));
  }

  public static void apply(String title, String subtitle) {
    notice(subtitle == null || subtitle.isBlank() ? title : title + " · " + subtitle);
  }

  /** The route changed or Deepscan switched off: nothing to clear for KOTH notifications. */
  public static void update2() {}

  private static void notice(String message) {
    long now = System.currentTimeMillis();
    // The same message twice within a few seconds is shown once.
    if (message.equals(last) && now - lastAt < 4000L) return;
    last = message;
    lastAt = now;
    if (Port.host() != null) Port.host().notify(ModuleManager.INSTANCE.deepscanChunkFinderModule.name, message);
  }
}
