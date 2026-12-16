/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.entity.BoxVisibilityRaycaster;
import dev.koth.engine.entity.VecBlock;
import dev.koth.engine.entity.VecBlockingData;
import dev.koth.engine.inventory.BlockEntityUtils;
import dev.koth.engine.utils.BlockHazardFlags;
import dev.koth.engine.utils.CellScoring;
import dev.koth.engine.utils.CombatMovementController;
import dev.koth.engine.utils.ComboTradeData;
import dev.koth.engine.utils.DanceChaseType;
import dev.koth.engine.utils.DefendEngageType;
import dev.koth.engine.utils.DefensiveAggressiveType;
import dev.koth.engine.utils.IframeComboUtils;
import dev.koth.engine.utils.RayBudget;
import dev.koth.engine.utils.SelfHazData;
import dev.koth.engine.utils.SelfPopData;
import dev.koth.engine.utils.SurroundKitType;
import dev.koth.engine.world.AbsorptionPosData;
import dev.koth.engine.world.BlockStateUtilsDirections;
import dev.koth.engine.world.BoxLengthUtils;
import dev.koth.engine.world.CenterVecData;
import dev.koth.engine.world.PosBlockUtilsBonus;
import dev.koth.engine.world.PosVecUtils;
import dev.koth.engine.world.StateBlockUtilsCenter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Position;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class StandGoalPlanner {
    private DanceChaseType lastStance;
    private Supplier<List<VecBlockingData>> opponentsSupplier;
    public static final int[] FLOOR_SEARCH_OFFSETS = new int[]{1, 0, -1, -2};
    private static final Direction[] HORIZONTAL_DIRECTIONS = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private float lastIncomingDamage;
    private long lastEngageTick;
    private DefensiveAggressiveType lastPosture;
    private final CombatMovementController.Env pathEnv = new CombatMovementController.McEnv();
    private final RayBudget armorSearchBudget;
    private Vec3d lastTargetPos;
    private DefendEngageType lastEngageMode;
    private final List<Base> crystalBases;
    private static final int[][] FACE_NORMALS = new int[][]{{0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
    private Goal still;

    private static Vec3d getNearestOpponentPos(Vec3d vec, List<VecBlockingData> list) {
        Vec3d serverPos = null;
        double serverPosLimit = Double.MAX_VALUE;
        for (VecBlockingData vecBlockingData : list) {
            double squaredDistanceTo;
            Vec3d vec3d = vecBlockingData.serverPos() != null ? vecBlockingData.serverPos() : vecBlockingData.pos();
            if (vec3d == null || !((squaredDistanceTo = vec3d.squaredDistanceTo(vec)) < serverPosLimit)) continue;
            serverPosLimit = squaredDistanceTo;
            serverPos = vec3d;
        }
        return serverPos;
    }

    private List<Cand> collectCandidateCells(World world, AbsorptionPosData absorptionPosData, VecBlockingData vecBlockingData, Vec3d vec, Band band, List<VecBlockingData> list, Predicate<Vec3d> predicate, BlockPos pos, VecBlock.Threat threat) {
        int contractIntersectsValue;
        ArrayList<Cand> arrayList = new ArrayList<Cand>();
        HashSet<BlockPos> hashSet = new HashSet<BlockPos>();
        Box box = vecBlockingData != null && vec != null ? StandGoalPlanner.getOpponentBoxAt(vecBlockingData, vec) : null;
        Vec3d pos2 = absorptionPosData.pos();
        if (band.flee()) {
            Vec3d vec3d;
            Vec3d vec3d2 = vec3d = vec != null ? vec : StandGoalPlanner.getNearestOpponentPos(pos2, list);
            if (vec3d == null) {
                vec3d = pos2;
            }
            double[] serverPos = StandGoalPlanner.getFleeDirection(pos2, list, vecBlockingData, vec, threat);
            double angle = Math.atan2(serverPos[1], serverPos[0]);
            int fleeHealLimit = (int)Math.round(4.0);
            for (double fleeHealFactor : new double[]{8.0, 11.0, 14.0}) {
                for (int i = -fleeHealLimit; i <= fleeHealLimit; ++i) {
                    double angle2 = angle + Math.toRadians((double)i * 360.0 / 16.0);
                    this.addColumnCandidate(world, arrayList, hashSet, vec3d.x + Math.cos(angle2) * fleeHealFactor, vec3d.z + Math.sin(angle2) * fleeHealFactor, pos.getY(), pos.getY(), band, null, list, box, predicate);
                }
            }
        } else if (band.heal()) {
            for (double fleeHealFactor2 : new double[]{1.5, 3.0, 4.0}) {
                for (int j = 0; j < 8; ++j) {
                    double radians = Math.toRadians((double)j * 360.0 / 8.0);
                    this.addColumnCandidate(world, arrayList, hashSet, pos2.x + Math.cos(radians) * fleeHealFactor2, pos2.z + Math.sin(radians) * fleeHealFactor2, pos.getY(), pos.getY(), band, null, list, box, predicate);
                }
            }
        } else {
            int fleeHealValue = StandGoalPlanner.findGroundY(world, vec, pos.getY());
            this.addRingCandidates(world, arrayList, hashSet, vec, fleeHealValue, fleeHealValue, band, list, box, predicate);
            if (arrayList.size() < 4 && fleeHealValue != pos.getY()) {
                this.addRingCandidates(world, arrayList, hashSet, vec, pos.getY(), fleeHealValue, band, list, box, predicate);
            }
            if (arrayList.isEmpty()) {
                this.addLineCandidates(world, arrayList, hashSet, pos2, vec, fleeHealValue, pos.getY(), band, list, box, predicate);
            }
        }
        int n = contractIntersectsValue = !band.flee() && !band.heal() ? StandGoalPlanner.findGroundY(world, vec, pos.getY()) : pos.getY();
        if (!band.flee() || StandGoalPlanner.isFarFromOpponents(pos, list)) {
            this.addCandidateCell(world, arrayList, hashSet, pos, contractIntersectsValue, band, !band.flee() && !band.heal() ? vec : null, list, box, predicate);
        }
        if (this.still != null && this.still.cell() != null && (!band.flee() || StandGoalPlanner.isFarFromOpponents(this.still.cell(), list))) {
            this.addCandidateCell(world, arrayList, hashSet, this.still.cell(), contractIntersectsValue, band, !band.flee() && !band.heal() ? vec : null, list, box, predicate);
        }
        if (!band.flee()) {
            for (BlockStateUtilsDirections.Hole hole : BlockStateUtilsDirections.getDownSides(world, pos, 4, 6)) {
                this.addCandidateCell(world, arrayList, hashSet, hole.feet(), contractIntersectsValue, band, band.heal() ? null : vec, list, box, predicate);
            }
        }
        return arrayList;
    }

    private static float getArmorReducedDamage(double difficultyValue, float boxLengthBound, PosBlockUtilsBonus.Armor armor) {
        float posBlockValue = (float)BoxLengthUtils.getAmount3(difficultyValue, boxLengthBound, 6.0);
        return PosBlockUtilsBonus.getToughnessEpf(PosBlockUtilsBonus.getAmount(posBlockValue, armor.difficulty()), armor);
    }

    public Goal getCurrentGoal() {
        return this.still;
    }

    private static Goal createStayGoal(AbsorptionPosData absorptionPosData, DanceChaseType danceChaseType) {
        Vec3d pos = absorptionPosData.pos();
        BlockPos floored = BlockPos.ofFloored((double)pos.x, (double)(pos.y + 0.001), (double)pos.z);
        return new Goal(new Vec3d((double)floored.getX() + 0.5, pos.y, (double)floored.getZ() + 0.5), floored, 0.0, danceChaseType, "still");
    }

    private static double getNearestOpponentDistance(Vec3d vec, List<VecBlockingData> list) {
        double serverPos = Double.POSITIVE_INFINITY;
        for (VecBlockingData vecBlockingData : list) {
            Vec3d vec3d = vecBlockingData.serverPos() != null ? vecBlockingData.serverPos() : vecBlockingData.pos();
            if (vec3d == null) continue;
            serverPos = Math.min(serverPos, Math.hypot(vec3d.x - vec.x, vec3d.z - vec.z));
        }
        return serverPos;
    }

    private static Box getOpponentBoxAt(VecBlockingData vecBlockingData, Vec3d vec) {
        double boundingValue = 0.3;
        double boundingValue2 = 1.8;
        if (vecBlockingData.entity() != null) {
            Box boundingBox = vecBlockingData.entity().getBoundingBox();
            boundingValue = (boundingBox.maxX - boundingBox.minX) * 0.5;
            boundingValue2 = boundingBox.maxY - boundingBox.minY;
        }
        return new Box(vec.x - boundingValue, vec.y, vec.z - boundingValue, vec.x + boundingValue, vec.y + boundingValue2, vec.z + boundingValue);
    }

    private void refreshCrystalBases(World world, SelfPopData selfPopData, VecBlockingData vecBlockingData, Vec3d vec, Predicate<Vec3d> predicate) {
        ClientPlayerEntity clientPlayerEntity;
        this.crystalBases.clear();
        MinecraftClient instance = MinecraftClient.getInstance();
        ClientPlayerEntity clientPlayerEntity2 = clientPlayerEntity = instance == null ? null : instance.player;
        if (clientPlayerEntity != null) {
            AbsorptionPosData self = selfPopData.self();
            boolean calibrationAirFlag = selfPopData.cfg() != null && selfPopData.cfg().buildObsidian() && self.obsidian() > 0 && clientPlayerEntity.canModifyBlocks();
            Box minBounding = StandGoalPlanner.getOpponentBoxAt(vecBlockingData, vec);
            PosBlockUtilsBonus.Armor armor = vecBlockingData.armor() != null ? vecBlockingData.armor() : PosBlockUtilsBonus.Armor.INSTANCE;
            float calibrationAirFactor = vecBlockingData.calibration() > 0.0f && Float.isFinite(vecBlockingData.calibration()) ? vecBlockingData.calibration() : 1.0f;
            BlockPos floored = BlockPos.ofFloored((double)vec.x, (double)(vec.y + 0.001), (double)vec.z);
            ArrayList<Object> arrayList = new ArrayList<Object>();
            for (int i = -3; i <= 3; ++i) {
                for (int j = -3; j <= 3; ++j) {
                    for (int k = -2; k <= 0; ++k) {
                        boolean calibrationAirFlag3;
                        float calibrationAirLimit;
                        BlockPos add = floored.add(i, k, j);
                        Vec3d vec3d = BlockEntityUtils.getVec3d(add);
                        double distanceTo = vec.distanceTo(vec3d);
                        if (distanceTo >= 12.0 || !((calibrationAirLimit = StandGoalPlanner.getArmorReducedDamage(distanceTo, 1.0f, armor) * calibrationAirFactor) > 0.5f) || BlockEntityUtils.getBox3(add).intersects(minBounding) || predicate != null && predicate.test(vec3d)) continue;
                        boolean calibrationAirFlag2 = BlockEntityUtils.canBedrockObsidian(add) && (world.isAir(add.up()) || BlockEntityUtils.getNext(add) != null);
                        boolean bl = calibrationAirFlag3 = !calibrationAirFlag2 && calibrationAirFlag && world.getBlockState(add).isReplaceable() && world.isAir(add.up()) && StandGoalPlanner.hasPlacementSupport(add) && BlockEntityUtils.isEmpty(add);
                        if (!calibrationAirFlag2 && !calibrationAirFlag3) continue;
                        arrayList.add(new Base(add, vec3d, BlockEntityUtils.getBox(add), new Vec3d((double)add.getX() + 0.5, (double)add.getY() + 1.0, (double)add.getZ() + 0.5), calibrationAirFlag3, calibrationAirLimit));
                    }
                }
            }
            arrayList.sort(Comparator.comparingDouble(obj -> -((Base)obj).targetDamage()));
            LivingEntity entity = vecBlockingData.entity();
            for (Base base : (Iterable<Base>)(Object)(arrayList)) {
                if (this.crystalBases.size() >= 6) break;
                float calibrationAirValue = this.armorSearchBudget != null && !this.armorSearchBudget.tryReserveRays(12, 4) ? 0.5f : BoxVisibilityRaycaster.computeVisibleFraction(base.center(), minBounding, (Entity)entity, base.build() ? base.pos() : null, null);
                float calibrationAirValue2 = StandGoalPlanner.getArmorReducedDamage(vec.distanceTo(base.center()), calibrationAirValue, armor) * calibrationAirFactor;
                this.crystalBases.add(new Base(base.pos(), base.center(), base.box(), base.top(), base.build(), calibrationAirValue2));
            }
            this.crystalBases.sort(Comparator.comparingDouble(base2 -> -base2.targetDamage()));
        }
    }

    private static boolean isDefensiveOrEvasive(Band band) {
        return band.defensive() || band.flee() || band.heal();
    }

    private static void addAwayVector(double[] blockPosValues, Vec3d vec, Vec3d vec2, double blockPosValue) {
        double deltaZ;
        double deltaX;
        double hypot;
        if (vec2 != null && !((hypot = Math.hypot(deltaX = vec.x - vec2.x, deltaZ = vec.z - vec2.z)) < 0.001) && Double.isFinite(hypot)) {
            double blockPosFactor = blockPosValue / Math.max(1.0, hypot);
            blockPosValues[0] = blockPosValues[0] + deltaX / hypot * blockPosFactor;
            blockPosValues[1] = blockPosValues[1] + deltaZ / hypot * blockPosFactor;
        }
    }

    static boolean isAnyFaceVisible(Vec3d vec, BlockPos pos, double squaredDistanceFactor, RayBudget rayBudget, BiPredicate<Vec3d, Vec3d> biPredicate) {
        for (int[] squaredDistanceValues : FACE_NORMALS) {
            Vec3d vec3d;
            double z;
            double y;
            double x = (double)pos.getX() + 0.5 + 0.5 * (double)squaredDistanceValues[0];
            if ((vec.x - x) * (double)squaredDistanceValues[0] + (vec.y - (y = (double)pos.getY() + 0.5 + 0.5 * (double)squaredDistanceValues[1])) * (double)squaredDistanceValues[1] + (vec.z - (z = (double)pos.getZ() + 0.5 + 0.5 * (double)squaredDistanceValues[2])) * (double)squaredDistanceValues[2] <= 0.0 || vec.squaredDistanceTo(vec3d = new Vec3d(x, y, z)) > squaredDistanceFactor * squaredDistanceFactor) continue;
            if (rayBudget != null && !rayBudget.tryReserveRays(1, 4)) {
                return false;
            }
            if (!biPredicate.test(vec, vec3d)) continue;
            return true;
        }
        return false;
    }

    private static boolean hasPlacementSupport(BlockPos pos) {
        if (BlockEntityUtils.canBlockSquare(pos.down(), Direction.UP)) {
            return true;
        }
        for (Direction direction : HORIZONTAL_DIRECTIONS) {
            if (!BlockEntityUtils.canBlockSquare(pos.offset(direction), direction.getOpposite())) continue;
            return true;
        }
        return false;
    }

    private void addColumnCandidate(World world, List<Cand> list, Set<BlockPos> set, double blockPosValue, double hashRegistryValue, int idealValue, int contractIntersectsValue, Band band, Vec3d vec, List<VecBlockingData> list2, Box box, Predicate<Vec3d> predicate) {
        int floorSeen = (int)Math.floor(blockPosValue);
        int z2 = (int)Math.floor(hashRegistryValue);
        for (int floorSearchOffsetsItem : FLOOR_SEARCH_OFFSETS) {
            BlockPos blockPos = new BlockPos(floorSeen, idealValue + floorSearchOffsetsItem, z2);
            if (!StateBlockUtilsCenter.canDown(world, blockPos)) continue;
            this.addCandidateCell(world, list, set, blockPos, contractIntersectsValue, band, vec, list2, box, predicate);
            return;
        }
    }

    static int findGroundY(World world, Vec3d vec, int blockPosValue) {
        int floor2;
        int x = (int)Math.floor(vec.x);
        int z = (int)Math.floor(vec.z);
        for (int i = floor2 = (int)Math.floor(vec.y + 0.001); i >= floor2 - 8; --i) {
            if (!StateBlockUtilsCenter.canDown(world, new BlockPos(x, i, z))) continue;
            return i;
        }
        return blockPosValue;
    }

    static boolean isCandidateInReach(Cand cand, Vec3d vec) {
        return cand != null && vec != null && IframeComboUtils.canFlag2(vec.y - cand.feetPos.y, cand.opponentDistance);
    }

    private List<VecBlockingData> getOpponents(VecBlockingData vecBlockingData) {
        List<VecBlockingData> supplier = null;
        if (this.opponentsSupplier != null) {
            try {
                supplier = this.opponentsSupplier.get();
            } catch (RuntimeException e) {
                supplier = null;
            }
        }
        if (supplier != null) {
            if (vecBlockingData != null && !supplier.contains(vecBlockingData)) {
                ArrayList<VecBlockingData> arrayList = new ArrayList<VecBlockingData>(supplier.size() + 1);
                arrayList.addAll(supplier);
                arrayList.add(vecBlockingData);
                return arrayList;
            }
            return supplier;
        }
        return vecBlockingData == null ? List.of() : List.of(vecBlockingData);
    }

    private void addCandidateCell(World world, List<Cand> list, Set<BlockPos> set, BlockPos pos, int contractIntersectsValue, Band band, Vec3d vec, List<VecBlockingData> list2, Box box, Predicate<Vec3d> predicate) {
        int stateBlock;
        if (pos != null && set.add(pos) && StateBlockUtilsCenter.canDown(world, pos) && ((stateBlock = BlockHazardFlags.getExtendedHazardFlags(world, pos)) & 0x15F) == 0) {
            Vec3d vec3d = new Vec3d((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5);
            if (!(box != null && StandGoalPlanner.getPlayerBoxAt(vec3d).contract(0.05).intersects(box) || predicate != null && predicate.test(vec3d))) {
                double stateMagma = StandGoalPlanner.getHazardPenalty(world, pos, stateBlock);
                double sidesOpen = StandGoalPlanner.getHoleQuality(world, pos);
                double hypot2 = !band.flee() && !band.heal() ? Math.hypot(vec3d.x - vec.x, vec3d.z - vec.z) : StandGoalPlanner.getNearestOpponentDistance(vec3d, list2);
                list.add(new Cand(pos, vec3d, pos.getY() - contractIntersectsValue, stateMagma, sidesOpen, hypot2));
            }
        }
    }

    private double getBestCrystalAdvantage(Vec3d vec, Vec3d vec2, Box box, float armorFactor, AbsorptionPosData absorptionPosData) {
        List<Base> damageMin = StandGoalPlanner.selectTopBases(this.crystalBases, vec, this.armorSearchBudget, BlockEntityUtils::canSubtractRaycast);
        if (damageMin.isEmpty()) {
            return 0.0;
        }
        boolean armorFlag = this.armorSearchBudget == null || this.armorSearchBudget.tryReserveRays(damageMin.size() * 12, 4);
        MinecraftClient instance = MinecraftClient.getInstance();
        ClientPlayerEntity clientPlayerEntity = instance == null ? null : instance.player;
        PosBlockUtilsBonus.Armor armor = absorptionPosData.armor() != null ? absorptionPosData.armor() : PosBlockUtilsBonus.Armor.INSTANCE;
        double maxArmor = 0.0;
        for (Base base : damageMin) {
            float armorFactor2;
            double distanceTo = vec2.distanceTo(base.center());
            if (distanceTo >= 12.0) {
                armorFactor2 = 0.0f;
            } else {
                float armorValue = armorFlag && clientPlayerEntity != null ? BoxVisibilityRaycaster.computeVisibleFraction(base.center(), box, (Entity)clientPlayerEntity, base.build() ? base.pos() : null, null) : 1.0f;
                armorFactor2 = StandGoalPlanner.getArmorReducedDamage(distanceTo, armorValue, armor);
            }
            maxArmor = Math.max(maxArmor, (double)(base.targetDamage() - armorFactor * armorFactor2));
        }
        return maxArmor;
    }

    static Vec3d predictOpponentPos(World world, VecBlockingData vecBlockingData) {
        Vec3d vec3d;
        Vec3d vec3d2 = vec3d = vecBlockingData.serverPos() != null ? vecBlockingData.serverPos() : vecBlockingData.pos();
        if (vec3d == null) {
            return null;
        }
        PosVecUtils.Terrain terrain = (worldx, y2, z2) -> {
            BlockPos blockPos = new BlockPos(worldx, y2, z2);
            return !world.getBlockState(blockPos).getCollisionShape((BlockView)world, blockPos).isEmpty();
        };
        return StandGoalPlanner.predictLandingPos(terrain, vec3d, vecBlockingData.velocity(), vecBlockingData.onGround());
    }

    private void addRingCandidates(World world, List<Cand> list, Set<BlockPos> set, Vec3d vec, int idealValue, int contractIntersectsValue, Band band, List<VecBlockingData> list2, Box box, Predicate<Vec3d> predicate) {
        for (double idealFactor : new double[]{band.min(), band.ideal(), band.max()}) {
            for (int i = 0; i < 16; ++i) {
                double angle = Math.toRadians((double)i * 360.0 / 16.0);
                this.addColumnCandidate(world, list, set, vec.x + Math.cos(angle) * idealFactor, vec.z + Math.sin(angle) * idealFactor, idealValue, contractIntersectsValue, band, vec, list2, box, predicate);
            }
        }
    }

    public Goal chooseGoal(long holeValue, SelfPopData selfPopData, ComboTradeData comboTradeData, VecBlock vecBlock, Predicate<Vec3d> predicate) {
        CenterVecData.Stand comboYield = CombatMovementController.getActiveComboStand(comboTradeData);
        if (comboYield != null) {
            Vec3d vec3d;
            vec3d = comboYield.feet() != null ? comboYield.feet() : (selfPopData != null && selfPopData.self() != null ? selfPopData.self().pos() : null);
            if (vec3d != null) {
                Goal still;
                this.still = still = new Goal(vec3d, BlockPos.ofFloored((Position)vec3d), 0.0, comboTradeData.stance(), comboYield.kind() == null ? CenterVecData.StandKind.HOLD.name() : comboYield.kind().name());
                this.lastEngageTick = Long.MIN_VALUE;
                return still;
            }
        }
        if (selfPopData != null && comboTradeData != null && selfPopData.self() != null && selfPopData.self().pos() != null) {
            Goal stayGoal4;
            boolean holeFlag;
            ClientWorld clientWorld;
            MinecraftClient instance = MinecraftClient.getInstance();
            ClientWorld clientWorld2 = clientWorld = instance == null ? null : instance.world;
            if (clientWorld == null) {
                return this.still;
            }
            AbsorptionPosData self = selfPopData.self();
            VecBlockingData target = selfPopData.target();
            DanceChaseType danceChaseType = comboTradeData.stance() == null ? DanceChaseType.STILL : comboTradeData.stance();
            DefendEngageType mode = comboTradeData.mode();
            SelfHazData selfHazData = comboTradeData.weights() != null ? comboTradeData.weights() : SelfHazData.getSelfHaz(comboTradeData.posture(), selfPopData.cfg() != null ? selfPopData.cfg().playstyle() : null);
            List<VecBlockingData> supplier = this.getOpponents(target);
            Vec3d vec3d2 = target != null ? StandGoalPlanner.predictOpponentPos((World)clientWorld, target) : null;
            float holeLimit = selfPopData.threat() == null ? 0.0f : selfPopData.threat().maxIncoming();
            Band healMelee = StandGoalPlanner.selectBand(danceChaseType, mode, comboTradeData.lane(), target, vec3d2, comboTradeData.posture(), supplier);
            if (healMelee == null) {
                Goal stayGoal;
                this.still = stayGoal = StandGoalPlanner.createStayGoal(self, danceChaseType);
                this.rememberEngagement(holeValue, mode, comboTradeData.posture(), danceChaseType, vec3d2, holeLimit);
                this.lastEngageTick = Long.MIN_VALUE;
                return stayGoal;
            }
            boolean bl = holeFlag = this.still == null || this.lastEngageTick == Long.MIN_VALUE || holeValue - this.lastEngageTick >= 4L || mode != this.lastEngageMode || comboTradeData.posture() != this.lastPosture || danceChaseType != this.lastStance || holeLimit >= this.lastIncomingDamage + 4.0f || vec3d2 != null && (this.lastTargetPos == null || vec3d2.distanceTo(this.lastTargetPos) > 0.75) || !"still".equals(this.still.why()) && !this.isCellStillValid((World)clientWorld, this.still.cell(), target, vec3d2, predicate);
            if (!holeFlag) {
                return this.still;
            }
            this.rememberEngagement(holeValue, mode, comboTradeData.posture(), danceChaseType, vec3d2, holeLimit);
            BlockPos floored = BlockPos.ofFloored((double)self.pos().x, (double)(self.pos().y + 0.001), (double)self.pos().z);
            List<Cand> fleeHeal = this.collectCandidateCells((World)clientWorld, self, target, vec3d2, healMelee, supplier, predicate, floored, selfPopData.threat());
            if (fleeHeal.isEmpty()) {
                Goal stayGoal3;
                this.still = stayGoal3 = StandGoalPlanner.createStayGoal(self, danceChaseType);
                return stayGoal3;
            }
            boolean holeFlag2 = !healMelee.flee() && !healMelee.heal() && !healMelee.defensive() && vec3d2 != null;
            for (Cand cand : fleeHeal) {
                cand.nearCurrentGoal = this.still != null && this.still.feet() != null && cand.feetPos.distanceTo(this.still.feet()) <= 0.75;
                cand.isCurrentGoal = this.still != null && cand.blockPos.equals((Object)this.still.cell());
                cand.viable = !holeFlag2 || StandGoalPlanner.isCandidateInReach(cand, vec3d2);
                double hypot = Math.hypot(cand.feetPos.x - self.pos().x, cand.feetPos.z - self.pos().z);
                cand.pathCost = hypot / (hypot > 2.0 ? 0.26 : 0.2);
                cand.heightAboveFloor = Math.max(0, cand.blockPos.getY() - floored.getY());
                cand.preliminaryScore = CellScoring.scoreDefensiveCell(0.0, 0.0, cand.pathCost, cand.heightAboveFloor, cand.opponentDistance, healMelee.min(), healMelee.max(), !healMelee.flee() && !healMelee.heal() ? cand.groundOffset : 0, cand.terrainPenalty, cand.holeQuality, cand.nearCurrentGoal, selfHazData, healMelee.defensive());
            }
            fleeHeal.sort(Comparator.comparing((Cand cand2) -> !cand2.viable).thenComparingDouble((Cand cand3) -> -cand3.preliminaryScore));
            ArrayList<Cand> arrayList = new ArrayList<Cand>(Math.min(fleeHeal.size(), 13));
            for (Cand totalPriceData : fleeHeal) {
                if (arrayList.size() >= 12) break;
                arrayList.add(totalPriceData);
            }
            for (Cand downOffset : fleeHeal) {
                if (!downOffset.isCurrentGoal || arrayList.contains(downOffset)) continue;
                arrayList.add(downOffset);
            }
            StandGoalPlanner.estimatePathCosts(this.pathEnv, self.pos(), floored, arrayList);
            if (healMelee.offense() && target != null && vec3d2 != null) {
                this.refreshCrystalBases((World)clientWorld, selfPopData, target, vec3d2, predicate);
            } else {
                this.crystalBases.clear();
            }
            float f = Float.isFinite(comboTradeData.selfWeight()) ? comboTradeData.selfWeight() : selfHazData.self();
            List<VecBlockingData> list = StandGoalPlanner.isDefensiveOrEvasive(healMelee) ? supplier : null;
            Cand cand6 = null;
            Cand cand7 = null;
            for (Cand cand8 : arrayList) {
                if (Double.isNaN(cand8.pathCost)) continue;
                Vec3d add = cand8.feetPos.add(0.0, 1.62, 0.0);
                Box box = StandGoalPlanner.getPlayerBoxAt(cand8.feetPos);
                double defHazFactor = healMelee.offense() && !this.crystalBases.isEmpty() ? this.getBestCrystalAdvantage(add, cand8.feetPos, box, f, self) : 0.0;
                double holeValue4 = vecBlock != null ? (double)vecBlock.getMaxPower(cand8.feetPos, box, list) : 0.0;
                cand8.score = CellScoring.scoreDefensiveCell(defHazFactor, holeValue4, cand8.pathCost, cand8.heightAboveFloor, cand8.opponentDistance, healMelee.min(), healMelee.max(), !healMelee.flee() && !healMelee.heal() ? cand8.groundOffset : 0, cand8.terrainPenalty, cand8.holeQuality, cand8.nearCurrentGoal, selfHazData, healMelee.defensive());
                if (!Double.isFinite(cand8.score)) continue;
                if (cand6 == null || StandGoalPlanner.isBetterCandidate(cand8, cand6)) {
                    cand6 = cand8;
                }
                if (!cand8.isCurrentGoal) continue;
                cand7 = cand8;
            }
            if (cand6 != null) {
                Cand cand9 = cand7 != null && (cand7.viable || !cand6.viable) && cand6.score <= cand7.score + 0.5 ? cand7 : cand6;
                this.still = new Goal(cand9.feetPos, cand9.blockPos, cand9.score, danceChaseType, cand9.holeQuality >= 1.0 ? "hole" : healMelee.why());
                return this.still;
            }
            if (this.still != null && this.isCellStillValid((World)clientWorld, this.still.cell(), target, vec3d2, predicate)) {
                return this.still;
            }
            this.still = stayGoal4 = StandGoalPlanner.createStayGoal(self, danceChaseType);
            return stayGoal4;
        }
        return this.still;
    }

    private static double getHazardPenalty(World world, BlockPos pos, int magmaValue) {
        double stateMagma = 0.0;
        if ((magmaValue & 0x80) != 0) {
            stateMagma += 0.5;
        }
        if ((magmaValue & 0x20) != 0) {
            stateMagma += 0.8;
        }
        if ((magmaValue & 0x200) != 0) {
            stateMagma += 1.0;
        }
        boolean magmaFlag = false;
        boolean magmaFlag2 = false;
        for (Direction direction : HORIZONTAL_DIRECTIONS) {
            BlockPos offset = pos.offset(direction);
            BlockState blockState = world.getBlockState(offset);
            BlockState blockState2 = world.getBlockState(offset.down());
            if (blockState.getFluidState().isIn(FluidTags.LAVA) || blockState2.getFluidState().isIn(FluidTags.LAVA)) {
                magmaFlag = true;
            }
            if (!blockState.isIn(BlockTags.FIRE) && !blockState.isOf(Blocks.MAGMA_BLOCK) && !blockState2.isOf(Blocks.MAGMA_BLOCK)) continue;
            magmaFlag2 = true;
        }
        if (magmaFlag) {
            stateMagma += 3.0;
        }
        if (magmaFlag2) {
            stateMagma += 2.0;
        }
        return stateMagma;
    }

    public StandGoalPlanner(RayBudget max) {
        this.lastEngageTick = Long.MIN_VALUE;
        this.crystalBases = new ArrayList<Base>();
        this.armorSearchBudget = max;
    }

    static List<Base> selectTopBases(List<Base> list, Vec3d vec, RayBudget rayBudget, BiPredicate<Vec3d, Vec3d> biPredicate) {
        Base base = null;
        Base base2 = null;
        for (Base base3 : list) {
            Box box = base3.box();
            if (BoxLengthUtils.getAmount(vec.x, vec.y, vec.z, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ) >= 3.0 || vec.distanceTo(base3.top()) > 4.4 || base2 != null && !(base3.targetDamage() > base2.targetDamage()) || !StandGoalPlanner.isAnyFaceVisible(vec, base3.pos(), 4.4, rayBudget, biPredicate)) continue;
            if (base != null && !(base3.targetDamage() > base.targetDamage())) {
                base2 = base3;
                continue;
            }
            base2 = base;
            base = base3;
        }
        if (base == null) {
            return List.of();
        }
        return base2 == null ? List.of(base) : List.of(base, base2);
    }

    static void estimatePathCosts(CombatMovementController.Env env, Vec3d vec, BlockPos pos2, List<Cand> list) {
        int vecCounter = 0;
        for (Cand cand : list) {
            double hypot;
            if (cand.blockPos.equals((Object)pos2) || (hypot = Math.hypot(cand.feetPos.x - vec.x, cand.feetPos.z - vec.z)) > 16.0 || CombatMovementController.canWalkStraightToHeight(env, vec, cand.feetPos, true, 16.0)) continue;
            if (hypot <= 3.0) {
                cand.pathCost = Double.NaN;
                continue;
            }
            if (vecCounter >= 3) {
                cand.pathCost += 20.0;
                continue;
            }
            ++vecCounter;
            List<BlockPos> walkPath = env.findWalkPath(pos2, cand.blockPos);
            if (walkPath == null) {
                cand.pathCost = Double.NaN;
                continue;
            }
            int max = 0;
            int y = pos2.getY();
            for (BlockPos blockPos : walkPath) {
                if (blockPos.getY() > y) {
                    ++max;
                }
                y = blockPos.getY();
            }
            cand.pathCost = (double)walkPath.size() / 0.26;
            cand.heightAboveFloor = max;
        }
    }

    public void reset() {
        this.still = null;
        this.lastEngageTick = Long.MIN_VALUE;
        this.lastTargetPos = null;
        this.lastIncomingDamage = 0.0f;
        this.lastEngageMode = null;
        this.lastPosture = null;
        this.lastStance = null;
        this.crystalBases.clear();
    }

    private void addLineCandidates(World world, List<Cand> list, Set<BlockPos> set, Vec3d vec, Vec3d vec2, int idealValue, int idealValue2, Band band, List<VecBlockingData> list2, Box box, Predicate<Vec3d> predicate) {
        double[] idealValues = CombatMovementController.normalizeXZ(vec.x - vec2.x, vec.z - vec2.z);
        if (idealValues != null) {
            double hypot = Math.hypot(vec.x - vec2.x, vec.z - vec2.z);
            for (double ideal = band.ideal(); ideal <= hypot && list.size() < 6; ideal += 1.0) {
                double blockPosValue = vec2.x + idealValues[0] * ideal;
                double hashRegistryValue = vec2.z + idealValues[1] * ideal;
                int bandSize = list.size();
                this.addColumnCandidate(world, list, set, blockPosValue, hashRegistryValue, idealValue2, idealValue, band, vec2, list2, box, predicate);
                if (list.size() != bandSize) continue;
                this.addColumnCandidate(world, list, set, blockPosValue, hashRegistryValue, idealValue2 - FLOOR_SEARCH_OFFSETS.length, idealValue, band, vec2, list2, box, predicate);
            }
        }
    }

    static boolean isFarFromOpponents(BlockPos pos, List<VecBlockingData> list) {
        Vec3d vec3d = new Vec3d((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5);
        return !(StandGoalPlanner.getNearestOpponentDistance(vec3d, list) < 8.0);
    }

    static Vec3d predictLandingPos(PosVecUtils.Terrain terrain, Vec3d vec, Vec3d vec2, boolean vec3dFlag) {
        if (vec == null) {
            return null;
        }
        PosVecUtils.Sample sample = PosVecUtils.getGround(StandGoalPlanner.createMotionSample(vec, vec2, vec3dFlag), 6, terrain, 0.0, 0.0, true, 0.0, null).getDataForInt(6);
        Vec3d vec3d = new Vec3d(sample.x(), sample.y(), sample.z());
        return Double.isFinite(vec3d.x) && Double.isFinite(vec3d.y) && Double.isFinite(vec3d.z) ? vec3d : vec;
    }

    static boolean isBetterCandidate(Cand cand, Cand cand2) {
        return cand.viable != cand2.viable ? cand.viable : cand.score > cand2.score;
    }

    private static double[] getFleeDirection(Vec3d vec, List<VecBlockingData> list, VecBlockingData vecBlockingData, Vec3d vec2, VecBlock.Threat threat) {
        double[] dArray;
        double deltaZ;
        double serverPosValue;
        double hypot;
        double[] doubles = new double[2];
        for (VecBlockingData vecBlockingData2 : list) {
            Vec3d vec3d = vecBlockingData2 == vecBlockingData && vec2 != null ? vec2 : (vecBlockingData2.serverPos() != null ? vecBlockingData2.serverPos() : vecBlockingData2.pos());
            StandGoalPlanner.addAwayVector(doubles, vec, vec3d, 1.0);
        }
        if (threat != null) {
            StandGoalPlanner.addAwayVector(doubles, vec, threat.liveCenter(), 0.5);
            BlockPos worstBase = threat.worstBase();
            if (worstBase != null) {
                StandGoalPlanner.addAwayVector(doubles, vec, BlockEntityUtils.getVec3d(worstBase), 0.5);
            }
        }
        if ((hypot = Math.hypot(serverPosValue = doubles[0], deltaZ = doubles[1])) < 1.0E-6) {
            double[] dArray2 = new double[2];
            dArray2[0] = 1.0;
            dArray = dArray2;
            dArray2[1] = 0.0;
        } else {
            double[] dArray3 = new double[2];
            dArray3[0] = serverPosValue / hypot;
            dArray = dArray3;
            dArray3[1] = deltaZ / hypot;
        }
        return dArray;
    }

    private boolean isCellStillValid(World world, BlockPos pos, VecBlockingData vecBlockingData, Vec3d vec, Predicate<Vec3d> predicate) {
        if (pos != null && StateBlockUtilsCenter.canDown(world, pos)) {
            if ((BlockHazardFlags.getExtendedHazardFlags(world, pos) & 0x15F) != 0) {
                return false;
            }
            Vec3d vec3d = new Vec3d((double)pos.getX() + 0.5, (double)pos.getY(), (double)pos.getZ() + 0.5);
            return vecBlockingData != null && vec != null && StandGoalPlanner.getPlayerBoxAt(vec3d).contract(0.05).intersects(StandGoalPlanner.getOpponentBoxAt(vecBlockingData, vec)) ? false : predicate == null || !predicate.test(vec3d);
        }
        return false;
    }

    static PosVecUtils.Sample createMotionSample(Vec3d vec, Vec3d vec2, boolean zeroFlag) {
        Vec3d vec3d = vec2 != null ? vec2 : Vec3d.ZERO;
        double zeroValue = zeroFlag ? -0.0784 : (vec3d.y - 0.08) * 0.98;
        return new PosVecUtils.Sample(vec.x, vec.y, vec.z, vec3d.x, zeroValue, vec3d.z, zeroFlag, 0.0);
    }

    private static Box getPlayerBoxAt(Vec3d vec) {
        return new Box(vec.x - 0.3, vec.y, vec.z - 0.3, vec.x + 0.3, vec.y + 1.8, vec.z + 0.3);
    }

    private static double getHoleQuality(World world, BlockPos pos) {
        BlockStateUtilsDirections.Hole bedrockState = BlockStateUtilsDirections.getBedrockState(world, pos);
        if (bedrockState == null || bedrockState.type() == BlockStateUtilsDirections.Type.NONE) {
            return 0.0;
        }
        if (bedrockState.openSides() == 0) {
            return 1.0;
        }
        return bedrockState.openSides() == 1 ? 0.4 : 0.0;
    }

    private static Band selectBand(DanceChaseType danceChaseType, DefendEngageType defendEngageType, SurroundKitType surroundKitType, VecBlockingData vecBlockingData, Vec3d vec, DefensiveAggressiveType defensiveAggressiveType, List<VecBlockingData> list) {
        if (danceChaseType == DanceChaseType.FLEE) {
            return vec == null && list.isEmpty() ? null : new Band("flee", 8.0, 11.0, Double.POSITIVE_INFINITY, false, true, true, false);
        }
        if (danceChaseType == DanceChaseType.ENTER_HOLE || defendEngageType == DefendEngageType.HEAL) {
            return new Band("heal", 0.0, 0.0, Double.POSITIVE_INFINITY, false, true, false, true);
        }
        if (danceChaseType == DanceChaseType.STILL || danceChaseType == DanceChaseType.LOOT) {
            return null;
        }
        if (vecBlockingData != null && vec != null) {
            boolean healMeleeFlag;
            boolean bl = healMeleeFlag = defensiveAggressiveType == DefensiveAggressiveType.DEFENSIVE || danceChaseType == DanceChaseType.COVER;
            if (defendEngageType == DefendEngageType.MELEE || surroundKitType == SurroundKitType.MELEE) {
                return new Band("melee", 1.8, 2.3, 2.8, false, healMeleeFlag, false, false);
            }
            return defendEngageType != DefendEngageType.ANCHOR && surroundKitType != SurroundKitType.ANCHOR ? new Band("crystal", 2.4, 3.2, 4.0, true, healMeleeFlag, false, false) : new Band("anchor", 2.2, 3.0, 3.8, false, healMeleeFlag, false, false);
        }
        return danceChaseType == DanceChaseType.COVER ? new Band("heal", 0.0, 0.0, Double.POSITIVE_INFINITY, false, true, false, true) : null;
    }

    public void setOpponentsSupplier(Supplier<List<VecBlockingData>> supplier) {
        this.opponentsSupplier = supplier;
    }

    private void rememberEngagement(long time, DefendEngageType defendEngageType, DefensiveAggressiveType defensiveAggressiveType, DanceChaseType danceChaseType, Vec3d vec3d, float amount) {
        this.lastEngageTick = time;
        this.lastEngageMode = defendEngageType;
        this.lastPosture = defensiveAggressiveType;
        this.lastStance = danceChaseType;
        this.lastTargetPos = vec3d;
        this.lastIncomingDamage = amount;
    }

    private record Band(String why, double min, double ideal, double max, boolean offense, boolean defensive, boolean flee, boolean heal) {
    }

    public record Goal(Vec3d feet, BlockPos cell, double score, DanceChaseType stance, String why) {
    }

    record Base(BlockPos pos, Vec3d center, Box box, Vec3d top, boolean build, float targetDamage) {
    }

    static final class Cand {
        final BlockPos blockPos;
        final double opponentDistance;
        double score = Double.NEGATIVE_INFINITY;
        final Vec3d feetPos;
        int heightAboveFloor;
        boolean isCurrentGoal;
        final int groundOffset;
        final double terrainPenalty;
        double preliminaryScore;
        boolean viable = true;
        double pathCost;
        final double holeQuality;
        boolean nearCurrentGoal;

        Cand(BlockPos blockPos, Vec3d vec3d, int value, double amount, double holeAmount, double hypot) {
            this.blockPos = blockPos;
            this.feetPos = vec3d;
            this.groundOffset = value;
            this.terrainPenalty = amount;
            this.holeQuality = holeAmount;
            this.opponentDistance = hypot;
        }
    }
}

