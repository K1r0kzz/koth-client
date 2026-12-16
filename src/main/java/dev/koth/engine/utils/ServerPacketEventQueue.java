/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.ConnectionTimeUtils;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.network.packet.BundlePacket;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockBreakingProgressS2CPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityAnimationS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public final class ServerPacketEventQueue {
    private static final byte TOTEM_STATUS_BYTE = 35;
    public static final String UNKNOWN_DAMAGE_TYPE = "?";
    private final AtomicInteger queuedEventCount;
    private final ConcurrentLinkedQueue<Object> pendingEvents = new ConcurrentLinkedQueue();

    private void enqueueEvent(Object obj) {
        if (this.queuedEventCount.incrementAndGet() > 2048) {
            this.queuedEventCount.decrementAndGet();
        } else {
            this.pendingEvents.add(obj);
        }
    }

    public void clearPendingEvents() {
        while (this.pendingEvents.poll() != null) {
            this.queuedEventCount.decrementAndGet();
        }
    }

    static boolean isRelevantBlockState(BlockState blockState) {
        return blockState == null ? false : blockState.isAir() || blockState.isOf(Blocks.RESPAWN_ANCHOR) || blockState.isOf(Blocks.GLOWSTONE) || blockState.isOf(Blocks.OBSIDIAN) || blockState.isOf(Blocks.CRYING_OBSIDIAN);
    }

    public ServerPacketEventQueue() {
        this.queuedEventCount = new AtomicInteger();
    }

    private void queueEventFromPacket(Packet<?> packet) {
        if (packet != null) {
            BlockBreakingProgressS2CPacket blockBreakingProgressS2CPack;
            if (packet instanceof EntityStatusS2CPacket) {
                EntityStatusS2CPacket entityStatusS2CPacket = (EntityStatusS2CPacket)packet;
                if (entityStatusS2CPacket.getStatus() == 35) {
                    this.enqueueEvent(entityStatusS2CPacket);
                }
            } else if (packet instanceof EntityDamageS2CPacket) {
                EntityDamageS2CPacket entityDamageS2CPacket = (EntityDamageS2CPacket)packet;
                this.enqueueEvent(new EntityDamage(entityDamageS2CPacket.entityId(), entityDamageS2CPacket.sourceCauseId(), entityDamageS2CPacket.sourceDirectId(), entityDamageS2CPacket.sourcePosition().orElse(null), ServerPacketEventQueue.getDamageTypeName((RegistryEntry<DamageType>)entityDamageS2CPacket.sourceType())));
            } else if (packet instanceof EntitySpawnS2CPacket) {
                EntitySpawnS2CPacket entitySpawnS2CPacket = (EntitySpawnS2CPacket)packet;
                EntityType entityType = entitySpawnS2CPacket.getEntityType();
                if (entityType == EntityType.END_CRYSTAL || entityType == EntityType.ENDER_PEARL) {
                    this.enqueueEvent(new Spawn(entitySpawnS2CPacket.getEntityId(), entityType, entitySpawnS2CPacket.getX(), entitySpawnS2CPacket.getY(), entitySpawnS2CPacket.getZ(), entitySpawnS2CPacket.getEntityData()));
                }
            } else if (packet instanceof EntitiesDestroyS2CPacket) {
                EntitiesDestroyS2CPacket entitiesDestroyS2CPacket = (EntitiesDestroyS2CPacket)packet;
                this.enqueueEvent(new Destroy(entitiesDestroyS2CPacket.getEntityIds().toIntArray()));
            } else if (packet instanceof ExplosionS2CPacket) {
                ExplosionS2CPacket explosionS2CPacket = (ExplosionS2CPacket)packet;
                this.enqueueEvent(new Boom(explosionS2CPacket.center(), explosionS2CPacket.radius()));
            } else if (packet instanceof EntityAnimationS2CPacket) {
                EntityAnimationS2CPacket entityAnimationS2CPacket = (EntityAnimationS2CPacket)packet;
                if (entityAnimationS2CPacket.getAnimationId() == 0) {
                    this.enqueueEvent(new Swing(entityAnimationS2CPacket.getEntityId()));
                }
            } else if (packet instanceof WorldTimeUpdateS2CPacket) {
                this.enqueueEvent(new TimeUpdate(ConnectionTimeUtils.getTimeTimeMillis()));
            } else if (packet instanceof BlockUpdateS2CPacket) {
                BlockUpdateS2CPacket blockUpdateS2CPacket = (BlockUpdateS2CPacket)packet;
                this.queueBlockChange(blockUpdateS2CPacket.getPos(), blockUpdateS2CPacket.getState());
            } else if (packet instanceof ChunkDeltaUpdateS2CPacket) {
                ChunkDeltaUpdateS2CPacket chunkDeltaUpdateS2CPacket = (ChunkDeltaUpdateS2CPacket)packet;
                chunkDeltaUpdateS2CPacket.visitUpdates(this::queueBlockChange);
            } else if (packet instanceof BlockBreakingProgressS2CPacket && (blockBreakingProgressS2CPack = (BlockBreakingProgressS2CPacket)packet).getPos() != null) {
                this.enqueueEvent(new Dig(blockBreakingProgressS2CPack.getEntityId(), blockBreakingProgressS2CPack.getPos().toImmutable(), blockBreakingProgressS2CPack.getProgress()));
            }
        }
    }

    public int drainEvents(World world, Consumer<Event> consumer, int atomicConcurrentLimit) {
        Object concurrentlinkedqueue;
        if (consumer == null) {
            return 0;
        }
        int atomicConcurrent = 0;
        while (atomicConcurrent < atomicConcurrentLimit && (concurrentlinkedqueue = this.pendingEvents.poll()) != null) {
            this.queuedEventCount.decrementAndGet();
            Event entity = ServerPacketEventQueue.toEvent(world, concurrentlinkedqueue);
            if (entity == null) continue;
            consumer.accept(entity);
            ++atomicConcurrent;
        }
        return atomicConcurrent;
    }

    static String getDamageTypeName(RegistryEntry<DamageType> registryEntry) {
        return registryEntry == null ? UNKNOWN_DAMAGE_TYPE : registryEntry.getKey().map(registryKey -> registryKey.getValue().getPath()).orElse(UNKNOWN_DAMAGE_TYPE);
    }

    public static boolean isOutsideZeroToNine(int cpacketEntityLimit) {
        return cpacketEntityLimit < 0 || cpacketEntityLimit > 9;
    }

    public void onPacketReceived(Packet<?> packet) {
        if (!(packet instanceof BundlePacket)) {
            this.queueEventFromPacket(packet);
        } else {
            BundlePacket bundlePacket = (BundlePacket)packet;
            for (Packet packet3 : (Iterable<Packet>)(Object)(bundlePacket.getPackets())) {
                this.queueEventFromPacket(packet3);
            }
        }
    }

    private void queueBlockChange(BlockPos pos2, BlockState blockState) {
        if (pos2 != null && ServerPacketEventQueue.isRelevantBlockState(blockState)) {
            this.enqueueEvent(new BlockChange(pos2.toImmutable(), blockState));
        }
    }

    private static Event toEvent(World world, Object obj) {
        if (obj instanceof Event) {
            Event entity = (Event)obj;
            return entity;
        }
        if (obj instanceof EntityStatusS2CPacket) {
            EntityStatusS2CPacket entityStatusS2CPacket = (EntityStatusS2CPacket)obj;
            if (world == null) {
                return null;
            }
            Entity entity2 = entityStatusS2CPacket.getEntity(world);
            return entity2 == null ? null : new Pop(entity2.getId());
        }
        return null;
    }

    public record EntityDamage(int entityId, int causeId, int directId, Vec3d source, String type) implements Event
    {
        public EntityDamage(int causeId, int entityId, int directId, Vec3d source) {
            this(causeId, entityId, directId, source, ServerPacketEventQueue.UNKNOWN_DAMAGE_TYPE);
        }
    }

    public record Spawn(int entityId, EntityType<?> type, double x, double y, double z, int data) implements Event
    {
    }

    public record Destroy(int[] ids) implements Event
    {
    }

    public record Boom(Vec3d center, float radius) implements Event
    {
    }

    public record Swing(int entityId) implements Event
    {
    }

    public record TimeUpdate(long atMs) implements Event
    {
    }

    public record Dig(int breakerId, BlockPos pos, int stage) implements Event
    {
    }

    public static sealed interface Event
    permits Pop, EntityDamage, Spawn, Destroy, Boom, Swing, TimeUpdate, BlockChange, Dig {
    }

    public record BlockChange(BlockPos pos, BlockState state) implements Event
    {
    }

    public record Pop(int entityId) implements Event
    {
    }
}

