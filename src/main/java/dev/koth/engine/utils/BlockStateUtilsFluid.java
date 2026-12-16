/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.LavaFluid;
import net.minecraft.fluid.WaterFluid;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;

public final class BlockStateUtilsFluid {
    private static final Direction[] fluidDirections = new Direction[]{Direction.DOWN, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final Direction[] HORIZONTAL_DIRECTIONS = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final double[][] AIM_OFFSET_PAIRS = new double[][]{{0.0, 0.0}, {0.28, 0.28}, {-0.28, 0.28}, {0.28, -0.28}, {-0.28, -0.28}};
    private static final String[] INTERACTABLE_BLOCK_KEYS = new String[]{"door", "fence_gate", "button", "lever", "crafting_table", "anvil", "_bed", "note_block", "repeater", "comparator", "loom", "stonecutter", "grindstone", "cartography", "smithing", "cake", "respawn_anchor", "bell", "daylight", "enchanting", "lectern", "jukebox", "command", "structure", "jigsaw", "crafter", "dispenser", "dropper", "hopper", "chest", "barrel", "shulker"};
    private static final Set<Block> CHEAP_FILLER_BLOCKS = Set.of(Blocks.COBBLESTONE, Blocks.COBBLED_DEEPSLATE, Blocks.STONE, Blocks.DEEPSLATE, Blocks.NETHERRACK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.ANDESITE, Blocks.DIORITE, Blocks.GRANITE, Blocks.TUFF, Blocks.CALCITE, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.END_STONE, Blocks.SANDSTONE, Blocks.RED_SANDSTONE, Blocks.MOSSY_COBBLESTONE, Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS, Blocks.PACKED_MUD, Blocks.CLAY, Blocks.TERRACOTTA, Blocks.SOUL_SOIL);
    private static final Set<Block> VALUABLE_BLOCKS = Set.of(Blocks.DIAMOND_BLOCK, Blocks.EMERALD_BLOCK, Blocks.GOLD_BLOCK, Blocks.IRON_BLOCK, Blocks.NETHERITE_BLOCK, Blocks.LAPIS_BLOCK, Blocks.REDSTONE_BLOCK, Blocks.COAL_BLOCK, Blocks.RAW_IRON_BLOCK, Blocks.RAW_GOLD_BLOCK, Blocks.RAW_COPPER_BLOCK, Blocks.COPPER_BLOCK, Blocks.AMETHYST_BLOCK, Blocks.BUDDING_AMETHYST, Blocks.ANCIENT_DEBRIS, Blocks.OBSIDIAN, Blocks.CRYING_OBSIDIAN, Blocks.MAGMA_BLOCK, Blocks.SPONGE, Blocks.WET_SPONGE, Blocks.TNT);

    static boolean isSameFluidKind(FluidState fluidState, FluidState fluidState2) {
        return BlockStateUtilsFluid.isLava(fluidState) && BlockStateUtilsFluid.isLava(fluidState2) || BlockStateUtilsFluid.isWater(fluidState) && BlockStateUtilsFluid.isWater(fluidState2);
    }

    public static boolean isStandingOverLava(BlockView blockView, Box box, BlockPos pos2, boolean floorFlag) {
        int y = MathHelper.floor((double)(box.minY - 0.01));
        if (pos2.getY() >= y - (floorFlag ? 1 : 0) && pos2.getY() <= y + (floorFlag ? 1 : 0)) {
            int floorValue = MathHelper.floor((double)(box.minX + 0.001));
            int floorLimit = MathHelper.floor((double)(box.maxX - 0.001));
            int floor = MathHelper.floor((double)(box.minZ + 0.001));
            int floor2 = MathHelper.floor((double)(box.maxZ - 0.001));
            for (int i = floorValue; i <= floorLimit; ++i) {
                for (int j = floor; j <= floor2; ++j) {
                    BlockPos blockPos = new BlockPos(i, y, j);
                    boolean floorFlag2 = floorFlag ? Math.abs(blockPos.getX() - pos2.getX()) <= 1 && Math.abs(blockPos.getY() - pos2.getY()) <= 1 && Math.abs(blockPos.getZ() - pos2.getZ()) <= 1 : blockPos.equals((Object)pos2);
                    if (!floorFlag2 || !BlockStateUtilsFluid.hasLavaBelow(blockView, blockPos)) continue;
                    return true;
                }
            }
            return false;
        }
        return false;
    }

    public static boolean isSolidPlaceableBlock(BlockView blockView, BlockPos pos2) {
        BlockState blockState = blockView.getBlockState(pos2);
        if (!(blockState.isAir() || blockState.isReplaceable() || blockState.getBlock() instanceof FluidBlock || blockState.hasBlockEntity())) {
            if (blockState.getOutlineShape(blockView, pos2).isEmpty()) {
                return false;
            }
            String translationKey = blockState.getBlock().getTranslationKey();
            for (String blockTranslationText : INTERACTABLE_BLOCK_KEYS) {
                if (!translationKey.contains(blockTranslationText)) continue;
                return false;
            }
            return true;
        }
        return false;
    }

    public static boolean hasAdjacentFluid(BlockView blockView, BlockPos pos, boolean fluidFlag, Predicate<BlockPos> predicate) {
        if (!BlockStateUtilsFluid.isLavaOrWater(blockView.getFluidState(pos.up())) || fluidFlag && predicate.test(pos.up())) {
            for (Direction direction : HORIZONTAL_DIRECTIONS) {
                BlockPos offset = pos.offset(direction);
                if (!BlockStateUtilsFluid.isLavaOrWater(blockView.getFluidState(offset)) || fluidFlag && predicate.test(offset)) continue;
                return true;
            }
            return false;
        }
        return true;
    }

    public static List<Target> findFluidTargets(BlockView blockView, BlockPos pos, Box box, Vec3d vec, Vec3d vec2) {
        LinkedHashSet<BlockPos> linkedHashSet = new LinkedHashSet<BlockPos>();
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int i = 4; i >= -3; --i) {
            for (int j = -5; j <= 5; ++j) {
                for (int k = -5; k <= 5; ++k) {
                    mutable.set(pos.getX() + j, pos.getY() + i, pos.getZ() + k);
                    FluidState fluidState = blockView.getFluidState((BlockPos)mutable);
                    if (!BlockStateUtilsFluid.isLavaOrWater(fluidState)) continue;
                    BlockPos blockPos = mutable.toImmutable();
                    if (fluidState.isStill()) {
                        if (!BlockStateUtilsFluid.hasReplaceableNeighbor(blockView, blockPos, fluidState)) continue;
                        linkedHashSet.add(blockPos);
                        continue;
                    }
                    arrayList.add(blockPos);
                }
            }
        }
        HashSet<BlockPos> hashSet = new HashSet<BlockPos>();
        HashSet<BlockPos> hashSet2 = new HashSet<BlockPos>();
        for (BlockPos blockPos : arrayList) {
            if (!BlockStateUtilsFluid.isFluidSupplied(blockView, blockPos, blockView.getFluidState(blockPos))) continue;
            hashSet2.add(blockPos);
            if (hashSet.contains(blockPos)) continue;
            BlockStateUtilsFluid.floodFillFlowingFluid(blockView, blockPos, pos, linkedHashSet, hashSet);
        }
        HashMap<BlockPos, Target> hashMap = new HashMap<BlockPos, Target>();
        for (BlockPos blockPos : linkedHashSet) {
            FluidState fluidState2 = blockView.getFluidState(blockPos);
            boolean fluid = BlockStateUtilsFluid.isLava(fluidState2);
            BlockStateUtilsFluid.addTargetIfReplaceable(hashMap, blockView, box, vec, vec2, blockPos, blockPos, Kind.SOURCE, fluid, 9);
            for (Direction direction : fluidDirections) {
                BlockPos offset = blockPos.offset(direction);
                if (!BlockStateUtilsFluid.isReplaceableForFluid(blockView, offset, fluidState2)) continue;
                BlockStateUtilsFluid.addTargetIfReplaceable(hashMap, blockView, box, vec, vec2, offset, blockPos, Kind.SEAL, fluid, 9);
            }
        }
        Box box2 = box.expand(1.25);
        for (BlockPos tickx : arrayList) {
            FluidState fluidState3 = blockView.getFluidState(tickx);
            boolean lava = BlockStateUtilsFluid.isLava(fluidState3);
            if (hashSet2.contains(tickx)) {
                BlockStateUtilsFluid.addTargetIfReplaceable(hashMap, blockView, box, vec, vec2, tickx, tickx, Kind.FLOW, lava, fluidState3.getLevel());
                continue;
            }
            if (!box2.intersects(new Box(tickx))) continue;
            BlockStateUtilsFluid.addTargetIfReplaceable(hashMap, blockView, box, vec, vec2, tickx, tickx, Kind.RECEDING, lava, fluidState3.getLevel());
        }
        ArrayList<Target> arrayList2 = new ArrayList<Target>(hashMap.values());
        arrayList2.sort(Comparator.comparingDouble(Target::score));
        return arrayList2;
    }

    private static void enqueueIfInRange(BlockPos pos, BlockPos pos2, ArrayDeque<BlockPos> arrayDeque, Set<BlockPos> set) {
        if (Math.abs(pos.getX() - pos2.getX()) <= 9 && Math.abs(pos.getY() - pos2.getY()) <= 9 && Math.abs(pos.getZ() - pos2.getZ()) <= 9 && set.add(pos)) {
            arrayDeque.add(pos);
        }
    }

    public static Placement findPlacementToward(BlockView blockView, Vec3d vec, double offsetAbsentFactor, BlockPos pos, Set<Long> set) {
        double offsetAbsentValue = offsetAbsentFactor * offsetAbsentFactor;
        Placement offsetAbsent = null;
        double maxValue = Double.MAX_VALUE;
        block0: for (Direction direction : Direction.values()) {
            BlockPos offset = pos.offset(direction);
            Direction opposite = direction.getOpposite();
            if (set != null && set.contains(BlockStateUtilsFluid.encodePosDirectionKey(pos, opposite)) || !BlockStateUtilsFluid.isSolidPlaceableBlock(blockView, offset)) continue;
            for (double[] offsetAbsentValues : AIM_OFFSET_PAIRS) {
                BlockHitResult raycast;
                double offsetAbsentValue3;
                Vec3d offsetAxis = BlockStateUtilsFluid.getFaceAimPoint(offset, opposite, offsetAbsentValues[0], offsetAbsentValues[1]);
                double squaredDistanceTo = vec.squaredDistanceTo(offsetAxis);
                if (squaredDistanceTo > offsetAbsentValue || squaredDistanceTo >= maxValue || (offsetAbsentValue3 = (double)opposite.getOffsetX() * (vec.x - offsetAxis.x) + (double)opposite.getOffsetY() * (vec.y - offsetAxis.y) + (double)opposite.getOffsetZ() * (vec.z - offsetAxis.z)) <= 0.05 || !BlockStateUtilsFluid.hitMatchesPlacement((HitResult)(raycast = blockView.raycast(new RaycastContext(vec, offsetAxis, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, ShapeContext.absent()))), offset, opposite, pos)) continue;
                offsetAbsent = new Placement(offset, opposite, offsetAxis, pos);
                maxValue = squaredDistanceTo;
                continue block0;
            }
        }
        return offsetAbsent;
    }

    private BlockStateUtilsFluid() {
    }

    public static boolean isLavaOrWater(FluidState fluidState) {
        return BlockStateUtilsFluid.isLava(fluidState) || BlockStateUtilsFluid.isWater(fluidState);
    }

    public static boolean hitMatchesPlacement(HitResult hitResult, BlockPos pos, Direction direction, BlockPos pos2) {
        BlockHitResult blockHitResult;
        block3: {
            block2: {
                if (!(hitResult instanceof BlockHitResult)) break block2;
                blockHitResult = (BlockHitResult)hitResult;
                if (hitResult.getType() == HitResult.Type.BLOCK) break block3;
            }
            return false;
        }
        return blockHitResult.getBlockPos().equals((Object)pos) && blockHitResult.getSide() == direction ? true : blockHitResult.getBlockPos().offset(blockHitResult.getSide()).equals((Object)pos2);
    }

    static boolean isReplaceableForFluid(BlockView blockView, BlockPos pos, FluidState fluidState) {
        BlockState blockState = blockView.getBlockState(pos);
        FluidState fluidState2 = blockState.getFluidState();
        return !fluidState2.isEmpty() ? BlockStateUtilsFluid.isSameFluidKind(fluidState2, fluidState) && !fluidState2.isStill() : blockState.isAir() || blockState.isReplaceable();
    }

    public static int getBlockPlacementPriority(ItemStack stack, boolean oreBurnableFlag) {
        Item item;
        if (stack != null && !stack.isEmpty() && (item = stack.getItem()) instanceof BlockItem) {
            BlockItem blockItem = (BlockItem)item;
            Block block = blockItem.getBlock();
            BlockState defaultState = block.getDefaultState();
            if (block == Blocks.TNT || !defaultState.isOpaqueFullCube() || defaultState.hasBlockEntity()) {
                return -1;
            }
            if (oreBurnableFlag && defaultState.isBurnable()) {
                return -1;
            }
            if (CHEAP_FILLER_BLOCKS.contains(block)) {
                return 4;
            }
            if (VALUABLE_BLOCKS.contains(block) || block.getTranslationKey().contains("_ore")) {
                return 0;
            }
            return block instanceof FallingBlock ? 1 : 2;
        }
        return -1;
    }

    public static boolean isFluidSupplied(BlockView blockView, BlockPos pos, FluidState fluidState) {
        if (fluidState.isStill()) {
            return true;
        }
        if (BlockStateUtilsFluid.isSameFluidKind(blockView.getFluidState(pos.up()), fluidState)) {
            return true;
        }
        for (Direction direction : HORIZONTAL_DIRECTIONS) {
            FluidState fluidState2 = blockView.getFluidState(pos.offset(direction));
            if (!BlockStateUtilsFluid.isSameFluidKind(fluidState2, fluidState) || !fluidState2.isStill() && fluidState2.getLevel() <= fluidState.getLevel()) continue;
            return true;
        }
        return false;
    }

    private static void addTargetIfReplaceable(Map<BlockPos, Target> map, BlockView blockView, Box box, Vec3d vec, Vec3d vec2, BlockPos pos, BlockPos pos2, Kind kind, boolean intersectsReplaceableFlag, int intersectsReplaceableValue) {
        if (!box.intersects(new Box(pos)) && blockView.getBlockState(pos).isReplaceable()) {
            double productDot = BlockStateUtilsFluid.computeTargetScore(kind, intersectsReplaceableFlag, intersectsReplaceableValue, pos, vec, vec2);
            Target blockStateUtilsFluidTarget = map.get(pos);
            if (blockStateUtilsFluidTarget == null || productDot < blockStateUtilsFluidTarget.score()) {
                map.put(pos, new Target(pos, pos2, kind, intersectsReplaceableFlag, intersectsReplaceableValue, productDot));
            }
        }
    }

    public static boolean isWater(FluidState fluidState) {
        return fluidState != null && fluidState.getFluid() instanceof WaterFluid;
    }

    public static boolean isLavaAdjacent(BlockView blockView, BlockPos pos2) {
        return BlockStateUtilsFluid.hasAdjacentFluid(blockView, pos2, false, null);
    }

    public static boolean hasReplaceableNeighbor(BlockView blockView, BlockPos pos, FluidState fluidState) {
        for (Direction direction : fluidDirections) {
            if (!BlockStateUtilsFluid.isReplaceableForFluid(blockView, pos.offset(direction), fluidState)) continue;
            return true;
        }
        return false;
    }

    static double computeTargetScore(Kind kind, boolean productDotFlag, int productDotValue, BlockPos pos, Vec3d vec, Vec3d vec2) {
        double productDotTotal = (productDotFlag ? 0.0 : 4000000.0) + (double)kind.ordinal() * 1000000.0;
        if (kind == Kind.FLOW || kind == Kind.RECEDING) {
            productDotTotal -= (double)productDotValue * 10000.0;
        }
        Vec3d center = Vec3d.ofCenter((Vec3i)pos);
        double squaredDistanceTo = vec.squaredDistanceTo(center);
        double degrees2 = 0.0;
        if (vec2 != null && squaredDistanceTo > 1.0E-6) {
            Vec3d normalize = center.subtract(vec).normalize();
            degrees2 = Math.toDegrees(Math.acos(MathHelper.clamp((double)normalize.dotProduct(vec2), (double)-1.0, (double)1.0)));
        }
        return productDotTotal + squaredDistanceTo * 10.0 + degrees2 * 2.0 - ((double)pos.getY() - vec.y) * 20.0;
    }

    public static boolean hasLavaBelow(BlockView blockView, BlockPos pos) {
        for (int i = 1; i <= 6; ++i) {
            BlockPos down = pos.down(i);
            BlockState blockState = blockView.getBlockState(down);
            FluidState fluidState = blockState.getFluidState();
            if (BlockStateUtilsFluid.isLava(fluidState)) {
                return true;
            }
            if (!fluidState.isEmpty()) {
                return false;
            }
            if (blockState.getCollisionShape(blockView, down).isEmpty()) continue;
            return false;
        }
        return false;
    }

    public static boolean isLava(FluidState fluidState) {
        return fluidState != null && fluidState.getFluid() instanceof LavaFluid;
    }

    public static long encodePosDirectionKey(BlockPos pos, Direction direction) {
        return pos.asLong() * 7L + (long)direction.ordinal();
    }

    public static boolean hasLavaNearby(BlockView blockView, BlockPos pos2, boolean fluidFlag) {
        int fluidLimit = fluidFlag ? 1 : 0;
        for (int i = -fluidLimit; i <= fluidLimit; ++i) {
            for (int j = -fluidLimit; j <= fluidLimit; ++j) {
                for (int k = -fluidLimit; k <= fluidLimit; ++k) {
                    BlockPos add = pos2.add(i, j, k);
                    if (fluidFlag && BlockStateUtilsFluid.isLava(blockView.getFluidState(add))) {
                        return true;
                    }
                    for (Direction direction : Direction.values()) {
                        if (!BlockStateUtilsFluid.isLava(blockView.getFluidState(add.offset(direction)))) continue;
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static Vec3d getFaceAimPoint(BlockPos pos, Direction direction, double offsetAxisValue, double offsetAxisValue2) {
        double x = (double)pos.getX() + 0.5 + (double)direction.getOffsetX() * 0.49;
        double y = (double)pos.getY() + 0.5 + (double)direction.getOffsetY() * 0.49;
        double z = (double)pos.getZ() + 0.5 + (double)direction.getOffsetZ() * 0.49;
        switch (direction.getAxis()) {
            case X: {
                y += offsetAxisValue;
                z += offsetAxisValue2;
                break;
            }
            case Y: {
                x += offsetAxisValue;
                z += offsetAxisValue2;
                break;
            }
            default: {
                x += offsetAxisValue;
                y += offsetAxisValue2;
            }
        }
        return new Vec3d(x, y, z);
    }

    static void floodFillFlowingFluid(BlockView blockView, BlockPos pos, BlockPos pos2, Set<BlockPos> set, Set<BlockPos> hashSet) {
        ArrayDeque<BlockPos> arrayDeque = new ArrayDeque<BlockPos>();
        arrayDeque.add(pos);
        hashSet.add(pos);
        int fluidLevelCounter = 384;
        while (!arrayDeque.isEmpty() && fluidLevelCounter-- > 0) {
            BlockPos blockPos = (BlockPos)arrayDeque.poll();
            FluidState fluidState = blockView.getFluidState(blockPos);
            if (!BlockStateUtilsFluid.isLavaOrWater(fluidState)) continue;
            if (fluidState.isStill()) {
                set.add(blockPos);
                continue;
            }
            BlockPos up = blockPos.up();
            if (BlockStateUtilsFluid.isSameFluidKind(blockView.getFluidState(up), fluidState)) {
                BlockStateUtilsFluid.enqueueIfInRange(up, pos2, arrayDeque, hashSet);
            }
            for (Direction direction : HORIZONTAL_DIRECTIONS) {
                BlockPos offset = blockPos.offset(direction);
                FluidState fluidState2 = blockView.getFluidState(offset);
                if (!BlockStateUtilsFluid.isSameFluidKind(fluidState2, fluidState) || !fluidState2.isStill() && fluidState2.getLevel() <= fluidState.getLevel()) continue;
                BlockStateUtilsFluid.enqueueIfInRange(offset, pos2, arrayDeque, hashSet);
            }
        }
    }

    public static enum Kind {
        SOURCE,
        SEAL,
        FLOW,
        RECEDING;

    }

    public record Placement(BlockPos anchor, Direction face, Vec3d aim, BlockPos cell) {
    }

    public record Target(BlockPos cell, BlockPos fluid, Kind kind, boolean lava, int level, double score) {
    }
}

