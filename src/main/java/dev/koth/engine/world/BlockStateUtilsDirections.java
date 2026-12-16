/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class BlockStateUtilsDirections {
    private static final Direction[] directions = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    public static int getOffsetDirections(World world, BlockPos pos) {
        if (world != null && pos != null && BlockStateUtilsDirections.canEmptyState(world, pos) && BlockStateUtilsDirections.canEmptyState(world, pos.up())) {
            int offsetDirections = 0;
            for (Direction direction : directions) {
                BlockPos offset = pos.offset(direction);
                if (world.getBlockState(offset).isOf(Blocks.RESPAWN_ANCHOR) || BlockStateUtilsDirections.canEmptyState(world, offset) || !BlockStateUtilsDirections.canEmptyState(world, offset.up()) && !BlockStateUtilsDirections.canEmptyState(world, offset.up(2))) continue;
                ++offsetDirections;
            }
            return offsetDirections;
        }
        return 0;
    }

    private static boolean canEmptyState(World world, BlockPos pos) {
        BlockState blockState = world.getBlockState(pos);
        return blockState.getCollisionShape((BlockView)world, pos).isEmpty() && blockState.getFluidState().isEmpty();
    }

    public static List<BlockPos> getStateAbsent(World world, BlockPos pos) {
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>(4);
        if (world != null && pos != null) {
            BlockState defaultState = Blocks.OBSIDIAN.getDefaultState();
            for (Direction direction : directions) {
                BlockPos offset = pos.offset(direction);
                BlockState blockState = world.getBlockState(offset);
                if (!blockState.isReplaceable() || !world.canPlace(defaultState, offset, ShapeContext.absent())) continue;
                arrayList.add(offset);
            }
            return arrayList;
        }
        return arrayList;
    }

   public static List<BlockStateUtilsDirections.Hole> getDownSides(World world, BlockPos pos, int downSidesBound, int downSidesLimit) {
      ArrayList arrayList = new ArrayList();
      if (world != null && pos != null && downSidesLimit > 0) {
         int maxCenter = Math.max(0, downSidesBound);
         double downSidesValue = (maxCenter + 0.5) * (maxCenter + 0.5);

         for (int i = -2; i <= 2; i++) {
            for (int j = -maxCenter; j <= maxCenter; j++) {
               for (int k = -maxCenter; k <= maxCenter; k++) {
                  if (!(j * j + k * k + i * i > downSidesValue)) {
                     BlockPos add = pos.add(j, i, k);
                     if (canBlastResistance(world.getBlockState(add.down())) && canEmptyState(world, add)) {
                        BlockStateUtilsDirections.Hole bedrockState = getBedrockState(world, add);
                        if (bedrockState != null && bedrockState.type() != BlockStateUtilsDirections.Type.NONE && bedrockState.openSides() <= 2) {
                           arrayList.add(bedrockState);
                        }
                     }
                  }
               }
            }
         }

         arrayList.sort(
            Comparator.<BlockStateUtilsDirections.Hole>comparingDouble(hole -> hole.feet().getSquaredDistance(pos))
               .thenComparingInt(BlockStateUtilsDirections.Hole::openSides)
         );
         return arrayList.size() > downSidesLimit ? new ArrayList<>(arrayList.subList(0, downSidesLimit)) : arrayList;
      } else {
         return arrayList;
      }
   }

    public static boolean canBlastResistance(BlockState state) {
        return state != null && state.getBlock().getBlastResistance() >= 600.0f;
    }

    public static Hole getBedrockState(World world, BlockPos pos) {
        if (world != null && pos != null) {
            BlockPos down = pos.down();
            BlockState blockState = world.getBlockState(down);
            ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>(4);
            for (Direction direction : directions) {
                arrayList.add(pos.offset(direction));
            }
            if (BlockStateUtilsDirections.canEmptyState(world, pos) && BlockStateUtilsDirections.canEmptyState(world, pos.up()) && BlockStateUtilsDirections.canBlastResistance(blockState)) {
                boolean of = blockState.isOf(Blocks.BEDROCK);
                ArrayList<BlockPos> arrayList2 = new ArrayList<BlockPos>(4);
                for (BlockPos blockPos : arrayList) {
                    BlockState blockState2 = world.getBlockState(blockPos);
                    if (BlockStateUtilsDirections.canBlastResistance(blockState2)) {
                        if (blockState2.isOf(Blocks.BEDROCK)) continue;
                        of = false;
                        continue;
                    }
                    arrayList2.add(blockPos);
                }
                int varSize = arrayList2.size();
                Type type = varSize == 4 ? Type.NONE : (varSize > 0 ? Type.PARTIAL : (of ? Type.BEDROCK : Type.OBSIDIAN));
                return new Hole(pos, type, varSize, List.copyOf(arrayList2));
            }
            return new Hole(pos, Type.NONE, 4, arrayList);
        }
        return null;
    }

    private BlockStateUtilsDirections() {
    }

    public record Hole(BlockPos feet, Type type, int openSides, List<BlockPos> openCells) {
    }

    public static enum Type {
        NONE,
        PARTIAL,
        OBSIDIAN,
        BEDROCK;

    }
}

