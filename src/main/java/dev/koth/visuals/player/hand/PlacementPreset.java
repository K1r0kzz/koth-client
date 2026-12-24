package dev.koth.visuals.player.hand;

import java.util.List;
import dev.koth.visuals.annotations.Nullable;

public final class PlacementPreset {
   public static final String VANILLA = "Vanilla";
   public static final String LOW = "Low";
   public static final String COMPACT = "Compact";
   public static final String WIDE = "Wide";
   public static final String CENTRED = "Centred";
   public static final String CUSTOM = "Custom";
   public static final List<PlacementPreset.Preset> ALL = List.of(
      new PlacementPreset.Preset("Vanilla", "Where Minecraft puts it", "rotate-ccw", new double[]{0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0}),
      new PlacementPreset.Preset("Low", "Lower, so more of the world shows", "arrow-down-to-line", new double[]{0.03, -0.12, 0.02, 4.0, 0.0, 0.0, 1.0}),
      new PlacementPreset.Preset("Compact", "Smaller and tucked into the corner", "minimize-2", new double[]{0.05, -0.05, 0.02, 0.0, 0.0, 0.0, 0.8}),
      new PlacementPreset.Preset("Wide", "Further out to the side", "move-horizontal", new double[]{0.14, -0.03, 0.0, 0.0, 6.0, 0.0, 1.0}),
      new PlacementPreset.Preset("Centred", "In front of you, near the crosshair", "crosshair", new double[]{-0.34, -0.02, -0.04, 0.0, -8.0, 0.0, 0.9})
   );

   private PlacementPreset() {
   }

   static String[] names() {
      String[] names = new String[ALL.size() + 1];

      for (int i = 0; i < ALL.size(); i++) {
         names[i] = ALL.get(i).name();
      }

      names[ALL.size()] = "Custom";
      return names;
   }

   @Nullable
   public static PlacementPreset.Preset byName(String name) {
      for (PlacementPreset.Preset preset : ALL) {
         if (preset.name().equals(name)) {
            return preset;
         }
      }

      return null;
   }

   public record Preset(String name, String description, String icon, double[] values) {
   }
}
