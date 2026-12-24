package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.afterglow.MoteStyle;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.preview.PreviewStudio;
import dev.koth.visuals.gui.StudioPanel;
import dev.koth.visuals.annotations.Nullable;

public final class AfterglowModule extends Module {
   public static final String EVERYONE = "Everyone";
   public static final String PLAYERS_AND_MONSTERS = "Players & monsters";
   public static final String PLAYERS = "Players";
   public final ModeSetting style = this.mode("style", "Style", "The light they dissolve into", "Motes", MoteStyle.names());
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the light", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final ModeSetting who = this.mode("who", "Who", "Whose fall turns to light", "Everyone", new String[]{"Everyone", "Players & monsters", "Players"});
   public final BooleanSetting yours = this.bool("yours", "Only your kills", "Only what you defeat yourself dissolves", false);
   public final NumberSetting speed = this.number("speed", "Speed", "How fast they dissolve", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting amount = this.number("amount", "Light", "How much light they release", 1.0, 0.0, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting glow = this.number("glow", "Glow", "The burning edge and the light it sheds", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting fall = this.bool("fall", "Fall over", "Topple over as in vanilla while they dissolve", false);
   public final BooleanSetting sound = this.bool("sound", "Sound", "A soft shimmer where they dissolve", true);

   public AfterglowModule() {
      super("afterglow", "Afterglow", "The fallen dissolve into drifting light", "ghost", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
   }

   @Nullable
   @Override
   public StudioPanel studio() {
      return PreviewStudio.of(this);
   }
}
