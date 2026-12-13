package dev.koth.donut;

import dev.koth.combat.Port;
import dev.koth.donut.module.ModuleManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** What the old-client code used from its main class, answered by KOTH. */
public final class ClientInitializer {
  public static final Logger logger = LoggerFactory.getLogger("KOTH Donut");
  private static final Notifications NOTIFICATIONS = new Notifications();
  private static final ThemeManager THEME = new ThemeManager();

  private ClientInitializer() {}

  public static ModuleManager getModuleManager() {
    return ModuleManager.INSTANCE;
  }

  public static Notifications getNotificationsHud() {
    return NOTIFICATIONS;
  }

  public static ThemeManager getThemeManager() {
    return THEME;
  }

  /** Toasts go through KOTH's notice. */
  public static final class Notifications {
    public void apply(String text) {
      if (Port.host() != null) Port.host().notify(ModuleManager.INSTANCE.susChunkFinderModule.name, text);
    }
  }

  public static final class ThemeManager {
    private final Palette palette = new Palette();

    public Palette getColorPalette() {
      return palette;
    }
  }

  /** Accent colour of the KOTH theme. */
  public static final class Palette {
    public int getCount() {
      return Port.host() == null ? 0xFF9B7BFF : Port.host().accent();
    }
  }
}
