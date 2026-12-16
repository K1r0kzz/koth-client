/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.BlockBreakMath;
import dev.koth.engine.utils.BlockPosApi;
import dev.koth.engine.utils.PickaxeToolbox;
import dev.koth.engine.utils.PocketAnalyzer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;

public final class CrystalTargetPlanner {
    private static final double[][] FACE_AIM_OFFSETS = new double[][]{{0.5, 0.5}, {0.25, 0.25}, {0.75, 0.25}, {0.25, 0.75}, {0.75, 0.75}};
    private static final Direction[] ALL_DIRECTIONS = Direction.values();
    public static final int BLOCK_UNIT = 1;

    static boolean canReachFollowTarget(BlockPosApi blockPosApi, Vec3d vec, FollowUpKind followUpKind, BlockPos pos, BlockPos pos2) {
        if (followUpKind == FollowUpKind.NONE || pos == null) {
            return true;
        }
        if (followUpKind == FollowUpKind.CRYSTAL) {
            Vec3d vec3d = new Vec3d((double)pos.getX() + 0.5, (double)pos.getY() + 1.0 - 0.02, (double)pos.getZ() + 0.5);
            if (vec.distanceTo(vec3d) > 4.4) {
                return false;
            }
            return !PocketAnalyzer.isRayClearTo(blockPosApi, vec, vec3d, pos, pos2) ? false : CrystalTargetPlanner.distanceToBox(vec, CrystalTargetPlanner.getCrystalHitbox(pos)) <= 3.0;
        }
        Vec3d center = Vec3d.ofCenter((Vec3i)pos);
        return vec.distanceTo(center) > 4.4 ? false : PocketAnalyzer.isRayClearTo(blockPosApi, vec, center, pos, pos2);
    }

    public static Box getCrystalHitbox(BlockPos pos) {
        return new Box((double)pos.getX() - 0.5, (double)pos.getY() + 1.0, (double)pos.getZ() - 0.5, (double)pos.getX() + 1.5, (double)pos.getY() + 3.0, (double)pos.getZ() + 1.5);
    }

    private static void addPlanIfPresent(List<Plan> list, Plan plan) {
        if (plan != null) {
            list.add(plan);
        }
    }

    static float getDefaultDamage(PlanKind entry) {
        return switch (entry.ordinal()) {
            default -> throw new MatchException(null, null);
            case 0 -> 10.0f;
            case 1 -> 5.7f;
            case 2 -> 5.4f;
            case 3 -> 5.4f;
            case 4 -> 6.0f;
            case 5 -> 4.0f;
            case 6 -> 0.0f;
        };
    }

    public static Plan getBestPlan(PlanInput in2, Predicate<BlockPos> predicate) {
        List<Plan> losCls = CrystalTargetPlanner.collectPlans(in2);
        Plan minedBox = null;
        for (Plan plan : losCls) {
            if (predicate != null && plan.mined() != null && predicate.test(plan.mined()) || minedBox != null && !(plan.value() > minedBox.value() + 1.0E-9)) continue;
            minedBox = plan;
        }
        if (minedBox != null) {
            return minedBox;
        }
        return in2 != null && in2.box() != null && in2.box().isSealedVerdict() ? new Plan(PlanKind.CAMP, null, null, null, null, FollowUpKind.NONE, null, null, -1, 0, 0, 0.0, 0.0, 1.0) : null;
    }

    private CrystalTargetPlanner() {
    }

    static int getPathTicksTo(PlanInput in2, BlockPos pos) {
        if (in2.path() != null) {
            return in2.path().getPathTicks(pos);
        }
        Vec3d selfFeet = in2.selfFeet();
        if (selfFeet == null) {
            return 0;
        }
        double sqrt = Math.sqrt(selfFeet.squaredDistanceTo((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5));
        return (int)Math.ceil(sqrt / 0.25);
    }

    static boolean hasSolidNeighbor(BlockPosApi blockPosApi, BlockPos pos, BlockPos pos2) {
        for (Direction direction : ALL_DIRECTIONS) {
            BlockPos offset = pos.offset(direction);
            if (offset.equals((Object)pos2) || blockPosApi.isPassable(offset) || !blockPosApi.hasSolidTopFace(offset)) continue;
            return true;
        }
        return false;
    }

    public static List<Plan> collectPlans(PlanInput in2) {
        ArrayList<Plan> arrayList = new ArrayList<Plan>();
        if (in2 != null && in2.view() != null && in2.box() != null && in2.box().feet() != null) {
            boolean losClsFlag;
            PocketAnalyzer.Result box = in2.box();
            if (!box.isEnclosed()) {
                return arrayList;
            }
            BlockPos feet = box.feet();
            HashMap<Long, Boolean> hashMap = new HashMap<Long, Boolean>();
            int losClsValue = box.isSealedVerdict() ? 200 : 60;
            for (PocketAnalyzer.Wall wall : box.getWallsLevel(0)) {
                if (wall.cls() != PocketAnalyzer.WallClass.HARD || !wall.canBreakWithinTicks(losClsValue)) continue;
                if (in2.crystals() && wall.crystalFloor()) {
                    CrystalTargetPlanner.addPlanIfPresent(arrayList, CrystalTargetPlanner.planForWall(in2, hashMap, PlanKind.CITY_CRYSTAL, wall, FollowUpKind.CRYSTAL, wall.pos().down()));
                }
                if (!in2.anchors() || !wall.solidFloor()) continue;
                CrystalTargetPlanner.addPlanIfPresent(arrayList, CrystalTargetPlanner.planForWall(in2, hashMap, PlanKind.CITY_ANCHOR, wall, FollowUpKind.ANCHOR, wall.pos()));
            }
            PocketAnalyzer.Wall roof = box.roof();
            boolean bl = losClsFlag = box.isSealedVerdict() || box.verdict() == PocketAnalyzer.Verdict.OPEN_TOP;
            if (in2.anchors() && roof != null && losClsFlag && roof.cls() != PocketAnalyzer.WallClass.NEVER) {
                int maxTicks = roof.cls() == PocketAnalyzer.WallClass.HARD ? losClsValue : 160;
                BlockPos up = feet.up(2);
                if (roof.canBreakWithinTicks(maxTicks) && (roof.pos().equals((Object)up) || in2.view().isPassable(up)) && CrystalTargetPlanner.hasSolidNeighbor(in2.view(), up, roof.pos())) {
                    CrystalTargetPlanner.addPlanIfPresent(arrayList, CrystalTargetPlanner.planForWall(in2, hashMap, PlanKind.ROOF_ANCHOR, roof, FollowUpKind.ANCHOR, up));
                }
            }
            if (in2.anchors() && box.verdict() == PocketAnalyzer.Verdict.OPEN_TOP && in2.view().isFreeToPlaceAt(feet.up(2))) {
                CrystalTargetPlanner.addPlanIfPresent(arrayList, CrystalTargetPlanner.planOpenTopAnchor(in2, hashMap, feet));
            }
            for (int i = 0; i <= 1; ++i) {
                for (PocketAnalyzer.Wall getWallsLevelItem : box.getWallsLevel(i)) {
                    if (getWallsLevelItem.cls() != PocketAnalyzer.WallClass.SOFT || !getWallsLevelItem.canBreakWithinTicks(160)) continue;
                    CrystalTargetPlanner.addPlanIfPresent(arrayList, CrystalTargetPlanner.planForWall(in2, hashMap, PlanKind.SOFT_MINE, getWallsLevelItem, FollowUpKind.NONE, null));
                }
            }
            if (box.verdict() == PocketAnalyzer.Verdict.WALLED && box.los() != null && box.los().canBreakWithinTicks(45)) {
                CrystalTargetPlanner.addPlanIfPresent(arrayList, CrystalTargetPlanner.planForWall(in2, hashMap, PlanKind.LOS_MINE, box.los(), FollowUpKind.NONE, null));
            }
            arrayList.sort(Comparator.comparingInt(obj -> ((Plan)obj).entry().ordinal()));
            return arrayList;
        }
        return arrayList;
    }

    static boolean isFirstBlockerBlastProof(BlockPosApi blockPosApi, Vec3d vec, Vec3d vec2, BlockPos pos) {
        if (vec == null) {
            return false;
        }
        BlockPos blockPos = PocketAnalyzer.getFirstBlockerOnRay(blockPosApi, vec, vec2, pos);
        return blockPos != null && blockPosApi.getBlastResistance(blockPos) >= 600.0f;
    }

    static boolean isValidStandCell(PlanInput in2, Map<Long, Boolean> map, BlockPos pos, BlockPos pos2, BlockPos pos3, BlockPos pos4, BlockPos pos5, PlanKind planKind) {
        BlockPosApi view = in2.view();
        if (!map.computeIfAbsent(pos.asLong(), long2 -> view.canStandAt(pos)).booleanValue()) {
            return false;
        }
        BlockPos up = pos.up();
        for (BlockPos blockPos : in2.box().pocket()) {
            if (!blockPos.equals((Object)pos) && !blockPos.equals((Object)up)) continue;
            return false;
        }
        if (pos2 != null) {
            if (pos.equals((Object)pos2) || up.equals((Object)pos2)) {
                return false;
            }
            if (pos.down().equals((Object)pos2)) {
                return false;
            }
            if (pos.getX() == pos2.getX() && pos.getZ() == pos2.getZ() && pos2.getY() < pos.getY()) {
                return false;
            }
        }
        if (pos3 != null) {
            if (pos.equals((Object)pos3) || up.equals((Object)pos3)) {
                return false;
            }
            if (pos.getX() == pos3.getX() && pos.getZ() == pos3.getZ()) {
                return false;
            }
        }
        if (pos4 == null || !pos.equals((Object)pos4) && !up.equals((Object)pos4)) {
            if (planKind == PlanKind.CITY_CRYSTAL && pos2 != null) {
                Box box = new Box((double)pos2.getX(), (double)pos2.getY(), (double)pos2.getZ(), (double)pos2.getX() + 1.0, (double)pos2.getY() + 2.0, (double)pos2.getZ() + 1.0);
                if (CrystalTargetPlanner.getPlayerBoxAt(pos).intersects(box)) {
                    return false;
                }
            }
            return planKind != PlanKind.ROOF_ANCHOR && planKind != PlanKind.OPEN_TOP_ANCHOR || pos.getX() != pos5.getX() || pos.getZ() != pos5.getZ();
        }
        return false;
    }

    static Vec3d getFacePoint(BlockPos pos2, Direction direction, double vec3dValue, double vec3dValue2) {
        double x = pos2.getX();
        double y = pos2.getY();
        double z = pos2.getZ();
        double vec3dValue3 = 0.02;
        return switch (direction) {
            default -> throw new MatchException(null, null);
            case Direction.UP -> new Vec3d(x + vec3dValue, y + 1.0 - vec3dValue3, z + vec3dValue2);
            case Direction.DOWN -> new Vec3d(x + vec3dValue, y + vec3dValue3, z + vec3dValue2);
            case Direction.NORTH -> new Vec3d(x + vec3dValue, y + vec3dValue2, z + vec3dValue3);
            case Direction.SOUTH -> new Vec3d(x + vec3dValue, y + vec3dValue2, z + 1.0 - vec3dValue3);
            case Direction.WEST -> new Vec3d(x + vec3dValue3, y + vec3dValue2, z + vec3dValue);
            case Direction.EAST -> new Vec3d(x + 1.0 - vec3dValue3, y + vec3dValue2, z + vec3dValue);
        };
    }

    public static double computePlanValue(double posBlockValue, int posBlockBound, double anchorTopLimit) {
        return posBlockValue / (double)Math.max(1, posBlockBound) - 0.25 * anchorTopLimit;
    }

    private static Plan planOpenTopAnchor(PlanInput in2, Map<Long, Boolean> map, BlockPos pos) {
        BlockPosApi view = in2.view();
        BlockPos up = pos.up(2);
        BlockPos blockPos = null;
        if (!CrystalTargetPlanner.hasSolidNeighbor(view, up, null)) {
            if (!in2.obsidian()) {
                return null;
            }
            for (Direction direction : PocketAnalyzer.HORIZONTAL_DIRECTIONS) {
                BlockPos offset = up.offset(direction);
                if (!view.isFreeToPlaceAt(offset) || !view.hasSolidTopFace(offset.down())) continue;
                blockPos = offset;
                break;
            }
            if (blockPos == null) {
                return null;
            }
        }
        List<Stand> centerImmutable = CrystalTargetPlanner.findStandCandidates(in2, map, PlanKind.OPEN_TOP_ANCHOR, null, FollowUpKind.ANCHOR, up, null, pos);
        float anchorTopValue = in2.damage() == null ? CrystalTargetPlanner.getDefaultDamage(PlanKind.OPEN_TOP_ANCHOR) : in2.damage().getTargetDamage(PlanKind.OPEN_TOP_ANCHOR, null, up);
        Plan anchorTop = null;
        int anchorTopCounter = 0;
        for (Stand stand : centerImmutable) {
            float anchorTopLimit;
            Vec3d vec3d2;
            if (in2.damage() != null && anchorTopCounter++ >= 3) break;
            Vec3d vec3d = CrystalTargetPlanner.getEyePosAt(stand.feet());
            if (blockPos != null && (vec3d.distanceTo(vec3d2 = new Vec3d((double)blockPos.getX() + 0.5, (double)blockPos.getY() - 0.02, (double)blockPos.getZ() + 0.5)) > 4.4 || !PocketAnalyzer.isRayClearTo(view, vec3d, vec3d2, blockPos.down(), null))) continue;
            int posBlockBound = stand.pathTicks() + 3 + (blockPos != null ? 1 : 0);
            float f = anchorTopLimit = in2.damage() == null ? 0.0f : in2.damage().getSelfDamage(PlanKind.OPEN_TOP_ANCHOR, stand.feet(), null, up);
            if (in2.ehp() > 0.0f && anchorTopLimit >= in2.ehp() - 1.0f) continue;
            double planValue = CrystalTargetPlanner.computePlanValue(anchorTopValue, posBlockBound, anchorTopLimit);
            if (anchorTop != null && !(planValue > anchorTop.value())) continue;
            anchorTop = new Plan(PlanKind.OPEN_TOP_ANCHOR, null, null, Vec3d.ofCenter((Vec3i)up), stand.feet(), FollowUpKind.ANCHOR, up, blockPos, -1, 0, posBlockBound, anchorTopValue, anchorTopLimit, planValue);
        }
        return anchorTop;
    }

    public static Aim findVisibleFace(BlockPosApi blockPosApi, Vec3d vec, BlockPos pos, double distanceValue) {
        Aim distanceAmounts = null;
        double distanceLimit = Double.MAX_VALUE;
        block0: for (Direction direction : ALL_DIRECTIONS) {
            if (!CrystalTargetPlanner.isEyeOutsideFace(vec, pos, direction)) continue;
            for (double[] distanceValues : FACE_AIM_OFFSETS) {
                Vec3d vec3d = CrystalTargetPlanner.getFacePoint(pos, direction, distanceValues[0], distanceValues[1]);
                double distanceTo = vec.distanceTo(vec3d);
                if (distanceTo > distanceValue || !PocketAnalyzer.isRayClearTo(blockPosApi, vec, vec3d, pos, null)) continue;
                if (!(distanceTo < distanceLimit)) continue block0;
                distanceLimit = distanceTo;
                distanceAmounts = new Aim(direction, vec3d);
                continue block0;
            }
        }
        return distanceAmounts;
    }

    private static Plan planForWall(PlanInput in2, Map<Long, Boolean> map, PlanKind entry, PocketAnalyzer.Wall wall, FollowUpKind follow, BlockPos pos) {
        List<Stand> centerImmutable;
        BlockPosApi view = in2.view();
        BlockPos pos2 = wall.pos();
        BlockPos feet = in2.box().feet();
        BlockPos blockPos = null;
        if (wall.side() != null && wall.level() <= 1) {
            blockPos = pos2.offset(wall.side());
        }
        if ((centerImmutable = CrystalTargetPlanner.findStandCandidates(in2, map, entry, pos2, follow, pos, blockPos, feet)).isEmpty()) {
            return null;
        }
        boolean ticksBestFlag = wall.ticksHotbar() != Integer.MAX_VALUE && wall.ticksHotbar() <= wall.ticksBest();
        int ticksBestValue = !ticksBestFlag && wall.bestSlot() >= 0 ? 2 : 0;
        int ticksBestValue2 = ticksBestFlag ? wall.ticksHotbar() : wall.ticksBest();
        int bestSlot = wall.bestSlot();
        if (ticksBestFlag && in2.tools() != null) {
            PickaxeToolbox.Pick suitableMultiplier = in2.tools().findBestPick(view, pos2, true, true);
            bestSlot = suitableMultiplier.slot();
        }
        float posBlockValue = in2.damage() == null ? CrystalTargetPlanner.getDefaultDamage(entry) : in2.damage().getTargetDamage(entry, pos2, pos);
        Plan ticksBest = null;
        int ticksBestCounter = 0;
        for (Stand stand : centerImmutable) {
            float ticksBestLimit;
            if (in2.damage() != null && follow != FollowUpKind.NONE && ticksBestCounter++ >= 3) break;
            int addTicksSaturating = BlockBreakMath.addTicksSaturating(BlockBreakMath.addTicksSaturating(stand.pathTicks(), ticksBestValue + CrystalTargetPlanner.getFollowTickCost(follow)), ticksBestValue2);
            if (addTicksSaturating == Integer.MAX_VALUE) continue;
            float f = ticksBestLimit = in2.damage() != null && follow != FollowUpKind.NONE ? in2.damage().getSelfDamage(entry, stand.feet(), pos2, pos) : 0.0f;
            if (follow != FollowUpKind.NONE && in2.ehp() > 0.0f && ticksBestLimit >= in2.ehp() - 1.0f) continue;
            double ticksBestLimit2 = CrystalTargetPlanner.computePlanValue(posBlockValue, addTicksSaturating, ticksBestLimit) + (stand.cover() ? 1.0E-6 : 0.0);
            if (ticksBest != null && !(ticksBestLimit2 > ticksBest.value())) continue;
            ticksBest = new Plan(entry, pos2, stand.aim().face(), stand.aim().point(), stand.feet(), follow, pos, null, bestSlot, ticksBestValue2, addTicksSaturating, posBlockValue, ticksBestLimit, ticksBestLimit2);
        }
        return ticksBest;
    }

    public static Vec3d getEyePosAt(BlockPos pos) {
        return new Vec3d((double)pos.getX() + 0.5, (double)pos.getY() + 1.62, (double)pos.getZ() + 0.5);
    }

    static List<Stand> findStandCandidates(PlanInput in2, Map<Long, Boolean> map, PlanKind planKind, BlockPos pos, FollowUpKind followUpKind, BlockPos pos2, BlockPos pos3, BlockPos pos4) {
        BlockPosApi view = in2.view();
        BlockPos blockPos = pos != null ? pos : pos2;
        ArrayList<Object> arrayList = new ArrayList<Object>();
        for (int i = -4; i <= 4; ++i) {
            for (int j = -4; j <= 4; ++j) {
                for (int k = -4; k <= 2; ++k) {
                    BlockPos add = blockPos.add(i, k, j);
                    Vec3d vec3d = CrystalTargetPlanner.getEyePosAt(add);
                    if (vec3d.squaredDistanceTo(Vec3d.ofCenter((Vec3i)blockPos)) > 28.090000000000007 || !CrystalTargetPlanner.isValidStandCell(in2, map, add, pos, pos2, pos3, pos4, planKind)) continue;
                    arrayList.add(add);
                }
            }
        }
        Vec3d selfFeet = in2.selfFeet();
        arrayList.sort(Comparator.comparingDouble(self -> selfFeet == null ? 0.0 : selfFeet.squaredDistanceTo((double)((BlockPos)self).getX() + 0.5, (double)((BlockPos)self).getY(), (double)((BlockPos)self).getZ() + 0.5)));
        ArrayList<Stand> arrayList2 = new ArrayList<Stand>();
        int centerImmutableCounter = 0;
        for (BlockPos blockPos2 : (Iterable<BlockPos>)(Object)(arrayList)) {
            int pathSquared;
            if (centerImmutableCounter++ >= 40) break;
            Vec3d vec3d2 = CrystalTargetPlanner.getEyePosAt(blockPos2);
            Aim aim = null;
            if (pos != null && (aim = CrystalTargetPlanner.findVisibleFace(view, vec3d2, pos, 4.4)) == null || !CrystalTargetPlanner.canReachFollowTarget(view, vec3d2, followUpKind, pos2, pos) || (pathSquared = CrystalTargetPlanner.getPathTicksTo(in2, blockPos2)) < 0) continue;
            boolean centerImmutableFlag = followUpKind != FollowUpKind.NONE && CrystalTargetPlanner.isFirstBlockerBlastProof(view, CrystalTargetPlanner.getFollowTargetPoint(followUpKind, pos2), vec3d2, pos);
            double centerImmutableValue = -0.05 * (double)pathSquared + (centerImmutableFlag ? 2.0 : 0.0);
            arrayList2.add(new Stand(blockPos2.toImmutable(), aim == null ? new Aim(null, pos2 == null ? null : Vec3d.ofCenter((Vec3i)pos2)) : aim, pathSquared, centerImmutableFlag, centerImmutableValue));
        }
        arrayList2.sort(Comparator.comparingDouble(Stand::score).reversed());
        return arrayList2.size() > 6 ? arrayList2.subList(0, 6) : arrayList2;
    }

    public static double distanceToBox(Vec3d vec, Box box) {
        double posBlockFactor = Math.max(0.0, Math.max(box.minX - vec.x, vec.x - box.maxX));
        double max2 = Math.max(0.0, Math.max(box.minY - vec.y, vec.y - box.maxY));
        double max3 = Math.max(0.0, Math.max(box.minZ - vec.z, vec.z - box.maxZ));
        return Math.sqrt(posBlockFactor * posBlockFactor + max2 * max2 + max3 * max3);
    }

    static int getFollowTickCost(FollowUpKind follow) {
        return switch (follow.ordinal()) {
            default -> throw new MatchException(null, null);
            case 0 -> 0;
            case 1 -> 2;
            case 2 -> 3;
        };
    }

    static Vec3d getFollowTargetPoint(FollowUpKind followUpKind, BlockPos pos) {
        if (pos == null) {
            return null;
        }
        return followUpKind == FollowUpKind.CRYSTAL ? new Vec3d((double)pos.getX() + 0.5, (double)pos.getY() + 1.0, (double)pos.getZ() + 0.5) : Vec3d.ofCenter((Vec3i)pos);
    }

    static Box getPlayerBoxAt(BlockPos pos) {
        return new Box((double)pos.getX() + 0.2, (double)pos.getY(), (double)pos.getZ() + 0.2, (double)pos.getX() + 0.8, (double)pos.getY() + 1.8, (double)pos.getZ() + 0.8);
    }

    public static Plan getBestPlanUnfiltered(PlanInput in2) {
        return CrystalTargetPlanner.getBestPlan(in2, null);
    }

    static boolean isEyeOutsideFace(Vec3d vec, BlockPos pos2, Direction direction) {
        return switch (direction) {
            default -> throw new MatchException(null, null);
            case Direction.UP -> {
                if (vec.y > (double)pos2.getY() + 1.0) {
                    yield true;
                }
                yield false;
            }
            case Direction.DOWN -> {
                if (vec.y < (double)pos2.getY()) {
                    yield true;
                }
                yield false;
            }
            case Direction.NORTH -> {
                if (vec.z < (double)pos2.getZ()) {
                    yield true;
                }
                yield false;
            }
            case Direction.SOUTH -> {
                if (vec.z > (double)pos2.getZ() + 1.0) {
                    yield true;
                }
                yield false;
            }
            case Direction.WEST -> {
                if (vec.x < (double)pos2.getX()) {
                    yield true;
                }
                yield false;
            }
            case Direction.EAST -> vec.x > (double)pos2.getX() + 1.0;
        };
    }

    public static enum FollowUpKind {
        NONE,
        CRYSTAL,
        ANCHOR;

    }

    public static enum PlanKind {
        CITY_CRYSTAL,
        CITY_ANCHOR,
        ROOF_ANCHOR,
        OPEN_TOP_ANCHOR,
        SOFT_MINE,
        LOS_MINE,
        CAMP;

    }

    public record PlanInput(BlockPosApi view, PocketAnalyzer.Result box, PickaxeToolbox tools, Vec3d selfFeet, boolean crystals, boolean anchors, boolean obsidian, float ehp, DamageFn damage, PathFn path) {
    }

    public record Plan(PlanKind entry, BlockPos mined, Direction face, Vec3d aim, BlockPos stand, FollowUpKind follow, BlockPos followCell, BlockPos build, int toolSlot, int mineTicks, int eta, double damage, double selfCost, double value) {
        public boolean hasMineTarget() {
            return this.mined != null;
        }

        public boolean isCamp() {
            return this.entry == PlanKind.CAMP;
        }
    }

    public static interface PathFn {
        public int getPathTicks(BlockPos var1);
    }

    public static interface DamageFn {
        public float getTargetDamage(PlanKind var1, BlockPos var2, BlockPos var3);

        public float getSelfDamage(PlanKind var1, BlockPos var2, BlockPos var3, BlockPos var4);
    }

    record Stand(BlockPos feet, Aim aim, int pathTicks, boolean cover, double score) {
    }

    public record Aim(Direction face, Vec3d point) {
    }
}

