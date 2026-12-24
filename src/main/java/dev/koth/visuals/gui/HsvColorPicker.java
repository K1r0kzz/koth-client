package dev.koth.visuals.gui;

import dev.koth.visuals.hud.animation.AnimationTiming;
import dev.koth.visuals.hud.animation.Spring;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.setting.ColorSetting;
import dev.koth.visuals.render.Canvas;
import dev.koth.visuals.render.ColorUtil;
import dev.koth.visuals.render.FontManager;
import dev.koth.visuals.render.TextAlign;
import dev.koth.visuals.render.TextBaseline;
import dev.koth.visuals.client.sound.UiSound;

public final class HsvColorPicker {
   public static final float SWATCH = 30.0F;
   private static final float FIELD_W = 216.0F;
   private static final float FIELD_H = 118.0F;
   private static final float STRIP_W = 16.0F;
   private static final float GAP = 14.0F;
   private static final float PRESET = 22.0F;
   private static final int[] PRESETS = new int[]{-4944641, -28744, -50340, -11930, -9444427, -11563521, -2234625, -1};
   private static final float CHIP_H = 24.0F;
   private static final int[] HUES = new int[]{-65536, -256, -16711936, -16711681, -16776961, -65281, -65536};
   private final ColorSetting setting;
   private final Spring open = Spring.smooth(0.0F);
   private final Spring hover = Spring.smooth(0.0F);
   private final Spring follow = Spring.snappy(0.0F);
   private final Object chipKey = new Object();
   private boolean expanded;
   private int dragging;
   private float hue;
   private float sat;
   private float val;
   private int lastColor;
   private float swatchX;
   private float swatchY;
   private float fieldX;
   private float fieldY;
   private float hueX;
   private float alphaX;
   private float presetX;

   public HsvColorPicker(ColorSetting setting) {
      this.setting = setting;
      this.syncFromSetting();
   }

   private void syncFromSetting() {
      int color = this.setting.argb();
      float[] hsv = rgbToHsv(color);
      if (hsv[1] > 0.001F && hsv[2] > 0.001F) {
         this.hue = hsv[0];
      }

      this.sat = hsv[1];
      this.val = hsv[2];
      this.lastColor = color;
   }

   public float extraHeight() {
      return 136.0F * this.open.value();
   }

   public boolean expanded() {
      return this.expanded;
   }

   public boolean animating() {
      return !this.open.settled();
   }

   public void renderSwatch(UiContext context, float x, float y) {
      if (this.setting.argb() != this.lastColor) {
         this.syncFromSetting();
      }

      Canvas canvas = context.canvas;
      this.swatchX = x - 30.0F;
      this.swatchY = y - 15.0F;
      boolean hovered = context.hover(this, this.swatchX, this.swatchY, 30.0F, 30.0F, UiContext.CursorShape.HAND);
      float hoverAmount = this.hover.target(!hovered && !this.expanded ? 0.0F : 1.0F).update(AnimationTiming.HOVER.dt(context.dt));
      this.checker(canvas, this.swatchX, this.swatchY, 30.0F, 30.0F, 9.0F);
      canvas.roundRect(this.swatchX, this.swatchY, 30.0F, 30.0F, 9.0F, this.setting.argb());
      canvas.roundRectOutline(this.swatchX, this.swatchY, 30.0F, 30.0F, 9.0F, 1.5F, ColorUtil.lerp(872415231, -855638017, hoverAmount));
      if (this.setting.following()) {
         float labelWidth = canvas.textWidth(FontManager.MEDIUM, "Accent", 12.0F);
         canvas.text(FontManager.MEDIUM, "Accent", this.swatchX - 12.0F, y, 12.0F, ThemePalette.TEXT_2, TextAlign.RIGHT, TextBaseline.MIDDLE);
         canvas.icon("link", this.swatchX - 12.0F - labelWidth - 10.0F, y, 11.0F, ThemePalette.TEXT_3);
      } else {
         canvas.text(FontManager.MEDIUM, this.setting.hex(), this.swatchX - 12.0F, y, 12.0F, ThemePalette.TEXT_2, TextAlign.RIGHT, TextBaseline.MIDDLE);
      }
   }

   public void renderPicker(UiContext context, float x, float y, float width) {
      float openAmount = this.open.target(this.expanded ? 1.0F : 0.0F).update(AnimationTiming.PANEL.dt(context.dt));
      if (!(openAmount <= 0.01F)) {
         Canvas canvas = context.canvas;
         canvas.pushAlpha(Math.min(1.0F, openAmount * 1.4F));
         this.fieldX = x;
         this.fieldY = y + 4.0F;
         this.hueX = this.fieldX + 216.0F + 14.0F;
         this.alphaX = this.hueX + 16.0F + 14.0F;
         this.presetX = (this.setting.allowsAlpha() ? this.alphaX + 16.0F : this.hueX + 16.0F) + 28.0F;
         int hueColor = hsvToRgb(this.hue, 1.0F, 1.0F);
         canvas.roundRectCorners(this.fieldX, this.fieldY, 216.0F, 118.0F, 12.0F, -1, hueColor, -16777216, -16777216);
         canvas.roundRectOutline(this.fieldX, this.fieldY, 216.0F, 118.0F, 12.0F, 1.0F, 536870911);
         float satX = this.fieldX + this.sat * 216.0F;
         float valY = this.fieldY + (1.0F - this.val) * 118.0F;
         this.handle(canvas, satX, valY, 8.0F, this.setting.argb() | 0xFF000000);
         canvas.pushClip(this.hueX, this.fieldY, 16.0F, 118.0F, 8.0F);
         float segmentHeight = 19.666666F;

         for (int i = 0; i < 6; i++) {
            canvas.roundRectCorners(this.hueX, this.fieldY + i * segmentHeight, 16.0F, segmentHeight + 0.5F, 0.0F, HUES[i], HUES[i], HUES[i + 1], HUES[i + 1]);
         }

         canvas.popClip();
         this.handle(canvas, this.hueX + 8.0F, this.fieldY + this.hue * 118.0F, 7.0F, hueColor);
         if (this.setting.allowsAlpha()) {
            this.checker(canvas, this.alphaX, this.fieldY, 16.0F, 118.0F, 8.0F);
            int alphaColor = this.setting.argb() | 0xFF000000;
            canvas.roundRectCorners(this.alphaX, this.fieldY, 16.0F, 118.0F, 8.0F, alphaColor, alphaColor, alphaColor & 16777215, alphaColor & 16777215);
            float alphaFraction = ColorUtil.alpha(this.setting.argb()) / 255.0F;
            this.handle(canvas, this.alphaX + 8.0F, this.fieldY + (1.0F - alphaFraction) * 118.0F, 7.0F, this.setting.argb());
         }

         for (int j = 0; j < PRESETS.length; j++) {
            float presetColX = this.presetX + j % 4 * 32.0F;
            float presetRowY = this.fieldY + 8.0F + j / 4 * 32.0F;
            boolean presetHovered = context.hover(PRESETS[j], presetColX, presetRowY, 22.0F, 22.0F, UiContext.CursorShape.HAND);
            canvas.circle(presetColX + 11.0F, presetRowY + 11.0F, 11.0F + (presetHovered ? 1.5F : 0.0F), PRESETS[j]);
            if (!this.setting.following() && (this.setting.argb() | 0xFF000000) == PRESETS[j]) {
               canvas.ring(presetColX + 11.0F, presetRowY + 11.0F, 14.5F, 1.5F, -419430401);
            }
         }

         if (this.setting.themed()) {
            this.accentChip(context, canvas);
         } else {
            canvas.text(FontManager.MEDIUM, "Presets", this.presetX, this.fieldY + 118.0F - 6.0F, 10.5F, ThemePalette.TEXT_3, TextAlign.LEFT, TextBaseline.BOTTOM);
         }

         canvas.popAlpha();
      }
   }

   private void accentChip(UiContext context, Canvas canvas) {
      float chipWidth = 118.0F;
      float x = this.presetX;
      float y = this.chipY();
      boolean hovered = context.hover(this.chipKey, x, y, chipWidth, 24.0F, UiContext.CursorShape.HAND);
      float followAmount = this.follow.target(this.setting.following() ? 1.0F : 0.0F).update(AnimationTiming.TOGGLE.dt(context.dt));
      float radius = 12.0F;
      canvas.roundRect(x, y, chipWidth, 24.0F, radius, ColorUtil.lerp(318767103, 520093695, hovered ? 1.0F : 0.0F));
      if (followAmount > 0.01F) {
         canvas.pushAlpha(followAmount);
         canvas.glow(x, y, chipWidth, 24.0F, radius, 12.0F, ColorUtil.withAlpha(ThemePalette.VIOLET, 0.3F));
         canvas.roundRectGradient(x, y, chipWidth, 24.0F, radius, 0.0F, ThemePalette.INDIGO, ThemePalette.PURPLE);
         canvas.roundRectCorners(x, y, chipWidth, 24.0F, radius, 721420287, 721420287, 16777215, 16777215);
         canvas.popAlpha();
      }

      canvas.roundRectOutline(x, y, chipWidth, 24.0F, radius, 1.0F, ColorUtil.lerp(486539263, 16777215, followAmount));
      int textColor = ColorUtil.lerp(hovered ? ThemePalette.TEXT : ThemePalette.TEXT_2, ThemePalette.TEXT, followAmount);
      float textWidth = canvas.textWidth(FontManager.SEMIBOLD, "Accent", 11.5F);
      float textX = x + chipWidth / 2.0F - (textWidth + 16.0F) / 2.0F;
      canvas.circle(textX + 5.0F, y + radius, 5.0F, ClientBridge.themeFollow(this.setting.defaultValue()) | 0xFF000000);
      canvas.ring(textX + 5.0F, y + radius, 5.0F, 1.0F, 1090519039);
      canvas.text(FontManager.SEMIBOLD, "Accent", textX + 16.0F, y + radius, 11.5F, textColor, TextAlign.LEFT, TextBaseline.MIDDLE);
   }

   private float chipY() {
      return this.fieldY + 8.0F + 64.0F + 6.0F;
   }

   private void handle(Canvas canvas, float x, float y, float radius, int color) {
      canvas.shadow(x - radius, y - radius, radius * 2.0F, radius * 2.0F, radius, 6.0F, 0.0F, 0.0F, 1.0F, Integer.MIN_VALUE);
      canvas.circle(x, y, radius, -1);
      canvas.circle(x, y, radius - 2.5F, color | 0xFF000000);
   }

   private void checker(Canvas canvas, float x, float y, float width, float height, float radius) {
      canvas.pushClip(x, y, width, height, radius);
      canvas.rect(x, y, width, height, -1644818);
      float cell = 5.0F;

      for (int row = 0; row * cell < height; row++) {
         for (int col = 0; col * cell < width; col++) {
            if ((col + row & 1) == 0) {
               canvas.rect(x + col * cell, y + row * cell, cell, cell, -4671292);
            }
         }
      }

      canvas.popClip();
   }

   public boolean mouseDown(float mouseX, float mouseY) {
      if (mouseX >= this.swatchX && mouseX <= this.swatchX + 30.0F && mouseY >= this.swatchY && mouseY <= this.swatchY + 30.0F) {
         this.expanded = !this.expanded;
         ClientBridge.uiSoundsPlay(this.expanded ? UiSound.EXPAND : UiSound.COLLAPSE);
         return true;
      } else if (this.expanded && !(this.open.value() < 0.5F)) {
         if (inside(mouseX, mouseY, this.fieldX, this.fieldY, 216.0F, 118.0F)) {
            this.dragging = 1;
         } else if (inside(mouseX, mouseY, this.hueX - 4.0F, this.fieldY, 24.0F, 118.0F)) {
            this.dragging = 2;
         } else {
            if (!this.setting.allowsAlpha() || !inside(mouseX, mouseY, this.alphaX - 4.0F, this.fieldY, 24.0F, 118.0F)) {
               if (this.setting.themed() && inside(mouseX, mouseY, this.presetX, this.chipY(), 118.0F, 24.0F)) {
                  if (!this.setting.following()) {
                     this.setting.follow();
                     this.syncFromSetting();
                     ClientBridge.uiSoundsPlay(UiSound.CLICK);
                  }

                  return true;
               }

               for (int i = 0; i < PRESETS.length; i++) {
                  float presetPosX = this.presetX + i % 4 * 32.0F;
                  float presetPosY = this.fieldY + 8.0F + i / 4 * 32.0F;
                  if (inside(mouseX, mouseY, presetPosX, presetPosY, 22.0F, 22.0F)) {
                     int baseAlpha = this.setting.allowsAlpha() ? this.setting.argb() & 0xFF000000 : -16777216;
                     this.setting.set(baseAlpha | PRESETS[i] & 16777215);
                     this.syncFromSetting();
                     ClientBridge.uiSoundsPlay(UiSound.CLICK);
                     return true;
                  }
               }

               return false;
            }

            this.dragging = 3;
         }

         this.mouseDrag(mouseX, mouseY);
         return true;
      } else {
         return false;
      }
   }

   public void mouseDrag(float mouseX, float mouseY) {
      switch (this.dragging) {
         case 1:
            this.sat = clamp01((mouseX - this.fieldX) / 216.0F);
            this.val = 1.0F - clamp01((mouseY - this.fieldY) / 118.0F);
            this.apply();
            break;
         case 2:
            this.hue = clamp01((mouseY - this.fieldY) / 118.0F);
            this.apply();
            break;
         case 3:
            int alpha = Math.round((1.0F - clamp01((mouseY - this.fieldY) / 118.0F)) * 255.0F);
            this.setting.set(alpha << 24 | this.setting.argb() & 16777215);
            this.lastColor = this.setting.argb();
      }
   }

   public void mouseUp() {
      this.dragging = 0;
   }

   public void collapse() {
      this.expanded = false;
   }

   private void apply() {
      int alphaBits = this.setting.argb() & 0xFF000000;
      this.setting.set(alphaBits | hsvToRgb(this.hue, this.sat, this.val) & 16777215);
      this.lastColor = this.setting.argb();
   }

   private static boolean inside(float x, float y, float rectX, float rectY, float rectWidth, float rectHeight) {
      return x >= rectX && y >= rectY && x <= rectX + rectWidth && y <= rectY + rectHeight;
   }

   private static float clamp01(float progress) {
      return progress < 0.0F ? 0.0F : Math.min(progress, 1.0F);
   }

   public static int hsvToRgb(float h, float sat, float val) {
      float scaledHue = h % 1.0F * 6.0F;
      int sector = (int)Math.floor(scaledHue);
      float fraction = scaledHue - sector;
      float hsvToRgbVal = val * (1.0F - sat);
      float otherVal = val * (1.0F - sat * fraction);
      float nextVal = val * (1.0F - sat * (1.0F - fraction));
      float r;
      float g;
      float localVal;
      switch (sector % 6) {
         case 0:
            r = val;
            g = nextVal;
            localVal = hsvToRgbVal;
            break;
         case 1:
            r = otherVal;
            g = val;
            localVal = hsvToRgbVal;
            break;
         case 2:
            r = hsvToRgbVal;
            g = val;
            localVal = nextVal;
            break;
         case 3:
            r = hsvToRgbVal;
            g = otherVal;
            localVal = val;
            break;
         case 4:
            r = nextVal;
            g = hsvToRgbVal;
            localVal = val;
            break;
         default:
            r = val;
            g = hsvToRgbVal;
            localVal = otherVal;
      }

      return ColorUtil.argb(1.0F, r, g, localVal);
   }

   public static float[] rgbToHsv(int color) {
      float r = ColorUtil.red(color) / 255.0F;
      float g = ColorUtil.green(color) / 255.0F;
      float blue = ColorUtil.blue(color) / 255.0F;
      float max = Math.max(r, Math.max(g, blue));
      float min = Math.min(r, Math.min(g, blue));
      float deltaMax = max - min;
      float hue = 0.0F;
      if (deltaMax > 1.0E-6F) {
         if (max == r) {
            hue = (g - blue) / deltaMax % 6.0F;
         } else if (max == g) {
            hue = (blue - r) / deltaMax + 2.0F;
         } else {
            hue = (r - g) / deltaMax + 4.0F;
         }

         hue /= 6.0F;
         if (hue < 0.0F) {
            hue++;
         }
      }

      return new float[]{hue, max <= 0.0F ? 0.0F : deltaMax / max, max};
   }
}
