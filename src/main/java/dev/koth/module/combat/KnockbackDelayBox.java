package dev.koth.module.combat;

import dev.koth.combat.Render3D;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityPositionS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionSyncS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityS2CPacket;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.slf4j.LoggerFactory;

/**
 * Knockback Delay holds inbound packets, so the enemies you see stand where they were when the hold began. This draws
 * a box where each enemy really is: its last server position plus every movement packet still held in the queue.
 * The box glides to its spot and fades in and out with the hold.
 */
public final class KnockbackDelayBox {
    private static final double GLIDE = 22.0;
    private static final double FADE = 9.0;
    /** Enemies this close get a box whenever the delay holds packets. */
    private static final double RANGE = 16.0;
    /** How many packets the delay held at the last frame; 0 means it is not holding. */
    private static int heldCount;

    private static Object module;
    private static Object renderSetting, colorSetting;
    private static Method isEnabled, renderOn, colorOf;
    private static Object queueLock;
    private static Field queueDeque, entryObject;
    private static boolean failed;

    private static final Map<Integer, Shown> shown = new HashMap<>();
    private static long lastFrame;

    private static final class Shown {
        Vec3d pos;
        double alpha;
        float width, height;
        Shown(Vec3d pos) { this.pos = pos; }
    }

    private KnockbackDelayBox() {}

    /** Called from the engine KnockbackDelay constructor: adds the "Render Box" and "Box Color" settings. */
    public static void attach(Object knockbackDelay) {
        module = knockbackDelay;
        try {
            ClassLoader loader = knockbackDelay.getClass().getClassLoader();
            Class<?> moduleType = Class.forName("dev.koth.engine.core.Module", true, loader);
            Class<?> settingType = Class.forName("dev.koth.engine.config.ConfigSetting", true, loader);
            Class<?> booleanType = Class.forName("dev.koth.engine.config.BooleanSetting", true, loader);
            Class<?> colorType = Class.forName("dev.koth.engine.config.ColorSetting", true, loader);
            renderSetting = booleanType.getConstructor(String.class, String.class, boolean.class)
                .newInstance("Render Box", "Draw a box where enemies really are while knockback is held", true);
            colorSetting = colorType.getConstructor(String.class, String.class, int.class)
                .newInstance("Box Color", "Color of the real position box", 0xFFFF4D6D);
            Method add = moduleType.getMethod("addSetting", settingType);
            add.invoke(knockbackDelay, renderSetting);
            add.invoke(knockbackDelay, colorSetting);
            isEnabled = moduleType.getMethod("isEnabled");
            renderOn = booleanType.getMethod("isEnabled");
            colorOf = colorType.getMethod("getColor");
        } catch (ReflectiveOperationException | RuntimeException failure) {
            failed = true;
            LoggerFactory.getLogger("KOTH").warn("Could not add the Knockback Delay box settings", failure);
        }
    }

    /** Draws inside the engine 3D batch. */
    public static void render() {
        long now = System.nanoTime();
        double dt = lastFrame == 0 ? 0.016 : Math.min(0.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (failed || module == null || mc.world == null || mc.player == null) { shown.clear(); return; }
        Map<Integer, Vec3d> real;
        int color;
        try {
            boolean on = (boolean) isEnabled.invoke(module) && (boolean) renderOn.invoke(renderSetting);
            if (!on) { shown.clear(); return; }
            real = realPositions(mc);
            color = (int) colorOf.invoke(colorSetting);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            failed = true;
            LoggerFactory.getLogger("KOTH").warn("Knockback Delay box stopped", failure);
            return;
        }

        // While the delay holds packets, every enemy near you gets a box at their real spot: moved by the movement
        // packets still held, or at the last position the server sent when none of theirs are held.
        Map<Integer, Vec3d> targets = new HashMap<>();
        if (heldCount > 0) {
            for (PlayerEntity player : mc.world.getPlayers()) {
                if (player == mc.player || player.isSpectator() || !player.isAlive()) continue;
                if (player.squaredDistanceTo(mc.player) > RANGE * RANGE && !real.containsKey(player.getId())) continue;
                targets.put(player.getId(), real.getOrDefault(player.getId(), player.getTrackedPosition().getPos()));
            }
        }
        for (var target : targets.entrySet()) {
            Entity entity = mc.world.getEntityById(target.getKey());
            if (entity == null) continue;
            Shown box = shown.computeIfAbsent(target.getKey(), id -> new Shown(entity.getLerpedPos(1.0F)));
            box.width = entity.getWidth();
            box.height = entity.getHeight();
        }

        double glide = 1.0 - Math.exp(-GLIDE * dt);
        double fade = 1.0 - Math.exp(-FADE * dt);
        int rgb = color & 0xFFFFFF;
        for (Iterator<Map.Entry<Integer, Shown>> it = shown.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Shown box = entry.getValue();
            Vec3d target = targets.get(entry.getKey());
            Entity entity = mc.world.getEntityById(entry.getKey());
            if (entity == null) { it.remove(); continue; }
            if (target != null) box.pos = box.pos.lerp(target, glide);
            box.alpha += ((target != null ? 1.0 : 0.0) - box.alpha) * fade;
            if (target == null && box.alpha < 0.02) { it.remove(); continue; }
            draw(entity, box, rgb);
        }
    }

    /**
     * One enemy: a soft filled box with a crisp edge and a faint outer shell, a ring on the ground under it, and a
     * thin line from where you see them to where they really are once the two drift apart. It grows in as it fades in.
     */
    private static void draw(Entity entity, Shown box, int rgb) {
        double a = box.alpha;
        double grow = 0.88 + 0.12 * a;
        double half = (box.width / 2.0 + 0.05) * grow;
        double height = (box.height + 0.05) * grow;
        Vec3d at = box.pos;
        Box shape = new Box(at.x - half, at.y, at.z - half, at.x + half, at.y + height, at.z + half);
        Render3D.box(shape, shade(rgb, 0x2E, a), shade(rgb, 0xF0, a));
        Render3D.box(shape.expand(0.04), shade(rgb, 0x0E, a), shade(rgb, 0x46, a));
        Render3D.ring(at, (float) (half * 1.7), shade(rgb, 0x50, a), shade(rgb, 0xC8, a));

        Vec3d seen = entity.getLerpedPos(1.0F);
        if (seen.squaredDistanceTo(at) > 0.15 * 0.15) {
            Vec3d middle = new Vec3d(0, box.height * 0.5, 0);
            Render3D.line(seen.add(middle), at.add(middle), shade(rgb, 0x9A, a), 1.5F);
        }
    }

    private static int shade(int rgb, int alpha, double factor) {
        return ((int) Math.round(alpha * Math.clamp(factor, 0, 1)) << 24) | rgb;
    }

    /** Entity id -> server position, for players moved by packets still held in the inbound queue. */
    private static Map<Integer, Vec3d> realPositions(MinecraftClient mc) throws ReflectiveOperationException {
        Map<Integer, Vec3d> result = new HashMap<>();
        if (queueDeque == null) bindQueue();
        Object queue = queueHolder;
        Object[] held;
        synchronized (queueLock) {
            ArrayDeque<?> deque = (ArrayDeque<?>) queueDeque.get(queue);
            held = deque.toArray();
        }
        heldCount = held.length;
        for (Object entry : held) {
            if (entryObject == null) {
                entryObject = entry.getClass().getDeclaredField("object");
                entryObject.setAccessible(true);
            }
            if (!(entryObject.get(entry) instanceof Packet<?> packet)) continue;
            apply(mc, packet, result);
        }
        return result;
    }

    private static Object queueHolder;

    private static void bindQueue() throws ReflectiveOperationException {
        Class<?> inbound = Class.forName("dev.koth.engine.utils.ConnectionTimeUtils$Inbound", true, module.getClass().getClassLoader());
        Field lock = inbound.getDeclaredField("QUEUE_LOCK");
        lock.setAccessible(true);
        queueLock = lock.get(null);
        Field queue = inbound.getDeclaredField("INBOUND_PACKET_QUEUE");
        queue.setAccessible(true);
        queueHolder = queue.get(null);
        Field deque = queueHolder.getClass().getDeclaredField("arrayDeque");
        deque.setAccessible(true);
        queueDeque = deque;
    }

    private static void apply(MinecraftClient mc, Packet<?> packet, Map<Integer, Vec3d> positions) {
        if (packet instanceof EntityS2CPacket move) {
            if (!move.isPositionChanged()) return;
            Entity entity = move.getEntity(mc.world);
            if (!(entity instanceof PlayerEntity) || entity == mc.player) return;
            Vec3d base = positions.getOrDefault(entity.getId(), entity.getTrackedPosition().getPos());
            positions.put(entity.getId(), base.add(move.getDeltaX() / 4096.0, move.getDeltaY() / 4096.0, move.getDeltaZ() / 4096.0));
        } else if (packet instanceof EntityPositionSyncS2CPacket sync) {
            if (isEnemy(mc, sync.id())) positions.put(sync.id(), sync.values().position());
        } else if (packet instanceof EntityPositionS2CPacket teleport) {
            int id = teleport.entityId();
            if (!isEnemy(mc, id)) return;
            Entity entity = mc.world.getEntityById(id);
            Vec3d base = positions.getOrDefault(id, entity.getTrackedPosition().getPos());
            Vec3d to = teleport.change().position();
            var relatives = teleport.relatives();
            positions.put(id, new Vec3d(
                relatives.contains(PositionFlag.X) ? base.x + to.x : to.x,
                relatives.contains(PositionFlag.Y) ? base.y + to.y : to.y,
                relatives.contains(PositionFlag.Z) ? base.z + to.z : to.z));
        }
    }

    private static boolean isEnemy(MinecraftClient mc, int id) {
        Entity entity = mc.world.getEntityById(id);
        return entity instanceof PlayerEntity && entity != mc.player;
    }
}
