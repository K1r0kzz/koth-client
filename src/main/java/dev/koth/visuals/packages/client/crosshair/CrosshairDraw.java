package dev.koth.visuals.packages.client.crosshair;

import dev.koth.visuals.module.impl.render.CustomCrosshair;
import dev.koth.visuals.packages.client.theme.Theme;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;

public final class CrosshairDraw {
   private CrosshairDraw() {
   }

   public static void draw(
      Canvas hudCanvas,
      CustomCrosshair crosshair,
      String shape,
      float x,
      float y,
      float scale,
      float time,
      float spread,
      float kick,
      float targetTint,
      float hitMarker,
      float cooldown,
      boolean cooldownVisible
   ) {
      if (!crosshair.hitMarker.enabled()) {
         hitMarker = 0.0F;
      }

      float breathOffset = crosshair.animation.is("Breathe") ? (float)Math.sin(time * 2.2F) * crosshair.breathing.floatValue() : 0.0F;
      float gap = crosshair.gap.floatValue() + spread * crosshair.spread.floatValue() + kick * crosshair.kick.floatValue() + breathOffset;
      float length = crosshair.length.floatValue();
      float thickness = crosshair.thickness.floatValue();
      float radius = gap + length;
      int primary = ColorUtil.lerp(crosshair.primaryColor(), crosshair.targetColor.get(), crosshair.targetTint.enabled() ? targetTint * 0.85F : 0.0F);
      int secondary = ColorUtil.lerp(crosshair.secondaryColor(), crosshair.targetColor.get(), crosshair.targetTint.enabled() ? targetTint * 0.7F : 0.0F);
      primary = ColorUtil.lerp(primary, -1, hitMarker * 0.65F);
      hudCanvas.push();
      hudCanvas.translate(x, y);
      hudCanvas.scale(scale * crosshair.size.floatValue());
      hudCanvas.pushAlpha(crosshair.opacity.floatValue());

      for (int layer = 0; layer < 3; layer++) {
         float layerThickness = thickness;
         int color = primary;
         int accent = secondary;
         if (layer == 0) {
            if (crosshair.glow.floatValue() <= 0.0F) {
               continue;
            }

            layerThickness = thickness + 5.0F;
            color = accent = ColorUtil.withAlpha(secondary, crosshair.glow.floatValue() * 0.13F);
         } else if (layer == 1) {
            if (crosshair.outline.floatValue() <= 0.0F) {
               continue;
            }

            layerThickness = thickness + 2.0F * crosshair.outline.floatValue();
            color = accent = Theme.tint(-536279277);
         }

         shape(hudCanvas, shape, gap, length, layerThickness, color, accent);
         if (crosshair.dot.enabled() || shape.equals("Dot")) {
            float dotRadius = thickness * 0.52F + (layer == 0 ? 2.5F : (layer == 1 ? crosshair.outline.floatValue() : 0.0F));
            hudCanvas.circle(0.0F, 0.0F, dotRadius, color);
         }
      }

      if (crosshair.animation.is("Orbit")) {
         float orbitAngle = time * 42.0F;
         hudCanvas.arc(0.0F, 0.0F, radius + 4.0F, 1.1F, orbitAngle, 65.0F, ColorUtil.fade(secondary, 0.05F), secondary, true);
         hudCanvas.arc(0.0F, 0.0F, radius + 4.0F, 1.1F, orbitAngle + 180.0F, 65.0F, ColorUtil.fade(primary, 0.05F), primary, true);
      }

      if (cooldownVisible && cooldown < 0.995F) {
         float cooldownRadius = radius + (crosshair.animation.is("Orbit") ? 8 : 5);
         if (crosshair.cooldown.is("Bar")) {
            hudCanvas.roundRect(-8.0F, cooldownRadius, 16.0F, 2.2F, 1.1F, Theme.tint(-1341585645));
            if (cooldown > 0.01F) {
               hudCanvas.roundRect(-8.0F, cooldownRadius, 16.0F * cooldown, 2.2F, 1.1F, primary);
            }
         } else {
            hudCanvas.ring(0.0F, 0.0F, cooldownRadius, 1.8F, Theme.tint(-1610021101));
            hudCanvas.arc(0.0F, 0.0F, cooldownRadius, 1.5F, -90.0F, cooldown * 360.0F, secondary, primary, true);
         }
      }

      if (crosshair.hitMarker.enabled() && hitMarker > 0.001F) {
         hudCanvas.pushAlpha(hitMarker);
         float hitLength = radius + 4.0F + (1.0F - hitMarker) * 3.0F;

         for (int hitIndex = 0; hitIndex < 4; hitIndex++) {
            hudCanvas.push();
            hudCanvas.rotate((float)Math.toRadians(45 + hitIndex * 90));
            hudCanvas.line(hitLength, 0.0F, hitLength + 4.0F, 0.0F, 3.0F, Theme.tint(-1341585645));
            hudCanvas.line(hitLength, 0.0F, hitLength + 4.0F, 0.0F, 1.5F, Theme.tint(-4865), secondary);
            hudCanvas.pop();
         }

         hudCanvas.popAlpha();
      }

      hudCanvas.popAlpha();
      hudCanvas.pop();
   }

   private static void shape(Canvas hudCanvas, String shape, float gap, float length, float thickness, int color, int accent) {
      float radius = gap + length;
      switch (shape) {
         case "Vesper":
            for (int i = 0; i < 4; i++) {
               hudCanvas.push();
               hudCanvas.rotate((float)Math.toRadians(i * 90));
               hudCanvas.line(gap, 0.0F, radius, -length * 0.52F, thickness, color, accent);
               hudCanvas.pop();
            }
            break;
         case "Cross":
            for (int j = 0; j < 4; j++) {
               hudCanvas.push();
               hudCanvas.rotate((float)Math.toRadians(j * 90));
               hudCanvas.line(gap + 1.0F, 0.0F, gap + length, 0.0F, thickness, color, accent);
               hudCanvas.pop();
            }
            break;
         case "Halo":
            for (int k = 0; k < 4; k++) {
               hudCanvas.arc(0.0F, 0.0F, gap + length * 0.7F, thickness, k * 90 + 15, 60.0F, color, accent, true);
            }
            break;
         case "Diamond":
            for (int count = 0; count < 4; count++) {
               hudCanvas.push();
               hudCanvas.rotate((float)Math.toRadians(count * 90));
               hudCanvas.line(0.0F, -radius, radius, 0.0F, thickness, color, accent);
               hudCanvas.pop();
            }
            break;
         case "Brackets":
            for (int index = 0; index < 4; index++) {
               hudCanvas.push();
               hudCanvas.rotate((float)Math.toRadians(index * 90));
               hudCanvas.line(gap, -radius, radius, -radius, thickness, color, accent);
               hudCanvas.line(radius, -radius, radius, -gap, thickness, accent, color);
               hudCanvas.pop();
            }
      }
   }
}
