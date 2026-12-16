package dev.koth.combatengine.client.gui.dashboard;

import dev.koth.combatengine.client.ui.UiRect;

public final class DashboardLayout {
   private DashboardLayout() {
   }

   public static float contentHeight() {
      return 842.0F;
   }

   public static float availableContentHeight() {
      return contentHeight() - 20.0F - 140.0F;
   }

   public static UiRect moduleCard(int index) {
      return new UiRect(346.0F + index % 3 * 509.0F, 102.0F + index / 3 * 74.0F, 493.0F, 63.0F);
   }

   public static float scriptCardX(int index) {
      return 354 + index % 3 * 509;
   }

   public static UiRect configMenuButton(float cardX, float cardY) {
      return new UiRect(cardX + 455.0F, cardY + 17.0F, 22.0F, 22.0F);
   }

   public static float optionGridBottom(float top, int count) {
      return top + 48.0F + Math.max(1, (count + 1) / 2) * 44;
   }

   public static float clampFraction(float value) {
      return Math.clamp(value, 0.0F, 1.0F);
   }

   public static float sliderThumbCenter(float left, float width, float thumbWidth, float value) {
      float halfThumb = thumbWidth * 0.5F;
      float fraction = Math.clamp(value, 0.0F, 1.0F);
      return left + halfThumb + Math.max(0.0F, width - thumbWidth) * fraction;
   }

   public static float sliderValue(float mouseX, float left, float width, float thumbWidth) {
      float travel = Math.max(1.0E-4F, width - thumbWidth);
      return Math.clamp((mouseX - left - thumbWidth * 0.5F) / travel, 0.0F, 1.0F);
   }

   public static int visibleEditorLines() {
      return 35;
   }
}
