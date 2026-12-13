package dev.koth.addon.fx.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.List;

public class ColorSetting extends Setting {
   private final int fallback;
   private int argb;
   public ColorSetting(String name, int argb) { super(name); this.argb = argb; this.fallback = argb; }
   public void setArgb(int argb) { if (this.argb != argb) { this.argb = argb; this.notifyChanged(); } }
   public int argb() { return this.argb; }
   public int rgb() { return this.argb & 0xFFFFFF; }
   public int argbWithAlpha(int alpha) { return (alpha & 0xFF) << 24 | this.argb & 0xFFFFFF; }
   public float[] value() {
      return new float[]{(this.argb >> 16 & 255) / 255F, (this.argb >> 8 & 255) / 255F, (this.argb & 255) / 255F, (this.argb >>> 24) / 255F};
   }
   /** KOTH colours are #RRGGBBAA. */
   public static String hex(int argb) { return String.format("#%06X%02X", argb & 0xFFFFFF, argb >>> 24); }
   @Override public List<JsonElement> kothRow() {
      return List.of(new JsonPrimitive(this.name()), new JsonPrimitive("color"), new JsonPrimitive(hex(this.fallback)), new JsonPrimitive(""));
   }
   @Override public void accept(JsonElement value) {
      if (value == null || !value.isJsonPrimitive()) return;
      String text = value.getAsString().replace("#", "");
      try {
         long parsed = Long.parseLong(text, 16);
         int color = text.length() <= 6 ? (int)(0xFF000000L | parsed) : (int)((parsed & 0xFF) << 24 | parsed >>> 8);
         this.setArgb(color);
      } catch (NumberFormatException ignored) {}
   }
}
