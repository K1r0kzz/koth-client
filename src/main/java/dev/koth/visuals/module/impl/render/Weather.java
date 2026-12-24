package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.loader.api.winter.ClientBridge;

import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.setting.NumberSetting;
public final class Weather extends Module {
   public final ModeSetting mode = this.section("Weather").mode("mode", "Weather", "Choose the atmosphere around you", "Rain", "Rain", "Snow", "Fire");
   public final NumberSetting intensity = this.number(
      "intensity", "Intensity", "From a gentle shower to heavy precipitation", 1.0, 0.1, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final NumberSetting wind = this.number("wind", "Wind", "The strength of the moving gusts", 0.45, 0.0, 2.0, 0.05, NumberSetting.NumberFormat.PERCENT);
   public final NumberSetting size = this.number(
      "size", "Drop size", "The size of droplets, crystals and embers", 1.0, 0.5, 2.0, 0.05, NumberSetting.NumberFormat.MULTIPLIER
   );
   public final NumberSetting range = this.number(
      "range", "Range", "How far around you the drops fall, in blocks", 24.0, 8.0, 40.0, 1.0, NumberSetting.NumberFormat.INTEGER
   );
   public final BooleanSetting ground = this.section("Surfaces").bool("ground", "Ground effects", "Glassy wet ground, snow or embers, far and wide", true);
   public final NumberSetting coverage = this.number(
      "coverage", "Coverage", "How much of the open ground is covered", 0.85, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting reflections = this.bool("reflections", "Reflections", "Mirror the scenery, not only the sky", true);
   public final BooleanSetting storm = this.section("Storm").bool("storm", "Thunderstorm", "Branching lightning with distant rolling thunder", false);
   public final NumberSetting lightning = this.number(
      "lightning", "Lightning", "Brightness of the lightning and its glow; zero turns flashes off", 0.65, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );
   public final BooleanSetting sound = this.section("Sound").bool("sound", "Weather sounds", "Original soundscapes that follow the weather", true);
   public final NumberSetting volume = this.number(
      "volume", "Volume", "Also follows Minecraft's Weather and Master volume", 0.65, 0.0, 1.0, 0.05, NumberSetting.NumberFormat.PERCENT
   );

   public Weather() {
      super("weather", "Weather", "Sculpt the weather: glassy rain, soft snowfall and ember showers", "cloud-rain", ModuleCategory.RENDER);
      this.coverage.visibleWhen(this.ground::enabled);
      this.reflections.visibleWhen(() -> this.ground.enabled() && this.mode.is("Rain"));
      this.storm.visibleWhen(() -> this.mode.is("Rain"));
      this.lightning.visibleWhen(() -> this.mode.is("Rain") && this.storm.enabled());
      this.volume.visibleWhen(this.sound::enabled);
   }

   @Override
   protected void onDisable() {
      ClientBridge.weatherSoundsStop();
   }
}
