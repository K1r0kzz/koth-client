package dev.koth.engine.utils.visualfx;

import dev.koth.engine.categories.visuals.VisualQualityModule;
import dev.koth.engine.core.ModuleRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

public final class VisualQuality {
   private static double adaptive = 1.0;

   public static void init() {
      ClientTickEvents.END_CLIENT_TICK.register(VisualQuality::tick);
   }

   private static VisualQualityModule settings() {
      return (VisualQualityModule)ModuleRegistry.getModule(VisualQualityModule.class);
   }

   private static void tick(MinecraftClient client) {
      VisualQualityModule s = settings();
      double goal = 1.0;
      if (s != null && s.isEnabled() && s.adaptive()) {
         goal = adaptiveGoal(client.getCurrentFps(), s.target(), (Integer)client.options.getMaxFps().getValue());
      }

      adaptive = adaptive + (goal - adaptive) * 0.08;
   }

   public static double adaptiveGoal(int fps, double target, int limit) {
      if (limit > 0 && limit < 260) {
         target = Math.min(target, (double)limit);
      }

      return fps <= 0 ? 1.0 : Math.max(0.2, Math.min(1.0, fps / Math.max(1.0, target)));
   }

   public static double factor() {
      VisualQualityModule s = settings();
      if (s != null && s.isEnabled()) {
         String var3 = s.quality();

         double base = switch (var3) {
            case "LOW" -> 0.25;
            case "MEDIUM" -> 0.5;
            case "ULTRA" -> 1.5;
            default -> 1.0;
         };
         return base * adaptive * (s.performanceMode() ? 0.5 : 1.0);
      } else {
         return 1.0;
      }
   }

   public static double glow() {
      VisualQualityModule s = settings();
      return s == null || !s.isEnabled() || !s.reducedBloom() && !s.performanceMode() ? Math.min(1.0, factor()) : 0.0;
   }

   public static int entityCap() {
      VisualQualityModule s = settings();
      return Math.max(8, (int)((s != null && s.isEnabled() ? s.entityCap() : 128) * Math.min(1.0, factor())));
   }

   private VisualQuality() {
   }
}
