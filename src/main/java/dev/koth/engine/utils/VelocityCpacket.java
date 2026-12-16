/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.utils;

import dev.koth.engine.utils.ConnectionTimeUtils;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.network.packet.BundlePacket;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.util.math.Vec3d;

public final class VelocityCpacket {
    private final ConcurrentLinkedQueue<Velocity> concurrentLinkedQueue = new ConcurrentLinkedQueue();
    private volatile int latestVelocityTick;
    private final AtomicInteger atomicInteger = new AtomicInteger();

    public int getAtomicConcurrent(Consumer<Velocity> consumer, int atomicConcurrentLimit) {
        Velocity concurrentlinkedqueue;
        int atomicConcurrent;
        for (atomicConcurrent = 0; atomicConcurrent < atomicConcurrentLimit && (concurrentlinkedqueue = this.concurrentLinkedQueue.poll()) != null; ++atomicConcurrent) {
            this.atomicInteger.decrementAndGet();
            if (consumer == null) continue;
            consumer.accept(concurrentlinkedqueue);
        }
        return atomicConcurrent;
    }

    public void handlePackets(Packet<?> packet) {
        if (!(packet instanceof BundlePacket)) {
            this.handleAtomicInteger(packet);
        } else {
            BundlePacket bundlePacket = (BundlePacket)packet;
            for (Packet packet3 : (Iterable<Packet>)(Object)(bundlePacket.getPackets())) {
                this.handleAtomicInteger(packet3);
            }
        }
    }

    public void setValue(int value) {
        this.latestVelocityTick = value;
    }

    public void updateAtomicConcurrent() {
        while (this.concurrentLinkedQueue.poll() != null) {
            this.atomicInteger.decrementAndGet();
        }
    }

    private void handleAtomicInteger(Packet<?> packet) {
        if (packet instanceof EntityVelocityUpdateS2CPacket) {
            Vec3d velocity;
            EntityVelocityUpdateS2CPacket entityVelocityUpdateS2CPacke = (EntityVelocityUpdateS2CPacket)packet;
            int entityId = entityVelocityUpdateS2CPacke.getEntityId();
            int atomicIntegerValue = this.latestVelocityTick;
            if ((atomicIntegerValue == Integer.MIN_VALUE || atomicIntegerValue == entityId) && (velocity = entityVelocityUpdateS2CPacke.getVelocity()) != null && Double.isFinite(velocity.x) && Double.isFinite(velocity.y) && Double.isFinite(velocity.z)) {
                while (this.atomicInteger.get() >= 256 && this.concurrentLinkedQueue.poll() != null) {
                    this.atomicInteger.decrementAndGet();
                }
                this.concurrentLinkedQueue.add(new Velocity(entityId, velocity, ConnectionTimeUtils.getTimeTimeMillis()));
                this.atomicInteger.incrementAndGet();
            }
        }
    }

    public VelocityCpacket() {
        this.latestVelocityTick = Integer.MIN_VALUE;
    }

    public record Velocity(int entityId, Vec3d velocity, long atMs) {
    }
}

