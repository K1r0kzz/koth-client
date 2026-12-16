package dev.koth.engine.utils.visualfx;

import java.util.Arrays;
import net.minecraft.util.Identifier;

public final class MeteorArtwork {
   public static final String[] NAMES = new String[]{"star_head", "fireball", "wake", "fragment"};
   public static final int STAR = 0;
   public static final int FIREBALL = 1;
   public static final int WAKE = 2;
   public static final int FRAGMENT = 3;
   private static final Identifier[] TEXTURES = Arrays.stream(NAMES)
      .map(n -> Identifier.of("kothvisuals", "textures/meteors/" + n + ".png"))
      .toArray(Identifier[]::new);

   public static Identifier texture(int type) {
      return TEXTURES[type];
   }

   public static int frame(double seconds, long seed) {
      return !Double.isFinite(seconds) ? 0 : Math.floorMod((int)Math.floor(seconds % 120.0 * 20.0 + 1.0E-7) + Math.floorMod(seed, 24), 24);
   }

   public static float u(int frame, double x) {
      return (float)((frame % 6 + Math.clamp(x, 0.0, 1.0)) / 6.0);
   }

   public static float v(int frame, double y) {
      return (float)((frame / 6 + Math.clamp(y, 0.0, 1.0)) / 4.0);
   }

   private MeteorArtwork() {
   }
}
