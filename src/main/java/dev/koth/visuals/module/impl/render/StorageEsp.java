package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.render.ambience.Palette;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.MultiSelectSetting;
import dev.koth.visuals.module.setting.NumberSetting;

import dev.koth.visuals.render.esp.EspColors;
import dev.koth.visuals.render.esp.EspSettings;
import dev.koth.visuals.render.esp.StorageCatalog;
public final class StorageEsp extends Module implements EspSettings {
   public final MultiSelectSetting storages = this.add(
         new MultiSelectSetting("storages", "Storages", "Choose which storages light up", "storage", "storages", "package-search", StorageCatalog.defaults())
      )
      .catalog(StorageCatalog::choices);
   public final ModeSetting colours = this.section("Look")
      .mode("colours", "Colours", "Each storage in its own colour, or all in one palette", "By type", EspColors.modes())
      .renamed(Palette.RENAMED);
   public final ColorSetting color = this.color("color", "Colour", "The rest of the palette is derived from it", -4944641, false).followsAccent();
   public final NumberSetting fill = this.number("opacity", "Fill", "How solid the boxes are", 0.7, 0.1, 0.9, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting glow = this.number("halo", "Glow", "A soft glow around the boxes", 0.5, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting tracers = this.section("Tracers").bool("tracers", "Tracers", "A line from your crosshair to each storage", true);
   public final ModeSetting walls = this.section("Visibility")
      .mode("walls", "Behind blocks", "How storages behind blocks show", "Soft", "Soft", "Bright", "Hide");
   public final NumberSetting range = this.number("range", "Range", "How far away storages still show", 96.0, 8.0, 256.0, 8.0, NumberSetting.NumberFormat.unit(" blocks"));
   public final BooleanSetting opened = this.bool("opened", "Dim opened", "Storages you opened glow softer", true);

   public StorageEsp() {
      super("storage_esp", "Storage ESP", "Chests and every other storage, through walls", "package-search", ModuleCategory.RENDER);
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
