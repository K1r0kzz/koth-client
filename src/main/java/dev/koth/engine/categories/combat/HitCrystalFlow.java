package dev.koth.engine.categories.combat;

final class HitCrystalFlow {
   static final int DISABLE = -1;

   private HitCrystalFlow() {
   }

   static int afterAttack(int stage, String mode) {
      if (stage == 0) {
         return 0;
      } else if ("While Held".equals(mode)) {
         return dev.koth.module.combat.HitCrystalBind.repeats() ? 5 : DISABLE;
      } else if ("Infinite".equals(mode)) {
         return 5;
      } else {
         return stage == 4 && "Double Tap".equals(mode) ? 5 : -1;
      }
   }

   static boolean waitsForCrystalDelay(int stage) {
      return stage == 5 || stage == 6;
   }
}
