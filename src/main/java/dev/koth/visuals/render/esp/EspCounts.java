package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.ModuleManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;

/** What each ESP shows right now, for the ESP card of the HUD. */
public final class EspCounts {
   /** {@code nearest} is in blocks, or -1 when nothing is shown. */
   public record Count(String name, int shown, double nearest) {
   }

   private EspCounts() {
   }

   public static List<Count> read(MinecraftClient client) {
      List<Count> counts = new ArrayList<>(4);
      if (ModuleManager.PLAYER_ESP.enabled()) {
         counts.add(count("Players", PlayerEspRenderer.shown()));
      }

      if (ModuleManager.STORAGE_ESP.enabled()) {
         counts.add(count("Storage", StorageEspRenderer.shown()));
      }

      if (ModuleManager.BLOCK_ESP.enabled()) {
         counts.add(count("Blocks", BlockEspRenderer.shown()));
      }

      if (ModuleManager.BLOCK_ENTITY_DEBUG.enabled()) {
         counts.add(count("Block entities", BlockEntityDebugRenderer.shown()));
      }

      return counts;
   }

   private static Count count(String name, List<EspMark> marks) {
      double nearest = -1.0;
      for (EspMark mark : marks) {
         if (nearest < 0.0 || mark.distance < nearest) {
            nearest = mark.distance;
         }
      }

      return new Count(name, marks.size(), nearest);
   }
}
