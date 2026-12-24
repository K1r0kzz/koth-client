package dev.koth.visuals.module.impl.render;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleCategory;
import dev.koth.visuals.module.setting.NumberSetting;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import dev.koth.visuals.annotations.Nullable;

public final class TimeChangerModule extends Module {
   public final ModeSetting preset = this.mode(
      "preset", "Time of day", "Choose the daylight you want to see", "Custom", new String[]{"Morning", "Day", "Sunset", "Night", "Custom"}
   );
   public final NumberSetting time = this.number(
      "time", "Custom time", "06:00 sunrise, 12:00 noon, 00:00 midnight", 6000.0, 0.0, 24000.0, 250.0, TimeChangerModule::clockTime
   );
   @Nullable
   private ClientWorld previousLevel;
   private int previousTime = -1;

   public TimeChangerModule() {
      super("time_changer", "Time", "Set your own time and daylight, only for your view", "clock", ModuleCategory.RENDER);
      this.time.visibleWhen(() -> this.preset.is("Custom"));
   }

   public int selectedTime() {
      return ClientBridge.worldTimeSelectedTime(this.preset.get(), this.time.intValue());
   }

   public boolean appliesTo(ClientWorld world) {
      return this.enabled() && world.getDimension().hasSkyLight() && !world.getDimension().hasFixedTime();
   }

   public long visualTime(long returnValueJ) {
      return ClientBridge.worldTimeVisualTime(returnValueJ, this.selectedTime());
   }

   private static String clockTime(double ticks) {
      long floorMod = Math.floorMod(Math.round(ticks) + 6000L, 24000) * 60 / 1000;
      return String.format(Locale.ROOT, "%02d:%02d", floorMod / 60L, floorMod % 60L);
   }

   public void frame() {
      MinecraftClient client = MinecraftClient.getInstance();
      ClientWorld previousLevel = client.world;
      int previousTime = previousLevel != null && this.appliesTo(previousLevel) ? this.selectedTime() : -1;
      if (previousLevel != this.previousLevel || previousTime != this.previousTime) {
         this.previousLevel = previousLevel;
         this.previousTime = previousTime;
         if (previousLevel != null) {
            previousLevel.getEnvironmentAttributes().tick();
            previousLevel.calculateAmbientDarkness();
            Camera camera = client.gameRenderer.getCamera();
            if (camera.isReady()) {
               camera.getEnvironmentAttributeInterpolator().clear();
               camera.getEnvironmentAttributeInterpolator().update(previousLevel, camera.getCameraPos());
            }

            client.gameRenderer.getLightmapTextureManager().tick();
         }
      }
   }
}
