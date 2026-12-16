package dev.koth.engine.utils;

public final class BloodhoundDecorScoring {
   private BloodhoundDecorScoring() {
   }

   public static int roomStrength(int[] counts) {
      if (counts.length != 6) {
         throw new IllegalArgumentException("six entity categories required");
      } else {
         int types = 0;
         int best = 0;

         for (int count : counts) {
            if (count > 0) {
               types++;
            }
         }

         int decor = counts[0];
         int villagers = counts[1];
         int pets = counts[2];
         if (decor > 0) {
            best = decor >= 3 ? 10 : (decor == 2 ? 6 : 4);
         }

         if (villagers > 0) {
            best = Math.max(best, villagers >= 3 ? 10 : (villagers == 2 ? 7 : 5));
         }

         if (pets > 0) {
            best = Math.max(best, pets >= 2 ? 6 : 4);
         }

         if (counts[3] > 0) {
            best = Math.max(best, 4);
         }

         if (counts[4] > 0) {
            best = Math.max(best, 3);
         }

         if (counts[5] > 0) {
            best = Math.max(best, 5);
         }

         boolean decisive = decor >= 3 || villagers >= 3 || types >= 2 && Math.min(9, best + Math.min(2, types - 1)) >= 8;
         if (decisive && (decor >= 3 || types >= 2)) {
            return decor >= 6 ? 66 : 60;
         } else {
            return 0;
         }
      }
   }
}
