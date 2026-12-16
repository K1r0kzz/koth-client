package dev.koth.combatengine.client.gui.widgets;

import dev.koth.combatengine.client.gui.animations.Easing;
import dev.koth.combatengine.client.gui.animations.Tween;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.render.font.FontAsset;
import dev.koth.combatengine.client.render.ui.UiRenderer;
import dev.koth.combatengine.client.settings.ColorSetting;
import dev.koth.combatengine.client.ui.ColorTheme;
import dev.koth.combatengine.client.ui.HintRenderer;
import dev.koth.combatengine.client.utils.strings.TextBuffers;
import java.awt.Color;

public class ColorPickerWidget implements SettingWidget {
   private final ColorSetting setting;
   private float x;
   private float y;
   private boolean expanded = false;
   private final Tween expansion;
   private boolean draggingSaturationBrightness = false;
   private boolean draggingHue = false;
   private boolean draggingAlpha = false;

   public ColorPickerWidget(ColorSetting setting) {
      this.expansion = new Tween(Easing.EASE_OUT_CUBIC, 200.0);
      this.setting = setting;
      this.expansion.start(0.0, 0.0);
   }

   @Override
   public void render(UiRenderer renderer, float x, float y, int mouseX, int mouseY, float opacity) {
      this.x = x;
      this.y = y;
      this.expansion.setTarget(this.expanded ? 1.0 : 0.0);
      float progress = (float)this.expansion.value();
      if (this.draggingSaturationBrightness) {
         this.updateSaturationBrightness(mouseX, mouseY);
      } else if (this.draggingHue) {
         this.updateHue(mouseX);
      } else if (this.draggingAlpha) {
         this.updateAlpha(mouseX);
      }

      float rowX = x + ColorTheme.ROW_INDENT;
      float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
      boolean hovered = ColorTheme.contains(rowX, y, rowWidth, this.height(), mouseX, mouseY);
      if (hovered) {
         CharSequence description = this.setting.getDescription();
         if (description != null && description.length() > 0) {
            HintRenderer.offer(this.setting, this.setting.getLabel(), description, mouseX, mouseY);
         }
      }

      renderer.drawRoundedRect(
         rowX,
         y,
         rowWidth,
         this.height(),
         ColorTheme.ROW_RADIUS,
         ColorTheme.multiplyAlpha((hovered ? ColorTheme.ROW_HOVER : ColorTheme.ROW_BACKGROUND).getRGB(), opacity)
      );
      renderer.drawRoundedRect(rowX, y + 2.0F, 1.5F, this.height() - 4.0F, 0.0F, ColorTheme.multiplyAlpha(ColorTheme.ROW_ACCENT.getRGB(), opacity));
      CharSequence label = TextBuffers.abbreviate(this.setting.getLabel(), 14);
      renderer.drawText(
         FontAsset.INTER_SEMI_BOLD,
         label,
         rowX + ColorTheme.CONTENT_PADDING,
         y + ColorTheme.ROW_HEIGHT / 2.0F - 4.0F,
         6.0F,
         ColorTheme.multiplyAlpha(ColorTheme.PRIMARY_TEXT, opacity)
      );
      float previewX = rowX + rowWidth - ColorTheme.TOGGLE_WIDTH - ColorTheme.CONTENT_PADDING;
      float previewY = y + (ColorTheme.ROW_HEIGHT - ColorTheme.TOGGLE_HEIGHT) / 2.0F;
      renderer.drawRoundedRect(
         previewX,
         previewY,
         ColorTheme.TOGGLE_WIDTH,
         ColorTheme.TOGGLE_HEIGHT,
         ColorTheme.TOGGLE_HEIGHT / 2.3F,
         ColorTheme.multiplyAlpha(this.setting.getArgb(), opacity)
      );
      if (progress > 0.01F) {
         float[] hsb = Color.RGBtoHSB(this.setting.getRed(), this.setting.getGreen(), this.setting.getBlue(), null);
         float pickerY = y + ColorTheme.ROW_HEIGHT;
         float pickerHeight = 60.0F * progress;
         float pickerX = rowX + ColorTheme.CONTENT_PADDING;
         float pickerWidth = rowWidth - ColorTheme.CONTENT_PADDING * 2.0F;
         renderer.drawSaturationBrightness(pickerX, pickerY, pickerWidth, pickerHeight, hsb[0], opacity);
         float saturationX = pickerX + pickerWidth * hsb[1];
         float brightnessY = pickerY + pickerHeight * (1.0F - hsb[2]);
         renderer.drawRoundedRect(saturationX - 2.0F, brightnessY - 2.0F, 4.0F, 4.0F, 2.0F, ColorTheme.multiplyAlpha(Color.WHITE.getRGB(), opacity * progress));
         float hueY = pickerY + pickerHeight + 5.0F * progress;
         renderer.drawHueStrip(pickerX, hueY, pickerWidth, 5.0F * progress, opacity);
         renderer.drawRoundedRect(
            pickerX + pickerWidth * hsb[0] - 2.0F,
            hueY - 2.0F * progress,
            4.0F,
            9.0F * progress,
            2.0F * progress,
            ColorTheme.multiplyAlpha(Color.WHITE.getRGB(), opacity * progress)
         );
         if (this.setting.isAlphaMode()) {
            float alphaY = hueY + 10.0F * progress;
            float red = this.setting.getRed() / 255.0F;
            float green = this.setting.getGreen() / 255.0F;
            float blue = this.setting.getBlue() / 255.0F;
            renderer.drawAlphaStrip(pickerX, alphaY, pickerWidth, 5.0F * progress, red, green, blue, opacity);
            renderer.drawRoundedRect(
               pickerX + pickerWidth * this.setting.getAlphaFraction() - 2.0F,
               alphaY - 2.0F * progress,
               4.0F,
               9.0F * progress,
               2.0F * progress,
               ColorTheme.multiplyAlpha(Color.WHITE.getRGB(), opacity * progress)
            );
         }
      }
   }

   @Override
   public float height() {
      float progress = (float)this.expansion.value();
      float height = ColorTheme.ROW_HEIGHT;
      if (progress > ColorTheme.VISIBLE_ANIMATION_THRESHOLD) {
         float pickerHeight = this.setting.isAlphaMode() ? ColorTheme.COLOR_PICKER_HEIGHT : ColorTheme.COLOR_PICKER_HEIGHT - 10.0F;
         height += pickerHeight * progress;
      }

      return height;
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!InputKey.MOUSE_LEFT.matches(button)) {
         return false;
      } else {
         float rowX = this.x + ColorTheme.ROW_INDENT;
         float rowWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F;
         float previewX = rowX + rowWidth - ColorTheme.TOGGLE_WIDTH - ColorTheme.CONTENT_PADDING;
         float previewY = this.y + (ColorTheme.ROW_HEIGHT - ColorTheme.TOGGLE_HEIGHT) / 2.0F;
         if (ColorTheme.contains(previewX, previewY, ColorTheme.TOGGLE_WIDTH, ColorTheme.TOGGLE_HEIGHT, (float)mouseX, (float)mouseY)) {
            this.expanded = !this.expanded;
            return true;
         } else {
            float progress = (float)this.expansion.value();
            if (this.expanded && progress > ColorTheme.INPUT_ANIMATION_THRESHOLD) {
               float pickerY = this.y + ColorTheme.ROW_HEIGHT;
               float pickerX = rowX + ColorTheme.CONTENT_PADDING;
               float pickerWidth = rowWidth - ColorTheme.CONTENT_PADDING * 2.0F;
               float hueY = pickerY + 65.0F;
               float alphaY = hueY + 10.0F;
               if (ColorTheme.contains(pickerX, pickerY, pickerWidth, 60.0F, (float)mouseX, (float)mouseY)) {
                  this.stopDragging();
                  this.draggingSaturationBrightness = true;
                  this.updateSaturationBrightness(mouseX, mouseY);
                  return true;
               }

               if (ColorTheme.contains(pickerX, hueY, pickerWidth, 5.0F, (float)mouseX, (float)mouseY)) {
                  this.stopDragging();
                  this.draggingHue = true;
                  this.updateHue(mouseX);
                  return true;
               }

               if (this.setting.isAlphaMode() && ColorTheme.contains(pickerX, alphaY, pickerWidth, 5.0F, (float)mouseX, (float)mouseY)) {
                  this.stopDragging();
                  this.draggingAlpha = true;
                  this.updateAlpha(mouseX);
                  return true;
               }
            }

            return false;
         }
      }
   }

   @Override
   public void mouseReleased(double mouseX, double mouseY, int button) {
      if (this.draggingSaturationBrightness || this.draggingHue || this.draggingAlpha) {
         this.setting.notifyChanged();
      }

      this.stopDragging();
   }

   private void stopDragging() {
      this.draggingSaturationBrightness = false;
      this.draggingHue = false;
      this.draggingAlpha = false;
   }

   private void updateSaturationBrightness(double mouseX, double mouseY) {
      float rowX = this.x + ColorTheme.ROW_INDENT;
      float pickerX = rowX + ColorTheme.CONTENT_PADDING;
      float pickerWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F - ColorTheme.CONTENT_PADDING * 2.0F;
      float[] hsb = Color.RGBtoHSB(this.setting.getRed(), this.setting.getGreen(), this.setting.getBlue(), null);
      float pickerY = this.y + ColorTheme.ROW_HEIGHT;
      float saturation = Math.clamp((float)(mouseX - pickerX) / pickerWidth, 0.0F, 1.0F);
      float brightness = Math.clamp(1.0F - (float)(mouseY - pickerY) / 60.0F, 0.0F, 1.0F);
      Color color = Color.getHSBColor(hsb[0], saturation, brightness);
      this.setting.setRedSilently(color.getRed());
      this.setting.setGreenSilently(color.getGreen());
      this.setting.setBlueSilently(color.getBlue());
   }

   private void updateHue(double mouseX) {
      float rowX = this.x + ColorTheme.ROW_INDENT;
      float pickerX = rowX + ColorTheme.CONTENT_PADDING;
      float pickerWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F - ColorTheme.CONTENT_PADDING * 2.0F;
      float[] hsb = Color.RGBtoHSB(this.setting.getRed(), this.setting.getGreen(), this.setting.getBlue(), null);
      float hue = Math.clamp((float)(mouseX - pickerX) / pickerWidth, 0.0F, 1.0F);
      Color color = Color.getHSBColor(hue, hsb[1], hsb[2]);
      this.setting.setRedSilently(color.getRed());
      this.setting.setGreenSilently(color.getGreen());
      this.setting.setBlueSilently(color.getBlue());
   }

   private void updateAlpha(double mouseX) {
      float rowX = this.x + ColorTheme.ROW_INDENT;
      float pickerX = rowX + ColorTheme.CONTENT_PADDING;
      float pickerWidth = ColorTheme.PANEL_WIDTH - ColorTheme.ROW_INDENT - 4.0F - ColorTheme.CONTENT_PADDING * 2.0F;
      this.setting.setAlphaSilently((int)(Math.clamp((float)(mouseX - pickerX) / pickerWidth, 0.0F, 1.0F) * 255.0F));
   }

   public ColorSetting setting() {
      return this.setting;
   }
}
