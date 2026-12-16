/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.categories.misc;

import dev.koth.engine.categories.donutsmp.StaffList;
import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.AcBanner;
import dev.koth.engine.utils.AcPulse;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.DonutRegions;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.KothLines;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.BundlePacket;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.common.CommonPingS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.world.World;

public class ACAlert
extends Module {
    private boolean anticheatBackFlag;
    private final BooleanSetting booleanBase;
    static final String ANTICHEAT_BACK = "Anticheat Back On";
    private final BooleanSetting chatToo;
    private final BooleanSetting backOnAlert = new BooleanSetting("Back On Alert", "Also pop a toast when the anticheat comes back", true);
    static final String ANTICHEAT = "Anticheat Off";
    private final AcPulse acPulse;
    private final Map<String, AcPulse.State> chatSoundMap;
    static final String ANTICHEAT_ON_LABEL = "Anticheat On";

    public ACAlert() {
        super("ACAlert", IconsPngType.MISC);
        this.booleanBase = new BooleanSetting("Sound", "Play a soft sound with each toast", true);
        this.chatToo = new BooleanSetting("Chat Too", "Also post each message in chat", false);
        this.acPulse = new AcPulse();
        this.chatSoundMap = new HashMap<String, AcPulse.State>();
        this.addSettings(this.backOnAlert, this.booleanBase, this.chatToo);
    }

    @Override
    protected void onReset() {
        AcPulse.Change atomicInteger;
        if (ACAlert.mc.player != null && ACAlert.mc.world != null && !mc.isInSingleplayer() && (atomicInteger = this.acPulse.getAtomicInteger()) != AcPulse.Change.NONE) {
            String formatSmpDonut = this.formatSmpDonut();
            AcPulse.State put = this.chatSoundMap.put(formatSmpDonut, this.acPulse.getState());
            boolean anticheatBackFlag = this.anticheatBackFlag;
            this.anticheatBackFlag = false;
            if (atomicInteger == AcPulse.Change.WENT_OFF) {
                if (put != AcPulse.State.OFF) {
                    this.handlePlayMessage(true, ANTICHEAT, formatSmpDonut, KothLines.formatWatchingAct());
                }
            } else if (put == AcPulse.State.OFF) {
                if (this.backOnAlert.isEnabled()) {
                    this.handlePlayMessage(false, ANTICHEAT_BACK, formatSmpDonut, KothLines.formatWatchingLegit());
                }
            } else if (anticheatBackFlag) {
                this.handlePlayMessage(false, ANTICHEAT_ON_LABEL, formatSmpDonut, KothLines.formatBusinessWatching());
            }
        }
    }

    @Override
    protected void onEnable() {
        this.acPulse.updateAtomic();
        this.chatSoundMap.clear();
        this.anticheatBackFlag = true;
    }

    @Override
    protected void onDisable() {
        AcBanner.updatePollDeque();
    }

    @Override
    protected void onPacketReceive(AutoVanish autoVanish) {
        Packet<?> packet = autoVanish.packet;
        if (packet instanceof BundlePacket) {
            BundlePacket bundlePacket = (BundlePacket)packet;
            for (Packet packet2 : (Iterable<Packet>)(Object)(bundlePacket.getPackets())) {
                this.handlePulse(packet2);
            }
        } else {
            this.handlePulse(autoVanish.packet);
        }
    }

    private String formatSmpDonut() {
        String formatSmpDonut;
        ClientWorld world = ACAlert.mc.world;
        boolean donutsmpAddress = StaffList.isDonutsmpAddress();
        formatSmpDonut = World.NETHER.equals(world.getRegistryKey()) ? "Nether" : (World.END.equals(world.getRegistryKey()) ? "The End" : null);
        if (donutsmpAddress) {
            if (formatSmpDonut != null) {
                return formatSmpDonut;
            }
            String formatAsiaTexts = DonutRegions.formatAsiaTexts(ACAlert.mc.player.getX(), ACAlert.mc.player.getZ());
            return formatAsiaTexts == null ? "DonutSMP" : formatAsiaTexts;
        }
        ServerInfo currentServerEntry = mc.getCurrentServerEntry();
        String smpDonutText = currentServerEntry == null ? "this server" : (currentServerEntry.address != null && !currentServerEntry.address.isBlank() ? currentServerEntry.address.trim() : currentServerEntry.name);
        return formatSmpDonut == null ? smpDonutText : smpDonutText + " " + formatSmpDonut;
    }

    private void handlePlayMessage(boolean playMessageFlag, String playMessageText, String playMessageText2, String playMessageText3) {
        AcBanner.handleDequeArray(new AcBanner.Card(playMessageText, playMessageText2, playMessageText3, playMessageFlag));
        if (this.booleanBase.isEnabled()) {
            mc.getSoundManager().play((SoundInstance)PositionedSoundInstance.ui((SoundEvent)SoundEvents.UI_TOAST_IN, (float)(playMessageFlag ? 1.15f : 0.8f), (float)1.0f));
        }
        if (this.chatToo.isEnabled() && ACAlert.mc.player != null) {
            ACAlert.mc.player.sendMessage((Text)Text.literal((String)((playMessageFlag ? "\u00a7a" : "\u00a7c") + playMessageText + " \u00a77" + playMessageText2 + " \u00a7f" + playMessageText3)), false);
        }
    }

    private void handlePulse(Packet<?> packet) {
        if (packet instanceof CommonPingS2CPacket) {
            this.acPulse.updateAtomicInteger();
        } else if (packet instanceof WorldTimeUpdateS2CPacket) {
            this.acPulse.updateAtomicIntegerAtomicIntegerAtomicBoolean();
        } else if (packet instanceof GameJoinS2CPacket || packet instanceof PlayerRespawnS2CPacket) {
            this.acPulse.updateAtomic();
        }
    }
}

