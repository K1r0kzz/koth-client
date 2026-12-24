package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.KothBase;
import java.util.List;
import net.minecraft.util.Identifier;

public final class KarambitCamos {
   public static final List<KarambitCamos.Skin> ALL = List.of(
      new KarambitCamos.Skin("Stonewash", "original", 0.45F, -2499356, new int[]{-14802906, -11578789, -4604730}, false),
      new KarambitCamos.Skin("Fade", "fade", 1.0F, -6412, new int[]{-11430, -1028184, -10799927}, false),
      new KarambitCamos.Skin("Ruby", "ruby", 1.0F, -15668, new int[]{-14024184, -2091458, -34158}, false),
      new KarambitCamos.Skin("Sapphire", "sapphire", 1.0F, -3876609, new int[]{-16578000, -14921760, -8408833}, false),
      new KarambitCamos.Skin("Emerald", "emerald", 1.0F, -3866654, new int[]{-16702443, -15615899, -8519744}, false),
      new KarambitCamos.Skin("Tiger Tooth", "tiger_tooth", 0.9F, -5704, new int[]{-14019066, -1007078, -11414}, false),
      new KarambitCamos.Skin("Marble Fade", "marble_fade", 1.0F, -2842, new int[]{-3665874, -11716, -13669377}, false),
      new KarambitCamos.Skin("Crimson Web", "crimson_web", 0.5F, -12076, new int[]{-16121084, -7468265, -2608065}, false),
      new KarambitCamos.Skin("Case Hardened", "case_hardened", 0.85F, -1643265, new int[]{-14856232, -4604732, -2054086}, false),
      new KarambitCamos.Skin("Damascus", "damascus", 0.85F, -1117962, new int[]{-12828857, -7697002, -2828579}, false),
      new KarambitCamos.Skin("Night", "night", 0.35F, -3617059, new int[]{-15921387, -14276043, -6380624}, false),
      new KarambitCamos.Skin("Ultraviolet", "ultraviolet", 0.45F, -1911553, new int[]{-14871512, -11916676, -4737852}, false),
      new KarambitCamos.Skin("Lilac Pearl", "lilac_pearl", 0.9F, -1, new int[]{-4678680, -1450504, -2066}, false),
      new KarambitCamos.Skin("Accent", "accent", 0.9F, -1, new int[]{-1, -1, -1}, true)
   );

   private KarambitCamos() {
   }

   public static KarambitCamos.Skin of(String camo) {
      for (KarambitCamos.Skin skin : ALL) {
         if (skin.name.equals(camo)) {
            return skin;
         }
      }

      return ALL.getFirst();
   }

   public static List<String> names() {
      return ALL.stream().map(KarambitCamos.Skin::name).toList();
   }

   public record Skin(String name, String file, float shine, int glow, int[] swatch, boolean accent) {
      public Identifier texture() {
         return KothBase.id("textures/knives/karambit/" + this.file + ".png");
      }
   }
}
