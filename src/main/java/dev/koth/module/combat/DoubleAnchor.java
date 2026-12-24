package dev.koth.module.combat;

import dev.koth.combat.Anchors;
import dev.koth.combat.Hotbar;
import dev.koth.combat.Inv;
import dev.koth.combat.Keys;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.mixin.InteractionManagerAccessor;
import dev.koth.simon.rotation.RotationManager;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Pvp DoubleAnchor: when you explode an anchor while holding another, a second anchor is placed instantly in the
 * same spot (optionally charged too). With Macro Bind it runs the full place / charge / explode / re-place / explode
 * sequence on one key.
 *
 * The packets are the ones of a player clicking by hand: one click per tick, before the movement packet, on the point of
 * the anchor the camera points at. The second anchor always goes where the first one was.
 */
public final class DoubleAnchor extends PortModule {
    private enum State { IDLE, PLACE_1, GLOW_1, EXPLODE_DOUBLE_1, REPLACE, GLOW_2, EXPLODE_2, RESTORE }
    private static final Logger LOG = LoggerFactory.getLogger("KOTH");
    /** Ticks a step waits for the camera or for the server's block update before the macro gives up. */
    private static final int WAIT_TICKS = 20;
    /** Ticks the automatic second anchor may take. */
    private static final int DOUBLE_WAIT_TICKS = 3;
    private static DoubleAnchor instance;
    private final Range delay = range("Delay"), macroDelay = range("Macro Delay");
    private final Timer placeTimer = new Timer(), glowTimer = new Timer(), macroTimer = new Timer(), damageWait = new Timer();
    private BlockPos lastPos;
    private int sameCount, busyUntil, startSlot = -1;
    private boolean glowPending, latched, running, waitingTick;
    private State state = State.IDLE;
    private BlockHitResult hit;
    private BlockPos pos;
    /** Anchor you just exploded yourself, where the second one goes on the next tick. */
    private BlockPos doublePos;
    private int doubleAge, glowUntil, waitSince = -1, clickAge = -1;
    /** Where the last anchor exploded, and when a new one was sent there (-1: not yet). */
    private BlockPos gone;
    private int refilledAge = -1;

    public DoubleAnchor() { super("Double Anchor"); instance = this; }

    /** Whether the anchors under the crosshair belong to this module right now; Anchor Macro waits meanwhile. */
    static boolean sequenceActive() {
        DoubleAnchor module = instance;
        return module != null && mc.player != null && (module.state != State.IDLE || module.doublePos != null || module.clickedNow());
    }

    @Override public void onEnable() { reset(); forget(); latched = false; }
    @Override public void onDisable() { reset(); forget(); latched = false; Anchors.doubleAnchor = false; busyUntil = 0; }

    private void reset() { state = State.IDLE; hit = null; pos = null; startSlot = -1; running = false; waitingTick = false; waitSince = -1; }
    private void forget() { doublePos = null; glowPending = false; clickAge = -1; gone = null; refilledAge = -1; }

    /** Your own click is dropped in a tick the module already clicked in: a player never sends both. */
    @Override public boolean onUseKey() { return clickedNow(); }
    @Override public boolean onAttackKey() { return clickedNow(); }
    private boolean clickedNow() { return mc.player.age == clickAge; }

    @Override public void onMotion(Motion motion) {
        Anchors.doubleAnchor = state != State.IDLE || mc.player != null && mc.player.age <= busyUntil;
    }

    /** The second anchor, one tick after your own click exploded the first. */
    private void placeDouble() {
        if (doublePos == null || mc.player.age <= doubleAge) return;
        boolean late = mc.player.age - doubleAge > 1 && mc.world.getBlockState(doublePos).isReplaceable();
        if (late || mc.player.age - doubleAge > DOUBLE_WAIT_TICKS || !Inv.holding(Items.RESPAWN_ANCHOR)) { doublePos = null; return; }
        BlockHitResult target = aim(doublePos);
        if (target == null) return;
        doublePos = null;
        busyUntil = mc.player.age + 2;
        click(target);
        refilledAge = mc.player.age;
        log("second anchor sent");
        glowPending = true;
        delay.reroll();
        glowTimer.reset();
        glowUntil = mc.player.age + WAIT_TICKS + (int)(delay.rolled() / 50.0F);
    }

    private void chargeDouble() {
        if (!bool("Glow Stone") || !glowPending || !glowTimer.passed(delay)) return;
        if (gone == null || mc.player.age > glowUntil) { glowPending = false; return; }
        // Still the old, charged anchor (or nothing) until the server's update arrives.
        if (!refilled(gone) && (!anchor(gone) || charged(gone))) return;
        BlockHitResult target = aim(gone);
        if (target == null) return;
        glowPending = false;
        busyUntil = mc.player.age + 2;
        Inv.withItem(Items.GLOWSTONE, () -> click(target), false);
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
        doublePos = target.getBlockPos().toImmutable();
        doubleAge = mc.player.age;
        gone = doublePos;
        refilledAge = -1;
        sameCount++;
        return false;
    }

    @Override public void onTick() {
        if (state == State.IDLE && mc.currentScreen == null) {
            placeDouble();
            if (!clickedNow()) chargeDouble();
            if (clickedNow() || doublePos != null) return;
        }
        int bind = key("Macro Bind");
        if (bind == -1 || mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || mc.player.isSneaking()) return;
        if (state != State.IDLE) { if (state == State.REPLACE || macroTimer.passed(macroDelay)) step(); return; }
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
        pos = at.toImmutable();
        startSlot = Inv.selected();
        state = State.PLACE_1;
        macroTimer.reset();
        macroDelay.reroll();
        notice("Macro: sequence started");
        // Same tick as the key, like a click: the camera still points at the block you chose.
        step();
    }

    private void step() {
        running = true;
        try {
            switch (state) {
                case PLACE_1 -> {
                    if (mc.player.getBoundingBox().intersects(new Box(pos))) { abort("player blocking placement"); return; }
                    BlockHitResult target = support();
                    if (target == null) { await("look at the block"); return; }
                    if (!placeAnchor(target)) { abort("no respawn anchor"); return; }
                    notice("Macro: placed anchor"); state = State.GLOW_1;
                }
                case GLOW_1 -> {
                    BlockHitResult target = aim(pos);
                    if (!anchor(pos) || target == null) { await("anchor missing or not in view"); return; }
                    if (!glowstone(target)) { abort("no glowstone"); return; }
                    notice("Macro: charged anchor"); state = State.EXPLODE_DOUBLE_1;
                }
                case EXPLODE_DOUBLE_1 -> {
                    BlockHitResult target = aim(pos);
                    if (!charged(pos) || target == null) { await("anchor not charged or not in view"); return; }
                    if (!explode(target)) { abort("explode failed"); return; }
                    gone = pos;
                    refilledAge = -1;
                    state = State.REPLACE;
                }
                // The very next tick, in the same spot, whether the server already removed the first anchor or not.
                case REPLACE -> {
                    if (!is("Macro Swap", "None") || Inv.holding(Items.RESPAWN_ANCHOR)) {
                        // Later than the next tick the server knows the spot is empty: then only the block below or behind counts.
                        BlockHitResult target = waitSince < 0 || !mc.world.getBlockState(pos).isReplaceable() ? aim(pos) : support();
                        if (target == null) { await("spot not in view"); return; }
                        if (!placeAnchor(target)) { abort("no respawn anchor (2)"); return; }
                        refilledAge = mc.player.age;
                    }
                    notice("Macro: exploded + double-placed"); state = State.GLOW_2;
                }
                case GLOW_2 -> {
                    BlockHitResult target = aim(pos);
                    if (!anchor(pos) && !refilled(pos) || target == null) { await("double failed"); return; }
                    if (!glowstone(target)) { abort("no glowstone (2)"); return; }
                    notice("Macro: charged again"); state = State.EXPLODE_2; damageWait.reset(); waitingTick = false;
                }
                case EXPLODE_2 -> {
                    if (waitForDamageTick()) {
                        if (!waitingTick) { notice("Macro: waiting for damage tick"); waitingTick = true; }
                        return;
                    }
                    BlockHitResult target = aim(pos);
                    if (!charged(pos) && !refilled(pos) || target == null) { await("second anchor not charged or not in view"); return; }
                    waitingTick = false;
                    if (!explode(target)) { abort("explode failed (2)"); return; }
                    notice("Macro: exploded again"); state = State.RESTORE;
                }
                case RESTORE -> {
                    if (bool("Macro Swap Back") && is("Macro Swap", "Swap") && startSlot != -1) { int slot = startSlot; Rotations.runNextTick(() -> Inv.select(slot)); }
                    notice("Macro: done");
                    log("done at " + pos.toShortString());
                    reset();
                    return;
                }
                default -> { return; }
            }
            waitSince = -1;
            macroTimer.reset();
            macroDelay.reroll();
        } finally { running = false; }
    }

    /** Tries the same step again next tick, for up to {@link #WAIT_TICKS}. */
    private void await(String why) {
        if (waitSince < 0) {
            waitSince = mc.player.age;
            log("waiting at " + state + ": " + why + "; block " + mc.world.getBlockState(pos).getBlock() + " at " + pos.toShortString());
        } else if (mc.player.age - waitSince > WAIT_TICKS) abort(why);
    }

    private void abort(String why) {
        log("aborted at " + state + ": " + why);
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

    /** False in a tick where a click could not go out with your own camera (a silent aim is on, or something already acted). */
    private boolean free() {
        if (Rotations.held() || Rotations.last() != null || Rotations.actedThisTick() || clickedNow()) return false;
        if (RotationManager.INSTANCE.hasAdaptiveController()) return false;
        var engine = KothCombatClient.handlerManager;
        return engine == null || !engine.getRotationManager().isSilentRotationActive();
    }
    /** The point of the block at this position the camera points at, whatever is there by now; null when it is out of view. */
    private BlockHitResult aim(BlockPos at) {
        if (!free()) return null;
        Vec3d eye = mc.player.getEyePos();
        Vec3d end = eye.add(mc.player.getRotationVec(1.0F).multiply(mc.player.getBlockInteractionRange()));
        BlockHitResult target = Box.raycast(List.of(new Box(BlockPos.ORIGIN)), eye, end, at);
        if (target == null || target.getType() != HitResult.Type.BLOCK) return null;
        BlockHitResult first = mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        boolean covered = first.getType() == HitResult.Type.BLOCK && !first.getBlockPos().equals(at)
            && eye.squaredDistanceTo(first.getPos()) < eye.squaredDistanceTo(target.getPos()) - 1.0E-3;
        return covered ? null : target;
    }
    /** The block you pressed the key on, at the point the camera points at now. */
    private BlockHitResult support() {
        BlockHitResult target = aim(hit.getBlockPos());
        if (target == null) return null;
        BlockPos on = target.getBlockPos();
        return pos.equals(mc.world.getBlockState(on).isReplaceable() ? on : World.offset(target)) ? target : null;
    }
    /** Client Side Anchors shows a barrier where an anchor exploded until the server answers, and swallows block clicks on it. */
    private boolean hidden(BlockPos at) { return at.equals(gone) && mc.world.getBlockState(at).isOf(Blocks.BARRIER); }
    /** Still hidden although the server must have placed the second anchor by now. */
    private boolean refilled(BlockPos at) {
        if (refilledAge < 0 || !hidden(at)) return false;
        var entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return mc.player.age - refilledAge >= 3 + (entry == null ? 0 : entry.getLatency()) / 50;
    }
    private void click(BlockHitResult target) {
        boolean outer = running;
        running = true;
        clickAge = mc.player.age;
        try {
            if (!hidden(target.getBlockPos())) { Inv.interactBlock(target); return; }
            if (Hotbar.blocked() || Rotations.held()) return;
            // The same slot, use and swing packets as for the anchor that would still be there without that mod.
            Inv.sync();
            ((InteractionManagerAccessor)mc.interactionManager).kothPort$sendSequencedPacket(mc.world,
                sequence -> new PlayerInteractBlockC2SPacket(Hand.MAIN_HAND, target, sequence));
            mc.player.swingHand(Hand.MAIN_HAND);
            Rotations.acted();
        } finally { running = outer; }
    }
    private void log(String line) { LOG.info("[DoubleAnchor] {}", line); }
    private boolean placeAnchor(BlockHitResult target) {
        if (is("Macro Swap", "None")) { if (!Inv.holding(Items.RESPAWN_ANCHOR)) return false; }
        else if (!Inv.swap(Blocks.RESPAWN_ANCHOR)) return false;
        click(target);
        return true;
    }
    private boolean glowstone(BlockHitResult target) {
        if (is("Macro Swap", "None")) { if (!Inv.holding(Items.GLOWSTONE)) return false; }
        else if (!Inv.swap(Blocks.GLOWSTONE)) return false;
        click(target);
        return true;
    }
    private boolean explode(BlockHitResult target) {
        if (is("Macro Swap", "None")) { if (Inv.holding(Items.GLOWSTONE)) return false; }
        else Inv.select(integer("Macro Explode Slot") - 1);
        click(target);
        return true;
    }
}
