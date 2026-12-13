package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Damage;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Pvp CartPearlCatch: when an enemy pearls, puts a rail + TNT minecart where they land and shoots it as they
 * arrive - a flaming crossbow arrow through fire (Prefer Xbow), or a charged bow shot.
 */
public final class CartPearlCatch extends PortModule implements Rotation.Source {
    private enum State { IDLE, ARMED, SWITCH_RAIL, SWITCH_CART, SWITCH_FIRE, SWITCH_XBOW, FIRE, SWITCH_BOW, USE_BOW, CHARGE_WAIT, RELEASE }
    private record Landing(Vec3d pos, int ticks) {}
    private static final Item[] RAILS = {Items.RAIL, Items.POWERED_RAIL, Items.DETECTOR_RAIL, Items.ACTIVATOR_RAIL};
    private State state = State.IDLE;
    private UUID pearlId;
    private final Set<UUID> handled = new HashSet<>();
    private int x, y, z, startSlot = -1, wait, ticks, fireWaits, pulledSlot = -1, flightTicks = -1;
    private BlockPos fire;
    private boolean crossbow, holdingUse;
    private Rotation shot;

    public CartPearlCatch() { super("Cart Pearl Catch"); }

    @Override public void onEnable() { reset(); handled.clear(); Rotations.add(this); }
    @Override public void onDisable() { releaseUse(); Rotations.remove(this); reset(); }
    @Override public void onJoin() { handled.clear(); }

    private void reset() { state = State.IDLE; pearlId = null; fire = null; startSlot = -1; wait = ticks = fireWaits = 0; pulledSlot = -1; shot = null; flightTicks = -1; }
    private void say(String message) { notice(message); }
    private void abort(String why) { say("aborted: " + why); if (pearlId != null) handled.add(pearlId); releaseUse(); reset(); }
    private void releaseUse() {
        if (!holdingUse) return;
        holdingUse = false;
        mc.options.useKey.setPressed(false);
        if (mc.player != null && mc.player.isUsingItem()) mc.interactionManager.stopUsingItem(mc.player);
    }
    private void done() { if (pearlId != null) handled.add(pearlId); if (startSlot != -1) Inv.select(startSlot); reset(); }

    // ---- prediction ---------------------------------------------------------------------------
    private static Landing land(EnderPearlEntity pearl) {
        double px = pearl.getX(), py = pearl.getY(), pz = pearl.getZ();
        Vec3d v = pearl.getVelocity();
        double vx = v.x, vy = v.y, vz = v.z;
        for (int tick = 1; tick <= 200; tick++) {
            Vec3d from = new Vec3d(px, py, pz);
            px += vx; py += vy; pz += vz;
            vx *= 0.99; vz *= 0.99; vy = vy * 0.99 - 0.03;
            BlockHitResult hit = mc.world.raycast(new RaycastContext(from, new Vec3d(px, py, pz), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, pearl));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) return new Landing(hit.getPos(), tick);
            if (py < -65.0) break;
        }
        return null;
    }
    private EnderPearlEntity pearl() {
        if (pearlId == null) return null;
        for (Entity entity : mc.world.getEntities()) if (entity instanceof EnderPearlEntity pearl && entity.getUuid().equals(pearlId)) return pearl;
        return null;
    }
    private int ticksLeft() { EnderPearlEntity pearl = pearl(); if (pearl == null) return 0; Landing land = land(pearl); return land != null ? land.ticks() : 0; }
    private double guess(Vec3d at, Vec3d center, double power) {
        double radius = power * 2.0, distance = Math.sqrt(at.squaredDistanceTo(center)) / radius;
        if (distance > 1.0) return 0.0;
        int visible = 0;
        for (double height : new double[]{0.2, 1.0, 1.7}) {
            BlockHitResult hit = mc.world.raycast(new RaycastContext(center, at.add(0.0, height, 0.0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit == null || hit.getType() == HitResult.Type.MISS) visible++;
        }
        double impact = (1.0 - distance) * (visible / 3.0);
        return (impact * impact + impact) / 2.0 * 7.0 * radius + 1.0;
    }
    private BlockPos railSpot(Vec3d at) {
        double power = crossbow ? 6.4 : 6.25, selfPower = crossbow ? 3.15 : 3.0;
        BlockPos center = BlockPos.ofFloored(at), best = null;
        double bestDamage = num("Min Damage");
        for (int dx = -4; dx <= 4; dx++) for (int dy = -1; dy <= 2; dy++) for (int dz = -4; dz <= 4; dz++) {
            BlockPos ground = center.add(dx, dy, dz), rail = ground.up();
            if (mc.world.getBlockState(ground).isReplaceable() || !mc.world.getBlockState(rail).isReplaceable()) continue;
            if (!inReach(rail.getX() + 0.5, rail.getY() + 0.5, rail.getZ() + 0.5)) continue;
            Vec3d cart = new Vec3d(rail.getX() + 0.5, rail.getY() + 0.0625, rail.getZ() + 0.5);
            if (Damage.explosion(mc.player, cart, selfPower) > num("Max Self Damage")) continue;
            double damage = guess(at, cart, power);
            if (damage >= bestDamage) { bestDamage = damage; best = rail; }
        }
        return best;
    }
    /** Arrow flight at a pull strength; ticks until it reaches the cart, or -1. */
    private int flight(float yaw, float pitch, float pull) {
        Vec3d eyes = mc.player.getEyePos();
        double px = eyes.x, py = eyes.y - 0.1, pz = eyes.z;
        double[] v = launch(yaw, pitch, Math.min(pull, 1.05F) * 3.0);
        Box cart = new Box(x + 0.01, y + 0.0625, z + 0.01, x + 0.99, y + 0.7625, z + 0.99);
        BlockPos rail = new BlockPos(x, y, z);
        for (int tick = 1; tick <= 60; tick++) {
            Vec3d from = new Vec3d(px, py, pz);
            double speed = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
            int steps = Math.max(1, (int)Math.ceil(speed / 0.25));
            for (int i = 0; i < steps; i++) { px += v[0] / steps; py += v[1] / steps; pz += v[2] / steps; if (cart.contains(px, py, pz)) return tick; }
            BlockHitResult hit = mc.world.raycast(new RaycastContext(from, new Vec3d(px, py, pz), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(rail)) return -1;
            if (py < y - 3) return -1;
            v[0] *= 0.99; v[2] *= 0.99; v[1] = v[1] * 0.99 - 0.05;
        }
        return -1;
    }
    private double[] launch(float yaw, float pitch, double speed) {
        double yawRad = Math.toRadians(yaw), pitchRad = Math.toRadians(pitch);
        double vx = -Math.sin(yawRad) * Math.cos(pitchRad), vy = -Math.sin(pitchRad), vz = Math.cos(yawRad) * Math.cos(pitchRad);
        double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
        vx = vx / length * speed; vy = vy / length * speed; vz = vz / length * speed;
        vx += mc.player.getVelocity().x; vz += mc.player.getVelocity().z;
        if (!mc.player.isOnGround()) vy += mc.player.getVelocity().y;
        return new double[]{vx, vy, vz};
    }
    private Rotation aimAt(Vec3d point) {
        Vec3d eyes = mc.player.getEyePos();
        double dx = point.x - eyes.x, dy = point.y - (eyes.y - 0.1), dz = point.z - eyes.z, length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-6) return null;
        return new Rotation((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0), (float)(-Math.toDegrees(Math.asin(dy / length))));
    }
    /** Tries raising the aim above the cart until the shot connects (stores shot and its flight time). */
    private boolean findShot(float pull) {
        Vec3d cart = new Vec3d(x + 0.5, y + 0.45, z + 0.5);
        for (double lift : new double[]{0.0, 0.15, 0.3, 0.5, 0.8, 1.2, 1.8, 2.6}) {
            Rotation aim = aimAt(cart.add(0.0, lift, 0.0));
            if (aim == null) continue;
            int time = flight(aim.yaw, aim.pitch, pull);
            if (time != -1) { shot = aim; flightTicks = time; return true; }
        }
        return false;
    }
    /** Crossbow arrow path passes the fire block before hitting the cart. */
    private boolean throughFire(float yaw, float pitch) {
        Vec3d eyes = mc.player.getEyePos();
        double px = eyes.x, py = eyes.y - 0.1, pz = eyes.z;
        double[] v = launch(yaw, pitch, 3.15);
        Box cart = new Box(x + 0.01, y + 0.0625, z + 0.01, x + 0.99, y + 0.7625, z + 0.99), flame = fire != null ? new Box(fire) : null;
        BlockPos rail = new BlockPos(x, y, z);
        boolean burning = false;
        for (int tick = 0; tick < 60; tick++) {
            Vec3d from = new Vec3d(px, py, pz);
            double speed = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
            int steps = Math.max(1, (int)Math.ceil(speed / 0.25));
            for (int i = 0; i < steps; i++) {
                px += v[0] / steps; py += v[1] / steps; pz += v[2] / steps;
                if (!burning && flame != null && flame.contains(px, py, pz)) burning = true;
                if (cart.contains(px, py, pz)) return burning;
            }
            BlockHitResult hit = mc.world.raycast(new RaycastContext(from, new Vec3d(px, py, pz), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(rail)) return false;
            if (py < y - 3) return false;
            v[0] *= 0.99; v[2] *= 0.99; v[1] = v[1] * 0.99 - 0.05;
        }
        return false;
    }
    private BlockPos fireSpot() {
        Rotation aim = aimAt(new Vec3d(x + 0.5, y + 0.45, z + 0.5));
        if (aim == null) return null;
        Vec3d eyes = mc.player.getEyePos();
        double px = eyes.x, py = eyes.y - 0.1, pz = eyes.z;
        double[] v = launch(aim.yaw, aim.pitch, 3.15);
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
    /** Ticks needed before the arrow can fly. */
    private int prepTicks() { int delay = integer("Switch Delay"); return crossbow ? 3 * delay + 4 : delay + 2; }
    private boolean onTime() {
        if (flightTicks < 0) return false;
        EnderPearlEntity pearl = pearl();
        if (pearl == null) return true;
        Landing land = land(pearl);
        return land == null || land.ticks() <= flightTicks + 1;
    }

    // ---- tick ---------------------------------------------------------------------------------
    @Override public void onTick() {
        if (state == State.IDLE) { scan(); return; }
        if (++ticks > 100) { abort("timed out"); return; }
        switch (state) {
            case ARMED -> {
                if (pearl() == null) { abort("too late - the pearl already landed"); return; }
                int left = ticksLeft();
                if (crossbow) { findShot(1.05F); if (left <= prepTicks() + Math.max(flightTicks, 0)) state = State.SWITCH_RAIL; }
                else if (left <= prepTicks() + 20) state = State.SWITCH_RAIL;
            }
            case SWITCH_RAIL -> {
                int rail = railSlot();
                if (rail == -1) { abort("no rail in hotbar"); return; }
                if (!inReach(x + 0.5, y + 0.5, z + 0.5)) { abort("placement out of reach"); return; }
                BlockPos ground = new BlockPos(x, y - 1, z);
                Inv.select(rail);
                place(new BlockHitResult(new Vec3d(x + 0.5, y, z + 0.5), Direction.UP, ground, false));
                wait = integer("Switch Delay");
                state = State.SWITCH_CART;
            }
            case SWITCH_CART -> {
                if (wait > 0) { wait--; return; }
                Integer cart = cartSlot();
                if (cart == null) { abort("no TNT carts"); return; }
                if (mc.player.getInventory().getStack(cart).getItem() != Items.TNT_MINECART) return;
                if (!inReach(x + 0.5, y + 0.5, z + 0.5)) { abort("cart out of reach"); return; }
                Inv.select(cart);
                Inv.interactBlock(new BlockHitResult(new Vec3d(x + 0.5, y + 0.125, z + 0.5), Direction.UP, new BlockPos(x, y, z), false));
                if (crossbow) { wait = integer("Switch Delay"); state = State.SWITCH_FIRE; } else state = State.SWITCH_BOW;
            }
            case SWITCH_FIRE -> {
                if (wait > 0) { wait--; return; }
                if (fire == null) { fire = fireSpot(); if (fire == null) { abort("no fire spot on the shot path"); return; } }
                int flint = flintSlot();
                if (flint == -1) { abort("lost the flint & steel"); return; }
                BlockPos below = fire.down();
                Inv.select(flint);
                place(new BlockHitResult(new Vec3d(below.getX() + 0.5, below.getY() + 1.0, below.getZ() + 0.5), Direction.UP, below, false));
                wait = integer("Switch Delay");
                state = State.SWITCH_XBOW;
            }
            case SWITCH_XBOW -> {
                if (wait > 0) { wait--; return; }
                int bow = crossbowSlot();
                if (bow == -1) { abort("no charged crossbow"); return; }
                Inv.select(bow);
                fireWaits = 0;
                state = State.FIRE;
            }
            case FIRE -> {
                Rotation aim = aimAt(new Vec3d(x + 0.5, y + 0.45, z + 0.5));
                if (aim != null && throughFire(aim.yaw, aim.pitch)) { shot = aim; int time = flight(aim.yaw, aim.pitch, 1.05F); if (time != -1) flightTicks = time; }
                if (shot == null) { abort("no firing line through the fire"); return; }
                if (!Inv.holding(Items.CROSSBOW)) {
                    int bow = crossbowSlot();
                    if (bow == -1) { abort("crossbow lost its charge"); return; }
                    Inv.select(bow);
                    return;
                }
                if (!onTime()) return;
                Rotation current = Rotations.current();
                if (current != null && current.flag && fireWaits++ < 5) return;
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                Rotations.acted();
                done();
            }
            case SWITCH_BOW -> {
                Integer bow = Inv.find(Items.BOW);
                if (bow == null) { abort("no bow in hotbar"); return; }
                Inv.select(bow);
                state = State.USE_BOW;
            }
            case USE_BOW -> {
                mc.options.useKey.setPressed(true);
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                holdingUse = true;
                state = State.CHARGE_WAIT;
            }
            case CHARGE_WAIT -> {
                if (!mc.options.useKey.isPressed()) mc.options.useKey.setPressed(true);
                int use = mc.player.getItemUseTime();
                if (use >= 3) findShot(BowItem.getPullProgress(use));
                if (shot == null && use >= 30) { abort("no firing line at the cart"); return; }
                if (shot != null && (onTime() || use >= 30)) { fireWaits = 0; state = State.RELEASE; }
            }
            case RELEASE -> {
                if (shot == null) { abort("no firing line at the cart"); return; }
                if (!onTime() && mc.player.getItemUseTime() < 30) { if (!mc.options.useKey.isPressed()) mc.options.useKey.setPressed(true); return; }
                Rotation current = Rotations.current();
                if (current != null && current.flag && fireWaits++ < 5) { if (!mc.options.useKey.isPressed()) mc.options.useKey.setPressed(true); return; }
                holdingUse = false;
                mc.options.useKey.setPressed(false);
                if (mc.player.isUsingItem()) mc.interactionManager.stopUsingItem(mc.player);
                done();
            }
            default -> {}
        }
    }

    private void scan() {
        if (railSlot() == -1) return;
        double range = num("Scan Range");
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EnderPearlEntity pearl) || handled.contains(pearl.getUuid())) continue;
            Vec3d eyes = mc.player.getEyePos();
            double dx = pearl.getX() - eyes.x, dy = pearl.getY() - eyes.y, dz = pearl.getZ() - eyes.z;
            if (dx * dx + dy * dy + dz * dz > range * range) continue;
            if (!(pearl.getOwner() instanceof PlayerEntity owner) || owner.equals(mc.player) || !Targets.valid(owner) || Targets.friend(owner)) continue;
            Landing land = land(pearl);
            if (land == null || land.ticks() > 100) continue;
            boolean useCrossbow = bool("Prefer Xbow") && crossbowSlot() != -1 && flintSlot() != -1;
            if (!useCrossbow && Inv.find(Items.BOW) == null || cartSlot() == null) continue;
            crossbow = useCrossbow;
            BlockPos rail = railSpot(land.pos());
            if (rail == null) continue;
            pearlId = pearl.getUuid();
            x = rail.getX(); y = rail.getY(); z = rail.getZ();
            if (findShot(useCrossbow ? 1.05F : 1.0F)) {
                startSlot = Inv.selected();
                ticks = 0;
                wait = 0;
                state = State.ARMED;
                return;
            }
            pearlId = null;
        }
    }

    @Override public Rotation rotation() {
        if (mc.player == null || mc.world == null || !bool("Silent Aim")) return null;
        boolean shooting = state == State.FIRE || state == State.RELEASE || state == State.SWITCH_XBOW || state == State.SWITCH_BOW || state == State.USE_BOW || state == State.CHARGE_WAIT;
        if (shot != null && shooting) return Math.abs(Aim.wrap(shot.yaw - mc.player.getYaw())) <= num("Silent Aim FOV") ? shot : null;
        Vec3d point = state == State.SWITCH_RAIL || state == State.SWITCH_CART ? new Vec3d(x + 0.5, y + 0.5, z + 0.5)
            : state == State.SWITCH_FIRE && fire != null ? fire.toCenterPos() : null;
        if (point == null) return null;
        Rotation rotation = Rotations.limitedTowards(point);
        return Math.abs(Aim.wrap(rotation.yaw - mc.player.getYaw())) <= num("Silent Aim FOV") ? rotation : null;
    }

    private void place(BlockHitResult hit) {
        if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) { mc.player.swingHand(Hand.MAIN_HAND); Rotations.acted(); }
    }
    private boolean inReach(double px, double py, double pz) {
        Vec3d eyes = mc.player.getEyePos();
        double reach = Inv.reach(), dx = px - eyes.x, dy = py - eyes.y, dz = pz - eyes.z;
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }
    private int railSlot() {
        for (int slot = 0; slot < 9; slot++) { Item item = mc.player.getInventory().getStack(slot).getItem(); for (Item rail : RAILS) if (item == rail) return slot; }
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
    private Integer cartSlot() {
        Integer hotbar = Inv.find(Items.TNT_MINECART);
        if (hotbar != null) { pulledSlot = -1; return hotbar; }
        int source = -1;
        for (int slot = 9; slot < 36; slot++) if (mc.player.getInventory().getStack(slot).getItem() == Items.TNT_MINECART) { source = slot; break; }
        if (source == -1) return null;
        int selected = Inv.selected(), free = -1;
        for (int slot = 0; slot < 9; slot++) if (slot != selected && mc.player.getInventory().getStack(slot).isEmpty()) { free = slot; break; }
        if (free == -1) return null;
        pulledSlot = -1; // Pvp keeps the pulled slot only while FakeLag queues packets (never in the port)
        Inv.swapSlot(source, free);
        pulledSlot = free;
        return free;
    }

    /** Pvp TickEvent25: floating label over the rail with the TNT cart icon and the pearl's time left. */
    @Override public void onRenderHud(DrawContext context, float tickDelta) {
        if (!bool("Render") || mc.currentScreen != null && !(mc.currentScreen instanceof ChatScreen) || state == State.IDLE) return;
        EnderPearlEntity pearl = pearl();
        String text = pearl == null ? "!" : String.format("%.1fs", ticksLeft() / 20.0F);
        Vec3d screen = Render3D.toScreen(new Vec3d(x + 0.5, y + 0.8, z + 0.5), tickDelta);
        if (screen == null || screen.z < 0.0 || screen.z >= 1.0) return;
        float fontHeight = mc.textRenderer.fontHeight, icon = 16.0F, gap = 3.0F, line = 0.5F, padX = 4.0F, padY = 3.0F;
        float textWidth = mc.textRenderer.getWidth(text);
        float contentWidth = Math.max(icon, textWidth), contentHeight = icon + gap + line + gap + fontHeight;
        float width = contentWidth + 2.0F * padX, height = contentHeight + 2.0F * padY;
        float cx = (float)screen.x, cy = (float)screen.y, left = cx - width / 2.0F, top = cy - height / 2.0F;
        context.fill(Math.round(left), Math.round(top), Math.round(left + width), Math.round(top + height), 0xC80E0E0E);
        float iconX = cx - icon / 2.0F, iconY = top + padY;
        context.drawItem(new ItemStack(Items.TNT_MINECART), Math.round(iconX), Math.round(iconY));
        float lineY = iconY + icon + gap;
        context.fill(Math.round(left + padX), Math.round(lineY), Math.round(left + width - padX), Math.round(lineY) + 1, 0x32FFFFFF);
        context.drawText(mc.textRenderer, text, Math.round(cx - textWidth / 2.0F), Math.round(lineY + line + gap), 0xFFFFFFFF, false);
    }
}
