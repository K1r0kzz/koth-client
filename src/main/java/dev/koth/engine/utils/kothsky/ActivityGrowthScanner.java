package dev.koth.engine.utils.kothsky;

import net.minecraft.block.BeehiveBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

public final class ActivityGrowthScanner {
   public static final int AMETHYST = 0;
   public static final int KELP = 1;
   public static final int CAVE_VINES = 2;
   public static final int VINES = 3;
   public static final int BAMBOO = 4;
   public static final int COCOA = 5;
   public static final int BEE_NEST = 6;

   public ActivityGrowthScanner.Score scan(ClientWorld world, WorldChunk chunk, int enabledKinds) {
      int[] grown = new int[7];
      int ungrown = 0;
      ChunkPos chunkPos = chunk.getPos();
      ChunkSection[] sections = chunk.getSectionArray();
      int minSectionY = chunk.getBottomSectionCoord();
      Mutable cursor = new Mutable();

      for (int i = 0; i < sections.length; i++) {
         ChunkSection section = sections[i];
         if (section != null && !section.isEmpty() && section.hasAny(statex -> isCounted(statex, enabledKinds))) {
            int baseY = minSectionY + i << 4;

            for (int x = 0; x < 16; x++) {
               for (int y = 0; y < 16; y++) {
                  for (int z = 0; z < 16; z++) {
                     BlockState state = section.getBlockState(x, y, z);
                     int kind = growthKind(state);
                     if (kind >= 0 && (enabledKinds & 1 << kind) != 0) {
                        cursor.set(chunkPos.getStartX() + x, baseY + y, chunkPos.getStartZ() + z);
                        int sign = readSign(world, cursor, state, kind);
                        if (sign == 1) {
                           grown[kind]++;
                        } else if (sign == -1) {
                           ungrown |= 1 << kind;
                        }
                     }
                  }
               }
            }
         }
      }

      return new ActivityGrowthScanner.Score(grown, ungrown);
   }

   private static boolean isCounted(BlockState state, int mask) {
      int kind = growthKind(state);
      return kind >= 0 && (mask & 1 << kind) != 0;
   }

   private static int growthKind(BlockState state) {
      Block block = state.getBlock();
      if (block == Blocks.AMETHYST_CLUSTER || isBud(state)) {
         return 0;
      } else if (block == Blocks.KELP) {
         return 1;
      } else if (block == Blocks.CAVE_VINES) {
         return 2;
      } else if (block == Blocks.VINE) {
         return 3;
      } else if (block == Blocks.BAMBOO) {
         return 4;
      } else if (block == Blocks.COCOA) {
         return 5;
      } else {
         return block == Blocks.BEE_NEST ? 6 : -1;
      }
   }

   private static boolean isBud(BlockState state) {
      Block block = state.getBlock();
      return block == Blocks.SMALL_AMETHYST_BUD || block == Blocks.MEDIUM_AMETHYST_BUD || block == Blocks.LARGE_AMETHYST_BUD;
   }

   private static int readSign(ClientWorld world, Mutable at, BlockState state, int kind) {
      return switch (kind) {
         case 0 -> state.isOf(Blocks.AMETHYST_CLUSTER)
            ? 1
            : (
               !state.contains(Properties.FACING)
                  ? 0
                  : (world.getBlockState(at.move(((Direction)state.get(Properties.FACING)).getOpposite())).isOf(Blocks.BUDDING_AMETHYST) ? -1 : 1)
            );
         case 1 -> state.get(Properties.AGE_25) != 25 && world.getBlockState(at.move(Direction.UP)).isOf(Blocks.WATER) ? -1 : 1;
         case 2 -> state.get(Properties.AGE_25) != 25 && world.getBlockState(at.move(Direction.DOWN)).isAir() ? -1 : 1;
         case 3 -> {
            BlockState below = world.getBlockState(at.move(Direction.DOWN));
            yield below.isOf(Blocks.VINE) ? 0 : (!below.isAir() ? 1 : (hangsFromSide(state) ? -1 : 1));
         }
         case 4 -> bambooSign(world, at, state);
         case 5 -> state.get(Properties.AGE_2) == 2 ? 1 : -1;
         case 6 -> state.get(BeehiveBlock.HONEY_LEVEL) == 5 ? 1 : -1;
         default -> 0;
      };
   }

   private static boolean hangsFromSide(BlockState state) {
      return (Boolean)state.get(Properties.NORTH)
         || (Boolean)state.get(Properties.EAST)
         || (Boolean)state.get(Properties.SOUTH)
         || (Boolean)state.get(Properties.WEST);
   }

   private static int bambooSign(ClientWorld world, Mutable at, BlockState state) {
      int x = at.getX();
      int y = at.getY();
      int z = at.getZ();
      BlockState above = world.getBlockState(at.move(Direction.UP));
      if (above.isOf(Blocks.BAMBOO)) {
         return 0;
      } else if ((Integer)state.get(Properties.STAGE) == 1) {
         return 1;
      } else if (above.isAir() && world.getBaseLightLevel(at, 0) >= 9) {
         int height = 1;

         while (height < 16 && world.getBlockState(at.set(x, y - height, z)).isOf(Blocks.BAMBOO)) {
            height++;
         }

         return height < 16 ? -1 : 0;
      } else {
         return 0;
      }
   }

   public record Score(int[] grown, int ungrownMask) {
   }
}
