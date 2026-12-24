package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;

public final class Cyberspace extends Module {
   public final ModeSetting palette;
   public final ColorSetting color;
   public final ModeSetting theme;
   public final NumberSetting reality;
   public final NumberSetting glow;
   public final BooleanSetting circuits;
   public final BooleanSetting flight;
   public final BooleanSetting scan;
   public final NumberSetting interval;
   public final BooleanSetting sky;
   public final BooleanSetting glitch;

   public Cyberspace() {
      super("cyberspace", "Cyberspace", "Step into a digital dimension of light, wires and data", "circuit-board", ModuleCategory.RENDER);
      this.section("The grid");
      this.palette = this.mode("palette", "Palette", "The colours of the light", "Accent", Palette.names()).renamed(Palette.RENAMED);
      this.color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
      this.theme = this.mode("theme", "Theme", "A midnight network, or a bright one of porcelain", "Midnight", new String[]{"Midnight", "Porcelain"});
      this.reality = this.number("reality", "Reality", "How much of the real world shows through", 0.15, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.glow = this.number("glow", "Glow", "How brightly the lines shine", 0.7, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
      this.section("A living network");
      this.circuits = this.bool("circuits", "Circuits", "Wiring on every block, with data running through it", true);
      this.flight = this.bool("flight", "Flying data", "Packets of light race through the air, bits drift up from the ground", true);
      this.scan = this.bool("scan", "Scan wave", "A wave of light sweeps out from you every few seconds", true);
      this.interval = this.number("interval", "Scan every", null, 8.0, 3.0, 20.0, 1.0, NumberSetting.NumberFormat.unit("s"));
      this.sky = this.bool("sky", "Digital sky", "An endless grid below the horizon, stars of data above", true);
      this.glitch = this.bool("glitch", "Glitch when hurt", "The simulation stutters for a moment when you take damage", true);
      this.color.visibleWhen(() -> this.palette.is("Custom"));
      this.interval.visibleWhen(this.scan::get);
   }
}
