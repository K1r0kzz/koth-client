package dev.koth.combatengine.client.hud;

import dev.koth.combatengine.client.event.render.HudRenderEvent;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;

public class HudSurfacePreview {
   private final UiRenderer renderer;
   private final float tickDelta;
   private final TextureView texture;

   public HudSurfacePreview(HudRenderEvent event) {
      this.renderer = event.getRenderer();
      this.tickDelta = event.getTickDelta();
      this.texture = event.getTexture();
   }

   public float getTickDelta() {
      return this.tickDelta;
   }

   public TextureView getTexture() {
      return this.texture;
   }

   public void drawRect(float x, float y, float width, float height, int argb) {
      this.renderer.drawRoundedRect(x, y, width, height, 0.0F, argb);
   }

   public void drawRoundedRect(float x, float y, float width, float height, float radius, int argb) {
      this.renderer.drawRoundedRect(x, y, width, height, radius, argb);
   }

   public void drawText(FontAsset font, String text, float x, float y, float size, int argb) {
      this.renderer.drawText(font, text, x, y, size, argb);
   }

   public void drawTextWithShadow(FontAsset font, String text, float x, float y, float size, int argb) {
      this.renderer.drawTextWithShadow(font, text, x, y, size, argb);
   }

   public void drawBackdrop(TextureView image, float x, float y, float width, float height, float radius, float opacity) {
      this.renderer.drawBackdrop(image, x, y, width, height, radius, opacity);
   }

   public void pushScissor(float x, float y, float width, float height) {
      this.renderer.pushScissor(x, y, width, height);
   }

   public void popScissor() {
      this.renderer.popScissor();
   }
}
