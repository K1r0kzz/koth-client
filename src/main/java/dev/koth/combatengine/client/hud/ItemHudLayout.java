package dev.koth.combatengine.client.hud;

import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.player.EntityMaterialSettings;
import dev.koth.combatengine.client.render.player.PlayerPreviewRenderer;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.ui.ColorMath;
import dev.koth.combatengine.client.ui.UiBounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;

public final class ItemHudLayout {
   private static final int ITEM_RENDER_SEED = 71;
   private final UiRenderer renderer;
   private final float originX;
   private final float originY;
   private final float scale;
   private final float opacity;
   private final float mouseX;
   private final float mouseY;
   private final float width;
   private final float height;
   private final int index;
   private final float lineWidth;
   private final float modelHeight;
   private final float modelBaseY;

   public ItemHudLayout(
      UiRenderer renderer, float originX, float originY, float scale, float width, float height, float opacity, int index, float mouseX, float mouseY
   ) {
      this.renderer = renderer;
      this.originX = originX;
      this.originY = originY;
      this.scale = scale;
      this.width = width;
      this.height = height;
      this.opacity = Math.max(0.0F, Math.min(1.0F, opacity));
      this.index = index;
      this.mouseX = mouseX;
      this.mouseY = mouseY;
      this.modelHeight = Math.min(height * 0.64F, height - 96.0F);
      this.modelBaseY = height - Math.max(38.0F, height * 0.17F);
      this.lineWidth = Math.max(0.75F, this.modelHeight / 32.0F * 0.14F);
   }

   public void drawPlayer() {
      this.drawPlayerPreview(null, 0);
   }

   public void drawEntityMaterial(EntityMaterialSettings material, int teamColor) {
      this.drawPlayerPreview(material, teamColor);
   }

   private void drawPlayerPreview(EntityMaterialSettings material, int teamColor) {
      PlayerPreviewRenderer.requestRender(
         this.width, this.height, this.scale * 2.0F, this.modelHeight, this.modelBaseY, this.mouseX, this.mouseY, material, teamColor
      );
      this.drawPlayerGroundShadow();
      this.drawPlayerTexture(PlayerPreviewRenderer.getBaseTexture());
      if (material != null) {
         this.drawPlayerTexture(PlayerPreviewRenderer.getMaterialTexture());
      }
   }

   private void drawPlayerTexture(TextureView texture) {
      if (texture != null) {
         float topV = texture.yFlipped ? 1.0F : 0.0F;
         this.renderer
            .drawImage(
               texture, this.toX(0.0F), this.toY(0.0F), this.scaled(this.width), this.scaled(this.height), 0.0F, this.opacity, 0.0F, topV, 1.0F, 1.0F - topV
            );
      }
   }

   public UiBounds getPlayerBounds() {
      return PlayerPreviewRenderer.getBounds();
   }

   public float getPlayerEyeY() {
      return PlayerPreviewRenderer.getEyeY();
   }

   public float getPlayerTop() {
      return this.modelBaseY - this.modelHeight;
   }

   private void drawPlayerGroundShadow() {
      float shadowWidth = this.modelHeight * 0.46F;
      this.renderer
         .drawShadow(
            this.toX(this.width * 0.5F - shadowWidth * 0.5F),
            this.toY(this.modelBaseY - 5.0F),
            this.scaled(shadowWidth),
            this.scaled(10.0F),
            this.scaled(5.0F),
            this.scaled(10.0F),
            this.withOpacity(-1946157056)
         );
   }

   public void drawItem(ItemStack item, UiBounds bounds) {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      if (!item.isEmpty() && player != null) {
         this.renderer.drawItem(item, player, 71, this.toX(bounds.x()), this.toY(bounds.y()), this.scaled(bounds.width()), this.opacity);
      } else {
         this.drawEmptyItem(bounds);
      }
   }

   private void drawEmptyItem(UiBounds bounds) {
      this.renderer
         .drawRoundedRect(
            this.toX(bounds.x()),
            this.toY(bounds.y()),
            this.scaled(bounds.width()),
            this.scaled(bounds.height()),
            this.scaled(bounds.width() * 0.14F),
            this.withOpacity(352321535),
            this.scaled(1.0F),
            this.withOpacity(654311423)
         );
   }

   public void drawItemHighlight(UiBounds bounds, int argb, boolean box, boolean twoD, boolean fill) {
      int opaqueColor = argb | 0xFF000000;
      if (box) {
         this.drawRect(bounds, argb);
         this.drawRectOutline(bounds, this.lineWidth, opaqueColor);
      }

      this.drawTwoDimensionalHighlight(bounds, argb, twoD, fill);
   }

   public void drawPlayerEsp(UiBounds bounds, int argb, boolean box, boolean twoD, boolean fill) {
      int opaqueColor = argb | 0xFF000000;
      if (box) {
         this.drawRect(bounds, argb);
         UiBounds[] faces = PlayerPreviewRenderer.getProjectedFaces();
         if (faces != null) {
            this.drawProjectedFaces(faces, opaqueColor);
         } else {
            this.drawRectOutline(bounds, this.lineWidth, opaqueColor);
         }
      }

      this.drawTwoDimensionalHighlight(bounds, argb, twoD, fill);
   }

   private void drawProjectedFaces(UiBounds[] faces, int argb) {
      UiBounds first = faces[0];
      UiBounds second = faces[1];
      this.drawRectOutline(first, this.lineWidth, argb);
      if (!(Math.abs(second.y() - first.y()) < this.lineWidth * 0.5F)) {
         this.drawRectOutline(second, this.lineWidth, argb);
         float stroke = this.snappedStroke(this.lineWidth);
         float left = this.snappedX(first.x()) - stroke;
         float right = this.snappedX(first.right());
         this.drawFaceConnector(left, this.snappedY(first.y()), this.snappedY(second.y()), stroke, true, argb);
         this.drawFaceConnector(right, this.snappedY(first.y()), this.snappedY(second.y()), stroke, true, argb);
         this.drawFaceConnector(left, this.snappedY(first.bottom()), this.snappedY(second.bottom()), stroke, false, argb);
         this.drawFaceConnector(right, this.snappedY(first.bottom()), this.snappedY(second.bottom()), stroke, false, argb);
      }
   }

   private void drawFaceConnector(float x, float firstY, float secondY, float stroke, boolean top, int argb) {
      float start = Math.min(firstY, secondY);
      float length = Math.abs(secondY - firstY) + stroke;
      this.fillPixels(x, top ? start - stroke : start, stroke, length, argb);
   }

   private void drawTwoDimensionalHighlight(UiBounds bounds, int argb, boolean twoD, boolean fill) {
      if (twoD) {
         float stroke = this.snappedStroke(this.lineWidth);
         float left = this.snappedX(bounds.x());
         float top = this.snappedY(bounds.y());
         float right = this.snappedX(bounds.right());
         float bottom = this.snappedY(bounds.bottom());
         if (fill) {
            this.fillPixels(left, top, right - left, bottom - top, argb);
         }

         this.drawBorderPixels(left - stroke, top - stroke, right + stroke, bottom + stroke, stroke, -16777216);
         this.drawBorderPixels(left, top, right, bottom, stroke, argb | 0xFF000000);
         this.drawBorderPixels(left + stroke, top + stroke, right - stroke, bottom - stroke, stroke, -16777216);
      }
   }

   public void drawRect(UiBounds bounds, int argb) {
      this.fillRect(bounds.x(), bounds.y(), bounds.width(), bounds.height(), argb);
   }

   private void fillRect(float x, float y, float width, float height, int argb) {
      this.renderer.drawPixelAlignedRect(this.toX(x), this.toY(y), this.scaled(width), this.scaled(height), 0.0F, this.withOpacity(argb), 0.0F, 0);
   }

   public void drawRectOutline(UiBounds bounds, float width, int argb) {
      float stroke = this.snappedStroke(width);
      this.drawBorderPixels(
         this.snappedX(bounds.x()) - stroke,
         this.snappedY(bounds.y()) - stroke,
         this.snappedX(bounds.right()) + stroke,
         this.snappedY(bounds.bottom()) + stroke,
         stroke,
         argb
      );
   }

   private void drawBorderPixels(float left, float top, float right, float bottom, float stroke, int argb) {
      this.fillPixels(left, top, right - left, stroke, argb);
      this.fillPixels(left, bottom - stroke, right - left, stroke, argb);
      this.fillPixels(left, top + stroke, stroke, bottom - top - stroke * 2.0F, argb);
      this.fillPixels(right - stroke, top + stroke, stroke, bottom - top - stroke * 2.0F, argb);
   }

   private void fillPixels(float x, float y, float width, float height, int argb) {
      this.renderer.drawRoundedRect(x, y, width, height, 0.0F, this.withOpacity(argb));
   }

   private float snappedStroke(float width) {
      float quantum = 0.5F;
      return Math.max(quantum, Math.round(this.scaled(width) / quantum) * quantum);
   }

   public float getAlignedLineWidth() {
      return this.snappedStroke(this.lineWidth) / Math.max(this.scale, 1.0E-4F);
   }

   private float snappedX(float x) {
      return UiRenderer.snapPixel(this.toX(x));
   }

   private float snappedY(float y) {
      return UiRenderer.snapPixel(this.toY(y));
   }

   public void drawLine(float x1, float y1, float x2, float y2, float width, int argb) {
      this.renderer
         .drawQuadraticStroke(
            this.toX(x1),
            this.toY(y1),
            this.toX((x1 + x2) * 0.5F),
            this.toY((y1 + y2) * 0.5F),
            this.toX(x2),
            this.toY(y2),
            this.scaled(width),
            this.withOpacity(argb)
         );
   }

   public void drawShadow(UiBounds bounds, float radius, float sigma, int argb) {
      this.renderer
         .drawShadow(
            this.toX(bounds.x()),
            this.toY(bounds.y()),
            this.scaled(bounds.width()),
            this.scaled(bounds.height()),
            this.scaled(radius),
            this.scaled(sigma),
            this.withOpacity(argb)
         );
   }

   public void drawCenteredText(FontAsset font, String text, float x, float y, float size, int argb) {
      float localTextWidth = this.renderer.measureText(font, text, this.scaled(size)) / Math.max(this.scale, 1.0E-4F);
      this.renderer.drawTextWithShadow(font, text, this.toX(x - localTextWidth * 0.5F), this.toY(y), this.scaled(size), this.withOpacity(argb));
   }

   private int withOpacity(int argb) {
      return ColorMath.multiplyAlpha(argb, this.opacity);
   }

   private float toX(float x) {
      return this.originX + x * this.scale;
   }

   private float toY(float y) {
      return this.originY + y * this.scale;
   }

   private float scaled(float value) {
      return value * this.scale;
   }

   public float getWidth() {
      return this.width;
   }

   public float getHeight() {
      return this.height;
   }

   public int getIndex() {
      return this.index;
   }

   public float getLineWidth() {
      return this.lineWidth;
   }
}
