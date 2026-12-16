/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.categories.visuals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.koth.engine.KothEngine;
import dev.koth.engine.categories.visuals.ShowHUD;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ColorSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.ModuleConfigAutosave;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.gui.MatrixPeekUtilsRender;
import dev.koth.engine.gui.TickProgress;
import dev.koth.engine.render.KothRoundedUtils;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.render.VectorDotUtils;
import dev.koth.engine.render.VertexBuilderUtils;
import dev.koth.engine.render.VertexConsumerUtilsVector;
import dev.koth.engine.render.VertexTexturePeek;
import dev.koth.engine.utils.ChunkBlockUtils;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.MinecraftSpiderUtils;
import dev.koth.engine.utils.PriorityQueueHelper;
import dev.koth.engine.utils.RememberedSpawner;
import dev.koth.engine.utils.Spawner;
import dev.koth.engine.utils.SpawnerTimeUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.EntityType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;

public class SpawnerFinder
extends Module {
    private int labelsValue = -1;
    private final BooleanSetting booleanBase;
    private final BooleanSetting showDistance;
    private final int[] labelsScanValues;
    private int scanTickCounter;
    private final RememberedSpawner iIiRememberedSpawner;
    private final ColorSetting colorBase;
    private final DoubleSetting doubleHelper;
    private final ColorSetting skeletonColor;
    private final BooleanSetting labels;
    private final BooleanSetting tracers;
    private final IntegerSetting integerHelper;
    private final IntegerSetting maxDistance;
    private final IntegerSetting chunkRadius;
    private final BooleanSetting showCoordinates;
    private final String[] labelsTexts;
    private final ChunkBlockUtils.Result iIiResult;
    private volatile List<Spawner> labelsItems;
    private final IntegerSetting scanBudget;
    private final ColorSetting blazeColor;
    private final DoubleSetting beamHeight;
    private final BooleanSetting rememberSpawners = new BooleanSetting("Remember Spawners", "Keep spawners you found visible after their chunk unloads. Scoped per server and dimension, saved locally, re-checked when the chunk loads again.", true);
    private final Map<Long, Integer> spawnerIntegerMap;
    private final IntegerSetting fillAlpha;
    private final ButtonBase buttonBase;
    private final PriorityQueueHelper chunkClampedPriorityQueueHel;
    private int cachedMaxY;
    public static volatile SpawnerFinder singleton;
    private int cachedMinY;
    private final Map<String, String> unknownMap;
    private final ColorSetting zombieColor;
    private final ColorSetting spiderColor;
    private final BooleanSetting spawnerFinderBooleanBase;
    private final DoubleSetting lineWidth;
    private ClientWorld world;
    private final float[] labelsAmounts;
    private final ColorSetting unknownColor;
    private long timeMillis;
    private final EnumSetting enumHelper = new EnumSetting("Box", "How each spawner block is boxed", "Outline", "Off", "Outline", "Filled", "Both");
    private final Set<Long> forgetRememberedSet;
    private boolean iIiActive;
    private final IntegerSetting minY;
    private final ColorSetting caveSpider;
    private final float[] labelsScanAmounts;

    @Override
    protected void onDisable() {
        this.iIiRememberedSpawner.updateRememberedFlag();
        this.chunkClampedPriorityQueueHel.updatePriorityQueue();
        this.forgetRememberedSet.clear();
        this.spawnerIntegerMap.clear();
        this.world = null;
        this.labelsItems = List.of();
        this.labelsValue = -1;
        this.iIiActive = false;
        ModuleConfigAutosave.updateFlag2();
    }

    private void handleIntegerYinclusive(ClientWorld clientWorld) {
        this.iIiRememberedSpawner.updateRememberedFlag();
        this.chunkClampedPriorityQueueHel.updatePriorityQueue();
        this.forgetRememberedSet.clear();
        this.spawnerIntegerMap.clear();
        this.world = clientWorld;
        this.cachedMaxY = Integer.MIN_VALUE;
        this.cachedMinY = Integer.MIN_VALUE;
        if (clientWorld != null) {
            this.iIiRememberedSpawner.handleTextRemembered(this.formatServerAddress(clientWorld));
            this.cachedMinY = Math.max(clientWorld.getBottomY(), Math.min(this.minY.getValue(), this.integerHelper.getValue()));
            this.cachedMaxY = Math.min(clientWorld.getTopYInclusive(), Math.max(this.minY.getValue(), this.integerHelper.getValue()));
            this.handleChunkClamped(clientWorld);
        }
        this.iIiActive = false;
        ModuleConfigAutosave.updateFlag2();
    }

    private void updateForgottenSpawners() {
        this.iIiRememberedSpawner.updateRememberedSpawnerSpawnerMap();
        ModuleConfigAutosave.updateFlag2();
        DisabledEnabled.getInstance().handleDisabledEnabled("Spawner Finder", "Remembered spawners forgotten", false);
    }

    private void renderSpawnerRemembered(DrawContext context, VertexTexturePeek vertexTexturePeek, float spawnerRememberedDivisor) {
        List<Spawner> labelsItems = this.labelsItems;
        if (!labelsItems.isEmpty()) {
            Vec3d cameraPos = SpawnerFinder.mc.gameRenderer.getCamera().getCameraPos();
            double spawnerRememberedFactor = this.maxDistance.getValue();
            double spawnerRememberedValue = spawnerRememberedFactor * spawnerRememberedFactor;
            ArrayList<Label> arrayList = new ArrayList<Label>();
            for (Spawner next : labelsItems) {
                Vec3d windowFramebuffer;
                double spawnerRememberedFactor2 = (double)next.spawnerRememberedValueSpawne + 0.5 - cameraPos.x;
                double spawnerRememberedFactor3 = (double)next.spawnerRememberedValue + 0.5 - cameraPos.y;
                double spawnerRememberedFactor4 = (double)next.rememberedSpawnerValue + 0.5 - cameraPos.z;
                double spawnerRememberedLimit = spawnerRememberedFactor2 * spawnerRememberedFactor2 + spawnerRememberedFactor3 * spawnerRememberedFactor3 + spawnerRememberedFactor4 * spawnerRememberedFactor4;
                if (spawnerRememberedLimit > spawnerRememberedValue || (windowFramebuffer = VertexConsumerUtilsVector.getWindowFramebuffer(new Vec3d((double)next.spawnerRememberedValueSpawne + 0.5, (double)next.spawnerRememberedValue + 1.18, (double)next.rememberedSpawnerValue + 0.5))) == null || windowFramebuffer.z <= 0.0 || windowFramebuffer.z >= 1.0) continue;
                Label label = new Label();
                label.next = next;
                label.spawnerAmount = Math.sqrt(spawnerRememberedLimit);
                label.centerX = (float)(windowFramebuffer.x / (double)spawnerRememberedDivisor);
                label.spawnerRememberedAmount = (float)(windowFramebuffer.y / (double)spawnerRememberedDivisor);
                arrayList.add(label);
            }
            if (!arrayList.isEmpty()) {
                arrayList.sort((obj, obj2) -> Double.compare(((Label)obj).spawnerAmount, ((Label)obj2).spawnerAmount));
                int min2 = Math.min(48, arrayList.size());
                float labelsSpawnerValue = KothRoundedUtils.scaledWidth > 0.0f ? KothRoundedUtils.scaledWidth : (float)mc.getWindow().getFramebufferWidth() / (float)mc.getWindow().getScaleFactor();
                float spawnerRememberedValue4 = KothRoundedUtils.scaledHeight > 0.0f ? KothRoundedUtils.scaledHeight : (float)mc.getWindow().getFramebufferHeight() / (float)mc.getWindow().getScaleFactor();
                for (int i = min2 - 1; i >= 0; --i) {
                    this.renderLabelsSpawner(context, vertexTexturePeek, (Label)arrayList.get(i), labelsSpawnerValue, spawnerRememberedValue4);
                }
            }
        }
    }

    public static void handleInstance(ClientWorld clientWorld, BlockPos pos2, BlockState state, BlockState blockState) {
        SpawnerFinder singleton2 = singleton;
        if (singleton2 != null && singleton2.isEnabled()) {
            singleton2.handleSpawnerMin(clientWorld, pos2, state, blockState);
        }
    }

    private String formatUnknown(String unknownText) {
        String formatUnknown;
        if (unknownText == null) {
            return "Unknown";
        }
        String unknownmap = this.unknownMap.get(unknownText);
        if (unknownmap != null) {
            return unknownmap;
        }
        try {
            formatUnknown = EntityType.get((String)unknownText).map(entityType -> entityType.getName().getString()).orElse(MinecraftSpiderUtils.formatUnknown(unknownText));
        } catch (Throwable e) {
            formatUnknown = MinecraftSpiderUtils.formatUnknown(unknownText);
        }
        this.unknownMap.put(unknownText, formatUnknown);
        return formatUnknown;
    }

    @Override
    public void loadExtraData(JsonElement json) {
        JsonObject asJsonObject;
        if (json != null && json.isJsonObject() && (asJsonObject = json.getAsJsonObject()).has("remembered") && asJsonObject.get("remembered").isJsonObject()) {
            for (Map.Entry entry : asJsonObject.getAsJsonObject("remembered").entrySet()) {
                if (!((JsonElement)entry.getValue()).isJsonArray()) continue;
                ArrayList<int[]> arrayList = new ArrayList<int[]>();
                ArrayList<String> arrayList2 = new ArrayList<String>();
                for (JsonElement jsonElement : ((JsonElement)entry.getValue()).getAsJsonArray()) {
                    JsonArray asJsonArray;
                    if (!jsonElement.isJsonArray() || (asJsonArray = jsonElement.getAsJsonArray()).size() < 3) continue;
                    try {
                        arrayList.add(new int[]{asJsonArray.get(0).getAsInt(), asJsonArray.get(1).getAsInt(), asJsonArray.get(2).getAsInt()});
                        String iIiText = asJsonArray.size() > 3 ? asJsonArray.get(3).getAsString() : "";
                        arrayList2.add(iIiText.isEmpty() ? null : iIiText);
                    } catch (Exception exception) {
                        // empty catch block
                    }
                    if (arrayList.size() < 4096) continue;
                    break;
                }
                this.iIiRememberedSpawner.handleRememberedTime((String)entry.getKey(), arrayList, arrayList2);
            }
            this.labelsValue = -1;
        }
    }

    public int getLabels() {
        return this.labelsItems.size();
    }

    private void handleSpawnerMin(ClientWorld clientWorld, BlockPos pos2, BlockState state, BlockState blockState) {
        boolean of = state.isOf(Blocks.SPAWNER);
        boolean of2 = blockState.isOf(Blocks.SPAWNER);
        if (of || of2) {
            if (clientWorld != this.world) {
                this.handleIntegerYinclusive(clientWorld);
            }
            int x = pos2.getX();
            int y = pos2.getY();
            int z = pos2.getZ();
            if (of2) {
                if (y < this.cachedMinY || y > this.cachedMaxY) {
                    return;
                }
                this.iIiRememberedSpawner.canLoadedTime(x, y, z, null);
                this.spawnerIntegerMap.put(SpawnerTimeUtils.getTime(x, y, z), 100);
            } else {
                this.spawnerIntegerMap.remove(SpawnerTimeUtils.getTime(x, y, z));
                this.iIiRememberedSpawner.canFlag(x, y, z);
            }
        }
    }

    private int getColorBase(Spawner spawner) {
        return switch (MinecraftSpiderUtils.getMinecraftSpider(spawner.getSpawnerText())) {
            default -> throw new MatchException(null, null);
            case MinecraftSpiderUtils.Bucket.ZOMBIE -> this.zombieColor.getColor();
            case MinecraftSpiderUtils.Bucket.SKELETON -> this.skeletonColor.getColor();
            case MinecraftSpiderUtils.Bucket.SPIDER -> this.spiderColor.getColor();
            case MinecraftSpiderUtils.Bucket.CAVE_SPIDER -> this.caveSpider.getColor();
            case MinecraftSpiderUtils.Bucket.BLAZE -> this.blazeColor.getColor();
            case MinecraftSpiderUtils.Bucket.OTHER -> this.colorBase.getColor();
            case MinecraftSpiderUtils.Bucket.UNKNOWN -> this.unknownColor.getColor();
        };
    }

    private static int getClamp(int clampValue, float glfwLimit) {
        int clamp = MathHelper.clamp((int)Math.round(glfwLimit), (int)0, (int)255);
        return clamp << 24 | clampValue & 0xFFFFFF;
    }

    private void handleRememberedSpawner(ClientWorld clientWorld) {
        if (!this.spawnerIntegerMap.isEmpty()) {
            Iterator<Map.Entry<Long, Integer>> iterator = this.spawnerIntegerMap.entrySet().iterator();
            for (int rememberedSpawnerCounter = 0; iterator.hasNext() && rememberedSpawnerCounter < 16; ++rememberedSpawnerCounter) {
                Map.Entry<Long, Integer> entry = iterator.next();
                long rememberedSpawnerValue = entry.getKey();
                Spawner spawner = this.iIiRememberedSpawner.getSpawner(rememberedSpawnerValue);
                if (spawner != null && !spawner.isSpawnerText() && spawner.isLoadedRemembered()) {
                    String formatLogicSpawn = ChunkBlockUtils.formatLogicSpawn(clientWorld.getBlockEntity(new BlockPos(spawner.spawnerRememberedValueSpawne, spawner.spawnerRememberedValue, spawner.rememberedSpawnerValue)));
                    if (formatLogicSpawn != null) {
                        this.iIiRememberedSpawner.canFlag(rememberedSpawnerValue, formatLogicSpawn);
                        iterator.remove();
                        continue;
                    }
                    if (entry.getValue() <= 1) {
                        iterator.remove();
                        continue;
                    }
                    entry.setValue(entry.getValue() - 1);
                    continue;
                }
                iterator.remove();
            }
        }
    }

    public static void handleInstance(BlockPos pos2) {
        SpawnerFinder singleton2 = singleton;
        if (singleton2 != null && singleton2.isEnabled() && pos2 != null) {
            singleton2.handleThreadWorld(pos2);
        }
    }

    private void handleChunkClamped(ClientWorld clientWorld) {
        if (SpawnerFinder.mc.player != null) {
            int chunkClampedLimit = Math.min(this.chunkRadius.getValue(), SpawnerFinder.mc.options.getClampedViewDistance() + 2);
            ChunkPos chunkPos = SpawnerFinder.mc.player.getChunkPos();
            this.chunkClampedPriorityQueueHel.handlePriorityQueue(chunkPos.x, chunkPos.z);
            for (int i = -chunkClampedLimit; i <= chunkClampedLimit; ++i) {
                for (int j = -chunkClampedLimit; j <= chunkClampedLimit; ++j) {
                    long timeForInt;
                    int chunkClampedValue = chunkPos.x + i;
                    int chunkClampedValue2 = chunkPos.z + j;
                    if (!clientWorld.isChunkLoaded(chunkClampedValue, chunkClampedValue2) || this.forgetRememberedSet.contains(timeForInt = SpawnerTimeUtils.getTimeForInt(chunkClampedValue, chunkClampedValue2))) continue;
                    this.chunkClampedPriorityQueueHel.canPriorityQueue(timeForInt);
                }
            }
        }
    }

    @Override
    protected void onEnable() {
        this.world = null;
        this.cachedMaxY = Integer.MIN_VALUE;
        this.cachedMinY = Integer.MIN_VALUE;
        this.scanTickCounter = 0;
        this.labelsValue = -1;
        this.labelsItems = List.of();
    }

    private void handleThreadWorld(BlockPos pos2) {
        String formatLogicSpawn;
        long threadWorldValue;
        ClientWorld world = SpawnerFinder.mc.world;
        if (world != null && world == this.world && mc.isOnThread() && this.iIiRememberedSpawner.getSpawner(threadWorldValue = SpawnerTimeUtils.getTime(pos2.getX(), pos2.getY(), pos2.getZ())) != null && (formatLogicSpawn = ChunkBlockUtils.formatLogicSpawn(world.getBlockEntity(pos2))) != null) {
            this.iIiRememberedSpawner.canFlag(threadWorldValue, formatLogicSpawn);
            this.spawnerIntegerMap.remove(threadWorldValue);
        }
    }

    private String formatServerAddress(ClientWorld clientWorld) {
        ServerInfo currentServerEntry = mc.getCurrentServerEntry();
        Object serverAddressText = currentServerEntry != null && currentServerEntry.address != null && !currentServerEntry.address.isBlank() ? "mp:" + currentServerEntry.address.trim().toLowerCase(Locale.ROOT) : (mc.isInSingleplayer() && mc.getServer() != null ? "sp:" + mc.getServer().getSaveProperties().getLevelName() : "unknown");
        return (String)serverAddressText + "|" + String.valueOf(clientWorld.getRegistryKey().getValue());
    }

    @Override
    public JsonElement saveExtraData() {
        Map<String, List<Spawner>> map = this.iIiRememberedSpawner.getText();
        if (map.isEmpty()) {
            return null;
        }
        JsonObject jsonObject = new JsonObject();
        for (Map.Entry<String, List<Spawner>> entry : map.entrySet()) {
            JsonArray jsonArray = new JsonArray();
            for (Spawner spawner : entry.getValue()) {
                JsonArray jsonArray2 = new JsonArray();
                jsonArray2.add((Number)spawner.spawnerRememberedValueSpawne);
                jsonArray2.add((Number)spawner.spawnerRememberedValue);
                jsonArray2.add((Number)spawner.rememberedSpawnerValue);
                jsonArray2.add(spawner.getSpawnerText() == null ? "" : spawner.getSpawnerText());
                jsonArray.add((JsonElement)jsonArray2);
            }
            jsonObject.add(entry.getKey(), (JsonElement)jsonArray);
        }
        JsonObject jsonObject2 = new JsonObject();
        jsonObject2.add("remembered", (JsonElement)jsonObject);
        return jsonObject2;
    }

    public SpawnerFinder() {
        super("Spawner Finder", IconsPngType.VISUAL);
        this.tracers = new BooleanSetting("Tracers", "Line from your crosshair to each spawner", false);
        this.spawnerFinderBooleanBase = new BooleanSetting("Beam", "Vertical beacon beam rising from each spawner", true);
        this.labels = new BooleanSetting("Labels", "Screen-space label over each spawner", true);
        this.booleanBase = new BooleanSetting("Show Mob Type", "Spawned mob on the label (Unknown when the server did not send it)", true);
        this.showDistance = new BooleanSetting("Show Distance", "Distance in blocks on the label", true);
        this.showCoordinates = new BooleanSetting("Show Coordinates", "Block coordinates on the label", false);
        this.chunkRadius = new IntegerSetting("Chunk Radius", "How far around you (in chunks) loaded chunks are queued for scanning. Chunks the server never sent can't be scanned.", 12, 2, 32);
        this.minY = new IntegerSetting("Min Y", "Lowest Y scanned (clamped to the world floor, -64 in the Overworld)", -64, -64, 320);
        this.integerHelper = new IntegerSetting("Max Y", "Highest Y scanned (clamped to the world ceiling)", 320, -64, 320);
        this.scanBudget = new IntegerSetting("Scan Budget", "Chunk columns scanned per tick while catching up. Higher = faster first sweep, more work per tick.", 16, 1, 64);
        this.maxDistance = new IntegerSetting("Max Distance", "Spawners farther than this (blocks) are not drawn", 256, 16, 1024);
        this.fillAlpha = new IntegerSetting("Fill Alpha", "Transparency of the filled box", 60, 1, 255);
        this.lineWidth = new DoubleSetting("Line Width", "Outline / tracer line width (px)", 2.0, 1.0, 4.0, 0.5);
        this.beamHeight = new DoubleSetting("Beam Height", "Height of the beacon beam (blocks)", 24.0, 4.0, 128.0, 1.0);
        this.doubleHelper = new DoubleSetting("Remembered Fade", "Opacity of remembered (unloaded) spawners relative to loaded ones", 0.45, 0.1, 1.0, 0.05);
        this.zombieColor = new ColorSetting("Zombie", "Zombie spawners", -11218092);
        this.skeletonColor = new ColorSetting("Skeleton", "Skeleton spawners", -1644826);
        this.spiderColor = new ColorSetting("Spider", "Spider spawners", -4169668);
        this.caveSpider = new ColorSetting("Cave Spider", "Cave spider spawners", -13649736);
        this.blazeColor = new ColorSetting("Blaze", "Blaze spawners", -22746);
        this.colorBase = new ColorSetting("Other Mob", "Any other known mob (silverfish, magma cube, custom\u2026)", -4819969);
        this.unknownColor = new ColorSetting("Unknown", "Spawners whose mob the server did not send", -6516796);
        this.buttonBase = new ButtonBase("Forget Remembered", "Delete every remembered spawner (all servers and dimensions)", "Forget", this::updateForgottenSpawners).getFlagButtonActive();
        this.iIiRememberedSpawner = new RememberedSpawner();
        this.chunkClampedPriorityQueueHel = new PriorityQueueHelper();
        this.forgetRememberedSet = new HashSet<Long>();
        this.iIiResult = new ChunkBlockUtils.Result();
        this.spawnerIntegerMap = new HashMap<Long, Integer>();
        this.unknownMap = new HashMap<String, String>();
        this.cachedMinY = Integer.MIN_VALUE;
        this.cachedMaxY = Integer.MIN_VALUE;
        this.labelsItems = List.of();
        this.labelsTexts = new String[4];
        this.labelsAmounts = new float[4];
        this.labelsScanAmounts = new float[4];
        this.labelsScanValues = new int[4];
        this.booleanBase.withGroupName("Labels");
        this.showDistance.withGroupName("Labels");
        this.showCoordinates.withGroupName("Labels");
        this.chunkRadius.withGroupName("Scan");
        this.minY.withGroupName("Scan");
        this.integerHelper.withGroupName("Scan");
        this.scanBudget.withGroupName("Scan");
        this.maxDistance.withGroupName("Render");
        this.fillAlpha.withGroupName("Render");
        this.lineWidth.withGroupName("Render");
        this.beamHeight.withGroupName("Render");
        this.doubleHelper.withGroupName("Render");
        this.zombieColor.withGroupName("Colors");
        this.skeletonColor.withGroupName("Colors");
        this.spiderColor.withGroupName("Colors");
        this.caveSpider.withGroupName("Colors");
        this.blazeColor.withGroupName("Colors");
        this.colorBase.withGroupName("Colors");
        this.unknownColor.withGroupName("Colors");
        this.addSettings(this.rememberSpawners, this.enumHelper, this.tracers, this.spawnerFinderBooleanBase, this.labels, this.booleanBase, this.showDistance, this.showCoordinates, this.chunkRadius, this.minY, this.integerHelper, this.scanBudget, this.maxDistance, this.fillAlpha, this.lineWidth, this.beamHeight, this.doubleHelper, this.zombieColor, this.skeletonColor, this.spiderColor, this.caveSpider, this.blazeColor, this.colorBase, this.unknownColor, this.buttonBase);
        singleton = this;
        ClientChunkEvents.CHUNK_LOAD.register((chunk, world) -> {
            if (this.isEnabled()) {
                if (chunk != this.world) {
                    this.handleIntegerYinclusive(chunk);
                }
                long spawnerFinderValue = SpawnerTimeUtils.getTimeForInt(world.getPos().x, world.getPos().z);
                this.forgetRememberedSet.remove(spawnerFinderValue);
                this.chunkClampedPriorityQueueHel.canPriorityQueue(spawnerFinderValue);
            }
        });
        ClientChunkEvents.CHUNK_UNLOAD.register((chunk, world) -> {
            if (this.isEnabled() && chunk == this.world) {
                long timeForInt = SpawnerTimeUtils.getTimeForInt(world.getPos().x, world.getPos().z);
                this.chunkClampedPriorityQueueHel.canPriorityQueueForLong(timeForInt);
                this.forgetRememberedSet.remove(timeForInt);
                this.iIiRememberedSpawner.handleRememberedFlag(timeForInt);
                this.iIiActive = true;
            }
        });
    }

    @Override
    protected void onReset() {
        ClientWorld world = SpawnerFinder.mc.world;
        if (world != this.world) {
            this.handleIntegerYinclusive(world);
        }
        if (world != null && SpawnerFinder.mc.player != null) {
            Long long2;
            ++this.scanTickCounter;
            this.iIiRememberedSpawner.handleFlag(this.rememberSpawners.isEnabled());
            int max = Math.max(world.getBottomY(), Math.min(this.minY.getValue(), this.integerHelper.getValue()));
            int min = Math.min(world.getTopYInclusive(), Math.max(this.minY.getValue(), this.integerHelper.getValue()));
            if (max != this.cachedMinY || min != this.cachedMaxY) {
                this.cachedMinY = max;
                this.cachedMaxY = min;
                this.forgetRememberedSet.clear();
                this.handleChunkClamped(world);
            }
            ChunkPos chunkPos = SpawnerFinder.mc.player.getChunkPos();
            this.chunkClampedPriorityQueueHel.handlePriorityQueue(chunkPos.x, chunkPos.z);
            if (this.scanTickCounter % 100 == 0) {
                this.handleChunkClamped(world);
            }
            int iIiLimit = this.scanBudget.getValue();
            int iIiCounter = 0;
            int iIiTotal = 0;
            while (iIiCounter < iIiLimit && iIiTotal < 64 && (long2 = this.chunkClampedPriorityQueueHel.getPoll()) != null) {
                WorldChunk chunk = world.getChunkManager().getChunk(SpawnerTimeUtils.getValueForLong(long2), SpawnerTimeUtils.getValue(long2), ChunkStatus.FULL, false);
                if (chunk == null) continue;
                ChunkBlockUtils.getBlockStart(chunk, max, min, this.iIiResult);
                this.iIiRememberedSpawner.handle(long2, this.iIiResult.blockStartStringMap);
                this.forgetRememberedSet.add(long2);
                ++iIiCounter;
                iIiTotal += this.iIiResult.iIiCount;
            }
            this.handleRememberedSpawner(world);
            if (this.scanTickCounter % 100 == 0) {
                for (Spawner spawner : this.iIiRememberedSpawner.getItems(32)) {
                    String formatLogicSpawn = ChunkBlockUtils.formatLogicSpawn(world.getBlockEntity(new BlockPos(spawner.spawnerRememberedValueSpawne, spawner.spawnerRememberedValue, spawner.rememberedSpawnerValue)));
                    if (formatLogicSpawn == null) continue;
                    this.iIiRememberedSpawner.canFlag(spawner.spawnerPositionKey, formatLogicSpawn);
                }
            }
            this.updateLabels();
            if (this.iIiActive && System.currentTimeMillis() - this.timeMillis > 30000L) {
                this.iIiActive = false;
                this.timeMillis = System.currentTimeMillis();
                ModuleConfigAutosave.updateFlag2();
            }
        } else {
            this.updateLabels();
        }
    }

    private void updateLabels() {
        if (this.iIiRememberedSpawner.getUpdateRevision() != this.labelsValue) {
            this.labelsValue = this.iIiRememberedSpawner.getUpdateRevision();
            this.labelsItems = this.iIiRememberedSpawner.getFlag();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    protected void onRender2D(TickProgress tickProgress) {
        if (this.labels.isEnabled() && SpawnerFinder.mc.world != null && SpawnerFinder.mc.player != null && SpawnerFinder.mc.currentScreen == null) {
            VertexTexturePeek regular;
            boolean spawnerFinderFlag;
            DrawContext drawContext = tickProgress.drawContext;
            MatrixStack matrixStack = new MatrixStack();
            KothEngine.fontManager.setMatrixStack(matrixStack);
            MatrixPeekUtilsRender.handleMatrixStack(matrixStack);
            double scaleFactor = mc.getWindow().getScaleFactor();
            int calculateScaleFactor = mc.getWindow().calculateScaleFactor(ShowHUD.getMax(mc), mc.forcesUnicodeFont());
            float spawnerFinderDivisor = (float)((double)calculateScaleFactor / scaleFactor);
            boolean bl = spawnerFinderFlag = Math.abs(spawnerFinderDivisor - 1.0f) > 1.0E-4f;
            if (spawnerFinderFlag) {
                KothRoundedUtils.scaledWidth = Math.round((float)mc.getWindow().getScaledWidth() / spawnerFinderDivisor);
                KothRoundedUtils.scaledHeight = Math.round((float)mc.getWindow().getScaledHeight() / spawnerFinderDivisor);
            }
            VertexTexturePeek vertexTexturePeek = (regular = VertexTexturePeek.getRegular()).isKothengineFlag() ? regular : VertexTexturePeek.getSuisse();
            try {
                if (vertexTexturePeek.isKothengineFlag()) {
                    this.renderSpawnerRemembered(drawContext, vertexTexturePeek, spawnerFinderDivisor);
                    return;
                }
            } finally {
                if (spawnerFinderFlag) {
                    KothRoundedUtils.scaledWidth = 0.0f;
                    KothRoundedUtils.scaledHeight = 0.0f;
                }
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private void renderLabelsSpawner(DrawContext context, VertexTexturePeek vertexTexturePeek, Label label, float labelsSpawnerValue, float labelsSpawnerValue2) {
        Spawner next = label.next;
        float clamp = MathHelper.clamp((float)(1.12f - (float)label.spawnerAmount / 96.0f), (float)0.72f, (float)1.0f);
        float materialFactor = 18.0f * clamp;
        float labelsSpawnerValue4 = 7.0f * clamp;
        float kothengineValue = 11.0f * clamp;
        float kothLicenseLimit = 5.0f * clamp;
        String labelsSpawnerText = this.booleanBase.isEnabled() ? this.formatUnknown(next.getSpawnerText()) : "Spawner";
        String labelsSpawnerText2 = this.showDistance.isEnabled() ? "  " + Math.round(label.spawnerAmount) + "m" : "";
        String kothengineText = this.showCoordinates.isEnabled() ? "  " + next.spawnerRememberedValueSpawne + " " + next.spawnerRememberedValue + " " + next.rememberedSpawnerValue : "";
        String labelsSpawnerText4 = next.isLoadedRemembered() ? "" : "  remembered";
        float kothengineAmounts = vertexTexturePeek.getKothengineAmounts(labelsSpawnerText, kothengineValue);
        float kothengineAmounts2 = vertexTexturePeek.getKothengineAmounts(labelsSpawnerText2, kothengineValue);
        float kothengineAmounts3 = vertexTexturePeek.getKothengineAmounts(kothengineText, kothengineValue);
        float kothengineAmounts4 = vertexTexturePeek.getKothengineAmounts(labelsSpawnerText4, kothengineValue);
        float labelsSpawnerValue7 = labelsSpawnerValue4 + kothengineAmounts + kothengineAmounts2 + kothengineAmounts3 + kothengineAmounts4 + labelsSpawnerValue4;
        float matrixPeekValue = label.centerX - labelsSpawnerValue7 / 2.0f;
        float matrixStackValue = label.spawnerRememberedAmount - materialFactor;
        if (!(matrixPeekValue + labelsSpawnerValue7 + 16.0f < 0.0f || matrixPeekValue - 16.0f > labelsSpawnerValue || matrixStackValue + materialFactor + 16.0f < 0.0f || matrixStackValue - 16.0f > labelsSpawnerValue2)) {
            float panelOverlayLimit = next.isLoadedRemembered() ? 1.0f : (float)this.doubleHelper.getValue();
            float panelOverlay = KothRoundedUtils.getPanelOverlay(panelOverlayLimit);
            try {
                MatrixPeekUtilsRender.renderForDrawContextFloat(context, matrixPeekValue, matrixStackValue, labelsSpawnerValue7, materialFactor, kothLicenseLimit, -233499369, 0x24FFFFFF);
                float labelsSpawnerValue11 = matrixPeekValue + labelsSpawnerValue4;
                float labelsSpawnerValue12 = matrixStackValue + (materialFactor - vertexTexturePeek.getAmountForFloat(kothengineValue)) / 2.0f;
                int index = 0;
                this.labelsTexts[index] = labelsSpawnerText;
                this.labelsAmounts[index] = labelsSpawnerValue11;
                this.labelsScanValues[index++] = this.getColorBase(next) | 0xFF000000;
                float labelsSpawnerTotal = labelsSpawnerValue11 + kothengineAmounts;
                if (!labelsSpawnerText2.isEmpty()) {
                    this.labelsTexts[index] = labelsSpawnerText2;
                    this.labelsAmounts[index] = labelsSpawnerTotal;
                    this.labelsScanValues[index++] = -6645087;
                    labelsSpawnerTotal += kothengineAmounts2;
                }
                if (!kothengineText.isEmpty()) {
                    this.labelsTexts[index] = kothengineText;
                    this.labelsAmounts[index] = labelsSpawnerTotal;
                    this.labelsScanValues[index++] = -6645087;
                    labelsSpawnerTotal += kothengineAmounts3;
                }
                if (!labelsSpawnerText4.isEmpty()) {
                    this.labelsTexts[index] = labelsSpawnerText4;
                    this.labelsAmounts[index] = labelsSpawnerTotal;
                    this.labelsScanValues[index++] = -6645087;
                }
                for (int i = 0; i < index; ++i) {
                    this.labelsScanAmounts[i] = labelsSpawnerValue12;
                }
                vertexTexturePeek.handlePeekEnd(this.labelsTexts, this.labelsAmounts, this.labelsScanAmounts, this.labelsScanValues, index, kothengineValue);
            } finally {
                KothRoundedUtils.handlePanelOverlay(panelOverlay);
            }
        }
    }

    @Override
    protected void onRender3D(QueueCommand queueCommand) {
        List<Spawner> labelsItems = this.labelsItems;
        if (!labelsItems.isEmpty() && SpawnerFinder.mc.world != null && SpawnerFinder.mc.player != null) {
            int indexOf = this.enumHelper.getCurrentIndex();
            boolean spawnerFinderFlag = indexOf == 1 || indexOf == 3;
            boolean spawnerFinderFlag2 = indexOf == 2 || indexOf == 3;
            boolean booleanValue = this.tracers.isEnabled();
            boolean enabled = this.spawnerFinderBooleanBase.isEnabled();
            if (spawnerFinderFlag || spawnerFinderFlag2 || booleanValue || enabled) {
                Camera camera = SpawnerFinder.mc.gameRenderer.getCamera();
                Vec3d cameraPos = camera.getCameraPos();
                double spawnerFinderFactor = this.maxDistance.getValue();
                double spawnerFinderValue = spawnerFinderFactor * spawnerFinderFactor;
                float blockOverlayValue = (float)this.lineWidth.getValue();
                int spawnerFinderValue3 = this.fillAlpha.getValue();
                float spawnerFinderValue4 = (float)this.doubleHelper.getValue();
                float spawnerFinderValue5 = (float)this.beamHeight.getValue();
                float spawnerFinderFactor2 = 0.85f + 0.15f * (float)Math.sin((float)(System.currentTimeMillis() % 10000L) / 1000.0f * 3.0f);
                MatrixStack matrices = queueCommand.matrices;
                matrices.push();
                matrices.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
                Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
                VertexConsumer vertexConsumer = enabled ? VertexBuilderUtils.getBufferIMMEDIATE() : null;
                for (Spawner spawner : labelsItems) {
                    double vectorDotValue = (double)spawner.spawnerRememberedValueSpawne + 0.5;
                    double spawnerFinderFactor3 = vectorDotValue - cameraPos.x;
                    double spawnerFinderValue7 = (double)spawner.spawnerRememberedValue + 0.5;
                    double spawnerFinderFactor4 = spawnerFinderValue7 - cameraPos.y;
                    double spawnerFinderValue8 = (double)spawner.rememberedSpawnerValue + 0.5;
                    double spawnerFinderFactor5 = spawnerFinderValue8 - cameraPos.z;
                    if (spawnerFinderFactor3 * spawnerFinderFactor3 + spawnerFinderFactor4 * spawnerFinderFactor4 + spawnerFinderFactor5 * spawnerFinderFactor5 > spawnerFinderValue) continue;
                    int clampValue = this.getColorBase(spawner) & 0xFFFFFF;
                    float spawnerFinderFactor6 = spawner.isLoadedRemembered() ? 1.0f : spawnerFinderValue4;
                    float vertexBuilderValue = (float)spawner.spawnerRememberedValueSpawne + 0.002f;
                    float y = (float)spawner.spawnerRememberedValue + 0.002f;
                    float spawnerFinderValue12 = (float)spawner.rememberedSpawnerValue + 0.002f;
                    float vertexColorValue = (float)spawner.spawnerRememberedValueSpawne + 0.998f;
                    float f5 = (float)spawner.spawnerRememberedValue + 0.998f;
                    float amountForDouble = (float)spawner.rememberedSpawnerValue + 0.998f;
                    if (spawnerFinderFlag2) {
                        VertexBuilderUtils.handle(positionMatrix, vertexBuilderValue, y, spawnerFinderValue12, vertexColorValue, f5, amountForDouble, (float)(clampValue >> 16 & 0xFF) / 255.0f, (float)(clampValue >> 8 & 0xFF) / 255.0f, (float)(clampValue & 0xFF) / 255.0f, (float)spawnerFinderValue3 / 255.0f * spawnerFinderFactor6);
                    }
                    if (spawnerFinderFlag) {
                        VertexBuilderUtils.handle(positionMatrix, vertexBuilderValue, y, spawnerFinderValue12, vertexColorValue, f5, amountForDouble, SpawnerFinder.getClamp(clampValue, 255.0f * spawnerFinderFactor6), blockOverlayValue);
                    }
                    if (booleanValue) {
                        VectorDotUtils.handle(vectorDotValue, spawnerFinderValue7, spawnerFinderValue8, SpawnerFinder.getClamp(clampValue, 200.0f * spawnerFinderFactor6), Math.max(1.0f, blockOverlayValue * 0.6f));
                    }
                    if (vertexConsumer == null) continue;
                    double distance = Math.sqrt(spawnerFinderFactor3 * spawnerFinderFactor3 + spawnerFinderFactor5 * spawnerFinderFactor5);
                    float spawnerFinderFactor7 = distance > 0.001 ? (float)(spawnerFinderFactor5 / distance) : 1.0f;
                    float spawnerFinderFactor8 = distance > 0.001 ? (float)(-spawnerFinderFactor3 / distance) : 0.0f;
                    float spawnerFinderFactor9 = 0.14f;
                    float deltaY = (float)spawner.spawnerRememberedValue + 1.0f;
                    int clamp = SpawnerFinder.getClamp(clampValue, 140.0f * spawnerFinderFactor6 * spawnerFinderFactor2);
                    int valueInt = SpawnerFinder.getClamp(clampValue, 0.0f);
                    VertexBuilderUtils.handleVertexColor(vertexConsumer, positionMatrix, (float)vectorDotValue + spawnerFinderFactor7 * spawnerFinderFactor9, deltaY, (float)spawnerFinderValue8 + spawnerFinderFactor8 * spawnerFinderFactor9, clamp, (float)vectorDotValue - spawnerFinderFactor7 * spawnerFinderFactor9, deltaY, (float)spawnerFinderValue8 - spawnerFinderFactor8 * spawnerFinderFactor9, clamp, (float)vectorDotValue - spawnerFinderFactor7 * spawnerFinderFactor9, deltaY + spawnerFinderValue5, (float)spawnerFinderValue8 - spawnerFinderFactor8 * spawnerFinderFactor9, valueInt, (float)vectorDotValue + spawnerFinderFactor7 * spawnerFinderFactor9, deltaY + spawnerFinderValue5, (float)spawnerFinderValue8 + spawnerFinderFactor8 * spawnerFinderFactor9, valueInt);
                }
                matrices.pop();
            }
        }
    }

    private static final class Label {
        float centerX;
        float spawnerRememberedAmount;
        double spawnerAmount;
        Spawner next;

        private Label() {
        }
    }
}

