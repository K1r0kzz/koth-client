/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.world;

import dev.koth.engine.entity.EntityCenterUtils;
import dev.koth.engine.entity.VecBlockingData;
import dev.koth.engine.inventory.BlockEntityUtils;
import dev.koth.engine.utils.BowGappleType;
import dev.koth.engine.utils.RayBudget;
import dev.koth.engine.utils.ServerPacketEventQueue;
import dev.koth.engine.world.AbsorptionPosData;
import dev.koth.engine.world.BoxLengthUtils;
import dev.koth.engine.world.HimEtaData;
import dev.koth.engine.world.PosBlockUtilsBonus;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.state.property.Property;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Position;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;

public final class BlockPosHelperGapple {
    private long lastObsidianGlowstoneTick;
    private final Map<Long, Tracked> glwChgTrackedMap = new HashMap<Long, Tracked>();
    private int activeAnchorCount;
    private final Map<Long, Long> flooredPositionMap;
    private final Map<Long, Long> blockPosPositionMap = new HashMap<Long, Long>();
    private final Map<Integer, Foe> bowGappleFoeMap;
    private long flooredImmutableValue;
    private World world;
    private List<HimEtaData> copyOf;
    private BlockPos floored;
    private HimEtaData posHimEtaData;
    private final Map<Integer, Long> bowGapplePositionMap;
    private int builderCount;
    private final ArrayDeque<BoomRec> arrayDeque;
    private long latestTick;
    private final StringBuilder stringBuilder;
    private final RayBudget timeLimiter;

    void handleBowGapple(long time, List<VecBlockingData> list) {
        this.latestTick = Math.max(this.latestTick, time);
        for (Foe foe : this.bowGappleFoeMap.values()) {
            foe.bowGappleActive = false;
        }
        if (list != null) {
            for (VecBlockingData vecBlockingData : list) {
                if (vecBlockingData == null) continue;
                Foe ifAbsent = this.bowGappleFoeMap.computeIfAbsent(vecBlockingData.id(), Foe::new);
                ifAbsent.bowGappleActive = true;
                ifAbsent.bowGappleValue = time;
                ifAbsent.vecVec3d = BlockPosHelperGapple.getAdd(vecBlockingData);
                ifAbsent.bowGappleBowGappleType = vecBlockingData.main() == null ? BowGappleType.EMPTY : vecBlockingData.main();
                BowGappleType bowGappleType = ifAbsent.bowGappleType = vecBlockingData.off() == null ? BowGappleType.EMPTY : vecBlockingData.off();
                if (!BlockPosHelperGapple.canGlowstoneAnchor(ifAbsent.bowGappleBowGappleType) && !BlockPosHelperGapple.canGlowstoneAnchor(ifAbsent.bowGappleType)) continue;
                ifAbsent.lastBowTick = time;
            }
        }
        this.bowGappleFoeMap.values().removeIf(foe2 -> !foe2.bowGappleActive && !BlockPosHelperGapple.canFlag(time, foe2.bowGappleValue, 600));
        this.bowGapplePositionMap.values().removeIf(tickx -> time - tickx > 12L);
    }

    private static Vec3d getAdd(VecBlockingData vecBlockingData) {
        if (vecBlockingData.eye() != null) {
            return vecBlockingData.eye();
        }
        Vec3d vec3d = vecBlockingData.serverPos() != null ? vecBlockingData.serverPos() : vecBlockingData.pos();
        return vec3d == null ? null : vec3d.add(0.0, 1.62, 0.0);
    }

    private Eye getVecFlag(Tracked tracked) {
        Foe foe;
        if (tracked.foeEntityId != -1 && (foe = this.bowGappleFoeMap.get(tracked.foeEntityId)) != null && foe.bowGappleActive && foe.vecVec3d != null) {
            return new Eye(foe.vecVec3d, BlockPosHelperGapple.canBowGapple(foe));
        }
        Vec3d vec3d = null;
        boolean vecFlag = false;
        double vecLimit = Double.MAX_VALUE;
        for (Foe foe2 : this.bowGappleFoeMap.values()) {
            double vecValue;
            if (!foe2.bowGappleActive || foe2.vecVec3d == null || !((vecValue = BlockPosHelperGapple.getAmount(foe2.vecVec3d, tracked.blockPos)) < vecLimit)) continue;
            vecLimit = vecValue;
            vec3d = foe2.vecVec3d;
            vecFlag = BlockPosHelperGapple.canBowGapple(foe2);
        }
        return new Eye(vec3d, vecFlag);
    }

    static float getAmount(float blockPosBound, int blockPosDivisor, int blockPosValue) {
        return blockPosDivisor < 3 ? blockPosBound : Math.max(blockPosBound, Math.min(0.95f, (float)blockPosValue / (float)blockPosDivisor));
    }

    public void updateFlooredTime() {
        this.glwChgTrackedMap.clear();
        this.blockPosPositionMap.clear();
        this.flooredPositionMap.clear();
        this.bowGapplePositionMap.clear();
        this.bowGappleFoeMap.clear();
        this.arrayDeque.clear();
        this.stringBuilder.setLength(0);
        this.builderCount = 0;
        this.copyOf = List.of();
        this.posHimEtaData = HimEtaData.INSTANCE;
        this.latestTick = Long.MIN_VALUE;
        this.floored = null;
        this.flooredImmutableValue = Long.MIN_VALUE;
        this.lastObsidianGlowstoneTick = Long.MIN_VALUE;
        this.world = null;
        this.activeAnchorCount = 0;
    }

    public int getFlag() {
        int blockPosCounter = 0;
        for (Tracked tracked : this.glwChgTrackedMap.values()) {
            if (tracked.glwChgActive) continue;
            ++blockPosCounter;
        }
        return blockPosCounter;
    }

    private static float getDistance(Vec3d vec, Vec3d vec2, int distanceValue) {
        float posBlockValue = (float)BoxLengthUtils.getAmount3(vec.distanceTo(vec2), 1.0, 5.0);
        return PosBlockUtilsBonus.getAmount(posBlockValue, distanceValue);
    }

    private void handleAncTime(BlockPos pos, int ancLimit, long time, long time2, boolean ancFlag, long time3) {
        Tracked tracked = new Tracked(pos, ancLimit, time2);
        tracked.xancTimeAnc = time2;
        if (ancLimit > 0 && ancFlag) {
            tracked.xancTimeGlwChg = time;
        }
        this.glwChgTrackedMap.put(pos.asLong(), tracked);
        if (time3 != Long.MIN_VALUE) {
            tracked.xancActive = true;
            tracked.ancValue = time3;
        } else {
            tracked.foeEntityId = BlockPosHelperGapple.getSwingCenter(pos, time, this.getVecFlag());
            ++this.activeAnchorCount;
            if (tracked.foeEntityId != -1) {
                Foe ifAbsent = this.bowGappleFoeMap.computeIfAbsent(tracked.foeEntityId, Foe::new);
                ifAbsent.ancValue = time;
                if (ancFlag) {
                    ++ifAbsent.ancCount;
                    tracked.ancActive = true;
                }
            }
            this.handleBuilder("+anc@", pos, "");
        }
    }

    public boolean canMaxTime(int blockPosValue) {
        Foe foe = this.bowGappleFoeMap.get(blockPosValue);
        return foe == null ? false : BlockPosHelperGapple.canFlag(this.latestTick, foe.lastBowTick, 300) || BlockPosHelperGapple.canFlag(this.latestTick, foe.ancValue, 300);
    }

    private void handleXancAmount(Tracked tracked) {
        long xancLimit;
        Foe foe;
        if (tracked.ancActive && !tracked.xancActive && tracked.foeEntityId != -1 && (foe = this.bowGappleFoeMap.get(tracked.foeEntityId)) != null && (xancLimit = tracked.xancTime - tracked.xancValue) >= 1L && xancLimit <= 8L) {
            foe.lastXancLimit = BlockPosHelperGapple.getAmount(foe.lastXancLimit, xancLimit);
            ++foe.xancHitCount;
        }
    }

    private void handleObsidianGlowstone(BlockPos pos2, BlockState blockState, long time) {
        if (pos2 != null && blockState != null) {
            Kind kind;
            this.lastObsidianGlowstoneTick = time;
            int obsidianGlowstoneValue = -1;
            if (blockState.isOf(Blocks.RESPAWN_ANCHOR)) {
                kind = Kind.ANCHOR;
                obsidianGlowstoneValue = (Integer)blockState.get((Property)RespawnAnchorBlock.CHARGES);
            } else {
                kind = blockState.isOf(Blocks.GLOWSTONE) ? Kind.GLOWSTONE : (blockState.isOf(Blocks.OBSIDIAN) || blockState.isOf(Blocks.CRYING_OBSIDIAN) ? Kind.OBSIDIAN : (blockState.isAir() ? Kind.AIR : Kind.OTHER));
            }
            this.handleGlwChg(pos2, kind, obsidianGlowstoneValue, time);
        }
    }

    private static boolean canGlowstoneAnchor(BowGappleType bowGappleType) {
        return bowGappleType == BowGappleType.ANCHOR || bowGappleType == BowGappleType.GLOWSTONE;
    }

    private static String getFormat(float blockPosValue) {
        return !Float.isFinite(blockPosValue) ? "0" : String.format(Locale.ROOT, "%.1f", Float.valueOf(blockPosValue));
    }

    public int getValue() {
        return this.activeAnchorCount;
    }

    private void handleInstancePos(BlockPos pos) {
        ArrayList<HimEtaData> arrayList = new ArrayList<HimEtaData>(this.copyOf.size());
        for (HimEtaData himEtaData : this.copyOf) {
            if (pos.equals((Object)himEtaData.cell())) continue;
            arrayList.add(himEtaData);
        }
        this.copyOf = List.copyOf(arrayList);
        this.posHimEtaData = this.copyOf.isEmpty() ? HimEtaData.INSTANCE : this.copyOf.get(0);
    }

    private void handleAmountPos(ClientPlayerEntity entity, AbsorptionPosData absorptionPosData, VecBlockingData vecBlockingData, int posBound, int rocketsBuyBound, long time) {
        Vec3d vec3d = absorptionPosData.pos();
        Box box = absorptionPosData.box();
        PosBlockUtilsBonus.Armor armor = absorptionPosData.armor() == null ? PosBlockUtilsBonus.Armor.INSTANCE : absorptionPosData.armor();
        PosBlockUtilsBonus.Window window = new PosBlockUtilsBonus.Window(Math.max(0, rocketsBuyBound), absorptionPosData.lastScaledTaken());
        ArrayList<Object> arrayList = new ArrayList<Object>();
        for (Tracked tracked : this.glwChgTrackedMap.values()) {
            if (tracked.glwChgActive || BlockPosHelperGapple.canTimeFlag(tracked, time) || Vec3d.ofCenter((Vec3i)tracked.blockPos).distanceTo(vec3d) > 8.5) continue;
            arrayList.add(tracked);
        }
        if (arrayList.isEmpty()) {
            this.updateInstancePos();
        } else {
            arrayList.sort(Comparator.comparingDouble(feet -> Vec3d.ofCenter((Vec3i)((Tracked)feet).blockPos).squaredDistanceTo(vec3d)));
            Vec3d vec3d2 = vecBlockingData == null ? null : (vecBlockingData.serverPos() != null ? vecBlockingData.serverPos() : vecBlockingData.pos());
            int value = vecBlockingData == null ? Integer.MIN_VALUE : vecBlockingData.id();
            PosBlockUtilsBonus.Armor armor2 = vecBlockingData != null && vecBlockingData.armor() != null ? vecBlockingData.armor() : PosBlockUtilsBonus.Armor.INSTANCE;
            PosBlockUtilsBonus.Window window2 = vecBlockingData == null ? PosBlockUtilsBonus.Window.INSTANCE : new PosBlockUtilsBonus.Window(Math.max(0, posBound), vecBlockingData.lastScaledTaken());
            ArrayList<HimEtaData> arrayList2 = new ArrayList<HimEtaData>(3);
            int posCounter = 0;
            for (Tracked tracked : (Iterable<Tracked>)(Object)(arrayList)) {
                if (posCounter++ >= 3) break;
                Vec3d center = Vec3d.ofCenter((Vec3i)tracked.blockPos);
                Eye vecFlag = this.getVecFlag(tracked);
                boolean posFlag = tracked.blockState >= 1;
                int blockPosBound = vecFlag.eye == null ? 99 : BlockPosHelperGapple.getValue(posFlag, BlockPosHelperGapple.getAmount(vecFlag.eye, tracked.blockPos), vecFlag.glow);
                boolean posFlag2 = tracked.foeEntityId != -1;
                Foe foe = posFlag2 ? this.bowGappleFoeMap.get(tracked.foeEntityId) : null;
                boolean posFlag3 = posFlag2 && (foe == null || !foe.bowGappleActive || foe.vecVec3d == null || foe.vecVec3d.distanceTo(center) > 8.0);
                boolean posFlag4 = vecFlag.eye != null && BlockPosHelperGapple.getAmount(vecFlag.eye, tracked.blockPos) <= 4.5;
                float posValue = BlockPosHelperGapple.getAmount(posFlag, posFlag4, vecFlag.glow, posFlag2, posFlag3);
                if (foe != null && foe.bowGappleActive) {
                    blockPosBound = BlockPosHelperGapple.getValue(blockPosBound, posFlag, posFlag4, foe.xancHitCount, foe.lastXancLimit, time - tracked.xancValue);
                    if (!posFlag3) {
                        posValue = BlockPosHelperGapple.getAmount(posValue, foe.ancCount, foe.xancHitCount);
                    }
                }
                if (this.canVecDistance(tracked, vec3d, vec3d2, value, time)) {
                    if (this.timeLimiter != null && !this.timeLimiter.tryReserveRays(45, 3)) {
                        tracked.posActive = true;
                    } else {
                        tracked.creativeSpectator = BlockEntityUtils.getCreativeSpectator((LivingEntity)entity, center, vec3d, box, null, tracked.blockPos, 5.0f);
                        tracked.lastTrackedPos = vec3d;
                        tracked.lastPosTick = time;
                        tracked.posActive = false;
                        if (vecBlockingData == null || vecBlockingData.entity() == null) {
                            tracked.boxBounding = Float.NaN;
                            tracked.entityReachLimit = Float.NaN;
                            tracked.vec3d2Pos = null;
                            tracked.posValue = value;
                        } else if (this.timeLimiter != null && !this.timeLimiter.tryReserveRays(45, 3)) {
                            tracked.posActive = true;
                        } else {
                            int interpolatorLimit = Math.max(1, Math.min(8, blockPosBound));
                            BlockEntityUtils.Predicted interpolatorInstance = BlockEntityUtils.getInterpolatorInstance(vecBlockingData.entity(), interpolatorLimit, false, true);
                            tracked.boxBounding = EntityCenterUtils.getBoxBounding(vecBlockingData.entity(), interpolatorInstance, tracked.blockPos, null);
                            tracked.entityReachLimit = BlockEntityUtils.getAmount(vecBlockingData.entity(), interpolatorInstance.feet().distanceTo(center), 5.0f);
                            tracked.vec3d2Pos = vec3d2;
                            tracked.posValue = value;
                        }
                    }
                }
                float toughnessEpfLimit = Float.isNaN(tracked.creativeSpectator) ? BlockPosHelperGapple.getDistance(vec3d, center, armor.difficulty()) : tracked.creativeSpectator;
                float toughnessEpf = PosBlockUtilsBonus.getToughnessEpf(toughnessEpfLimit, armor);
                float readyInstance = PosBlockUtilsBonus.getReadyInstance(toughnessEpfLimit, armor, window, blockPosBound);
                boolean posFlag5 = vecBlockingData != null && tracked.posValue == value && !Float.isNaN(tracked.boxBounding);
                float posValue4 = posFlag5 ? PosBlockUtilsBonus.getReadyInstance(tracked.boxBounding, armor2, window2, blockPosBound) : 0.0f;
                boolean posFlag6 = posFlag5 && tracked.entityReachLimit > 0.0f && tracked.boxBounding < 0.5f * tracked.entityReachLimit;
                arrayList2.add(new HimEtaData(tracked.blockPos, tracked.blockState, toughnessEpfLimit, toughnessEpf, readyInstance, posValue4, blockPosBound, posValue, tracked.foeEntityId, posFlag6, this.canBowGapple(tracked.foeEntityId)));
            }
            arrayList2.sort(Comparator.comparingDouble((HimEtaData himEtaData) -> himEtaData.getDetHit()).reversed().thenComparing(Comparator.comparingDouble((HimEtaData himEtaData2) -> himEtaData2.hitUs()).reversed()));
            this.copyOf = List.copyOf(arrayList2);
            this.posHimEtaData = this.copyOf.isEmpty() ? HimEtaData.INSTANCE : this.copyOf.get(0);
        }
    }

    static float getAmount(boolean blockPosFlag, boolean blockPosFlag2, boolean blockPosFlag3, boolean blockPosFlag4, boolean blockPosFlag5) {
        if (blockPosFlag5) {
            return 0.1f;
        }
        if (!blockPosFlag4) {
            return 0.5f;
        }
        if (blockPosFlag) {
            return blockPosFlag2 ? 0.9f : 0.6f;
        }
        return blockPosFlag3 ? 0.8f : 0.6f;
    }

    void handleXancDeque(long xancDequeLimit) {
        ArrayList<Vec3d> arrayList = new ArrayList<Vec3d>(this.arrayDeque.size());
        ArrayList<Long> arrayList2 = new ArrayList<Long>(this.arrayDeque.size());
        for (BoomRec boomRec : this.arrayDeque) {
            arrayList.add(boomRec.center());
            arrayList2.add(boomRec.tick());
        }
        Iterator<Map.Entry<Long, Tracked>> iterator = this.glwChgTrackedMap.entrySet().iterator();
        while (iterator.hasNext()) {
            boolean xancDequeFlag;
            Tracked tracked = iterator.next().getValue();
            if (!tracked.glwChgActive) continue;
            boolean bl = xancDequeFlag = tracked.blockState >= 1 && BlockPosHelperGapple.canCenterDistance(tracked.blockPos, tracked.xancTime, arrayList, arrayList2);
            if (!xancDequeFlag && xancDequeLimit <= tracked.xancTime) continue;
            if (xancDequeFlag) {
                this.handleXancAmount(tracked);
            }
            this.handleBuilder("xanc@", tracked.blockPos, xancDequeFlag ? ":d" : ":m");
            iterator.remove();
        }
        this.arrayDeque.removeIf(boomRec2 -> xancDequeLimit - boomRec2.tick() > 3L);
    }

    public boolean canFlag(BlockPos pos) {
        Tracked tracked = pos == null ? null : this.glwChgTrackedMap.get(pos.asLong());
        return tracked != null && !tracked.glwChgActive;
    }

    private void handleChgBlock(World world2, long xancTime) {
        Iterator<Map.Entry<Long, Tracked>> iterator = this.glwChgTrackedMap.entrySet().iterator();
        while (iterator.hasNext()) {
            Tracked tracked = iterator.next().getValue();
            if (tracked.glwChgActive) continue;
            if (this.floored != null && Vec3d.ofCenter((Vec3i)tracked.blockPos).distanceTo(Vec3d.ofCenter((Vec3i)this.floored)) > 12.0) {
                iterator.remove();
                continue;
            }
            BlockState blockState = world2.getBlockState(tracked.blockPos);
            if (!blockState.isOf(Blocks.RESPAWN_ANCHOR)) {
                tracked.glwChgActive = true;
                tracked.xancTime = xancTime;
                for (Tracked tracked2 : this.glwChgTrackedMap.values()) {
                    tracked2.posActive = true;
                }
                continue;
            }
            int blockState2 = (Integer)blockState.get((Property)RespawnAnchorBlock.CHARGES);
            if (blockState2 == tracked.blockState) continue;
            if (blockState2 > tracked.blockState) {
                tracked.xancTimeGlwChg = xancTime;
            }
            tracked.blockState = blockState2;
            tracked.xancTimeAnc = xancTime;
            tracked.posActive = true;
            if (BlockPosHelperGapple.canTimeFlag(tracked, xancTime)) continue;
            this.handleBuilder("chg@", tracked.blockPos, ":" + blockState2);
        }
    }

    List<BlockPos> getCopyOf(BlockPos pos) {
        Tracked tracked = pos == null ? null : this.glwChgTrackedMap.get(pos.asLong());
        return tracked == null ? List.of() : List.copyOf(tracked.glwChgBlockPosList);
    }

    int getValue(int blockPosValue) {
        Foe foe = this.bowGappleFoeMap.get(blockPosValue);
        return foe == null ? 0 : foe.ancCount;
    }

    private static boolean canTimeFlag(Tracked tracked, long blockPosValue) {
        return tracked.xancActive && BlockPosHelperGapple.canFlag(blockPosValue, tracked.ancValue, 2);
    }

    private boolean canTime(long blockPosValue) {
        return this.lastObsidianGlowstoneTick != Long.MIN_VALUE && blockPosValue - this.lastObsidianGlowstoneTick <= 200L;
    }

    private static boolean canBowGapple(Foe foe) {
        return foe.bowGappleBowGappleType == BowGappleType.GLOWSTONE || foe.bowGappleType == BowGappleType.GLOWSTONE;
    }

    public String formatHimFloored() {
        HimEtaData posHimEtaData2 = this.posHimEtaData;
        if (posHimEtaData2 != null && posHimEtaData2.isCell()) {
            StringBuilder stringBuilder = new StringBuilder(64);
            BlockPos blockPos = this.floored == null ? BlockPos.ORIGIN : this.floored;
            stringBuilder.append(posHimEtaData2.cell().getX() - blockPos.getX()).append(',').append(posHimEtaData2.cell().getY() - blockPos.getY()).append(',').append(posHimEtaData2.cell().getZ() - blockPos.getZ());
            stringBuilder.append(":c").append(posHimEtaData2.charges());
            stringBuilder.append(":u").append(BlockPosHelperGapple.getFormat(posHimEtaData2.hitUs()));
            stringBuilder.append(":f").append(BlockPosHelperGapple.getFormat(posHimEtaData2.fullUs()));
            stringBuilder.append(":h").append(BlockPosHelperGapple.getFormat(posHimEtaData2.dmgHim()));
            stringBuilder.append(":e").append(posHimEtaData2.eta());
            stringBuilder.append(":p").append(BlockPosHelperGapple.getFormat(posHimEtaData2.pDet()));
            stringBuilder.append(":s").append(posHimEtaData2.shieldedFromHim() ? (char)'1' : '0');
            stringBuilder.append(":b").append(posHimEtaData2.busy() ? (char)'1' : '0');
            return stringBuilder.toString();
        }
        return "-";
    }

    public String formatBuilder() {
        String formatBuilder = this.stringBuilder.toString();
        this.stringBuilder.setLength(0);
        this.builderCount = 0;
        return formatBuilder;
    }

    public BlockPosHelperGapple(RayBudget max) {
        this.flooredPositionMap = new HashMap<Long, Long>();
        this.bowGapplePositionMap = new HashMap<Integer, Long>();
        this.bowGappleFoeMap = new HashMap<Integer, Foe>();
        this.arrayDeque = new ArrayDeque();
        this.stringBuilder = new StringBuilder();
        this.copyOf = List.of();
        this.posHimEtaData = HimEtaData.INSTANCE;
        this.latestTick = Long.MIN_VALUE;
        this.flooredImmutableValue = Long.MIN_VALUE;
        this.lastObsidianGlowstoneTick = Long.MIN_VALUE;
        this.timeLimiter = max;
    }

    public void handleMaxEntity(ServerPacketEventQueue.Event event, long entityBound, int entityValue) {
        if (event != null) {
            ServerPacketEventQueue.Swing swing;
            this.latestTick = Math.max(this.latestTick, entityBound);
            if (event instanceof ServerPacketEventQueue.BlockChange) {
                ServerPacketEventQueue.BlockChange blockChange = (ServerPacketEventQueue.BlockChange)event;
                this.handleObsidianGlowstone(blockChange.pos(), blockChange.state(), entityBound);
            } else if (event instanceof ServerPacketEventQueue.Boom) {
                ServerPacketEventQueue.Boom boom = (ServerPacketEventQueue.Boom)event;
                this.handleDequeArray(boom.center(), boom.radius(), entityBound);
            } else if (event instanceof ServerPacketEventQueue.Swing && (swing = (ServerPacketEventQueue.Swing)event).entityId() != entityValue) {
                this.bowGapplePositionMap.put(swing.entityId(), entityBound);
            }
        }
    }

    int getStateBlock(BlockPos pos) {
        Tracked tracked = pos == null ? null : this.glwChgTrackedMap.get(pos.asLong());
        return tracked != null && !tracked.glwChgActive ? tracked.blockState : -1;
    }

    int getValueForInt(int blockPosValue) {
        Foe foe = this.bowGappleFoeMap.get(blockPosValue);
        return foe == null ? 0 : foe.xancHitCount;
    }

    private void updateInstancePos() {
        this.copyOf = List.of();
        this.posHimEtaData = HimEtaData.INSTANCE;
    }

    private void handleBuilder(String builderText, BlockPos pos, String builderText2) {
        if (this.builderCount < 32) {
            if (!this.stringBuilder.isEmpty()) {
                this.stringBuilder.append(' ');
            }
            this.stringBuilder.append(builderText).append(pos.getX()).append(',').append(pos.getY()).append(',').append(pos.getZ()).append(builderText2);
            ++this.builderCount;
        }
    }

    void handleGlwChg(BlockPos pos2, Kind kind, int glwChgBound, long time) {
        block9: {
            Tracked tracked2;
            long long2;
            BlockPos immutable;
            block10: {
                block11: {
                    if (pos2 == null || kind == null) break block9;
                    this.latestTick = Math.max(this.latestTick, time);
                    if (this.floored != null && Vec3d.ofCenter((Vec3i)pos2).distanceTo(Vec3d.ofCenter((Vec3i)this.floored)) > 12.0) break block9;
                    immutable = pos2.toImmutable();
                    long2 = immutable.asLong();
                    for (Tracked tracked : this.glwChgTrackedMap.values()) {
                        tracked.posActive = true;
                    }
                    tracked2 = this.glwChgTrackedMap.get(long2);
                    if (kind != Kind.ANCHOR) break block10;
                    if (tracked2 == null || tracked2.glwChgActive) break block11;
                    int blockState = Math.max(0, glwChgBound);
                    if (blockState == tracked2.blockState) break block9;
                    if (blockState > tracked2.blockState) {
                        tracked2.xancTimeGlwChg = time;
                    }
                    tracked2.blockState = blockState;
                    tracked2.xancTimeAnc = time;
                    if (!BlockPosHelperGapple.canTimeFlag(tracked2, time)) {
                        this.handleBuilder("chg@", immutable, ":" + blockState);
                    }
                    break block9;
                }
                this.handleAncTime(immutable, Math.max(0, glwChgBound), time, time, true, this.getTime(long2, time));
                break block9;
            }
            if (tracked2 != null && !tracked2.glwChgActive) {
                tracked2.glwChgActive = true;
                tracked2.xancTime = time;
            } else if (kind == Kind.GLOWSTONE || kind == Kind.OBSIDIAN) {
                if (BlockPosHelperGapple.canFlag(this.flooredPositionMap, long2, time)) {
                    return;
                }
                for (Tracked tracked3 : this.glwChgTrackedMap.values()) {
                    long glwChgValue;
                    if (tracked3.glwChgActive || tracked3.xancActive || !BlockPosHelperGapple.canFlag(tracked3.blockPos, immutable) || time - (glwChgValue = Math.max(tracked3.xancValue, Math.max(tracked3.xancTimeGlwChg, tracked3.xancTimeAnc))) > 3L) continue;
                    if (!tracked3.glwChgBlockPosList.contains(immutable) && tracked3.glwChgBlockPosList.size() < 4) {
                        tracked3.glwChgBlockPosList.add(immutable);
                    }
                    this.handleBuilder(kind == Kind.GLOWSTONE ? "+glw@" : "+obs@", immutable, "");
                    break;
                }
            }
        }
    }

    private static boolean canFlag(BlockPos pos, BlockPos pos2) {
        return !pos.equals((Object)pos2) && Math.abs(pos.getX() - pos2.getX()) <= 1 && Math.abs(pos.getY() - pos2.getY()) <= 1 && Math.abs(pos.getZ() - pos2.getZ()) <= 1;
    }

    public void handleFlooredWorld(long max, AbsorptionPosData absorptionPosData, List<VecBlockingData> list, VecBlockingData vecBlockingData, int flooredWorldValue, int rocketsBuyBound) {
        this.latestTick = Math.max(this.latestTick, max);
        MinecraftClient instance = MinecraftClient.getInstance();
        ClientWorld world = instance.world;
        ClientPlayerEntity player = instance.player;
        if (world != null && player != null && absorptionPosData != null && absorptionPosData.pos() != null && absorptionPosData.box() != null) {
            int flooredWorldValue3;
            if (world != this.world) {
                this.updateFlooredTime();
                this.world = world;
                this.latestTick = max;
            }
            this.floored = BlockPos.ofFloored((Position)absorptionPosData.pos());
            this.handleBowGapple(max, list);
            this.handle(max);
            this.handleChgBlock((World)world, max);
            int n = flooredWorldValue3 = this.canTime(max) ? 10 : 2;
            if (this.flooredImmutableValue == Long.MIN_VALUE || max - this.flooredImmutableValue >= (long)flooredWorldValue3 || max < this.flooredImmutableValue) {
                this.handleFlooredImmutable((World)world, max);
            }
            this.handleXancDeque(max);
            if (World.NETHER.equals(world.getRegistryKey())) {
                this.updateInstancePos();
            } else {
                this.handleAmountPos(player, absorptionPosData, vecBlockingData, flooredWorldValue, rocketsBuyBound, max);
            }
        } else {
            this.updateInstancePos();
        }
    }

    public HimEtaData getPosHimEtaData() {
        return this.posHimEtaData;
    }

    private void handleFlooredImmutable(World world2, long time) {
        long flooredImmutableValue2 = this.flooredImmutableValue;
        this.flooredImmutableValue = time;
        if (this.floored != null) {
            BlockPos.Mutable mutable = new BlockPos.Mutable();
            for (int i = -3; i <= 3; ++i) {
                for (int j = -6; j <= 6; ++j) {
                    for (int k = -6; k <= 6; ++k) {
                        long long2;
                        Tracked tracked;
                        mutable.set(this.floored.getX() + j, this.floored.getY() + i, this.floored.getZ() + k);
                        BlockState blockState = world2.getBlockState((BlockPos)mutable);
                        if (!blockState.isOf(Blocks.RESPAWN_ANCHOR) || (tracked = this.glwChgTrackedMap.get(long2 = mutable.asLong())) != null && !tracked.glwChgActive) continue;
                        if (tracked != null) {
                            this.glwChgTrackedMap.remove(long2);
                        }
                        long flooredImmutableValue = flooredImmutableValue2 != Long.MIN_VALUE && flooredImmutableValue2 < time ? flooredImmutableValue2 + 1L : time - 4L - 1L;
                        this.handleAncTime(mutable.toImmutable(), (Integer)blockState.get((Property)RespawnAnchorBlock.CHARGES), time, flooredImmutableValue, false, this.getTime(long2, time));
                    }
                }
            }
        }
    }

    static int getValue(boolean blockPosFlag, double blockPosValue, boolean blockPosFlag2) {
        if (!Double.isNaN(blockPosValue) && !Double.isInfinite(blockPosValue)) {
            long blockPosValue2;
            long l = blockPosValue2 = blockPosValue <= 4.5 ? 0L : (long)Math.ceil((blockPosValue - 4.5) / 0.28);
            long blockPosBound = (blockPosFlag ? 1L : 2L + (blockPosFlag2 ? 0L : 1L)) + blockPosValue2;
            return (int)Math.min(99L, blockPosBound);
        }
        return 99;
    }

    public void handleTimeFlag(BlockPos pos, long time) {
        if (pos != null) {
            long long2 = pos.asLong();
            this.blockPosPositionMap.put(long2, time + 200L);
            Tracked tracked = this.glwChgTrackedMap.get(long2);
            if (tracked != null && !tracked.glwChgActive) {
                if (!tracked.xancActive && time >= tracked.xancValue && time - tracked.xancValue <= 2L) {
                    this.handleFlag(tracked);
                    tracked.foeEntityId = -1;
                    if (this.activeAnchorCount > 0) {
                        --this.activeAnchorCount;
                    }
                }
                tracked.xancActive = true;
                tracked.ancValue = time;
            }
            this.handleInstancePos(pos);
        }
    }

    private void handle(long blockPosLimit) {
        this.blockPosPositionMap.values().removeIf(until -> until < blockPosLimit);
        this.flooredPositionMap.values().removeIf(until -> until < blockPosLimit);
    }

    boolean canFlagForBlockPos(BlockPos pos) {
        Tracked tracked = pos == null ? null : this.glwChgTrackedMap.get(pos.asLong());
        return tracked != null && !tracked.glwChgActive && tracked.xancActive;
    }

    private void handleFlag(Tracked tracked) {
        if (tracked.ancActive) {
            Foe foe;
            tracked.ancActive = false;
            Foe foe2 = foe = tracked.foeEntityId == -1 ? null : this.bowGappleFoeMap.get(tracked.foeEntityId);
            if (foe != null && foe.ancCount > 0) {
                --foe.ancCount;
            }
        }
    }

    public void handleImmutable(BlockPos pos, long immutableValue) {
        if (pos != null) {
            BlockPos immutable = pos.toImmutable();
            this.flooredPositionMap.put(immutable.asLong(), immutableValue + 200L);
            for (Tracked tracked : this.glwChgTrackedMap.values()) {
                tracked.glwChgBlockPosList.remove(immutable);
            }
        }
    }

    public boolean canBowGapple(int bowGappleValue) {
        if (bowGappleValue == -1) {
            return false;
        }
        for (Tracked tracked : this.glwChgTrackedMap.values()) {
            if (tracked.glwChgActive || tracked.foeEntityId != bowGappleValue || BlockPosHelperGapple.canTimeFlag(tracked, this.latestTick) || !BlockPosHelperGapple.canFlag(this.latestTick, tracked.xancValue, 4) && !BlockPosHelperGapple.canFlag(this.latestTick, tracked.xancTimeGlwChg, 4)) continue;
            return true;
        }
        Foe foe = this.bowGappleFoeMap.get(bowGappleValue);
        if (foe != null && foe.bowGappleActive && foe.vecVec3d != null && (foe.bowGappleBowGappleType == BowGappleType.ANCHOR || foe.bowGappleBowGappleType == BowGappleType.GLOWSTONE)) {
            for (Tracked tracked2 : this.glwChgTrackedMap.values()) {
                if (tracked2.glwChgActive || tracked2.blockState != 0 && tracked2.foeEntityId != -1 || !(BlockPosHelperGapple.getAmount(foe.vecVec3d, tracked2.blockPos) <= 4.5)) continue;
                return true;
            }
            return false;
        }
        return false;
    }

    private long getTime(long blockPosValue, long blockPosValue2) {
        Long long2 = this.blockPosPositionMap.get(blockPosValue);
        return long2 != null && long2 >= blockPosValue2 ? long2 - 200L : Long.MIN_VALUE;
    }

    static boolean canCenterDistance(BlockPos pos, long centerDistanceValue, List<Vec3d> list, List<Long> list2) {
        if (pos != null && list != null && list2 != null) {
            Vec3d center = Vec3d.ofCenter((Vec3i)pos);
            for (int i = 0; i < list.size() && i < list2.size(); ++i) {
                Vec3d vec3d = list.get(i);
                long boomtick = list2.get(i);
                if (vec3d == null || Math.abs(boomtick - centerDistanceValue) > 1L || !(vec3d.distanceTo(center) <= 1.5)) continue;
                return true;
            }
            return false;
        }
        return false;
    }

    public List<HimEtaData> getCopyOf() {
        return this.copyOf;
    }

    void handleDequeArray(Vec3d vec, float dequeArrayValue, long entityBound) {
        if (vec != null && BlockPosHelperGapple.canFlag(dequeArrayValue)) {
            this.arrayDeque.addLast(new BoomRec(vec, entityBound));
            while (this.arrayDeque.size() > 16) {
                this.arrayDeque.removeFirst();
            }
        }
    }

    static int getSwingCenter(BlockPos pos, long swingCenterLimit, List<Cand> list) {
        if (pos != null && list != null) {
            Vec3d center = Vec3d.ofCenter((Vec3i)pos);
            int swingCenterValue = -1;
            double maxValue = Double.MAX_VALUE;
            int swingCenterValue2 = -1;
            double maxValue3 = Double.MAX_VALUE;
            for (Cand cand : list) {
                if (cand == null || cand.eye() == null) continue;
                double distanceTo = cand.eye().distanceTo(center);
                if (cand.lastSwing() != Long.MIN_VALUE && swingCenterLimit >= cand.lastSwing() && swingCenterLimit - cand.lastSwing() <= 3L && distanceTo <= 5.5 && distanceTo < maxValue) {
                    maxValue = distanceTo;
                    swingCenterValue = cand.id();
                }
                if (!(distanceTo <= 6.0) || !(distanceTo < maxValue3)) continue;
                maxValue3 = distanceTo;
                swingCenterValue2 = cand.id();
            }
            return swingCenterValue != -1 ? swingCenterValue : swingCenterValue2;
        }
        return -1;
    }

    static double getAmount(double blockPosValue, long xancLimit) {
        return Double.isNaN(blockPosValue) ? (double)xancLimit : blockPosValue + 0.5 * ((double)xancLimit - blockPosValue);
    }

    public float getAmountFlag(BlockPos pos) {
        if (pos == null) {
            return Float.NaN;
        }
        Tracked tracked = this.glwChgTrackedMap.get(pos.asLong());
        return tracked != null && !tracked.glwChgActive ? tracked.boxBounding : Float.NaN;
    }

    static boolean canFlag(float blockPosValue) {
        return Math.abs(blockPosValue - 5.0f) <= 0.05f;
    }

    private static boolean canFlag(Map<Long, Long> map, long blockPosValue, long blockPosValue2) {
        Long own2 = map.get(blockPosValue);
        return own2 != null && own2 >= blockPosValue2;
    }

    double getAmount(int blockPosValue) {
        Foe foe = this.bowGappleFoeMap.get(blockPosValue);
        return foe == null ? Double.NaN : foe.lastXancLimit;
    }

    private List<Cand> getVecFlag() {
        ArrayList<Cand> arrayList = new ArrayList<Cand>(this.bowGappleFoeMap.size());
        for (Foe foe : this.bowGappleFoeMap.values()) {
            if (!foe.bowGappleActive || foe.vecVec3d == null) continue;
            Long long2 = this.bowGapplePositionMap.get(foe.vecValue);
            arrayList.add(new Cand(foe.vecValue, foe.vecVec3d, long2 == null ? Long.MIN_VALUE : long2));
        }
        return arrayList;
    }

    int getValue(BlockPos pos) {
        Tracked tracked = pos == null ? null : this.glwChgTrackedMap.get(pos.asLong());
        return tracked == null ? -1 : tracked.foeEntityId;
    }

    static int getValue(int blockPosBound, boolean blockPosFlag, boolean blockPosFlag2, int blockPosLimit, double blockPosValue, long cheapHigh) {
        if (!blockPosFlag && blockPosFlag2 && blockPosLimit >= 2 && Double.isFinite(blockPosValue)) {
            int rocketsBuyBound = (int)Math.round(blockPosValue) - (int)Math.min(99L, Math.max(0L, cheapHigh));
            return Math.min(blockPosBound, Math.max(1, rocketsBuyBound));
        }
        return blockPosBound;
    }

    private static boolean canFlag(long blockPosLimit, long blockPosValue, int blockPosLimit2) {
        return blockPosValue != Long.MIN_VALUE && blockPosLimit != Long.MIN_VALUE && blockPosLimit >= blockPosValue && blockPosLimit - blockPosValue <= (long)blockPosLimit2;
    }

    private boolean canVecDistance(Tracked tracked, Vec3d vec, Vec3d vec2, int vecDistanceValue, long vecDistanceValue2) {
        if (tracked.posActive || Float.isNaN(tracked.creativeSpectator) || tracked.lastPosTick == Long.MIN_VALUE || vecDistanceValue2 - tracked.lastPosTick >= 4L || vecDistanceValue2 < tracked.lastPosTick) {
            return true;
        }
        if (tracked.lastTrackedPos == null || tracked.lastTrackedPos.distanceTo(vec) > 0.3) {
            return true;
        }
        return tracked.posValue != vecDistanceValue ? true : vec2 != null && (tracked.vec3d2Pos == null || tracked.vec3d2Pos.distanceTo(vec2) > 0.3);
    }

    static double getAmount(Vec3d vec, BlockPos pos) {
        if (vec != null && pos != null) {
            double blockPosFactor = Math.max(Math.max((double)pos.getX() - vec.x, 0.0), vec.x - ((double)pos.getX() + 1.0));
            double max2 = Math.max(Math.max((double)pos.getY() - vec.y, 0.0), vec.y - ((double)pos.getY() + 1.0));
            double max3 = Math.max(Math.max((double)pos.getZ() - vec.z, 0.0), vec.z - ((double)pos.getZ() + 1.0));
            return Math.sqrt(blockPosFactor * blockPosFactor + max2 * max2 + max3 * max3);
        }
        return Double.POSITIVE_INFINITY;
    }

    private static final class Foe {
        int xancHitCount;
        long lastBowTick;
        int ancCount;
        BowGappleType bowGappleType;
        boolean bowGappleActive;
        long bowGappleValue;
        Vec3d vecVec3d;
        long ancValue;
        BowGappleType bowGappleBowGappleType = BowGappleType.EMPTY;
        double lastXancLimit;
        final int vecValue;

        Foe(int value) {
            this.bowGappleType = BowGappleType.EMPTY;
            this.lastBowTick = Long.MIN_VALUE;
            this.ancValue = Long.MIN_VALUE;
            this.bowGappleValue = Long.MIN_VALUE;
            this.lastXancLimit = Double.NaN;
            this.vecValue = value;
        }
    }

    private static final class Tracked {
        boolean ancActive;
        float entityReachLimit;
        final BlockPos blockPos;
        int foeEntityId = -1;
        long lastPosTick;
        float boxBounding;
        Vec3d vec3d2Pos;
        int blockState;
        final List<BlockPos> glwChgBlockPosList;
        long xancTimeGlwChg = Long.MIN_VALUE;
        Vec3d lastTrackedPos;
        int posValue;
        final long xancValue;
        long xancTimeAnc;
        boolean glwChgActive;
        long ancValue;
        long xancTime = Long.MIN_VALUE;
        boolean posActive = true;
        float creativeSpectator;
        boolean xancActive;

        Tracked(BlockPos blockPos, int blockState, long time) {
            this.ancValue = Long.MIN_VALUE;
            this.glwChgBlockPosList = new ArrayList<BlockPos>(2);
            this.lastPosTick = Long.MIN_VALUE;
            this.posValue = Integer.MIN_VALUE;
            this.creativeSpectator = Float.NaN;
            this.boxBounding = Float.NaN;
            this.entityReachLimit = Float.NaN;
            this.blockPos = blockPos;
            this.blockState = blockState;
            this.xancValue = time;
            this.xancTimeAnc = time;
        }
    }

    private record Eye(Vec3d eye, boolean glow) {
    }

    public static enum Kind {
        ANCHOR,
        GLOWSTONE,
        OBSIDIAN,
        AIR,
        OTHER;

    }

    private record BoomRec(Vec3d center, long tick) {
    }

    record Cand(int id, Vec3d eye, long lastSwing) {
    }
}

