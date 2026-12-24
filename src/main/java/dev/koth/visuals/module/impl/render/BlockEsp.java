package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.MultiSelectSetting;
import dev.koth.visuals.module.setting.NumberSetting;

import dev.koth.visuals.render.esp.BlockCatalog;
import dev.koth.visuals.render.esp.EspColors;
import dev.koth.visuals.render.esp.EspSettings;
public final class BlockEsp extends Module implements EspSettings {
   public final MultiSelectSetting blocks = this.add(
         new MultiSelectSetting("blocks", "Blocks", "Choose which blocks light up", "block", "blocks", "gem", BlockCatalog.defaults())
      )
      .catalog(BlockCatalog::choices);
   public final ModeSetting colours = this.section("Look")
      .mode("colours", "Colours", "Each block in its own colour, or all in one palette", "By type", EspColors.modes())
      .renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting fill = this.number("opacity", "Fill", "How solid the boxes are", 0.7, 0.1, 0.9, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting glow = this.number("halo", "Glow", "A soft glow around the boxes", 0.5, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting veins = this.bool("veins", "Join veins", "Blocks that touch are one shape", true);
   public final BooleanSetting tracers = this.section("Tracers").bool("tracers", "Tracers", "A line from your crosshair to each find", true);
   public final ModeSetting walls = this.section("Visibility").mode("walls", "Behind blocks", "How finds behind blocks show", "Soft", "Soft", "Bright", "Hide");
   public final NumberSetting range = this.number(
      "range", "Range", "How far around you blocks are looked for", 48.0, 8.0, 128.0, 8.0, NumberSetting.NumberFormat.unit(" blocks")
   );

   public BlockEsp() {
      super("block_esp", "Block ESP", "The blocks you choose, through walls", "gem", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.colours.is("Custom"));
   }

   @Override
   public NumberSetting glow() {
      return this.glow;
   }

   @Override
   public NumberSetting fill() {
      return this.fill;
   }

   @Override
   public ModeSetting walls() {
      return this.walls;
   }

   @Override
   public BooleanSetting tracers() {
      return this.tracers;
   }
}
