package dev.koth.engine.utils.visualfx;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Identifier;

public final class FootstepDesigns {
   public static final List<String> ORIGINAL = List.of("Frostprint", "Emberstep", "Sakura Steps", "Astral Dust", "Toxic Tracks", "Rose Chrome", "Ghost Paws");
   public static final String[] IDS = new String[]{"frostprint", "emberstep", "sakura_steps", "astral_dust", "toxic_tracks", "rose_chrome", "ghost_paws"};
   public static final List<FootstepDesigns.Imported> IMPORTED = List.of(
      new FootstepDesigns.Imported("Sneakers", "sneakers", true, 1.0F),
      new FootstepDesigns.Imported("Boots", "boots", true, 1.05F),
      new FootstepDesigns.Imported("Bare Feet", "bare_feet", true, 1.0F),
      new FootstepDesigns.Imported("Paws", "paws", false, 0.8F),
      new FootstepDesigns.Imported("Bunny", "bunny", false, 0.9F),
      new FootstepDesigns.Imported("Dino", "dino", true, 1.3F),
      new FootstepDesigns.Imported("Bird", "bird", false, 0.75F),
      new FootstepDesigns.Imported("Hearts", "hearts", false, 0.95F),
      new FootstepDesigns.Imported("Stars", "stars", false, 0.95F),
      new FootstepDesigns.Imported("Flames", "flames", true, 1.05F),
      new FootstepDesigns.Imported("Frost", "frost", true, 1.0F),
      new FootstepDesigns.Imported("Flowers", "flowers", true, 1.0F),
      new FootstepDesigns.Imported("Leaves", "leaves", true, 1.0F),
      new FootstepDesigns.Imported("Rainbow", "rainbow", true, 1.0F),
      new FootstepDesigns.Imported("Ghost", "ghost", true, 1.0F),
      new FootstepDesigns.Imported("Neon", "neon", true, 1.0F),
      new FootstepDesigns.Imported("Slime", "slime", true, 1.0F),
      new FootstepDesigns.Imported("Sparkle", "sparkle", true, 1.0F)
   );
   public static final List<String> ALL = ORIGINAL;
   private static final Map<String, FootstepDesigns.Imported> BY_NAME;
   private static final Identifier[] TEXTURES;

   public static FootstepDesigns.Imported imported(String name) {
      return BY_NAME.get(name);
   }

   public static boolean isImported(String name) {
      return imported(name) != null;
   }

   public static Identifier texture(String style, boolean left) {
      FootstepDesigns.Imported d = imported(style);
      return d == null
         ? TEXTURES[index(style)]
         : Identifier.of("kothvisuals", "textures/imported/footsteps/" + d.file + (!left && d.pair ? "_right" : "") + ".png");
   }

   public static int index(String style) {
      return Math.max(0, ALL.indexOf(style));
   }

   public static Identifier texture(String style) {
      return texture(style, true);
   }

   public static int frame(double age, double speed) {
      return Double.isFinite(age) && Double.isFinite(speed) ? Math.floorMod((int)Math.floor(age % 120.0 * 20.0 * speed + 1.0E-7), 24) : 0;
   }

   public static double opacity(double progress) {
      return Double.isFinite(progress) && !(progress <= 0.0) && !(progress >= 1.0)
         ? Math.min(1.0, progress * 25.0) * Math.min(1.0, (1.0 - progress) * 3.0)
         : 0.0;
   }

   private FootstepDesigns() {
   }

   static {
      HashMap<String, FootstepDesigns.Imported> designs = new HashMap<>();

      for (FootstepDesigns.Imported design : IMPORTED) {
         designs.put(design.name(), design);
      }

      BY_NAME = Collections.unmodifiableMap(designs);
      TEXTURES = Arrays.stream(IDS).map(s -> Identifier.of("kothvisuals", "textures/footsteps/" + s + ".png")).toArray(Identifier[]::new);
   }

   public record Imported(String name, String file, boolean pair, float size) {
   }
}
