package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.gfx.svg.SvgTextureCache;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.svg.SvgColorMode;
import dev.koth.combatengine.client.render.ui.UiRenderer;

public final class DashboardCanvasPainter implements DashboardPainter {
   private final UiRenderer renderer;
   private final SvgTextureCache svgTextures;
   private final DashboardTransform transform;
   private final TextureView backdrop;
   private final float opacity;
   private final float iconRasterScale;

   public DashboardCanvasPainter(
      UiRenderer renderer, SvgTextureCache svgTextures, DashboardTransform transform, TextureView backdrop, float opacity, float iconRasterScale
   ) {
      this.renderer = renderer;
      this.svgTextures = svgTextures;
      this.transform = transform;
      this.backdrop = backdrop;
      this.opacity = opacity;
      this.iconRasterScale = iconRasterScale;
   }

   @Override
   public void backdropPanel(float x, float y, float width, float height, float radius, int fill, float borderWidth, int border) {
      if (this.backdrop == null) {
         this.panel(x, y, width, height, radius, fill, borderWidth, border);
      } else {
         this.renderer
            .drawBackdrop(
               this.backdrop,
               this.transform.renderX(x),
               this.transform.renderY(y),
               this.transform.renderSize(width),
               this.transform.renderSize(height),
               this.transform.renderSize(radius),
               this.opacity,
               true,
               fill
            );
         if (borderWidth > 0.0F) {
            this.panel(x, y, width, height, radius, 0, borderWidth, border);
         }
      }
   }

   @Override
   public void panel(float x, float y, float width, float height, float radius, int fill, float borderWidth, int border) {
      this.renderer
         .drawRoundedRect(
            this.transform.renderX(x),
            this.transform.renderY(y),
            this.transform.renderSize(width),
            this.transform.renderSize(height),
            this.transform.renderSize(radius),
            DashboardColors.multiplyAlpha(fill, this.opacity),
            this.transform.renderSize(borderWidth),
            DashboardColors.multiplyAlpha(border, this.opacity)
         );
   }

   @Override
   public void roundedRect(float x, float y, float width, float height, float radius, int color) {
      this.renderer
         .drawRoundedRect(
            this.transform.renderX(x),
            this.transform.renderY(y),
            this.transform.renderSize(width),
            this.transform.renderSize(height),
            this.transform.renderSize(radius),
            DashboardColors.multiplyAlpha(color, this.opacity)
         );
   }

   public static FontAsset specialGlyphFont(FontAsset font, char character) {
      if (character == 183) {
         return FontAsset.INTER_MIDDLE_DOT;
      } else if (character == 8212) {
         return font == FontAsset.JETBRAINS_MONO_ITALIC ? FontAsset.JETBRAINS_MONO_ITALIC_EM_DASH : FontAsset.JETBRAINS_MONO_EM_DASH;
      } else {
         return null;
      }
   }

   @Override
   public float textWidth(FontAsset font, CharSequence text, float size) {
      float width = 0.0F;
      int runStart = 0;

      for (int index = 0; index < text.length(); index++) {
         FontAsset special = specialGlyphFont(font, text.charAt(index));
         if (special != null) {
            if (runStart < index) {
               width += this.renderer.measureText(font, text.subSequence(runStart, index), this.transform.renderSize(size));
            }

            width += this.renderer.measureText(special, text.subSequence(index, index + 1), this.transform.renderSize(size));
            runStart = index + 1;
         }
      }

      if (runStart < text.length()) {
         CharSequence tail = runStart == 0 ? text : text.subSequence(runStart, text.length());
         width += this.renderer.measureText(font, tail, this.transform.renderSize(size));
      }

      return width / Math.max(this.transform.viewportScale() * this.transform.zoom() * this.transform.animationScale(), 1.0E-4F);
   }

   @Override
   public void text(FontAsset font, CharSequence text, float x, float y, float size, int color) {
      float cursor = this.transform.renderX(x);
      int effectiveColor = DashboardColors.multiplyAlpha(color, this.opacity);
      int runStart = 0;

      for (int index = 0; index < text.length(); index++) {
         FontAsset special = specialGlyphFont(font, text.charAt(index));
         if (special != null) {
            if (runStart < index) {
               CharSequence run = text.subSequence(runStart, index);
               this.renderer.drawText(font, run, cursor, this.transform.renderY(y), this.transform.renderSize(size), effectiveColor);
               cursor += this.renderer.measureText(font, run, this.transform.renderSize(size));
            }

            CharSequence glyph = text.subSequence(index, index + 1);
            this.renderer.drawText(special, glyph, cursor, this.transform.renderY(y), this.transform.renderSize(size), effectiveColor);
            cursor += this.renderer.measureText(special, glyph, this.transform.renderSize(size));
            runStart = index + 1;
         }
      }

      if (runStart < text.length()) {
         CharSequence tail = runStart == 0 ? text : text.subSequence(runStart, text.length());
         this.renderer.drawText(font, tail, cursor, this.transform.renderY(y), this.transform.renderSize(size), effectiveColor);
      }
   }

   @Override
   public void icon(DashboardIcon icon, float x, float y, float width, float height, float alpha, int tint) {
      this.roundedIcon(icon, x, y, width, height, 0.0F, alpha, tint);
   }

   public void roundedIcon(DashboardIcon icon, float x, float y, float width, float height, float radius, float alpha, int tint) {
      if (this.svgTextures != null) {
         int pixelWidth = Math.max(1, Math.round(width * this.iconRasterScale));
         int pixelHeight = Math.max(1, Math.round(height * this.iconRasterScale));
         TextureView texture = this.svgTextures.getOrSchedule(icon.path, pixelWidth, pixelHeight, icon.colorMode);
         if (texture != null) {
            float effectiveOpacity = alpha * this.opacity;
            float drawWidth = UiRenderer.snapPixel(this.transform.renderSize(width));
            float drawHeight = UiRenderer.snapPixel(this.transform.renderSize(height));
            float drawX = UiRenderer.snapPixel(this.transform.renderX(x) + (this.transform.renderSize(width) - drawWidth) * 0.5F);
            float drawY = UiRenderer.snapPixel(this.transform.renderY(y) + (this.transform.renderSize(height) - drawHeight) * 0.5F);
            if (icon.colorMode == SvgColorMode.ALPHA_MASK) {
               this.renderer.drawMaskedImage(texture, drawX, drawY, drawWidth, drawHeight, this.transform.renderSize(radius), effectiveOpacity, tint);
            } else {
               this.renderer.drawImage(texture, drawX, drawY, drawWidth, drawHeight, this.transform.renderSize(radius), effectiveOpacity);
            }
         }
      }
   }
}
