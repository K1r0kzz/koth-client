package dev.koth.visuals.render.esp;

import dev.koth.visuals.module.setting.BooleanSetting;
import dev.koth.visuals.module.setting.ModeSetting;
import dev.koth.visuals.module.setting.NumberSetting;

final class EspStyle {
   static final String OUTLINE = "Outline";
   static final String CORNERS = "Corners";
   static final String WALLS_SOFT = "Soft";
   static final String WALLS_BRIGHT = "Bright";
   static final String WALLS_HIDE = "Hide";
   String style = "Outline";
   float radius = 0.85F;
   float reach = 9.0F;
   float seen = 1.0F;
   float hidden = 0.5F;
   float self = 0.16F;
   float glint = 0.55F;
   float fill = 0.12F;
   float rim = 12.0F;
   float rimWeight = 0.58F;
   float fillSeen = 1.0F;
   float fillHidden = 0.45F;
   float fillSelf = 0.3F;
   float bracket = 0.28F;
   float glowMax = 10.0F;
   float glowWorld = 0.24F;
   float glowPeak = 0.85F;
   boolean tracers = true;
   float tracerRadius = 0.5F;
   float tracerStrength = 1.0F;
   float node = 1.5F;
   boolean arrows;
   float arrowRing = 64.0F;
   float arrowSize = 14.0F;
   float arrowReach = 5.0F;
   float arrowGlow = 0.4F;

   EspStyle boxes(EspSettings espSettings) {
      float floatValue = espSettings.glow().floatValue();
      this.fill = Math.max(0.05F, Math.min(0.95F, espSettings.fill().floatValue()));
      this.glowMax = 2.0F + 16.0F * floatValue;
      this.glowWorld = 0.04F + 0.4F * floatValue;
      this.glowPeak = 0.85F;
      this.fillSeen = 1.0F;
      String wall = espSettings.walls().get();

      this.fillHidden = switch (wall) {
         case "Bright" -> 1.0F;
         case "Hide" -> 0.0F;
         default -> 0.7F;
      };
      this.tracers(espSettings.tracers());
      return this;
   }

   EspStyle set(ModeSetting modeSetting, NumberSetting width, NumberSetting glow, NumberSetting fill, ModeSetting walls, BooleanSetting tracers) {
      this.style = modeSetting.get();
      float floatValue = glow.floatValue();
      float radius = width.floatValue() * 0.5F;
      float setFloatValue = fill.floatValue();
      this.radius = radius;
      this.reach = radius + 1.0F + 12.0F * floatValue;
      this.glint = 0.25F + 0.45F * floatValue;
      this.rim = 5.0F + 13.0F * floatValue;
      this.rimWeight = 0.58F;
      this.fill = setFloatValue * 0.5F;
      this.self = 0.16F;
      this.fillSelf = 0.3F;
      if (this.style.equals("Corners")) {
         this.fill = 0.0F;
         this.radius = radius * 1.15F;
         this.reach = this.radius + 1.0F + 12.0F * floatValue;
         this.self = 0.12F;
      }

      String wall = walls.get();
      switch (wall) {
         case "Bright":
            this.hidden = 1.0F;
            this.fillHidden = 1.0F;
            break;
         case "Hide":
            this.hidden = 0.0F;
            this.fillHidden = 0.0F;
            this.self = 0.0F;
            this.fillSelf = 0.0F;
            break;
         default:
            this.hidden = 0.55F;
            this.fillHidden = 0.5F;
      }

      this.tracers(tracers);
      return this;
   }

   private void tracers(BooleanSetting tracers) {
      this.tracers = tracers.enabled();
      this.tracerRadius = 0.5F;
      this.node = 1.5F;
      this.arrows = false;
   }

   EspStyle arrows(boolean arrows, float arrowRing, float arrowSize, float floatValue) {
      this.arrows = arrows;
      this.arrowRing = arrowRing;
      this.arrowSize = arrowSize;
      this.arrowReach = arrowSize * (0.15F + 0.4F * floatValue);
      this.arrowGlow = 0.55F * floatValue;
      return this;
   }
}
