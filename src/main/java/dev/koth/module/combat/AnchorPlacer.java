package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Anchors;
import dev.koth.combat.Flags;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp AnchorPlacer: places a respawn anchor where you look (or, with Silent Aim, the best spot near your aim),
 * charges it with glowstone, and swaps to your totem for the explosion. One-Shot switches off after one anchor.
 */
public final class AnchorPlacer extends PortModule implements Rotation.Source {
    /** Anchors this module placed (other anchor modules use it for Only Own Anchors). */
    public static final List<BlockPos> placed = new CopyOnWriteArrayList<>();
    private final Range delay = range("Delay");
    private final Timer timer = new Timer();
    private int backSlot = -1, busyUntil;

    public AnchorPlacer() { super("Anchor Placer"); }

    @Override public void onEnable() { backSlot = -1; Anchors.placer = false; busyUntil = 0; Rotations.add(this); }
    @Override public void onDisable() { placed.clear(); backSlot = -1; Anchors.placer = false; busyUntil = 0; Rotations.remove(this); }
    @Override public void onJoin() { placed.clear(); }

    @Override public boolean onPacketIn(Packet<?> packet) {
        if (packet instanceof BlockUpdateS2CPacket update && update.getState() != null && update.getState().getBlock() != Blocks.RESPAWN_ANCHOR) placed.remove(update.getPos());
        return false;
    }
    @Override public boolean onUseKey() { return Anchors.guardUse(); }

    private void done() { if (is("Fire Mode", "One-Shot")) toggle(); }
    private void busy() { busyUntil = mc.player.age + 2; Anchors.placer = true; }

    @Override public void onTick() {
        Anchors.placer = mc.player != null && mc.player.age <= busyUntil;
        if (mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || Rotations.actedThisTick()) return;
        if (Flags.obbyCrystalBusy || Anchors.pearlCatch || Anchors.safeAnchor || !timer.passed(delay)) return;
        if (backSlot != -1) { busy(); Inv.select(backSlot); backSlot = -1; done(); return; }
        boolean aimedAtSpot = mc.crosshairTarget instanceof BlockHitResult hit
            && (World.solid(hit.getBlockPos()) && !World.occupied(World.offset(hit)) || World.is(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR));
        if (bool("Silent Aim") && !aimedAtSpot) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) { done(); return; }
        BlockPos pos = hit.getBlockPos();
        if (Anchors.recentlyBroken(pos) || Anchors.recentlyPlaced(pos)) return;
        boolean anchor = World.is(pos, Blocks.RESPAWN_ANCHOR);
        boolean empty = anchor && World.charges(pos) == 0, charged = anchor && World.charges(pos) > 0;
        if (charged) { busy(); explode(hit); }
        else if (!World.solid(pos) && !empty) done();
        else { busy(); place(hit, empty); }
    }

    @Override public Rotation rotation() {
        if (!bool("Silent Aim") || mc.player.isUsingItem() || !timer.passed(delay) || Rotations.actedThisTick() || Anchors.safeAnchor || Anchors.pearlCatch) return null;
        if (mc.crosshairTarget instanceof BlockHitResult hit
            && (World.solid(hit.getBlockPos()) && !World.occupied(World.offset(hit)) || World.is(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR))) return null;
        Rotation best = null;
        double bestAngle = Double.MAX_VALUE;
        for (BlockPos pos : World.around(5, World::solid)) {
            if (World.occupied(pos.up())) continue;
            Vec3d point = Anchors.topPoint(pos);
            if (point == null || mc.player.getEyePos().distanceTo(point) > 4.4) continue;
            Rotation rotation = Aim.jitter(Rotations.limitedTowards(point), point);
            float yaw = Aim.wrap(rotation.yaw - mc.player.getYaw()), pitch = rotation.pitch - mc.player.getPitch();
            if (Math.abs(yaw) > num("Silent Aim FOV")) continue;
            if (!(Aim.raycast(rotation) instanceof BlockHitResult hit) || !(hit.getBlockPos().equals(pos) || hit.getBlockPos().up().equals(pos))) continue;
            double angle = Math.sqrt(yaw * yaw + pitch * pitch);
            if (angle < bestAngle) { bestAngle = angle; best = rotation; }
        }
        if (best == null || best.flag) return best;
        if (!(Aim.raycast(best) instanceof BlockHitResult hit)) return best;
        if (Anchors.recentlyBroken(hit.getBlockPos()) || Anchors.recentlyPlaced(hit.getBlockPos())) return best;
        BlockPos pos = hit.getBlockPos();
        boolean anchor = World.is(pos, Blocks.RESPAWN_ANCHOR);
        if (anchor && World.charges(pos) > 0) explode(hit);
        else if (World.solid(pos) || anchor && World.charges(pos) == 0) place(hit, anchor && World.charges(pos) == 0);
        timer.reset();
        delay.reroll();
        return best;
    }

    private void explode(BlockHitResult hit) {
        Rotations.clear();
        switch (mode("Swap")) {
            case "Swap" -> {
                Integer totem = Inv.find(Items.TOTEM_OF_UNDYING);
                if (totem != null) {
                    if (bool("Swap Back")) backSlot = Inv.selected();
                    Inv.select(totem);
                } else if (Inv.holding(Items.GLOWSTONE)) {
                    Integer other = Inv.findOther(Items.GLOWSTONE);
                    if (other == null) return;
                    if (bool("Swap Back")) backSlot = Inv.selected();
                    Inv.select(other);
                }
                Inv.interactBlock(hit);
                if (backSlot == -1) done();
            }
            case "None" -> {
                if (!Inv.holding(Items.GLOWSTONE)) { Inv.interactBlock(hit); done(); }
            }
            default -> {}
        }
    }

    private void place(BlockHitResult hit, boolean glowstone) {
        switch (mode("Swap")) {
            case "None" -> { if (!Inv.holding(glowstone ? Items.GLOWSTONE : Items.RESPAWN_ANCHOR)) return; }
            case "Swap" -> {
                if (bool("Swap Back")) backSlot = Inv.selected();
                if (!Inv.swap(glowstone ? Blocks.GLOWSTONE : Blocks.RESPAWN_ANCHOR)) { done(); return; }
            }
            default -> {}
        }
        BlockPos at = !World.is(hit.getBlockPos(), Blocks.FIRE) && !World.is(hit.getBlockPos(), Blocks.SHORT_GRASS) ? World.offset(hit) : hit.getBlockPos();
        if (!glowstone) placed.add(at);
        Rotations.clear();
        Inv.interactBlock(hit);
        timer.reset();
        delay.reroll();
        if (backSlot == -1) done();
    }
}
