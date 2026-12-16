/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;
import net.minecraft.util.math.BlockPos.Mutable;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.Direction.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

import dev.koth.engine.utils.DeltaHeadroomUtils;
import dev.koth.engine.utils.GapSupportData;
import dev.koth.engine.utils.GridAStarSearch;
import dev.koth.engine.utils.ProofSupportUtils;
import dev.koth.engine.utils.SlidingPulseUtils;
import dev.koth.engine.utils.SolidUnknownUtils;
import dev.koth.engine.utils.TakeoffCorridorCheck;
import dev.koth.engine.utils.WalkableRegionAnalyzer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.block.AbstractCauldronBlock;
import net.minecraft.block.BambooBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.ComposterBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.HopperBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.MagmaBlock;
import net.minecraft.block.PowderSnowBlock;
import net.minecraft.block.SweetBerryBushBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.fluid.FluidState;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;

public final class WalkRouteFinder {
    public static long gapJumpOkCount;
    public static long vetoedEdgeCount;
    public static long gapJumpRejectedCount;
    private static final MinecraftClient MC_CLIENT;
    private static volatile PathDiagnostics lastPathDiagnostics;
    private static volatile long[] lastFailedFootprint;
    private static final HashSet<Long> VETOED_POS_KEYS;
    public static final int[] STAND_Y_OFFSETS_NARROW;
    public static final int[] STAND_Y_OFFSETS_WIDE;
    private static volatile EdgeVeto edgeVeto;
    private static volatile long searchStartPosKey;

    static boolean isShapeFlushToSide(Box box, Direction direction) {
        return switch (direction) {
            case Direction.NORTH -> {
                if (box.minZ <= 0.01 && box.maxZ < 0.5) {
                    yield true;
                }
                yield false;
            }
            case Direction.SOUTH -> {
                if (box.maxZ >= 0.99 && box.minZ > 0.5) {
                    yield true;
                }
                yield false;
            }
            case Direction.WEST -> {
                if (box.minX <= 0.01 && box.maxX < 0.5) {
                    yield true;
                }
                yield false;
            }
            case Direction.EAST -> {
                if (box.maxX >= 0.99 && box.minX > 0.5) {
                    yield true;
                }
                yield false;
            }
            default -> false;
        };
    }

    private static double getHeuristicDistance(BlockPos pos, BlockPos pos2) {
        double maxAbs = Math.max(Math.abs(pos.getX() - pos2.getX()), Math.abs(pos.getZ() - pos2.getZ()));
        return maxAbs + 0.4 * (double)Math.abs(pos.getY() - pos2.getY());
    }

    public static boolean isUnsafeSlipperyStand(BlockView blockView, BlockPos pos) {
        if (blockView != null && SlidingPulseUtils.isHighFriction(blockView.getBlockState(pos.down()).getBlock().getSlipperiness())) {
            for (Direction direction : Direction.Type.HORIZONTAL) {
                BlockState blockState = blockView.getBlockState(pos.offset(direction));
                if (!blockState.getFluidState().isEmpty() && blockState.getCollisionShape(blockView, pos.offset(direction)).isEmpty()) {
                    return true;
                }
                if (!WalkRouteFinder.isAirBesideFlowingWater(blockView, pos.offset(direction))) continue;
                return true;
            }
            return false;
        }
        return false;
    }

    public static RoutePreflight preflightRoute(BlockView blockView, List<BlockPos> list, Set<Long> set, Set<Long> set2, DeltaHeadroomUtils.Hint hint) {
        if (blockView != null && list != null && !list.isEmpty()) {
            ArrayList<RouteStep> arrayList = new ArrayList<RouteStep>();
            for (int i = 1; i < list.size(); ++i) {
                RouteStep collisionShape = WalkRouteFinder.classifyStep(blockView, list.get(i - 1), list.get(i), set, set2, hint);
                arrayList.add(collisionShape);
                if (collisionShape.result() == DeltaHeadroomUtils.Result.OK && DeltaHeadroomUtils.hasPrimitive(collisionShape.kind())) continue;
                return new RoutePreflight(false, List.copyOf(arrayList), i, collisionShape.result());
            }
            return new RoutePreflight(true, List.copyOf(arrayList), -1, DeltaHeadroomUtils.Result.OK);
        }
        return new RoutePreflight(false, List.of(), 0, DeltaHeadroomUtils.Result.UNSUPPORTED_GEOMETRY);
    }

    private static boolean hasStandableBlockBelow(BlockView blockView, BlockPos pos) {
        for (int i = 0; i <= 2; ++i) {
            if (!WalkRouteFinder.isStandable(blockView, pos.down(i))) continue;
            return true;
        }
        return false;
    }

    public static boolean isPartialHeightBlock(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof FenceGateBlock && state.contains((Property)Properties.OPEN) && ((Boolean)state.get((Property)Properties.OPEN)).booleanValue()) {
            return false;
        }
        return block instanceof TrapdoorBlock && state.contains((Property)Properties.OPEN) && (Boolean)state.get((Property)Properties.OPEN) == false && state.contains((Property)Properties.BLOCK_HALF) && state.get((Property)Properties.BLOCK_HALF) == BlockHalf.BOTTOM ? false : block instanceof HopperBlock || block instanceof FenceBlock || block instanceof WallBlock || block instanceof FenceGateBlock || block instanceof TrapdoorBlock || block instanceof AbstractCauldronBlock || block instanceof ComposterBlock;
    }

    public static List<BlockPos> findPath(BlockPos pos, BlockPos pos2) {
        return WalkRouteFinder.findPathWithBudget(pos, pos2, Integer.MAX_VALUE);
    }

    private static List<BlockPos> reconstructPath(Map<Long, Long> map, long blockPosValue, BlockPos pos) {
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>();
        long botCrystalText = blockPosValue;
        while (botCrystalText != pos.asLong()) {
            arrayList.add(BlockPos.fromLong((long)botCrystalText));
            Long camefrom = map.get(botCrystalText);
            if (camefrom == null) break;
            botCrystalText = camefrom;
        }
        arrayList.add(pos);
        Collections.reverse(arrayList);
        return arrayList;
    }

    public static List<BlockPos> findPathToAny(BlockPos pos, Collection<BlockPos> collection) {
        ClientWorld world = WalkRouteFinder.MC_CLIENT.world;
        if (world != null && !collection.isEmpty()) {
            HashSet<Long> hashSet = new HashSet<Long>();
            int pathFootprintBound = 10000;
            int maxValue = Integer.MAX_VALUE;
            for (BlockPos blockPos : collection) {
                hashSet.add(blockPos.asLong());
                pathFootprintBound = Math.max(pathFootprintBound, WalkRouteFinder.getSearchBudget(pos, blockPos));
                int spotBound = Math.max(Math.abs(pos.getX() - blockPos.getX()), Math.abs(pos.getZ() - blockPos.getZ())) + Math.abs(pos.getY() - blockPos.getY()) * 2;
                maxValue = Math.min(maxValue, spotBound);
            }
            ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>(collection);
            VETOED_POS_KEYS.clear();
            GridAStarSearch.Result cost = GridAStarSearch.searchPath(pos.asLong(), hashSet, pathFootprintBound, 1.5, key -> {
                List<BlockPos> var3x = WalkRouteFinder.getNeighborMoves((BlockView)world, BlockPos.fromLong((long)key));
                long[] var4x = new long[var3x.size()];
                for (int var5x = 0; var5x < var4x.length; ++var5x) {
                    var4x[var5x] = var3x.get(var5x).asLong();
                }
                return var4x;
            }, (pathFootprintValue, pathFootprintValue2) -> 1.0 + 0.4 * (double)Math.abs(BlockPos.unpackLongY((long)pathFootprintValue2) - BlockPos.unpackLongY((long)pathFootprintValue)), goalList -> {
                BlockPos var3x = BlockPos.fromLong((long)goalList);
                double var4x = Double.MAX_VALUE;
                for (BlockPos var7x : arrayList) {
                    var4x = Math.min(var4x, WalkRouteFinder.getHeuristicDistance(var3x, var7x));
                }
                return var4x;
            });
            lastPathDiagnostics = new PathDiagnostics(cost.expanded(), pathFootprintBound, cost.isPath(), cost.budgetExhausted(), cost.openRemaining(), maxValue);
            long[] lArray = lastFailedFootprint = cost.isPath() ? null : WalkRouteFinder.appendVetoedKeys(cost.footprint());
            if (!cost.isPath()) {
                return null;
            }
            ArrayList<BlockPos> arrayList2 = new ArrayList<BlockPos>(cost.path().size());
            for (long pathItem : cost.path()) {
                arrayList2.add(BlockPos.fromLong((long)pathItem));
            }
            return arrayList2;
        }
        return null;
    }

    public static boolean hasOpenNeighborInWorld(BlockPos pos) {
        ClientWorld world = WalkRouteFinder.MC_CLIENT.world;
        return WalkRouteFinder.hasOpenHorizontalNeighbor((BlockView)world, pos);
    }

    public static GapSupportData getGapSupport(BlockView blockView, RouteStep routeStep) {
        GapSupportData gapSupport;
        BlockPos to = routeStep.to();
        BlockPos from = routeStep.from();
        BlockState blockState = blockView.getBlockState(to.down());
        VoxelShape collisionShape = blockState.getCollisionShape(blockView, to.down());
        double blockCollisionValue = !WalkRouteFinder.isHazardBlock(blockState) && (!WalkRouteFinder.isPartialHeightBlock(blockState) || blockState.getBlock() instanceof HopperBlock) && !collisionShape.isEmpty() ? collisionShape.getMax(Direction.Axis.Y) : 0.0;
        BlockState blockState2 = blockView.getBlockState(to);
        VoxelShape collisionShape2 = blockState2.getCollisionShape(blockView, to);
        double bodyClear = collisionShape2.isEmpty() ? 0.0 : collisionShape2.getMax(Direction.Axis.Y);
        boolean blockCollisionFlag = !WalkRouteFinder.isHazardBlock(blockState2) && !WalkRouteFinder.isPartialHeightBlock(blockState2) && bodyClear <= 0.26;
        BlockState blockState3 = blockView.getBlockState(to.up());
        boolean narrowLanding = !WalkRouteFinder.isHazardBlock(blockState3) && blockState3.getCollisionShape(blockView, to.up()).isEmpty();
        boolean standable3 = false;
        if (routeStep.kind() == DeltaHeadroomUtils.Kind.GAP_JUMP) {
            BlockPos add = to.add(Integer.signum(to.getX() - from.getX()), 0, Integer.signum(to.getZ() - from.getZ()));
            standable3 = !WalkRouteFinder.isStandable(blockView, add);
        }
        return (gapSupport = GapSupportData.evaluateGapSupport(routeStep.kind(), from.asLong(), to.asLong(), blockCollisionValue, bodyClear, blockCollisionFlag, narrowLanding, standable3)).isCertified() && routeStep.kind() == DeltaHeadroomUtils.Kind.GAP_JUMP && blockState.getBlock() instanceof HopperBlock ? gapSupport.withReject("HOPPER_LANDING") : gapSupport;
    }

    public static void setEdgeVeto(EdgeVeto handler) {
        edgeVeto = handler;
    }

    public static BlockPos findNearestStandPosition(BlockPos pos, double centerSquaredValue, Predicate<BlockPos> predicate) {
        ClientWorld world = WalkRouteFinder.MC_CLIENT.world;
        if (world != null && WalkRouteFinder.MC_CLIENT.player != null) {
            int ceilFeetValid = (int)Math.ceil(centerSquaredValue);
            Vec3d entityPos = WalkRouteFinder.MC_CLIENT.player.getEntityPos();
            double centerSquaredFactor = Math.max(1.0, centerSquaredValue - 0.05);
            BlockPos centerSquared = null;
            double centerSquaredLimit = Double.MAX_VALUE;
            for (int i = -ceilFeetValid; i <= ceilFeetValid; ++i) {
                for (int j = -ceilFeetValid; j <= ceilFeetValid; ++j) {
                    for (int standYOffsetsWideItem : STAND_Y_OFFSETS_WIDE) {
                        double centerSquaredValue3;
                        double squaredDistanceTo;
                        BlockPos add = pos.add(i, standYOffsetsWideItem, j);
                        if (add.equals((Object)pos) || add.equals((Object)pos.down()) || add.down().equals((Object)pos) || !WalkRouteFinder.isStandable((BlockView)world, add) || (squaredDistanceTo = Vec3d.ofCenter((Vec3i)add).add(0.0, 1.12, 0.0).squaredDistanceTo(Vec3d.ofCenter((Vec3i)pos))) > centerSquaredFactor * centerSquaredFactor || !(predicate != null ? predicate.test(add) : WalkRouteFinder.hasLineOfSight(Vec3d.ofCenter((Vec3i)add).add(0.0, 1.12, 0.0), Vec3d.ofCenter((Vec3i)pos))) || !((centerSquaredValue3 = Vec3d.ofCenter((Vec3i)add).squaredDistanceTo(entityPos) + squaredDistanceTo * 2.0 + (WalkRouteFinder.hasOpenNeighborInWorld(add) ? 6.0 : 0.0)) < centerSquaredLimit)) continue;
                        centerSquaredLimit = centerSquaredValue3;
                        centerSquared = add;
                    }
                }
            }
            return centerSquared;
        }
        return null;
    }

    public static boolean isUnreachableFromBelow(BlockPos pos, BlockPos pos2, int belowUnreachableValue) {
        ClientWorld world = WalkRouteFinder.MC_CLIENT.world;
        return world != null && pos2.getY() >= pos.getY() + 2 ? SolidUnknownUtils.analyzePlateau(WalkRouteFinder.createTerrainView((BlockView)world), pos.getY(), pos2.getX(), pos2.getY(), pos2.getZ(), belowUnreachableValue).verdict() == SolidUnknownUtils.Verdict.UNREACHABLE_FROM_BELOW : false;
    }

    public static BlockPos findStandPosition(BlockPos pos, double blockPosValue, Set<Long> set, Predicate<BlockPos> predicate, StandStats standStats) {
        BlockPos losCenter = WalkRouteFinder.findStandPositionWithOffsets(pos, blockPosValue, set, predicate, standStats, ProofSupportUtils.blockPosTable);
        return losCenter != null ? losCenter : WalkRouteFinder.findStandPositionWithOffsets(pos, blockPosValue, set, predicate, standStats, ProofSupportUtils.proofSupportTable);
    }

    public static boolean isDisconnectedFrom(BlockPos pos, BlockPos pos2, int worldValue) {
        ClientWorld world = WalkRouteFinder.MC_CLIENT.world;
        if (world == null) {
            return false;
        }
        if (pos2.equals((Object)pos)) {
            return false;
        }
        if (!WalkRouteFinder.isStandable((BlockView)world, pos2)) {
            return true;
        }
        HashSet<Long> hashSet = new HashSet<Long>();
        ArrayDeque<BlockPos> arrayDeque = new ArrayDeque<BlockPos>();
        HashMap<Object, Object> hashMap = new HashMap<Object, Object>();
        hashSet.add(pos2.asLong());
        arrayDeque.add(pos2);
        while (!arrayDeque.isEmpty()) {
            if (hashSet.size() >= worldValue) {
                return false;
            }
            BlockPos blockPos = (BlockPos)arrayDeque.poll();
            for (int i = -2; i <= 2; ++i) {
                for (int j = -2; j <= 2; ++j) {
                    boolean worldFlag;
                    if (i == 0 && j == 0) continue;
                    boolean bl = worldFlag = Math.abs(i) == 2 || Math.abs(j) == 2;
                    if (worldFlag && (Math.abs(i) != 2 || j != 0) && (Math.abs(j) != 2 || i != 0)) continue;
                    for (int m = -1; m <= 2; ++m) {
                        List ifAbsent;
                        BlockPos add = blockPos.add(i, m, j);
                        if (hashSet.contains(add.asLong()) || !WalkRouteFinder.isStandable((BlockView)world, add) || !(ifAbsent = (List)hashMap.computeIfAbsent(add.asLong(), obj -> WalkRouteFinder.getNeighborMoves((BlockView)world, add))).contains(blockPos)) continue;
                        if (add.equals((Object)pos)) {
                            return false;
                        }
                        hashSet.add(add.asLong());
                        arrayDeque.add(add);
                    }
                }
            }
        }
        return !hashSet.contains(pos.asLong());
    }

    private static boolean hasLandingAtOffset(BlockView blockView, BlockPos pos, int[] downValues) {
        BlockPos add = pos.add(downValues[0], 0, downValues[1]);
        if (!WalkRouteFinder.isPassableBlock(blockView, add)) {
            return true;
        }
        if (WalkRouteFinder.isStandable(blockView, add)) {
            return true;
        }
        for (int i = 1; i <= 2; ++i) {
            if (!WalkRouteFinder.isStandable(blockView, add.down(i))) continue;
            return true;
        }
        return false;
    }

    public static BlockPos findStandPositionWithOffsets(BlockPos pos, double losCenterValue, Set<Long> set, Predicate<BlockPos> predicate, StandStats standStats, int[] losCenterValues) {
        ClientWorld world = WalkRouteFinder.MC_CLIENT.world;
        if (world != null && WalkRouteFinder.MC_CLIENT.player != null) {
            int ceilReach = (int)Math.ceil(losCenterValue);
            Vec3d entityPos = WalkRouteFinder.MC_CLIENT.player.getEntityPos();
            BlockPos sel = null;
            double losCenterLimit = Double.MAX_VALUE;
            for (int i = -ceilReach; i <= ceilReach; ++i) {
                for (int j = -ceilReach; j <= ceilReach; ++j) {
                    for (int losCenterValuesItem : losCenterValues) {
                        double losCenterValue3;
                        BlockPos add = pos.add(i, losCenterValuesItem, j);
                        if (add.equals((Object)pos) || add.equals((Object)pos.down())) continue;
                        if (standStats != null) {
                            ++standStats.scanned;
                        }
                        if (set != null && set.contains(add.asLong())) {
                            if (standStats == null) continue;
                            ++standStats.rejectedPlanned;
                            continue;
                        }
                        if (!WalkRouteFinder.isStandable((BlockView)world, add)) {
                            if (standStats == null) continue;
                            ++standStats.rejectedUnstandable;
                            continue;
                        }
                        Vec3d vec = Vec3d.ofCenter((Vec3i)add).add(0.0, 1.12, 0.0);
                        double losCenterFactor = Math.max(1.0, losCenterValue - 0.6);
                        if (vec.squaredDistanceTo(Vec3d.ofCenter((Vec3i)pos)) > losCenterFactor * losCenterFactor) {
                            if (standStats == null) continue;
                            ++standStats.rejectedOutOfReach;
                            continue;
                        }
                        if (predicate != null) {
                            if (!predicate.test(add)) {
                                if (standStats == null) continue;
                                ++standStats.rejectedNoLos;
                                continue;
                            }
                        } else if (!WalkRouteFinder.hasLineOfSight(vec, Vec3d.ofCenter((Vec3i)pos))) {
                            if (standStats == null) continue;
                            ++standStats.rejectedNoLos;
                            continue;
                        }
                        if (standStats != null) {
                            ++standStats.accepted;
                        }
                        if (!((losCenterValue3 = Vec3d.ofCenter((Vec3i)add).squaredDistanceTo(entityPos) + (WalkRouteFinder.hasOpenNeighborInWorld(add) ? 24.0 : 0.0) + (double)Math.abs(losCenterValuesItem) * 2.0 + ((double)add.getY() + 0.5 < entityPos.y - 0.6 ? 12.0 : 0.0)) < losCenterLimit)) continue;
                        losCenterLimit = losCenterValue3;
                        sel = add;
                    }
                }
            }
            if (standStats != null) {
                standStats.selected = sel;
            }
            return sel;
        }
        return null;
    }

    public static void resetCounters() {
        gapJumpRejectedCount = 0L;
        gapJumpOkCount = 0L;
        vetoedEdgeCount = 0L;
    }

    public static PathDiagnostics getLastPathDiagnostics() {
        return lastPathDiagnostics;
    }

    public static boolean isBambooOrDoor(BlockState state) {
        return state.getBlock() instanceof BambooBlock ? true : state.getBlock() instanceof DoorBlock;
    }

    private static boolean isSolidFloorBlock(BlockView blockView, BlockPos pos) {
        BlockState blockState = blockView.getBlockState(pos);
        if (!WalkRouteFinder.isHazardBlock(blockState) && !WalkRouteFinder.isPartialHeightBlock(blockState)) {
            VoxelShape collisionShape = blockState.getCollisionShape(blockView, pos);
            return !collisionShape.isEmpty() && collisionShape.getMax(Direction.Axis.Y) >= 0.8 && !WalkRouteFinder.isBambooOrDoor(blockState) && !(blockState.getBlock() instanceof LadderBlock) && (!blockState.isOf(Blocks.PISTON_HEAD) || !blockState.contains((Property)Properties.FACING) || ((Direction)blockState.get((Property)Properties.FACING)).getAxis() == Direction.Axis.Y);
        }
        return false;
    }

    private static void addNeighborIfValid(BlockView blockView, BlockPos pos, BlockPos pos2, List<BlockPos> list) {
        RouteStep collisionShape = WalkRouteFinder.classifyStep(blockView, pos, pos2, Set.of(), Set.of(), DeltaHeadroomUtils.Hint.NONE);
        if (collisionShape.kind() == DeltaHeadroomUtils.Kind.GAP_JUMP) {
            if (collisionShape.result() == DeltaHeadroomUtils.Result.OK) {
                ++gapJumpOkCount;
            } else {
                ++gapJumpRejectedCount;
            }
        }
        if (collisionShape.result() == DeltaHeadroomUtils.Result.OK && DeltaHeadroomUtils.hasPrimitive(collisionShape.kind()) && (collisionShape.kind() != DeltaHeadroomUtils.Kind.DROP && collisionShape.kind() != DeltaHeadroomUtils.Kind.GAP_JUMP || !WalkRouteFinder.isUnsafeSlipperyStand(blockView, pos2))) {
            EdgeVeto edgeVeto542 = edgeVeto;
            if (edgeVeto542 != null && edgeVeto542.vetoed(pos, pos2, collisionShape.kind())) {
                ++vetoedEdgeCount;
                VETOED_POS_KEYS.add(pos2.asLong());
            } else {
                list.add(pos2);
            }
        }
    }

    public static RouteStep classifyStep(BlockView blockView, BlockPos pos, BlockPos pos2, Set<Long> set, Set<Long> set2, DeltaHeadroomUtils.Hint hint) {
        int deltaX = pos2.getX() - pos.getX();
        int deltaY = pos2.getY() - pos.getY();
        int deltaZ = pos2.getZ() - pos.getZ();
        int collisionShapeValue = Math.abs(deltaX);
        int abs2 = Math.abs(deltaZ);
        boolean collisionShapeFlag = collisionShapeValue == 1 && abs2 == 1;
        boolean collisionShapeFlag2 = true;
        if (collisionShapeFlag) {
            BlockPos add = pos.add(Integer.signum(deltaX), 0, 0);
            BlockPos add2 = pos.add(0, 0, Integer.signum(deltaZ));
            collisionShapeFlag2 = WalkRouteFinder.isPassableBlock(blockView, add) && WalkRouteFinder.isPassableBlock(blockView, add.up()) && WalkRouteFinder.isPassableBlock(blockView, add2) && WalkRouteFinder.isPassableBlock(blockView, add2.up()) && WalkRouteFinder.hasStandableBlockBelow(blockView, add) && WalkRouteFinder.hasStandableBlockBelow(blockView, add2);
        }
        boolean collisionShapeFlag3 = collisionShapeValue + abs2 == 2 && (collisionShapeValue == 2 || abs2 == 2);
        TakeoffCorridorCheck.Proof proof = collisionShapeFlag3 ? TakeoffCorridorCheck.checkTakeoffAndCorridor(pos.asLong(), pos2.asLong(), collisionShapeValue3 -> WalkRouteFinder.isPassableBlock(blockView, BlockPos.fromLong((long)collisionShapeValue3)), cell -> WalkRouteFinder.isStandable(blockView, BlockPos.fromLong((long)cell))) : null;
        boolean collisionShapeFlag4 = !collisionShapeFlag3 || proof.corridorClear();
        BlockState blockState = blockView.getBlockState(pos2);
        BlockState blockState2 = blockView.getBlockState(pos2.up());
        BlockState blockState3 = blockView.getBlockState(pos2.down());
        boolean collisionShapeFlag5 = !WalkRouteFinder.isHazardBlock(blockState) && !WalkRouteFinder.isPartialHeightBlock(blockState) && (blockState.getCollisionShape(blockView, pos2).isEmpty() || blockState.getCollisionShape(blockView, pos2).getMax(Direction.Axis.Y) <= 0.26);
        boolean collisionShapeFlag6 = !WalkRouteFinder.isHazardBlock(blockState2) && blockState2.getCollisionShape(blockView, pos2.up()).isEmpty();
        boolean facingBlock = WalkRouteFinder.isSolidFloorBlock(blockView, pos2.down());
        boolean collisionShapeFlag7 = collisionShapeFlag3 ? proof.takeoffClear() : deltaY <= 0 || (WalkRouteFinder.isPassableBlock(blockView, pos.up()) || WalkRouteFinder.isDoorPassableFrom(blockView, pos, deltaX, deltaZ)) && WalkRouteFinder.isPassableBlock(blockView, pos.up(2));
        boolean collisionShapeFlag8 = set2 != null && set2.contains(pos2.asLong());
        boolean collisionShapeFlag9 = set != null && set.contains(pos2.down().asLong());
        boolean isChestBlock = blockState3.getBlock() instanceof ChestBlock;
        boolean collisionShapeFlag10 = true;
        if (deltaY < 0 && (deltaX != 0 || deltaZ != 0)) {
            BlockPos blockPos = new BlockPos(pos2.getX(), pos.getY(), pos2.getZ());
            collisionShapeFlag10 = WalkRouteFinder.isPassableBlock(blockView, blockPos) && WalkRouteFinder.isPassableBlock(blockView, blockPos.up());
        }
        DeltaHeadroomUtils.Edge edge = new DeltaHeadroomUtils.Edge(deltaX, deltaY, deltaZ, WalkRouteFinder.isStandable(blockView, pos2), collisionShapeFlag5, collisionShapeFlag6, facingBlock, collisionShapeFlag8, collisionShapeFlag2, collisionShapeFlag4, collisionShapeFlag9, isChestBlock, WalkRouteFinder.hasOpenHorizontalNeighbor(blockView, pos2), collisionShapeFlag7, collisionShapeFlag10, hint);
        DeltaHeadroomUtils.Kind deltaHint = DeltaHeadroomUtils.classifyEdge(edge);
        DeltaHeadroomUtils.Result deltaHeadroom = DeltaHeadroomUtils.evaluateEdge(edge);
        return new RouteStep(pos, pos2, deltaHint, DeltaHeadroomUtils.getPrimitiveForKind(deltaHint), deltaHeadroom);
    }

    private WalkRouteFinder() {
    }

    public static void setDistanceDiagnostics(BlockPos pos, BlockPos pos2) {
        int blockPosValue = Math.max(Math.abs(pos.getX() - pos2.getX()), Math.abs(pos.getZ() - pos2.getZ())) + Math.abs(pos.getY() - pos2.getY()) * 2;
        lastPathDiagnostics = new PathDiagnostics(0, 0, false, false, 0, blockPosValue);
    }

    private static boolean hasLineOfSight(Vec3d vec, Vec3d vec2) {
        BlockHitResult raycast = WalkRouteFinder.MC_CLIENT.world.raycast(new RaycastContext(vec, vec2, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, (Entity)WalkRouteFinder.MC_CLIENT.player));
        return raycast.getType() != HitResult.Type.BLOCK || raycast.getPos().squaredDistanceTo(vec2) < 2.0;
    }

    public static List<BlockPos> findStandPositions(BlockPos pos, double blockPosValue, Set<Long> set, Predicate<BlockPos> predicate, int blockPosLimit) {
        List<BlockPos> centerSquared = WalkRouteFinder.findSortedStandPositions(pos, blockPosValue, set, predicate, blockPosLimit, ProofSupportUtils.blockPosTable);
        if (centerSquared.size() < blockPosLimit) {
            centerSquared.addAll(WalkRouteFinder.findSortedStandPositions(pos, blockPosValue, set, predicate, blockPosLimit - centerSquared.size(), ProofSupportUtils.proofSupportTable));
        }
        return centerSquared;
    }

    public static boolean hasOpenHorizontalNeighbor(BlockView blockView, BlockPos pos) {
        if (blockView == null) {
            return false;
        }
        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos offset = pos.offset(direction);
            BlockState blockState = blockView.getBlockState(offset);
            if (WalkRouteFinder.isPartialHeightBlock(blockState) || WalkRouteFinder.isPartialHeightBlock(blockView.getBlockState(offset.down()))) {
                return true;
            }
            if (!blockView.getBlockState(offset).getCollisionShape(blockView, offset).isEmpty() || !blockView.getBlockState(offset.down()).getCollisionShape(blockView, offset.down()).isEmpty()) continue;
            return true;
        }
        return false;
    }

    private static List<BlockPos> getNeighborMoves(BlockView blockView, BlockPos pos) {
        int[][] ints2;
        int[][] ints;
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>(8);
        BlockState blockState = blockView.getBlockState(pos);
        if ((blockState.getBlock() instanceof ComposterBlock || blockState.getBlock() instanceof AbstractCauldronBlock) && !WalkRouteFinder.isStandable(blockView, pos)) {
            if (WalkRouteFinder.isPassableBlock(blockView, pos.up())) {
                for (Direction direction : Direction.Type.HORIZONTAL) {
                    BlockPos up = pos.offset(direction).up();
                    if (!WalkRouteFinder.isStandable(blockView, up)) continue;
                    WalkRouteFinder.addNeighborIfValid(blockView, pos, up, arrayList);
                }
            }
            return arrayList;
        }
        if (blockState.getBlock() instanceof DoorBlock && WalkRouteFinder.isSolidFloorBlock(blockView, pos.down()) && !WalkRouteFinder.isStandable(blockView, pos)) {
            VoxelShape collisionShape = blockState.getCollisionShape(blockView, pos);
            Box box = collisionShape.isEmpty() ? null : collisionShape.getBoundingBox();
            block1: for (Direction direction2 : Direction.Type.HORIZONTAL) {
                if (box != null && WalkRouteFinder.isShapeFlushToSide(box, direction2)) continue;
                BlockPos offset = pos.offset(direction2);
                if (WalkRouteFinder.isStandable(blockView, offset)) {
                    WalkRouteFinder.addNeighborIfValid(blockView, pos, offset, arrayList);
                    continue;
                }
                BlockPos up2 = offset.up();
                if (WalkRouteFinder.isStandable(blockView, up2)) {
                    WalkRouteFinder.addNeighborIfValid(blockView, pos, up2, arrayList);
                    continue;
                }
                for (int i = 1; i <= 2; ++i) {
                    BlockPos down = offset.down(i);
                    if (WalkRouteFinder.isStandable(blockView, down)) {
                        WalkRouteFinder.addNeighborIfValid(blockView, pos, down, arrayList);
                        continue block1;
                    }
                    if (!WalkRouteFinder.isPassableBlock(blockView, down.up())) continue block1;
                }
            }
            return arrayList;
        }
        block3: for (int[] downBlockValues : ints = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            boolean downBlockFlag;
            boolean bl = downBlockFlag = downBlockValues[0] != 0 && downBlockValues[1] != 0;
            if (downBlockFlag) {
                BlockPos add3;
                BlockPos add = pos.add(downBlockValues[0], 0, 0);
                BlockPos add2 = pos.add(0, 0, downBlockValues[1]);
                if (!WalkRouteFinder.isPassableBlock(blockView, add) || !WalkRouteFinder.isPassableBlock(blockView, add.up()) || !WalkRouteFinder.isPassableBlock(blockView, add2) || !WalkRouteFinder.isPassableBlock(blockView, add2.up()) || !WalkRouteFinder.isStandable(blockView, add3 = pos.add(downBlockValues[0], 0, downBlockValues[1]))) continue;
                WalkRouteFinder.addNeighborIfValid(blockView, pos, add3, arrayList);
                continue;
            }
            BlockPos add4 = pos.add(downBlockValues[0], 0, downBlockValues[1]);
            if (WalkRouteFinder.isStandable(blockView, add4)) {
                WalkRouteFinder.addNeighborIfValid(blockView, pos, add4, arrayList);
                continue;
            }
            BlockPos add5 = pos.add(downBlockValues[0], 1, downBlockValues[1]);
            if (!WalkRouteFinder.isPassableBlock(blockView, pos.up()) || !WalkRouteFinder.isStandable(blockView, add5) || !WalkRouteFinder.isStandable(blockView, pos) && !WalkRouteFinder.isSafeLowBlock(blockView, pos)) {
                if (WalkRouteFinder.isPassableBlock(blockView, pos.up()) && WalkRouteFinder.isStandable(blockView, add5) && WalkRouteFinder.isWaterOverSolidFloor(blockView, pos)) {
                    WalkRouteFinder.addNeighborIfValid(blockView, pos, add5, arrayList);
                    continue;
                }
                for (int j = 1; j <= 2; ++j) {
                    BlockPos add6 = pos.add(downBlockValues[0], -j, downBlockValues[1]);
                    if (WalkRouteFinder.isStandable(blockView, add6)) {
                        WalkRouteFinder.addNeighborIfValid(blockView, pos, add6, arrayList);
                        continue block3;
                    }
                    if (!WalkRouteFinder.isPassableBlock(blockView, add6.up())) continue block3;
                }
                continue;
            }
            WalkRouteFinder.addNeighborIfValid(blockView, pos, add5, arrayList);
        }
        for (int[] downValues : ints2 = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            BlockPos add7 = pos.add(downValues[0], 0, downValues[1]);
            if (WalkRouteFinder.isStandable(blockView, add7) || !WalkRouteFinder.isPassableBlock(blockView, add7) || !WalkRouteFinder.isPassableBlock(blockView, add7.up()) || !WalkRouteFinder.isPassableBlock(blockView, pos.up())) continue;
            boolean downBlockFlag2 = false;
            for (int k = 1; k <= 2; ++k) {
                if (!WalkRouteFinder.isStandable(blockView, add7.down(k))) continue;
                downBlockFlag2 = true;
                break;
            }
            if (!downBlockFlag2) continue;
            BlockPos add8 = pos.add(downValues[0] * 2, 0, downValues[1] * 2);
            if (WalkRouteFinder.isStandable(blockView, add8)) {
                if (!WalkRouteFinder.hasLandingAtOffset(blockView, add8, downValues)) continue;
                WalkRouteFinder.addNeighborIfValid(blockView, pos, add8, arrayList);
                continue;
            }
            BlockPos down2 = add8.down();
            if (!WalkRouteFinder.isPassableBlock(blockView, add8) || !WalkRouteFinder.isStandable(blockView, down2) || !WalkRouteFinder.hasLandingAtOffset(blockView, down2, downValues)) continue;
            WalkRouteFinder.addNeighborIfValid(blockView, pos, down2, arrayList);
        }
        return arrayList;
    }

    public static String getStandRejectReason(BlockView blockView, BlockPos pos) {
        if (blockView == null) {
            return "no_world";
        }
        BlockState blockState = blockView.getBlockState(pos.down());
        if (WalkRouteFinder.isHazardBlock(blockState)) {
            return "hazard";
        }
        if (WalkRouteFinder.isPartialHeightBlock(blockState) && !(blockState.getBlock() instanceof HopperBlock)) {
            return "hopper_trap";
        }
        VoxelShape collisionShape = blockState.getCollisionShape(blockView, pos.down());
        if (collisionShape.isEmpty() || collisionShape.getMax(Direction.Axis.Y) < 0.8 || WalkRouteFinder.isBambooOrDoor(blockState) || blockState.getBlock() instanceof LadderBlock) {
            return "no_floor";
        }
        if (blockState.isOf(Blocks.PISTON_HEAD) && blockState.contains((Property)Properties.FACING) && ((Direction)blockState.get((Property)Properties.FACING)).getAxis() != Direction.Axis.Y) {
            return "no_floor";
        }
        BlockState blockState2 = blockView.getBlockState(pos);
        if (WalkRouteFinder.isHazardBlock(blockState2)) {
            return "hazard";
        }
        if (WalkRouteFinder.isPartialHeightBlock(blockState2)) {
            return "hopper_trap";
        }
        VoxelShape collisionShape2 = blockState2.getCollisionShape(blockView, pos);
        if (!collisionShape2.isEmpty() && collisionShape2.getMax(Direction.Axis.Y) > 0.26) {
            return "bad_collision";
        }
        BlockState blockState3 = blockView.getBlockState(pos.up());
        if (WalkRouteFinder.isHazardBlock(blockState3)) {
            return "hazard";
        }
        return !blockState3.getCollisionShape(blockView, pos.up()).isEmpty() ? "bad_headroom" : null;
    }

    public static WalkableRegionAnalyzer.Terrain createTerrainView(final BlockView blockView) {
        final BlockPos.Mutable mutable = new BlockPos.Mutable();
        return new WalkableRegionAnalyzer.Terrain(){

            @Override
            public boolean solid(int solidValue, int solidValue2, int solidValue3) {
                mutable.set(solidValue, solidValue2, solidValue3);
                BlockState blockState = blockView.getBlockState((BlockPos)mutable);
                return WalkRouteFinder.isHazardBlock(blockState) || WalkRouteFinder.isPartialHeightBlock(blockState) || !blockState.getCollisionShape(blockView, (BlockPos)mutable).isEmpty();
            }

            @Override
            public boolean canStandOn(int mutableValue, int mutableValue2, int mutableValue3) {
                mutable.set(mutableValue, mutableValue2, mutableValue3);
                BlockState blockState2 = blockView.getBlockState((BlockPos)mutable);
                if (WalkRouteFinder.isBambooOrDoor(blockState2)) {
                    return false;
                }
                if (!blockState2.getFluidState().isEmpty() && blockState2.getCollisionShape(blockView, (BlockPos)mutable).isEmpty()) {
                    return false;
                }
                if (WalkRouteFinder.isHazardBlock(blockState2) && blockState2.getFluidState().isEmpty()) {
                    return false;
                }
                VoxelShape collisionShape = blockState2.getCollisionShape(blockView, (BlockPos)mutable);
                return !collisionShape.isEmpty() && collisionShape.getMax(Direction.Axis.Y) <= 0.26 && !this.canStandOn(mutableValue, mutableValue2 - 1, mutableValue3) ? false : (!WalkRouteFinder.isPartialHeightBlock(blockState2) || blockState2.getBlock() instanceof HopperBlock) && this.solid(mutableValue, mutableValue2, mutableValue3);
            }
        };
    }

    public static List<BlockPos> findSortedStandPositions(BlockPos pos, double centerSquaredValue, Set<Long> set, Predicate<BlockPos> predicate, int centerSquaredLimit, int[] centerSquaredValues) {
        ClientWorld world = WalkRouteFinder.MC_CLIENT.world;
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>();
        if (world != null && WalkRouteFinder.MC_CLIENT.player != null && centerSquaredLimit > 0) {
            int ceilReach = (int)Math.ceil(centerSquaredValue);
            Vec3d entityPos = WalkRouteFinder.MC_CLIENT.player.getEntityPos();
            ArrayList<double[]> arrayList2 = new ArrayList<double[]>();
            for (int i = -ceilReach; i <= ceilReach; ++i) {
                for (int j = -ceilReach; j <= ceilReach; ++j) {
                    for (int centerSquaredValuesItem : centerSquaredValues) {
                        BlockPos add = pos.add(i, centerSquaredValuesItem, j);
                        if (add.equals((Object)pos) || add.equals((Object)pos.down()) || set != null && set.contains(add.asLong()) || !WalkRouteFinder.isStandable((BlockView)world, add)) continue;
                        Vec3d vec = Vec3d.ofCenter((Vec3i)add).add(0.0, 1.12, 0.0);
                        double centerSquaredFactor = Math.max(1.0, centerSquaredValue - 0.6);
                        if (vec.squaredDistanceTo(Vec3d.ofCenter((Vec3i)pos)) > centerSquaredFactor * centerSquaredFactor || !(predicate != null ? predicate.test(add) : WalkRouteFinder.hasLineOfSight(vec, Vec3d.ofCenter((Vec3i)pos)))) continue;
                        double centerSquaredValue3 = Vec3d.ofCenter((Vec3i)add).squaredDistanceTo(entityPos) + (WalkRouteFinder.hasOpenNeighborInWorld(add) ? 24.0 : 0.0) + (double)Math.abs(centerSquaredValuesItem) * 2.0 + ((double)add.getY() + 0.5 < entityPos.y - 0.6 ? 12.0 : 0.0);
                        arrayList2.add(new double[]{centerSquaredValue3, add.asLong()});
                    }
                }
            }
            arrayList2.sort(Comparator.comparingDouble(centerSquaredValues2 -> centerSquaredValues2[0]));
            for (double[] centerSquaredValues3 : arrayList2) {
                arrayList.add(BlockPos.fromLong((long)((long)centerSquaredValues3[1])));
                if (arrayList.size() < centerSquaredLimit) continue;
                break;
            }
            return arrayList;
        }
        return arrayList;
    }

    public static long getSearchStartPosKey() {
        return searchStartPosKey;
    }

   private static long[] appendVetoedKeys(long[] times) {
      if (VETOED_POS_KEYS.isEmpty()) {
         return times;
      } else {
         long[] longs = new long[(times == null ? 0 : times.length) + VETOED_POS_KEYS.size()];
         int blockPosCounter = 0;
         if (times != null) {
            for (long blockPosValue : times) {
               longs[blockPosCounter++] = blockPosValue;
            }
         }

         for (long vetoedPosKeysItem : VETOED_POS_KEYS) {
            longs[blockPosCounter++] = vetoedPosKeysItem;
         }

         return longs;
      }
   }

    public static boolean isHazardBlock(BlockState state) {
        if (!state.getFluidState().isEmpty()) {
            return true;
        }
        Block block = state.getBlock();
        return block instanceof CactusBlock || block instanceof MagmaBlock || block instanceof PowderSnowBlock || block instanceof SweetBerryBushBlock || block instanceof CampfireBlock || block == Blocks.FIRE || block == Blocks.SOUL_FIRE || block == Blocks.WITHER_ROSE || block == Blocks.LAVA || block == Blocks.COBWEB;
    }

    private static boolean isPassableBlock(BlockView blockView, BlockPos pos) {
        BlockState blockState = blockView.getBlockState(pos);
        return !WalkRouteFinder.isHazardBlock(blockState) && !WalkRouteFinder.isPartialHeightBlock(blockState) ? blockState.getCollisionShape(blockView, pos).isEmpty() : false;
    }

    public static boolean isWaterOverSolidFloor(BlockView blockView, BlockPos pos) {
        return blockView.getBlockState(pos).isOf(Blocks.WATER) && WalkRouteFinder.isSolidFloorBlock(blockView, pos.down());
    }

    static boolean isAirBesideFlowingWater(BlockView blockView, BlockPos pos) {
        BlockState blockState = blockView.getBlockState(pos);
        if (blockState.isAir() && !blockView.getBlockState(pos.down()).getCollisionShape(blockView, pos.down()).isEmpty()) {
            for (Direction direction : Direction.Type.HORIZONTAL) {
                FluidState fluidState = blockView.getFluidState(pos.offset(direction));
                if (fluidState.isEmpty() || fluidState.isStill() || fluidState.getLevel() <= 1) continue;
                return true;
            }
            return false;
        }
        return false;
    }

    static int getSearchBudget(BlockPos pos, BlockPos pos2) {
        int maxAbs = Math.max(Math.abs(pos.getX() - pos2.getX()), Math.abs(pos.getZ() - pos2.getZ()));
        int blockPosValue = maxAbs + Math.abs(pos.getY() - pos2.getY()) * 2;
        return Math.max(10000, Math.min(24000, 2000 + blockPosValue * 160));
    }

    public static boolean isSafeLowBlock(BlockView blockView, BlockPos pos) {
        BlockState blockState = blockView.getBlockState(pos);
        VoxelShape collisionShape = blockState.getCollisionShape(blockView, pos);
        if (!(collisionShape.isEmpty() || collisionShape.getMax(Direction.Axis.Y) > 0.26 || WalkRouteFinder.isPartialHeightBlock(blockState))) {
            return blockState.getFluidState().isEmpty() ? !WalkRouteFinder.isHazardBlock(blockState) : blockState.contains((Property)Properties.WATERLOGGED);
        }
        return false;
    }

    public static long[] getLastFailedFootprint() {
        return lastFailedFootprint;
    }

    public static WalkableRegionAnalyzer.Terrain createFluidFilteredTerrain(final BlockView blockView, final WalkableRegionAnalyzer.Terrain terrain, final BlockPos pos) {
        final BlockPos.Mutable mutable = new BlockPos.Mutable();
        return new WalkableRegionAnalyzer.Terrain(){

            @Override
            public boolean canStandOn(int mutableValue, int mutableValue2, int mutableValue3) {
                return blockView.getFluidState((BlockPos)mutable.set(mutableValue, mutableValue2, mutableValue3)).isEmpty() || mutableValue == pos.getX() && mutableValue2 == pos.getY() - 1 && mutableValue3 == pos.getZ() ? terrain.canStandOn(mutableValue, mutableValue2, mutableValue3) : false;
            }

            @Override
            public boolean isThinCollision(int mutableValue, int y, int z) {
                return terrain.isThinCollision(mutableValue, y, z);
            }

            @Override
            public boolean solid(int solidValue, int candidateY, int candidateZ) {
                return terrain.solid(solidValue, candidateY, candidateZ);
            }
        };
    }

    public static BlockPos getBlockPos(BlockPos pos, double blockPosValue) {
        return WalkRouteFinder.getBlockPos(pos, blockPosValue, null);
    }

    public static boolean isStandable(BlockView blockView, BlockPos pos) {
        return WalkRouteFinder.getStandRejectReason(blockView, pos) == null;
    }

    public static BlockPos getBlockPos(BlockPos pos, double blockPosValue, Set<Long> set) {
        return WalkRouteFinder.findStandPosition(pos, blockPosValue, set, null, null);
    }

    private static boolean isDoorPassableFrom(BlockView blockView, BlockPos pos, int blockLimit, int deltaZ) {
        BlockState blockState = blockView.getBlockState(pos);
        BlockState blockState2 = blockView.getBlockState(pos.up());
        if (blockState.getBlock() instanceof DoorBlock && blockState2.getBlock() instanceof DoorBlock) {
            VoxelShape collisionShape = blockState2.getCollisionShape(blockView, pos.up());
            if (collisionShape.isEmpty()) {
                return true;
            }
            Box boundingBox = collisionShape.getBoundingBox();
            return !(blockLimit > 0 && WalkRouteFinder.isShapeFlushToSide(boundingBox, Direction.EAST) || blockLimit < 0 && WalkRouteFinder.isShapeFlushToSide(boundingBox, Direction.WEST) || deltaZ > 0 && WalkRouteFinder.isShapeFlushToSide(boundingBox, Direction.SOUTH) || deltaZ < 0 && WalkRouteFinder.isShapeFlushToSide(boundingBox, Direction.NORTH));
        }
        return false;
    }

   public static List<BlockPos> findPathWithBudget(BlockPos pos, BlockPos pos2, int blockPosBound) {
      ClientWorld world = MC_CLIENT.world;
      if (world == null) {
         return null;
      } else {
         int blockPosLimit = Math.min(getSearchBudget(pos, pos2), Math.max(1, blockPosBound));
         int blockPosValue = Math.max(Math.abs(pos.getX() - pos2.getX()), Math.abs(pos.getZ() - pos2.getZ())) + Math.abs(pos.getY() - pos2.getY()) * 2;
         searchStartPosKey = pos.asLong();
         if (pos.equals(pos2)) {
            lastPathDiagnostics = new WalkRouteFinder.PathDiagnostics(0, blockPosLimit, true, false, 0, blockPosValue);
            lastFailedFootprint = null;
            return new ArrayList<>(List.of(pos));
         } else {
            HashMap hashMap = new HashMap();
            HashMap<Long, Double> hashMap2 = new HashMap<>();
            HashSet hashSet = new HashSet();
            VETOED_POS_KEYS.clear();
            PriorityQueue<long[]> priorityQueue = new PriorityQueue<>(Comparator.comparingDouble(blockPosValues -> Double.longBitsToDouble(blockPosValues[1])));
            hashMap2.put(pos.asLong(), 0.0);
            priorityQueue.add(new long[]{pos.asLong(), Double.doubleToLongBits(1.5 * getHeuristicDistance(pos, pos2))});
            int blockPosCounter = 0;

            while (!priorityQueue.isEmpty() && blockPosCounter++ < blockPosLimit) {
               long blockPosValue2 = priorityQueue.poll()[0];
               if (blockPosValue2 == pos2.asLong()) {
                  lastPathDiagnostics = new WalkRouteFinder.PathDiagnostics(blockPosCounter, blockPosLimit, true, false, priorityQueue.size(), blockPosValue);
                  lastFailedFootprint = null;
                  return reconstructPath(hashMap, blockPosValue2, pos);
               }

               if (hashSet.add(blockPosValue2)) {
                  BlockPos long2 = BlockPos.fromLong(blockPosValue2);
                  double orDefault = hashMap2.getOrDefault(blockPosValue2, Double.MAX_VALUE);

                  for (BlockPos blockPos : getNeighborMoves(world, long2)) {
                     long long3 = blockPos.asLong();
                     if (!hashSet.contains(long3)) {
                        double blockPosValue3 = 1.0 + 0.4 * Math.abs(blockPos.getY() - long2.getY());
                        double finish = orDefault + blockPosValue3;
                        if (finish < hashMap2.getOrDefault(long3, Double.MAX_VALUE)) {
                           hashMap.put(long3, blockPosValue2);
                           hashMap2.put(long3, finish);
                           priorityQueue.add(new long[]{long3, Double.doubleToLongBits(finish + 1.5 * getHeuristicDistance(blockPos, pos2))});
                        }
                     }
                  }
               }
            }

            lastPathDiagnostics = new WalkRouteFinder.PathDiagnostics(
               Math.min(blockPosCounter, blockPosLimit), blockPosLimit, false, !priorityQueue.isEmpty(), priorityQueue.size(), blockPosValue
            );
            long[] times2 = new long[hashSet.size() + priorityQueue.size() + VETOED_POS_KEYS.size()];
            int blockPosCounter2 = 0;

            for (long blockPosValue5 : (Iterable<Long>)(Object)(hashSet)) {
               times2[blockPosCounter2++] = blockPosValue5;
            }

            for (long[] blockPosValues2 : priorityQueue) {
               times2[blockPosCounter2++] = blockPosValues2[0];
            }

            for (long vetoedPosKeysItem : VETOED_POS_KEYS) {
               times2[blockPosCounter2++] = vetoedPosKeysItem;
            }

            lastFailedFootprint = times2;
            return null;
         }
      }
   }

    public static WalkableRegionAnalyzer.Terrain createPartialHeightTerrain(final BlockView blockView, final WalkableRegionAnalyzer.Terrain terrain) {
        final BlockPos.Mutable mutable = new BlockPos.Mutable();
        return new WalkableRegionAnalyzer.Terrain(){

            @Override
            public boolean canStandOn(int mutableValue, int y, int mutableValue3) {
                mutable.set(mutableValue, y, mutableValue3);
                VoxelShape collisionShape = blockView.getBlockState((BlockPos)mutable).getCollisionShape(blockView, (BlockPos)mutable);
                return !collisionShape.isEmpty() && collisionShape.getMax(Direction.Axis.Y) > 0.26 && collisionShape.getMax(Direction.Axis.Y) < 0.8 ? false : terrain.canStandOn(mutableValue, y, mutableValue3);
            }

            @Override
            public boolean isHoneyBlock(int mutableValue4, int mutableValue5, int mutableValue6) {
                mutable.set(mutableValue4, mutableValue5, mutableValue6);
                return blockView.getBlockState((BlockPos)mutable).isOf(Blocks.HONEY_BLOCK);
            }

            @Override
            public boolean isThinCollision(int mutableValue7, int mutableValue8, int mutableValue9) {
                mutable.set(mutableValue7, mutableValue8, mutableValue9);
                VoxelShape collisionShape2 = blockView.getBlockState((BlockPos)mutable).getCollisionShape(blockView, (BlockPos)mutable);
                return !collisionShape2.isEmpty() && collisionShape2.getMax(Direction.Axis.Y) <= 0.26;
            }

            @Override
            public boolean solid(int solidValue, int candidateY, int candidateZ) {
                return terrain.solid(solidValue, candidateY, candidateZ);
            }
        };
    }

    static {
        MC_CLIENT = MinecraftClient.getInstance();
        lastPathDiagnostics = new PathDiagnostics(0, 10000, false, false, 0, 0);
        VETOED_POS_KEYS = new HashSet();
        STAND_Y_OFFSETS_NARROW = new int[]{-2, -1, 0, 1, 2};
        STAND_Y_OFFSETS_WIDE = new int[]{-3, -2, -1, 0, 1, 2};
        searchStartPosKey = Long.MIN_VALUE;
    }

    public record RouteStep(BlockPos from, BlockPos to, DeltaHeadroomUtils.Kind kind, DeltaHeadroomUtils.Primitive primitive, DeltaHeadroomUtils.Result result) {
    }

    public record RoutePreflight(boolean executable, List<RouteStep> steps, int failedIndex, DeltaHeadroomUtils.Result failure) {
    }

    public record PathDiagnostics(int expanded, int budget, boolean success, boolean budgetExhausted, int openRemaining, int distance) {
    }

    @FunctionalInterface
    public static interface EdgeVeto {
        public boolean vetoed(BlockPos var1, BlockPos var2, DeltaHeadroomUtils.Kind var3);
    }

    public static final class StandStats {
        public int rejectedUnstandable;
        public int rejectedPlanned;
        public BlockPos selected;
        public int accepted;
        public int rejectedNoLos;
        public int scanned;
        public int rejectedOutOfReach;

        public String toString() {
            return "scanned=" + this.scanned + " accepted=" + this.accepted + " rej[future=" + this.rejectedPlanned + " stand=" + this.rejectedUnstandable + " reach=" + this.rejectedOutOfReach + " no_los=" + this.rejectedNoLos + "] sel=" + (this.selected == null ? "none" : this.selected.toShortString());
        }
    }
}

