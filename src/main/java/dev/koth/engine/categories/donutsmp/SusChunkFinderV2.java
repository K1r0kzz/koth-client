package dev.koth.engine.categories.donutsmp;

import dev.koth.engine.categories.settings.Notifications;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.render.MatrixEspUtils;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.render.VertexBuilderUtils;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.ChunkScanScheduler;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.SusGrowthBaseline;
import dev.koth.engine.utils.SusGrowthHints;
import dev.koth.engine.utils.SusLiveBlockHook;
import dev.koth.engine.utils.SusLiveDetectionMark;
import dev.koth.engine.utils.SusLiveDetectionThresholds;
import dev.koth.engine.utils.SusLiveScanCycle;
import dev.koth.engine.utils.SusLiveTracker;
import dev.koth.engine.utils.SusMobActivityFilter;
import dev.koth.engine.utils.SusOwnCheck;
import dev.koth.engine.utils.SusSyntheticZoneAnalyzer;
import dev.koth.engine.utils.SusSyntheticZonePolicy;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;

public class SusChunkFinderV2 extends Module {
   private final SusLiveTracker liveTracker = new SusLiveTracker();
   private final Map<Long, SusChunkFinderV2.ChunkScore> liveScores = new HashMap<>();
   private final Map<Long, String> liveReasons = new HashMap<>();
   private final SusGrowthBaseline growthBaseline = new SusGrowthBaseline(0, 2, 2, 2, 2, 2, 2);
   private final BooleanSetting vines;
   private boolean zonesDirty;
   private static final int UNIT_STEP = 1;
   private final BooleanSetting bamboo;
   private final IntegerSetting renderY;
   private List<SusChunkFinderV2.Zone> zones;
   private final LongOpenHashSet announcedChunks;
   private final ArrayDeque<Long> recentNoticeTimes = new ArrayDeque<>();
   private final ChunkScanScheduler hashChunk;
   private final BooleanSetting dripstone;
   private final BooleanSetting kelp;
   private final IntegerSetting sensitivity = new IntegerSetting(
      "Sensitivity", "How much evidence a chunk needs. Lower = flags more chunks, higher = only the obvious ones.", 3, 1, 10
   );
   private final IntegerSetting opacity;
   private List<SusChunkFinderV2.Flag> flaggedChunks;
   private final BooleanSetting berries;
   private int tickCounter;
   private final BooleanSetting amethyst = new BooleanSetting("Amethyst", "Amethyst clusters and buds — the strongest signal.", true);
   private final EnumSetting notificationMode;
   private int settingsHash;
   private Object stateWorld;

   private static boolean isTallKelp(ChunkSection[] chunkSections, int kelpPlantValue, BlockState state, int m, int susChunkTotal, int k) {
      Block airBlock = getBlockAt(chunkSections, kelpPlantValue, m, susChunkTotal + 1, k);
      if (airBlock != Blocks.KELP && airBlock != Blocks.KELP_PLANT) {
         int kelpPlantLimit = measureRunLength(chunkSections, kelpPlantValue, m, susChunkTotal, k, -1, Blocks.KELP, Blocks.KELP_PLANT);
         boolean kelpPlantFlag = state.isOf(Blocks.KELP) && state.contains(Properties.AGE_25) && (Integer)state.get(Properties.AGE_25) == 25;
         return kelpPlantFlag && kelpPlantLimit >= 8 || kelpPlantLimit >= 14;
      } else {
         return false;
      }
   }

   static boolean isAmethystGrowth(Block block) {
      return isAmethystGrowthKinds(
         block == Blocks.BUDDING_AMETHYST,
         block == Blocks.AMETHYST_CLUSTER,
         block == Blocks.LARGE_AMETHYST_BUD,
         block == Blocks.MEDIUM_AMETHYST_BUD,
         block == Blocks.SMALL_AMETHYST_BUD
      );
   }

   static boolean isAmethystGrowthKinds(boolean budding, boolean cluster, boolean largeBud, boolean mediumBud, boolean smallBud) {
      return !budding && (cluster || largeBud || mediumBud || smallBud);
   }

   private void updateChunkScore(WorldChunk worldChunk, long hashPutValue) {
      try {
         ChunkPos chunkPos = worldChunk.getPos();
         SusSyntheticZonePolicy.ScanDecision decision = SusSyntheticZoneAnalyzer.scanDecision(mc.world, worldChunk);
         if (decision == SusSyntheticZonePolicy.ScanDecision.DEFERRED) {
            this.hashChunk.shortenRescanDelay(chunkPos.x, chunkPos.z, 2000L);
            return;
         }

         if (decision == SusSyntheticZonePolicy.ScanDecision.FILTERED) {
            this.liveTracker.recordScanHint(chunkPos.x, chunkPos.z, 0, 5);
            return;
         }

         this.scoreChunk(worldChunk, chunkPos);
      } catch (Throwable var6) {
         this.liveTracker.recordScanHint(worldChunk.getPos().x, worldChunk.getPos().z, 0, 5);
      }
   }

   private void resetState() {
      this.liveTracker.bindConnection(null);
      this.liveTracker.bindWorld(null);
      this.liveTracker.clear();
      this.liveScores.clear();
      this.liveReasons.clear();
      this.growthBaseline.clear();
      this.hashChunk.clearScannedChunks();
      this.announcedChunks.clear();
      this.recentNoticeTimes.clear();
      this.flaggedChunks = List.of();
      this.zones = List.of();
      this.tickCounter = 0;
      this.zonesDirty = false;
      this.settingsHash = -1;
      this.stateWorld = null;
   }

   void updateWorldAndSettings(Object world, int value) {
      this.liveTracker.bindWorld(world);
      if (this.stateWorld != null && this.stateWorld != world) {
         this.resetState();
         this.liveTracker.bindWorld(world);
      }

      if (world != this.stateWorld || value != this.settingsHash) {
         if (this.stateWorld != null) {
            this.liveTracker.clear();
            this.liveScores.clear();
            this.liveReasons.clear();
            this.announcedChunks.clear();
            this.recentNoticeTimes.clear();
            this.growthBaseline.clear();
            this.hashChunk.clearScannedChunks();
            this.flaggedChunks = List.of();
            this.zones = List.of();
            this.zonesDirty = false;
         }

         this.settingsHash = value;
         this.stateWorld = world;
      }
   }

   public SusChunkFinderV2() {
      super("SusChunkFinderV2", IconsPngType.DONUTSMP);
      this.kelp = new BooleanSetting("Kelp", "Fully grown / unusually tall kelp columns.", true);
      this.bamboo = new BooleanSetting("Bamboo", "Fully grown, max-height bamboo.", true);
      this.berries = new BooleanSetting("Berries", "Sweet berry bushes at max growth stage.", true);
      this.vines = new BooleanSetting("Vines", "Vines grown far down from their support.", true);
      this.dripstone = new BooleanSetting("Dripstone", "Dripstone spikes longer than natural generation.", true);
      this.renderY = new IntegerSetting("Render Y", "Height the flat chunk highlights render at.", 100, -64, 320);
      this.opacity = new IntegerSetting("Opacity", "How solid the chunk highlights look (0-255).", 90, 0, 255);
      this.notificationMode = new EnumSetting("Notifications", "Announce each new zone once, with coords and distance.", "Toast", "Toast", "Chat", "Off");
      this.hashChunk = new ChunkScanScheduler();
      this.announcedChunks = new LongOpenHashSet();
      this.flaggedChunks = List.of();
      this.zones = List.of();
      this.settingsHash = -1;
      this.stateWorld = null;
      this.addSettings(
         new ConfigSetting[]{
            this.sensitivity,
            this.amethyst,
            this.kelp,
            this.bamboo,
            this.berries,
            this.vines,
            this.dripstone,
            this.renderY,
            this.opacity,
            this.notificationMode
         }
      );
   }

   private static int classifyBlock(
      Block block,
      boolean kelpPointedFlag,
      boolean enabled,
      boolean kelpPointedFlag3,
      boolean kelpPointedFlag4,
      boolean kelpPointedFlag5,
      boolean kelpPointedFlag6
   ) {
      if (kelpPointedFlag && isAmethystGrowth(block)) {
         return 1;
      } else if (!enabled || block != Blocks.KELP && block != Blocks.KELP_PLANT) {
         if (kelpPointedFlag3 && block == Blocks.BAMBOO) {
            return 3;
         } else if (kelpPointedFlag4 && block == Blocks.SWEET_BERRY_BUSH) {
            return 4;
         } else if (kelpPointedFlag5 && block == Blocks.VINE) {
            return 5;
         } else {
            return kelpPointedFlag6 && block == Blocks.POINTED_DRIPSTONE ? 6 : 0;
         }
      } else {
         return 2;
      }
   }

   private static boolean isLongVine(ChunkSection[] chunkSections, int vineValue, int m, int susChunkTotal, int k) {
      return getBlockAt(chunkSections, vineValue, m, susChunkTotal + 1, k) == Blocks.VINE
         ? false
         : measureRunLength(chunkSections, vineValue, m, susChunkTotal, k, -1, Blocks.VINE, Blocks.VINE) >= 7;
   }

   private static boolean isLongDripstone(ChunkSection[] chunkSections, int pointedDripstoneValue, int m, int susChunkTotal, int k) {
      return getBlockAt(chunkSections, pointedDripstoneValue, m, susChunkTotal + 1, k) != Blocks.POINTED_DRIPSTONE
            && getBlockAt(chunkSections, pointedDripstoneValue, m, susChunkTotal - 1, k) == Blocks.POINTED_DRIPSTONE
         ? measureRunLength(chunkSections, pointedDripstoneValue, m, susChunkTotal, k, -1, Blocks.POINTED_DRIPSTONE, Blocks.POINTED_DRIPSTONE) >= 5
         : false;
   }

   private int computeSettingsHash() {
      int settings = this.sensitivity.getValue()
         | (this.amethyst.isEnabled() ? 256 : 0)
         | (this.kelp.isEnabled() ? 512 : 0)
         | (this.bamboo.isEnabled() ? 1024 : 0)
         | (this.berries.isEnabled() ? 2048 : 0)
         | (this.vines.isEnabled() ? 4096 : 0)
         | (this.dripstone.isEnabled() ? 8192 : 0);
      return SusOwnCheck.includeRevision(settings, SusOwnCheck.revision());
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (mc.world != null && mc.player != null) {
         List<SusChunkFinderV2.Flag> copyOf = this.flaggedChunks;
         if (!copyOf.isEmpty()) {
            Matrix4f matrix = VertexBuilderUtils.getMatrix();
            int susChunkValue = MatrixEspUtils.releaseRightValue & 16777215;
            double susChunkValue2 = this.renderY.getValue();
            float deltaY = VertexBuilderUtils.getAmount(susChunkValue2);
            int susChunkValue4 = clampToByte(this.opacity.getValue()) << 24 | susChunkValue;
            int susChunkValue5 = -939524096 | susChunkValue;
            int index = 0;

            for (int i = copyOf.size(); index < i; index++) {
               SusChunkFinderV2.Flag flag = copyOf.get(index);
               double susChunkValue6 = ChunkPos.getPackedX(flag.packedChunkPos) << 4;
               double vertexBuilderValue = ChunkPos.getPackedZ(flag.packedChunkPos) << 4;
               if (!VertexBuilderUtils.canVector(susChunkValue6 + 8.0, susChunkValue2, vertexBuilderValue + 8.0, 12.0F)) {
                  float amountX = VertexBuilderUtils.getAmountX(susChunkValue6);
                  float amountForDouble = VertexBuilderUtils.getAmountForDouble(vertexBuilderValue);
                  float susChunkValue10 = amountX + 16.0F;
                  float susChunkValue11 = amountForDouble + 16.0F;
                  VertexBuilderUtils.handle(
                     matrix,
                     amountX,
                     deltaY,
                     amountForDouble,
                     amountX,
                     deltaY,
                     susChunkValue11,
                     susChunkValue10,
                     deltaY,
                     susChunkValue11,
                     susChunkValue10,
                     deltaY,
                     amountForDouble,
                     susChunkValue4
                  );
                  VertexBuilderUtils.handleForMatrix4fFloat(
                     matrix, amountX, deltaY, amountForDouble, susChunkValue10, deltaY, amountForDouble, susChunkValue5, 2.0F
                  );
                  VertexBuilderUtils.handleForMatrix4fFloat(
                     matrix, susChunkValue10, deltaY, amountForDouble, susChunkValue10, deltaY, susChunkValue11, susChunkValue5, 2.0F
                  );
                  VertexBuilderUtils.handleForMatrix4fFloat(
                     matrix, susChunkValue10, deltaY, susChunkValue11, amountX, deltaY, susChunkValue11, susChunkValue5, 2.0F
                  );
                  VertexBuilderUtils.handleForMatrix4fFloat(matrix, amountX, deltaY, susChunkValue11, amountX, deltaY, amountForDouble, susChunkValue5, 2.0F);
               }
            }

            int playerValue = -234881024 | susChunkValue;
            List<SusChunkFinderV2.Zone> list = this.zones;
            int index2 = 0;

            for (int j = list.size(); index2 < j; index2++) {
               SusChunkFinderV2.Zone zone = list.get(index2);
               if (!VertexBuilderUtils.canVector(zone.centerX, susChunkValue2 + 3.0, zone.centerZ, 4.0F)) {
                  float amountX13 = VertexBuilderUtils.getAmountX(zone.centerX);
                  float amountForDouble14 = VertexBuilderUtils.getAmountForDouble(zone.centerZ);
                  VertexBuilderUtils.handleForMatrix4fFloat(
                     matrix, amountX13, deltaY, amountForDouble14, amountX13, deltaY + 6.0F, amountForDouble14, playerValue, 3.0F
                  );
                  VertexBuilderUtils.handleForMatrix4fFloat(
                     matrix, amountX13 - 1.5F, deltaY + 0.05F, amountForDouble14, amountX13 + 1.5F, deltaY + 0.05F, amountForDouble14, playerValue, 2.0F
                  );
                  VertexBuilderUtils.handleForMatrix4fFloat(
                     matrix, amountX13, deltaY + 0.05F, amountForDouble14 - 1.5F, amountX13, deltaY + 0.05F, amountForDouble14 + 1.5F, playerValue, 2.0F
                  );
               }
            }

            VertexBuilderUtils.updateDrawImmediate();
         }
      }
   }

   @Override
   protected void onReset() {
      if (mc.world != null && mc.player != null) {
         try {
            this.updateWorldAndSettings(mc.world, this.computeSettingsHash());
            long now = System.currentTimeMillis();
            this.liveTracker.bindConnection(mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getConnection());
            this.liveTracker
               .publishIngressSnapshot(
                  mc.world,
                  mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getConnection(),
                  mc.player.getX(),
                  mc.player.getY(),
                  mc.player.getZ(),
                  mc.world.getSimulationDistance()
               );
            this.liveTracker.scanMobs(mc.world, mc.player, mc.world.getSimulationDistance(), now);
            ChunkPos chunkPos = mc.player.getChunkPos();
            int iIiValue = Math.min((Integer)mc.options.getViewDistance().getValue() + 1, 16);
            boolean[] growth = new boolean[]{
               this.kelp.isEnabled(),
               false,
               this.vines.isEnabled(),
               this.amethyst.isEnabled(),
               this.bamboo.isEnabled(),
               false,
               false,
               this.berries.isEnabled(),
               this.dripstone.isEnabled()
            };
            List<SusLiveTracker.Find> liveFinds = SusLiveScanCycle.tickBeforeScan(
               () -> this.liveTracker
                  .tick(
                     mc.player.getX(),
                     mc.player.getY(),
                     mc.player.getZ(),
                     mc.world.getSimulationDistance(),
                     SusLiveDetectionThresholds.v2Live(this.sensitivity.getValue()),
                     true,
                     growth,
                     now,
                     id -> {
                        Entity entity = mc.world.getEntityById(id);
                        return entity != null && !(entity instanceof PlayerEntity);
                     },
                     mc.world.getBottomSectionCoord(),
                     (cx, cz) -> mc.world.getChunkManager().getWorldChunk(cx, cz) != null,
                     (x, y, z, radius) -> SusMobActivityFilter.mobOnly(mc.world, mc.player, x, y, z, radius),
                     (cx, cz) -> mc.world.getChunkManager().getWorldChunk(cx, cz)
                  ),
               () -> this.hashChunk
                  .scanChunks(mc.world, chunkPos.x, chunkPos.z, iIiValue, 12000L, ChunkScanScheduler.getFpsScaledBudgetNanos(400), this::updateChunkScore)
            );
            this.tickCounter++;
            Set<Long> freshNoticeKeys = new HashSet<>();

            for (SusLiveTracker.Find find : this.liveTracker.takeFreshFindings()) {
               freshNoticeKeys.add(SusLiveDetectionMark.from(find).packedChunkPos());
            }

            boolean refreshLiveFinds = shouldRefreshLiveFinds(!liveFinds.isEmpty(), this.tickCounter);
            if (refreshLiveFinds) {
               this.replaceLiveScores(liveFinds);
            }

            if (this.tickCounter % 40 == 0) {
               this.growthBaseline.prune(chunkPos.x, chunkPos.z, 64);
               int iIiValue2 = iIiValue + 2;
               this.hashChunk.removeFarChunks(chunkPos.x, chunkPos.z, iIiValue2 + 2);
            }

            if (this.zonesDirty && refreshLiveFinds) {
               this.zonesDirty = false;
               this.rebuildZones();
            }

            if (!freshNoticeKeys.isEmpty()) {
               this.announceFreshFindings(liveFinds, freshNoticeKeys, now);
            }
         } catch (Exception var10) {
         }
      }
   }

   void replaceLiveScores(List<SusLiveTracker.Find> liveFinds) {
      boolean hadLive = !this.liveScores.isEmpty();
      this.liveScores.clear();
      this.liveReasons.clear();

      for (SusLiveTracker.Find find : liveFinds) {
         SusLiveDetectionMark mark = SusLiveDetectionMark.from(find);
         double weight = mark.score();
         this.liveScores
            .put(
               mark.packedChunkPos(),
               new SusChunkFinderV2.ChunkScore(mark.packedChunkPos(), mark.score(), weight, mark.centerX() * weight, mark.centerZ() * weight)
            );
         if (find.reason() != null && !find.reason().isBlank()) {
            this.liveReasons.put(mark.packedChunkPos(), find.reason());
         }
      }

      if (hadLive || !this.liveScores.isEmpty()) {
         this.zonesDirty = true;
      }
   }

   private void scoreChunk(WorldChunk worldChunk, ChunkPos chunkPos) {
      ChunkSection[] sectionArray = worldChunk.getSectionArray();
      int bottomY = worldChunk.getBottomY();
      boolean booleanValue = this.amethyst.isEnabled();
      boolean enabled = this.kelp.isEnabled();
      boolean enabled3 = this.bamboo.isEnabled();
      boolean enabled4 = this.berries.isEnabled();
      boolean enabled5 = this.vines.isEnabled();
      boolean enabled6 = this.dripstone.isEnabled();
      if (!booleanValue && !enabled && !enabled3 && !enabled4 && !enabled5 && !enabled6) {
         this.liveTracker.recordScanHint(chunkPos.x, chunkPos.z, 0, 5);
      } else {
         int ageCounter = 0;
         int ageCounter2 = 0;
         int ageCounter3 = 0;
         int ageCounter4 = 0;
         int ageCounter5 = 0;
         int ageCounter6 = 0;
         Block block = null;
         int ageValue = 0;

         for (int i = 0; i < sectionArray.length; i++) {
            ChunkSection chunkSection = sectionArray[i];
            if (chunkSection != null
               && !chunkSection.isEmpty()
               && chunkSection.hasAny(doVines -> classifyBlock(doVines.getBlock(), booleanValue, enabled, enabled3, enabled4, enabled5, enabled6) != 0)) {
               int ageValue2 = bottomY + (i << 4);

               for (int j = 0; j < 16; j++) {
                  for (int k = 0; k < 16; k++) {
                     for (int m = 0; m < 16; m++) {
                        BlockState blockState = chunkSection.getBlockState(m, j, k);
                        Block block2 = blockState.getBlock();
                        if (block2 != block) {
                           block = block2;
                           ageValue = classifyBlock(block2, booleanValue, enabled, enabled3, enabled4, enabled5, enabled6);
                        }

                        int susChunkTotal = ageValue2 + j;
                        int blockX = (chunkPos.x << 4) + m;
                        int blockZ = (chunkPos.z << 4) + k;
                        if (ageValue != 0 && !SusOwnCheck.isMarked(mc.world, blockX, susChunkTotal, blockZ)) {
                           switch (ageValue) {
                              case 1:
                                 if (ageCounter < 16) {
                                    ageCounter++;
                                 }
                                 break;
                              case 2:
                                 if (ageCounter2 < 6 && isTallKelp(sectionArray, bottomY, blockState, m, susChunkTotal, k)) {
                                    ageCounter2++;
                                 }
                                 break;
                              case 3:
                                 if (ageCounter3 < 6 && isTallBamboo(sectionArray, bottomY, m, susChunkTotal, k)) {
                                    ageCounter3++;
                                 }
                                 break;
                              case 4:
                                 if (ageCounter4 < 6 && blockState.contains(Properties.AGE_3) && (Integer)blockState.get(Properties.AGE_3) == 3) {
                                    ageCounter4++;
                                 }
                                 break;
                              case 5:
                                 if (ageCounter5 < 6 && isLongVine(sectionArray, bottomY, m, susChunkTotal, k)) {
                                    ageCounter5++;
                                 }
                                 break;
                              case 6:
                                 if (ageCounter6 < 6 && isLongDripstone(sectionArray, bottomY, m, susChunkTotal, k)) {
                                    ageCounter6++;
                                 }
                           }
                        }
                     }
                  }
               }
            }
         }

         int[] growth = this.growthBaseline
            .observe(
               chunkPos.x,
               chunkPos.z,
               System.identityHashCode(worldChunk),
               new int[]{0, ageCounter, ageCounter2, ageCounter3, ageCounter4, ageCounter5, ageCounter6}
            );
         int ageValue4 = SusGrowthHints.v2RawScore(growth);
         String hintLabel = SusGrowthHints.v2Label(growth);
         this.liveTracker.recordScanHint(chunkPos.x, chunkPos.z, ageValue4, 5, hintLabel);
      }
   }

   private static int clampToByte(int susChunkBound) {
      return Math.max(0, Math.min(255, susChunkBound));
   }

   private List<SusChunkFinderV2.Zone> clusterIntoZones(List<SusChunkFinderV2.Flag> list, Map<Long, SusChunkFinderV2.ChunkScore> map) {
      byte packedLimit = 3;
      HashMap hashMap = new HashMap();

      for (SusChunkFinderV2.Flag flag : list) {
         hashMap.put(flag.packedChunkPos, flag);
      }

      ArrayList arrayList = new ArrayList();
      HashSet hashSet = new HashSet();

      for (SusChunkFinderV2.Flag flag2 : list) {
         if (hashSet.add(flag2.packedChunkPos)) {
            ArrayList arrayList2 = new ArrayList();
            ArrayDeque arrayDeque = new ArrayDeque();
            arrayDeque.add(flag2);

            while (!arrayDeque.isEmpty()) {
               SusChunkFinderV2.Flag susChunkFinderV2Flag = (SusChunkFinderV2.Flag)arrayDeque.poll();
               arrayList2.add(susChunkFinderV2Flag);
               int packedX = ChunkPos.getPackedX(susChunkFinderV2Flag.packedChunkPos);
               int packedZ = ChunkPos.getPackedZ(susChunkFinderV2Flag.packedChunkPos);

               for (int i = -packedLimit; i <= packedLimit; i++) {
                  for (int j = -packedLimit; j <= packedLimit; j++) {
                     if (i != 0 || j != 0) {
                        SusChunkFinderV2.Flag blockPos = (SusChunkFinderV2.Flag)hashMap.get(ChunkPos.toLong(packedX + i, packedZ + j));
                        if (blockPos != null && hashSet.add(blockPos.packedChunkPos)) {
                           arrayDeque.add(blockPos);
                        }
                     }
                  }
               }
            }

            arrayList.add(this.buildZone(arrayList2, map));
         }
      }

      arrayList.sort(Comparator.<SusChunkFinderV2.Zone>comparingDouble(zone -> zone.zoneScore).reversed());
      return arrayList;
   }

   private void rebuildZones() {
      ArrayList arrayList = new ArrayList();
      HashMap hashMap = new HashMap();

      for (Entry<Long, SusChunkFinderV2.ChunkScore> entry : this.liveScores.entrySet()) {
         SusChunkFinderV2.ChunkScore existing = (SusChunkFinderV2.ChunkScore)hashMap.get(entry.getKey());
         if (existing == null || !(existing.score >= entry.getValue().score)) {
            if (existing != null) {
               arrayList.removeIf(item -> ((SusChunkFinderV2.Flag)item).packedChunkPos == entry.getKey());
            }

            arrayList.add(new SusChunkFinderV2.Flag(entry.getKey(), entry.getValue().score));
            hashMap.put(entry.getKey(), entry.getValue());
         }
      }

      this.flaggedChunks = List.copyOf(arrayList);
      this.zones = this.clusterIntoZones(arrayList, hashMap);
   }

   private static boolean isTallBamboo(ChunkSection[] chunkSections, int bambooValue, int m, int susChunkTotal, int k) {
      return getBlockAt(chunkSections, bambooValue, m, susChunkTotal - 1, k) == Blocks.BAMBOO
         ? false
         : measureRunLength(chunkSections, bambooValue, m, susChunkTotal, k, 1, Blocks.BAMBOO, Blocks.BAMBOO) >= 12;
   }

   private SusChunkFinderV2.Zone buildZone(List<SusChunkFinderV2.Flag> list, Map<Long, SusChunkFinderV2.ChunkScore> map) {
      HashSet hashSet = new HashSet();
      double packedTotal = 0.0;
      double packedTotal2 = 0.0;
      double packedTotal3 = 0.0;
      double packedTotal4 = 0.0;
      double packedTotal5 = 0.0;
      double packedTotal6 = 0.0;

      for (SusChunkFinderV2.Flag flag : list) {
         hashSet.add(flag.packedChunkPos);
         packedTotal += flag.weight;
         SusChunkFinderV2.ChunkScore bykey = map.get(flag.packedChunkPos);
         if (bykey != null && bykey.totalWeight > 0.0) {
            packedTotal2 += bykey.totalWeight;
            packedTotal3 += bykey.weightedX;
            packedTotal4 += bykey.weightedZ;
         }

         packedTotal5 += (ChunkPos.getPackedX(flag.packedChunkPos) * 16 + 8) * flag.weight;
         packedTotal6 += (ChunkPos.getPackedZ(flag.packedChunkPos) * 16 + 8) * flag.weight;
      }

      double packedValue = zoneCenter(packedTotal2, packedTotal3, packedTotal, packedTotal5);
      double packedValue2 = zoneCenter(packedTotal2, packedTotal4, packedTotal, packedTotal6);
      return new SusChunkFinderV2.Zone(Set.copyOf(hashSet), packedValue, packedValue2, packedTotal);
   }

   static double zoneCenter(double totalWeight, double weightedPosition, double fallbackWeight, double fallbackPosition) {
      return totalWeight > 0.0 ? weightedPosition / totalWeight : fallbackPosition / fallbackWeight;
   }

   static boolean shouldUseToast(String mode, boolean toastNotificationsEnabled) {
      return "Toast".equals(mode) && toastNotificationsEnabled;
   }

   static boolean shouldUseChat(String mode, boolean toastNotificationsEnabled) {
      return "Chat".equals(mode) || "Toast".equals(mode) && !toastNotificationsEnabled;
   }

   static boolean shouldRefreshLiveFinds(boolean hasFindings, int tick) {
      return hasFindings || tick % 10 == 0;
   }

   private void announceFreshFindings(List<SusLiveTracker.Find> liveFinds, Set<Long> freshNoticeKeys, long now) {
      if (mc.player != null) {
         ArrayList<SusV2ZoneNoticePolicy.Candidate> candidates = new ArrayList<>();

         for (SusLiveTracker.Find find : liveFinds) {
            SusLiveDetectionMark mark = SusLiveDetectionMark.from(find);
            if (freshNoticeKeys.contains(mark.packedChunkPos())) {
               candidates.add(
                  new SusV2ZoneNoticePolicy.Candidate(
                     mark.packedChunkPos(), mark.centerX(), mark.centerZ(), find.score(), find.reason() == null ? "" : find.reason()
                  )
               );
            }
         }

         ArrayList<Set<Long>> currentZones = new ArrayList<>(this.zones.size());

         for (SusChunkFinderV2.Zone zone : this.zones) {
            currentZones.add(zone.chunkKeys);
         }

         List<SusV2ZoneNoticePolicy.Notice> notices = SusV2ZoneNoticePolicy.select(candidates, currentZones, this.announcedChunks);
         notices = SusV2ZoneNoticePolicy.limitPerMinute(notices, this.recentNoticeTimes, now);
         String mode = this.notificationMode.getCurrentOption();
         if (!mode.equals("Off")) {
            boolean toastEnabled = Notifications.isInstanceBase();

            for (SusV2ZoneNoticePolicy.Notice notice : notices) {
               SusV2ZoneNoticePolicy.Candidate candidate = notice.candidate();
               int x = (int)Math.round(candidate.centerX());
               int z = (int)Math.round(candidate.centerZ());
               int distance = (int)Math.hypot(x - mc.player.getX(), z - mc.player.getZ());
               String message = "Sus zone · " + candidate.reason() + " · " + distance + "m · " + x + ", " + z;
               if (shouldUseToast(mode, toastEnabled)) {
                  DisabledEnabled.getInstance().handleDisabledEnabled("Sus Chunk", message, true);
               } else if (shouldUseChat(mode, toastEnabled)) {
                  mc.player.sendMessage(Text.literal("§d[Koth] §f" + message), false);
               }
            }
         }
      }
   }

   @Override
   protected void onEnable() {
      this.resetState();
      SusLiveBlockHook.register(this.liveTracker);
   }

   @Override
   protected void onPacketReceive(AutoVanish event) {
      this.liveTracker.acceptFromConnection(event.packet, event.connection);
   }

   private static int measureRunLength(
      ChunkSection[] chunkSections, int susChunkValue, int m, int susChunkTotal, int k, int susChunkValue4, Block block, Block block2
   ) {
      int susChunkCounter;
      for (susChunkCounter = 1; susChunkCounter < 40; susChunkCounter++) {
         susChunkTotal += susChunkValue4;
         Block airBlock = getBlockAt(chunkSections, susChunkValue, m, susChunkTotal, k);
         if (airBlock != block && airBlock != block2) {
            break;
         }
      }

      return susChunkCounter;
   }

   private static Block getBlockAt(ChunkSection[] chunkSections, int airBlockValue, int m, int susChunkTotal, int k) {
      int index = susChunkTotal - airBlockValue >> 4;
      if (index >= 0 && index < chunkSections.length) {
         ChunkSection chunkSection = chunkSections[index];
         return chunkSection != null && !chunkSection.isEmpty() ? chunkSection.getBlockState(m, susChunkTotal & 15, k).getBlock() : Blocks.AIR;
      } else {
         return Blocks.VOID_AIR;
      }
   }

   @Override
   protected void onDisable() {
      SusLiveBlockHook.unregister(this.liveTracker);
      this.resetState();
   }

   private static final class ChunkScore {
      final double score;
      final double weightedZ;
      final double weightedX;
      final double totalWeight;
      final long packedChunkPos;

      ChunkScore(long longValue, double amount, double amount2, double amount3, double amount4) {
         this.packedChunkPos = longValue;
         this.score = amount;
         this.totalWeight = amount2;
         this.weightedX = amount3;
         this.weightedZ = amount4;
      }
   }

   private static final class Flag {
      final double weight;
      final long packedChunkPos;

      Flag(long time, double amount) {
         this.packedChunkPos = time;
         this.weight = amount;
      }
   }

   private static final class Zone {
      final double zoneScore;
      final double centerZ;
      final Set<Long> chunkKeys;
      final double centerX;

      Zone(Set<Long> copyOf, double amount, double amount2, double amount3) {
         this.chunkKeys = copyOf;
         this.centerX = amount;
         this.centerZ = amount2;
         this.zoneScore = amount3;
      }
   }
}
