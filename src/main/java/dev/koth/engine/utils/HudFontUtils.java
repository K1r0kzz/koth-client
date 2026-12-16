package dev.koth.engine.utils;

import dev.koth.engine.KothEngine;
import dev.koth.engine.render.VertexTextureFont;

public final class HudFontUtils {
   private HudFontUtils() {
   }

   public static VertexTextureFont getLargeFont() {
      return KothEngine.fontManager.getLargeFont();
   }

   public static VertexTextureFont getLargeAltFont() {
      return KothEngine.fontManager.getLargeAltFont();
   }

   public static VertexTextureFont getSmallFont() {
      return KothEngine.fontManager.getSmallFont();
   }
}
