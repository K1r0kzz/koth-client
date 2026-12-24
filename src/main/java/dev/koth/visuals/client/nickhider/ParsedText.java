package dev.koth.visuals.client.nickhider;

import java.util.Arrays;
import dev.koth.visuals.annotations.Nullable;

public final class ParsedText {
   static final int MAX_LENGTH = 32;
   private static final int[] LEGACY_COLORS = new int[]{
      0, 170, 43520, 43690, 11141120, 11141290, 16755200, 11184810, 5592405, 5592575, 5635925, 5636095, 16733525, 16733695, 16777045, 16777215
   };
   final String raw;
   final String visible;
   final int[] codepoints;
   @Nullable
   final TextPaint[] paints;
   final boolean hasUpper;
   final boolean hasLower;

   private ParsedText(String raw, int[] codepoints, @Nullable TextPaint[] paints) {
      this.raw = raw;
      this.codepoints = codepoints;
      this.paints = paints;
      this.visible = new String(codepoints, 0, codepoints.length);
      boolean hasUpper = false;
      boolean hasLower = false;

      for (int codepoint : codepoints) {
         hasUpper |= Character.isUpperCase(codepoint);
         hasLower |= Character.isLowerCase(codepoint);
      }

      this.hasUpper = hasUpper;
      this.hasLower = hasLower;
   }

   static ParsedText plain(String replace) {
      return new ParsedText(replace, replace.codePoints().toArray(), null);
   }

   public static ParsedText parse(String fallback) {
      String strip = fallback.strip();
      int[] indices = new int[Math.min(strip.length(), 32)];
      TextPaint[] textPaints = new TextPaint[indices.length];
      int textPaintIndex = 0;
      boolean shouldCopyOfRange = false;
      TextPaint color = null;
      int minStripLength = 0;

      while (minStripLength < strip.length() && textPaintIndex < indices.length) {
         char ch = strip.charAt(minStripLength);
         if ((ch == '&' || ch == 167) && minStripLength + 1 < strip.length()) {
            char parseCh = Character.toLowerCase(strip.charAt(minStripLength + 1));
            if (parseCh == '#' && minStripLength + 8 <= strip.length() && isHex(strip, minStripLength + 2, 6)) {
               color = TextPaint.color(Integer.parseInt(strip, minStripLength + 2, minStripLength + 8, 16));
               shouldCopyOfRange = true;
               minStripLength += 8;
               continue;
            }

            int digit = Character.digit(parseCh, 16);

            byte data = switch (parseCh) {
               case 'k' -> 16;
               case 'l' -> 1;
               case 'm' -> 8;
               case 'n' -> 4;
               case 'o' -> 2;
               default -> 0;
            };
            if (digit >= 0 || data != 0 || parseCh == 'r') {
               color = digit >= 0 ? TextPaint.color(LEGACY_COLORS[digit]) : (data != 0 ? (color == null ? new TextPaint(-1, 0, 0) : color).with(data) : null);
               shouldCopyOfRange = true;
               minStripLength += 2;
               continue;
            }
         }

         int codePointAt = strip.codePointAt(minStripLength);
         minStripLength += Character.charCount(codePointAt);
         if (!Character.isISOControl(codePointAt)) {
            indices[textPaintIndex] = codePointAt;
            textPaints[textPaintIndex] = color;
            textPaintIndex++;
         }
      }

      while (textPaintIndex > 0 && Character.isWhitespace(indices[textPaintIndex - 1])) {
         textPaintIndex--;
      }

      minStripLength = 0;

      while (minStripLength < textPaintIndex && Character.isWhitespace(indices[minStripLength])) {
         minStripLength++;
      }

      return new ParsedText(fallback, Arrays.copyOfRange(indices, minStripLength, textPaintIndex), shouldCopyOfRange ? Arrays.copyOfRange(textPaints, minStripLength, textPaintIndex) : null);
   }

   private static boolean isHex(String strip, int minStripLength, int digits) {
      for (int i = minStripLength; i < minStripLength + digits; i++) {
         if (Character.digit(strip.charAt(i), 16) < 0) {
            return false;
         }
      }

      return true;
   }

   public String visible() {
      return this.visible;
   }

   public boolean isEmpty() {
      return this.codepoints.length == 0;
   }

   public int length() {
      return this.codepoints.length;
   }

   @Nullable
   TextPaint paint(int index) {
      return this.paints == null ? null : this.paints[index];
   }

   public int rgb(int index) {
      TextPaint paint = this.paint(index);
      return paint == null ? -1 : paint.rgb();
   }
}
