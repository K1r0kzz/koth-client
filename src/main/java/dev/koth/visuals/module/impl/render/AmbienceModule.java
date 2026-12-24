package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.render.ambience.ParticleStyle;

public final class AmbienceModule extends Module {
   public final ModeSetting style = this.mode("style", "Style", "What drifts through the air", "Motes", ParticleStyle.names());
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of the light", "Accent", Palette.names()).renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting amount = this.number("amount", "Amount", "How many drift around you", 1.0, 0.1, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting size = this.number("size", "Size", null, 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER);
   public final NumberSetting glow = this.number("glow", "Glow", "The soft light around each one", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting speed = this.number(
      "speed", "Speed", "How fast they drift; at 0 they hang still", 1.0, 0.0, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting twinkle = this.number("twinkle", "Twinkle", "How much they sparkle and breathe", 0.5, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting range = this.number("range", "Range", "How far around you they appear, in blocks", 24.0, 8.0, 40.0, 1.0, NumberSetting.NumberFormat.INTEGER);
   public final BooleanSetting depthOfField = this.bool("depth_of_field", "Depth of field", "The closest ones melt into soft bokeh", true);
   public final BooleanSetting react = this.bool("react", "React to you", "They swirl aside as you move through them", true);
   public final BooleanSetting curious = this.bool("curious", "Curious", "Stand still and a few drift over to circle around you", false);
   public final NumberSetting daylight = this.number(
      "daylight", "Daylight", "How many stay out in the open by day", 0.5, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );

   public AmbienceModule() {
      super("ambience", "Ambience", "Glowing particles drifting through the world around you", "sparkles", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
      this.curious.visibleWhen(() -> !ParticleStyle.byName(this.style.get()).falls);
   }
}
