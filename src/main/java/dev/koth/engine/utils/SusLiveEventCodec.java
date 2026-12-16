package dev.koth.engine.utils;

import java.util.Set;
import net.minecraft.util.Identifier;

public final class SusLiveEventCodec {
   private static final Set<String> FLUIDS = Set.of("water", "lava", "bubble_column");
   private static final Set<String> COMMON = Set.of(
      "dirt",
      "grass_block",
      "sand",
      "red_sand",
      "gravel",
      "clay",
      "pumpkin",
      "carved_pumpkin",
      "melon",
      "tnt",
      "cactus",
      "mycelium",
      "podzol",
      "coarse_dirt",
      "rooted_dirt",
      "moss_block",
      "mud",
      "muddy_mangrove_roots",
      "crimson_nylium",
      "warped_nylium",
      "suspicious_sand",
      "suspicious_gravel",
      "dragon_egg",
      "anvil",
      "chipped_anvil",
      "damaged_anvil",
      "scaffolding"
   );
   private static final Set<String> NATURAL = Set.of(
      "air",
      "cave_air",
      "void_air",
      "stone",
      "deepslate",
      "tuff",
      "granite",
      "diorite",
      "andesite",
      "calcite",
      "netherrack",
      "blackstone",
      "basalt",
      "smooth_basalt",
      "end_stone",
      "dirt",
      "coarse_dirt",
      "rooted_dirt",
      "grass_block",
      "podzol",
      "mycelium",
      "gravel",
      "sand",
      "red_sand",
      "clay",
      "sandstone",
      "red_sandstone",
      "terracotta",
      "dripstone_block",
      "moss_block",
      "mud",
      "snow_block",
      "ice",
      "packed_ice",
      "blue_ice",
      "magma_block",
      "soul_sand",
      "soul_soil",
      "crimson_nylium",
      "warped_nylium",
      "bedrock",
      "obsidian"
   );
   private static final Set<String> NATURAL_CHANGE = Set.of(
      "ice",
      "frosted_ice",
      "snow",
      "snow_block",
      "powder_snow",
      "turtle_egg",
      "frogspawn",
      "sniffer_egg",
      "cobweb",
      "fire",
      "soul_fire",
      "glow_lichen",
      "farmland"
   );
   private static final Set<String> BREAK_CHANGE = Set.of(
      "ice",
      "frosted_ice",
      "snow",
      "snow_block",
      "powder_snow",
      "cobblestone",
      "stone",
      "obsidian",
      "basalt",
      "mushroom_stem",
      "red_mushroom_block",
      "brown_mushroom_block",
      "sculk",
      "sculk_vein",
      "sculk_sensor",
      "sculk_shrieker",
      "mangrove_roots",
      "mangrove_propagule",
      "turtle_egg",
      "frogspawn",
      "sniffer_egg",
      "wither_rose",
      "cobweb",
      "fire",
      "soul_fire",
      "farmland",
      "glow_lichen"
   );
   private static final Set<String> BREAK_NATURAL = Set.of(
      "wheat",
      "carrots",
      "potatoes",
      "beetroots",
      "turtle_egg",
      "sniffer_egg",
      "lily_pad",
      "pointed_dripstone",
      "chorus_flower",
      "chorus_plant",
      "decorated_pot",
      "grass_block",
      "short_grass",
      "tall_grass",
      "fern",
      "large_fern",
      "short_dry_grass",
      "tall_dry_grass"
   );
   private static final String[] PLANT_PARTS = new String[]{
      "grass",
      "fern",
      "flower",
      "tulip",
      "orchid",
      "allium",
      "bluet",
      "daisy",
      "poppy",
      "dandelion",
      "lily",
      "rose",
      "lilac",
      "peony",
      "petals",
      "mushroom",
      "fungus",
      "roots",
      "sprouts",
      "vine",
      "seagrass",
      "kelp",
      "pickle",
      "sugar_cane",
      "cactus",
      "bamboo",
      "lichen",
      "blossom",
      "moss_carpet",
      "hanging_moss",
      "dripleaf",
      "azalea",
      "bush",
      "sapling",
      "propagule",
      "berry",
      "cocoa",
      "coral",
      "leaf_litter",
      "leaves",
      "pitcher",
      "wheat",
      "carrots",
      "potatoes",
      "beetroots",
      "melon_stem",
      "pumpkin_stem",
      "nether_wart",
      "snow",
      "frogspawn",
      "turtle_egg",
      "dripstone",
      "chorus"
   };

   private SusLiveEventCodec() {
   }

   public static String blockIdentifier(Identifier id) {
      if (id == null) {
         return "";
      } else {
         return "minecraft".equals(id.getNamespace()) ? id.getPath() : id.toString();
      }
   }

   public static int blockSoundKind(String path) {
      if (path == null) {
         return -1;
      } else if (path.startsWith("block.chest.")
         || path.startsWith("block.barrel.")
         || path.startsWith("block.shulker_box.")
         || path.startsWith("block.ender_chest.")
         || path.startsWith("block.copper_chest")) {
         return 0;
      } else if (path.startsWith("block.piston.")) {
         return 1;
      } else if (!path.contains("door.")
         && !path.contains("trapdoor.")
         && !path.contains("fence_gate.")
         && !path.startsWith("block.lever.")
         && !path.contains("button.")
         && !path.contains("pressure_plate.")
         && !path.startsWith("block.dispenser.")
         && !path.startsWith("block.crafter.")
         && !path.startsWith("block.comparator.")
         && !path.startsWith("block.tripwire.")
         && !path.startsWith("block.note_block.")
         && !path.startsWith("block.bell.")) {
         if (path.startsWith("block.anvil.use")
            || path.startsWith("block.anvil.land")
            || path.startsWith("block.enchantment_table.")
            || path.startsWith("block.smithing_table.")
            || path.startsWith("block.grindstone.")
            || path.startsWith("block.brewing_stand.")
            || path.startsWith("block.beacon.") && !path.equals("block.beacon.ambient")
            || path.startsWith("block.respawn_anchor.") && !path.equals("block.respawn_anchor.ambient")
            || path.startsWith("block.composter.")
            || path.startsWith("block.lodestone.")
            || path.startsWith("block.chiseled_bookshelf.")
            || path.startsWith("ui.stonecutter.")
            || path.startsWith("ui.loom.")
            || path.startsWith("ui.cartography_table.")) {
            return 5;
         } else if (path.endsWith(".place")) {
            return 4;
         } else {
            return path.endsWith(".break") ? 3 : -1;
         }
      } else {
         return 2;
      }
   }

   public static int worldEventKind(int eventId) {
      return switch (eventId) {
         case 1000, 1001, 1002 -> 2;
         case 1019, 1020, 1021, 1022 -> 19;
         case 1029, 1030, 1031, 1042, 1044, 1500 -> 5;
         case 1505 -> 4;
         case 2001 -> 3;
         case 2004 -> 6;
         default -> -1;
      };
   }

   public static int brokenBlockEventKind(String name) {
      if ("air".equals(name) || "cave_air".equals(name) || "void_air".equals(name)) {
         return 19;
      } else {
         return !"short_grass".equals(name) && !"grass_block".equals(name) && !"tall_grass".equals(name) && !"fern".equals(name) && !"large_fern".equals(name)
            ? 3
            : 8;
      }
   }

   public static int growthKind(String name) {
      if (name == null) {
         return -1;
      } else {
         return switch (name) {
            case "kelp", "kelp_plant" -> 0;
            case "cave_vines", "cave_vines_plant" -> 1;
            case "vine" -> 2;
            case "small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud", "amethyst_cluster" -> 3;
            case "bamboo", "bamboo_sapling" -> 4;
            case "cocoa" -> 5;
            case "bee_nest", "beehive" -> 6;
            case "sweet_berry_bush" -> 7;
            case "pointed_dripstone" -> 8;
            default -> -1;
         };
      }
   }

   private static boolean organic(String name) {
      for (String part : PLANT_PARTS) {
         if (name.contains(part)) {
            return true;
         }
      }

      return false;
   }

   private static boolean woodenDoor(String name) {
      return name.contains("door") && !name.contains("trapdoor") && !name.contains("iron");
   }

   static boolean suppressible(int kind, String name) {
      boolean plate = name.contains("pressure_plate") || name.contains("tripwire");
      if (kind == 2) {
         return woodenDoor(name) || plate || name.contains("bell");
      } else if (kind == 10) {
         return plate || name.contains("redstone_ore") || name.contains("sculk") || name.contains("bell") || woodenDoor(name);
      } else if (kind == 5) {
         return name.contains("composter") || name.equals("event1500");
      } else {
         return kind != 3
            ? false
            : BREAK_NATURAL.contains(name)
               || NATURAL_CHANGE.contains(name)
               || COMMON.contains(name)
               || organic(name)
               || name.endsWith("_leaves")
               || name.startsWith("infested_")
               || name.endsWith("_concrete_powder")
               || woodenDoor(name);
      }
   }

   public static int signal(int kind, String rawName, boolean outsideSimulation, double distance, boolean[] enabledGrowth) {
      String name = rawName == null ? "" : rawName;
      if (kind != 8 && kind != 11 && kind != 12 && kind != 13) {
         return switch (kind) {
            case 0 -> 5;
            case 1 -> 6;
            case 2 -> !suppressible(kind, name) && !name.startsWith("end_gateway") ? 7 : (outsideSimulation ? 2 : -1);
            case 3 -> suppressible(kind, name) ? (outsideSimulation ? 2 : -1) : 12;
            case 4 -> 11;
            case 5 -> name.endsWith(".ambient") ? -1 : (suppressible(kind, name) ? (outsideSimulation ? 2 : -1) : 9);
            case 6 -> distance >= 24.0 ? 10 : -1;
            default -> -1;
            case 9 -> outsideSimulation ? 1 : -1;
            case 10 -> suppressible(kind, name) ? (outsideSimulation ? 2 : -1) : 8;
            case 16 -> outsideSimulation ? 3 : 15;
            case 17 -> 13;
            case 18 -> distance >= 24.0 && explosionRadius(name) > 1 ? 14 : -1;
         };
      } else {
         int growth = growthKind(name);
         if (growth >= 0) {
            if ((kind != 13 || growth == 3) && (enabledGrowth == null || growth >= enabledGrowth.length || enabledGrowth[growth])) {
               return outsideSimulation ? 0 : -1;
            } else {
               return -1;
            }
         } else if (kind == 8) {
            return outsideSimulation ? 0 : -1;
         } else if (kind == 13) {
            return -1;
         } else if (FLUIDS.contains(name)) {
            return outsideSimulation ? 1 : -1;
         } else {
            boolean naturalChange = kind == 12
               ? BREAK_CHANGE.contains(name)
                  || COMMON.contains(name)
                  || name.endsWith("_log")
                  || name.endsWith("_leaves")
                  || name.endsWith("_sapling")
                  || name.startsWith("infested_")
                  || name.endsWith("_concrete_powder")
               : NATURAL_CHANGE.contains(name)
                  || COMMON.contains(name)
                  || name.endsWith("_leaves")
                  || name.startsWith("infested_")
                  || name.endsWith("_concrete_powder")
                  || woodenDoor(name);
            if (!naturalChange && !NATURAL.contains(name) && !name.endsWith("_terracotta")) {
               return distance >= 24.0 ? 11 : -1;
            } else {
               return outsideSimulation ? 2 : -1;
            }
         }
      }
   }

   private static int explosionRadius(String name) {
      if (name.startsWith("r") && name.length() >= 2) {
         try {
            return Integer.parseInt(name.substring(1));
         } catch (NumberFormatException var2) {
            return Integer.MAX_VALUE;
         }
      } else {
         return Integer.MAX_VALUE;
      }
   }
}
