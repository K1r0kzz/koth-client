package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.render.bokeh.BokehShape;

public final class Bokeh extends Module {
   public static final String AUTO = "Auto";
   public static final String DISTANCE = "Distance";
   public static final String TILT_SHIFT = "Tilt-shift";
   public final ModeSetting focus = this.section("Focus").mode("focus", "Focus", "What the lens keeps sharp", "Auto", "Auto", "Distance", "Tilt-shift");
   public final NumberSetting speed = this.number(
      "speed", "Focus speed", "How quickly the focus follows your look", 1.0, 0.25, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final BooleanSetting near = this.bool("near", "Near blur", "What is closer than the focus melts away too", true);
   public final NumberSetting distance = this.number(
      "distance", "Distance", "Everything nearer than this stays sharp", 24.0, 4.0, 96.0, 1.0, NumberSetting.NumberFormat.unit(" blocks")
   );
   public final NumberSetting band = this.number("band", "Sharp band", "How much of the picture stays sharp", 0.26, 0.06, 0.6, 0.02, NumberSetting.NumberFormat.PERCENT);
   public final ModeSetting shape = this.section("Lens")
      .mode("shape", "Bokeh", "The shape lights take when they blur", BokehShape.ROUND.displayName, BokehShape.names());
   public final NumberSetting blur = this.number("blur", "Blur", "How soft the out-of-focus world becomes", 0.5, 0.1, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting highlights = this.number(
      "highlights", "Highlights", "How brightly lights bloom into discs", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting fringe = this.number("fringe", "Fringe", "A soft lilac edge around every disc", 0.45, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting swirl = this.bool("swirl", "Swirl", "Discs near the edges turn, like an old lens", false);

   public Bokeh() {
      super("bokeh", "Bokeh", "Sharp where you look, creamy light behind", "aperture", ModuleCategory.RENDER);
      this.speed.visibleWhen(() -> this.focus.is("Auto"));
      this.near.visibleWhen(() -> this.focus.is("Auto"));
      this.distance.visibleWhen(() -> this.focus.is("Distance"));
      this.band.visibleWhen(() -> this.focus.is("Tilt-shift"));
   }
}
