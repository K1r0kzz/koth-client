package dev.koth.visuals.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.util.Locale;
import dev.koth.visuals.annotations.Nullable;

public final class ColorSetting extends Setting<Integer> {
   private static final String ACCENT = "accent";
   private final boolean alpha;
   private boolean themed;
   private boolean following;

   public ColorSetting(String id, String name, @Nullable String description, int defaultValue, boolean alpha) {
      super(id, name, description, defaultValue);
      this.alpha = alpha;
   }

   public ColorSetting followsAccent() {
      this.themed = true;
      this.following = true;
      return this;
   }

   public boolean themed() {
      return this.themed;
   }

   public boolean following() {
      return this.following;
   }

   public void follow() {
      if (this.themed) {
         this.value = this.defaultValue();
         this.following = true;
      }
   }

   public boolean allowsAlpha() {
      return this.alpha;
   }

   public int argb() {
      return this.following ? ClientBridge.themeFollow(this.defaultValue()) : this.value;
   }

   public Integer get() {
      return this.argb();
   }

   public void set(Integer color) {
      this.following = false;
      super.set(color);
   }

   @Override
   public boolean isDefault() {
      return this.themed ? this.following : super.isDefault();
   }

   @Override
   public void reset() {
      super.reset();
      this.following = this.themed;
   }

   public String hex() {
      int argb = this.argb();
      return this.alpha && argb >>> 24 != 255 ? String.format(Locale.ROOT, "#%08X", argb) : String.format(Locale.ROOT, "#%06X", argb & 16777215);
   }

   protected Integer sanitize(Integer number) {
      return this.alpha ? number : number | 0xFF000000;
   }

   @Override
   public JsonElement save() {
      return new JsonPrimitive(this.following ? "accent" : String.format(Locale.ROOT, "#%08X", this.value));
   }

   @Override
   public void load(JsonElement element) {
      if (element.isJsonPrimitive()) {
         String asString = element.getAsString();
         if (asString.equals("accent")) {
            this.follow();
            return;
         }

         asString = asString.replace("#", "");

         try {
            long time = Long.parseLong(asString, 16);
            this.set((int)(asString.length() <= 6 ? time | 4278190080L : time));
            if (this.themed && this.value.equals(this.defaultValue())) {
               this.following = true;
            }
         } catch (NumberFormatException numberFormatException) {
         }
      }
   }
}
