package dev.koth.combatengine.client.hud;

public final class HudLayout {
   private HudLayout() {
   }

   public static float targetContentWidth(float nameWidth, float healthWidth) {
      float width = Math.max(0.0F, nameWidth) + 14.0F + Math.max(0.0F, healthWidth);
      return (float)Math.ceil(Math.max(96.0F, width));
   }

   public static float targetPanelWidth(float contentWidth) {
      return 62.0F + Math.max(96.0F, contentWidth) + 10.0F;
   }

   public static float effectsPanelHeight(int rows) {
      return 54.0F + Math.max(0, rows) * 23.0F;
   }

   public static float centeredLeft(float center, float width) {
      return center - Math.max(0.0F, width) * 0.5F;
   }

   public static float rightAlignedLeft(float right, float width) {
      return right - Math.max(0.0F, width);
   }

   public static float roundWidth(float width) {
      return (float)Math.ceil(Math.max(0.0F, width) / 5.0F) * 5.0F;
   }

   public static float hotbarItemY(float top) {
      return top + 14.0F;
   }

   public static float armorItemY(float top) {
      return top + 14.0F;
   }

   public static float equipmentItemY(float top) {
      return top + 14.0F;
   }

   public static float equipmentLabelY(float top) {
      return top + 13.5F;
   }

   public static int slotIndex(int index, int slotCount) {
      return Math.max(0, Math.min(Math.max(0, slotCount - 1), index));
   }

   public static float clampFraction(float fraction) {
      return Math.max(0.0F, Math.min(1.0F, fraction));
   }
}
