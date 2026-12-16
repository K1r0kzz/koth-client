package dev.koth.combatengine.client.utils.strings;

public final class TextBuffers {
   @Deprecated
   public static String abbreviateString(String text, int limit) {
      return text.length() > limit ? text.substring(0, limit) + "..." : text;
   }

   public static CharSequence abbreviate(CharSequence text, int limit) {
      return (CharSequence)(text.length() <= limit ? text : new TextBuffers.Slice(text, limit));
   }

   public static CharSequence integer(int value) {
      return new TextBuffers.CharArrayView(value);
   }

   public static CharSequence fixed(float value, int decimalPlaces) {
      return new TextBuffers.MutableChars(value, decimalPlaces);
   }

   public static CharSequence range(float first, float second, int decimalPlaces) {
      return new TextBuffers.JoinedBuffers(first, second, decimalPlaces);
   }

   static final class CharArrayView implements CharSequence {
      private final char[] characters;
      private final int length;

      CharArrayView(int value) {
         boolean negative = value < 0;
         int magnitude = negative ? -value : value;
         int digits = negative ? 1 : 0;
         int remaining = magnitude;

         do {
            digits++;
            remaining /= 10;
         } while (remaining > 0);

         this.characters = new char[digits];
         int index = digits - 1;

         do {
            this.characters[index--] = (char)(48 + magnitude % 10);
            magnitude /= 10;
         } while (magnitude > 0);

         if (negative) {
            this.characters[0] = '-';
         }

         this.length = digits;
      }

      @Override
      public int length() {
         return this.length;
      }

      @Override
      public char charAt(int index) {
         return this.characters[index];
      }

      @Override
      public CharSequence subSequence(int start, int end) {
         return new String(this.characters, start, end - start);
      }
   }

   static final class JoinedBuffers implements CharSequence {
      private final TextBuffers.MutableChars first;
      private final TextBuffers.MutableChars second;
      private final int length;

      JoinedBuffers(float first, float second, int decimalPlaces) {
         this.first = new TextBuffers.MutableChars(first, decimalPlaces);
         this.second = new TextBuffers.MutableChars(second, decimalPlaces);
         this.length = this.first.length() + 1 + this.second.length();
      }

      @Override
      public int length() {
         return this.length;
      }

      @Override
      public char charAt(int index) {
         if (index < this.first.length()) {
            return this.first.charAt(index);
         } else {
            return index == this.first.length() ? '-' : this.second.charAt(index - this.first.length() - 1);
         }
      }

      @Override
      public CharSequence subSequence(int start, int end) {
         StringBuilder result = new StringBuilder(end - start);

         for (int index = start; index < end; index++) {
            result.append(this.charAt(index));
         }

         return result;
      }
   }

   static final class MutableChars implements CharSequence {
      private final char[] characters;
      private final int length;

      MutableChars(float value, int decimalPlaces) {
         int scale = 1;

         for (int digit = 0; digit < decimalPlaces; digit++) {
            scale *= 10;
         }

         long rounded = Math.round(value * scale);
         boolean negative = rounded < 0L;
         if (negative) {
            rounded = -rounded;
         }

         long integral = rounded / scale;
         long fractional = rounded % scale;
         int integralDigits = 1;

         for (long remaining = integral; remaining >= 10L; remaining /= 10L) {
            integralDigits++;
         }

         this.length = (negative ? 1 : 0) + integralDigits + 1 + decimalPlaces;
         this.characters = new char[this.length];
         int index = this.length - 1;

         for (int digit = decimalPlaces - 1; digit >= 0; digit--) {
            this.characters[index--] = (char)(48L + fractional % 10L);
            fractional /= 10L;
         }

         this.characters[index--] = '.';

         do {
            this.characters[index--] = (char)(48L + integral % 10L);
            integral /= 10L;
         } while (integral > 0L);

         if (negative) {
            this.characters[index] = '-';
         }
      }

      @Override
      public int length() {
         return this.length;
      }

      @Override
      public char charAt(int index) {
         return this.characters[index];
      }

      @Override
      public CharSequence subSequence(int start, int end) {
         return new String(this.characters, start, end - start);
      }
   }

   static final class Slice implements CharSequence {
      private final CharSequence text;
      private final int cutoff;
      private final int length;

      Slice(CharSequence text, int cutoff) {
         this.text = text;
         this.cutoff = cutoff;
         this.length = cutoff + 3;
      }

      @Override
      public int length() {
         return this.length;
      }

      @Override
      public char charAt(int index) {
         return index < this.cutoff ? this.text.charAt(index) : '.';
      }

      @Override
      public CharSequence subSequence(int start, int end) {
         StringBuilder result = new StringBuilder(end - start);

         for (int index = start; index < end; index++) {
            result.append(this.charAt(index));
         }

         return result;
      }
   }
}
