package dev.koth.engine.utils;

public final class SusLiveReason {
   private SusLiveReason() {
   }

   public static String format(int signal, int count, String detail, int mobCount) {
      String what = detail == null ? "" : detail;
      String suffix = count >= 2 ? " " + count + "x" : "";

      return switch (signal) {
         case 0 -> growthReason(what);
         case 1 -> "water/lava flowing far beyond your range";
         case 2 -> "blocks changing far beyond your range";
         case 3 -> "hidden light changing far away" + suffix;
         case 4 -> "mobs moving out of your range" + (mobCount >= 2 ? " (" + mobCount + " mobs)" : "");
         case 5 -> container(what) + " opened" + suffix;
         case 6 -> "piston moved" + suffix;
         case 7 -> mechanism(what) + suffix;
         case 8 -> "redstone switching" + suffix;
         case 9 -> workstation(what) + suffix;
         case 10 -> "spawner running far from you" + suffix;
         case 11 -> "someone placing/breaking blocks" + suffix;
         case 12 -> "someone mining here" + suffix;
         case 13 -> "player sounds" + suffix;
         case 14 -> "explosion" + suffix;
         case 15 -> "light changing behind walls" + suffix;
         default -> "activity";
      };
   }

   private static String growthReason(String detail) {
      int kind = SusLiveEventCodec.growthKind(detail);
      if (kind == 3) {
         return "amethyst growing far beyond your range";
      } else if (kind == 6) {
         return "bees making honey far beyond your range";
      } else if (detail.endsWith("_leaves")) {
         return "leaves decaying far beyond your range";
      } else {
         return detail.contains("fire") ? "fire burning far beyond your range" : "plants growing far beyond your range";
      }
   }

   private static String container(String detail) {
      if (detail.contains("barrel")) {
         return "barrel";
      } else if (detail.contains("shulker")) {
         return "shulker box";
      } else {
         return detail.contains("ender_chest") ? "ender chest" : "chest";
      }
   }

   private static String mechanism(String detail) {
      if (detail.contains("lever")) {
         return "lever flipped";
      } else if (detail.contains("trapdoor")) {
         return "trapdoor used";
      } else if (detail.contains("door")) {
         return "door used";
      } else if (detail.contains("button")) {
         return "button pressed";
      } else if (detail.contains("gate")) {
         return "gate used";
      } else if (detail.contains("note_block")) {
         return "note block played";
      } else {
         return !detail.contains("dispenser") && !detail.startsWith("event100") ? "mechanism used" : "dispenser fired";
      }
   }

   private static String workstation(String detail) {
      if (detail.contains("anvil") || detail.matches("event10(29|30|31)")) {
         return "anvil used";
      } else if (detail.contains("enchant")) {
         return "enchanting table used";
      } else if (detail.contains("brewing")) {
         return "brewing stand working";
      } else if (detail.contains("beacon")) {
         return "beacon running";
      } else if (detail.contains("grindstone") || detail.equals("event1042")) {
         return "grindstone used";
      } else {
         return !detail.contains("smithing") && !detail.equals("event1044") ? "workstation used" : "smithing table used";
      }
   }
}
