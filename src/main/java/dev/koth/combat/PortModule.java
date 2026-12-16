package dev.koth.combat;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.util.math.Box;

/**
 * Base of every ported Pvp module. Settings are read live from KOTH through {@link PortHost};
 * the hooks mirror the Pvp events (the event name is noted on each hook).
 */
public abstract class PortModule {
    public static final Random RANDOM = new Random();
    protected static final MinecraftClient mc = MinecraftClient.getInstance();
    public final String name;
    private final Map<String, Float> rolled = new HashMap<>();
    boolean active;

    protected PortModule(String name) { this.name = name; }

    // ---- state -------------------------------------------------------------------------------
    public final boolean isEnabled() { return Port.host != null && Port.host.enabled(name); }
    /** Pvp Module.toggle(): switches the module off (or on) through KOTH. */
    public final void toggle() { if (Port.host != null) Port.host.setEnabled(name, !isEnabled()); }
    public final void notice(String message) { if (Port.host != null) Port.host.notify(name, message); }
    protected static boolean inGame() { return mc.player != null && mc.world != null; }

    // ---- settings ----------------------------------------------------------------------------
    protected final JsonElement raw(String key) {
        var value = Port.host == null ? null : Port.host.value(name, key);
        if (value == null) throw new IllegalStateException(name + " has no setting " + key);
        return value;
    }
    protected final boolean bool(String key) { return raw(key).getAsBoolean(); }
    protected final float num(String key) { return raw(key).getAsFloat(); }
    protected final int integer(String key) { return Math.round(raw(key).getAsFloat()); }
    protected final String mode(String key) { return raw(key).getAsString(); }
    protected final boolean is(String key, String option) { return mode(key).equals(option); }
    protected final boolean multi(String key, String option) {
        var value = raw(key);
        return value.isJsonArray() && value.getAsJsonArray().contains(new JsonPrimitive(option));
    }
    protected final int key(String key) {
        var value = raw(key);
        try { return value.getAsInt(); } catch (RuntimeException error) { return -1; }
    }
    protected final int color(String key) {
        String text = raw(key).getAsString().replace("#", "");
        long parsed = Long.parseLong(text, 16);
        return text.length() <= 6 ? (int)(0xFF000000L | parsed) : (int)parsed;
    }
    /** Pvp RangeSetting: low/high pair with a rolled value that is re-drawn on reroll(). */
    protected final Range range(String key) { return new Range(key); }

    public final class Range {
        private final String key;
        private Range(String key) { this.key = key; }
        public float low() { return raw(key).getAsJsonArray().get(0).getAsFloat(); }
        public float high() { return raw(key).getAsJsonArray().get(1).getAsFloat(); }
        public float rolled() {
            float value = rolled.computeIfAbsent(key, k -> low());
            return Math.max(low(), Math.min(high(), value));
        }
        public void reroll() {
            float low = low(), high = high();
            rolled.put(key, Math.max(low, Math.min(high, low + RANDOM.nextFloat() * (high - low))));
        }
    }

    // ---- lifecycle ---------------------------------------------------------------------------
    public void onEnable() {}
    public void onDisable() {}

    // ---- hooks (Pvp event in brackets) --------------------------------------------------
    /** [TickEvent19] client tick, after the HUD tick. */
    public void onTick() {}
    /** [TickEvent24] once per rendered frame (smoothed aiming). */
    public void onFrame() {}
    /** [TickEvent4] head of the client tick. */
    public void onTickHead() {}
    /** Head of the client tick, after the Silent Aim RotationManager ran (chat-v4 EventPreTick LOWEST). */
    public void onTickHeadLowest() {}
    /** [TickEvent7] attack key (doAttack). Return true to cancel the vanilla attack. */
    public boolean onAttackKey() { return false; }
    /** [TickEvent5] use key (doItemUse). Return true to cancel. */
    public boolean onUseKey() { return false; }
    /** [TickEvent10] handleBlockBreaking. Return true to cancel. */
    public boolean onBlockBreaking() { return false; }
    /** [TickEvent12] another module is about to attack (KillAura, HitFix...). */
    public void onPreAttack() {}
    /** [TickEvent15] a spear attack is about to happen. */
    public void onSpearAttack() {}
    /** [FloatEvent2] sendMovementPackets PRE / POST, with the rotation that will be sent. */
    public void onMotion(Motion motion) {}
    /** [BoolEvent] swingHand PRE / POST. Return true to cancel the swing. */
    public boolean onSwing(boolean pre) { return false; }
    /** [EntityEvent] the local player attacks an entity. Return true to cancel. */
    public boolean onAttackEntity(Entity target) { return false; }
    /** The local player's attack on {@code target} was sent (ClientPlayerInteractionManager.attackEntity TAIL). */
    public void onPostAttackEntity(Entity target) {}
    /** [TickEvent28] PlayerEntity.resetTicksSince (attack cooldown reset). Return true to cancel. */
    public boolean onResetCooldown() { return false; }
    /** [PacketEvent] inbound packet. Return true to cancel it. */
    public boolean onPacketIn(Packet<?> packet) { return false; }
    /** [PacketEvent2] outbound packet. Return true to cancel it. */
    public boolean onPacketOut(Packet<?> packet) { return false; }
    /** [TickEvent3] joined a world. */
    public void onJoin() {}
    /** [LivingEvent] an entity status (totem pop, hurt...) was handled. */
    public void onEntityStatus(LivingEntity entity, byte status) {}
    /** [IntEvent2] keyboard key. */
    public void onKey(int key, int action) {}
    /** [IntEvent4] mouse button. */
    public void onMouse(int button, int action) {}
    /** [EntityEvent2] bounding box query; return the box to use. */
    public Box onBoundingBox(Entity entity, Box box) { return box; }
    /** [TickEvent27] world render. */
    public void onRenderWorld(float tickDelta) {}
    /** [TickEvent25] HUD render. */
    public void onRenderHud(DrawContext context, float tickDelta) {}

    /** Mutable rotation of FloatEvent2. */
    public static final class Motion {
        public final boolean pre;
        public float yaw, pitch;
        boolean changed;
        Motion(boolean pre, float yaw, float pitch) { this.pre = pre; this.yaw = yaw; this.pitch = pitch; }
        public void set(float yaw, float pitch) { this.yaw = yaw; this.pitch = pitch; changed = true; }
        public void markChanged() { changed = true; }
    }
}
