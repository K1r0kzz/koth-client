package dev.koth.engine.utils;

final class SusFruitCorrelation {
   private SusFruitCorrelation() {
   }

   static int classifyPlacement(int kind, boolean placesFruit) {
      return kind == 11 && placesFruit ? 8 : kind;
   }

   static int classify(int kind, SusFruitCorrelation.Fruit fruit, SusFruitCorrelation.Stem stem, boolean attachedFacesFruit, int age, boolean recentPlace) {
      if (kind == 12 && !recentPlace && fruit != SusFruitCorrelation.Fruit.NONE) {
         boolean matches = switch (stem) {
            case NONE -> false;
            case MELON_ATTACHED -> fruit == SusFruitCorrelation.Fruit.MELON && attachedFacesFruit;
            case PUMPKIN_ATTACHED -> fruit == SusFruitCorrelation.Fruit.PUMPKIN && attachedFacesFruit;
            case MELON_GROWING -> fruit == SusFruitCorrelation.Fruit.MELON && age >= 7;
            case PUMPKIN_GROWING -> fruit == SusFruitCorrelation.Fruit.PUMPKIN && age >= 7;
         };
         return matches ? 8 : kind;
      } else {
         return kind;
      }
   }

   static enum Fruit {
      NONE,
      MELON,
      PUMPKIN;
   }

   static enum Stem {
      NONE,
      MELON_ATTACHED,
      PUMPKIN_ATTACHED,
      MELON_GROWING,
      PUMPKIN_GROWING;
   }
}
