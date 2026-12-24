package dev.koth.visuals.module.impl.client;

import dev.koth.visuals.loader.api.winter.ClientBridge;

import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.setting.NumberSetting;
public final class InterfaceSettings extends Module {
   public static final String LOGO_ORIGINAL = "Original";
   public static final String LOGO_ACCENT = "Accent";
   public static final String LOGO_CUSTOM = "Custom";
   public final ColorSetting accent = this.color("accent", "Accent colour", "One colour for the menu, the HUD and your effects", -4944641, false);
   public final BooleanSetting followMusic = this.bool("follow_music", "Follow the music", "Your colour takes on the cover of the song that plays", false);
   public final ModeSetting logo = this.mode(
      "logo", "Logo colour", "Its own purple, your accent, or one you pick", "Original", new String[]{"Original", "Accent", "Custom"}
   );
   public final ColorSetting logoColor = this.color("logo_color", "Colour", "The colour the dog takes on", -4944641, false);
   public final ModeSetting language = this.mode(
      "language", "Language", "Auto follows the language of Minecraft", "Auto", new String[]{"Auto", "English", "Русский"}
   );
   public final NumberSetting scale = this.number(
      "scale", "Interface scale", "Size of everything in the KOTH menu", 1.0, 0.8, 1.25, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting blur = this.bool("blur", "Background blur", "Frosted glass over the game behind the menu", true);
   public final NumberSetting dim = this.number(
      "dim", "Background dim", "How much the game darkens behind the menu", 0.45, 0.2, 0.85, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting stars = this.bool("stars", "Starfield", "Twinkling stars around the orbit", true);
   public final BooleanSetting hoverSee = this.bool(
      "hover_see", "Hover to see", "Rest the pointer on a world visual in the menu to see your world with it", true
   );
   public final BooleanSetting pause = this.bool("pause", "Pause singleplayer", "Pause the game while the menu is open", false);

   public InterfaceSettings() {
      super("interface", "Interface", "Your colour, language, scale and the look of the menu", "monitor", ModuleCategory.CLIENT, false);
      ClientBridge.translationsBind(this.language::get);
      this.logoColor.visibleWhen(() -> this.logo.is("Custom"));
   }
}
