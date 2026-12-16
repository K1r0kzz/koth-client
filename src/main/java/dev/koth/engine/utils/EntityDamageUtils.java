/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.ConnectionTimeUtils;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.BundlePacket;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;

public final class EntityDamageUtils {
    private static final MinecraftClient entityDamageMinecraftClient = MinecraftClient.getInstance();
    private static final Ring HURT_TIME_RING = new Ring(20);
    private static final Map<Integer, Hurt> HURT_BY_ENTITY_ID = new ConcurrentHashMap<Integer, Hurt>();
    private static final Object HURT_LOCK = new Object();
    private static long lastHurtTimeMs;
    private static int hurtValue;
    private static long entityDamageValue;
    private static volatile long sourceEntityCount;
    private static volatile int localPlayerId;
    private static volatile int cachedHurtTimeLimit;

    public static long getTime() {
        return HURT_TIME_RING.getValue() > 0 ? HURT_TIME_RING.getTimes() : (long)EntityDamageUtils.getCachedHurtTimeLimit();
    }

    public static int getHurtTime(Entity entity) {
        int n;
        if (entity instanceof LivingEntity) {
            LivingEntity livingEntity = (LivingEntity)entity;
            n = livingEntity.hurtTime;
        } else {
            n = 0;
        }
        return n;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void handleTimeHurt(Entity entity) {
        ClientPlayerEntity player = EntityDamageUtils.entityDamageMinecraftClient.player;
        if (player != null) {
            localPlayerId = player.getId();
        }
        if (entity instanceof LivingEntity) {
            LivingEntity livingEntity = (LivingEntity)entity;
            if (livingEntity.hurtTime <= 0) {
                long timeTimeMillis = ConnectionTimeUtils.getTimeTimeMillis();
                Object object = HURT_LOCK;
                synchronized (object) {
                    if (timeTimeMillis - entityDamageValue > 400L) {
                        hurtValue = entity.getId();
                        lastHurtTimeMs = timeTimeMillis;
                        entityDamageValue = timeTimeMillis;
                    }
                }
            }
        }
    }

    static boolean canFlag(long entityDamageLimit) {
        return entityDamageLimit >= 0L && entityDamageLimit < 500L;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void updateTime() {
        HURT_TIME_RING.update();
        HURT_BY_ENTITY_ID.clear();
        cachedHurtTimeLimit = 0;
        Object object = HURT_LOCK;
        synchronized (object) {
            hurtValue = -1;
            entityDamageValue = 0L;
        }
    }

    private EntityDamageUtils() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void handleSourceEntity(Packet<?> packet, long sourceEntityValue) {
        block8: {
            block7: {
                if (!(packet instanceof BundlePacket)) break block7;
                BundlePacket bundlePacket = (BundlePacket)packet;
                for (Packet packet3 : (Iterable<Packet>)(Object)(bundlePacket.getPackets())) {
                    EntityDamageUtils.handleSourceEntity(packet3, sourceEntityValue);
                }
                break block8;
            }
            if (!(packet instanceof EntityDamageS2CPacket)) break block8;
            EntityDamageS2CPacket entityDamageS2CPacket = (EntityDamageS2CPacket)packet;
            HURT_BY_ENTITY_ID.put(entityDamageS2CPacket.entityId(), new Hurt(sourceEntityValue, sourceEntityCount));
            int localPlayerId3 = localPlayerId;
            if (localPlayerId3 != -1 && (entityDamageS2CPacket.sourceCauseId() == localPlayerId3 || entityDamageS2CPacket.sourceDirectId() == localPlayerId3)) {
                Object object = HURT_LOCK;
                synchronized (object) {
                    if (hurtValue == entityDamageS2CPacket.entityId()) {
                        long entityDamageLimit = sourceEntityValue - lastHurtTimeMs;
                        hurtValue = -1;
                        if (EntityDamageUtils.canFlag(entityDamageLimit)) {
                            HURT_TIME_RING.handleTimes(entityDamageLimit);
                        }
                    }
                }
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void updateTimeInstance() {
        ++sourceEntityCount;
        ClientPlayerEntity player = EntityDamageUtils.entityDamageMinecraftClient.player;
        localPlayerId = player != null ? player.getId() : -1;
        cachedHurtTimeLimit = EntityDamageUtils.getMax(player);
        long entityDamageValue = ConnectionTimeUtils.getTimeTimeMillis();
        Object object = HURT_LOCK;
        synchronized (object) {
            if (hurtValue != -1 && entityDamageValue - lastHurtTimeMs >= 500L) {
                hurtValue = -1;
            }
        }
        if (sourceEntityCount % 100L == 0L && !HURT_BY_ENTITY_ID.isEmpty()) {
            HURT_BY_ENTITY_ID.values().removeIf(hurt -> entityDamageValue - hurt.ms() > 10000L);
        }
    }

    public static int getMin(int entityDamageValue) {
        Hurt hurt = HURT_BY_ENTITY_ID.get(entityDamageValue);
        return hurt == null ? Integer.MAX_VALUE : (int)Math.min(Integer.MAX_VALUE, Math.max(0L, sourceEntityCount - hurt.tick()));
    }

    public static int getValue() {
        return HURT_TIME_RING.getValue();
    }

    public static boolean isFlag() {
        return HURT_TIME_RING.getValue() > 0;
    }

    private static int getMax(ClientPlayerEntity player) {
        ClientPlayNetworkHandler networkHandler = entityDamageMinecraftClient.getNetworkHandler();
        if (networkHandler != null && player != null) {
            PlayerListEntry playerListEntry = networkHandler.getPlayerListEntry(player.getUuid());
            return playerListEntry == null ? 0 : Math.max(0, playerListEntry.getLatency());
        }
        return 0;
    }

    static int getValue(long entityDamageBound) {
        return (int)Math.round((double)Math.max(0L, entityDamageBound) / 50.0);
    }

    public static int getMax(LivingEntity livingEntity) {
        return livingEntity == null ? 0 : Math.max(0, livingEntity.timeUntilRegen - 10);
    }

    public static int getCachedHurtTimeLimit() {
        return cachedHurtTimeLimit;
    }

    public static int getValueInt() {
        return EntityDamageUtils.getValue(EntityDamageUtils.getTime());
    }

    public static long getTime(int entityDamageValue) {
        Hurt hurt = HURT_BY_ENTITY_ID.get(entityDamageValue);
        return hurt == null ? -1L : hurt.ms();
    }

    static {
        hurtValue = -1;
        localPlayerId = -1;
    }

    static final class Ring {
        private final long[] ringTable;
        private int ringSampleCount;
        private int ringValue;

        synchronized void handleTimes(long ringValue) {
            this.ringTable[this.ringValue] = ringValue;
            this.ringValue = (this.ringValue + 1) % this.ringTable.length;
            if (this.ringSampleCount < this.ringTable.length) {
                ++this.ringSampleCount;
            }
        }

        Ring(int ringSize) {
            this.ringTable = new long[ringSize];
        }

        synchronized long getTimes() {
            if (this.ringSampleCount == 0) {
                return 0L;
            }
            long ringTotal = 0L;
            for (int i = 0; i < this.ringSampleCount; ++i) {
                ringTotal += this.ringTable[i];
            }
            return Math.round((double)ringTotal / (double)this.ringSampleCount);
        }

        synchronized int getValue() {
            return this.ringSampleCount;
        }

        synchronized void update() {
            this.ringSampleCount = 0;
            this.ringValue = 0;
        }
    }

    private record Hurt(long ms, long tick) {
    }
}

