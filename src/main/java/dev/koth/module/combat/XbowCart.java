package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Pvp XbowCart: places a rail where you look, a TNT minecart on it, fire on a block the arrow will pass, and
 * shoots the cart with a loaded crossbow through the fire (flaming arrow detonates the cart).
 */
public final class XbowCart extends PortModule implements Rotation.Source {
    private enum State { IDLE, SWITCH_RAIL, SWITCH_CART, SWITCH_FIRE, SWITCH_XBOW, FIRE }
    private static final Item[] RAILS = {Items.RAIL, Items.POWERED_RAIL, Items.DETECTOR_RAIL, Items.ACTIVATOR_RAIL};
    private State state = State.IDLE;
    private int x, y, z, startSlot = -1, wait, aimTries, ticks, fireWaits, pulledSlot = -1;
    private BlockPos fire;
    private Rotation shot;

    public XbowCart() { super("Xbow Cart"); }

    @Override public void onEnable() {
        reset();
        startSlot = Inv.selected();
        if (crossbowSlot() == -1 || railSlot() == -1 || cartSlot() == null || flintSlot() == -1) { stop(); return; }
        state = State.SWITCH_RAIL;
        Rotations.add(this);
    }
    @Override public void onDisable() { Rotations.remove(this); reset(); }

    private void reset() { state = State.IDLE; fire = null; startSlot = -1; wait = aimTries = ticks = fireWaits = 0; pulledSlot = -1; shot = null; }
    private void stop() { if (isEnabled()) toggle(); }
    private void finish() { if (startSlot != -1) Inv.select(startSlot); stop(); }

    @Override public void onTick() {
        if (state == State.IDLE) return;
        if (++ticks > 80) { stop(); return; }
        switch (state) {
            case SWITCH_RAIL -> {
                int rail = railSlot();
                if (rail == -1) { stop(); return; }
                if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getSide() == Direction.UP) {
                    BlockPos base = hit.getBlockPos();
                    x = base.getX(); y = base.getY() + 1; z = base.getZ();
                    if (!mc.world.getBlockState(base.up()).isReplaceable() || !inReach(x + 0.5, y + 0.5, z + 0.5)) { stop(); return; }
                    Inv.select(rail);
                    place(new BlockHitResult(new Vec3d(x + 0.5, base.getY() + 1.0, z + 0.5), Direction.UP, base, false));
                    wait = integer("Switch Delay");
                    state = State.SWITCH_CART;
                } else if (++aimTries > 10) stop();
            }
            case SWITCH_CART -> {
                if (wait > 0) { wait--; return; }
                Integer cart = cartSlot();
                if (cart == null) { stop(); return; }
                if (mc.player.getInventory().getStack(cart).getItem() != Items.TNT_MINECART) return;
                if (!inReach(x + 0.5, y + 0.5, z + 0.5)) { stop(); return; }
                Inv.select(cart);
                Inv.interactBlock(new BlockHitResult(new Vec3d(x + 0.5, y + 0.125, z + 0.5), Direction.UP, new BlockPos(x, y, z), false));
                wait = integer("Switch Delay");
                state = State.SWITCH_FIRE;
            }
            case SWITCH_FIRE -> {
                if (wait > 0) { wait--; return; }
                if (fire == null) { fire = fireSpot(); if (fire == null) { stop(); return; } }
                int flint = flintSlot();
                if (flint == -1) { stop(); return; }
                BlockPos below = fire.down();
                Inv.select(flint);
                place(new BlockHitResult(new Vec3d(below.getX() + 0.5, below.getY() + 1.0, below.getZ() + 0.5), Direction.UP, below, false));
                wait = integer("Switch Delay");
                state = State.SWITCH_XBOW;
            }
            case SWITCH_XBOW -> {
                if (wait > 0) { wait--; return; }
                int bow = crossbowSlot();
                if (bow == -1) { stop(); return; }
                Inv.select(bow);
                fireWaits = 0;
                state = State.FIRE;
            }
            case FIRE -> {
                if (shot == null) { stop(); return; }
                if (Inv.holding(Items.CROSSBOW)) {
                    Rotation current = Rotations.current();
                    if (current != null && current.flag && fireWaits++ < 5) return;
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                    Rotations.acted();
                    finish();
                } else {
                    int bow = crossbowSlot();
                    if (bow == -1) { stop(); return; }
                    Inv.select(bow);
                }
            }
            default -> {}
        }
    }

    @Override public Rotation rotation() {
        if (!bool("Silent Aim")) return null;
        if (state != State.SWITCH_XBOW && state != State.FIRE) {
            Vec3d point = state == State.SWITCH_CART ? new Vec3d(x + 0.5, y + 0.5, z + 0.5) : state == State.SWITCH_FIRE && fire != null ? fire.toCenterPos() : null;
            if (point == null) return null;
            Rotation rotation = Rotations.limitedTowards(point);
            return Math.abs(Aim.wrap(rotation.yaw - mc.player.getYaw())) <= num("Silent Aim FOV") ? rotation : null;
        }
        Rotation aim = aimAt(target());
        if (aim == null || !hits(aim.yaw, aim.pitch, fire)) return null;
        shot = aim;
        return Math.abs(Aim.wrap(aim.yaw - mc.player.getYaw())) <= num("Silent Aim FOV") ? aim : null;
    }

    /** Aim point above the cart compensating arrow drop. */
    private Vec3d target() {
        Vec3d eyes = mc.player.getEyePos(), cart = new Vec3d(x + 0.5, y + 0.45, z + 0.5);
        int ticks = (int)Math.ceil(eyes.distanceTo(cart) / 3.15);
        return cart.add(0.0, 0.05 * ticks * (ticks + 1) / 2.0, 0.0);
    }
    private Rotation aimAt(Vec3d point) {
        Vec3d eyes = mc.player.getEyePos();
        double dx = point.x - eyes.x, dy = point.y - (eyes.y - 0.1), dz = point.z - eyes.z, length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-6) return null;
        return new Rotation((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0), (float)(-Math.toDegrees(Math.asin(dy / length))));
    }
    private double[] launch(float yaw, float pitch) {
        double yawRad = Math.toRadians(yaw), pitchRad = Math.toRadians(pitch);
        double vx = -Math.sin(yawRad) * Math.cos(pitchRad), vy = -Math.sin(pitchRad), vz = Math.cos(yawRad) * Math.cos(pitchRad);
        double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
        vx = vx / length * 3.15; vy = vy / length * 3.15; vz = vz / length * 3.15;
        vx += mc.player.getVelocity().x; vz += mc.player.getVelocity().z;
        if (!mc.player.isOnGround()) vy += mc.player.getVelocity().y;
        return new double[]{vx, vy, vz};
    }
    /** Simulates the arrow: does it pass the fire block and reach the cart without hitting anything? */
    private boolean hits(float yaw, float pitch, BlockPos through) {
        Vec3d eyes = mc.player.getEyePos();
        double px = eyes.x, py = eyes.y - 0.1, pz = eyes.z;
        double[] v = launch(yaw, pitch);
        Box cart = new Box(x + 0.01, y + 0.0625, z + 0.01, x + 0.99, y + 0.7625, z + 0.99);
        BlockPos rail = new BlockPos(x, y, z);
        boolean burning = false;
        for (int tick = 0; tick < 60; tick++) {
            Vec3d from = new Vec3d(px, py, pz);
            double speed = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
            int steps = Math.max(1, (int)Math.ceil(speed / 0.25));
            for (int i = 0; i < steps; i++) {
                px += v[0] / steps; py += v[1] / steps; pz += v[2] / steps;
                if (!burning && through != null && new Box(through).contains(px, py, pz)) burning = true;
                if (cart.contains(px, py, pz)) return burning;
            }
            BlockHitResult hit = mc.world.raycast(new RaycastContext(from, new Vec3d(px, py, pz), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(rail)) return false;
            if (py < y - 3) return false;
            v[0] *= 0.99; v[2] *= 0.99; v[1] = v[1] * 0.99 - 0.05;
        }
        return false;
    }
    /** First free block along the arrow path (not next to you) where fire can go. */
    private BlockPos fireSpot() {
        Rotation aim = aimAt(target());
        if (aim == null) return null;
        Vec3d eyes = mc.player.getEyePos();
        double px = eyes.x, py = eyes.y - 0.1, pz = eyes.z;
        double[] v = launch(aim.yaw, aim.pitch);
        BlockPos rail = new BlockPos(x, y, z);
        Box self = mc.player.getBoundingBox().expand(0.3);
        for (int tick = 0; tick < 60; tick++) {
            double speed = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
            int steps = Math.max(1, (int)Math.ceil(speed / 0.25));
            for (int i = 0; i < steps; i++) {
                px += v[0] / steps; py += v[1] / steps; pz += v[2] / steps;
                BlockPos pos = BlockPos.ofFloored(px, py, pz);
                if (pos.equals(rail) || pos.equals(rail.up())) return null;
                if (!self.intersects(new Box(pos)) && inReach(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)
                    && mc.world.getBlockState(pos).isReplaceable() && mc.world.getBlockState(pos.down()).isSideSolidFullSquare(mc.world, pos.down(), Direction.UP)) return pos;
            }
            v[0] *= 0.99; v[2] *= 0.99; v[1] = v[1] * 0.99 - 0.05;
        }
        return null;
    }

    private void place(BlockHitResult hit) {
        if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
            mc.player.swingHand(Hand.MAIN_HAND);
            Rotations.acted();
        }
    }
    private boolean inReach(double px, double py, double pz) {
        Vec3d eyes = mc.player.getEyePos();
        double reach = Inv.reach(), dx = px - eyes.x, dy = py - eyes.y, dz = pz - eyes.z;
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }
    private int railSlot() {
        for (int slot = 0; slot < 9; slot++) {
            Item item = mc.player.getInventory().getStack(slot).getItem();
            for (Item rail : RAILS) if (item == rail) return slot;
        }
        return -1;
    }
    private int flintSlot() {
        for (int slot = 0; slot < 9; slot++) if (mc.player.getInventory().getStack(slot).getItem() == Items.FLINT_AND_STEEL) return slot;
        return -1;
    }
    private int crossbowSlot() {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = mc.player.getInventory().getStack(slot);
            if (stack.getItem() != Items.CROSSBOW) continue;
            var charged = stack.get(DataComponentTypes.CHARGED_PROJECTILES);
            if (charged == null) continue;
            for (ItemStack arrow : charged.getProjectiles()) if (arrow.getItem() == Items.ARROW || arrow.getItem() == Items.SPECTRAL_ARROW) return slot;
        }
        return -1;
    }
    /** Hotbar cart, or pulls one from the inventory into a free hotbar slot. */
    private Integer cartSlot() {
        Integer hotbar = Inv.find(Items.TNT_MINECART);
        if (hotbar != null) { pulledSlot = -1; return hotbar; }
        int source = -1;
        for (int slot = 9; slot < 36; slot++) if (mc.player.getInventory().getStack(slot).getItem() == Items.TNT_MINECART) { source = slot; break; }
        if (source == -1) return null;
        int selected = Inv.selected(), free = -1;
        for (int slot = 0; slot < 9; slot++) if (slot != selected && mc.player.getInventory().getStack(slot).isEmpty()) { free = slot; break; }
        if (free == -1) return null;
        if (pulledSlot != -1) return pulledSlot;
        Inv.swapSlot(source, free);
        pulledSlot = free;
        return free;
    }
}
