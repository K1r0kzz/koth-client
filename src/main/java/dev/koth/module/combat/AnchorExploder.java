package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Anchors;
import dev.koth.combat.Flags;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp AnchorExploder: when you look at a respawn anchor it charges it with glowstone and explodes it holding
 * your Explode Slot (put a totem there). Silent Aim does it for anchors near your aim without moving the camera.
 */
public final class AnchorExploder extends PortModule implements Rotation.Source {
    private final Range delay = range("Delay");
    private final Timer timer = new Timer();
    private final List<BlockPos> own = new CopyOnWriteArrayList<>();
    private int glowBack = -1, explodeBack = -1;

    public AnchorExploder() { super("Anchor Exploder"); }

    @Override public void onEnable() { Rotations.add(this); }
    @Override public void onDisable() { own.clear(); glowBack = explodeBack = -1; Anchors.exploder = false; Rotations.remove(this); }
    @Override public void onJoin() { own.clear(); }
    @Override public boolean onUseKey() { return Anchors.guardUse(); }

    @Override public void onTick() {
        if (mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || Rotations.actedThisTick()) return;
        if (Flags.obbyCrystalBusy || Anchors.pearlCatch || Anchors.safeAnchor || !timer.passed(delay)) return;
        timer.reset();
        delay.reroll();
        if (bool("Only Own Anchors")) own.removeIf(pos -> mc.world.getBlockState(pos).getBlock() != Blocks.RESPAWN_ANCHOR);
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) return;
        if (!World.is(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR)) { Anchors.exploder = false; return; }
        Anchors.exploder = true;
        if (Anchors.recentlyBroken(hit.getBlockPos()) || Anchors.recentlyPlaced(hit.getBlockPos())) return;
        if (bool("Glowstone") && charge()) return;
        if (bool("Explode")) explode();
    }

    private boolean ownOk(BlockPos pos) { return !bool("Only Own Anchors") || own.contains(pos); }
    private boolean targetHurt() {
        if (!bool("Explode Damage Tick")) return false;
        PlayerEntity target = Targets.closestPlayer();
        return target != null && mc.player.distanceTo(target) < 10.0F && target.hurtTime != 0;
    }

    private boolean charge() {
        if (glowBack != -1) { Inv.select(glowBack); glowBack = -1; return false; }
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) return false;
        BlockPos pos = hit.getBlockPos();
        if (mc.player.isSneaking() || !World.is(pos, Blocks.RESPAWN_ANCHOR) || !ownOk(pos) || World.charges(pos) != 0) return false;
        if (!holdGlowstone()) return false;
        Rotations.clear();
        Inv.interactBlock(hit);
        return true;
    }
    private boolean holdGlowstone() {
        switch (mode("Glowstone Swap")) {
            case "None" -> { return Inv.holding(Items.GLOWSTONE); }
            case "Swap" -> {
                if (bool("Glowstone Swap Back")) glowBack = Inv.selected();
                return Inv.swap(Blocks.GLOWSTONE);
            }
            default -> { return true; }
        }
    }
    private boolean holdExplodeSlot() {
        int slot = integer("Explode Slot") - 1;
        switch (mode("Explode Swap")) {
            case "None" -> { return slot == Inv.selected(); }
            case "Swap" -> {
                if (bool("Explode Swap Back")) explodeBack = Inv.selected();
                Inv.select(slot);
                return true;
            }
            default -> { return true; }
        }
    }

    private void explode() {
        if (targetHurt()) return;
        if (explodeBack != -1) { Inv.select(explodeBack); explodeBack = -1; return; }
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) return;
        BlockPos pos = hit.getBlockPos();
        if (mc.player.isSneaking() || !World.is(pos, Blocks.RESPAWN_ANCHOR) || !ownOk(pos) || World.charges(pos) == 0) return;
        if (!holdExplodeSlot()) return;
        Rotations.clear();
        Inv.interactBlock(hit);
        Anchors.exploded(pos);
        if (bool("Disable After Explode")) toggle();
    }

    @Override public Rotation rotation() {
        boolean glow = multi("Silent Aim", "Glowstone") && bool("Glowstone"), boom = multi("Silent Aim", "Explode") && bool("Explode");
        if (!glow && !boom || mc.player.isUsingItem() || Rotations.actedThisTick() || Anchors.safeAnchor || Anchors.pearlCatch) return null;
        if (mc.crosshairTarget instanceof BlockHitResult hit && World.is(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR)) return null;
        Rotation best = null;
        boolean bestIsGlow = false;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : World.around(5, p -> World.is(p, Blocks.RESPAWN_ANCHOR))) {
            if (mc.player.getEntityPos().distanceTo(pos.toCenterPos()) > Inv.reach() || !ownOk(pos)) continue;
            int charges = World.charges(pos);
            boolean needsGlow = glow && charges == 0, canBoom = boom && charges > 0;
            if (!needsGlow && !canBoom) continue;
            Vec3d point = Anchors.topPoint(pos);
            if (point == null) point = pos.toCenterPos();
            Rotation rotation = Aim.jitter(Rotations.limitedTowards(point), point);
            float yaw = Aim.wrap(rotation.yaw - mc.player.getYaw());
            if (yaw > num("Silent Aim FOV") || yaw < -num("Silent Aim FOV")) continue;
            if (!(Aim.raycast(rotation) instanceof BlockHitResult hit) || !hit.getBlockPos().equals(pos)) continue;
            double distance = mc.player.getEntityPos().distanceTo(pos.toCenterPos());
            if (distance < bestDistance) { bestDistance = distance; best = rotation; bestIsGlow = needsGlow; }
        }
        if (best == null || best.flag) return best;
        if (!(Aim.raycast(best) instanceof BlockHitResult hit)) return null;
        if (Anchors.recentlyBroken(hit.getBlockPos()) || Anchors.recentlyPlaced(hit.getBlockPos())) return best;
        if (bestIsGlow) {
            if (!holdGlowstone()) return null;
            Inv.interactBlock(hit);
        } else {
            if (!holdExplodeSlot() || targetHurt()) return null;
            Inv.interactBlock(hit);
            Anchors.exploded(hit.getBlockPos());
        }
        return best;
    }

    @Override public boolean onPacketOut(Packet<?> packet) {
        if (packet instanceof PlayerInteractBlockC2SPacket place && bool("Only Own Anchors")) {
            var stack = place.getHand().equals(Hand.MAIN_HAND) ? mc.player.getMainHandStack() : mc.player.getOffHandStack();
            if (stack.getItem() == Items.RESPAWN_ANCHOR) {
                BlockHitResult hit = place.getBlockHitResult();
                BlockPos against = hit.getBlockPos(), next = World.offset(hit);
                BlockPos at = !World.is(against, Blocks.RESPAWN_ANCHOR) && !World.is(against, Blocks.FIRE) && !World.is(against, Blocks.SHORT_GRASS) ? next : against;
                if (!own.contains(next)) own.add(at);
            }
        }
        return false;
    }
    @Override public boolean onPacketIn(Packet<?> packet) {
        if (packet instanceof BlockUpdateS2CPacket update && update.getState() != null && update.getState().getBlock() != Blocks.RESPAWN_ANCHOR) own.remove(update.getPos());
        return false;
    }
}
