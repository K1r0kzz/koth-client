/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.categories.donutsmp;

import com.mojang.brigadier.suggestion.Suggestion;
import dev.koth.engine.categories.misc.NameProtect;
import dev.koth.engine.core.Module;
import dev.koth.engine.gui.DisabledEnabled;
import dev.koth.engine.utils.AutoVanish;
import dev.koth.engine.utils.EvidenceAccumulator;
import dev.koth.engine.utils.IconsPngType;
import dev.koth.engine.utils.StaffPresenceTracker;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.RequestCommandCompletionsC2SPacket;
import net.minecraft.network.packet.s2c.play.CommandSuggestionsS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.text.TextContent;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Position;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

public final class AntiVanish
extends Module {
    private volatile List<String> commandTargetableNames;
    private Object lastSeenWorld;
    private final StaffPresenceTracker rosterTimeline = new StaffPresenceTracker();
    private int nextCompletionRequestId = 41000;
    private final Map<String, Long> lastReportTimes;
    private final ConcurrentLinkedQueue<Input> pendingInputs;
    private final EvidenceAccumulator evidenceAccumulator = new EvidenceAccumulator();
    private final Set<Integer> pendingCompletionIds;
    private final Deque<ChatLine> recentChatLines;
    private int scanTickCounter;

    private static long getTimeMillis() {
        return System.currentTimeMillis();
    }

    private boolean hasRecentLeaveMessageFor(String anyMatchText) {
        if (anyMatchText == null) {
            return false;
        }
        String lowerCase = anyMatchText.toLowerCase(Locale.ROOT);
        long timeMillis = AntiVanish.getTimeMillis();
        return this.recentChatLines.stream().anyMatch(line -> timeMillis - line.timeMs < 8000L && line.text.toLowerCase(Locale.ROOT).contains(lowerCase) && (line.text.toLowerCase(Locale.ROOT).contains("left") || line.text.toLowerCase(Locale.ROOT).contains("quit") || line.text.toLowerCase(Locale.ROOT).contains("disconnect")));
    }

    private void checkInvisibleStaffMetadata(int invisibleUuidValue) {
        PlayerEntity playerEntity;
        Entity entity = AntiVanish.mc.world.getEntityById(invisibleUuidValue);
        if (entity instanceof PlayerEntity && (playerEntity = (PlayerEntity)entity) != AntiVanish.mc.player && playerEntity.isInvisible() && playerEntity.squaredDistanceTo((Entity)AntiVanish.mc.player) <= 4096.0 && this.rosterTimeline.isStaff(playerEntity.getUuid())) {
            this.reportVanishEvidence(playerEntity.getUuid(), this.rosterTimeline.getKnownName(playerEntity.getUuid()), EvidenceAccumulator.Clue.INVISIBLE_BODY, "Invisible state confirmed by metadata");
        }
    }

    private boolean isExplainedByNearbyEntity(Vec3d vec) {
        if (vec != null && !(vec.squaredDistanceTo(AntiVanish.mc.player.getEntityPos()) > 4096.0)) {
            for (Entity entity : AntiVanish.mc.world.getEntities()) {
                PlayerEntity playerEntity;
                if (entity == AntiVanish.mc.player) continue;
                if (entity instanceof PlayerEntity && !(playerEntity = (PlayerEntity)entity).isInvisible() && entity.getEntityPos().squaredDistanceTo(vec) <= 16.0) {
                    return true;
                }
                if (!(entity instanceof ProjectileEntity) || !(entity.getEntityPos().squaredDistanceTo(vec) <= 16.0)) continue;
                return true;
            }
            return false;
        }
        return true;
    }

    @Override
    protected void onDisable() {
        this.resetState();
    }

    private void reportVanishEvidence(UUID uuid, String vanishAntiText, EvidenceAccumulator.Clue clue, String vanishAntiText2) {
        EvidenceAccumulator.Decision nearbyText = this.evidenceAccumulator.addEvidence(uuid, vanishAntiText, clue, vanishAntiText2, AntiVanish.getTimeMillis());
        if (nearbyText.alert()) {
            String substring = NameProtect.getSubstring(nearbyText.subject());
            String substringText = substring + " - " + nearbyText.detail() + " (confidence " + nearbyText.score() + ")";
            AntiVanish.mc.player.sendMessage((Text)Text.literal((String)("\u00a78[\u00a7cAntiVanish\u00a78] \u00a7f" + substringText)), false);
            DisabledEnabled.getInstance().handleDisabledEnabled("AntiVanish", substringText, false);
            mc.getSoundManager().play((SoundInstance)PositionedSoundInstance.ui((SoundEvent)SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, (float)1.0f, (float)1.0f));
        }
    }

    private static boolean isInteractableBlockSound(String leverFenceText) {
        String lowerCase = AntiVanish.stripNamespaceToLowerCase(leverFenceText);
        return !(!lowerCase.contains("chest") && !lowerCase.contains("barrel") && !lowerCase.contains("shulker_box") && !lowerCase.contains("door") && !lowerCase.contains("fence_gate") && !lowerCase.contains("button") && !lowerCase.contains("lever") || !lowerCase.contains("open") && !lowerCase.contains("close") && !lowerCase.contains("click") && !lowerCase.contains("locked"));
    }

    private UUID getLeftPlayerUuid(Text text2) {
        TranslatableTextContent translatableTextContent;
        TextContent textContent;
        if (text2 != null && (textContent = text2.getContent()) instanceof TranslatableTextContent && "multiplayer.player.left".equals((translatableTextContent = (TranslatableTextContent)textContent).getKey()) && translatableTextContent.getArgs().length != 0) {
            String string;
            Object obj = translatableTextContent.getArgs()[0];
            if (obj instanceof Text) {
                Text text3 = (Text)obj;
                string = text3.getString();
            } else {
                string = String.valueOf(obj);
            }
            String multiplayerLeftText = string;
            return this.rosterTimeline.findIdByName(multiplayerLeftText);
        }
        return null;
    }

    private void checkUnexplainedSound(Vec3d vec, String unexplainedSoundText) {
        if (AntiVanish.isInteractableBlockSound(unexplainedSoundText) && !this.isExplainedByNearbyEntity(vec)) {
            String formatEntityPos = this.formatRelativePosition(vec);
            this.reportThrottledEvidence("sound:" + formatEntityPos + AntiVanish.stripNamespaceToLowerCase(unexplainedSoundText), null, formatEntityPos, EvidenceAccumulator.Clue.WORLD_SOUND, "Unexplained interaction sound", 4000L);
        }
    }

    private static String stripNamespaceToLowerCase(String lowerCaseText) {
        if (lowerCaseText == null) {
            return "unknown";
        }
        int indexOf = lowerCaseText.indexOf(58);
        return (indexOf < 0 ? lowerCaseText : lowerCaseText.substring(indexOf + 1)).toLowerCase(Locale.ROOT);
    }

    private static String getSoundIdString(SoundEvent soundEvent) {
        return soundEvent != null && soundEvent.id() != null ? soundEvent.id().toString() : "";
    }

    private void scanInvisibleStaffNearby() {
        for (PlayerEntity playerEntity : AntiVanish.mc.world.getPlayers()) {
            if (playerEntity == AntiVanish.mc.player || !playerEntity.isInvisible() || playerEntity.squaredDistanceTo((Entity)AntiVanish.mc.player) > 4096.0 || !this.rosterTimeline.isStaff(playerEntity.getUuid())) continue;
            this.reportVanishEvidence(playerEntity.getUuid(), this.rosterTimeline.getKnownName(playerEntity.getUuid()), EvidenceAccumulator.Clue.INVISIBLE_BODY, "Invisible staff body nearby");
        }
    }

    @Override
    protected void onReset() {
        if (AntiVanish.mc.player != null && AntiVanish.mc.world != null && mc.getNetworkHandler() != null) {
            if (this.lastSeenWorld != null && this.lastSeenWorld != AntiVanish.mc.world) {
                this.resetState();
            }
            this.lastSeenWorld = AntiVanish.mc.world;
            ++this.scanTickCounter;
            this.drainPendingInputs();
            if (this.scanTickCounter % 5 == 0) {
                this.checkRosterDepartures();
                this.scanInvisibleStaffNearby();
            }
            if (this.scanTickCounter % 120 == 0) {
                this.sendNameCompletionRequest();
            }
            this.checkCommandTargetableRoster();
            this.expireOldEntries();
        } else {
            this.resetState();
        }
    }

    private void addChatLine(String dequeText) {
        this.recentChatLines.addLast(new ChatLine(dequeText, AntiVanish.getTimeMillis()));
        while (this.recentChatLines.size() > 48) {
            this.recentChatLines.removeFirst();
        }
    }

   private boolean hasHeatSourceNearby(Vec3d vec, String smokeSmokerText) {
      if (!stripNamespaceToLowerCase(smokeSmokerText).contains("smoke")) {
         return false;
      } else {
         BlockPos floored = BlockPos.ofFloored(vec);

         for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
               for (int k = -2; k <= 2; k++) {
                  Identifier id = Registries.BLOCK.getId(mc.world.getBlockState(floored.add(i, j, k)).getBlock());
                  String lowerCase = stripNamespaceToLowerCase(id == null ? "" : id.toString());
                  if (lowerCase.contains("fire")
                     || lowerCase.contains("torch")
                     || lowerCase.contains("furnace")
                     || lowerCase.contains("smoker")
                     || lowerCase.contains("candle")) {
                     return true;
                  }
               }
            }
         }

         return false;
      }
   }

    private void checkSpectatorSwitch(UUID uuid, String spectatorSwitchedText) {
        if (uuid != null && this.rosterTimeline.isStaff(uuid) && GameMode.SPECTATOR.getId().equals(spectatorSwitchedText)) {
            this.reportVanishEvidence(uuid, this.rosterTimeline.getKnownName(uuid), EvidenceAccumulator.Clue.SPECTATOR_SWITCH, "Staff switched to spectator");
        }
    }

    public List<HudEntry> getHudEntries() {
        return this.evidenceAccumulator.getActiveDecisions(AntiVanish.getTimeMillis()).stream().limit(4L).map(decision -> new HudEntry(decision.subject(), decision.detail())).toList();
    }

    private void checkInvisibleStaffSound(int invisibleUuidValue, String invisibleUuidText) {
        PlayerEntity playerEntity;
        Entity entity;
        if (AntiVanish.isInteractableBlockSound(invisibleUuidText) && (entity = AntiVanish.mc.world.getEntityById(invisibleUuidValue)) instanceof PlayerEntity && (playerEntity = (PlayerEntity)entity) != AntiVanish.mc.player && playerEntity.isInvisible() && this.rosterTimeline.isStaff(playerEntity.getUuid())) {
            this.reportVanishEvidence(playerEntity.getUuid(), this.rosterTimeline.getKnownName(playerEntity.getUuid()), EvidenceAccumulator.Clue.ENTITY_SOUND, "Interaction sound from invisible staff");
        }
    }

    private void drainPendingInputs() {
        Input concurrentlinkedqueue;
        block9: for (int i = 0; i < 384 && (concurrentlinkedqueue = this.pendingInputs.poll()) != null; ++i) {
            switch (concurrentlinkedqueue.kind.ordinal()) {
                case 0: {
                    this.checkSpectatorSwitch(concurrentlinkedqueue.playerId, concurrentlinkedqueue.detail);
                    continue block9;
                }
                case 1: {
                    this.checkInvisibleStaffMetadata(concurrentlinkedqueue.entityId);
                    continue block9;
                }
                case 2: {
                    this.checkInvisibleStaffSound(concurrentlinkedqueue.entityId, concurrentlinkedqueue.detail);
                    continue block9;
                }
                case 3: {
                    this.checkUnexplainedSound(concurrentlinkedqueue.getPosition(), concurrentlinkedqueue.detail);
                    continue block9;
                }
                case 4: {
                    this.checkUnexplainedParticles(concurrentlinkedqueue.getPosition(), concurrentlinkedqueue.detail);
                    continue block9;
                }
                case 5: {
                    this.addChatLine(concurrentlinkedqueue.detail);
                    continue block9;
                }
                case 6: {
                    this.evidenceAccumulator.removePlayerCase(concurrentlinkedqueue.playerId);
                }
            }
        }
        while (this.pendingInputs.size() > 2048) {
            this.pendingInputs.poll();
        }
    }

    private void checkUnexplainedParticles(Vec3d vec, String unexplainedParticlesText) {
        if (AntiVanish.isPlayerLikeParticle(unexplainedParticlesText) && !this.isExplainedByNearbyEntity(vec) && !this.hasHeatSourceNearby(vec, unexplainedParticlesText)) {
            String formatEntityPos = this.formatRelativePosition(vec);
            this.reportThrottledEvidence("particle:" + formatEntityPos + AntiVanish.stripNamespaceToLowerCase(unexplainedParticlesText), null, formatEntityPos, EvidenceAccumulator.Clue.PARTICLE_TRACE, "Unexplained player-like particles", 4000L);
        }
    }

    @Override
    protected void onEnable() {
        this.resetState();
        this.checkRosterDepartures();
    }

    private void checkCommandTargetableRoster() {
        List<String> list = this.commandTargetableNames;
        if (list != null) {
            this.commandTargetableNames = null;
            Set<String> profileNetwork = this.rosterTimeline.getOnlinePlayerNames(mc);
            List<String> list2 = list.stream().filter(StaffPresenceTracker::isStaffName).filter(name -> !profileNetwork.contains(name.toLowerCase(Locale.ROOT))).filter(name -> !name.equalsIgnoreCase(AntiVanish.mc.player.getName().getString())).filter(name -> !this.hasRecentLeaveMessageFor((String)name)).toList();
            if (list2.size() <= 3) {
                for (String targetableRosterText : list2) {
                    this.reportVanishEvidence(this.rosterTimeline.findIdByName(targetableRosterText), targetableRosterText, EvidenceAccumulator.Clue.TARGETABLE_OFF_ROSTER, "Staff is command-targetable but not listed");
                }
            }
        }
    }

    private String formatRelativePosition(Vec3d vec) {
        String entityPosText;
        Vec3d entityPos = AntiVanish.mc.player.getEntityPos();
        double deltaX = vec.x - entityPos.x;
        double deltaY = vec.y - entityPos.y;
        double deltaZ = vec.z - entityPos.z;
        entityPosText = deltaZ < -1.0 ? "N" : (deltaZ > 1.0 ? "S" : "");
        String entityPosText2 = deltaX < -1.0 ? "W" : (deltaX > 1.0 ? "E" : "");
        return Math.round(Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ)) + "m " + entityPosText + entityPosText2;
    }

    private void expireOldEntries() {
        long timeMillis = AntiVanish.getTimeMillis();
        while (!this.recentChatLines.isEmpty() && timeMillis - this.recentChatLines.peekFirst().timeMs > 8000L) {
            this.recentChatLines.removeFirst();
        }
        this.lastReportTimes.entrySet().removeIf(timestamp -> timeMillis - (Long)timestamp.getValue() > 60000L);
        this.evidenceAccumulator.getActiveDecisions(timeMillis);
    }

    private void checkRosterDepartures() {
        long timeMillis = AntiVanish.getTimeMillis();
        for (StaffPresenceTracker.Departure departure : this.rosterTimeline.pollStaffDepartures(mc, timeMillis)) {
            if (!this.hasRecentLeaveMessageFor(departure.name())) {
                this.reportVanishEvidence(departure.id(), departure.name(), EvidenceAccumulator.Clue.ROSTER_LOSS, "Roster presence ended");
                continue;
            }
            this.evidenceAccumulator.removePlayerCase(departure.id());
        }
    }

    public AntiVanish() {
        super("AntiVanish", IconsPngType.DONUTSMP);
        this.pendingInputs = new ConcurrentLinkedQueue();
        this.pendingCompletionIds = ConcurrentHashMap.newKeySet();
        this.lastReportTimes = new HashMap<String, Long>();
        this.recentChatLines = new ArrayDeque<ChatLine>();
    }

    private void sendNameCompletionRequest() {
        int msgMinecraftValue = this.nextCompletionRequestId++;
        if (this.nextCompletionRequestId > 49000) {
            this.nextCompletionRequestId = 41000;
        }
        this.pendingCompletionIds.add(msgMinecraftValue);
        while (this.pendingCompletionIds.size() > 6) {
            this.pendingCompletionIds.remove(this.pendingCompletionIds.iterator().next());
        }
        try {
            mc.getNetworkHandler().sendPacket((Packet)new RequestCommandCompletionsC2SPacket(msgMinecraftValue, "minecraft:msg "));
        } catch (Throwable e) {
            this.pendingCompletionIds.remove(msgMinecraftValue);
        }
    }

    private void reportThrottledEvidence(String vanishText, UUID uuid, String vanishAntiText, EvidenceAccumulator.Clue clue, String vanishText3, long vanishValue) {
        long timeMillis = AntiVanish.getTimeMillis();
        if (timeMillis - this.lastReportTimes.getOrDefault(vanishText, 0L) >= vanishValue) {
            this.lastReportTimes.put(vanishText, timeMillis);
            this.reportVanishEvidence(uuid, vanishAntiText, clue, vanishText3);
        }
    }

    private static boolean isPlayerLikeParticle(String indicatorSmokeText) {
        String lowerCase = AntiVanish.stripNamespaceToLowerCase(indicatorSmokeText);
        return lowerCase.contains("crit") || lowerCase.contains("enchanted_hit") || lowerCase.contains("damage_indicator") || lowerCase.contains("smoke");
    }

    @Override
    protected void onPacketReceive(AutoVanish autoVanish) {
        PlayerListS2CPacket playerListS2CPacket;
        CommandSuggestionsS2CPacket commandSuggestionsS2CPacket;
        Packet<?> packet = autoVanish.packet;
        if (packet instanceof CommandSuggestionsS2CPacket && this.pendingCompletionIds.remove((commandSuggestionsS2CPacket = (CommandSuggestionsS2CPacket)packet).id())) {
            ArrayList<String> items = new ArrayList<String>();
            for (Suggestion suggestion : commandSuggestionsS2CPacket.getSuggestions().getList()) {
                String iiIText = suggestion.getText();
                if (iiIText == null || iiIText.isBlank()) continue;
                items.add(iiIText.trim());
            }
            this.commandTargetableNames = items;
            autoVanish.updateFlag();
        } else if (packet instanceof PlayerListS2CPacket && (playerListS2CPacket = (PlayerListS2CPacket)packet).getActions().contains(PlayerListS2CPacket.Action.UPDATE_GAME_MODE)) {
            playerListS2CPacket.getEntries().stream().filter(entry -> entry.gameMode() != null).forEach(entry -> this.pendingInputs.offer(Input.forPlayer(Kind.GAME_MODE, entry.profileId(), entry.gameMode().getId())));
        } else if (packet instanceof EntityTrackerUpdateS2CPacket) {
            EntityTrackerUpdateS2CPacket entityTrackerUpdateS2CPacket = (EntityTrackerUpdateS2CPacket)packet;
            this.pendingInputs.offer(Input.forEntity(Kind.ENTITY_METADATA, entityTrackerUpdateS2CPacket.id(), ""));
        } else if (packet instanceof PlaySoundFromEntityS2CPacket) {
            PlaySoundFromEntityS2CPacket playSoundFromEntityS2CPacket = (PlaySoundFromEntityS2CPacket)packet;
            this.pendingInputs.offer(Input.forEntity(Kind.ENTITY_SOUND, playSoundFromEntityS2CPacket.getEntityId(), AntiVanish.getSoundIdString((SoundEvent)playSoundFromEntityS2CPacket.getSound().value())));
        } else if (packet instanceof PlaySoundS2CPacket) {
            PlaySoundS2CPacket playSoundS2CPacket = (PlaySoundS2CPacket)packet;
            this.pendingInputs.offer(Input.atPosition(Kind.WORLD_SOUND, playSoundS2CPacket.getX(), playSoundS2CPacket.getY(), playSoundS2CPacket.getZ(), AntiVanish.getSoundIdString((SoundEvent)playSoundS2CPacket.getSound().value())));
        } else if (packet instanceof ParticleS2CPacket) {
            ParticleS2CPacket particleS2CPacket = (ParticleS2CPacket)packet;
            Identifier id = Registries.PARTICLE_TYPE.getId(particleS2CPacket.getParameters().getType());
            this.pendingInputs.offer(Input.atPosition(Kind.PARTICLE, particleS2CPacket.getX(), particleS2CPacket.getY(), particleS2CPacket.getZ(), id == null ? "" : id.toString()));
        } else if (packet instanceof GameMessageS2CPacket) {
            UUID multiplayerLeft;
            String detail;
            GameMessageS2CPacket gameMessageS2CPacket = (GameMessageS2CPacket)packet;
            String string = detail = gameMessageS2CPacket.content() == null ? "" : gameMessageS2CPacket.content().getString();
            if (!detail.isBlank()) {
                this.pendingInputs.offer(Input.ofText(Kind.CHAT, detail));
            }
            if ((multiplayerLeft = this.getLeftPlayerUuid(gameMessageS2CPacket.content())) != null) {
                this.pendingInputs.offer(Input.forPlayer(Kind.CONFIRMED_LEAVE, multiplayerLeft, ""));
            }
        }
    }

    private void resetState() {
        this.rosterTimeline.reset();
        this.evidenceAccumulator.clear();
        this.pendingInputs.clear();
        this.pendingCompletionIds.clear();
        this.lastReportTimes.clear();
        this.recentChatLines.clear();
        this.commandTargetableNames = null;
        this.lastSeenWorld = null;
        this.scanTickCounter = 0;
        this.nextCompletionRequestId = 41000;
    }

    private record ChatLine(String text, long timeMs) {
    }

    private record Input(Kind kind, UUID playerId, int entityId, double x, double y, double z, String detail) {
        static Input forEntity(Kind id, int kind, String detail) {
            return new Input(id, null, kind, 0.0, 0.0, 0.0, detail);
        }

        static Input forPlayer(Kind detail, UUID id, String kind) {
            return new Input(detail, id, -1, 0.0, 0.0, 0.0, kind);
        }

        static Input atPosition(Kind detail, double y, double kind, double x, String z) {
            return new Input(detail, null, -1, y, kind, x, z);
        }

        static Input ofText(Kind kind, String detail) {
            return new Input(kind, null, -1, 0.0, 0.0, 0.0, detail);
        }

        Vec3d getPosition() {
            return new Vec3d(this.x, this.y, this.z);
        }
    }

    private static enum Kind {
        GAME_MODE,
        ENTITY_METADATA,
        ENTITY_SOUND,
        WORLD_SOUND,
        PARTICLE,
        CHAT,
        CONFIRMED_LEAVE;

    }

    public record HudEntry(String name, String reason) {
    }
}

