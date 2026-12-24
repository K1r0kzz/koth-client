package dev.koth.visuals.render.esp;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.FontManager;
import dev.koth.visuals.render.TextAlign;
import dev.koth.visuals.render.TextBaseline;
import dev.koth.visuals.gui.ThemePalette;
import java.util.Locale;

import dev.koth.visuals.module.impl.render.PlayerEsp;
final class PlayerLabels {
   private PlayerLabels() {
   }

   static boolean any() {
      PlayerEsp playerEsp = ModuleManager.PLAYER_ESP;
      if (playerEsp.enabled() && (playerEsp.distance.enabled() || playerEsp.names.enabled())) {
         for (EspMark espMark : PlayerEspRenderer.drawn()) {
            if (((PlayerEspRenderer.PlayerState)espMark.data).labelled) {
               return true;
            }
         }
      }

      return false;
   }

   static void players(Canvas worldCanvas, EspFrame frame) {
      PlayerEsp playerEsp = ModuleManager.PLAYER_ESP;
      boolean enabled = playerEsp.names.enabled();
      boolean playersEnabled = playerEsp.distance.enabled();
      if (enabled || playersEnabled) {
         float pixelScale = worldCanvas.pixelScale();

         for (EspMark espMark : PlayerEspRenderer.drawn()) {
            PlayerEspRenderer.PlayerState playerState = (PlayerEspRenderer.PlayerState)espMark.data;
            if (playerState.labelled && !(espMark.appear <= 0.01F)) {
               float smoothstep = (1.0F - EspGeometry.smoothstep(playerEsp.range.floatValue() * 0.85F, playerEsp.range.floatValue(), (float)espMark.distance))
                  * EspGeometry.smoothstep(0.35F, 1.0F, espMark.appear)
                  * (0.55F + 0.45F * playerState.sight);
               if (!(smoothstep <= 0.01F)) {
                  String text = String.format(Locale.ROOT, "%dm", Math.round(playerState.away));
                  pill(worldCanvas, playerState.labelX / pixelScale, playerState.labelY / pixelScale, enabled ? playerState.name : null, playersEnabled ? text : null, espMark.color, smoothstep);
               }
            }
         }
      }
   }

   static void pill(Canvas worldCanvas, float dataX, float dataY, String name, String display, int color, float appear) {
      float size = 10.5F;
      float gap = name != null && display != null ? 6.0F : 0.0F;
      ClientBridge.translationsPause();
      float textWidth = name == null ? 0.0F : worldCanvas.textWidth(FontManager.SEMIBOLD, name, size);
      ClientBridge.translationsResume();
      float pillTextWidth = display == null ? 0.0F : worldCanvas.textWidth(FontManager.MEDIUM, display, size);
      float dotSize = 6.0F;
      float width = textWidth + gap + pillTextWidth + 14.0F + dotSize + 5.0F;
      float height = 18.0F;
      float radius = height / 2.0F;
      float deltaDataX = dataX - width / 2.0F;
      worldCanvas.push();
      worldCanvas.translate(deltaDataX, dataY);
      worldCanvas.pushAlpha(appear);
      worldCanvas.glass(0.0F, 0.0F, width, height, radius, ColorUtil.withAlpha(ClientBridge.themeTint(-16119788), 0.62F), 1.0F, 1.15F, 0.012F);
      worldCanvas.roundRectCorners(0.0F, 0.0F, width, height, radius, 352321535, 184549375, 16777215, 16777215);
      worldCanvas.roundRectOutlineGradient(0.0F, 0.0F, width, height, radius, 1.0F, 90.0F, 654311423, 150994943);
      float centerY = height / 2.0F;
      worldCanvas.glowCircle(7.0F + dotSize / 2.0F, centerY, 2.2F, 6.0F, ColorUtil.withAlpha(color, 0.55F));
      worldCanvas.circle(7.0F + dotSize / 2.0F, centerY, 2.2F, ColorUtil.withAlpha(color, 1.0F));
      float x = 7.0F + dotSize + 5.0F;
      if (name != null) {
         ClientBridge.translationsPause();
         worldCanvas.text(FontManager.SEMIBOLD, name, x, centerY, size, ThemePalette.TEXT, TextAlign.LEFT, TextBaseline.MIDDLE);
         ClientBridge.translationsResume();
         x += textWidth + gap;
      }

      if (display != null) {
         worldCanvas.text(FontManager.MEDIUM, display, x, centerY, size, name == null ? ThemePalette.TEXT : ThemePalette.TEXT_2, TextAlign.LEFT, TextBaseline.MIDDLE);
      }

      worldCanvas.popAlpha();
      worldCanvas.pop();
   }
}
