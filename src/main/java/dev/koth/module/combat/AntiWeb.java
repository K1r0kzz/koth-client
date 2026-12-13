package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp AntiWeb: when you are stuck in cobwebs it pours water on the top web (water breaks webs) and scoops it back
 * up. Legit waits for you to look at the web; Blatant aims server-side.
 */
public final class AntiWeb extends PortModule implements Rotation.Source {
    private enum State { IDLE, PLACE, WAIT, SCOOP, BACK }
    private static final int MAX_WAIT = 40, MAX_TRIES = 6;
    private final Range delay = range("Delay");
    private final Timer timer = new Timer(), notice = new Timer();
    private State state = State.IDLE;
    private BlockPos top, bottom;
    private int backSlot = -1, waited, tries;

    public AntiWeb() { super("Anti Web"); }

    @Override public void onEnable() { reset(); Rotations.add(this); }
    @Override public void onDisable() {
        if (bool("Swap Back") && backSlot != -1) {
            int slot = backSlot;
            if (Rotations.actedThisTick()) Rotations.runNextTick(() -> Inv.select(slot)); else Inv.select(slot);
            backSlot = -1;
        }
        reset();
        Rotations.remove(this);
    }
    @Override public void onJoin() { reset(); }

    private void reset() { state = State.IDLE; top = bottom = null; waited = tries = 0; timer.reset(); delay.reroll(); }
    private void say(String message) { if (notice.passed(3000.0F)) { notice(message); notice.reset(); } }
    private void next(State to) { state = to; timer.reset(); delay.reroll(); }
    private void abort() {
        if (bool("Swap Back") && backSlot != -1 && !Rotations.actedThisTick()) { Inv.select(backSlot); backSlot = -1; }
        reset();
    }

    @Override public void onTick() {
        if (mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || Rotations.actedThisTick()) return;
        switch (state) {
            case IDLE -> find();
            case WAIT -> {
                if (cleared()) { next(State.SCOOP); }
                else if (++waited > MAX_WAIT) { say("The water never cleared the web."); abort(); }
            }
            case BACK -> {
                if (!timer.passed(delay)) return;
                if (bool("Swap Back") && backSlot != -1 && !Rotations.actedThisTick()) { Inv.select(backSlot); backSlot = -1; }
                reset();
            }
            default -> {}
        }
        if (is("Mode", "Legit")) legit();
    }

    private boolean web(BlockPos pos) { return pos != null && mc.world.getBlockState(pos).getBlock() == Blocks.COBWEB; }

    private void find() {
        BlockPos feet = mc.player.getBlockPos(), found = null;
        if (web(feet.down())) found = feet.down();
        else if (web(feet)) found = feet;
        else if (web(feet.up())) found = feet.up();
        if (found == null && bool("Partial Webs")) {
            Box box = mc.player.getBoundingBox();
            search:
            for (int y = 0; y <= 1; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                BlockPos pos = feet.add(x, y, z);
                if (web(pos) && box.maxX > pos.getX() && box.minX < pos.getX() + 1 && box.maxZ > pos.getZ() && box.minZ < pos.getZ() + 1
                    && box.maxY > pos.getY() && box.minY < pos.getY() + 1) { found = pos; break search; }
            }
        }
        if (found == null) return;
        bottom = found;
        top = found;
        while (web(top.up())) top = top.up();
        if (is("Swap", "Normal") && Inv.find(Items.WATER_BUCKET) == null) say("No water bucket in hotbar.");
        else if (mc.world.getFluidState(top.up()).isStill()) { state = State.WAIT; waited = 0; }
        else if (!mc.world.getBlockState(top.up()).isReplaceable()) say("No room above the web for water.");
        else { waited = tries = 0; next(State.PLACE); }
    }
    private boolean cleared() {
        for (BlockPos pos = bottom; !web(pos); pos = pos.up()) if (pos.equals(top)) return true;
        return false;
    }
    private Vec3d aimPoint(BlockPos pos) {
        float yaw = (float)Math.toRadians(mc.player.getYaw());
        return pos.toCenterPos().add(-Math.sin(yaw) * 0.25, 0.0, Math.cos(yaw) * 0.25);
    }

    private void legit() {
        switch (state) {
            case PLACE -> {
                if (!timer.passed(delay)) return;
                if (!web(top)) {
                    if (mc.world.getFluidState(top.up()).isStill()) { waited = 0; next(State.WAIT); } else next(State.BACK);
                    return;
                }
                if (!hold(Items.WATER_BUCKET)) return;
                if (!(mc.crosshairTarget instanceof BlockHitResult hit) || !hit.getBlockPos().equals(top)) return;
                if (Inv.use(Hand.MAIN_HAND)) { waited = 0; next(State.WAIT); }
            }
            case SCOOP -> {
                if (!timer.passed(delay) || !hold(Items.BUCKET)) return;
                if (!mc.world.getFluidState(top.up()).isStill()) { next(State.BACK); return; }
                if (useLooking(Aim.from(mc.player, top.up().toCenterPos()))) next(State.BACK);
                else if (++tries > MAX_TRIES) { say("Couldn't scoop the water."); next(State.BACK); }
            }
            default -> {}
        }
    }

    @Override public Rotation rotation() {
        if (!is("Mode", "Blatant") || mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || Rotations.actedThisTick()) return null;
        State current = state;
        if (current != State.PLACE && current != State.SCOOP || !timer.passed(delay)) return null;
        Vec3d point = aimPoint(current == State.PLACE ? top : top.up());
        Rotation rotation = Rotations.limitedTowards(point);
        if (rotation.flag) return rotation;
        Rotations.set(rotation);
        if (current == State.PLACE) {
            if (!hold(Items.WATER_BUCKET)) return null;
            if (useLooking(rotation)) { waited = 0; next(State.WAIT); }
        } else {
            if (!hold(Items.BUCKET)) return null;
            if (!mc.world.getFluidState(top.up()).isStill()) { next(State.BACK); return null; }
            if (useLooking(rotation)) next(State.BACK);
            else if (++tries > MAX_TRIES) { say("Couldn't scoop the water."); next(State.BACK); }
        }
        return rotation;
    }

    private boolean useLooking(Rotation rotation) {
        float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
        mc.player.setYaw(rotation.yaw);
        mc.player.setPitch(rotation.pitch);
        try { return Inv.use(Hand.MAIN_HAND); }
        finally { mc.player.setYaw(yaw); mc.player.setPitch(pitch); }
    }
    /** Holds the item: true when already in hand; otherwise swaps (Normal) and waits a tick. */
    private boolean hold(Item item) {
        if (Inv.holding(item)) return true;
        if (!is("Swap", "Normal")) return false;
        if (Inv.find(item) == null) { abort(); return false; }
        if (backSlot == -1) backSlot = Inv.selected();
        Inv.swap(item);
        return false;
    }
}
