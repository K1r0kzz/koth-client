/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.categories.donutsmp.StaffList;
import dev.koth.engine.config.FriendNameStore;
import dev.koth.engine.utils.BloodhoundBlockEntityPolicy;
import dev.koth.engine.utils.BloodhoundBlockMarkers;
import dev.koth.engine.utils.BloodhoundChunkActivity;
import dev.koth.engine.utils.BloodhoundContainerHistory;
import dev.koth.engine.utils.BloodhoundDwellTracker;
import dev.koth.engine.utils.BloodhoundExplosionHistory;
import dev.koth.engine.utils.BloodhoundMachineHistory;
import dev.koth.engine.utils.BloodhoundNaturalBlocks;
import dev.koth.engine.utils.BloodhoundNaturalMarkers;
import dev.koth.engine.utils.BloodhoundOwnChanges;
import dev.koth.engine.utils.BloodhoundSelfHistory;
import dev.koth.engine.utils.BloodhoundSpawnerHistory;
import dev.koth.engine.utils.BloodhoundStorageProof;
import dev.koth.engine.utils.BloodhoundVisitHistory;
import dev.koth.engine.utils.ChunkLightSnapshot;
import dev.koth.engine.utils.Clue;
import dev.koth.engine.utils.LightPacketCache;
import dev.koth.engine.utils.SectionStatus;
import dev.koth.engine.utils.SiteBook;
import dev.koth.engine.utils.Sounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiPredicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockEventS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDataS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldEventS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.Text;
import net.minecraft.text.TextContent;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

public final class PacketSensor {
    private boolean undergroundOnly = true;
    private final ConcurrentLinkedQueue<Event> concurrentLinkedQueue = new ConcurrentLinkedQueue();
    private final Map<UUID, Long> predicatePositionMap;
    private final Set<UUID> predicateUuidSet;
    private final Map<UUID, Long> idsBlockedPositionMap;
    private ClientWorld world;
    static final BiPredicate<UUID, String> BI_PREDICATE = PacketSensor::canDaveCrypto;
    private final Map<UUID, Seen> idsBlockedSeenMap;
    private int profileCheckTicks;
    private final BloodhoundContainerHistory containerHistory = new BloodhoundContainerHistory();
    private final BloodhoundSelfHistory selfHistory = new BloodhoundSelfHistory();
    private final BloodhoundMachineHistory machineHistory = new BloodhoundMachineHistory();
    private final BloodhoundSpawnerHistory spawnerHistory = new BloodhoundSpawnerHistory();
    private final BloodhoundNaturalMarkers naturalMarkers = new BloodhoundNaturalMarkers();
    private final BloodhoundOwnChanges ownChanges = new BloodhoundOwnChanges();
    private final BloodhoundDwellTracker dwellTracker = new BloodhoundDwellTracker();
    private final BloodhoundVisitHistory visitHistory = new BloodhoundVisitHistory();
    private final BloodhoundExplosionHistory explosionHistory = new BloodhoundExplosionHistory();
    private final BloodhoundBlockMarkers blockMarkers = new BloodhoundBlockMarkers();
    private final BloodhoundChunkActivity chunkActivity = new BloodhoundChunkActivity();
    private final Map<UUID, Long> lastLogoutEmission = new HashMap<UUID, Long>();
    private final Map<String, long[]> blockActivity = new LinkedHashMap<String, long[]>(64, 0.75f, true){

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, long[]> entry) {
            return this.size() > 256;
        }
    };
    private final Map<Integer, Seen> predicateSeenMap;
    private final Map<String, Long> rootPositionMap;
    private final List<Arrival> predicateArrivalList;
    private final AtomicInteger atomicInteger = new AtomicInteger();

    public void setUndergroundOnly(boolean undergroundOnly) {
        this.undergroundOnly = undergroundOnly;
    }

    public void recordBlockTransition(ClientWorld world, ClientPlayerEntity player, BlockPos pos, BlockState oldState, BlockState newState, boolean synthetic, long now) {
        BlockState relevant;
        boolean placed;
        if (synthetic || oldState == null || newState == null || oldState == newState || this.atomicInteger.get() >= 4096) {
            return;
        }
        if (!PacketSensor.beyondSimulation(pos.getX() >> 4, pos.getZ() >> 4, player.getBlockX() >> 4, player.getBlockZ() >> 4, world.getSimulationDistance())) {
            return;
        }
        boolean mined = !oldState.isAir() && newState.isAir();
        boolean bl = placed = oldState.isAir() && !newState.isAir();
        if (!mined && !placed) {
            return;
        }
        if (!this.blockMarkers.recent(pos.getX(), pos.getY(), pos.getZ(), placed, now)) {
            return;
        }
        if (mined) {
            for (int actorId : this.blockMarkers.recentActors(pos.getX(), pos.getY(), pos.getZ(), now)) {
                Entity actor = world.getEntityById(actorId);
                if (actor == null || actor instanceof PlayerEntity) continue;
                return;
            }
        }
        if (mined && oldState.getBlock() instanceof DoorBlock && !world.getEntitiesByClass(MobEntity.class, new Box(pos).expand(1.5), mob -> mob.isAlive()).isEmpty()) {
            return;
        }
        BlockState blockState = relevant = mined ? oldState : newState;
        if (!relevant.getFluidState().isEmpty() || BloodhoundNaturalBlocks.isNatural(relevant.getBlock()) || PacketSensor.canGrassRaw(Block.getRawIdFromState((BlockState)relevant))) {
            return;
        }
        this.handleAtomicConcurrent(new Event(Kind.BLOCK_ACTIVITY, null, mined ? 1 : 0, 0, (double)pos.getX() + 0.5, (double)pos.getY() + 0.5, (double)pos.getZ() + 0.5, null, null, now));
    }

    static boolean beyondSimulation(int chunkX, int chunkZ, int playerChunkX, int playerChunkZ, int simulationDistance) {
        int sim = simulationDistance <= 0 ? 8 : simulationDistance;
        return Math.max(Math.abs((long)chunkX - (long)playerChunkX), Math.abs((long)chunkZ - (long)playerChunkZ)) > (long)sim + 1L;
    }

    public void recordOwnInteraction(BlockPos pos, long now) {
        if (pos != null) {
            this.ownChanges.record(pos.getX(), pos.getY(), pos.getZ(), now);
        }
    }

    private void handleAtomicConcurrent(Event event) {
        this.atomicInteger.incrementAndGet();
        this.concurrentLinkedQueue.offer(event);
    }

    static String formatMultiplayerLeft(Text text2) {
        TextContent textContent;
        if (text2 == null || !((textContent = text2.getContent()) instanceof TranslatableTextContent)) {
            return null;
        }
        TranslatableTextContent translatableTextContent = (TranslatableTextContent)textContent;
        if ("multiplayer.player.left".equals(translatableTextContent.getKey()) && translatableTextContent.getArgs().length != 0) {
            String string;
            Object obj = translatableTextContent.getArgs()[0];
            if (obj instanceof Text) {
                Text text3 = (Text)obj;
                string = text3.getString();
            } else {
                string = String.valueOf(obj);
            }
            return string;
        }
        return null;
    }

    public void handleEventIds(Packet<?> packet) {
        if (this.atomicInteger.get() < 4096) {
            String formatMultiplayerLeft2;
            GameMessageS2CPacket gameMessageS2CPacket;
            PlayerListS2CPacket playerListS2CPacket;
            long currentMillis = System.currentTimeMillis();
            if (packet instanceof ChunkDataS2CPacket) {
                ChunkDataS2CPacket chunk = (ChunkDataS2CPacket)packet;
                this.chunkActivity.record(chunk.getChunkX(), chunk.getChunkZ(), currentMillis);
            } else if (packet instanceof BlockUpdateS2CPacket) {
                BlockUpdateS2CPacket update = (BlockUpdateS2CPacket)packet;
                this.chunkActivity.record(update.getPos().getX() >> 4, update.getPos().getZ() >> 4, currentMillis);
            } else if (packet instanceof ChunkDeltaUpdateS2CPacket) {
                ChunkDeltaUpdateS2CPacket delta = (ChunkDeltaUpdateS2CPacket)packet;
                boolean[] recorded = new boolean[]{false};
                delta.visitUpdates((pos, state) -> {
                    if (!recorded[0]) {
                        this.chunkActivity.record(pos.getX() >> 4, pos.getZ() >> 4, currentMillis);
                        recorded[0] = true;
                    }
                });
            } else if (packet instanceof BlockEntityUpdateS2CPacket) {
                String type;
                BlockEntityUpdateS2CPacket update = (BlockEntityUpdateS2CPacket)packet;
                BlockPos pos2 = update.getPos();
                Identifier key = Registries.BLOCK_ENTITY_TYPE.getId(update.getBlockEntityType());
                String string = type = key == null ? "" : key.getPath();
                if (!BloodhoundBlockEntityPolicy.ignored(type) && !this.chunkActivity.recentlyChanged(pos2.getX() >> 4, pos2.getZ() >> 4, currentMillis)) {
                    this.handleAtomicConcurrent(new Event(Kind.BLOCK_ACTIVITY, type, 2, 0, (double)pos2.getX() + 0.5, (double)pos2.getY() + 0.5, (double)pos2.getZ() + 0.5, null, null, currentMillis));
                }
            } else if (packet instanceof BlockBreakingProgressS2CPacket) {
                BlockBreakingProgressS2CPacket progress = (BlockBreakingProgressS2CPacket)packet;
                if (progress.getProgress() >= 0 && progress.getProgress() <= 9) {
                    BlockPos pos3 = progress.getPos();
                    this.blockMarkers.recordProgress(pos3.getX(), pos3.getY(), pos3.getZ(), progress.getEntityId(), currentMillis);
                }
            } else if (packet instanceof ExplosionS2CPacket) {
                ExplosionS2CPacket explosion = (ExplosionS2CPacket)packet;
                Vec3d center = explosion.center();
                this.handleAtomicConcurrent(new Event(Kind.EXPLOSION, null, Float.floatToIntBits(explosion.radius()), 0, center.x, center.y, center.z, null, null, currentMillis));
            } else if (packet instanceof PlaySoundS2CPacket) {
                boolean eventIdsFlag;
                String eventIdsText;
                PlaySoundS2CPacket playSoundS2CPacket = (PlaySoundS2CPacket)packet;
                try {
                    eventIdsText = ((SoundEvent)playSoundS2CPacket.getSound().value()).id().getPath();
                } catch (Throwable e) {
                    return;
                }
                boolean bl = eventIdsFlag = playSoundS2CPacket.getCategory() == SoundCategory.BLOCKS;
                if (eventIdsFlag && (eventIdsText.endsWith(".break") || eventIdsText.endsWith(".place"))) {
                    this.blockMarkers.record((int)Math.floor(playSoundS2CPacket.getX()), (int)Math.floor(playSoundS2CPacket.getY()), (int)Math.floor(playSoundS2CPacket.getZ()), eventIdsText.endsWith(".place"), currentMillis);
                }
                if (!Sounds.isRelevant(eventIdsText, eventIdsFlag)) {
                    return;
                }
                this.handleAtomicConcurrent(new Event(Kind.SOUND, eventIdsText, eventIdsFlag ? 1 : 0, 0, playSoundS2CPacket.getX(), playSoundS2CPacket.getY(), playSoundS2CPacket.getZ(), null, null, currentMillis));
            } else if (packet instanceof WorldEventS2CPacket) {
                BlockPos pos4;
                WorldEventS2CPacket worldEventS2CPacket = (WorldEventS2CPacket)packet;
                if (worldEventS2CPacket.getEventId() == 2001) {
                    pos4 = worldEventS2CPacket.getPos();
                    this.blockMarkers.record(pos4.getX(), pos4.getY(), pos4.getZ(), false, currentMillis);
                }
                if (Sounds.getWorkstationMining(worldEventS2CPacket.getEventId()) == null) {
                    return;
                }
                if (worldEventS2CPacket.getEventId() == 2001 && PacketSensor.canGrassRaw(worldEventS2CPacket.getData())) {
                    return;
                }
                pos4 = worldEventS2CPacket.getPos();
                this.handleAtomicConcurrent(new Event(Kind.WORLD_EVENT, null, worldEventS2CPacket.getEventId(), worldEventS2CPacket.getData(), (double)pos4.getX() + 0.5, (double)pos4.getY() + 0.5, (double)pos4.getZ() + 0.5, null, null, currentMillis));
            } else if (packet instanceof BlockEventS2CPacket) {
                BlockEventS2CPacket blockEventS2CPacket = (BlockEventS2CPacket)packet;
                Clue chestPiston = PacketSensor.getChestPiston(blockEventS2CPacket.getBlock(), blockEventS2CPacket.getType(), blockEventS2CPacket.getData());
                if (chestPiston == null) {
                    return;
                }
                BlockPos pos2 = blockEventS2CPacket.getPos();
                this.handleAtomicConcurrent(new Event(Kind.BLOCK_EVENT, chestPiston.name(), blockEventS2CPacket.getType(), blockEventS2CPacket.getData(), (double)pos2.getX() + 0.5, (double)pos2.getY() + 0.5, (double)pos2.getZ() + 0.5, null, null, currentMillis));
            } else if (packet instanceof EntitiesDestroyS2CPacket) {
                EntitiesDestroyS2CPacket entitiesDestroyS2CPacket = (EntitiesDestroyS2CPacket)packet;
                this.handleAtomicConcurrent(new Event(Kind.DESTROY, null, 0, 0, 0.0, 0.0, 0.0, null, entitiesDestroyS2CPacket.getEntityIds().toIntArray(), currentMillis));
            } else if (packet instanceof PlayerRemoveS2CPacket) {
                PlayerRemoveS2CPacket playerRemoveS2CPacket = (PlayerRemoveS2CPacket)packet;
                for (UUID uuid : playerRemoveS2CPacket.profileIds()) {
                    this.handleAtomicConcurrent(new Event(Kind.REMOVE, null, 0, 0, 0.0, 0.0, 0.0, uuid, null, currentMillis));
                }
            } else if (packet instanceof PlayerListS2CPacket && (playerListS2CPacket = (PlayerListS2CPacket)packet).getActions().contains(PlayerListS2CPacket.Action.ADD_PLAYER)) {
                for (PlayerListS2CPacket.Entry entry : playerListS2CPacket.getEntries()) {
                    this.handleAtomicConcurrent(new Event(Kind.JOIN, null, 0, 0, 0.0, 0.0, 0.0, entry.profileId(), null, currentMillis));
                }
            } else if (packet instanceof GameMessageS2CPacket && !(gameMessageS2CPacket = (GameMessageS2CPacket)packet).overlay() && (formatMultiplayerLeft2 = PacketSensor.formatMultiplayerLeft(gameMessageS2CPacket.content())) != null) {
                this.handleAtomicConcurrent(new Event(Kind.LEFT, formatMultiplayerLeft2, 0, 0, 0.0, 0.0, 0.0, null, null, currentMillis));
            }
        }
    }

    private boolean canRoot(String rootText, long rootValue) {
        Long long2 = this.rootPositionMap.get(rootText.toLowerCase(Locale.ROOT));
        return long2 != null && Math.abs(rootValue - long2) <= 2000L;
    }

    private void handleLogoutPredicate(Seen seen, SiteBook siteBook, long logoutPredicateValue) {
        if (!seen.blocked && !this.predicateUuidSet.contains(seen.id) && BI_PREDICATE.test(seen.id, seen.name)) {
            Long last = this.lastLogoutEmission.get(seen.id);
            if (last != null && logoutPredicateValue >= last && logoutPredicateValue - last <= 10000L) {
                return;
            }
            this.lastLogoutEmission.put(seen.id, logoutPredicateValue);
            siteBook.canTimeJoin(Clue.LOGOUT, (int)Math.floor(seen.x), (int)Math.floor(seen.y), (int)Math.floor(seen.z), "logout:" + String.valueOf(seen.id) + ":" + logoutPredicateValue / 60000L, Clue.LOGOUT.clueWeight, seen.name + " logged out here", logoutPredicateValue);
            this.recordVisit((int)Math.floor(seen.x), (int)Math.floor(seen.y), (int)Math.floor(seen.z), siteBook, logoutPredicateValue);
        }
    }

    static boolean canGrassRaw(int grassRawValue) {
        try {
            BlockState stateFromRawId = Block.getStateFromRawId((int)grassRawValue);
            return stateFromRawId.getBlock() instanceof PlantBlock || stateFromRawId.isIn(BlockTags.LEAVES) || stateFromRawId.isIn(BlockTags.FLOWERS) || stateFromRawId.isIn(BlockTags.CROPS) || stateFromRawId.isOf(Blocks.SHORT_GRASS) || stateFromRawId.isOf(Blocks.TALL_GRASS) || stateFromRawId.isOf(Blocks.GRASS_BLOCK) || stateFromRawId.isOf(Blocks.SNOW) || stateFromRawId.isOf(Blocks.TURTLE_EGG) || stateFromRawId.isOf(Blocks.SUGAR_CANE) || stateFromRawId.isOf(Blocks.FARMLAND);
        } catch (Throwable e) {
            return false;
        }
    }

    private boolean canEntitiesWorld(Event event) {
        if (this.world == null) {
            return false;
        }
        try {
            return !this.world.getEntitiesByClass(VillagerEntity.class, new Box(event.x - 4.0, event.y - 3.0, event.z - 4.0, event.x + 4.0, event.y + 3.0, event.z + 4.0), villagerEntity -> true).isEmpty();
        } catch (Throwable e2) {
            return false;
        }
    }

    void handlePredicate(int predicateValue, UUID uuid, String predicateText, double predicateValue2, double hashRegistryValue, double predicateValue4, long profilePlayersValue) {
        Long long2;
        boolean predicateFlag;
        boolean bl = predicateFlag = this.predicateUuidSet.contains(uuid) || !BI_PREDICATE.test(uuid, predicateText);
        if (predicateFlag && this.predicateUuidSet.size() < 4096) {
            this.predicateUuidSet.add(uuid);
        }
        if ((long2 = this.predicatePositionMap.remove(uuid)) != null && profilePlayersValue - long2 <= 3000L && !predicateFlag) {
            this.predicateArrivalList.add(new Arrival(uuid, predicateText, (int)Math.floor(predicateValue2), (int)Math.floor(hashRegistryValue), (int)Math.floor(predicateValue4), profilePlayersValue + 2000L));
        }
        this.predicateSeenMap.put(predicateValue, new Seen(uuid, predicateText, predicateValue2, hashRegistryValue, predicateValue4, profilePlayersValue, predicateFlag));
    }

    static boolean canDaveCrypto(UUID uuid, String daveCryptoText) {
        try {
            if (daveCryptoText != null) {
                for (String daveCryptoText2 : StaffList.cryptoDaveTexts) {
                    if (daveCryptoText2 == null || !daveCryptoText2.trim().equalsIgnoreCase(daveCryptoText)) continue;
                    return false;
                }
            }
            return StaffList.isStaffPlayer(uuid, daveCryptoText) ? false : daveCryptoText == null || !FriendNameStore.containsFriendIgnoreCase(daveCryptoText);
        } catch (Throwable e) {
            return false;
        }
    }

    void handleIdsBlocked(Event event, double idsBlockedValue, double idsBlockedValue2, double idsBlockedValue3, SiteBook siteBook, long logoutPredicateValue) {
        switch (event.kind.ordinal()) {
            case 4: {
                this.explosionHistory.record(event.x, event.y, event.z, Float.intBitsToFloat(event.a), event.ms);
                break;
            }
            case 3: {
                int bx = (int)Math.floor(event.x);
                int by = (int)Math.floor(event.y);
                int bz = (int)Math.floor(event.z);
                if (event.a == 1 && this.explosionHistory.contains(event.x, event.y, event.z, event.ms) || this.ownChanges.near(bx, by, bz, 1, event.ms) || this.selfHistory.wasNearby(event.x, event.y, event.z, event.ms, 8.0, 3000L)) break;
                String blockKey = (event.a == 1 ? "dig:" : (event.a == 2 ? "be:" : "built:")) + (bx >> 3) + "," + (by >> 3) + "," + (bz >> 3);
                long[] activity = this.blockActivity.computeIfAbsent(blockKey, ignored -> new long[]{Long.MIN_VALUE, 0L, event.ms});
                if (event.ms < activity[0]) {
                    activity[0] = Long.MIN_VALUE;
                    activity[1] = 0L;
                }
                if (activity[0] == Long.MIN_VALUE || event.ms - activity[0] >= 1500L) {
                    activity[0] = event.ms;
                    activity[1] = activity[1] + 1L;
                }
                activity[2] = event.ms;
                siteBook.canTimeJoin(event.a == 1 ? Clue.MINING : Clue.BUILDING, bx >> 3 << 3, by >> 3 << 3, bz >> 3 << 3, blockKey, activity[1] >= 3L ? 6 : 3, event.a == 1 ? "someone digging here" : (event.a == 2 ? BloodhoundBlockEntityPolicy.description(event.name) : "someone building here"), event.ms);
                break;
            }
            case 0: {
                int soundAction = BloodhoundContainerHistory.soundAction(event.name, event.a == 1);
                if (soundAction >= 0) {
                    int soundType = event.name.startsWith("block.shulker_box.") ? -2 : (event.name.startsWith("block.barrel.") ? -3 : -1);
                    this.handleIdsBlocked(new Event(Kind.BLOCK_EVENT, Clue.STORAGE_OPENED.name(), soundType, soundAction, event.x, event.y, event.z, null, null, event.ms), idsBlockedValue, idsBlockedValue2, idsBlockedValue3, siteBook, logoutPredicateValue);
                    break;
                }
                PacketSensor.handleSpawner(Sounds.getFenceTrapdoor(event.name, event.a == 1), event, idsBlockedValue, idsBlockedValue2, idsBlockedValue3, siteBook, logoutPredicateValue);
                break;
            }
            case 1: {
                if (event.a == 1500 && this.canEntitiesWorld(event)) {
                    return;
                }
                if (event.a == 2004 && this.world != null) {
                    BlockPos pos = BlockPos.ofFloored((double)event.x, (double)event.y, (double)event.z);
                    double dx = event.x - idsBlockedValue;
                    double dy = event.y - idsBlockedValue2;
                    double dz = event.z - idsBlockedValue3;
                    boolean own = dx * dx + dy * dy + dz * dz <= 576.0 || this.selfHistory.wasNearby(event.x, event.y, event.z, event.ms, 24.0, 3000L);
                    BloodhoundSpawnerHistory.Observation spawnRun = this.spawnerHistory.observe(pos.getX(), pos.getY(), pos.getZ(), event.ms, own);
                    boolean overworld = this.world.getRegistryKey() == World.OVERWORLD;
                    boolean deep = pos.getY() <= 0 && this.world.getTopY(Heightmap.Type.WORLD_SURFACE, pos.getX(), pos.getZ()) - pos.getY() >= 4;
                    String proofKey = "proof-spawner:" + BlockPos.asLong((int)spawnRun.x(), (int)spawnRun.y(), (int)spawnRun.z());
                    if (spawnRun.sustained() && !spawnRun.ownVisit() && (!overworld || deep)) {
                        siteBook.canTimeJoin(Clue.SPAWNER_PROOF, spawnRun.x(), spawnRun.y(), spawnRun.z(), proofKey, 56, "Spawner in use", event.ms);
                    } else {
                        siteBook.handleTimeFlag(proofKey);
                    }
                }
                PacketSensor.handleSpawner(Sounds.getWorkstationMining(event.a), event, idsBlockedValue, idsBlockedValue2, idsBlockedValue3, siteBook, logoutPredicateValue);
                break;
            }
            case 2: {
                Clue blockClue = Clue.valueOf(event.name);
                if (blockClue == Clue.STORAGE_OPENED) {
                    int containerX = (int)Math.floor(event.x);
                    int containerY = (int)Math.floor(event.y);
                    int containerZ = (int)Math.floor(event.z);
                    if (event.b <= 0) {
                        this.containerHistory.observe(containerX, containerY, containerZ, false, event.ms);
                        break;
                    }
                    double dx = event.x - idsBlockedValue;
                    double dy = event.y - idsBlockedValue2;
                    double dz = event.z - idsBlockedValue3;
                    if (this.ownChanges.near(containerX, containerY, containerZ, 1, event.ms) || this.selfHistory.wasNearby(event.x, event.y, event.z, event.ms, 8.0, 3000L)) break;
                    if (dx * dx + dy * dy + dz * dz > 64.0) {
                        boolean repeated = this.containerHistory.observe(containerX, containerY, containerZ, true, event.ms);
                        if (event.b > 0 && this.world != null) {
                            boolean deep;
                            boolean shulker;
                            boolean doubleChest;
                            BlockPos pos = BlockPos.ofFloored((double)event.x, (double)event.y, (double)event.z);
                            BlockState state = this.world.getBlockState(pos);
                            boolean overworld = this.world.getRegistryKey() == World.OVERWORLD;
                            BloodhoundContainerHistory.ContainerPos paired = event.a >= 0 && state.getBlock() instanceof ChestBlock ? this.containerHistory.noteChestEvent(pos.getX(), pos.getY(), pos.getZ(), event.ms) : null;
                            boolean bl = doubleChest = state.getBlock() instanceof ChestBlock && this.containerHistory.hasConfirmedDouble(pos.getX(), pos.getY(), pos.getZ());
                            shulker = event.a < 0 ? event.a == -2 : (state.getBlock() instanceof ShulkerBoxBlock);
                            boolean barrel = event.a < 0 ? event.a == -3 : state.isOf(Blocks.BARREL);
                            boolean bl3 = deep = overworld && pos.getY() <= 0 && this.world.getTopY(Heightmap.Type.WORLD_SURFACE, pos.getX(), pos.getZ()) - pos.getY() >= 4;
                            int suppression = this.spawnerHistory.activeNear(pos.getX(), pos.getY(), pos.getZ(), event.ms) ? 2 : (this.naturalMarkers.shouldSuppress(this.world, pos) ? 1 : 0);
                            boolean allowsReuse = BloodhoundStorageProof.allowsSingleContainerReuse(overworld, this.undergroundOnly, deep, !shulker && !barrel);
                            BloodhoundStorageProof.Decision proof = BloodhoundStorageProof.classify(suppression, overworld, deep, doubleChest, shulker, repeated && allowsReuse, false);
                            Clue strongClue = switch (proof.kind()) {
                                default -> throw new MatchException(null, null);
                                case BloodhoundStorageProof.Kind.DOUBLE_CHEST -> Clue.STORAGE_DOUBLE;
                                case BloodhoundStorageProof.Kind.SHULKER -> Clue.STORAGE_SHULKER;
                                case BloodhoundStorageProof.Kind.REUSED_CHEST -> Clue.STORAGE_REUSED;
                                case BloodhoundStorageProof.Kind.BASIC -> null;
                            };
                            String proofKey = "proof-storage:" + pos.asLong();
                            if (strongClue != null) {
                                siteBook.canTimeJoin(strongClue, pos.getX(), pos.getY(), pos.getZ(), proofKey, proof.strength(), strongClue.clueJoinText, event.ms);
                            } else {
                                siteBook.handleTimeFlag(proofKey);
                            }
                            if (paired != null && strongClue == Clue.STORAGE_DOUBLE) {
                                BlockPos pairPos = new BlockPos(paired.x(), paired.y(), paired.z());
                                siteBook.canTimeJoin(Clue.STORAGE_DOUBLE, paired.x(), paired.y(), paired.z(), "proof-storage:" + pairPos.asLong(), 64, "double chest opened", event.ms);
                            }
                            if (suppression == 0) {
                                for (BloodhoundContainerHistory.ContainerPos linked : (Iterable<BloodhoundContainerHistory.ContainerPos>)(Object)(overworld ? this.containerHistory.recordType(pos.getX(), pos.getY(), pos.getZ(), shulker, event.ms) : List.of())) {
                                    BlockPos shulkerPos = new BlockPos(linked.x(), linked.y(), linked.z());
                                    boolean shulkerDeep = linked.y() <= 0 && this.world.getTopY(Heightmap.Type.WORLD_SURFACE, linked.x(), linked.z()) - linked.y() >= 4;
                                    if (!shulkerDeep || this.naturalMarkers.shouldSuppress(this.world, shulkerPos) || this.spawnerHistory.activeNear(linked.x(), linked.y(), linked.z(), event.ms) || this.ownChanges.near(linked.x(), linked.y(), linked.z(), 1, event.ms) || this.selfHistory.wasNearby((double)linked.x() + 0.5, (double)linked.y() + 0.5, (double)linked.z() + 0.5, event.ms, 8.0, 3000L)) continue;
                                    siteBook.canTimeJoin(Clue.STORAGE_SHULKER, linked.x(), linked.y(), linked.z(), "proof-storage:" + shulkerPos.asLong(), 62, "shulker box opened next to chests", event.ms);
                                }
                                for (BloodhoundContainerHistory.ContainerPos used : this.containerHistory.repeatedGroup(pos.getX(), pos.getY(), pos.getZ(), event.ms)) {
                                    boolean usedDouble;
                                    boolean usedDeep;
                                    BlockPos usedPos = new BlockPos(used.x(), used.y(), used.z());
                                    boolean bl4 = usedDeep = overworld && used.y() <= 0 && this.world.getTopY(Heightmap.Type.WORLD_SURFACE, used.x(), used.z()) - used.y() >= 4;
                                    if (overworld && !BloodhoundStorageProof.allowsRepeatedUse(this.undergroundOnly, usedDeep) || this.naturalMarkers.shouldSuppress(this.world, usedPos) || this.spawnerHistory.activeNear(used.x(), used.y(), used.z(), event.ms) || this.ownChanges.near(used.x(), used.y(), used.z(), 1, event.ms) || this.selfHistory.wasNearby((double)used.x() + 0.5, (double)used.y() + 0.5, (double)used.z() + 0.5, event.ms, 8.0, 3000L)) continue;
                                    BlockState usedState = this.world.getBlockState(usedPos);
                                    boolean bl5 = usedDouble = usedState.getBlock() instanceof ChestBlock && this.containerHistory.hasConfirmedDouble(used.x(), used.y(), used.z());
                                    Clue usedClue = usedDouble && overworld && usedDeep ? Clue.STORAGE_DOUBLE : (usedState.getBlock() instanceof ShulkerBoxBlock ? Clue.STORAGE_SHULKER : Clue.STORAGE_REUSED);
                                    siteBook.canTimeJoin(usedClue, used.x(), used.y(), used.z(), "proof-storage:" + usedPos.asLong(), usedClue.clueWeight, "chests used again and again", event.ms);
                                }
                            }
                        }
                    }
                }
                if (blockClue == Clue.MACHINE && this.world != null) {
                    boolean other;
                    BlockPos pos = BlockPos.ofFloored((double)event.x, (double)event.y, (double)event.z);
                    Block machine = this.world.getBlockState(pos).getBlock();
                    double dx = event.x - idsBlockedValue;
                    double dy = event.y - idsBlockedValue2;
                    double dz = event.z - idsBlockedValue3;
                    boolean bl = other = dx * dx + dy * dy + dz * dz > 64.0 && !this.selfHistory.wasNearby(event.x, event.y, event.z, event.ms, 8.0, 3000L);
                    if (other && (machine == Blocks.PISTON || machine == Blocks.STICKY_PISTON)) {
                        BloodhoundMachineHistory.Observation machineRun = this.machineHistory.observe(pos.getX(), pos.getY(), pos.getZ(), event.ms);
                        boolean sustained = machineRun.sustained();
                        boolean overworld = this.world.getRegistryKey() == World.OVERWORLD;
                        boolean deep = pos.getY() <= 0 && this.world.getTopY(Heightmap.Type.WORLD_SURFACE, pos.getX(), pos.getZ()) - pos.getY() >= 4;
                        String proofKey = "proof-machine:" + BlockPos.asLong((int)machineRun.x(), (int)machineRun.y(), (int)machineRun.z());
                        if (!(!sustained || this.machineHistory.hasOwnChanges(machineRun, this.ownChanges, event.ms) || overworld && !deep || this.naturalMarkers.shouldSuppress(this.world, pos))) {
                            siteBook.canTimeJoin(Clue.MACHINE_PROOF, pos.getX(), pos.getY(), pos.getZ(), proofKey, 56, "Machine running", event.ms);
                        } else {
                            siteBook.handleTimeFlag(proofKey);
                        }
                    }
                }
                PacketSensor.handleSpawner(blockClue, event, idsBlockedValue, idsBlockedValue2, idsBlockedValue3, siteBook, logoutPredicateValue);
                break;
            }
            case 5: {
                for (int immutablePosValue : event.ids) {
                    Seen seen = this.predicateSeenMap.remove(immutablePosValue);
                    if (seen == null) continue;
                    Long long2 = this.idsBlockedPositionMap.remove(seen.id);
                    if (long2 != null && Math.abs(event.ms - long2) <= 2000L) {
                        this.handleLogoutPredicate(seen, siteBook, logoutPredicateValue);
                        continue;
                    }
                    if (this.canRoot(seen.name, event.ms)) {
                        this.handleLogoutPredicate(seen, siteBook, logoutPredicateValue);
                        continue;
                    }
                    this.idsBlockedSeenMap.put(seen.id, new Seen(seen.id, seen.name, seen.x, seen.y, seen.z, event.ms, seen.blocked));
                }
                break;
            }
            case 6: {
                Seen seen2 = this.idsBlockedSeenMap.remove(event.id);
                if (seen2 != null && Math.abs(event.ms - seen2.ms) <= 2000L) {
                    this.handleLogoutPredicate(seen2, siteBook, logoutPredicateValue);
                } else {
                    this.idsBlockedPositionMap.put(event.id, event.ms);
                }
                this.predicateArrivalList.removeIf(arrival -> arrival.id.equals(event.id));
                break;
            }
            case 7: {
                this.rootPositionMap.put(event.name.toLowerCase(Locale.ROOT), event.ms);
                Iterator<Seen> iterator = this.idsBlockedSeenMap.values().iterator();
                while (iterator.hasNext()) {
                    Seen packetSensorSeen = iterator.next();
                    if (!packetSensorSeen.name.equalsIgnoreCase(event.name) || Math.abs(event.ms - packetSensorSeen.ms) > 2000L) continue;
                    iterator.remove();
                    this.handleLogoutPredicate(packetSensorSeen, siteBook, logoutPredicateValue);
                }
                break;
            }
            case 8: {
                this.predicatePositionMap.put(event.id, event.ms);
            }
        }
    }

    public void handleProfilePlayers(ClientWorld world, ClientPlayerEntity player, SiteBook siteBook, long profilePlayersValue) {
        Event event;
        this.world = world;
        this.selfHistory.record(player.getX(), player.getY(), player.getZ(), profilePlayersValue);
        for (BloodhoundSpawnerHistory.Observation ownRun : this.spawnerHistory.visit(player.getX(), player.getY(), player.getZ())) {
            siteBook.handleTimeFlag("proof-spawner:" + BlockPos.asLong((int)ownRun.x(), (int)ownRun.y(), (int)ownRun.z()));
        }
        double x = player.getX();
        double z = player.getZ();
        for (PlayerEntity playerEntity : world.getPlayers()) {
            BloodhoundDwellTracker.Hit hit;
            int depth;
            double profilePlayersFactor2;
            double profilePlayersFactor;
            if (playerEntity == player || (profilePlayersFactor = playerEntity.getX() - x) * profilePlayersFactor + (profilePlayersFactor2 = playerEntity.getZ() - z) * profilePlayersFactor2 > 25600.0) continue;
            this.handlePredicate(playerEntity.getId(), playerEntity.getUuid(), playerEntity.getGameProfile().name(), playerEntity.getX(), playerEntity.getY(), playerEntity.getZ(), profilePlayersValue);
            if (this.profileCheckTicks % 20 != 0 || world.getRegistryKey() != World.OVERWORLD || !BI_PREDICATE.test(playerEntity.getUuid(), playerEntity.getGameProfile().name())) continue;
            int px = playerEntity.getBlockX();
            int py = playerEntity.getBlockY();
            int pz = playerEntity.getBlockZ();
            int n = depth = py <= 0 ? world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, px, pz) - py : 0;
            if (py <= 0 && depth + py <= world.getBottomY()) {
                depth = world.getTopY(Heightmap.Type.MOTION_BLOCKING, px, pz) - py;
            }
            if ((hit = this.dwellTracker.observe(playerEntity.getUuid(), px, py, pz, depth, profilePlayersValue)) == null) continue;
            siteBook.canTimeJoin(Clue.PLAYER_DWELL, hit.x(), hit.y(), hit.z(), "dwell:" + String.valueOf(playerEntity.getUuid()) + ":" + hit.startedAt(), 5, playerEntity.getGameProfile().name() + " stays deep here", profilePlayersValue);
        }
        this.handleLoginDue(siteBook, profilePlayersValue);
        int profilePlayersCounter = 512;
        while (profilePlayersCounter-- > 0 && (event = this.concurrentLinkedQueue.poll()) != null) {
            this.atomicInteger.decrementAndGet();
            this.handleIdsBlocked(event, player.getX(), player.getY(), player.getZ(), siteBook, profilePlayersValue);
        }
        this.predicateSeenMap.values().removeIf(seen -> profilePlayersValue - seen.ms > 5000L);
        this.dwellTracker.prune(profilePlayersValue);
        this.idsBlockedSeenMap.values().removeIf(seen2 -> profilePlayersValue - seen2.ms > 2000L);
        this.idsBlockedPositionMap.values().removeIf(nowx -> profilePlayersValue - nowx > 2000L);
        this.predicatePositionMap.values().removeIf(long2 -> profilePlayersValue - long2 > 3000L);
        this.rootPositionMap.values().removeIf(long3 -> profilePlayersValue - long3 > 2000L);
        this.lastLogoutEmission.values().removeIf(last -> profilePlayersValue < last || profilePlayersValue - last > 10000L);
        if (++this.profileCheckTicks % 40 == 0) {
            this.blockActivity.values().removeIf(value -> profilePlayersValue < value[2] || profilePlayersValue - value[2] > 1800000L);
            this.containerHistory.prune(profilePlayersValue);
            this.machineHistory.prune(profilePlayersValue);
            this.ownChanges.prune(profilePlayersValue);
            this.spawnerHistory.prune(profilePlayersValue);
            this.handleEspSection(player, siteBook, profilePlayersValue);
        }
    }

    void handleLoginDue(SiteBook siteBook, long loginDueLimit) {
        Iterator<Arrival> iterator = this.predicateArrivalList.iterator();
        while (iterator.hasNext()) {
            Arrival arrival = iterator.next();
            if (loginDueLimit < arrival.due) continue;
            iterator.remove();
            if (!this.predicateUuidSet.contains(arrival.id) && BI_PREDICATE.test(arrival.id, arrival.name)) {
                siteBook.canTimeJoin(Clue.LOGIN, arrival.x, arrival.y, arrival.z, "login:" + String.valueOf(arrival.id) + ":" + arrival.due / 60000L, Clue.LOGIN.clueWeight, arrival.name + " logged in here", loginDueLimit);
                this.recordVisit(arrival.x, arrival.y, arrival.z, siteBook, loginDueLimit);
                continue;
            }
            this.predicateUuidSet.add(arrival.id);
        }
    }

    private void recordVisit(int x, int y, int z, SiteBook book, long now) {
        BloodhoundVisitHistory.Position prior = this.visitHistory.observe(x, y, z, now);
        if (prior != null) {
            book.canTimeJoin(Clue.REPEATED_VISIT, x, y, z, "repeat:" + (prior.x() >> 4) + "," + (prior.y() >> 4) + "," + (prior.z() >> 4), 8, "players keep coming back here", now);
        }
    }

    private static void handleSpawner(Clue clue, Event event, double spawnerValue, double spawnerValue2, double spawnerValue3, SiteBook siteBook, long logoutPredicateValue) {
        if (clue != null) {
            double spawnerFactor4;
            double spawnerFactor = event.x - spawnerValue;
            double spawnerFactor2 = event.y - spawnerValue2;
            double spawnerFactor3 = event.z - spawnerValue3;
            double d = spawnerFactor4 = clue == Clue.SPAWNER ? 17.0 : 8.0;
            if (!(spawnerFactor * spawnerFactor + spawnerFactor2 * spawnerFactor2 + spawnerFactor3 * spawnerFactor3 <= spawnerFactor4 * spawnerFactor4)) {
                int siteBookValue = (int)Math.floor(event.x);
                int blockY = (int)Math.floor(event.y);
                int blockZ = (int)Math.floor(event.z);
                siteBook.canFlag(clue, siteBookValue, blockY, blockZ, "act:" + clue.ordinal() + ":" + siteBookValue + "," + blockY + "," + blockZ + ":" + event.ms / 60000L, logoutPredicateValue);
            }
        }
    }

    static Clue getChestPiston(Block block, int chestPistonValue, int chestPistonLimit) {
        boolean storageContainer;
        if (block == Blocks.PISTON || block == Blocks.STICKY_PISTON) {
            return Clue.MACHINE;
        }
        if (block == Blocks.NOTE_BLOCK) {
            return Clue.MACHINE;
        }
        boolean bl = storageContainer = block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block instanceof ShulkerBoxBlock;
        if (chestPistonValue != 1 || chestPistonLimit < 0) {
            return null;
        }
        if (storageContainer) {
            return Clue.STORAGE_OPENED;
        }
        if (chestPistonLimit == 0) {
            return null;
        }
        return block == Blocks.ENDER_CHEST ? Clue.CHEST_USE : null;
    }

    private void handleEspSection(ClientPlayerEntity player, SiteBook siteBook, long espSectionValue) {
        int espSectionValue2 = player.getBlockX() >> 4;
        int espSectionValue3 = player.getBlockZ() >> 4;
        try {
            block2: for (ChunkLightSnapshot chunkLightSnapshot : LightPacketCache.INSTANCE.sectionsCoordChunkLightSnaps.values()) {
                int espSectionValue4;
                if (Math.abs(chunkLightSnapshot.chunkX - espSectionValue2) > 12 || Math.abs(chunkLightSnapshot.chunkZ - espSectionValue3) > 12 || Math.abs(chunkLightSnapshot.chunkX - espSectionValue2) <= 1 && Math.abs(chunkLightSnapshot.chunkZ - espSectionValue3) <= 1) continue;
                for (int i = 1; i <= chunkLightSnapshot.verticalSections && (espSectionValue4 = (chunkLightSnapshot.sectionCoord + (i - 1)) * 16) + 15 < 16; ++i) {
                    if (chunkLightSnapshot.blockLightStatuses[i] != SectionStatus.ZEROED_PRESENT) continue;
                    siteBook.canFlag(Clue.HIDDEN_PLAYER, chunkLightSnapshot.chunkX * 16 + 8, espSectionValue4 + 8, chunkLightSnapshot.chunkZ * 16 + 8, "esp:" + chunkLightSnapshot.chunkX + "," + chunkLightSnapshot.chunkZ, espSectionValue);
                    continue block2;
                }
            }
        } catch (Throwable throwable) {
            // empty catch block
        }
    }

    public PacketSensor() {
        this.predicateSeenMap = new HashMap<Integer, Seen>();
        this.idsBlockedSeenMap = new HashMap<UUID, Seen>();
        this.idsBlockedPositionMap = new HashMap<UUID, Long>();
        this.predicatePositionMap = new HashMap<UUID, Long>();
        this.rootPositionMap = new HashMap<String, Long>();
        this.predicateUuidSet = new HashSet<UUID>();
        this.predicateArrivalList = new ArrayList<Arrival>();
    }

    public void updateAtomicConcurrent() {
        this.containerHistory.clear();
        this.selfHistory.clear();
        this.dwellTracker.clear();
        this.visitHistory.clear();
        this.explosionHistory.clear();
        this.blockMarkers.clear();
        this.chunkActivity.clear();
        this.lastLogoutEmission.clear();
        this.blockActivity.clear();
        this.machineHistory.clear();
        this.spawnerHistory.clear();
        this.naturalMarkers.clear();
        this.ownChanges.clear();
        this.concurrentLinkedQueue.clear();
        this.atomicInteger.set(0);
        this.predicateSeenMap.clear();
        this.idsBlockedSeenMap.clear();
        this.idsBlockedPositionMap.clear();
        this.predicatePositionMap.clear();
        this.rootPositionMap.clear();
        this.predicateArrivalList.clear();
    }

    record Event(Kind kind, String name, int a, int b, double x, double y, double z, UUID id, int[] ids, long ms) {
    }

    static enum Kind {
        SOUND,
        WORLD_EVENT,
        BLOCK_EVENT,
        BLOCK_ACTIVITY,
        EXPLOSION,
        DESTROY,
        REMOVE,
        LEFT,
        JOIN;

    }

    private record Seen(UUID id, String name, double x, double y, double z, long ms, boolean blocked) {
    }

    private record Arrival(UUID id, String name, int x, int y, int z, long due) {
    }
}

