package dev.koth.combatengine.client.hud;

import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.svg.SvgColorMode;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

public final class HudElementLayout {
   private final HudRenderer hud;
   private final UiRenderer renderer;
   private final TextureView backdrop;
   private final float globalScale;
   private final float globalOpacity;
   private float layoutX;
   private float layoutY;
   private float screenX;
   private float screenY;
   private float pivotX;
   private float pivotY;
   private float width;
   private float height;
   private float effectScale = 1.0F;
   private float effectOpacity = 1.0F;
   private float shadowStrength;
   private HudElementType element;

   HudElementLayout(HudRenderer hud, UiRenderer renderer, TextureView backdrop, float globalScale, float opacity) {
      this.hud = hud;
      this.renderer = renderer;
      this.backdrop = backdrop;
      this.globalScale = globalScale;
      this.globalOpacity = Math.max(0.0F, Math.min(1.0F, opacity));
   }

   public void beginElement(HudElementType element, float x, float y, float width, float height) {
      float offset = element == HudElementType.NOTIFICATIONS ? HudRenderer.notificationOffset(height) : 0.0F;
      this.element = element;
      this.layoutX = element.defaultX();
      this.layoutY = element.defaultY() + offset;
      this.width = Math.max(0.0F, width);
      this.height = Math.max(0.0F, height);
      this.screenX = x;
      this.screenY = y + offset * this.globalScale;
      this.pivotX = this.layoutX + this.width * 0.5F;
      this.pivotY = this.layoutY + this.height * 0.5F;
      this.effectScale = 1.0F;
      this.effectOpacity = 1.0F;
      this.shadowStrength = 0.0F;
   }

   public void setAnimation(float scale, float opacity) {
      this.effectScale = Math.max(0.0F, scale);
      this.effectOpacity = Math.max(0.0F, Math.min(1.0F, opacity));
   }

   public void endElement() {
      this.layoutX = 0.0F;
      this.layoutY = 0.0F;
      this.screenX = 0.0F;
      this.screenY = 0.0F;
      this.pivotX = 0.0F;
      this.pivotY = 0.0F;
      this.width = 0.0F;
      this.height = 0.0F;
      this.effectScale = 1.0F;
      this.effectOpacity = 1.0F;
      this.shadowStrength = 0.0F;
      this.element = null;
   }

   public void drawRoundedRect(float x, float y, float width, float height, float radius, int color, float opacity) {
      this.renderer
         .drawRoundedRect(
            this.toScreenX(x),
            this.toScreenY(y),
            this.toScreenLength(width),
            this.toScreenLength(height),
            this.toScreenLength(radius),
            HudRenderer.multiplyAlpha(color, this.globalOpacity * this.effectOpacity * Math.max(0.0F, Math.min(1.0F, opacity)))
         );
   }

   public void drawBackdropRoundedRect(float x, float y, float width, float height, float radius, int color, float opacity) {
      if (this.backdrop == null) {
         this.drawRoundedRect(x, y, width, height, radius, color, opacity);
      } else {
         this.renderer
            .drawBackdrop(
               this.backdrop,
               this.toScreenX(x),
               this.toScreenY(y),
               this.toScreenLength(width),
               this.toScreenLength(height),
               this.toScreenLength(radius),
               this.globalOpacity * this.effectOpacity * Math.max(0.0F, Math.min(1.0F, opacity)),
               false,
               color
            );
      }
   }

   public void drawAccentRect(float x, float y, float width, float height, float radius, float opacity) {
      int light = HudRenderer.multiplyAlpha(-723723, this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity));
      int dark = HudRenderer.multiplyAlpha(-5592402, this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity));
      this.renderer
         .drawGradientRect(
            this.toScreenX(x),
            this.toScreenY(y),
            this.toScreenLength(width),
            this.toScreenLength(height),
            this.toScreenLength(radius),
            this.toScreenLength(radius),
            this.toScreenLength(radius),
            this.toScreenLength(radius),
            light,
            dark,
            dark,
            light
         );
   }

   public void drawHeaderHighlight(float x, float y, float width, float height, float radius, float opacity) {
      if (!(width <= 0.001F) && !(height <= 0.001F)) {
         float alpha = this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity);
         this.renderer
            .drawShadow(
               this.toScreenX(x),
               this.toScreenY(y),
               this.toScreenLength(width),
               this.toScreenLength(height),
               this.toScreenLength(radius),
               this.toScreenLength(6.0F),
               HudRenderer.multiplyAlpha(-2134851392, alpha)
            );
         this.drawAccentRect(x, y, width, height, radius, opacity);
      }
   }

   public void drawGlow(float x, float y, float width, float height, float radius, float blurRadius, int color, float opacity) {
      if (this.shadowStrength > 0.001F) {
         this.renderer
            .drawShadow(
               this.toScreenX(x),
               this.toScreenY(y + 4.0F * this.shadowStrength),
               this.toScreenLength(width),
               this.toScreenLength(height),
               this.toScreenLength(radius),
               this.toScreenLength(blurRadius + 11.0F * this.shadowStrength),
               HudRenderer.multiplyAlpha(-1291845632, this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity) * this.shadowStrength)
            );
      }

      this.renderer
         .drawShadow(
            this.toScreenX(x),
            this.toScreenY(y),
            this.toScreenLength(width),
            this.toScreenLength(height),
            this.toScreenLength(radius),
            this.toScreenLength(blurRadius),
            HudRenderer.multiplyAlpha(color, this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity))
         );
   }

   public void drawText(FontAsset font, CharSequence text, float x, float y, float size, int color, float opacity) {
      this.renderer
         .drawText(
            font,
            text,
            this.toScreenX(x),
            this.toScreenY(y),
            this.toScreenLength(size),
            HudRenderer.multiplyAlpha(color, this.globalOpacity * this.effectOpacity * Math.max(0.0F, Math.min(1.0F, opacity)))
         );
   }

   public void drawTextRight(FontAsset font, CharSequence text, float right, float y, float size, int color, float opacity) {
      this.drawText(font, text, right - this.textWidth(font, text, size), y, size, color, opacity);
   }

   public float textWidth(FontAsset font, CharSequence text, float size) {
      return this.renderer.measureText(font, text, this.toScreenLength(size)) / Math.max(this.globalScale * this.effectScale, 1.0E-4F);
   }

   public float fontHeight(FontAsset font, float size) {
      return this.renderer.measureFontHeight(font, this.toScreenLength(size)) / Math.max(this.globalScale * this.effectScale, 1.0E-4F);
   }

   public float getWidth() {
      return this.width;
   }

   public float getHeight() {
      return this.height;
   }

   public void drawSeparator(float x, float y, float opacity) {
      this.drawRoundedRect(x, y, 1.0F, 9.0F, 0.0F, 1090519039, opacity);
   }

   public void drawIcon(HudIcon icon, float x, float y, float width, float height, int color, float opacity) {
      float density = Math.max(1.0E-4F, 2.0F);
      int rasterWidth = Math.max(1, (int)Math.ceil(width * this.globalScale * density));
      int rasterHeight = Math.max(1, (int)Math.ceil(height * this.globalScale * density));
      TextureView texture = this.hud.svgTextures().getOrSchedule(icon.path, rasterWidth, rasterHeight, icon.mode);
      if (texture != null) {
         float drawWidth = rasterWidth / density;
         float drawHeight = rasterHeight / density;
         float drawX = Math.round((this.toScreenX(x) + (this.toScreenLength(width) - drawWidth) * 0.5F) * density) / density;
         float drawY = Math.round((this.toScreenY(y) + (this.toScreenLength(height) - drawHeight) * 0.5F) * density) / density;
         float alpha = this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity);
         if (icon.mode == SvgColorMode.ALPHA_MASK) {
            this.renderer.drawMaskedImage(texture, drawX, drawY, drawWidth, drawHeight, 0.0F, alpha, color);
         } else {
            this.renderer.drawImage(texture, drawX, drawY, drawWidth, drawHeight, 0.0F, alpha);
         }
      }
   }

   public void drawTexture(TextureView texture, float x, float y, float width, float height, float radius, float opacity) {
      if (texture != null) {
         this.renderer
            .drawImage(
               texture,
               this.toScreenX(x),
               this.toScreenY(y),
               this.toScreenLength(width),
               this.toScreenLength(height),
               this.toScreenLength(radius),
               this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity)
            );
      }
   }

   public void drawTextureRegion(
      TextureView texture, float x, float y, float width, float height, float radius, float opacity, float u0, float v0, float u1, float v1
   ) {
      if (texture != null) {
         this.renderer
            .drawImage(
               texture,
               this.toScreenX(x),
               this.toScreenY(y),
               this.toScreenLength(width),
               this.toScreenLength(height),
               this.toScreenLength(radius),
               this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity),
               u0,
               v0,
               u1,
               v1
            );
      }
   }

   public void drawSnappedTexture(TextureView texture, float x, float y, float size, float opacity) {
      if (texture != null) {
         ItemRenderPlacement placement = HudRenderer.itemPlacement(this.toScreenX(x), this.toScreenY(y), this.toScreenLength(size), 2.0F);
         this.renderer
            .drawImage(
               texture,
               placement.x(),
               placement.y(),
               placement.size(),
               placement.size(),
               0.0F,
               this.globalOpacity * this.effectOpacity * HudRenderer.clampFraction(opacity)
            );
      }
   }

   public void drawItem(ItemStack stack, float x, float y, float size, int seed) {
      float alpha = this.globalOpacity * this.effectOpacity;
      boolean hotbar = this.element == HudElementType.HOTBAR;
      if (this.hud.inventoryPlayer() != null && stack != null && !stack.isEmpty()) {
         if (!hotbar || this.hud.replacesVanillaHotbar()) {
            if (hotbar || !(alpha <= 0.36F)) {
               ItemRenderPlacement placement = HudRenderer.itemPlacement(this.toScreenX(x), this.toScreenY(y), this.toScreenLength(size), 2.0F);
               float drawX = placement.x();
               float drawY = placement.y();
               float drawSize = placement.size();
               this.renderer.drawItem(stack, this.hud.inventoryPlayer(), seed, drawX, drawY, drawSize, alpha);
               float itemScale = drawSize / 16.0F;
               if (stack.isItemBarVisible()) {
                  this.renderer
                     .drawRoundedRect(
                        drawX + 2.0F * itemScale,
                        drawY + 13.0F * itemScale,
                        13.0F * itemScale,
                        2.0F * itemScale,
                        0.0F,
                        HudRenderer.multiplyAlpha(-16777216, alpha)
                     );
                  this.renderer
                     .drawRoundedRect(
                        drawX + 2.0F * itemScale,
                        drawY + 13.0F * itemScale,
                        stack.getItemBarStep() * itemScale,
                        itemScale,
                        0.0F,
                        HudRenderer.multiplyAlpha(0xFF000000 | stack.getItemBarColor(), alpha)
                     );
               }

               float cooldown = this.hud
                  .inventoryPlayer()
                  .getItemCooldownManager()
                  .getCooldownProgress(stack, MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(true));
               if (cooldown > 0.0F) {
                  this.renderer
                     .drawRoundedRect(
                        drawX, drawY + (1.0F - cooldown) * drawSize, drawSize, cooldown * drawSize, 0.0F, HudRenderer.multiplyAlpha(Integer.MAX_VALUE, alpha)
                     );
               }
            }
         }
      }
   }

   public void drawItemCount(String text, float x, float y, float size, int color) {
      float alpha = this.globalOpacity * this.effectOpacity;
      boolean hotbar = this.element == HudElementType.HOTBAR;
      if (text != null && !text.isEmpty()) {
         if (!hotbar || this.hud.replacesVanillaHotbar()) {
            if (hotbar || !(alpha <= 0.36F)) {
               this.renderer
                  .drawMinecraftText(
                     text, this.toScreenX(x), this.toScreenY(y), this.toScreenLength(size) * 8.0F / 9.0F, HudRenderer.multiplyAlpha(color, alpha)
                  );
            }
         }
      }
   }

   private float toScreenX(float x) {
      return this.screenX + (this.pivotX + (x - this.pivotX) * this.effectScale - this.layoutX) * this.globalScale;
   }

   private float toScreenY(float y) {
      return this.screenY + (this.pivotY + (y - this.pivotY) * this.effectScale - this.layoutY) * this.globalScale;
   }

   private float toScreenLength(float length) {
      return length * this.globalScale * this.effectScale;
   }
}
