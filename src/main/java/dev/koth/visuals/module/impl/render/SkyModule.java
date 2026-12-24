package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import dev.koth.visuals.module.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.koth.visuals.render.sky.SkyPalette;
import dev.koth.visuals.render.sky.SkyStyle;
public final class SkyModule extends Module {
   public static final String ORIGINAL = "Original";
   public static final String ACCENT = "Accent";
   public static final String CUSTOM = "Custom";
   public final ModeSetting style = this.mode(
      "style", "Sky style", "Eight living skies, including rain clouds, winter white and fire", "Galaxy", SkyStyle.names()
   );
   public final ModeSetting palette = this.mode("palette", "Palette", "The colours of your dimension", "KOTH", SkyPalette.names());
   public final List<SkyModule.Colour> colours = this.colours();
   public final NumberSetting intensity = this.number(
      "intensity", "Pattern intensity", "The depth and glow of the flowing patterns", 0.8, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting speed = this.number(
      "speed", "Animation speed", "How fast everything drifts and flows", 1.0, 0.0, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting liveliness = this.number(
      "liveliness", "Liveliness", "How much it swirls, twinkles and breathes", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting breathing = this.number(
      "breathing", "Breathing speed", "Tempo of the glow that pulses through it", 1.0, 0.0, 3.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting nebula = this.number("nebula", "Nebula", "Glowing clouds of cosmic dust", 0.8, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting stars = this.number("stars", "Stars", "How many stars fill the sky", 0.75, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting shootingStars = this.bool("shooting_stars", "Shooting stars", "Streaks of light, and now and then a shower", true);
   public final BooleanSetting comets = this.bool("comets", "Comets", "Now and then a comet crosses the sky", true);
   public final NumberSetting aurora = this.number("aurora", "Aurora", "Curtains of light drifting overhead", 0.55, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final ModeSetting planet = this.mode(
      "planet", "Planet", "A detailed 3D world with cloud layers, rings and orbiting moons", "World", new String[]{"Off", "Giant", "World"}
   );
   public final BooleanSetting singularity = this.bool("singularity", "Singularity", "A black hole that bends the light around it", true);
   public final BooleanSetting sunAndMoon = this.bool("sun_moon", "Sun & moon", "Keep track of the time of day", true);
   public final NumberSetting daylight = this.number("daylight", "Daylight", "How much the day brightens the sky", 0.6, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting brightness = this.number("brightness", "Brightness", null, 1.0, 0.5, 1.5, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final BooleanSetting clouds = this.bool("clouds", "Tint clouds", "Clouds take on the colours of the sky", true);
   public final BooleanSetting steady = this.bool("steady", "Steady sky", "The sky stays still while you walk", true);
   public final ModeSetting quality = this.mode("quality", "Quality", "Detail versus frame rate", "High", new String[]{"Low", "Medium", "High"});

   public SkyModule() {
      super("sky", "Sky", "Eight living skies, from cosmic light to snow clouds and fire", "orbit", ModuleCategory.RENDER);
      this.palette.visibleWhen(this::galaxy);
      this.intensity.visibleWhen(() -> !this.galaxy());
      this.nebula.visibleWhen(this::galaxy);
      this.stars.visibleWhen(this::galaxy);
      this.breathing.visibleWhen(() -> this.liveliness.get() > 0.0);
      this.shootingStars.visibleWhen(() -> this.galaxy() && this.stars.get() > 0.0);
      this.comets.visibleWhen(this::galaxy);
      this.aurora.visibleWhen(this::galaxy);
      this.planet.visibleWhen(this::galaxy);
      this.singularity.visibleWhen(this::galaxy);
      this.sunAndMoon.visibleWhen(this::galaxy);
      this.clouds.visibleWhen(this::galaxy);
   }

   public boolean galaxy() {
      return this.style.is("Galaxy");
   }

   public SkyModule.Colour current() {
      return this.colours.get(this.style.index());
   }

   public boolean colourSetting(Setting<?> setting) {
      for (SkyModule.Colour colour : this.colours) {
         if (setting == colour.mode || setting == colour.own) {
            return true;
         }
      }

      return false;
   }

   private List<SkyModule.Colour> colours() {
      ArrayList<dev.koth.visuals.module.impl.render.SkyModule.Colour> arrayList = new ArrayList<>();

      for (SkyStyle skyStyle : SkyStyle.values()) {
         String keyPrefix = skyStyle.label.toLowerCase(Locale.ROOT);
         int defaultTint = skyStyle == SkyStyle.GALAXY ? SkyPalette.KOTH.tint.key() : skyStyle.tint.key();
         ModeSetting mode = this.mode(
            keyPrefix + "_colors", "Colours", "Its own colours, your accent, or one you pick", "Original", new String[]{"Original", "Accent", "Custom"}
         );
         ColorSetting color = this.color(keyPrefix + "_color", "Colour", "The colour this sky takes on", 0xFF000000 | defaultTint, false);
         mode.visibleWhen(() -> this.style.is(skyStyle.label));
         color.visibleWhen(() -> this.style.is(skyStyle.label) && mode.is("Custom"));
         arrayList.add(new SkyModule.Colour(skyStyle, mode, color));
      }

      return List.copyOf(arrayList);
   }

   public record Colour(SkyStyle style, ModeSetting mode, ColorSetting own) {
      public boolean original() {
         return this.mode.is("Original");
      }

      public int colour() {
         return (this.mode.is("Accent") ? ClientBridge.themeAccent() : this.own.get()) & 16777215;
      }
   }
}
