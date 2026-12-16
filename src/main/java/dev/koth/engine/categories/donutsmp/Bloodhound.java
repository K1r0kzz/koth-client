/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.categories.donutsmp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.config.IntegerSetting;
import dev.koth.engine.config.KeybindSetting;
import dev.koth.engine.config.ModuleConfigAutosave;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.ButtonBase;
import dev.koth.engine.gui.TickProgress;
import dev.koth.engine.mixins.AccessorClientPlayNetworkHandler;
import dev.koth.engine.render.QueueCommand;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.BlockSensor;
import dev.koth.engine.utils.BloodhoundCard;
import dev.koth.engine.utils.BloodhoundEntitySweep;
import dev.koth.engine.utils.BloodhoundOwnBases;
import dev.koth.engine.utils.BloodhoundRender;
import dev.koth.engine.utils.BloodhoundTrustGate;
import dev.koth.engine.utils.EntitySensor;
import dev.koth.engine.utils.HuntDriver;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.PacketSensor;
import dev.koth.engine.utils.PingSoundPlayer;
import dev.koth.engine.utils.Places;
import dev.koth.engine.utils.RtpRegions;
import dev.koth.engine.utils.ScissorTgtHandler;
import dev.koth.engine.utils.Site;
import dev.koth.engine.utils.SiteBook;
import dev.koth.engine.utils.SwordBot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.block.BlockState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.ClientConnection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.OverlayMessageS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class Bloodhound
extends Module {
    private Object lastWorld;
    private int lastHuntModeIndex;
    private final EntitySensor entitySensor;
    private final BloodhoundEntitySweep entitySweep = new BloodhoundEntitySweep();
    private SiteBook currentSiteBook;
    private final HuntDriver huntDriver;
    private Object lastConnection;
    private final BooleanSetting stopWhenFoundSetting;
    private final PacketSensor packetSensor;
    private final KeybindSetting flyToBestKeybind;
    private int baseCount;
    private String currentServerKey;
    private final EnumSetting rtpRegionSetting;
    private int bestBaseConfidence;
    private final BlockSensor blockSensor;
    private final BooleanSetting showStatusCard;
    private final BloodhoundRender bloodhoundRender;
    private volatile List<Site> topSites;
    private final BooleanSetting showTracers;
    private String statusCardText = "Sniffing for bases";
    private final BooleanSetting showPins;
    private boolean awaitingFirstServerKey;
    private long lastSaveRequestMillis;
    private ScissorTgtHandler.Tone statusTone;
    private final IntegerSetting sensitivitySetting = new IntegerSetting("Sensitivity", "Higher also shows small stashes. Lower shows only big, sure bases.", 6, 1, 8);
    private int tickCount;
    private String huntStatusText = "";
    private final EnumSetting findModeSetting = new EnumSetting("Find", "Underground finds only bases hidden below deepslate level. Everywhere also shows higher and surface bases.", "Underground", "Underground", "Everywhere");
    public static volatile Bloodhound singleton;
    private final ButtonBase clearFindsButton;
    private final ButtonBase markOwnBaseButton;
    private final BloodhoundOwnBases ownBases = new BloodhoundOwnBases();
    static final String CHAT_PREFIX = "\u00a77[\u00a7cBloodhound\u00a77]\u00a7r ";
    static final String IDLE_STATUS_TEXT = "Sniffing for bases";
    private final BloodhoundCard bloodhoundCard;
    static final String JSON_BASES_KEY = "bases4";
    private final Map<String, SiteBook> siteBooksByServer;
    private final EnumSetting alertModeSetting;
    private long statusSignature;
    private final EnumSetting huntModeSetting;
    private String lastDirectionText;
    private boolean savePending;
    private final BloodhoundTrustGate.Rate alertRate = new BloodhoundTrustGate.Rate();

    private void announceNewBases(long absentPlayerValue) {
        if (this.alertModeSetting.getCurrentIndex() != 2) {
            int sureBaseThreshold = this.getSureBaseThreshold();
            boolean absentPlayerFlag = false;
            for (Site site : this.currentSiteBook.getFlag(Bloodhound.mc.player.getX(), Bloodhound.mc.player.getZ(), sureBaseThreshold, 320)) {
                if (site.getMax() < sureBaseThreshold || site.isRememberedActive() || !site.canTime(absentPlayerValue, 1500L) || !site.isClassificationSettled(absentPlayerValue) || this.alertRate.count(absentPlayerValue) >= 3) continue;
                site.updateFlag();
                if (this.currentSiteBook.canFlag(site.getJoinAmount(), site.getClueJoinAmount())) continue;
                this.currentSiteBook.handle((int)Math.round(site.getJoinAmount()), (int)Math.round(site.getClueJoinAmount()));
                ModuleConfigAutosave.updateFlag2();
                double absentPlayerFactor = site.getJoinAmount() - Bloodhound.mc.player.getX();
                double x = site.getClueJoinAmount() - Bloodhound.mc.player.getZ();
                String absentPlayerText = site.getCopyOfClueJoin().isEmpty() ? "" : " \u00b7 " + String.join((CharSequence)", ", site.getCopyOfClueJoin());
                this.alertRate.record(absentPlayerValue);
                this.sendChatMessage("Base \u00a7a" + site.getConfidenceScore() + "%\u00a7r \u00b7 " + Places.getFormat(Math.sqrt(absentPlayerFactor * absentPlayerFactor + x * x)) + " " + Places.formatTexts(absentPlayerFactor, x) + " \u00b7 \u00a7f" + Places.formatText(site.getJoinAmount(), site.getAmount(), site.getClueJoinAmount()) + "\u00a7r" + absentPlayerText);
                if (this.alertModeSetting.getCurrentIndex() != 0 || absentPlayerFlag) continue;
                PingSoundPlayer.playPingSound();
                absentPlayerFlag = true;
            }
        } else {
            for (Site getFlagItem : this.currentSiteBook.getFlag(Bloodhound.mc.player.getX(), Bloodhound.mc.player.getZ(), this.getSureBaseThreshold(), 320)) {
                getFlagItem.updateFlag();
            }
        }
    }

    public List<Site> getTopSites() {
        return this.topSites;
    }

    @Override
    protected void onEnable() {
        this.entitySweep.reset();
        this.alertRate.clear();
        this.blockSensor.updateHashClear();
        this.packetSensor.updateAtomicConcurrent();
        this.bloodhoundCard.updateSmoothTime();
        this.tickCount = 0;
        this.currentServerKey = null;
        this.lastHuntModeIndex = 0;
        this.awaitingFirstServerKey = mc != null && Bloodhound.mc.world != null;
        this.lastConnection = null;
        this.entitySensor.update();
        this.statusCardText = IDLE_STATUS_TEXT;
        this.huntStatusText = "";
        this.lastDirectionText = null;
        this.statusTone = ScissorTgtHandler.Tone.IDLE;
        this.baseCount = 0;
        this.bestBaseConfidence = 0;
        this.statusSignature = Long.MIN_VALUE;
    }

    public int getSureBaseThreshold() {
        return 55;
    }

    public void renderStatusCard(DrawContext context) {
        if (context != null && Bloodhound.mc.player != null && !Bloodhound.mc.options.hudHidden && this.showStatusCard.isEnabled()) {
            this.bloodhoundCard.renderScaledWidth(context, this.statusTone, this.statusCardText, this.baseCount, this.bestBaseConfidence, this.blockSensor.getSensorValue(), null);
        }
    }

    private void syncHuntMode(long huntStoppedValue) {
        int currentIndex = this.huntModeSetting.getCurrentIndex();
        if (currentIndex != this.lastHuntModeIndex) {
            this.lastHuntModeIndex = currentIndex;
            if (currentIndex == 0) {
                this.huntDriver.handleModeSite("Hunt stopped.");
            } else {
                this.huntDriver.handleElytraRtp(HuntDriver.Mode.values()[currentIndex], mc, this.getScanChunkRadius(), huntStoppedValue);
            }
        }
        this.huntDriver.handleHealthHunt(mc, huntStoppedValue);
        if (this.lastHuntModeIndex != 0 && this.huntDriver.getMode() == HuntDriver.Mode.OFF) {
            this.lastHuntModeIndex = 0;
            this.huntModeSetting.handle("Off");
        }
    }

    @Override
    protected void onDisable() {
        this.huntDriver.handleModeSite(this.huntDriver.getMode() == HuntDriver.Mode.OFF ? null : "Hunt stopped.");
        this.lastHuntModeIndex = 0;
        if (this.huntModeSetting.getCurrentIndex() != 0) {
            this.huntModeSetting.handle("Off");
        }
        this.packetSensor.updateAtomicConcurrent();
        this.topSites = List.of();
        if (this.savePending) {
            this.savePending = false;
            ModuleConfigAutosave.updateFlag2();
        }
    }

    public int getMinDisplayConfidence() {
        return 40;
    }

    private void toggleOwnBase() {
        if (Bloodhound.mc.player == null || Bloodhound.mc.world == null) {
            return;
        }
        String world = this.getServerWorldKey();
        boolean added = this.ownBases.toggle(world, Bloodhound.mc.player.getBlockX(), Bloodhound.mc.player.getBlockY(), Bloodhound.mc.player.getBlockZ());
        this.topSites = List.of();
        ModuleConfigAutosave.updateFlag2();
        this.sendChatMessage(added ? "Marked this area as your base." : "Removed the nearby base mark.");
    }

    private void clearAllFinds() {
        this.currentSiteBook.update();
        ModuleConfigAutosave.updateFlag2();
        this.blockSensor.updateHashClear();
        this.topSites = List.of();
        this.sendChatMessage("Forgot every find in this world.");
    }

    private void updateSavePending(long timeMillis) {
        for (Site site : this.currentSiteBook.getValues()) {
            if (!site.canFlagMax(40)) continue;
            this.savePending = true;
        }
        if (this.savePending && timeMillis - this.lastSaveRequestMillis >= 30000L) {
            this.savePending = false;
            this.lastSaveRequestMillis = timeMillis;
            ModuleConfigAutosave.updateFlag2();
        }
    }

    public static void onOwnBlockInteraction(BlockPos pos) {
        Bloodhound active = singleton;
        if (active != null && active.isEnabled() && pos != null) {
            active.packetSensor.recordOwnInteraction(pos, System.currentTimeMillis());
        }
    }

    public static void onBlockStateChanged(BlockPos pos2, BlockState state, BlockState blockState) {
        Bloodhound singleton2 = singleton;
        if (singleton2 != null && singleton2.isEnabled()) {
            if (Bloodhound.mc.world != null && Bloodhound.mc.player != null) {
                long now = System.currentTimeMillis();
                boolean synthetic = singleton2.blockSensor.isSyntheticChunk(pos2.getX() >> 4, pos2.getZ() >> 4, now);
                singleton2.packetSensor.recordBlockTransition(Bloodhound.mc.world, Bloodhound.mc.player, pos2, state, blockState, synthetic, now);
            }
            singleton2.blockSensor.onBlockChanged(pos2, state, blockState);
        }
    }

    @Override
    protected void onPacketReceive(AutoVanish autoVanish) {
        GameMessageS2CPacket gameMessageS2CPacket;
        this.packetSensor.handleEventIds(autoVanish.packet);
        Packet<?> packet = autoVanish.packet;
        if (packet instanceof GameMessageS2CPacket && (gameMessageS2CPacket = (GameMessageS2CPacket)packet).content() != null) {
            this.huntDriver.handleConcurrentQueue(gameMessageS2CPacket.content().getString());
        } else {
            OverlayMessageS2CPacket overlayMessageS2CPacket;
            packet = autoVanish.packet;
            if (packet instanceof OverlayMessageS2CPacket && (overlayMessageS2CPacket = (OverlayMessageS2CPacket)packet).text() != null) {
                this.huntDriver.handleConcurrentQueue(overlayMessageS2CPacket.text().getString());
            }
        }
    }

    @Override
    protected void onSwordBot(SwordBot swordBot) {
        if (swordBot.getValue() == 1 && Bloodhound.mc.player != null && Bloodhound.mc.currentScreen == null && this.flyToBestKeybind.isBoundTo(swordBot.getKey())) {
            List<Site> forgotSniffingItems = this.topSites;
            if (forgotSniffingItems.isEmpty()) {
                this.sendChatMessage("No base to fly to yet.");
            } else {
                Site site;
                if (this.huntDriver.getMode() != HuntDriver.Mode.OFF) {
                    this.huntDriver.handleModeSite(null);
                    this.lastHuntModeIndex = 0;
                    this.huntModeSetting.handle("Off");
                    this.sendChatMessage("Hunt stopped.");
                }
                if (HuntDriver.canDestinationPlayer(mc, (site = forgotSniffingItems.get(0)).getJoinAmount(), site.getClueJoinAmount())) {
                    this.sendChatMessage("Flying to the best base (" + site.getConfidenceScore() + "%) at " + Places.formatText(site.getJoinAmount(), site.getAmount(), site.getClueJoinAmount()) + ".");
                } else {
                    this.sendChatMessage("The Elytra Pilot could not start. You need an elytra and rockets.");
                }
            }
        }
    }

    private String getLocalServerKey() {
        try {
            if (mc.getServer() != null) {
                return "local:" + mc.getServer().getSaveProperties().getLevelName();
            }
        } catch (Throwable throwable) {
            // empty catch block
        }
        return "local";
    }

    @Override
    public void loadExtraData(JsonElement json) {
        if (json != null && json.isJsonObject()) {
            JsonObject asJsonObject = json.getAsJsonObject();
            this.ownBases.load(asJsonObject.get("ownBases"));
            if (asJsonObject.has(JSON_BASES_KEY) && asJsonObject.get(JSON_BASES_KEY).isJsonObject()) {
                long currentMillis = System.currentTimeMillis();
                ArrayList<Map.Entry> arrayList = new ArrayList<Map.Entry>();
                for (Map.Entry entry : asJsonObject.getAsJsonObject(JSON_BASES_KEY).entrySet()) {
                    if (!((JsonElement)entry.getValue()).isJsonArray()) continue;
                    arrayList.add(entry);
                    if (arrayList.size() < 24) continue;
                    break;
                }
                Collections.reverse(arrayList);
                for (Map.Entry entry2 : arrayList) {
                    SiteBook ifAbsent = this.siteBooksByServer.computeIfAbsent((String)entry2.getKey(), iIiText -> new SiteBook());
                    int iIiCounter = 0;
                    for (JsonElement jsonElement : ((JsonElement)entry2.getValue()).getAsJsonArray()) {
                        if (iIiCounter++ >= 96) break;
                        try {
                            JsonArray asJsonArray = jsonElement.getAsJsonArray();
                            String iIiText2 = asJsonArray.size() > 4 ? asJsonArray.get(4).getAsString() : "";
                            ifAbsent.handleMinRemembered(asJsonArray.get(0).getAsInt(), asJsonArray.get(1).getAsInt(), asJsonArray.get(2).getAsInt(), asJsonArray.get(3).getAsInt(), iIiText2.isBlank() ? List.of() : List.of(iIiText2.split(Pattern.quote("|"))), asJsonArray.size() > 5 ? asJsonArray.get(5).getAsLong() : currentMillis, currentMillis);
                        } catch (Throwable throwable) {}
                    }
                    ifAbsent.handleTimeFlag(currentMillis, 0.0, 0.0);
                }
            }
        }
    }

    @Override
    public JsonElement saveExtraData() {
        JsonObject ownBaseJson;
        JsonObject jsonObject = new JsonObject();
        int iIiCounter = 0;
        ArrayList<Map.Entry<String, SiteBook>> arrayList = new ArrayList<Map.Entry<String, SiteBook>>(this.siteBooksByServer.entrySet());
        Collections.reverse(arrayList);
        arrayList.sort((entry, entry2) -> Boolean.compare(!((String)entry.getKey()).equals(this.currentServerKey), !((String)entry2.getKey()).equals(this.currentServerKey)));
        for (Map.Entry<String, SiteBook> arrayItem : arrayList) {
            JsonArray jsonArray = new JsonArray();
            for (Site site : arrayItem.getValue().getItems(40, 96)) {
                int iIiLimit = Math.min(site.getConfidenceScore(), Math.max(site.getClueJoinValue(), site.getMax()));
                if (iIiLimit < 40) continue;
                JsonArray jsonArray2 = new JsonArray();
                jsonArray2.add((Number)((int)Math.round(site.getJoinAmount())));
                jsonArray2.add((Number)((int)Math.round(site.getAmount())));
                jsonArray2.add((Number)((int)Math.round(site.getClueJoinAmount())));
                jsonArray2.add((Number)iIiLimit);
                jsonArray2.add(String.join((CharSequence)"|", site.getCopyOf()));
                jsonArray2.add((Number)site.getMin());
                jsonArray.add((JsonElement)jsonArray2);
            }
            if (jsonArray.isEmpty()) continue;
            if (++iIiCounter > 24) break;
            jsonObject.add(arrayItem.getKey(), (JsonElement)jsonArray);
        }
        JsonObject jsonObject2 = new JsonObject();
        if (!jsonObject.isEmpty()) {
            jsonObject2.add(JSON_BASES_KEY, (JsonElement)jsonObject);
        }
        if (!(ownBaseJson = this.ownBases.save()).isEmpty()) {
            jsonObject2.add("ownBases", (JsonElement)ownBaseJson);
        }
        return jsonObject2.isEmpty() ? null : jsonObject2;
    }

    public Bloodhound() {
        super("Bloodhound", IconsPngType.DONUTSMP);
        this.showPins = new BooleanSetting("Show Pins", "Glowing beams and labels on every base it finds.", true);
        this.showTracers = new BooleanSetting("Show Tracers", "Lines from your crosshair to the 3 best bases.", true);
        this.showStatusCard = new BooleanSetting("Status Card", "A small card at the top of the screen with the best find.", true);
        this.alertModeSetting = new EnumSetting("Alerts", "Tell you in chat (and with a ping) when it finds a new base.", "Chat + Sound", "Chat + Sound", "Chat", "Off");
        this.huntModeSetting = new EnumSetting("Hunt", "Let it search by itself. RTP jumps around with /rtp, Elytra flies a growing spiral with the Elytra Pilot.", "Off", "Off", "RTP", "Elytra");
        this.rtpRegionSetting = new EnumSetting("RTP Region", "Which /rtp region the RTP hunt uses. Random switches between them.", "Random", RtpRegions.RANDOM_REGION_ITEMS.toArray(new String[0]));
        this.stopWhenFoundSetting = new BooleanSetting("Stop When Found", "Stop hunting when it finds a sure base. The elytra hunt then flies you to it.", true);
        this.flyToBestKeybind = new KeybindSetting("Fly To Best", "Press to fly to the best base with the Elytra Pilot.");
        this.clearFindsButton = new ButtonBase("Clear Finds", "Forget every base found so far in this world.", "Clear", this::clearAllFinds);
        this.markOwnBaseButton = new ButtonBase("Mark My Base", "Mark or unmark this area to exclude it from Bloodhound results.", "Mark", this::toggleOwnBase);
        this.blockSensor = new BlockSensor();
        this.entitySensor = new EntitySensor();
        this.packetSensor = new PacketSensor();
        this.bloodhoundRender = new BloodhoundRender();
        this.bloodhoundCard = new BloodhoundCard();
        this.siteBooksByServer = new LinkedHashMap<String, SiteBook>(16, 0.75f, true);
        this.currentSiteBook = new SiteBook();
        this.topSites = List.of();
        this.statusTone = ScissorTgtHandler.Tone.IDLE;
        this.statusSignature = Long.MIN_VALUE;
        this.huntDriver = new HuntDriver(new HuntDriver.Host(){

            @Override
            public boolean shouldStopWhenFound() {
                return Bloodhound.this.stopWhenFoundSetting.isEnabled();
            }

            @Override
            public SiteBook getSiteBook() {
                return Bloodhound.this.currentSiteBook;
            }

            @Override
            public void sendChatMessage(String bloodhoundText) {
                Bloodhound.this.sendChatMessage(bloodhoundText);
            }

            @Override
            public String getRtpRegionName() {
                return Bloodhound.this.rtpRegionSetting.getCurrentOption();
            }

            @Override
            public boolean isBlockSensorSettled(long sensorBloodhoundValue) {
                if (Module.mc.world != null && Module.mc.player != null && Module.mc.world.getRegistryKey() == World.OVERWORLD && Module.mc.player.getY() >= 0.0 && Bloodhound.this.blockSensor.hiddenTerrainRatio(Module.mc.player.getBlockX() >> 4, Module.mc.player.getBlockZ() >> 4, System.currentTimeMillis()) >= 0.7) {
                    return Bloodhound.this.entitySweep.settled(sensorBloodhoundValue, System.currentTimeMillis());
                }
                return Bloodhound.this.blockSensor.isScanDue(sensorBloodhoundValue);
            }

            @Override
            public int getSureBaseThreshold() {
                return Bloodhound.this.getSureBaseThreshold();
            }

            @Override
            public int getBlockSensorCount() {
                return Bloodhound.this.blockSensor.getMarkerThreadCount();
            }
        });
        this.addSettings(this.sensitivitySetting, this.findModeSetting, this.showPins, this.showTracers, this.showStatusCard, this.alertModeSetting, this.huntModeSetting, this.rtpRegionSetting, this.stopWhenFoundSetting, this.flyToBestKeybind, this.clearFindsButton, this.markOwnBaseButton);
        singleton = this;
    }

    @Override
    protected void onRender3D(QueueCommand queueCommand) {
        if (this.showPins.isEnabled() || this.showTracers.isEnabled()) {
            this.bloodhoundRender.handleCameraClamp(this.topSites, this.showPins.isEnabled(), this.showTracers.isEnabled());
        }
    }

    boolean isUndergroundOnly() {
        return this.findModeSetting.getCurrentIndex() == 0;
    }

    private int getScanChunkRadius() {
        int clampedViewDistance = Bloodhound.mc.options.getClampedViewDistance();
        try {
            AccessorClientPlayNetworkHandler accessorClientPlayNetworkHan;
            ClientPlayNetworkHandler clientPlayNetworkHandler = mc.getNetworkHandler();
            if (clientPlayNetworkHandler instanceof AccessorClientPlayNetworkHandler && (accessorClientPlayNetworkHan = (AccessorClientPlayNetworkHandler)clientPlayNetworkHandler).getChunkLoadDistance() > 0) {
                clampedViewDistance = accessorClientPlayNetworkHan.getChunkLoadDistance();
            }
        } catch (Throwable throwable) {
            // empty catch block
        }
        return Math.max(2, Math.min(16, clampedViewDistance));
    }

    public SiteBook getCurrentSiteBook() {
        return this.currentSiteBook;
    }

    private void sendChatMessage(String messageLiteralText) {
        if (Bloodhound.mc.player != null) {
            Bloodhound.mc.player.sendMessage((Text)Text.literal((String)(CHAT_PREFIX + messageLiteralText)), false);
        }
    }

    @Override
    protected void onRender2D(TickProgress tickProgress) {
        if (Bloodhound.mc.player != null && !Bloodhound.mc.options.hudHidden) {
            if (this.showPins.isEnabled()) {
                this.bloodhoundRender.renderScaledWindow(tickProgress.drawContext, this.topSites);
            }
            if (Bloodhound.mc.currentScreen == null) {
                this.renderStatusCard(tickProgress.drawContext);
            }
        }
    }

    private String getServerWorldKey() {
        ServerInfo currentServerEntry = mc.getCurrentServerEntry();
        String registryServerText = currentServerEntry != null ? currentServerEntry.address : this.getLocalServerKey();
        return registryServerText + "|" + String.valueOf(Bloodhound.mc.world.getRegistryKey().getValue());
    }

    public boolean isMarkedOwnBaseAt(ClientWorld world, int x, int y, int z) {
        if (world == null || world != Bloodhound.mc.world) {
            return false;
        }
        try {
            return this.ownBases.contains(this.getServerWorldKey(), x, y, z);
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public long ownBaseRevision() {
        return this.ownBases.revision();
    }

    @Override
    protected void onReset() {
        if (Bloodhound.mc.world != null && Bloodhound.mc.player != null) {
            ClientConnection connection = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getConnection();
            boolean iIiFlag = this.lastConnection != null && connection != this.lastConnection;
            this.lastConnection = connection;
            boolean iIiFlag2 = this.lastWorld != null && Bloodhound.mc.world != this.lastWorld;
            this.lastWorld = Bloodhound.mc.world;
            String sniffingBasesText = this.getServerWorldKey();
            if (!sniffingBasesText.equals(this.currentServerKey) || iIiFlag) {
                boolean noSniffingbasestext = this.currentServerKey == null;
                this.currentServerKey = sniffingBasesText;
                if (!noSniffingbasestext || !this.awaitingFirstServerKey || iIiFlag) {
                    this.huntDriver.handleModeSite(null);
                    this.lastHuntModeIndex = 0;
                    if (this.huntModeSetting.getCurrentIndex() != 0) {
                        this.huntModeSetting.handle("Off");
                    }
                }
                this.awaitingFirstServerKey = false;
                this.alertRate.clear();
                this.currentSiteBook = this.siteBooksByServer.computeIfAbsent(sniffingBasesText, iIiText -> new SiteBook());
                this.blockSensor.updateHashClear();
                this.packetSensor.updateAtomicConcurrent();
                this.entitySensor.update();
                this.entitySweep.reset();
                this.topSites = List.of();
            } else if (iIiFlag2) {
                this.blockSensor.updateHashClear();
                this.packetSensor.updateAtomicConcurrent();
                this.entitySensor.update();
                this.entitySweep.reset();
            }
            String worldKey = this.currentServerKey;
            this.currentSiteBook.setExclusion(site -> this.ownBases.contains(worldKey, site.getJoinAmount(), site.getAmount(), site.getClueJoinAmount()));
            this.currentSiteBook.setClassificationSensitivity(this.sensitivitySetting.getValue());
            long currentMillis = System.currentTimeMillis();
            int iIiValue = Bloodhound.mc.player.getBlockX() >> 4;
            int iIiValue2 = Bloodhound.mc.player.getBlockZ() >> 4;
            this.blockSensor.configureScan(Bloodhound.mc.world, iIiValue, iIiValue2, this.getScanChunkRadius(), this.currentSiteBook, this.sensitivitySetting.getValue(), this.isUndergroundOnly(), currentMillis);
            this.packetSensor.setUndergroundOnly(this.isUndergroundOnly());
            this.packetSensor.handleProfilePlayers(Bloodhound.mc.world, Bloodhound.mc.player, this.currentSiteBook, currentMillis);
            ++this.tickCount;
            this.syncHuntMode(currentMillis);
            if (this.tickCount % 20 == 0) {
                this.entitySensor.handleFarmLeashed(Bloodhound.mc.world, Bloodhound.mc.player, this.currentSiteBook, Bloodhound.mc.world.getRegistryKey() == World.END, this.isUndergroundOnly(), currentMillis);
                this.entitySweep.observe(this.tickCount, this.entitySensor.getSweepCount(), currentMillis);
            }
            if (this.tickCount % 10 == 0) {
                this.currentSiteBook.handleTimeFlag(currentMillis, Bloodhound.mc.player.getX(), Bloodhound.mc.player.getZ());
                this.topSites = this.currentSiteBook.getFlagAmount(Bloodhound.mc.player.getX(), Bloodhound.mc.player.getZ(), this.getMinDisplayConfidence(), 8, Math.max(1024.0, (double)this.getScanChunkRadius() * 32.0), 2, this.isUndergroundOnly() && Bloodhound.mc.world.getRegistryKey() == World.OVERWORLD ? 0 : Integer.MAX_VALUE);
                this.announceNewBases(currentMillis);
                this.updateSavePending(currentMillis);
            }
            if (this.showStatusCard.isEnabled()) {
                this.updateStatusCardText();
            }
        }
    }

    private void updateStatusCardText() {
        List<Site> forgotSniffingItems = this.topSites;
        Site site = forgotSniffingItems.isEmpty() ? null : forgotSniffingItems.get(0);
        this.baseCount = forgotSniffingItems.size();
        this.bestBaseConfidence = site == null ? 0 : site.getConfidenceScore();
        double sniffingBasesFactor = site == null ? 0.0 : site.getJoinAmount() - Bloodhound.mc.player.getX();
        double x = site == null ? 0.0 : site.getClueJoinAmount() - Bloodhound.mc.player.getZ();
        double distance = Math.sqrt(sniffingBasesFactor * sniffingBasesFactor + x * x);
        boolean sniffingBasesFlag = site != null && site.getMax() >= this.getSureBaseThreshold();
        String sniffingBasesText = this.huntDriver.getTurningLandText();
        if (!this.huntDriver.isPhaseDone() || sniffingBasesText.isEmpty() || sniffingBasesFlag && distance <= 320.0) {
            this.huntStatusText = "";
            if (site == null) {
                this.statusCardText = IDLE_STATUS_TEXT;
                this.statusSignature = Long.MIN_VALUE;
                this.statusTone = ScissorTgtHandler.Tone.IDLE;
            } else {
                String formatTexts = Places.formatTexts(sniffingBasesFactor, x);
                long sniffingBasesTime = (long)site.getConfidenceScore() << 32 | (distance < 1000.0 ? Math.round(distance) : 1000000L + Math.round(distance / 100.0));
                if (sniffingBasesTime != this.statusSignature || !formatTexts.equals(this.lastDirectionText)) {
                    this.statusSignature = sniffingBasesTime;
                    this.lastDirectionText = formatTexts;
                    this.statusCardText = "Base " + site.getConfidenceScore() + "% \u00b7 " + Places.getFormat(distance) + " " + formatTexts;
                }
                this.statusTone = sniffingBasesFlag ? ScissorTgtHandler.Tone.ACTIVE : ScissorTgtHandler.Tone.PAUSED;
            }
        } else {
            if (!sniffingBasesText.equals(this.huntStatusText)) {
                this.huntStatusText = sniffingBasesText;
                this.statusCardText = "Hunting \u00b7 " + sniffingBasesText;
            }
            this.statusSignature = Long.MIN_VALUE;
            this.statusTone = ScissorTgtHandler.Tone.ACTIVE;
        }
    }
}

