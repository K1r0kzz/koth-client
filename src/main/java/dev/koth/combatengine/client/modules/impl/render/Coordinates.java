package dev.koth.combatengine.client.modules.impl.render;

import dev.koth.combatengine.client.hud.HudElementLayout;
import dev.koth.combatengine.client.hud.HudElementType;
import dev.koth.combatengine.client.hud.HudIcon;
import dev.koth.combatengine.client.hud.HudLayout;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.modules.hud.HudElement;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.ui.UiSize;

public class Coordinates extends HudElement {
   public Coordinates() {
      super(
         new ModuleInfo(CatalogText.literal("Coordinates"), CatalogText.literal("Current X, Y and Z position"), ModuleCategory.RENDER),
         HudElementType.COORDINATES
      );
   }

   @Override
   protected void renderContents(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      float x = HudElementType.COORDINATES.defaultX();
      float y = HudElementType.COORDINATES.defaultY();
      hud.drawPanel(layout, x, y, layout.getWidth(), 41.0F, 10.0F, 1.0F, 14.0F);
      layout.drawIcon(HudIcon.GLOBAL, x + 12.0F, y + 13.5F, 14.0F, 14.0F, -1, 1.0F);
      float nextX = x + 38.0F;
      nextX = drawCoordinate(layout, hud.getCoordinateXText(), "X", nextX, y) + 8.0F;
      nextX = drawCoordinate(layout, hud.getCoordinateYText(), "Y", nextX, y) + 8.0F;
      drawCoordinate(layout, hud.getCoordinateZText(), "Z", nextX, y);
   }

   @Override
   public UiSize measure(HudElementLayout layout) {
      HudRenderer hud = HudRenderer.INSTANCE;
      float width = 38.0F
         + measureCoordinate(layout, hud.getCoordinateXText(), "X")
         + 8.0F
         + measureCoordinate(layout, hud.getCoordinateYText(), "Y")
         + 8.0F
         + measureCoordinate(layout, hud.getCoordinateZText(), "Z")
         + 14.0F;
      return new UiSize(HudLayout.roundWidth(Math.max((float)HudElementType.COORDINATES.defaultWidth(), width)), 41.0F);
   }

   private static float drawCoordinate(HudElementLayout layout, String value, String axis, float x, float y) {
      layout.drawText(FontAsset.INTER, value, x, y + 13.0F, 13.0F, -1, 1.0F);
      x += layout.textWidth(FontAsset.INTER, value, 13.0F) + 4.0F;
      layout.drawText(FontAsset.INTER, axis, x, y + 13.5F, 11.5F, -1929379841, 1.0F);
      return x + layout.textWidth(FontAsset.INTER, axis, 11.5F);
   }

   private static float measureCoordinate(HudElementLayout layout, String value, String axis) {
      return layout.textWidth(FontAsset.INTER, value, 13.0F) + 4.0F + layout.textWidth(FontAsset.INTER, axis, 11.5F);
   }
}
