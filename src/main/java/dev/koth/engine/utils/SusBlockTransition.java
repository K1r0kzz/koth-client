package dev.koth.engine.utils;

import java.util.Objects;

final class SusBlockTransition {
   private SusBlockTransition() {
   }

   static boolean isKind10Property(String name) {
      return "powered".equals(name)
         || "lit".equals(name)
         || "extended".equals(name)
         || "triggered".equals(name)
         || "enabled".equals(name)
         || "power".equals(name);
   }

   static boolean kind10PropertyChanged(String name, Object before, Object after) {
      return isKind10Property(name) && !Objects.equals(before, after);
   }

   static boolean growthPropertyIncreased(String name, int before, int after) {
      return ("age".equals(name) || "stage".equals(name) || "honey_level".equals(name) || "berries".equals(name) || "hatch".equals(name)) && after > before;
   }

   static boolean fluidChange(boolean beforeFluid, boolean afterFluid, boolean beforeAir, boolean afterAir, boolean beforeHardening) {
      return (beforeFluid || afterFluid) && ((beforeAir || beforeFluid) && (afterAir || afterFluid) || afterFluid && beforeHardening);
   }

   static boolean naturalAppearance(boolean beforeAir, boolean naturalBlock) {
      return beforeAir && naturalBlock;
   }

   static boolean naturalDisappearance(boolean afterAir, boolean naturalBlock) {
      return afterAir && naturalBlock;
   }

   static int differentBlock(
      boolean afterAir,
      boolean afterReplaceable,
      boolean afterSolidRender,
      boolean beforeAir,
      boolean beforeFluid,
      boolean beforeNatural,
      boolean afterNatural,
      boolean changedToSolidShape
   ) {
      if (afterAir || afterReplaceable && !afterSolidRender) {
         if (beforeAir) {
            return 8;
         } else {
            return beforeNatural ? 8 : 12;
         }
      } else if (!beforeAir && !beforeFluid) {
         return changedToSolidShape ? 14 : 13;
      } else {
         return afterNatural ? 8 : 11;
      }
   }

   static boolean referenceSolidPredicate(boolean solidRender, boolean sentinel, int blockType, int shapeRule, boolean hasAxis, boolean verticalAxis) {
      if (!solidRender) {
         return false;
      } else if (sentinel) {
         return true;
      } else {
         return blockType != 114 && blockType != 115 && blockType != 125 && blockType != 126 && blockType != 129 && blockType != 130 && blockType != 145
            ? shapeRule == 19 && (!hasAxis || verticalAxis)
            : true;
      }
   }

   static int sameBlock(
      boolean waterloggedChanged, boolean barrelWithOpen, boolean openChanged, boolean poweredChanged, boolean berriesIncreased, boolean integerGrowth
   ) {
      if (waterloggedChanged) {
         return 9;
      } else if (barrelWithOpen) {
         return 0;
      } else if (openChanged) {
         return 2;
      } else if (poweredChanged) {
         return 10;
      } else {
         return !berriesIncreased && !integerGrowth ? 13 : 8;
      }
   }
}
