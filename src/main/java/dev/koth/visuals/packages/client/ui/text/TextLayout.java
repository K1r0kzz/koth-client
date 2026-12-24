package dev.koth.visuals.packages.client.ui.text;

import dev.koth.visuals.packages.client.i18n.Translations;
import dev.koth.visuals.render.Font;
import java.util.ArrayList;
import java.util.List;

public final class TextLayout {
   private static final String ELLIPSIS = "…";

   private TextLayout() {
   }

   public static String ellipsize(Font font, String title, float size, float textWidth, float letterSpacing) {
      title = Translations.shown(title);
      Translations.pause();

      String ellipsize;
      try {
         ellipsize = cut(font, title, size, textWidth, letterSpacing);
      } finally {
         Translations.resume();
      }

      return ellipsize;
   }

   private static String cut(Font font, String title, float size, float textWidth, float letterSpacing) {
      if (font.width(title, size, letterSpacing) <= textWidth) {
         return title;
      } else {
         float width = font.width("…", size, letterSpacing);
         int minShownLength = 0;
         int shownLength = title.length();

         while (minShownLength < shownLength) {
            int middle = minShownLength + shownLength + 1 >>> 1;
            if (font.width(title.substring(0, middle), size, letterSpacing) + width <= textWidth) {
               minShownLength = middle;
            } else {
               shownLength = middle - 1;
            }
         }

         String substring = title.substring(0, minShownLength);
         if (!substring.isEmpty() && Character.isHighSurrogate(substring.charAt(substring.length() - 1))) {
            substring = substring.substring(0, substring.length() - 1);
         }

         return substring.stripTrailing() + "…";
      }
   }

   public static List<String> wrap(Font font, String shown, float size, float maxWidth, float letterSpacing) {
      shown = Translations.shown(shown);
      Translations.pause();

      List list;
      try {
         list = lines(font, shown, size, maxWidth, letterSpacing);
      } finally {
         Translations.resume();
      }

      return list;
   }

   private static List<String> lines(Font font, String shown, float size, float maxWidth, float letterSpacing) {
      ArrayList<String> builderTexts = new ArrayList<>();

      for (String text : shown.split("\n", -1)) {
         StringBuilder builder = new StringBuilder();

         for (String substring : text.split(" ")) {
            if (!substring.isEmpty()) {
               String display = builder.isEmpty() ? substring : builder + " " + substring;
               if (font.width(display, size, letterSpacing) <= maxWidth) {
                  builder.setLength(0);
                  builder.append(display);
               } else {
                  if (!builder.isEmpty()) {
                     builderTexts.add(builder.toString());
                     builder.setLength(0);
                  }

                  while (font.width(substring, size, letterSpacing) > maxWidth && substring.length() > 1) {
                     int substringLength = substring.length() - 1;

                     while (substringLength > 1 && font.width(substring.substring(0, substringLength), size, letterSpacing) > maxWidth) {
                        substringLength--;
                     }

                     builderTexts.add(substring.substring(0, substringLength));
                     substring = substring.substring(substringLength);
                  }

                  builder.append(substring);
               }
            }
         }

         builderTexts.add(builder.toString());
      }

      return builderTexts;
   }
}
