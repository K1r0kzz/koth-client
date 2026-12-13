package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Pvp AutoCart: rail + TNT minecart placement. On Bow Shot drops a cart where your arrow lands; Trigger Bind places
 * one at your crosshair and shoots it; Overload stacks several carts; Auto Hit Placed aims your drawn bow at carts.
 */
public final class AutoCart extends PortModule implements Rotation.Source {
    private enum State { IDLE, SWITCH_RAIL, SWITCH_CART, SWITCH_SAFE, WAIT_BACK, SWITCH_WEAPON, USE_WEAPON, CHARGE_BOW, RELEASE_BOW }
    private static final Item[] RAILS = {Items.RAIL, Items.POWERED_RAIL, Items.DETECTOR_RAIL, Items.ACTIVATOR_RAIL};
    private static final Block[] RAIL_BLOCKS = {Blocks.RAIL, Blocks.POWERED_RAIL, Blocks.DETECTOR_RAIL, Blocks.ACTIVATOR_RAIL};
    private static final Set<Item> SAFE = Set.of(Items.OBSIDIAN, Items.CRYING_OBSIDIAN, Items.NETHERITE_BLOCK, Items.DEEPSLATE, Items.COBBLED_DEEPSLATE, Items.ENDER_CHEST, Items.RESPAWN_ANCHOR);
    private final Range overloadDelay = range("Overload Delay");
    private final Timer overloadTimer = new Timer();
    private State state = State.IDLE;
    private boolean bowMode, aimed, crossbow, overloading, overloadWait, overloadShot, triggerHeld, overloadHeld, skipPacket, releaseNow, shotGuard;
    private int x, y, z, startSlot = -1, wait, tries, placedCarts, releaseWaits, pulledSlot = -1;
    private BlockPos landing, overloadTarget;
    private TntMinecartEntity autoTarget;
    private Rotation weaponAim;

    public AutoCart() { super("AutoCart"); }

    @Override public void onEnable() {
        reset();
        triggerHeld = key("Trigger Bind") != -1 && Keys.down(key("Trigger Bind"));
        overloadHeld = key("Overload Bind") != -1 && Keys.down(key("Overload Bind"));
        autoTarget = null; releaseNow = false; skipPacket = false; shotGuard = false;
        Rotations.add(this);
    }
    @Override public void onDisable() { Keys.releaseUse(); reset(); autoTarget = null; releaseNow = false; Rotations.remove(this); }

    private void reset() {
        state = State.IDLE; bowMode = false; startSlot = -1; wait = tries = 0; crossbow = false; landing = null; aimed = false;
        weaponAim = null; overloading = false; placedCarts = 0; overloadWait = false; releaseWaits = 0; overloadShot = false; overloadTarget = null;
    }

    private static boolean isRail(Item item) { for (Item rail : RAILS) if (item == rail) return true; return false; }
    private boolean railAt(BlockPos pos) { Block block = mc.world.getBlockState(pos).getBlock(); for (Block rail : RAIL_BLOCKS) if (block == rail) return true; return false; }
    private int railSlot() { for (int slot = 0; slot < 9; slot++) if (isRail(mc.player.getInventory().getStack(slot).getItem())) return slot; return -1; }
    private int safeSlot() { for (int slot = 0; slot < 9; slot++) if (SAFE.contains(mc.player.getInventory().getStack(slot).getItem())) return slot; return -1; }
    private static boolean loaded(ItemStack stack) { return stack.getItem() == Items.CROSSBOW && stack.get(DataComponentTypes.CHARGED_PROJECTILES) != null; }
    private int crossbowSlot() { for (int slot = 0; slot < 9; slot++) if (loaded(mc.player.getInventory().getStack(slot))) return slot; return -1; }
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
    private boolean overloadPressed() { int bind = key("Overload Bind"); return integer("Overload") > 1 && bind != -1 && Keys.down(bind); }
    private int minCharge() { return Math.max(integer("Min Charge"), 3); }
    private float pull() {
        if (crossbowSlot() != -1) return 1.0500001F;
        return Inv.find(Items.BOW) != null ? BowItem.getPullProgress(minCharge()) : -1.0F;
    }
    private boolean drawingBow() { return mc.player != null && mc.player.isUsingItem() && mc.player.getActiveItem().getItem() == Items.BOW; }
    private boolean holdingLauncher() { ItemStack stack = mc.player.getMainHandStack(); return stack.getItem() == Items.BOW || loaded(stack); }
    private boolean cartAt(BlockPos pos) {
        for (Entity entity : mc.world.getOtherEntities(null, new Box(pos))) if (entity instanceof TntMinecartEntity) return true;
        return false;
    }
    private boolean inReach(double px, double py, double pz) {
        Vec3d eyes = mc.player.getEyePos();
        double reach = Inv.reach(), dx = px - eyes.x, dy = py - eyes.y, dz = pz - eyes.z;
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }
    private boolean railInReach(BlockPos ground) { return inReach(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5); }

    /** Block an arrow shot with this rotation and pull lands on. */
    private BlockPos landing(float yaw, float pitch, float pull) {
        Vec3d eyes = mc.player.getEyePos();
        double px = eyes.x, py = eyes.y - 0.1, pz = eyes.z;
        double yawRad = Math.toRadians(yaw), pitchRad = Math.toRadians(pitch);
        double vx = -MathHelper.sin((float)yawRad) * MathHelper.cos((float)pitchRad), vy = -MathHelper.sin((float)pitchRad), vz = MathHelper.cos((float)yawRad) * MathHelper.cos((float)pitchRad);
        double length = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (length == 0.0) return null;
        float speed = MathHelper.clamp(pull, 0.0F, 1.05F) * 3.0F;
        vx = vx / length * speed; vy = vy / length * speed; vz = vz / length * speed;
        vx += mc.player.getVelocity().x; vz += mc.player.getVelocity().z;
        if (!mc.player.isOnGround()) vy += mc.player.getVelocity().y;
        for (int tick = 0; tick < 300; tick++) {
            Vec3d from = new Vec3d(px, py, pz);
            px += vx; py += vy; pz += vz;
            vx *= 0.99; vy *= 0.99; vz *= 0.99; vy -= 0.05;
            BlockHitResult hit = mc.world.raycast(new RaycastContext(from, new Vec3d(px, py, pz), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) return hit.getBlockPos();
            if (py < -65.0) break;
        }
        return null;
    }
    /** Arc solution: a pitch whose arrow lands within 2 blocks of the point, chosen along the Arc setting. */
    private Rotation arc(Vec3d point, float pull) {
        Vec3d eyes = mc.player.getEyePos();
        float yaw = (float)Math.toDegrees(Math.atan2(point.z - eyes.z, point.x - eyes.x)) - 90.0F;
        List<float[]> shots = new ArrayList<>();
        double best = Double.MAX_VALUE;
        for (float pitch = -89.0F; pitch <= 60.0F; pitch += 0.5F) {
            BlockPos land = landing(yaw, pitch, pull);
            if (land == null) continue;
            double distance = land.toCenterPos().squaredDistanceTo(point);
            shots.add(new float[]{pitch, (float)distance});
            if (distance < best) best = distance;
        }
        if (best > 4.0 || shots.isEmpty()) return null;
        int index = Math.min((int)Math.round(integer("Arc") / 100.0 * (shots.size() - 1)), shots.size() - 1);
        float pitch = shots.get(index)[0];
        for (float p = pitch - 0.5F; p <= pitch + 0.5F; p += 0.05F) {
            BlockPos land = landing(yaw, p, pull);
            if (land == null) continue;
            double distance = land.toCenterPos().squaredDistanceTo(point);
            if (distance < best) { best = distance; pitch = p; }
        }
        Rotation base = Rotations.limitedTowards(point);
        Rotation result = new Rotation(base.yaw, pitch);
        result.flag = base.flag;
        return result;
    }
    private void planAt(float yaw, float pitch, float pull) {
        BlockPos land = landing(yaw, pitch, pull);
        if (land != null && !cartAt(land.up()) && !cartAt(land) && mc.world.getBlockState(land.up()).isReplaceable() && railInReach(land)) {
            landing = land; aimed = true; state = State.SWITCH_RAIL; wait = 0;
        } else reset();
    }
    private void planFromLook(float pull) {
        Rotation last = Rotations.last();
        planAt(last != null ? last.yaw : mc.player.getYaw(), last != null ? last.pitch : mc.player.getPitch(), pull);
    }
    private void afterCarts() {
        overloadWait = false;
        if (bowMode && !overloadShot) { wait = integer("Switch Delay"); state = State.SWITCH_WEAPON; }
        else { wait = integer("Bow Back Delay"); state = State.WAIT_BACK; }
    }
    private void place(BlockHitResult hit) {
        if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) { mc.player.swingHand(Hand.MAIN_HAND); Rotations.acted(); }
    }
    private BlockHitResult railHit() {
        if (aimed && landing != null) {
            x = landing.getX(); y = landing.getY() + 1; z = landing.getZ();
            return new BlockHitResult(new Vec3d(x + 0.5, landing.getY() + 1.0, z + 0.5), Direction.UP, landing, false);
        }
        if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getSide() == Direction.UP) {
            BlockPos ground = hit.getBlockPos();
            x = ground.getX(); y = ground.getY() + 1; z = ground.getZ();
            return hit;
        }
        return null;
    }
    private TntMinecartEntity lookedCart() {
        Vec3d eyes = mc.player.getEyePos(), look = mc.player.getRotationVec(1.0F);
        TntMinecartEntity best = null;
        double bestScore = Double.MAX_VALUE, range = num("Auto Hit Range");
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof TntMinecartEntity cart)) continue;
            double distance = eyes.distanceTo(cart.getEntityPos());
            if (distance > range) continue;
            Vec3d to = cart.getEntityPos().subtract(eyes);
            if (Math.sqrt(to.x * to.x + to.z * to.z) < 1.0E-6) continue;
            double angle = Math.acos(MathHelper.clamp((float)look.dotProduct(to.normalize()), -1.0F, 1.0F));
            double score = angle * 8.0 + distance * 0.05;
            if (score < bestScore) { bestScore = score; best = cart; }
        }
        return best;
    }

    @Override public boolean onPacketOut(Packet<?> packet) {
        if (skipPacket) { skipPacket = false; return false; }
        if (!bool("On Bow Shot") || state != State.IDLE || shotGuard || mc.player == null || mc.world == null) return false;
        Item held = mc.player.getMainHandStack().getItem();
        boolean shot = false;
        float pull = 1.0F;
        if (packet instanceof PlayerActionC2SPacket action && action.getAction() == PlayerActionC2SPacket.Action.RELEASE_USE_ITEM && held == Items.BOW) {
            int use = mc.player.getItemUseTime();
            if (use < 4) return false;
            shot = true;
            pull = BowItem.getPullProgress(use);
        } else if (packet instanceof PlayerInteractItemC2SPacket && loaded(mc.player.getMainHandStack())) { shot = true; pull = 1.0500001F; }
        if (!shot || railSlot() == -1 || cartSlot() == null) return false;
        BlockPos land = null;
        if (is("Place Mode", "Trajectory")) {
            land = landing(mc.player.getYaw(), mc.player.getPitch(), pull);
            if (land == null || cartAt(land.up()) || cartAt(land) || !mc.world.getBlockState(land.up()).isReplaceable() || !railInReach(land)) return false;
        }
        startSlot = Inv.selected();
        bowMode = false;
        if (land != null) { landing = land; aimed = true; }
        overloading = overloadPressed();
        placedCarts = 0;
        state = State.SWITCH_RAIL;
        wait = 0;
        return false;
    }

    @Override public void onTick() {
        int triggerBind = key("Trigger Bind"), overloadBind = key("Overload Bind");
        boolean trigger = triggerBind != -1 && Keys.down(triggerBind), triggerPress = trigger && !triggerHeld;
        triggerHeld = trigger;
        boolean overload = overloadBind != -1 && Keys.down(overloadBind), overloadPress = overload && !overloadHeld;
        overloadHeld = overload;
        if (!mc.options.useKey.isPressed()) shotGuard = false;
        if (state == State.IDLE && (triggerPress || overloadPress)) {
            boolean stacked = overloadPressed();
            boolean launcher = crossbowSlot() != -1 || Inv.find(Items.BOW) != null;
            if (railSlot() != -1 && cartSlot() != null && (!stacked || launcher)) {
                startSlot = Inv.selected();
                bowMode = true;
                overloadShot = stacked;
                overloadTarget = stacked && mc.crosshairTarget instanceof BlockHitResult hit ? hit.getBlockPos() : null;
                landing = null; aimed = false; shotGuard = true;
                overloading = overloadPressed();
                placedCarts = 0;
                state = stacked ? State.SWITCH_WEAPON : State.SWITCH_RAIL;
                wait = 0;
            }
        }
        if (releaseNow && state == State.IDLE && drawingBow()) {
            skipPacket = true;
            mc.options.useKey.setPressed(false);
            if (mc.player.isUsingItem()) mc.interactionManager.stopUsingItem(mc.player);
            releaseNow = false;
            autoTarget = null;
            return;
        }
        if (bool("Auto Hit Placed") && state == State.IDLE && drawingBow()) {
            autoTarget = lookedCart();
            if (autoTarget != null && mc.player.getItemUseTime() >= integer("Auto Hit Min Charge")) {
                Rotation current = Rotations.current();
                if (current != null && !current.flag) releaseNow = true;
            }
        } else { autoTarget = null; releaseNow = false; }
        if (state == State.IDLE) return;
        switch (state) {
            case SWITCH_RAIL -> {
                int rail = railSlot();
                if (rail == -1) { reset(); return; }
                BlockHitResult hit = railHit();
                if (hit == null) { if (++tries > 10) reset(); return; }
                if (!inReach(x + 0.5, y + 0.5, z + 0.5)) { reset(); return; }
                Inv.select(rail);
                place(hit);
                wait = integer("Switch Delay");
                state = State.SWITCH_CART;
            }
            case SWITCH_CART -> {
                if (wait > 0) { wait--; return; }
                if (overloadWait) { if (!overloadTimer.passed(overloadDelay)) return; overloadWait = false; }
                Integer cart = bool("Overload Hotbar Only") && placedCarts > 0 ? Inv.find(Items.TNT_MINECART) : cartSlot();
                if (cart == null) { if (placedCarts > 0) afterCarts(); else reset(); return; }
                if (mc.player.getInventory().getStack(cart).getItem() != Items.TNT_MINECART) return;
                if (!inReach(x + 0.5, y + 0.5, z + 0.5)) { reset(); return; }
                BlockHitResult hit = new BlockHitResult(new Vec3d(x + 0.5, y + 0.125, z + 0.5), Direction.UP, new BlockPos(x, y, z), false);
                if (placedCarts >= 1) Inv.withSlot(cart, () -> place(hit), true);
                else { Inv.select(cart); Inv.interactBlock(hit); }
                placedCarts++;
                if ((overloading || overloadPressed()) && placedCarts < integer("Overload")) { overloadTimer.reset(); overloadDelay.reroll(); overloadWait = true; return; }
                if (bool("Safe Blocks")) { state = State.SWITCH_SAFE; wait = integer("Bow Back Delay"); } else afterCarts();
            }
            case SWITCH_SAFE -> {
                if (wait > 0) { wait--; return; }
                int safe = safeSlot();
                if (safe == -1) { afterCarts(); return; }
                if (mc.crosshairTarget instanceof BlockHitResult hit && hit.getSide() == Direction.UP) {
                    BlockPos ground = hit.getBlockPos();
                    Vec3d me = mc.player.getEntityPos();
                    double toCart = me.distanceTo(new Vec3d(x + 0.5, y + 0.5, z + 0.5)), toBlock = me.distanceTo(ground.toCenterPos());
                    if (ground.getY() <= (int)Math.floor(me.y) && toBlock < toCart && !railAt(ground) && !mc.world.getBlockState(ground).isReplaceable()
                        && inReach(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5)) { Inv.select(safe); place(hit); }
                }
                afterCarts();
            }
            case WAIT_BACK -> {
                if (!bool("Switch Back To Bow")) { reset(); return; }
                if (wait > 0) { wait--; return; }
                if (startSlot != -1) Inv.select(startSlot);
                reset();
            }
            case SWITCH_WEAPON -> {
                if (wait > 0) { wait--; return; }
                int bow = crossbowSlot();
                Integer plain = Inv.find(Items.BOW);
                if (bow != -1) { Inv.select(bow); crossbow = true; }
                else {
                    if (plain == null) { reset(); return; }
                    Inv.select(plain);
                    crossbow = false;
                }
                state = State.USE_WEAPON;
            }
            case USE_WEAPON -> {
                if (crossbow) {
                    shotGuard = true;
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                    if (overloadShot) planFromLook(1.0500001F); else reset();
                } else {
                    mc.options.useKey.setPressed(true);
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                    wait = integer("Min Charge");
                    state = State.CHARGE_BOW;
                }
            }
            case CHARGE_BOW -> {
                if (!mc.options.useKey.isPressed()) mc.options.useKey.setPressed(true);
                if (mc.player.getItemUseTime() < minCharge()) return;
                releaseWaits = 0;
                state = State.RELEASE_BOW;
            }
            case RELEASE_BOW -> {
                Rotation current = Rotations.current();
                if (weaponAim != null && current != null && current.flag && releaseWaits++ < 10) { if (!mc.options.useKey.isPressed()) mc.options.useKey.setPressed(true); return; }
                float pull = BowItem.getPullProgress(mc.player.getItemUseTime());
                Rotation last = Rotations.last();
                float yaw = last != null ? last.yaw : mc.player.getYaw(), pitch = last != null ? last.pitch : mc.player.getPitch();
                Keys.releaseUse();
                if (mc.player.isUsingItem()) { shotGuard = true; mc.interactionManager.stopUsingItem(mc.player); }
                if (overloadShot) planAt(yaw, pitch, pull); else reset();
            }
            default -> {}
        }
    }

    @Override public Rotation rotation() {
        if (mc.player == null || mc.world == null) return null;
        if (bool("Auto Hit Placed") && state == State.IDLE && drawingBow()) {
            TntMinecartEntity cart = autoTarget != null ? autoTarget : lookedCart();
            if (cart != null) {
                Rotation aim = arc(cart.getEntityPos().add(0.0, 0.25, 0.0), 1.0F);
                if (aim != null && Math.abs(Aim.wrap(aim.yaw - mc.player.getYaw())) <= num("Silent Aim FOV")) return aim;
            }
        }
        boolean shooting = state == State.USE_WEAPON || state == State.CHARGE_BOW || state == State.RELEASE_BOW;
        if (bowMode && overloadShot && overloadTarget != null && shooting) {
            float pull = pull();
            weaponAim = pull > 0.0F ? arc(overloadTarget.toCenterPos(), pull) : null;
            if (weaponAim != null && Math.abs(Aim.wrap(weaponAim.yaw - mc.player.getYaw())) <= num("Silent Aim FOV")) return weaponAim;
        }
        if (bowMode && !overloadShot && (state == State.SWITCH_SAFE || state == State.SWITCH_WEAPON || shooting)) {
            float pull = pull();
            weaponAim = pull > 0.0F ? arc(new Vec3d(x + 0.5, y + 0.5, z + 0.5), pull) : null;
            if (weaponAim != null && Math.abs(Aim.wrap(weaponAim.yaw - mc.player.getYaw())) <= num("Silent Aim FOV")) return weaponAim;
        }
        if (bool("Silent Aim") && is("Place Mode", "Trajectory") && aimed && landing != null && (state == State.SWITCH_RAIL || state == State.SWITCH_CART)) {
            BlockPos rail = landing.up();
            Rotation rotation = Rotations.limitedTowards(new Vec3d(rail.getX() + 0.5, rail.getY() + 0.5, rail.getZ() + 0.5));
            if (Math.abs(Aim.wrap(rotation.yaw - mc.player.getYaw())) <= num("Silent Aim FOV")) return rotation;
        }
        return null;
    }

    @Override public void onRenderWorld(float tickDelta) {
        if (!bool("Render Path") || !is("Place Mode", "Trajectory") || !holdingLauncher()) return;
        Rotation last = Rotations.last();
        float yaw = last != null ? last.yaw : mc.player.getYaw(), pitch = last != null ? last.pitch : mc.player.getPitch();
        float pull;
        if (mc.player.getMainHandStack().getItem() == Items.BOW) {
            if (!mc.player.isUsingItem()) return;
            pull = BowItem.getPullProgress(mc.player.getItemUseTime());
            if (pull < 0.05F) return;
        } else pull = 1.0500001F;
        BlockPos land = landing(yaw, pitch, pull);
        if (land == null) return;
        int color = color("Render Color");
        int outline = (Math.min(255, ((color >>> 24) & 255) + 100) << 24) | (color & 0xFFFFFF);
        Render3D.box(new Box(land.up()), color, outline);
    }
}
