/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.categories.donutsmp;

import dev.koth.engine.categories.settings.Notifications;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.StringBase;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.render.VertexBuilderUtils;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.ChunkScanScheduler;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.SeedFeatureEngine;
import dev.koth.engine.utils.SusGrowthBaseline;
import dev.koth.engine.utils.SusGrowthHints;
import dev.koth.engine.utils.SusLiveBlockHook;
import dev.koth.engine.utils.SusLiveChunkState;
import dev.koth.engine.utils.SusLiveDetectionMark;
import dev.koth.engine.utils.SusLiveDetectionThresholds;
import dev.koth.engine.utils.SusLiveHighlightPolicy;
import dev.koth.engine.utils.SusLiveNotice;
import dev.koth.engine.utils.SusLiveScanCycle;
import dev.koth.engine.utils.SusLiveTracker;
import dev.koth.engine.utils.SusMobActivityFilter;
import dev.koth.engine.utils.SusOwnCheck;
import dev.koth.engine.utils.SusSyntheticZoneAnalyzer;
import dev.koth.engine.utils.SusSyntheticZonePolicy;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldView;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import net.minecraft.world.gen.feature.PlacedFeature;
import org.joml.Matrix4f;

public class SusChunkFinder
extends Module {
    private final SusLiveTracker liveTracker = new SusLiveTracker();
    private final Set<Long> liveOnlyKeys = new HashSet<Long>();
    private final List<RenderFlag> renderOrder = new ArrayList<RenderFlag>();
    private final SusGrowthBaseline growthBaseline = new SusGrowthBaseline(0, -1, 12, 10, 10, -1, 4, 4, 2);
    private static final int UNIT_STEP = 1;
    private static final Direction[] GROWTH_NEIGHBORS = Direction.values();
    private final BooleanSetting amethyst;
    private final BooleanSetting rotatedDeepslate;
    private final BooleanSetting beeNest;
    private final SeedFeatureEngine seedFeatureEngine;
    private int tickCounter;
    private final BooleanSetting bamboo;
    private final BooleanSetting kelp;
    private final ChunkScanScheduler hashChunk;
    private int settingsHash;
    private ClientWorld stateWorld;
    private final BooleanSetting caveVines;
    private final BooleanSetting smartAdjustment;
    private final IntegerSetting overlayAlpha;
    private final BooleanSetting cocoa;
    private final Long2ObjectOpenHashMap<Flag> flaggedChunks;
    private final BooleanSetting vines;
    private final IntegerSetting sensitivity;
    private final IntegerSetting simulationDistance = new IntegerSetting("Simulation Distance", "How many chunks out from you to scan and render.", 4, 1, 12);
    private final StringBase seed;
    private final List<Tracked> trackedFeatures;

    private static int classifyBlock(BlockState state, boolean bambooLargeFlag, boolean enabled, boolean bambooLargeFlag3, boolean bambooLargeFlag4, boolean bambooLargeFlag5, boolean bambooLargeFlag6, boolean bambooLargeFlag7, boolean bambooLargeFlag8) {
        if (state.isAir()) {
            return 0;
        }
        if (bambooLargeFlag && state.isOf(Blocks.DEEPSLATE) && state.contains((Property)Properties.AXIS) && state.get((Property)Properties.AXIS) != Direction.Axis.Y) {
            return 1;
        }
        if (enabled && state.isOf(Blocks.AMETHYST_CLUSTER)) {
            return 2;
        }
        if (bambooLargeFlag3 && SusChunkFinder.hasGlowBerries(state)) {
            return 3;
        }
        if (bambooLargeFlag4 && state.isOf(Blocks.COCOA) && state.contains((Property)Properties.AGE_2) && (Integer)state.get((Property)Properties.AGE_2) == 2) {
            return 4;
        }
        if (bambooLargeFlag5 && (state.isOf(Blocks.BEE_NEST) || state.isOf(Blocks.BEEHIVE)) && state.contains((Property)Properties.HONEY_LEVEL) && (Integer)state.get((Property)Properties.HONEY_LEVEL) == 5) {
            return 5;
        }
        if (bambooLargeFlag6 && state.isOf(Blocks.KELP_PLANT)) {
            return 6;
        }
        if (bambooLargeFlag7 && state.isOf(Blocks.BAMBOO) && state.contains((Property)Properties.BAMBOO_LEAVES) && String.valueOf(state.get((Property)Properties.BAMBOO_LEAVES)).equalsIgnoreCase("LARGE")) {
            return 7;
        }
        return bambooLargeFlag8 && state.isOf(Blocks.VINE) ? 8 : 0;
    }

    @Override
    protected void onReset() {
        if (SusChunkFinder.mc.world != null && SusChunkFinder.mc.player != null) {
            for (long key : this.liveOnlyKeys) {
                this.flaggedChunks.remove(key);
            }
            this.liveOnlyKeys.clear();
            this.liveTracker.bindWorld(SusChunkFinder.mc.world);
            this.liveTracker.bindConnection(mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getConnection());
            this.liveTracker.scanMobs(SusChunkFinder.mc.world, (PlayerEntity)SusChunkFinder.mc.player, SusChunkFinder.mc.world.getSimulationDistance(), System.currentTimeMillis());
            int value = this.computeSettingsHash();
            if (SusChunkFinder.mc.world != this.stateWorld || value != this.settingsHash) {
                this.liveTracker.clear();
                this.growthBaseline.clear();
                this.settingsHash = value;
                this.stateWorld = SusChunkFinder.mc.world;
                this.flaggedChunks.clear();
                this.hashChunk.clearScannedChunks();
            }
            this.liveTracker.publishIngressSnapshot(SusChunkFinder.mc.world, mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getConnection(), SusChunkFinder.mc.player.getX(), SusChunkFinder.mc.player.getY(), SusChunkFinder.mc.player.getZ(), SusChunkFinder.mc.world.getSimulationDistance());
            ChunkPos chunkPos = SusChunkFinder.mc.player.getChunkPos();
            int iIiValue = this.simulationDistance.getValue();
            boolean[] growth = new boolean[]{this.kelp.isEnabled(), this.caveVines.isEnabled(), this.vines.isEnabled(), this.amethyst.isEnabled(), this.bamboo.isEnabled(), this.cocoa.isEnabled(), this.beeNest.isEnabled(), false, false};
            long now = System.currentTimeMillis();
            List liveFinds = SusLiveScanCycle.tickBeforeScan(() -> this.liveTracker.tick(SusChunkFinder.mc.player.getX(), SusChunkFinder.mc.player.getY(), SusChunkFinder.mc.player.getZ(), SusChunkFinder.mc.world.getSimulationDistance(), SusLiveDetectionThresholds.v1Live(this.sensitivity.getValue()), this.smartAdjustment.isEnabled(), growth, now, id -> {
                Entity entity = SusChunkFinder.mc.world.getEntityById(id);
                return entity != null && !(entity instanceof PlayerEntity);
            }, SusChunkFinder.mc.world.getBottomSectionCoord(), (cx, cz) -> SusChunkFinder.mc.world.getChunkManager().getWorldChunk(cx.intValue(), cz.intValue()) != null, (x, y, z, radius) -> SusMobActivityFilter.mobOnly(SusChunkFinder.mc.world, (PlayerEntity)SusChunkFinder.mc.player, x, y, z, radius), (cx, cz) -> SusChunkFinder.mc.world.getChunkManager().getWorldChunk(cx.intValue(), cz.intValue())), () -> this.hashChunk.scanChunks(SusChunkFinder.mc.world, chunkPos.x, chunkPos.z, iIiValue, 15000L, ChunkScanScheduler.getFpsScaledBudgetNanos(400), this::updateChunkFlag));
            List<SusLiveTracker.Find> freshFinds = this.liveTracker.takeFreshFindings();
            HashSet<Long> noticeKeys = new HashSet<Long>();
            for (SusLiveTracker.Find find : freshFinds) {
                noticeKeys.add(SusLiveDetectionMark.from(find).packedChunkPos());
            }
            for (SusLiveTracker.Find find : (Iterable<SusLiveTracker.Find>)(Object)(liveFinds)) {
                long key = SusLiveDetectionMark.from(find).packedChunkPos();
                this.acceptLiveFind(find, noticeKeys.contains(key));
            }
            if (++this.tickCounter % 40 == 0) {
                this.growthBaseline.prune(chunkPos.x, chunkPos.z, 64);
                int iIiValue2 = iIiValue + 2;
                ObjectIterator fastIterator = this.flaggedChunks.long2ObjectEntrySet().fastIterator();
                while (fastIterator.hasNext()) {
                    long longKey = ((Long2ObjectMap.Entry)fastIterator.next()).getLongKey();
                    if (Math.abs(ChunkPos.getPackedX((long)longKey) - chunkPos.x) <= iIiValue2 && Math.abs(ChunkPos.getPackedZ((long)longKey) - chunkPos.z) <= iIiValue2) continue;
                    fastIterator.remove();
                }
                this.hashChunk.removeFarChunks(chunkPos.x, chunkPos.z, iIiValue2 + 2);
            }
            this.refreshRenderOrder();
        }
    }

    private void refreshRenderOrder() {
        this.renderOrder.clear();
        for (Long2ObjectMap.Entry entry : this.flaggedChunks.long2ObjectEntrySet()) {
            this.renderOrder.add(new RenderFlag(entry.getLongKey(), (Flag)entry.getValue()));
        }
        this.renderOrder.sort((left, right) -> SusLiveHighlightPolicy.compareChunkPriority(left.flag.score, right.flag.score));
    }

    void acceptLiveFind(SusLiveTracker.Find find) {
        this.acceptLiveFind(find, true);
    }

   private void acceptLiveFind(SusLiveTracker.Find find, boolean announce) {
      SusLiveDetectionMark mark = SusLiveDetectionMark.from(find);
      long key = mark.packedChunkPos();
      SusChunkFinder.Flag flag = (SusChunkFinder.Flag)this.flaggedChunks.get(key);
      boolean added = flag == null;
      if (added) {
         flag = new SusChunkFinder.Flag();
         this.flaggedChunks.put(key, flag);
         this.liveOnlyKeys.add(key);
      }

      flag.score = mark.roundedScore();
      flag.minY = mark.minY();
      flag.maxY = mark.maxY();
      flag.blockPositions.clear();

      for (SusLiveChunkState.Position position : mark.positions()) {
         flag.blockPositions.add(new int[]{position.x(), position.y(), position.z()});
      }

      if (added && announce && mc.player != null) {
         int x = (int)Math.round(mark.centerX());
         int z = (int)Math.round(mark.centerZ());
         int distance = (int)Math.hypot(x - mc.player.getX(), z - mc.player.getZ());
         String message = SusLiveNotice.format(find.reason(), distance, x, z);
         if (Notifications.isInstanceBase()) {
            DisabledEnabled.getInstance().handleDisabledEnabled("Sus Chunk", message, true);
         } else {
            mc.player.sendMessage(Text.literal("§c[Sus Chunk] §f" + message), false);
         }
      }
   }

    private static boolean hasGlowBerries(BlockState state) {
        return (state.isOf(Blocks.CAVE_VINES) || state.isOf(Blocks.CAVE_VINES_PLANT)) && state.contains((Property)Properties.BERRIES) && (Boolean)state.get((Property)Properties.BERRIES) != false;
    }

    private static RegistryKey<PlacedFeature> getPlacedFeatureKey(String registryText) {
        return RegistryKey.of((RegistryKey)RegistryKeys.PLACED_FEATURE, (Identifier)Identifier.of((String)"minecraft", (String)registryText));
    }

    private int getFlagThreshold() {
        int susChunkValue = this.sensitivity.getValue();
        return Math.max(6, 46 - susChunkValue * 4);
    }

    @Override
    protected void onDisable() {
        SusLiveBlockHook.unregister(this.liveTracker);
        this.liveTracker.bindConnection(null);
        this.liveTracker.bindWorld(null);
        this.stateWorld = null;
        this.liveTracker.clear();
        this.liveOnlyKeys.clear();
        this.growthBaseline.clear();
        this.flaggedChunks.clear();
        this.renderOrder.clear();
        this.hashChunk.clearScannedChunks();
    }

    private int scoreSeedPredictedFeatures(WorldChunk worldChunk, ChunkPos chunkPos, List<int[]> list) {
        try {
            Long hashCode = SeedFeatureEngine.parseSeed(this.seed.getCurrentText());
            if (hashCode != null && SusChunkFinder.mc.world != null) {
                DynamicRegistryManager registryManager = SusChunkFinder.mc.world.getRegistryManager();
                int worldRegistry = 0;
                for (Tracked tracked : this.trackedFeatures) {
                    boolean anyMatch;
                    if (!tracked.toggle().isEnabled() || !(anyMatch = tracked.keys().stream().anyMatch(registryKey -> registryKey.getValue().getPath().contains("amethyst") || registryKey.getValue().getPath().contains("geode")))) continue;
                    int worldRegistryCounter = 0;
                    int worldRegistryCounter2 = 0;
                    for (RegistryKey<PlacedFeature> registryKey2 : tracked.keys()) {
                        for (BlockPos blockPos : this.seedFeatureEngine.computeFeaturePositions((WorldView)SusChunkFinder.mc.world, registryManager, hashCode, chunkPos.x, chunkPos.z, registryKey2)) {
                            if (SusOwnCheck.isMarked(SusChunkFinder.mc.world, blockPos.getX(), blockPos.getY(), blockPos.getZ())) continue;
                            ++worldRegistryCounter;
                            if (this.isAnyBlockNearby(blockPos, tracked.blocks())) {
                                ++worldRegistryCounter2;
                                continue;
                            }
                            if (!anyMatch || list.size() >= 64) continue;
                            list.add(new int[]{blockPos.getX(), blockPos.getY(), blockPos.getZ()});
                        }
                    }
                    if (!anyMatch || worldRegistryCounter <= 0 || worldRegistryCounter2 != 0) continue;
                    worldRegistry += 14 * Math.min(worldRegistryCounter, 3);
                }
                return worldRegistry;
            }
            return 0;
        } catch (Throwable e) {
            return 0;
        }
    }

    private void updateChunkFlag(WorldChunk worldChunk, long hashOpenValue) {
        try {
            ChunkPos chunkPos = worldChunk.getPos();
            SusSyntheticZonePolicy.ScanDecision decision = SusSyntheticZoneAnalyzer.scanDecision(SusChunkFinder.mc.world, worldChunk);
            if (decision == SusSyntheticZonePolicy.ScanDecision.DEFERRED) {
                this.hashChunk.shortenRescanDelay(chunkPos.x, chunkPos.z, 2000L);
                return;
            }
            if (decision == SusSyntheticZonePolicy.ScanDecision.FILTERED) {
                this.liveTracker.recordScanHint(chunkPos.x, chunkPos.z, 0, 6);
                return;
            }
            this.analyzeChunk(worldChunk, chunkPos);
        } catch (Throwable e) {
            this.liveTracker.recordScanHint(worldChunk.getPos().x, worldChunk.getPos().z, 0, 6);
        }
    }

    private int computeSettingsHash() {
        int integerValue = (this.kelp.isEnabled() ? 1 : 0) | (this.caveVines.isEnabled() ? 2 : 0) | (this.vines.isEnabled() ? 4 : 0) | (this.amethyst.isEnabled() ? 8 : 0) | (this.bamboo.isEnabled() ? 16 : 0) | (this.cocoa.isEnabled() ? 32 : 0) | (this.beeNest.isEnabled() ? 64 : 0) | (this.rotatedDeepslate.isEnabled() ? 128 : 0) | (this.smartAdjustment.isEnabled() ? 256 : 0);
        int settings = 31 * (31 * this.seed.getCurrentText().hashCode() + this.sensitivity.getValue()) + integerValue;
        return SusOwnCheck.includeRevision(settings, SusOwnCheck.revision());
    }

    private Flag analyzeChunk(WorldChunk worldChunk, ChunkPos chunkPos) {
        ChunkSection[] sectionArray = worldChunk.getSectionArray();
        int bottomY = SusChunkFinder.mc.world.getBottomY();
        ClientWorld scanWorld = SusChunkFinder.mc.world;
        BlockPos.Mutable neighborPos = new BlockPos.Mutable();
        boolean[] opaqueNeighbors = new boolean[6];
        int sectionTotal = 0;
        int sectionTotal2 = 0;
        int sectionTotal3 = 0;
        int sectionTotal4 = 0;
        int sectionTotal5 = 0;
        int sectionTotal6 = 0;
        int sectionTotal7 = 0;
        int sectionCounter = 0;
        ArrayList<int[]> items = new ArrayList<int[]>();
        int sectionLimit = Integer.MAX_VALUE;
        int sectionValue = Integer.MIN_VALUE;
        boolean booleanValue = this.rotatedDeepslate.isEnabled();
        boolean enabled = this.amethyst.isEnabled();
        boolean enabled3 = this.caveVines.isEnabled();
        boolean enabled4 = this.cocoa.isEnabled();
        boolean enabled5 = this.beeNest.isEnabled();
        boolean enabled6 = this.kelp.isEnabled();
        boolean enabled7 = this.bamboo.isEnabled();
        boolean enabled8 = this.vines.isEnabled();
        if (!(booleanValue || enabled || enabled3 || enabled4 || enabled5 || enabled6 || enabled7 || enabled8)) {
            this.liveTracker.recordScanHint(chunkPos.x, chunkPos.z, 0, 6);
            return null;
        }
        BlockState blockState = null;
        int classifyBlock2 = 0;
        for (int i = 0; i < sectionArray.length; ++i) {
            ChunkSection chunkSection = sectionArray[i];
            if (chunkSection == null || chunkSection.isEmpty() || !chunkSection.hasAny(doKelp -> SusChunkFinder.classifyBlock(doKelp, booleanValue, enabled, enabled3, enabled4, enabled5, enabled6, enabled7, enabled8) != 0)) continue;
            int sectionValue3 = bottomY + (i << 4);
            for (int j = 0; j < 16; ++j) {
                for (int k = 0; k < 16; ++k) {
                    for (int m = 0; m < 16; ++m) {
                        BlockState blockState2 = chunkSection.getBlockState(k, j, m);
                        if (blockState2 != blockState) {
                            blockState = blockState2;
                            classifyBlock2 = SusChunkFinder.classifyBlock(blockState2, booleanValue, enabled, enabled3, enabled4, enabled5, enabled6, enabled7, enabled8);
                        }
                        int blockX = (chunkPos.x << 4) + k;
                        int blockY = sectionValue3 + j;
                        int blockZ = (chunkPos.z << 4) + m;
                        if (classifyBlock2 == 0 || SusOwnCheck.isMarked(scanWorld, blockX, blockY, blockZ) || classifyBlock2 == 1 && !SusChunkFinder.hasExposedFace(scanWorld, blockX, blockY, blockZ, neighborPos, opaqueNeighbors)) continue;
                        int sectionLimit2 = 0;
                        switch (classifyBlock2) {
                            case 1: {
                                if (sectionTotal >= 24) break;
                                sectionTotal += 10;
                                sectionLimit2 = 10;
                                break;
                            }
                            case 2: {
                                if (sectionTotal2 >= 24) break;
                                sectionTotal2 += 6;
                                sectionLimit2 = 6;
                                break;
                            }
                            case 3: {
                                if (sectionTotal3 >= 24) break;
                                sectionTotal3 += 5;
                                sectionLimit2 = 5;
                                break;
                            }
                            case 4: {
                                if (sectionTotal4 >= 24) break;
                                sectionTotal4 += 5;
                                sectionLimit2 = 5;
                                break;
                            }
                            case 5: {
                                if (sectionTotal5 >= 24) break;
                                sectionTotal5 += 6;
                                sectionLimit2 = 6;
                                break;
                            }
                            case 6: {
                                if (sectionTotal6 >= 24) break;
                                sectionTotal6 += 2;
                                sectionLimit2 = 2;
                                break;
                            }
                            case 7: {
                                if (sectionTotal7 >= 24) break;
                                sectionTotal7 += 2;
                                sectionLimit2 = 2;
                                break;
                            }
                            case 8: {
                                if (sectionCounter >= 24) break;
                                ++sectionCounter;
                                sectionLimit2 = 1;
                            }
                        }
                        if (sectionLimit2 <= 0) continue;
                        int sectionValue4 = (chunkPos.x << 4) + k;
                        int sectionLimit3 = sectionValue3 + j;
                        int sectionValue5 = (chunkPos.z << 4) + m;
                        if (items.size() < 64) {
                            items.add(new int[]{sectionValue4, sectionLimit3, sectionValue5});
                        }
                        if (sectionLimit3 < sectionLimit) {
                            sectionLimit = sectionLimit3;
                        }
                        if (sectionLimit3 <= sectionValue) continue;
                        sectionValue = sectionLimit3;
                    }
                }
            }
        }
        int worldRegistry = this.scoreSeedPredictedFeatures(worldChunk, chunkPos, items);
        if (worldRegistry > 0) {
            for (int[] sectionValues : items) {
                if (sectionValues[1] < sectionLimit) {
                    sectionLimit = sectionValues[1];
                }
                if (sectionValues[1] <= sectionValue) continue;
                sectionValue = sectionValues[1];
            }
        }
        int[] growth = this.growthBaseline.observe(chunkPos.x, chunkPos.z, System.identityHashCode(worldChunk), new int[]{0, sectionTotal, sectionTotal2, sectionTotal3, sectionTotal4, sectionTotal5, sectionTotal6, sectionTotal7, sectionCounter});
        sectionTotal = growth[1];
        sectionTotal2 = growth[2];
        sectionTotal3 = growth[3];
        sectionTotal4 = growth[4];
        sectionTotal5 = growth[5];
        sectionTotal6 = growth[6];
        sectionTotal7 = growth[7];
        sectionCounter = growth[8];
        int value = SusGrowthHints.v1RawScore(growth, worldRegistry);
        String hintLabel = SusGrowthHints.v1Label(growth, worldRegistry);
        this.liveTracker.recordScanHint(chunkPos.x, chunkPos.z, value, 6, hintLabel);
        int value2 = (sectionTotal > 0 ? 1 : 0) + (sectionTotal2 > 0 ? 1 : 0) + (sectionTotal3 > 0 ? 1 : 0) + (sectionTotal4 > 0 ? 1 : 0) + (sectionTotal5 > 0 ? 1 : 0) + (sectionTotal6 > 0 ? 1 : 0) + (sectionTotal7 > 0 ? 1 : 0) + (sectionCounter > 0 ? 1 : 0) + (worldRegistry > 0 ? 1 : 0);
        int flagThreshold = this.getFlagThreshold();
        if (this.smartAdjustment.isEnabled() && worldRegistry == 0 && sectionTotal == 0 && sectionTotal2 == 0 && sectionTotal3 == 0 && sectionTotal4 == 0 && sectionTotal5 == 0) {
            flagThreshold += 12;
        }
        if (value < flagThreshold) {
            return null;
        }
        Flag baseSection = new Flag();
        baseSection.score = value;
        baseSection.distinctSignalCount = value2;
        baseSection.blockPositions = items;
        baseSection.minY = sectionLimit == Integer.MAX_VALUE ? (int)SusChunkFinder.mc.player.getY() - 4 : sectionLimit;
        baseSection.maxY = sectionValue == Integer.MIN_VALUE ? (int)SusChunkFinder.mc.player.getY() + 4 : sectionValue;
        return baseSection;
    }

    private static boolean hasExposedFace(ClientWorld world, int x, int y, int z, BlockPos.Mutable neighborPos, boolean[] opaqueNeighbors) {
        int face = 0;
        for (Direction direction : GROWTH_NEIGHBORS) {
            if (face >= opaqueNeighbors.length) break;
            neighborPos.set(x + direction.getOffsetX(), y + direction.getOffsetY(), z + direction.getOffsetZ());
            WorldChunk neighborChunk = world.getChunkManager().getWorldChunk(neighborPos.getX() >> 4, neighborPos.getZ() >> 4);
            if (neighborChunk == null) {
                opaqueNeighbors[face++] = SusGrowthHints.opaque(false, 15, true);
                continue;
            }
            BlockState neighbor = world.getBlockState((BlockPos)neighborPos);
            opaqueNeighbors[face++] = SusGrowthHints.opaque(true, neighbor.getOpacity(), neighbor.isSolidBlock((BlockView)world, (BlockPos)neighborPos));
        }
        return face == 6 && SusGrowthHints.hasNonOpaqueNeighbor(opaqueNeighbors);
    }

    @Override
    protected void onEnable() {
        SusLiveBlockHook.register(this.liveTracker);
        this.liveTracker.bindConnection(null);
        this.liveTracker.bindWorld(null);
        this.stateWorld = null;
        this.liveTracker.clear();
        this.liveOnlyKeys.clear();
        this.growthBaseline.clear();
        this.flaggedChunks.clear();
        this.renderOrder.clear();
        this.hashChunk.clearScannedChunks();
        this.tickCounter = 0;
    }

    @Override
    protected void onPacketReceive(AutoVanish event) {
        this.liveTracker.acceptFromConnection(event.packet, event.connection);
    }

    private static int packArgb(int susChunkValue, int susChunkValue2, int susChunkValue3, int susChunkValue4) {
        return (susChunkValue & 0xFF) << 24 | (susChunkValue2 & 0xFF) << 16 | (susChunkValue3 & 0xFF) << 8 | susChunkValue4 & 0xFF;
    }

    private boolean isAnyBlockNearby(BlockPos pos, List<Block> list) {
        int bottomY = SusChunkFinder.mc.world.getBottomY();
        int bottomWorldLimit = SusChunkFinder.mc.world.getBottomY() + SusChunkFinder.mc.world.getHeight();
        BlockPos.Mutable mutable = new BlockPos.Mutable();
        for (int i = -40; i <= 40; ++i) {
            int bottomWorldLimit2 = pos.getY() + i;
            if (bottomWorldLimit2 < bottomY || bottomWorldLimit2 >= bottomWorldLimit) continue;
            for (int j = -2; j <= 2; ++j) {
                for (int k = -2; k <= 2; ++k) {
                    mutable.set(pos.getX() + j, bottomWorldLimit2, pos.getZ() + k);
                    Block block = SusChunkFinder.mc.world.getBlockState((BlockPos)mutable).getBlock();
                    for (Block block2 : list) {
                        if (block != block2) continue;
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public SusChunkFinder() {
        super("Sus Chunk Finder", IconsPngType.DONUTSMP);
        this.sensitivity = new IntegerSetting("Sensitivity", "How eagerly a chunk is flagged. Higher = flags on weaker evidence (more hits, more false positives). Lower = only strong, obvious bases.", 3, 1, 10);
        this.smartAdjustment = new BooleanSetting("Smart Adjustment", "Auto-raise the bar in biomes where these plants grow naturally (jungle/ocean/lush caves) so wild vegetation doesn't light up the map.", true);
        this.overlayAlpha = new IntegerSetting("Alpha", "Opacity of the red chunk overlay (0-255).", 80, 0, 255);
        this.kelp = new BooleanSetting("Kelp", "Matured kelp columns (grown to the surface).", true);
        this.caveVines = new BooleanSetting("Cave Vines", "Cave vines that have grown glow berries.", true);
        this.vines = new BooleanSetting("Vines", "Overgrown vine sheets.", true);
        this.amethyst = new BooleanSetting("Amethyst", "Amethyst that has grown to clusters (buds mature only while loaded).", true);
        this.bamboo = new BooleanSetting("Bamboo", "Tall, fully-leaved bamboo.", true);
        this.cocoa = new BooleanSetting("Cocoa", "Ripe (age 2) cocoa pods.", true);
        this.beeNest = new BooleanSetting("Bee Nest", "Bee nests/hives filled with honey (level 5).", true);
        this.rotatedDeepslate = new BooleanSetting("Rotated Deepslate", "Deepslate on the X/Z axis \u2014 natural deepslate is always vertical, so this is player-placed.", true);
        this.seed = new StringBase("Seed", "World seed for exact feature-placement prediction. Blank = seedless detection only. Needs vanilla overworld generation.", "");
        this.seedFeatureEngine = new SeedFeatureEngine();
        this.trackedFeatures = new ArrayList<Tracked>();
        this.flaggedChunks = new Long2ObjectOpenHashMap();
        this.hashChunk = new ChunkScanScheduler();
        this.addSettings(this.simulationDistance, this.sensitivity, this.smartAdjustment, this.overlayAlpha, this.kelp, this.caveVines, this.vines, this.amethyst, this.bamboo, this.cocoa, this.beeNest, this.rotatedDeepslate, this.seed);
        this.trackedFeatures.add(new Tracked(this.kelp, List.of(SusChunkFinder.getPlacedFeatureKey("kelp_cold"), SusChunkFinder.getPlacedFeatureKey("kelp_warm")), List.of(Blocks.KELP, Blocks.KELP_PLANT)));
        this.trackedFeatures.add(new Tracked(this.caveVines, List.of(SusChunkFinder.getPlacedFeatureKey("cave_vines")), List.of(Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT)));
        this.trackedFeatures.add(new Tracked(this.vines, List.of(SusChunkFinder.getPlacedFeatureKey("vines")), List.of(Blocks.VINE)));
        this.trackedFeatures.add(new Tracked(this.bamboo, List.of(SusChunkFinder.getPlacedFeatureKey("bamboo"), SusChunkFinder.getPlacedFeatureKey("bamboo_light"), SusChunkFinder.getPlacedFeatureKey("bamboo_vegetation")), List.of(Blocks.BAMBOO, Blocks.BAMBOO_SAPLING)));
        this.trackedFeatures.add(new Tracked(this.amethyst, List.of(SusChunkFinder.getPlacedFeatureKey("amethyst_geode")), List.of(Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_BLOCK, Blocks.AMETHYST_CLUSTER, Blocks.SMALL_AMETHYST_BUD, Blocks.MEDIUM_AMETHYST_BUD, Blocks.LARGE_AMETHYST_BUD, Blocks.CALCITE)));
    }

    @Override
    protected void onRender3D(QueueCommand queueCommand) {
        if (SusChunkFinder.mc.world != null && SusChunkFinder.mc.player != null && !this.flaggedChunks.isEmpty()) {
            Matrix4f matrix = VertexBuilderUtils.getMatrix();
            double x = SusChunkFinder.mc.player.getX();
            double z = SusChunkFinder.mc.player.getZ();
            float susChunkValue = (float)Math.max(0, Math.min(255, this.overlayAlpha.getValue())) / 255.0f;
            float min2 = Math.min(1.0f, susChunkValue + 0.35f);
            int packArgb2 = SusChunkFinder.packArgb(255, 255, 40, 40);
            int packArgb4 = SusChunkFinder.packArgb(Math.min(255, this.overlayAlpha.getValue() + 90), 255, 90, 90);
            int susChunkLimit = 160;
            for (RenderFlag renderFlag : this.renderOrder) {
                double susChunkFactor2;
                double susChunkFactor;
                long longKey = renderFlag.packedChunkPos;
                Flag flag = renderFlag.flag;
                double susChunkValue5 = ChunkPos.getPackedX((long)longKey) << 4;
                double vertexBuilderValue = ChunkPos.getPackedZ((long)longKey) << 4;
                double susChunkTotal = flag.maxY + 2;
                double susChunkCounter = flag.minY - 1;
                if (susChunkTotal - susChunkCounter < 3.0) {
                    susChunkCounter -= 1.0;
                    susChunkTotal += 2.0;
                }
                if (VertexBuilderUtils.canVector(susChunkValue5 + 8.0, (susChunkCounter + susChunkTotal) * 0.5, vertexBuilderValue + 8.0, 12.0f + (float)(susChunkTotal - susChunkCounter) * 0.5f)) continue;
                float amountX = VertexBuilderUtils.getAmountX(susChunkValue5);
                float amountForDouble = VertexBuilderUtils.getAmountForDouble(vertexBuilderValue);
                float vertexColorValue = amountX + 16.0f;
                float f6 = amountForDouble + 16.0f;
                float f2 = VertexBuilderUtils.getAmount(susChunkCounter);
                float f5 = VertexBuilderUtils.getAmount(susChunkTotal);
                VertexBuilderUtils.handle(matrix, amountX, f2, amountForDouble, vertexColorValue, f5, f6, 1.0f, 0.15f, 0.15f, susChunkValue);
                VertexBuilderUtils.handle(matrix, amountX, f2, amountForDouble, vertexColorValue, f5, f6, packArgb2, 2.0f);
                if (susChunkLimit <= 0 || !SusLiveHighlightPolicy.withinHorizontalRadius(susChunkFactor = susChunkValue5 + 8.0 - x, susChunkFactor2 = vertexBuilderValue + 8.0 - z)) continue;
                List<int[]> list = flag.blockPositions;
                int i = list.size();
                for (int index = 0; index < i && susChunkLimit > 0; --susChunkLimit, ++index) {
                    int[] susChunkValues = list.get(index);
                    float amountX13 = VertexBuilderUtils.getAmountX(susChunkValues[0]);
                    float susChunkValue14 = VertexBuilderUtils.getAmount(susChunkValues[1]);
                    float amountForDouble15 = VertexBuilderUtils.getAmountForDouble(susChunkValues[2]);
                    VertexBuilderUtils.handle(matrix, amountX13, susChunkValue14, amountForDouble15, amountX13 + 1.0f, susChunkValue14 + 1.0f, amountForDouble15 + 1.0f, 1.0f, 0.35f, 0.35f, min2);
                    VertexBuilderUtils.handle(matrix, amountX13, susChunkValue14, amountForDouble15, amountX13 + 1.0f, susChunkValue14 + 1.0f, amountForDouble15 + 1.0f, packArgb4, 1.25f);
                }
            }
            VertexBuilderUtils.updateDrawImmediate();
        }
    }

    private static final class RenderFlag {
        final long packedChunkPos;
        final Flag flag;

        RenderFlag(long packedChunkPos, Flag flag) {
            this.packedChunkPos = packedChunkPos;
            this.flag = flag;
        }
    }

    private static final class Flag {
        int maxY;
        int score;
        int distinctSignalCount;
        int minY;
        List<int[]> blockPositions = new ArrayList<int[]>();

        private Flag() {
        }
    }

    private record Tracked(BooleanSetting toggle, List<RegistryKey<PlacedFeature>> keys, List<Block> blocks) {
    }
}

