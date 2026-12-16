package dev.koth.combatengine.client.ui;

public record UiId(long value) {
   private static final long FNV_OFFSET_BASIS = -3750763034362895579L;
   private static final long FNV_PRIME = 1099511628211L;
   public static final UiId NONE;
   public static final UiId ROOT;
   private static int emptyCheckState;

   public UiId child(CharSequence label) {
      long hash = this.value == 0L ? -3750763034362895579L : this.value;

      for (int index = 0; index < label.length(); index++) {
         char character = label.charAt(index);
         if (character < 128) {
            hash = appendByte(hash, character);
         } else if (character < 2048) {
            hash = appendByte(hash, 192 | character >> 6);
            hash = appendByte(hash, 128 | character & '?');
         } else if (Character.isHighSurrogate(character) && index + 1 < label.length() && Character.isLowSurrogate(label.charAt(index + 1))) {
            int codePoint = Character.toCodePoint(character, label.charAt(++index));
            hash = appendByte(hash, 240 | codePoint >> 18);
            hash = appendByte(hash, 128 | codePoint >> 12 & 63);
            hash = appendByte(hash, 128 | codePoint >> 6 & 63);
            hash = appendByte(hash, 128 | codePoint & 63);
         } else if (Character.isSurrogate(character)) {
            hash = appendByte(hash, 63);
         } else {
            hash = appendByte(hash, 224 | character >> '\f');
            hash = appendByte(hash, 128 | character >> 6 & 63);
            hash = appendByte(hash, 128 | character & '?');
         }
      }

      hash = (hash ^ 255L) * 1099511628211L;
      return new UiId(hash == 0L ? 1L : hash);
   }

   private static long appendByte(long hash, int value) {
      return (hash ^ value & 255L) * 1099511628211L;
   }

   public UiId child(int index) {
      return this.child(Integer.toString(index));
   }

   public boolean isEmpty() {
      int guard = emptyCheckGuard();
      int comparison = Long.compare(this.value, 0L);
      return guard != 0 ? comparison != 0 : comparison == 0;
   }

   public static void setEmptyCheckState(int state) {
      emptyCheckState = state;
   }

   public static int getEmptyCheckState() {
      return emptyCheckState;
   }

   public static int emptyCheckGuard() {
      return getEmptyCheckState() == 0 ? 55 : 0;
   }

   static {
      if (emptyCheckGuard() != 0) {
         setEmptyCheckState(57);
      }

      NONE = new UiId(0L);
      ROOT = new UiId(-3750763034362895579L);
   }
}
