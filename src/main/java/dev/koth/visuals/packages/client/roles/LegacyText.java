package dev.koth.visuals.packages.client.roles;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;
import dev.koth.visuals.annotations.Nullable;

final class LegacyText {
   private LegacyText() {
   }

   static MutableText legacy(String strip, Style withColor) {
      MutableText empty = Text.empty();
      StringBuilder builder = new StringBuilder();
      Style withFormatting = withColor;

      for (int i = 0; i < strip.length(); i++) {
         char ch = strip.charAt(i);
         if ((ch == '&' || ch == 167) && i + 1 < strip.length()) {
            char legacyCh = Character.toLowerCase(strip.charAt(i + 1));
            Style style = null;
            int skip = 1;
            if (legacyCh == '#' && i + 8 <= strip.length() && hex(strip, i + 2)) {
               style = withColor.withColor(TextColor.fromRgb(Integer.parseInt(strip, i + 2, i + 8, 16)));
               skip = 7;
            } else {
               Formatting byCode = Formatting.byCode(legacyCh);
               if (byCode == Formatting.RESET) {
                  style = withColor;
               } else if (byCode != null && byCode.isColor()) {
                  style = withColor.withColor(byCode);
               } else if (byCode != null) {
                  style = withFormatting.withFormatting(byCode);
               }
            }

            if (style != null) {
               flush(empty, builder, withFormatting);
               withFormatting = style;
               i += skip;
               continue;
            }
         }

         builder.append(ch);
      }

      flush(empty, builder, withFormatting);
      return empty;
   }

   private static void flush(MutableText empty, StringBuilder builder, Style style) {
      if (!builder.isEmpty()) {
         empty.append(Text.literal(builder.toString()).setStyle(style));
         builder.setLength(0);
      }
   }

   private static boolean hex(String strip, int from) {
      for (int i = from; i < from + 6; i++) {
         if (Character.digit(strip.charAt(i), 16) < 0) {
            return false;
         }
      }

      return true;
   }

   static String plain(String text) {
      return legacy(text, Style.EMPTY).getString();
   }

   @Nullable
   static MutableText fromName(Text label, String name) {
      ArrayList<Style> styles = new ArrayList<>();
      ArrayList<String> results = new ArrayList<>();
      StringBuilder builder = new StringBuilder();
      label.visit((style, text) -> {
         styles.add(style);
         results.add(text);
         builder.append(text);
         return Optional.empty();
      }, Style.EMPTY);
      int start = find(builder, name);
      if (start < 0) {
         return null;
      } else {
         MutableText empty = Text.empty();
         int length = 0;

         for (int i = 0; i < results.size(); i++) {
            String part = results.get(i);
            int fromNameLength = length + part.length();
            if (fromNameLength > start) {
               String text = length >= start ? part : codesBefore(part, start - length) + part.substring(start - length);
               empty.append(Text.literal(text).setStyle(styles.get(i)));
            }

            length = fromNameLength;
         }

         return empty;
      }
   }

   static int find(CharSequence charSequence, String name) {
      if (name.isEmpty()) {
         return -1;
      } else {
         String lowerCase = charSequence.toString().toLowerCase(Locale.ROOT);
         String text = name.toLowerCase(Locale.ROOT);

         for (int i = lowerCase.indexOf(text); i >= 0; i = lowerCase.indexOf(text, i + 1)) {
            int textLength = i + text.length();
            boolean sameI = i == 0 || !word(lowerCase.charAt(i - 1)) || i >= 2 && lowerCase.charAt(i - 2) == 167;
            boolean aboveLowerCaseLength = textLength >= lowerCase.length() || !word(lowerCase.charAt(textLength)) || lowerCase.charAt(textLength) == 167;
            if (sameI && aboveLowerCaseLength) {
               return i;
            }
         }

         return -1;
      }
   }

   private static boolean word(char ch) {
      return Character.isLetterOrDigit(ch) || ch == '_';
   }

   private static String codesBefore(String text, int length) {
      StringBuilder builder = new StringBuilder();

      for (int i = 0; i + 1 < length; i++) {
         if (text.charAt(i) == 167) {
            Formatting byCode = Formatting.byCode(text.charAt(i + 1));
            if (byCode != null) {
               if (byCode.isColor() || byCode == Formatting.RESET) {
                  builder.setLength(0);
               }

               builder.append('§').append(byCode.getCode());
            }

            i++;
         }
      }

      return builder.toString();
   }
}
