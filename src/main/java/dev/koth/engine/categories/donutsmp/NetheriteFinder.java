/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.categories.donutsmp;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.render.VectorDotUtils;
import dev.koth.engine.render.VertexBuilderUtils;
import dev.koth.engine.utils.IconsPngType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;

public class NetheriteFinder
extends Module {
    static final String VIEW_MODE_BOX = "Box";
    private final BooleanSetting exposedOnly;
    static final String VIEW_MODE_BLOCK = "Block";
    private final IntegerSetting sectionLimit;
    private ExecutorService threadExecutor;
    private final BooleanSetting announceFinds;
    private final AtomicBoolean scanRunning;
    private volatile int worldIdentityHash;
    private int scanTickCounter;
    private final Set<Long> announcedDebrisKeys;
    private final EnumSetting viewMode = new EnumSetting("View", "Block draws the real debris block through walls, Box draws an outline, or both.", "Block + Box", "Block + Box", "Block", "Box");
    static final String VIEW_MODE_BLOCK_AND_BOX = "Block + Box";
    private volatile List<DebrisBox> debrisBoxes;
    private final BooleanSetting tracers;
    private volatile List<BlockPos> debrisBlocks;

    private void announceNewDebris() {
        List<DebrisBox> debrisAncientItems = this.debrisBoxes;
        if (!debrisAncientItems.isEmpty()) {
            int debrisAncientCounter = 0;
            for (DebrisBox debrisBox : debrisAncientItems) {
                long long2 = BlockPos.asLong((int)((int)debrisBox.minX()), (int)((int)debrisBox.minY()), (int)((int)debrisBox.minZ()));
                if (!this.announcedDebrisKeys.add(long2) || debrisAncientCounter >= 3 || NetheriteFinder.mc.player == null) continue;
                String debrisAncientText = debrisBox.exact() ? (int)debrisBox.minX() + " " + (int)debrisBox.minY() + " " + (int)debrisBox.minZ() : "~" + (int)((debrisBox.minX() + debrisBox.maxX()) / 2.0) + " " + (int)((debrisBox.minY() + debrisBox.maxY()) / 2.0) + " " + (int)((debrisBox.minZ() + debrisBox.maxZ()) / 2.0);
                NetheriteFinder.mc.player.sendMessage((Text)Text.literal((String)("\u00a7aAncient Debris found! \u00a7f" + debrisAncientText)), false);
                ++debrisAncientCounter;
            }
            if (this.announcedDebrisKeys.size() > 8192) {
                this.announcedDebrisKeys.clear();
            }
        }
    }

    @Override
    protected void onRender3D(QueueCommand queueCommand) {
        if (NetheriteFinder.mc.world != null && NetheriteFinder.mc.player != null) {
            String formatText = this.viewMode.getCurrentOption();
            boolean block = NetheriteFinder.shouldDrawBoxes(formatText);
            Vec3d cameraPos = NetheriteFinder.mc.gameRenderer.getCamera().getCameraPos();
            double x = NetheriteFinder.mc.player.getX();
            double y = NetheriteFinder.mc.player.getY();
            double z = NetheriteFinder.mc.player.getZ();
            MatrixStack matrices = queueCommand.matrices;
            matrices.push();
            matrices.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            int netheriteFinderValue = NetheriteFinder.packColor(255, 60, 255, 90);
            int packColor2 = NetheriteFinder.packColor(235, 80, 220, 255);
            int packColor3 = NetheriteFinder.packColor(150, 60, 150, 200);
            int packColor4 = NetheriteFinder.packColor(200, 255, 60, 220);
            boolean booleanValue = this.tracers.isEnabled();
            for (DebrisBox debrisBox : this.debrisBoxes) {
                double netheriteFinderValue7;
                double deltaVar3;
                double vertexBuilderValue;
                double deltaVar2;
                boolean netheriteFinderFlag;
                double vectorDotValue = (debrisBox.minX() + debrisBox.maxX()) / 2.0;
                double deltaVar = vectorDotValue - x;
                boolean bl = netheriteFinderFlag = deltaVar * deltaVar + (deltaVar2 = (vertexBuilderValue = (debrisBox.minY() + debrisBox.maxY()) / 2.0) - y) * deltaVar2 + (deltaVar3 = (netheriteFinderValue7 = (debrisBox.minZ() + debrisBox.maxZ()) / 2.0) - z) * deltaVar3 <= 4096.0;
                if (!debrisBox.exact() || block) {
                    float netheriteFinderValue10;
                    float blockOverlayValue;
                    int netheriteFinderValue2;
                    if (debrisBox.exact()) {
                        netheriteFinderValue2 = netheriteFinderValue;
                        blockOverlayValue = 3.0f;
                        netheriteFinderValue10 = 0.01f;
                    } else {
                        netheriteFinderValue2 = netheriteFinderFlag ? packColor2 : packColor3;
                        blockOverlayValue = netheriteFinderFlag ? 2.0f : 1.2f;
                        netheriteFinderValue10 = -0.4f;
                    }
                    VertexBuilderUtils.handle(positionMatrix, (float)debrisBox.minX() - netheriteFinderValue10, (float)debrisBox.minY() - netheriteFinderValue10, (float)debrisBox.minZ() - netheriteFinderValue10, (float)debrisBox.maxX() + netheriteFinderValue10, (float)debrisBox.maxY() + netheriteFinderValue10, (float)debrisBox.maxZ() + netheriteFinderValue10, netheriteFinderValue2, blockOverlayValue);
                }
                if (!booleanValue) continue;
                VectorDotUtils.handle(vectorDotValue, vertexBuilderValue, netheriteFinderValue7, packColor4, 1.2f);
            }
            for (Entity entity : NetheriteFinder.mc.world.getEntities()) {
                ItemEntity itemEntity;
                if (!(entity instanceof ItemEntity) || !(itemEntity = (ItemEntity)entity).getStack().isOf(Items.ANCIENT_DEBRIS)) continue;
                Box boundingBox = itemEntity.getBoundingBox();
                VertexBuilderUtils.handle(positionMatrix, (float)boundingBox.minX, (float)boundingBox.minY, (float)boundingBox.minZ, (float)boundingBox.maxX, (float)boundingBox.maxY, (float)boundingBox.maxZ, netheriteFinderValue, 3.0f);
                if (!booleanValue) continue;
                VectorDotUtils.handle(itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(), packColor4, 1.2f);
            }
            matrices.pop();
            VertexBuilderUtils.updateDrawImmediate();
        }
    }

    @Override
    protected void onDisable() {
        if (this.threadExecutor != null) {
            this.threadExecutor.shutdownNow();
        }
        this.threadExecutor = null;
        this.debrisBoxes = List.of();
        this.debrisBlocks = List.of();
        this.announcedDebrisKeys.clear();
    }

    private static List<DebrisBox> clusterIntoBoxes(List<BlockPos> list) {
        boolean[] booleans = new boolean[list.size()];
        ArrayList<DebrisBox> arrayList = new ArrayList<DebrisBox>();
        for (int i = 0; i < list.size(); ++i) {
            if (booleans[i]) continue;
            int netheriteFinderBound = Integer.MAX_VALUE;
            int maxValue = Integer.MAX_VALUE;
            int intersectsCenterBound = Integer.MAX_VALUE;
            int minValue = Integer.MIN_VALUE;
            int minValue5 = Integer.MIN_VALUE;
            int aggroPreemptBound = Integer.MIN_VALUE;
            ArrayDeque<Integer> arrayDeque = new ArrayDeque<Integer>();
            arrayDeque.add(i);
            booleans[i] = true;
            while (!arrayDeque.isEmpty()) {
                int index = (Integer)arrayDeque.poll();
                BlockPos position = list.get(index);
                netheriteFinderBound = Math.min(netheriteFinderBound, position.getX());
                maxValue = Math.min(maxValue, position.getY());
                intersectsCenterBound = Math.min(intersectsCenterBound, position.getZ());
                minValue = Math.max(minValue, position.getX() + 1);
                minValue5 = Math.max(minValue5, position.getY() + 1);
                aggroPreemptBound = Math.max(aggroPreemptBound, position.getZ() + 1);
                for (int j = 0; j < list.size(); ++j) {
                    if (booleans[j]) continue;
                    BlockPos blockPos = list.get(j);
                    int maxAbs = Math.max(Math.abs(position.getX() - blockPos.getX()), Math.max(Math.abs(position.getY() - blockPos.getY()), Math.abs(position.getZ() - blockPos.getZ())));
                    if (maxAbs > 2) continue;
                    booleans[j] = true;
                    arrayDeque.add(j);
                }
            }
            arrayList.add(new DebrisBox(netheriteFinderBound, maxValue, intersectsCenterBound, minValue, minValue5, aggroPreemptBound, true));
        }
        return arrayList;
    }

    static boolean shouldDrawBlocks(String boxText) {
        return !VIEW_MODE_BOX.equals(boxText);
    }

    @Override
    protected void onReset() {
        if (NetheriteFinder.mc.world != null && NetheriteFinder.mc.player != null) {
            int hashCode = System.identityHashCode(NetheriteFinder.mc.world);
            if (hashCode != this.worldIdentityHash) {
                this.worldIdentityHash = hashCode;
                this.debrisBoxes = List.of();
                this.debrisBlocks = List.of();
            }
            if (this.announceFinds.isEnabled()) {
                this.announceNewDebris();
            } else if (!this.announcedDebrisKeys.isEmpty()) {
                this.announcedDebrisKeys.clear();
            }
            if (++this.scanTickCounter >= 20) {
                this.scanTickCounter = 0;
                ExecutorService threadExecutor = this.threadExecutor;
                if (threadExecutor != null && !threadExecutor.isShutdown() && this.scanRunning.compareAndSet(false, true)) {
                    double x = NetheriteFinder.mc.player.getX();
                    double y = NetheriteFinder.mc.player.getY();
                    double z = NetheriteFinder.mc.player.getZ();
                    ArrayList<WorldChunk> arrayList = new ArrayList<WorldChunk>();
                    int iIiValue = (Integer)NetheriteFinder.mc.options.getViewDistance().getValue();
                    ChunkPos chunkPos = NetheriteFinder.mc.player.getChunkPos();
                    for (int i = chunkPos.x - iIiValue; i <= chunkPos.x + iIiValue; ++i) {
                        for (int j = chunkPos.z - iIiValue; j <= chunkPos.z + iIiValue; ++j) {
                            if (!NetheriteFinder.mc.world.isChunkLoaded(i, j)) continue;
                            arrayList.add(NetheriteFinder.mc.world.getChunk(i, j));
                        }
                    }
                    boolean booleanValue = this.exposedOnly.isEnabled();
                    int sectionBound = this.sectionLimit.getValue();
                    threadExecutor.submit(() -> {
                        try {
                            ScanResult var11x = NetheriteFinder.scanChunks(arrayList, booleanValue, sectionBound, x, y, z);
                            if (hashCode == this.worldIdentityHash) {
                                this.debrisBoxes = var11x.boxes();
                                this.debrisBlocks = var11x.blocks();
                            }
                        } catch (Throwable throwable) {
                        } finally {
                            this.scanRunning.set(false);
                        }
                    });
                }
            }
        }
    }

    @Override
    protected void onEnable() {
        this.debrisBoxes = List.of();
        this.debrisBlocks = List.of();
        this.scanTickCounter = 0;
        this.scanRunning.set(false);
        this.announcedDebrisKeys.clear();
        this.threadExecutor = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "netherite-finder-scan");
            thread.setDaemon(true);
            return thread;
        });
    }

    private static ScanResult scanChunks(List<WorldChunk> list, boolean sectionFlag, int sectionBound, double sectionValue, double y, double z) {
        HashMap<Long, WorldChunk> hashMap = new HashMap<Long, WorldChunk>();
        for (WorldChunk worldChunk : list) {
            hashMap.put(worldChunk.getPos().toLong(), worldChunk);
        }
        ArrayList<Object> arrayList = new ArrayList<Object>();
        ArrayList<Object> arrayList2 = new ArrayList<Object>();
        ArrayList<BlockPos> arrayList3 = new ArrayList<BlockPos>();
        int sectionTotal = 0;
        int sectionTotal2 = 0;
        for (WorldChunk worldChunk2 : list) {
            ChunkSection[] sectionArray = worldChunk2.getSectionArray();
            int bottomSectionCoord = worldChunk2.getBottomSectionCoord();
            ChunkPos pos2 = worldChunk2.getPos();
            for (int i = 0; i < sectionArray.length; ++i) {
                ChunkSection chunkSection = sectionArray[i];
                if (chunkSection == null || chunkSection.isEmpty() || !chunkSection.hasAny(state -> state.isOf(Blocks.ANCIENT_DEBRIS))) continue;
                int sectionValue4 = bottomSectionCoord + i << 4;
                List<BlockPos> debrisAncient = NetheriteFinder.collectDebrisInSection(chunkSection, pos2.getStartX(), sectionValue4, pos2.getStartZ());
                sectionTotal += debrisAncient.size();
                if (debrisAncient.isEmpty()) {
                    arrayList2.add(new DebrisBox(pos2.getStartX(), sectionValue4, pos2.getStartZ(), pos2.getStartX() + 16, sectionValue4 + 16, pos2.getStartZ() + 16, false));
                    continue;
                }
                if (sectionFlag) {
                    debrisAncient.removeIf(pos -> !NetheriteFinder.isExposedToAirOrLava(hashMap, pos.getX(), pos.getY(), pos.getZ()));
                }
                sectionTotal2 += debrisAncient.size();
                if (debrisAncient.isEmpty()) continue;
                arrayList3.addAll(debrisAncient);
                arrayList.addAll(NetheriteFinder.clusterIntoBoxes(debrisAncient));
            }
        }
        Comparator<Object> comparingDouble = Comparator.comparingDouble(playerXx -> NetheriteFinder.distanceSquared((((DebrisBox)playerXx).minX() + ((DebrisBox)playerXx).maxX()) / 2.0, (((DebrisBox)playerXx).minY() + ((DebrisBox)playerXx).maxY()) / 2.0, (((DebrisBox)playerXx).minZ() + ((DebrisBox)playerXx).maxZ()) / 2.0, sectionValue, y, z));
        arrayList.sort(comparingDouble);
        arrayList2.sort(comparingDouble);
        arrayList3.sort(Comparator.comparingDouble(playerYx -> NetheriteFinder.distanceSquared((double)playerYx.getX() + 0.5, (double)playerYx.getY() + 0.5, (double)playerYx.getZ() + 0.5, sectionValue, y, z)));
        ArrayList arrayList4 = new ArrayList();
        arrayList4.addAll(arrayList.subList(0, Math.min(256, arrayList.size())));
        arrayList4.addAll(arrayList2.subList(0, Math.min(Math.max(0, sectionBound), arrayList2.size())));
        List<BlockPos> copyOf = List.copyOf(arrayList3.subList(0, Math.min(512, arrayList3.size())));
        return new ScanResult(List.copyOf(arrayList4), copyOf, sectionTotal, sectionTotal2, arrayList2.size());
    }

    private static List<BlockPos> collectDebrisInSection(ChunkSection chunkSection, int debrisAncientValue, int debrisAncientValue2, int debrisAncientValue3) {
        ArrayList<BlockPos> arrayList = new ArrayList<BlockPos>();
        for (int i = 0; i < 16; ++i) {
            for (int j = 0; j < 16; ++j) {
                for (int k = 0; k < 16; ++k) {
                    if (!chunkSection.getBlockState(k, i, j).isOf(Blocks.ANCIENT_DEBRIS)) continue;
                    arrayList.add(new BlockPos(debrisAncientValue + k, debrisAncientValue2 + i, debrisAncientValue3 + j));
                }
            }
        }
        return arrayList;
    }

    static boolean shouldDrawBoxes(String blockText) {
        return !VIEW_MODE_BLOCK.equals(blockText);
    }

    private static boolean isExposedToAirOrLava(Map<Long, WorldChunk> map, int netheriteFinderValue, int y2, int z2) {
        return NetheriteFinder.isAirOrLava(map, netheriteFinderValue + 1, y2, z2) || NetheriteFinder.isAirOrLava(map, netheriteFinderValue - 1, y2, z2) || NetheriteFinder.isAirOrLava(map, netheriteFinderValue, y2 + 1, z2) || NetheriteFinder.isAirOrLava(map, netheriteFinderValue, y2 - 1, z2) || NetheriteFinder.isAirOrLava(map, netheriteFinderValue, y2, z2 + 1) || NetheriteFinder.isAirOrLava(map, netheriteFinderValue, y2, z2 - 1);
    }

    public int getDebrisBoxCount() {
        return this.debrisBoxes.size();
    }

    private static boolean isAirOrLava(Map<Long, WorldChunk> map, int x2, int y2, int z2) {
        WorldChunk worldChunk = map.get(ChunkPos.toLong((int)(x2 >> 4), (int)(z2 >> 4)));
        if (worldChunk == null) {
            return false;
        }
        BlockState blockState = worldChunk.getBlockState(new BlockPos(x2, y2, z2));
        return blockState.isAir() || blockState.isOf(Blocks.LAVA);
    }

    private static int packColor(int netheriteFinderValue, int netheriteFinderValue2, int netheriteFinderValue3, int netheriteFinderValue4) {
        return (netheriteFinderValue & 0xFF) << 24 | (netheriteFinderValue2 & 0xFF) << 16 | (netheriteFinderValue3 & 0xFF) << 8 | netheriteFinderValue4 & 0xFF;
    }

    public NetheriteFinder() {
        super("Netherite Finder", IconsPngType.DONUTSMP);
        this.exposedOnly = new BooleanSetting("Exposed Only", "Only show debris that touches air or lava, like debris you could see in a cave.", true);
        this.sectionLimit = new IntegerSetting("Section Limit", "How many of the nearest debris sections (16x16x16 boxes) to show at once.", 8, 1, 64);
        this.tracers = new BooleanSetting("Tracers", "Draw a line from your view to each hit.", true);
        this.announceFinds = new BooleanSetting("Announce Finds", "Print \"Ancient Debris found! X Y Z\" to your own chat (local only) on new hits.", true);
        this.debrisBoxes = List.of();
        this.debrisBlocks = List.of();
        this.scanRunning = new AtomicBoolean();
        this.announcedDebrisKeys = new HashSet<Long>();
        this.addSettings(this.viewMode, this.exposedOnly, this.sectionLimit, this.tracers, this.announceFinds);
    }

    private static double distanceSquared(double netheriteFinderValue, double netheriteFinderValue2, double netheriteFinderValue3, double sectionValue, double y, double z) {
        double netheriteFinderFactor = netheriteFinderValue - sectionValue;
        double netheriteFinderFactor2 = netheriteFinderValue2 - y;
        double netheriteFinderFactor3 = netheriteFinderValue3 - z;
        return netheriteFinderFactor * netheriteFinderFactor + netheriteFinderFactor2 * netheriteFinderFactor2 + netheriteFinderFactor3 * netheriteFinderFactor3;
    }

    private record DebrisBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, boolean exact) {
    }

    private record ScanResult(List<DebrisBox> boxes, List<BlockPos> blocks, int raw, int exposed, int ghost) {
    }
}

