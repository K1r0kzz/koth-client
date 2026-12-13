package dev.koth.module.movement;

import dev.koth.combat.PortModule;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Batch 2 movement modules. Like {@link KothMovement}, each one works at the start of the client tick
 * (onTickHead) by changing the player's own velocity or position, so vanilla's normal movement code and its
 * normal movement packets carry the result. No module sends an extra packet.
 */
public final class MovementPlus {
    private MovementPlus() {}

    private static final List<PortModule> ALL = List.of(new Jesus(), new BunnyHop(), new Spider(), new FastLadders(),
        new LiquidSpeed(), new ElytraBoost(), new ElytraFly(), new WallBounce(), new Phase());

    public static void register(Consumer<PortModule> register) { ALL.forEach(register); }

    // ---- helpers ------------------------------------------------------------------------------------------------

    private static boolean usable() {
        var mc = MinecraftClient.getInstance();
        return mc.player != null && mc.world != null && !mc.player.isSpectator() && !mc.player.hasVehicle()
            && !mc.player.getAbilities().flying;
    }
    private static boolean moving() {
        Vec2f input = MinecraftClient.getInstance().player.input.getMovementInput();
        return input.lengthSquared() > 1e-4;
    }
    private static boolean forward() { return MinecraftClient.getInstance().player.input.getMovementInput().y > 0.1f; }
    private static boolean jumpHeld() {
        var mc = MinecraftClient.getInstance();
        return mc.currentScreen == null && mc.options.jumpKey.isPressed();
    }
    private static boolean sneakHeld() {
        var mc = MinecraftClient.getInstance();
        return mc.currentScreen == null && mc.options.sneakKey.isPressed();
    }
    /** Unit horizontal direction of the movement keys, following the camera yaw (zero when no key is held). */
    private static Vec3d steer() {
        var mc = MinecraftClient.getInstance();
        Vec2f input = mc.player.input.getMovementInput();
        double forward = input.y, strafe = input.x, length = Math.sqrt(forward * forward + strafe * strafe);
        if (length < 1e-4) return Vec3d.ZERO;
        forward /= length; strafe /= length;
        double radians = Math.toRadians(mc.player.getYaw()), sin = Math.sin(radians), cos = Math.cos(radians);
        return new Vec3d(strafe * cos - forward * sin, 0, forward * cos + strafe * sin);
    }
    private static double horizontal(Vec3d velocity) { return Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z); }
    /** Scales the horizontal velocity, never past {@code cap} blocks per tick. */
    private static Vec3d boostHorizontal(Vec3d velocity, double multiplier, double cap) {
        double speed = horizontal(velocity);
        if (speed < 1e-4) return velocity;
        double target = Math.min(speed * multiplier, Math.max(speed, cap));
        double scale = target / speed;
        return new Vec3d(velocity.x * scale, velocity.y, velocity.z * scale);
    }

    // ---- modules ------------------------------------------------------------------------------------------------

    /** Floats you up to the surface of water (and lava) and keeps you there while you walk. Sneak to sink. */
    static final class Jesus extends PortModule {
        Jesus() { super("Jesus"); }
        @Override public void onTickHead() {
            if (!usable()) return;
            var player = mc.player;
            boolean water = player.isTouchingWater(), lava = player.isInLava() && bool("Lava");
            if (!water && !lava || sneakHeld() || player.isGliding()) return;
            if (bool("Only Surface") && player.isSubmergedInWater() && !jumpHeld()) return;
            Vec3d velocity = player.getVelocity();
            double lift = player.isSubmergedInWater() ? num("Rise Speed") : num("Float Speed");
            if (velocity.y < lift) player.setVelocity(velocity.x, lift, velocity.z);
            player.fallDistance = 0;
        }
    }

    /** Jumps by itself as soon as you land while you move, with an optional small speed boost on take-off. */
    static final class BunnyHop extends PortModule {
        BunnyHop() { super("Bunny Hop"); }
        @Override public void onTickHead() {
            if (!usable() || mc.currentScreen != null) return;
            var player = mc.player;
            if (!player.isOnGround() || player.isSneaking() || player.isTouchingWater() || player.isInLava() || !moving()) return;
            if (bool("Only Forward") && !forward()) return;
            if (bool("Auto Sprint") && forward() && !player.isUsingItem() && player.getHungerManager().getFoodLevel() > 6) player.setSprinting(true);
            if (bool("Only Sprinting") && !player.isSprinting()) return;
            player.jump();
            float boost = num("Boost");
            if (boost > 1f) player.setVelocity(boostHorizontal(player.getVelocity(), boost, num("Max Speed")));
        }
    }

    /** Climbs walls like a ladder while you walk into them. */
    static final class Spider extends PortModule {
        Spider() { super("Spider"); }
        @Override public void onTickHead() {
            if (!usable()) return;
            var player = mc.player;
            if (!player.horizontalCollision || player.isClimbing() || player.isGliding() || player.isTouchingWater()) return;
            if (bool("Only Holding Forward") ? !forward() : !moving()) return;
            Vec3d velocity = player.getVelocity();
            double speed = sneakHeld() && bool("Sneak To Hold") ? 0 : num("Climb Speed");
            player.setVelocity(velocity.x, speed, velocity.z);
            player.fallDistance = 0;
        }
    }

    /** Faster up and down on ladders, vines and scaffolding-like climbables. */
    static final class FastLadders extends PortModule {
        FastLadders() { super("Fast Ladders"); }
        @Override public void onTickHead() {
            if (!usable()) return;
            var player = mc.player;
            if (!player.isClimbing() || player.isOnGround() && !jumpHeld()) return;
            Vec3d velocity = player.getVelocity();
            boolean up = player.horizontalCollision || jumpHeld();
            if (up) player.setVelocity(velocity.x, num("Up Speed"), velocity.z);
            else if (bool("Fast Down") && !sneakHeld() && velocity.y < 0) player.setVelocity(velocity.x, -num("Down Speed"), velocity.z);
        }
    }

    /** Extra speed while swimming or walking in water, and on soul sand / soul soil. */
    static final class LiquidSpeed extends PortModule {
        LiquidSpeed() { super("Liquid Speed"); }
        @Override public void onTickHead() {
            if (!usable() || !moving()) return;
            var player = mc.player;
            double multiplier = 1;
            if (player.isTouchingWater()) multiplier = num("Water Boost");
            else if (player.isOnGround()) {
                Vec3d pos = player.getEntityPos();
                var below = mc.world.getBlockState(BlockPos.ofFloored(pos.x, pos.y - 0.2, pos.z));
                if (below.isOf(Blocks.SOUL_SAND) || below.isOf(Blocks.SOUL_SOIL)) multiplier = num("Soul Boost");
            }
            if (multiplier > 1) player.setVelocity(boostHorizontal(player.getVelocity(), multiplier, num("Max Speed")));
        }
    }

    /** Speeds up elytra flight along where you look, up to a top speed. */
    static final class ElytraBoost extends PortModule {
        ElytraBoost() { super("Elytra Boost"); }
        @Override public void onTickHead() {
            if (!usable() || !mc.player.isGliding()) return;
            if (bool("Only Holding Forward") && !forward()) return;
            var player = mc.player;
            Vec3d velocity = player.getVelocity(), look = player.getRotationVector();
            double max = num("Max Speed");
            if (velocity.length() >= max) return;
            Vec3d boosted = velocity.add(look.multiply(num("Boost")));
            if (boosted.length() > max) boosted = boosted.normalize().multiply(max);
            player.setVelocity(boosted);
        }
    }

    /** Full control of elytra flight: the movement keys steer, jump climbs, sneak dives, otherwise you hover. */
    static final class ElytraFly extends PortModule {
        ElytraFly() { super("Elytra Fly"); }
        @Override public void onTickHead() {
            if (!usable() || !mc.player.isGliding()) return;
            var player = mc.player;
            Vec3d direction = steer().multiply(num("Speed"));
            double vertical = num("Vertical Speed");
            double y = jumpHeld() ? vertical : sneakHeld() ? -vertical : -num("Fall Speed");
            player.setVelocity(direction.x, y, direction.z);
            player.fallDistance = 0;
        }
    }

    /** Bounces you back off a wall you run or fly into while in the air. */
    static final class WallBounce extends PortModule {
        private Vec3d last = Vec3d.ZERO;
        private int cooldown;
        WallBounce() { super("Wall Bounce"); }
        @Override public void onEnable() { last = Vec3d.ZERO; cooldown = 0; }
        @Override public void onTickHead() {
            if (!usable()) { last = Vec3d.ZERO; return; }
            var player = mc.player;
            Vec3d velocity = player.getVelocity();
            if (cooldown > 0) cooldown--;
            else if (player.horizontalCollision && (!bool("Only In Air") || !player.isOnGround())) {
                double min = num("Min Speed"), bounciness = num("Bounciness");
                double x = velocity.x, z = velocity.z;
                boolean hit = false;
                if (Math.abs(last.x) >= min && Math.abs(velocity.x) < 1e-3) { x = -last.x * bounciness; hit = true; }
                if (Math.abs(last.z) >= min && Math.abs(velocity.z) < 1e-3) { z = -last.z * bounciness; hit = true; }
                if (hit) {
                    player.setVelocity(x, Math.max(velocity.y, num("Lift")), z);
                    cooldown = 4;
                    velocity = player.getVelocity();
                }
            }
            last = velocity;
        }
    }

    /**
     * Moves you through a thin wall you are pushing into: finds the first free spot behind it within the distance and
     * puts you there, so the next vanilla movement packet reports it. Servers that check movement will pull you back.
     */
    static final class Phase extends PortModule {
        private int cooldown;
        Phase() { super("Phase"); }
        @Override public void onEnable() { cooldown = 0; }
        @Override public void onTickHead() {
            if (!usable() || mc.currentScreen != null) return;
            if (cooldown > 0) { cooldown--; return; }
            var player = mc.player;
            int key = key("Key");
            boolean trigger = key >= 0 ? InputUtil.isKeyPressed(mc.getWindow(), key) : bool("Only While Sneaking") ? player.isSneaking() : true;
            if (!trigger || !player.horizontalCollision || !moving()) return;
            Vec3d direction = steer();
            Box box = player.getBoundingBox();
            double max = num("Max Distance");
            for (double distance = 0.3; distance <= max + 1e-6; distance += 0.1) {
                Vec3d offset = direction.multiply(distance);
                if (!mc.world.isSpaceEmpty(player, box.offset(offset))) continue;
                Vec3d pos = player.getEntityPos().add(offset);
                player.setPosition(pos.x, pos.y, pos.z);
                cooldown = integer("Cooldown");
                return;
            }
        }
    }
}
