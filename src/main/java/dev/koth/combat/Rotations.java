package dev.koth.combat;


import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;

/** Server-side rotation manager (Pvp Renderer2D, held in Pvp.o). */
public final class Rotations {
    private static final float MAX_RELEASE = 300.0F;
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final CopyOnWriteArrayList<Rotation.Source> sources = new CopyOnWriteArrayList<>();
    private static final List<Runnable> nextTick = new CopyOnWriteArrayList<>();
    private static Rotation current, last, release, sent;
    private static boolean acted;
    /** Auto Mace hits this tick with its own rotation; see {@link #hold}. */
    private static boolean held;
    private Rotations() {}

    /**
     * While held, no module here may turn, hit or place until the next tick: the attack of this tick was decided with the
     * Silent Aim rotation of dev.koth.simon.rotation.RotationManager, so exactly that one has to go out with it.
     */
    static void hold(boolean hold) { held = hold; }
    public static boolean held() { return held; }

    public static void add(Rotation.Source source) {
        if (sources.addIfAbsent(source)) sources.sort(Comparator.comparingInt(Rotation.Source::priority).reversed());
    }
    public static void remove(Rotation.Source source) { sources.remove(source); }
    /** Forces a rotation until the next tick decides again. */
    public static void set(Rotation rotation) { if (!held) current = rotation; }
    public static void clear() { current = null; release = null; }
    public static Rotation current() { return current; }
    /** The rotation the server saw last (null when the player's own one is used). */
    public static Rotation last() { return last; }
    public static Rotation lastSent() { return sent; }
    /** Renderer2D.a_RenderBatch: rotation towards a point from the last server rotation, 90 degrees per tick at most. */
    public static Rotation limitedTowards(net.minecraft.util.math.Vec3d point) {
        var base = last != null ? last : new Rotation(mc.player.getYaw(), mc.player.getPitch());
        return Aim.limited(base, point, 90.0F);
    }
    /** Something used an item / hand this tick (Pvp Renderer2D.g(true)). */
    public static void acted() { acted = true; }
    public static boolean actedThisTick() { return acted; }
    public static void runNextTick(Runnable runnable) { if (runnable != null) nextTick.add(runnable); }

    // ---- exclusive rotation lock (Renderer2D j/k/l), used by the pearl catch modules ----------
    private static Object lockOwner, lockWorld;
    private static Rotation locked;

    /** Renderer2D.c_boolean: rotating is possible (no vehicle, camera on the player, no freecam). */
    public static boolean canRotate() {
        return mc.player != null && mc.world != null && !mc.player.hasVehicle() && mc.getCameraEntity() == mc.player
            && !Port.enabled("Freecam");
    }
    /** Claims (or refreshes) the lock with a rotation. False if someone else owns it. */
    public static synchronized boolean claim(Object owner, Rotation rotation) {
        if (owner == null || rotation == null) return false;
        if (!canRotate()) { unlock(); return false; }
        if (lockWorld != mc.world) unlock();
        if (lockOwner != null && lockOwner != owner) return false;
        lockOwner = owner;
        locked = new Rotation(rotation.yaw, rotation.pitch);
        lockWorld = mc.world;
        return true;
    }
    public static synchronized boolean holds(Object owner) {
        if (owner == null || locked == null) return false;
        if (lockWorld != mc.world || !canRotate()) unlock();
        return lockOwner == owner && locked != null;
    }
    public static synchronized Rotation locked() {
        if (locked == null) return null;
        if (lockWorld != mc.world || !canRotate()) unlock();
        return locked == null ? null : new Rotation(locked.yaw, locked.pitch);
    }
    public static synchronized void release(Object owner) { if (owner != null && lockOwner == owner) unlock(); }
    private static void unlock() { lockOwner = null; locked = null; lockWorld = null; }
    static synchronized void joined() { unlock(); }
    static synchronized void tickHead() { if (lockWorld != null && lockWorld != mc.world) unlock(); }

    static void tick() {
        acted = false;
        if (held) {
            // Queued slot changes wait too: they would swap the mace away before the hit.
            var manager = dev.koth.simon.rotation.RotationManager.INSTANCE;
            current = release = sent = null;
            last = mc.player == null ? null : new Rotation(manager.getManagedYaw(), manager.getManagedPitch());
            return;
        }
        if (!nextTick.isEmpty()) {
            var queued = new ArrayList<>(nextTick);
            nextTick.clear();
            for (var runnable : queued) {
                try { runnable.run(); } catch (Throwable ignored) {}
            }
        }
        var player = mc.player;
        if (player == null) { last = null; sent = null; return; }
        if (sources.isEmpty() && current == null && release == null) { last = null; sent = null; return; }
        if (last == null) last = new Rotation(player.getYaw(), player.getPitch());
        boolean wanted = false, had = current != null, actedBefore = acted;
        int winner = 0;
        // Highest priority first. Only one rotation is sent per tick: once a module aims, lower priorities wait, and once
        // it hits or places, nobody else may replace the rotation it did that with.
        for (var source : sources) {
            if (wanted && source.priority() < winner) break;
            var rotation = source.rotation();
            if (rotation == null) continue;
            current = rotation;
            wanted = true;
            winner = source.priority();
            if (acted && !actedBefore) break;
        }
        if (!wanted && current != null) {
            float difference = Math.abs(current.yaw - player.getYaw());
            if (difference > MAX_RELEASE) {
                current = new Rotation(current.yaw - MAX_RELEASE * Math.signum(current.yaw - player.getYaw()), current.pitch);
            } else current = null;
        }
        if (had && current == null) {
            release = new Rotation(player.getYaw() + (float)(Math.random() * 0.06 - 0.03),
                player.getPitch() + (float)(Math.random() * 0.06 - 0.03));
        } else if (current != null) release = null;
        last = current != null ? current : release;
    }

    static void motion(PortModule.Motion motion) {
        if (current != null) motion.set(current.yaw, current.pitch);
        else if (release != null) { motion.set(release.yaw, release.pitch); release = null; }
        sent = current;
    }

    /** Use-item packets carry the rotation too; keep it consistent with the spoofed one. */
    static Packet<?> outbound(Packet<?> packet) {
        if (!held && packet instanceof PlayerInteractItemC2SPacket use) {
            var rotation = locked();
            if (rotation == null) rotation = current != null ? current : release;
            if (rotation != null) {
                return new PlayerInteractItemC2SPacket(use.getHand(), use.getSequence(), rotation.yaw, rotation.pitch);
            }
        }
        return packet;
    }

    static void reset() { sources.clear(); nextTick.clear(); current = last = release = sent = null; }
}
