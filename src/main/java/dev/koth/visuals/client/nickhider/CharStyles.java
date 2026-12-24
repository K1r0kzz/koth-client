package dev.koth.visuals.client.nickhider;

import java.lang.Character.UnicodeScript;
import java.util.Arrays;

final class CharStyles {
   static final int PLAIN = 0;
   static final int SMALL_CAPS = 1;
   static final int FULLWIDTH = 2;
   private static final String SMALL_CAPS_LETTERS = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ";
   private static final String LOOK_ALIKES = "ℂcℊgℋhℌhℍhℎhℐiℑiℒlℓlℕnℙpℚqℛrℜrℝrℤzℨzℬbℭcℯeℰeℱfℳmℴoℹiᵃaᵇbᶜcᵈdᵉeᶠfᵍgʰhⁱiʲjᵏkˡlᵐmⁿnᵒoᵖpʳrˢsᵗtᵘuᵛvʷwˣxʸyᶻz⁰0¹1²2³3⁴4⁵5⁶6⁷7⁸8⁹9₀0₁1₂2₃3₄4₅5₆6₇7₈8₉9";
   private static final int[] KEYS;
   private static final char[] VALUES;

   private CharStyles() {
   }

   static int fold(int codePoint) {
      if (codePoint >= 128) {
         if (codePoint >= 65281 && codePoint <= 65374) {
            return fold(codePoint - 65248);
         } else if (codePoint >= 119808 && codePoint <= 120483) {
            return 97 + (codePoint - 119808) % 52 % 26;
         } else if (codePoint >= 120782 && codePoint <= 120831) {
            return 48 + (codePoint - 120782) % 10;
         } else if (codePoint >= 9398 && codePoint <= 9423) {
            return 97 + codePoint - 9398;
         } else if (codePoint >= 9424 && codePoint <= 9449) {
            return 97 + codePoint - 9424;
         } else if (codePoint >= 9312 && codePoint <= 9320) {
            return 49 + codePoint - 9312;
         } else if (codePoint == 9450) {
            return 48;
         } else {
            int binarySearch = Arrays.binarySearch(KEYS, codePoint);
            return binarySearch >= 0 ? VALUES[binarySearch] : Character.toLowerCase(codePoint);
         }
      } else {
         return codePoint >= 65 && codePoint <= 90 ? codePoint + 32 : codePoint;
      }
   }

   static boolean isWord(int cp, int limit) {
      return limit < 128
         ? limit >= 97 && limit <= 122 || limit >= 48 && limit <= 57 || limit == 95
         : Character.isLetterOrDigit(cp) && UnicodeScript.of(cp) == UnicodeScript.LATIN;
   }

   static boolean ignorable(int cp) {
      return cp >= 128 && Character.getType(cp) == 16;
   }

   static int variant(int cp) {
      if (cp >= 65281 && cp <= 65374) {
         return FULLWIDTH;
      } else {
         return cp >= 128 && "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ".indexOf(cp) >= 0 ? SMALL_CAPS : PLAIN;
      }
   }

   static int restyle(int codePoint, int variant) {
      if (variant != SMALL_CAPS) {
         return variant == FULLWIDTH && codePoint > 32 && codePoint < 127 ? codePoint + 65248 : codePoint;
      } else {
         int restyleCodePoint = codePoint >= 65 && codePoint <= 90 ? codePoint + 32 : codePoint;
         return restyleCodePoint >= 97 && restyleCodePoint <= 122 ? "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ".charAt(restyleCodePoint - 97) : codePoint;
      }
   }

   static int plain(int cp) {
      return cp >= 65281 && cp <= 65374 ? cp - 65248 : cp;
   }

   static {
      int length = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ".length()
         + "ℂcℊgℋhℌhℍhℎhℐiℑiℒlℓlℕnℙpℚqℛrℜrℝrℤzℨzℬbℭcℯeℰeℱfℳmℴoℹiᵃaᵇbᶜcᵈdᵉeᶠfᵍgʰhⁱiʲjᵏkˡlᵐmⁿnᵒoᵖpʳrˢsᵗtᵘuᵛvʷwˣxʸyᶻz⁰0¹1²2³3⁴4⁵5⁶6⁷7⁸8⁹9₀0₁1₂2₃3₄4₅5₆6₇7₈8₉9"
               .length()
            / 2;
      long[] packed = new long[length];
      int count = 0;

      for (int letterIndex = 0; letterIndex < "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ".length(); letterIndex++) {
         char smallCaps = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ".charAt(letterIndex);
         if (smallCaps != 'x') {
            packed[count++] = (long)smallCaps << 16 | 97 + letterIndex;
         }
      }

      for (int pairStart = 0;
         pairStart + 1
            < "ℂcℊgℋhℌhℍhℎhℐiℑiℒlℓlℕnℙpℚqℛrℜrℝrℤzℨzℬbℭcℯeℰeℱfℳmℴoℹiᵃaᵇbᶜcᵈdᵉeᶠfᵍgʰhⁱiʲjᵏkˡlᵐmⁿnᵒoᵖpʳrˢsᵗtᵘuᵛvʷwˣxʸyᶻz⁰0¹1²2³3⁴4⁵5⁶6⁷7⁸8⁹9₀0₁1₂2₃3₄4₅5₆6₇7₈8₉9"
               .length();
         pairStart += 2
      ) {
         packed[count++] = (long)"ℂcℊgℋhℌhℍhℎhℐiℑiℒlℓlℕnℙpℚqℛrℜrℝrℤzℨzℬbℭcℯeℰeℱfℳmℴoℹiᵃaᵇbᶜcᵈdᵉeᶠfᵍgʰhⁱiʲjᵏkˡlᵐmⁿnᵒoᵖpʳrˢsᵗtᵘuᵛvʷwˣxʸyᶻz⁰0¹1²2³3⁴4⁵5⁶6⁷7⁸8⁹9₀0₁1₂2₃3₄4₅5₆6₇7₈8₉9"
                  .charAt(pairStart)
               << 16
            | "ℂcℊgℋhℌhℍhℎhℐiℑiℒlℓlℕnℙpℚqℛrℜrℝrℤzℨzℬbℭcℯeℰeℱfℳmℴoℹiᵃaᵇbᶜcᵈdᵉeᶠfᵍgʰhⁱiʲjᵏkˡlᵐmⁿnᵒoᵖpʳrˢsᵗtᵘuᵛvʷwˣxʸyᶻz⁰0¹1²2³3⁴4⁵5⁶6⁷7⁸8⁹9₀0₁1₂2₃3₄4₅5₆6₇7₈8₉9"
               .charAt(pairStart + 1);
      }

      Arrays.sort(packed, 0, count);
      KEYS = new int[count];
      VALUES = new char[count];

      for (int entryIndex = 0; entryIndex < count; entryIndex++) {
         KEYS[entryIndex] = (int)(packed[entryIndex] >>> 16);
         VALUES[entryIndex] = (char)(packed[entryIndex] & 65535L);
      }
   }
}
