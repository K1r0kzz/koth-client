package dev.koth.module.combat;

import dev.koth.combat.Anchors;
import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.state.property.Properties;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp DoubleAnchor: when you explode an anchor while holding another, a second anchor is placed instantly in the
 * same spot (optionally charged too). With Macro Bind it runs the full place / charge / explode / re-place / explode
 * sequence on one key.
 */
public final class DoubleAnchor extends PortModule {
    private enum State { IDLE, PLACE_1, GLOW_1, EXPLODE_DOUBLE_1, GLOW_2, EXPLODE_2, RESTORE }
    private final Range delay = range("Delay"), macroDelay = range("Macro Delay");
    private final Timer placeTimer = new Timer(), glowTimer = new Timer(), macroTimer = new Timer(), damageWait = new Timer();
    private BlockPos lastPos;
    private int sameCount, busyUntil, startSlot = -1;
    private boolean glowPending, latched, running, waitingTick;
    private State state = State.IDLE;
    private BlockHitResult hit;
    private BlockPos pos;

    public DoubleAnchor() { super("Double Anchor"); }

    @Override public void onEnable() { reset(); latched = false; }
    @Override public void onDisable() { reset(); latched = false; Anchors.doubleAnchor = false; busyUntil = 0; }

    private void reset() { state = State.IDLE; hit = null; pos = null; startSlot = -1; running = false; waitingTick = false; }

    @Override public void onMotion(Motion motion) {
        Anchors.doubleAnchor = running || mc.player != null && mc.player.age <= busyUntil;
        if (!bool("Glow Stone") || !glowPending || !glowTimer.passed(delay)) return;
        glowPending = false;
        if (!(mc.crosshairTarget instanceof BlockHitResult target)) return;
        var state = mc.world.getBlockState(target.getBlockPos());
        if (state.getBlock() == Blocks.RESPAWN_ANCHOR && state.get(Properties.CHARGES) == 0) {
            busyUntil = mc.player.age + 2;
            Anchors.doubleAnchor = true;
            Inv.withItem(Items.GLOWSTONE, () -> Inv.interactBlock(target), false);
        }
    }

    @Override public boolean onPacketOut(Packet<?> packet) {
        if (running || !(packet instanceof PlayerInteractBlockC2SPacket) || !placeTimer.passed(200.0F)) return false;
        if (!Inv.holding(Items.RESPAWN_ANCHOR) || !(mc.crosshairTarget instanceof BlockHitResult target)) return false;
        var state = mc.world.getBlockState(target.getBlockPos());
        if (!state.isOf(Blocks.RESPAWN_ANCHOR) || state.get(Properties.CHARGES) == 0) return false;
        if (RANDOM.nextFloat() * 100.0F > num("Chance")) return false;
        if (target.getBlockPos().equals(lastPos)) { if (sameCount >= 1) return false; }
        else { lastPos = target.getBlockPos(); sameCount = 0; }
        placeTimer.reset();
        busyUntil = mc.player.age + 2;
        Anchors.doubleAnchor = true;
        mc.execute(() -> Inv.interactBlock(target));
        glowPending = true;
        delay.reroll();
        glowTimer.reset();
        sameCount++;
        return false;
    }

    @Override public void onTick() {
        int bind = key("Macro Bind");
        if (bind == -1 || mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || mc.player.isSneaking()) return;
        if (state != State.IDLE) { if (macroTimer.passed(macroDelay)) step(); return; }
        boolean down = Keys.down(bind);
        if (!down) { latched = false; return; }
        if (latched && !bool("Macro Hold Repeat")) return;
        if (!macroTimer.passed(macroDelay)) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult target) || target.getType() != HitResult.Type.BLOCK) return;
        if (!World.solid(target.getBlockPos()) || mc.world.getBlockState(target.getBlockPos()).isOf(Blocks.RESPAWN_ANCHOR)) return;
        BlockPos at = mc.world.getBlockState(target.getBlockPos()).isReplaceable() ? target.getBlockPos() : World.offset(target);
        if (mc.player.getBoundingBox().intersects(new Box(at))) return;
        latched = true;
        hit = target;
        pos = at;
        startSlot = Inv.selected();
        state = State.PLACE_1;
        macroTimer.reset();
        macroDelay.reroll();
        notice("Macro: sequence started");
    }

    private void step() {
        running = true;
        try {
            switch (state) {
                case PLACE_1 -> {
                    if (mc.player.getBoundingBox().intersects(new Box(pos))) { abort("player blocking placement"); return; }
                    if (!placeAnchor(hit)) { abort("no respawn anchor"); return; }
                    notice("Macro: placed anchor"); state = State.GLOW_1;
                }
                case GLOW_1 -> {
                    if (!anchor(pos)) { abort("anchor missing"); return; }
                    if (!glowstone(top(pos))) { abort("no glowstone"); return; }
                    notice("Macro: charged anchor"); state = State.EXPLODE_DOUBLE_1;
                }
                case EXPLODE_DOUBLE_1 -> {
                    if (!charged(pos)) { abort("anchor not charged"); return; }
                    if (!explodeAndReplace(top(pos))) { abort("explode failed"); return; }
                    notice("Macro: exploded + double-placed"); state = State.GLOW_2;
                }
                case GLOW_2 -> {
                    if (!anchor(pos)) { abort("double failed"); return; }
                    if (!glowstone(top(pos))) { abort("no glowstone (2)"); return; }
                    notice("Macro: charged again"); state = State.EXPLODE_2; damageWait.reset(); waitingTick = false;
                }
                case EXPLODE_2 -> {
                    if (!charged(pos)) { abort("second anchor not charged"); return; }
                    if (waitForDamageTick()) {
                        if (!waitingTick) { notice("Macro: waiting for damage tick"); waitingTick = true; }
                        return;
                    }
                    waitingTick = false;
                    if (!explode(top(pos))) { abort("explode failed (2)"); return; }
                    notice("Macro: exploded again"); state = State.RESTORE;
                }
                case RESTORE -> {
                    if (bool("Macro Swap Back") && is("Macro Swap", "Swap") && startSlot != -1) { int slot = startSlot; Rotations.runNextTick(() -> Inv.select(slot)); }
                    notice("Macro: done");
                    reset();
                    return;
                }
                default -> { return; }
            }
            macroTimer.reset();
            macroDelay.reroll();
        } finally { running = false; }
    }

    private void abort(String why) {
        if (is("Macro Swap", "Swap") && startSlot != -1) { int slot = startSlot; Rotations.runNextTick(() -> Inv.select(slot)); }
        notice("Macro aborted: " + why);
        reset();
        macroTimer.reset();
        macroDelay.reroll();
    }
    private boolean waitForDamageTick() {
        if (!bool("Macro Damage Tick")) return false;
        PlayerEntity target = Targets.closestPlayer();
        if (target == null || mc.player.distanceTo(target) >= num("Macro Damage Tick Range") || target.hurtTime == 0) return false;
        return !damageWait.passed(integer("Macro Damage Tick Max Wait"));
    }
    private boolean anchor(BlockPos at) { return mc.world.getBlockState(at).isOf(Blocks.RESPAWN_ANCHOR); }
    private boolean charged(BlockPos at) { return anchor(at) && mc.world.getBlockState(at).get(Properties.CHARGES) > 0; }
    private BlockHitResult top(BlockPos at) {
        Vec3d point = Anchors.topPoint(at);
        if (point == null) point = new Vec3d(at.getX() + 0.5, at.getY() + 1.0, at.getZ() + 0.5);
        return new BlockHitResult(point, Direction.UP, at, false);
    }
    private boolean placeAnchor(BlockHitResult target) {
        if (is("Macro Swap", "None")) { if (!Inv.holding(Items.RESPAWN_ANCHOR)) return false; }
        else if (!Inv.swap(Blocks.RESPAWN_ANCHOR)) return false;
        Inv.interactBlock(target);
        return true;
    }
    private boolean glowstone(BlockHitResult target) {
        if (is("Macro Swap", "None")) { if (!Inv.holding(Items.GLOWSTONE)) return false; }
        else if (!Inv.swap(Blocks.GLOWSTONE)) return false;
        Inv.interactBlock(target);
        return true;
    }
    private boolean explode(BlockHitResult target) {
        if (is("Macro Swap", "None")) { if (Inv.holding(Items.GLOWSTONE)) return false; }
        else Inv.select(integer("Macro Explode Slot") - 1);
        Inv.interactBlock(target);
        return true;
    }
    private boolean explodeAndReplace(BlockHitResult target) {
        if (!explode(target)) return false;
        if (is("Macro Swap", "None")) { if (Inv.holding(Items.RESPAWN_ANCHOR)) Inv.interactBlock(target); }
        else if (Inv.swap(Blocks.RESPAWN_ANCHOR)) Inv.interactBlock(target);
        return true;
    }
}
