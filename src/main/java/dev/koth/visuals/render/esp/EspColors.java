package dev.koth.visuals.render.esp;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.render.ColorUtil;

public final class EspColors {
   public static final String BY_TYPE = "By type";
   private static final float MIN_LIGHTNESS = 0.5F;

   private EspColors() {
   }

   public static String[] modes() {
      String[] names = Palette.names();
      String[] modes = new String[names.length + 1];
      modes[0] = "By type";
      System.arraycopy(names, 0, modes, 1, names.length);
      return modes;
   }

   public static int of(ModeSetting colours, ColorSetting color, int otherColor, int rawId) {
      if (colours.is("By type")) {
         return readable(otherColor);
      } else {
         Palette resolve = Palette.resolve(colours.get(), color.argb());
         return 0xFF000000 | along(resolve, fraction(rawId * 0.381966F));
      }
   }

   public static int readable(int color) {
      int readable = 0xFF000000 | color;
      if (ClientBridge.tagStyleLightness(readable) >= 0.5F) {
         return readable;
      } else {
         int tagStyleReadable = ClientBridge.tagStyleReadable(readable, ClientBridge.themeTint(-592897));
         return ClientBridge.tagStyleLightness(tagStyleReadable) >= 0.5F ? tagStyleReadable : ColorUtil.lerp(tagStyleReadable, ClientBridge.themeTint(-1449217), 0.35F);
      }
   }

   static int along(Palette resolve, float fraction) {
      return fraction < 0.5F
         ? ColorUtil.lerp(0xFF000000 | resolve.first, 0xFF000000 | resolve.second, fraction * 2.0F) & 16777215
         : ColorUtil.lerp(0xFF000000 | resolve.second, 0xFF000000 | resolve.accent, (fraction - 0.5F) * 2.0F) & 16777215;
   }

   private static float fraction(float rawId) {
      return rawId - (float)Math.floor(rawId);
   }
}
