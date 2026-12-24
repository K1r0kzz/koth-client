package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.MultiSelectSetting;
import dev.koth.visuals.module.setting.NumberSetting;

import dev.koth.visuals.render.esp.EspSettings;
import dev.koth.visuals.render.esp.BlockEntityCatalog;
import dev.koth.visuals.render.esp.EspColors;
public final class BlockEntityDebug extends Module implements EspSettings {
   public static final String LOOKING = "Looking at";
   public static final String NEARBY = "Nearby";
   public static final String ALWAYS = "Always";
   public final MultiSelectSetting types = this.add(
         new MultiSelectSetting(
            "types", "Block entities", "Choose which kinds you inspect", "block entity", "block entities", "bug", BlockEntityCatalog.defaults()
         )
      )
      .catalog(BlockEntityCatalog::choices);
   public final ModeSetting card = this.section("Packets")
      .mode("card", "Data card", "When the card with what the server sent shows", "Looking at", "Looking at", "Nearby", "Always");
   public final BooleanSetting pings = this.bool("pings", "Packet flashes", "A flash of light with every packet that arrives", true);
   public final BooleanSetting ghosts = this.bool("ghosts", "Ghosts", "Also what packets spoke of but the world does not hold", true);
   public final ModeSetting colours = this.section("Look")
      .mode("colours", "Colours", "Each kind in its own colour, or all in one palette", "By type", EspColors.modes())
      .renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting fill = this.number("opacity", "Fill", "How solid the boxes are", 0.55, 0.1, 0.9, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting glow = this.number("halo", "Glow", "A soft glow around the boxes", 0.5, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting tracers = this.section("Tracers").bool("tracers", "Tracers", "A line from your crosshair to each block entity", false);
   public final ModeSetting walls = this.section("Visibility")
      .mode("walls", "Behind blocks", "How block entities behind blocks show", "Soft", "Soft", "Bright", "Hide");
   public final NumberSetting range = this.number(
      "range", "Range", "How far away block entities still show", 32.0, 8.0, 128.0, 8.0, NumberSetting.NumberFormat.unit(" blocks")
   );

   public BlockEntityDebug() {
      super("block_entity_debug", "Block Entity Debug", "What the server sends about block entities, live", "bug", ModuleCategory.RENDER);
      this.color.visibleWhen(() -> this.colours.is("Custom"));
   }

   @Override
   protected void onEnable() {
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
