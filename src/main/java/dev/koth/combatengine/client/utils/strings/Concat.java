package dev.koth.combatengine.client.utils.strings;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class Concat implements CharSequence {
   private final String value;

   private Concat(String value) {
      this.value = value;
   }

   @Override
   public int length() {
      return this.value.length();
   }

   @Override
   public char charAt(int index) {
      return this.value.charAt(index);
   }

   @Override
   public CharSequence subSequence(int start, int end) {
      return new Concat(this.value.substring(start, end));
   }

   @Override
   public String toString() {
      return this.value;
   }

   public static Concat strings(String... parts) {
      if (parts != null && parts.length != 0) {
         StringBuilder sb = new StringBuilder();

         for (String part : parts) {
            if (part != null) {
               sb.append(part);
            }
         }

         return new Concat(sb.toString());
      } else {
         return new Concat("");
      }
   }

   public static Concat sequences(CharSequence... parts) {
      if (parts != null && parts.length != 0) {
         StringBuilder sb = new StringBuilder();

         for (CharSequence part : parts) {
            if (part != null) {
               sb.append(part);
            }
         }

         return new Concat(sb.toString());
      } else {
         return new Concat("");
      }
   }

   public static Concat sequences(CharSequence a, CharSequence b) {
      return new Concat((a != null ? a.toString() : "") + (b != null ? b.toString() : ""));
   }

   public static Concat integer(int value) {
      return new Concat(Integer.toString(value));
   }

   public static Concat formattedFloat(float value, int decimals) {
      return new Concat(String.format("%." + decimals + "f", value));
   }

   public static boolean containsLowercase(CharSequence text, String query) {
      return text != null && query != null ? text.toString().toLowerCase().contains(query.toLowerCase()) : false;
   }

   public static int compareLowercase(CharSequence a, CharSequence b) {
      if (a == null && b == null) {
         return 0;
      } else if (a == null) {
         return -1;
      } else {
         return b == null ? 1 : a.toString().toLowerCase().compareTo(b.toString().toLowerCase());
      }
   }

   public static boolean contentEquals(CharSequence a, CharSequence b) {
      if (a == null && b == null) {
         return true;
      } else {
         return a != null && b != null ? a.toString().equals(b.toString()) : false;
      }
   }

   public boolean sameRepresentation(Concat other) {
      return other != null && this.value.equals(other.value);
   }

   public Concat lowercaseView() {
      return new Concat(this.value.toLowerCase());
   }

   public static String shortHash(CharSequence input) {
      return shortHash(input != null ? input.toString() : "");
   }

   private static String shortHash(String input) {
      try {
         MessageDigest md = MessageDigest.getInstance("MD5");
         byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < 4; i++) {
            sb.append(String.format("%02x", digest[i]));
         }

         return sb.toString();
      } catch (Exception var5) {
         return Integer.toHexString(input.hashCode());
      }
   }
}
