package dev.koth.engine.utils;

public final class BloodhoundStorageProof {
   private BloodhoundStorageProof() {
   }

   public static boolean allowsRepeatedUse(boolean undergroundOnly, boolean validDepth) {
      return !undergroundOnly || validDepth;
   }

   public static boolean allowsSingleContainerReuse(boolean overworld, boolean undergroundOnly, boolean validDepth, boolean chest) {
      return overworld ? allowsRepeatedUse(undergroundOnly, validDepth) : !chest;
   }

   public static BloodhoundStorageProof.Decision classify(
      int suppressionReason, boolean overworld, boolean validDepth, boolean doubleChest, boolean shulker, boolean repeated, boolean shulkerNearChests
   ) {
      if (suppressionReason != 0) {
         return new BloodhoundStorageProof.Decision(BloodhoundStorageProof.Kind.BASIC, 2, true);
      } else if (doubleChest && overworld && validDepth) {
         return new BloodhoundStorageProof.Decision(BloodhoundStorageProof.Kind.DOUBLE_CHEST, 64, false);
      } else if (!shulker || !repeated && (!shulkerNearChests || !overworld || !validDepth)) {
         return repeated
            ? new BloodhoundStorageProof.Decision(BloodhoundStorageProof.Kind.REUSED_CHEST, 58, false)
            : new BloodhoundStorageProof.Decision(BloodhoundStorageProof.Kind.BASIC, 4, false);
      } else {
         return new BloodhoundStorageProof.Decision(BloodhoundStorageProof.Kind.SHULKER, 62, false);
      }
   }

   public record Decision(BloodhoundStorageProof.Kind kind, int strength, boolean blocked) {
   }

   public static enum Kind {
      DOUBLE_CHEST,
      SHULKER,
      REUSED_CHEST,
      BASIC;
   }
}
