package dev.koth.visuals.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.koth.visuals.annotations.Nullable;

public final class StringSetting extends Setting<String> {
   private final int maxLength;
   @Nullable
   private String placeholder;
   private boolean masked;
   private boolean colorCodes;

   public StringSetting(String id, String name, @Nullable String description, String defaultValue, int maxLength) {
      super(id, name, description, defaultValue);
      this.maxLength = maxLength;
   }

   public int maxLength() {
      return this.maxLength;
   }

   public StringSetting placeholder(String placeholder) {
      this.placeholder = placeholder;
      return this;
   }

   @Nullable
   public String placeholder() {
      return this.placeholder;
   }

   public StringSetting masked() {
      this.masked = true;
      return this;
   }

   public boolean isMasked() {
      return this.masked;
   }

   public StringSetting colorCodes() {
      this.colorCodes = true;
      return this;
   }

   public boolean hasColorCodes() {
      return this.colorCodes;
   }

   protected String sanitize(String text) {
      StringBuilder builder = new StringBuilder(Math.min(text.length(), this.maxLength));
      int totalCharCount = 0;

      while (totalCharCount < text.length()) {
         int codePointAt = text.codePointAt(totalCharCount);
         totalCharCount += Character.charCount(codePointAt);
         if (codePointAt != 10 && codePointAt != 13 && codePointAt != 9) {
            if (Character.isISOControl(codePointAt)) {
               continue;
            }
         } else {
            codePointAt = 32;
         }

         if (builder.length() + Character.charCount(codePointAt) > this.maxLength) {
            break;
         }

         builder.appendCodePoint(codePointAt);
      }

      return builder.toString();
   }

   @Override
   public JsonElement save() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public void load(JsonElement element) {
      if (element.isJsonPrimitive()) {
         this.set(element.getAsString());
      }
   }
}
