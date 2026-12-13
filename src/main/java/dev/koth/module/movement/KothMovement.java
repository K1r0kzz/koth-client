package dev.koth.module.movement;

import dev.koth.combat.PortModule;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Movement modules. Every module does its work at the start of the client tick ({@link PortModule#onTickHead})
 * by changing the player's own state (velocity, jump, attributes), so vanilla's normal movement code and its
 * normal movement packets carry the result. No module sends an extra packet; No Fall only edits the onGround
 * flag of the movement packet vanilla is already sending. Switched-off modules are skipped by the dispatcher.
 */
public final class KothMovement {
    private KothMovement() {}

    static final HighJump HIGH_JUMP = new HighJump();
    static final LongJump LONG_JUMP = new LongJump();
    static final Step STEP = new Step();
    static final AirJump AIR_JUMP = new AirJump();
    static final SafeWalk SAFE_WALK = new SafeWalk();
    static final Parkour PARKOUR = new Parkour();
    static final NoFall NO_FALL = new NoFall();
    static final TridentBoost TRIDENT_BOOST = new TridentBoost();
    static final EntitySpeed ENTITY_SPEED = new EntitySpeed();
    static final EntityFly ENTITY_FLY = new EntityFly();
    private static final List<PortModule> ALL = List.of(HIGH_JUMP, LONG_JUMP, STEP, AIR_JUMP, SAFE_WALK, PARKOUR,
        NO_FALL, TRIDENT_BOOST, ENTITY_SPEED, ENTITY_FLY);

    public static void register(Consumer<PortModule> register) { ALL.forEach(register); }

    /** Read by the ledge mixin: Safe Walk keeps you on block edges as if sneaking. */
    public static boolean safeWalk(Object player) { return player == net.minecraft.client.MinecraftClient.getInstance().player && on(SAFE_WALK); }
    /** Read by the trident mixin: riptide works out of water. */
    public static boolean tridentOutOfWater(Object player) {
        if (player != net.minecraft.client.MinecraftClient.getInstance().player || !on(TRIDENT_BOOST)) return false;
        try { return TRIDENT_BOOST.outOfWater(); } catch (RuntimeException error) { return false; }
    }
    /** Called from vanilla code paths: a module that is not ready yet reads as off instead of throwing. */
    private static boolean on(PortModule module) {
        try { return module.isEnabled(); } catch (RuntimeException error) { return false; }
    }

    // ---- shared helpers -----------------------------------------------------------------------------------------

    /** Keeps one temporary attribute modifier on the player in sync with a setting (re-added if the server resets it). */
    private static void modifier(RegistryEntry<EntityAttribute> attribute, Identifier id, double value, EntityAttributeModifier.Operation operation) {
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        if (player == null) return;
        EntityAttributeInstance instance = player.getAttributeInstance(attribute);
        if (instance == null) return;
        var current = instance.getModifier(id);
        if (value == 0) { if (current != null) instance.removeModifier(id); return; }
        if (current != null && current.value() == value && current.operation() == operation) return;
        if (current != null) instance.removeModifier(id);
        instance.addTemporaryModifier(new EntityAttributeModifier(id, value, operation));
    }
    private static void clear(RegistryEntry<EntityAttribute> attribute, Identifier id) {
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        if (player == null) return;
        EntityAttributeInstance instance = player.getAttributeInstance(attribute);
        if (instance != null && instance.hasModifier(id)) instance.removeModifier(id);
    }
    private static boolean usable() {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        return mc.player != null && mc.world != null && !mc.player.isSpectator();
    }
    /** Horizontal velocity from the movement keys at {@code perTick} blocks per tick, following the camera yaw. */
    private static Vec3d steer(float yaw, double perTick) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        Vec2f input = mc.player.input.getMovementInput();
        double forward = input.y, strafe = input.x;
        double length = Math.sqrt(forward * forward + strafe * strafe);
        if (length < 1e-4) return Vec3d.ZERO;
        forward /= length; strafe /= length;
        double radians = Math.toRadians(yaw), sin = Math.sin(radians), cos = Math.cos(radians);
        return new Vec3d((strafe * cos - forward * sin) * perTick, 0, (forward * cos + strafe * sin) * perTick);
    }

    // ---- modules ------------------------------------------------------------------------------------------------

    /** Higher jumps through the vanilla jump strength attribute. */
    static final class HighJump extends PortModule {
        private static final Identifier ID = Identifier.of("kothclient", "high_jump");
        HighJump() { super("High Jump"); }
        @Override public void onTickHead() { if (usable()) modifier(EntityAttributes.JUMP_STRENGTH, ID, num("Multiplier") - 1, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE); }
        @Override public void onDisable() { clear(EntityAttributes.JUMP_STRENGTH, ID); }
    }

    /** Multiplies your horizontal speed once, on the tick you leave the ground with a jump. */
    static final class LongJump extends PortModule {
        private boolean wasOnGround;
        LongJump() { super("Long Jump"); }
        @Override public void onTickHead() {
            if (!usable()) return;
            var player = mc.player;
            boolean onGround = player.isOnGround();
            Vec3d velocity = player.getVelocity();
            if (wasOnGround && !onGround && velocity.y > 0.2 && mc.options.jumpKey.isPressed()
                    && (!bool("Only Sprinting") || player.isSprinting()) && !player.isTouchingWater()) {
                double boost = num("Boost");
                player.setVelocity(velocity.x * boost, velocity.y, velocity.z * boost);
            }
            wasOnGround = onGround;
        }
        @Override public void onEnable() { wasOnGround = false; }
    }

    /** Walks up blocks through the vanilla step height attribute. */
    static final class Step extends PortModule {
        private static final Identifier ID = Identifier.of("kothclient", "step");
        Step() { super("Step"); }
        @Override public void onTickHead() {
            if (!usable()) return;
            boolean paused = bool("Pause While Sneaking") && mc.player.isSneaking();
            modifier(EntityAttributes.STEP_HEIGHT, ID, paused ? 0 : Math.max(0, num("Height") - 0.6), EntityAttributeModifier.Operation.ADD_VALUE);
        }
        @Override public void onDisable() { clear(EntityAttributes.STEP_HEIGHT, ID); }
    }

    /** Pressing jump in the air jumps again (vanilla jump). */
    static final class AirJump extends PortModule {
        private boolean wasPressed;
        private int used, sinceJump;
        AirJump() { super("Air Jump"); }
        @Override public void onEnable() { wasPressed = true; used = 0; sinceJump = 0; }
        @Override public void onTickHead() {
            if (!usable()) return;
            var player = mc.player;
            boolean pressed = mc.currentScreen == null && mc.options.jumpKey.isPressed();
            sinceJump++;
            if (player.isOnGround() || player.isTouchingWater() || player.isClimbing()) used = 0;
            else if (pressed && !player.getAbilities().flying && !player.isGliding()) {
                boolean fresh = !wasPressed;
                boolean repeat = !fresh && bool("Repeat While Held") && sinceJump >= integer("Repeat Delay")
                    && (!bool("Only When Falling") || player.getVelocity().y < 0);
                int max = integer("Max Jumps");
                if ((fresh || repeat) && (max == 0 || used < max)) { player.jump(); used++; sinceJump = 0; }
            }
            wasPressed = pressed;
        }
    }

    /** Keeps you on block edges as if sneaking (see the ledge mixin). */
    static final class SafeWalk extends PortModule { SafeWalk() { super("Safe Walk"); } }

    /** Jumps by itself at the very edge of a block while you walk. */
    static final class Parkour extends PortModule {
        Parkour() { super("Parkour"); }
        @Override public void onTickHead() {
            if (!usable()) return;
            var player = mc.player;
            if (!player.isOnGround() || player.isSneaking() || mc.options.jumpKey.isPressed() || mc.currentScreen != null) return;
            if (player.input.getMovementInput().lengthSquared() < 1e-4) return;
            double edge = num("Edge Distance");
            Box below = player.getBoundingBox().offset(0, -0.5, 0).expand(-edge, 0, -edge);
            if (mc.world.getBlockCollisions(player, below).iterator().hasNext()) return;
            player.jump();
        }
    }

    /** Marks vanilla's own movement packets as on ground while falling, so the server never builds up fall damage. */
    static final class NoFall extends PortModule {
        private boolean falling;
        NoFall() { super("No Fall"); }
        @Override public void onEnable() { falling = false; }
        @Override public void onTickHead() {
            if (!usable()) { falling = false; return; }
            var player = mc.player;
            falling = player.fallDistance > num("Min Fall Distance") && !player.isGliding()
                && !player.getAbilities().allowFlying && player.getVelocity().y < 0;
        }
        @Override public boolean onPacketOut(Packet<?> packet) {
            if (falling && packet instanceof PlayerMoveC2SPacket move && !move.isOnGround())
                ((dev.koth.mixin.PlayerMoveC2SPacketAccessor)move).koth$setOnGround(true);
            return false;
        }
    }

    /** Stronger riptide launches; optionally riptide out of water. */
    static final class TridentBoost extends PortModule {
        private boolean wasRiptide;
        TridentBoost() { super("Trident Boost"); }
        boolean outOfWater() { return bool("Out Of Water"); }
        @Override public void onEnable() { wasRiptide = false; }
        @Override public void onTickHead() {
            if (!usable()) return;
            var player = mc.player;
            boolean riptide = player.isUsingRiptide();
            if (riptide && !wasRiptide) player.setVelocity(player.getVelocity().multiply(num("Multiplier")));
            wasRiptide = riptide;
        }
    }

    /** Sets the speed of the entity you ride and steer (horse, boat, pig, strider...). */
    static final class EntitySpeed extends PortModule {
        EntitySpeed() { super("Entity Speed"); }
        @Override public void onTickHead() {
            Entity vehicle = ridden();
            if (vehicle == null || bool("Only On Ground") && !vehicle.isOnGround()) return;
            Vec3d horizontal = steer(mc.player.getYaw(), num("Speed") / 20.0);
            vehicle.setVelocity(horizontal.x, vehicle.getVelocity().y, horizontal.z);
        }
    }

    /** Flies the entity you ride: jump goes up, the descend key goes down, otherwise it holds or glides. */
    static final class EntityFly extends PortModule {
        EntityFly() { super("Entity Fly"); }
        @Override public void onTickHead() {
            Entity vehicle = ridden();
            if (vehicle == null) return;
            double vertical = num("Vertical Speed") / 20.0;
            int descend = key("Descend Key");
            boolean down = descend >= 0 && mc.currentScreen == null && InputUtil.isKeyPressed(mc.getWindow(), descend);
            double y = mc.options.jumpKey.isPressed() && mc.currentScreen == null ? vertical : down ? -vertical : -num("Fall Speed") / 20.0;
            Vec3d velocity = vehicle.getVelocity();
            vehicle.setVelocity(velocity.x, y, velocity.z);
            vehicle.fallDistance = 0;
        }
    }

    /** The entity the local player rides and controls, or null. */
    private static Entity ridden() {
        if (!usable()) return null;
        var player = net.minecraft.client.MinecraftClient.getInstance().player;
        Entity vehicle = player.getVehicle();
        return vehicle != null && vehicle.getControllingPassenger() == player ? vehicle : null;
    }
}
