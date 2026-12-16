package dev.koth.engine.utils;

final class SusDoorMobOnly {
   private SusDoorMobOnly() {
   }

   static int classify(int kind, boolean nearbyEvent19, boolean worldAvailable, boolean backed, boolean newBlockIsDoor, boolean mobOnly) {
      if (kind != 11) {
         return kind;
      } else {
         boolean ambient = !nearbyEvent19 && (!worldAvailable || !backed && !newBlockIsDoor || !mobOnly);
         return ambient ? 19 : kind;
      }
   }
}
