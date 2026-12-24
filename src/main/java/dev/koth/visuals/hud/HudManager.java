package dev.koth.visuals.hud;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.packages.client.crosshair.Crosshair;
import dev.koth.visuals.render.Renderer;
import java.util.List;

/** The HUD cards are KOTH's own (hud/pill); only the custom crosshair is still drawn in this layer. */
public final class HudManager {
   private static boolean failed;

   private HudManager() {
   }

   public static List<dev.koth.visuals.module.Module> elements() {
      return List.of();
   }

   public static void renderLayer() {
      if (failed) {
         return;
      }

      try {
         Crosshair.render();
         Renderer.get().flushHud();
      } catch (RuntimeException | LinkageError error) {
         failed = true;
         KothBase.LOGGER.error("The custom crosshair could not be drawn", error);
      }
   }

   public static boolean frontWanted() {
      return false;
   }
}
