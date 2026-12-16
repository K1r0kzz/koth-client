package dev.koth.engine.utils;

final class SusC0684Classifier {
   private SusC0684Classifier() {
   }

   static Boolean predicate(String id, boolean solidRender, boolean hasAxis, boolean verticalAxis) {
      if (id == null) {
         return null;
      } else if (id.endsWith("_ore") || id.equals("ancient_debris")) {
         return SusBlockTransition.referenceSolidPredicate(solidRender, false, 145, 0, hasAxis, verticalAxis);
      } else if (id.endsWith("shulker_box")) {
         return SusBlockTransition.referenceSolidPredicate(solidRender, false, 3, 0, hasAxis, verticalAxis);
      } else if (id.contains(":")) {
         return null;
      } else if (id.startsWith("infested_")) {
         boolean brickFamily = id.contains("brick");
         return SusBlockTransition.referenceSolidPredicate(solidRender, !brickFamily, brickFamily ? 128 : 0, 0, hasAxis, verticalAxis);
      } else if (id.equals("piston_head")
         || id.equals("moving_piston")
         || id.equals("pale_moss_block")
         || id.equals("pale_moss_carpet")
         || id.equals("pale_hanging_moss")
         || id.equals("sandstone")
         || id.equals("red_sandstone")
         || id.equals("tuff")
         || id.equals("granite")
         || id.equals("diorite")
         || id.equals("andesite")
         || id.equals("raw_copper_block")
         || id.equals("resin_clump")) {
         return SusBlockTransition.referenceSolidPredicate(solidRender, true, 0, 0, hasAxis, verticalAxis);
      } else if (id.equals("stone") || id.equals("bee_nest")) {
         return SusBlockTransition.referenceSolidPredicate(solidRender, true, 0, 0, hasAxis, verticalAxis);
      } else if (isPlainTreeMaterial(id)) {
         return SusBlockTransition.referenceSolidPredicate(solidRender, true, 0, 0, hasAxis, verticalAxis);
      } else if (isTreeDescriptor(id)) {
         return SusBlockTransition.referenceSolidPredicate(solidRender, false, 63, 0, hasAxis, verticalAxis);
      } else if (!id.contains("deepslate")
         || id.endsWith("_ore")
         || !id.contains("cobbled_deepslate")
            && !id.contains("deepslate_brick")
            && !id.contains("deepslate_tile")
            && !id.contains("polished_deepslate")
            && !id.contains("chiseled_deepslate")) {
         int knownDescriptorType = switch (id) {
            case "trial_spawner", "vault" -> 120;
            case "heavy_core" -> 121;
            case "reinforced_deepslate" -> 116;
            case "end_portal_frame" -> 119;
            case "budding_amethyst" -> 113;
            case "cobweb" -> 122;
            case "gilded_blackstone" -> 123;
            case "crying_obsidian" -> 124;
            case "suspicious_sand", "suspicious_gravel" -> 127;
            case "sponge", "wet_sponge" -> 100;
            case "bell" -> 34;
            case "calibrated_sculk_sensor" -> 14;
            case "amethyst_block" -> 98;
            default -> -1;
         };
         if (knownDescriptorType >= 0) {
            return SusBlockTransition.referenceSolidPredicate(solidRender, false, knownDescriptorType, 0, hasAxis, verticalAxis);
         } else if (isKnownExcludedDescriptor(id)) {
            return SusBlockTransition.referenceSolidPredicate(solidRender, false, 0, 0, hasAxis, verticalAxis);
         } else if (isKnownExcludedFamily(id)) {
            return SusBlockTransition.referenceSolidPredicate(solidRender, false, 0, 0, hasAxis, verticalAxis);
         } else if (id.equals("spawner")) {
            return SusBlockTransition.referenceSolidPredicate(solidRender, false, 49, 20, hasAxis, verticalAxis);
         } else {
            int shapeRule = switch (id) {
               case "sculk", "sculk_vein" -> 2;
               case "sculk_sensor" -> 3;
               case "sculk_shrieker", "sculk_catalyst" -> 4;
               case "moss_block", "moss_carpet", "spore_blossom", "big_dripleaf", "big_dripleaf_stem", "small_dripleaf" -> 5;
               case "small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud", "amethyst_cluster" -> 6;
               default -> 0;
            };
            if (shapeRule != 0) {
               return SusBlockTransition.referenceSolidPredicate(solidRender, false, 0, shapeRule, hasAxis, verticalAxis);
            } else {
               int blockType;
               if (id.equals("copper_chest")) {
                  blockType = 5;
               } else if (id.equals("ender_chest")) {
                  blockType = 4;
               } else if (id.equals("barrel")) {
                  blockType = 2;
               } else if (!id.equals("chest") && !id.equals("trapped_chest")) {
                  blockType = switch (id) {
                     case "calcite" -> 114;
                     case "smooth_basalt" -> 115;
                     case "netherrack" -> 125;
                     case "magma_block" -> 126;
                     case "snow_block" -> 129;
                     case "pointed_dripstone", "dripstone_block" -> 130;
                     case "deepslate" -> 0;
                     default -> -1;
                  };
               } else {
                  blockType = 1;
               }

               if (id.equals("deepslate")) {
                  shapeRule = 19;
               } else if (blockType < 0) {
                  return SusBlockTransition.referenceSolidPredicate(solidRender, true, 0, 0, hasAxis, verticalAxis);
               }

               return SusBlockTransition.referenceSolidPredicate(solidRender, false, blockType, shapeRule, hasAxis, verticalAxis);
            }
         }
      } else {
         return SusBlockTransition.referenceSolidPredicate(solidRender, false, 70, 0, hasAxis, verticalAxis);
      }
   }

   private static boolean isPlainTreeMaterial(String id) {
      for (String tree : new String[]{
         "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped"
      }) {
         if (id.equals(tree + "_log")
            || id.equals(tree + "_wood")
            || id.equals(tree + "_stem")
            || id.equals(tree + "_hyphae")
            || id.equals(tree + "_button")
            || id.equals(tree + "_pressure_plate")) {
            return true;
         }
      }

      return false;
   }

   private static boolean isTreeDescriptor(String id) {
      if (!id.equals("bamboo_block") && !id.equals("bamboo_mosaic") && !id.equals("bamboo_mosaic_slab") && !id.equals("bamboo_mosaic_stairs")) {
         for (String tree : new String[]{
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak", "bamboo", "crimson", "warped"
         }) {
            if (id.equals(tree + "_planks")
               || id.equals("stripped_" + tree + "_log")
               || id.equals("stripped_" + tree + "_wood")
               || id.equals("stripped_" + tree + "_stem")
               || id.equals("stripped_" + tree + "_hyphae")
               || id.startsWith(tree + "_")
                  && (
                     id.endsWith("_slab")
                        || id.endsWith("_stairs")
                        || id.endsWith("_fence")
                        || id.endsWith("_fence_gate")
                        || id.endsWith("_door")
                        || id.endsWith("_trapdoor")
                  )) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private static boolean isKnownExcludedDescriptor(String id) {
      return switch (id) {
         case "furnace", "smoker", "blast_furnace", "hopper", "dispenser", "dropper", "crafter", "piston", "sticky_piston", "observer", "repeater", "comparator", "redstone_wire", "redstone_torch", "redstone_wall_torch", "redstone_block", "daylight_detector", "target", "lever", "tripwire_hook", "tripwire", "tnt", "slime_block", "honey_block", "note_block", "jukebox", "lightning_rod", "powered_rail", "detector_rail", "activator_rail", "rail", "glowstone", "shroomlight", "ochre_froglight", "verdant_froglight", "pearlescent_froglight", "end_rod", "redstone_lamp", "sea_lantern", "copper_bulb", "exposed_copper_bulb", "weathered_copper_bulb", "oxidized_copper_bulb", "waxed_copper_bulb", "waxed_exposed_copper_bulb", "waxed_weathered_copper_bulb", "waxed_oxidized_copper_bulb", "lantern", "soul_lantern", "torch", "wall_torch", "soul_torch", "soul_wall_torch", "copper_torch", "copper_wall_torch", "candle", "candle_cake", "white_candle", "orange_candle", "magenta_candle", "light_blue_candle", "yellow_candle", "lime_candle", "pink_candle", "gray_candle", "light_gray_candle", "cyan_candle", "purple_candle", "blue_candle", "brown_candle", "green_candle", "red_candle", "black_candle", "white_candle_cake", "orange_candle_cake", "magenta_candle_cake", "light_blue_candle_cake", "yellow_candle_cake", "lime_candle_cake", "pink_candle_cake", "gray_candle_cake", "light_gray_candle_cake", "cyan_candle_cake", "purple_candle_cake", "blue_candle_cake", "brown_candle_cake", "green_candle_cake", "red_candle_cake", "black_candle_cake", "jack_o_lantern" -> true;
         case "farmland", "wheat", "carrots", "potatoes", "beetroots", "torchflower_crop", "pitcher_crop", "nether_wart", "attached_melon_stem", "attached_pumpkin_stem", "melon_stem", "pumpkin_stem", "sugar_cane", "cactus", "bamboo", "bamboo_sapling", "kelp", "kelp_plant", "cocoa", "sweet_berry_bush", "cave_vines", "cave_vines_plant", "crafting_table", "stonecutter", "smithing_table", "loom", "cartography_table", "fletching_table", "grindstone", "composter", "anvil", "chipped_anvil", "damaged_anvil", "enchanting_table", "brewing_stand", "beacon", "conduit", "respawn_anchor", "lodestone", "lectern", "bookshelf", "chiseled_bookshelf", "campfire", "soul_campfire", "decorated_pot", "cauldron", "water_cauldron", "lava_cauldron", "powder_snow_cauldron", "player_head", "player_wall_head", "skeleton_skull", "skeleton_wall_skull", "wither_skeleton_skull", "wither_skeleton_wall_skull", "zombie_head", "zombie_wall_head", "creeper_head", "creeper_wall_head", "dragon_head", "dragon_wall_head", "piglin_head", "piglin_wall_head", "flower_pot", "beehive", "copper_golem_statue", "cake", "creaking_heart", "dried_ghast", "ladder", "scaffolding", "hay_block", "dirt_path", "chain", "iron_bars", "iron_door", "iron_trapdoor", "obsidian", "iron_block", "gold_block", "diamond_block", "emerald_block", "netherite_block", "lapis_block", "coal_block" -> true;
         default -> id.endsWith("_bed")
            || id.endsWith("_banner")
            || id.startsWith("potted_")
            || id.endsWith("_sign") && !id.endsWith("_hanging_sign")
            || id.endsWith("_shelf")
            || id.endsWith("_carpet")
            || id.endsWith("_wool")
            || id.contains("tuff") && !id.equals("tuff");
      };
   }

   private static boolean isKnownExcludedFamily(String id) {
      return id.equals("cobblestone")
         || id.contains("cobblestone")
         || id.contains("blackstone")
         || id.contains("nether_brick")
         || id.contains("purpur")
         || id.contains("end_stone_brick")
         || id.contains("prismarine")
         || id.contains("quartz") && !id.endsWith("_ore")
         || id.contains("sandstone")
         || id.contains("mud_brick")
         || id.equals("packed_mud")
         || id.equals("bricks")
         || id.startsWith("brick_")
         || id.contains("stone_brick")
         || id.contains("polished_basalt")
         || id.contains("glazed_terracotta")
         || id.contains("terracotta")
         || id.contains("concrete")
         || id.equals("tinted_glass")
         || id.contains("glass")
         || id.contains("resin") && !id.equals("resin_clump")
         || id.equals("honeycomb_block")
         || id.equals("dried_kelp_block")
         || id.contains("copper") && !id.endsWith("_ore") && !id.equals("raw_copper_block")
         || id.equals("smooth_stone")
         || id.equals("smooth_stone_slab")
         || id.equals("stone_slab")
         || id.equals("stone_stairs")
         || id.startsWith("polished_") && (id.contains("andesite") || id.contains("diorite") || id.contains("granite"));
   }
}
