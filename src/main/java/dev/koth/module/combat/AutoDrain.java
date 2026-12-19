package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Pvp AutoDrain: picks up enemy water/lava sources near you with an empty bucket (or covers them with a cobweb),
 * never your own. Legit uses your crosshair; Silent Aim finds the source and aims server-side.
 */
public final class AutoDrain extends PortModule implements Rotation.Source {
    private final Range delay = range("Delay");
    private final Timer timer = new Timer();
    private final List<BlockPos> own = new CopyOnWriteArrayList<>(), drained = new CopyOnWriteArrayList<>();
    private int backSlot = -1;
    private boolean waitingBack;

    public AutoDrain() { super("Auto Drain"); }

    @Override public void onEnable() { backSlot = -1; waitingBack = false; timer.reset(); Rotations.add(this); }
    @Override public void onDisable() {
        if (bool("Swap Back") && backSlot != -1) {
            int slot = backSlot;
            if (Rotations.actedThisTick()) Rotations.runNextTick(() -> Inv.select(slot)); else Inv.select(slot);
            backSlot = -1;
        }
        drained.clear();
        waitingBack = false;
        Rotations.remove(this);
    }
    @Override public void onJoin() { own.clear(); drained.clear(); backSlot = -1; waitingBack = false; }

    private boolean finishBack() {
        if (!waitingBack || backSlot == -1) return false;
        if (timer.passed(delay)) {
            if (bool("Swap Back") && bool("Interact")) Inv.select(backSlot);
            backSlot = -1;
            waitingBack = false;
            timer.reset();
            delay.reroll();
        }
        return true;
    }
    private boolean haveTools() { return Inv.find(Items.BUCKET) != null || bool("Fallback to Cobweb") && Inv.find(Items.COBWEB) != null; }
    private boolean targetNear() {
        PlayerEntity target = Targets.closestPlayer();
        return target != null && !(target.getEntityPos().distanceTo(mc.player.getEntityPos()) > 10.0);
    }

    @Override public void onTick() {
        own.removeIf(pos -> !liquid(mc.world.getBlockState(pos).getBlock()));
        drained.removeIf(pos -> !liquid(mc.world.getBlockState(pos).getBlock()));
        if (!is("Mode", "Legit") || mc.player.isUsingItem() || Rotations.actedThisTick()) return;
        if (finishBack() || !timer.passed(delay) || !haveTools() || !targetNear()) return;
        BlockHitResult hit = lookedAt();
        if (hit == null || !drainable(hit.getBlockPos())) return;
        if (drain(hit.getBlockPos(), hit)) { timer.reset(); delay.reroll(); }
    }

    @Override public Rotation rotation() {
        if (Rotations.actedThisTick() || !is("Mode", "Silent Aim") || mc.player.isUsingItem()) return null;
        if (waitingBack && backSlot != -1) { finishBack(); return null; }
        if (!timer.passed(delay) || !haveTools() || !targetNear()) return null;
        BlockHitResult hit = nearest();
        if (hit == null) return null;
        BlockPos pos = hit.getBlockPos();
        boolean web = Inv.find(Items.BUCKET) == null && bool("Fallback to Cobweb");
        Rotation rotation;
        if (web) {
            Vec3d top = Vec3d.ofCenter(pos.down()).add(0.0, 0.5, 0.0);
            rotation = Rotations.limitedTowards(top);
            HitResult below = dev.koth.combat.Aim.raycast(rotation);
            if (below == null || below.getType() != HitResult.Type.BLOCK || !(below instanceof BlockHitResult blockHit)) return null;
            hit = blockHit;
        } else rotation = Rotations.limitedTowards(hit.getPos());
        if (Math.abs(dev.koth.combat.Aim.wrap(rotation.yaw - mc.player.getYaw())) > num("Silent Aim FOV")) return null;
        if (rotation.flag) return rotation;
        Rotations.set(rotation);
        if (drain(pos, hit)) { timer.reset(); delay.reroll(); }
        return rotation;
    }

    @Override public boolean onPacketOut(Packet<?> packet) {
        if (packet instanceof PlayerInteractBlockC2SPacket place) {
            var stack = place.getHand() == Hand.MAIN_HAND ? mc.player.getMainHandStack() : mc.player.getOffHandStack();
            if (stack.getItem() == Items.WATER_BUCKET || stack.getItem() == Items.LAVA_BUCKET) {
                BlockHitResult hit = place.getBlockHitResult();
                own.add(hit.getBlockPos().offset(hit.getSide()));
            }
        }
        return false;
    }

    private boolean drain(BlockPos pos, BlockHitResult hit) {
        if (drained.contains(pos)) return false;
        if (Inv.find(Items.BUCKET) != null) {
            if (!Inv.holding(Items.BUCKET)) {
                if (is("Swap", "None")) return false;
                if (backSlot == -1) backSlot = Inv.selected();
                Inv.swap(Items.BUCKET);
                return true;
            }
            if (bool("Interact")) { Inv.use(Hand.MAIN_HAND); waitingBack = true; }
            drained.add(pos);
            return true;
        }
        return bool("Fallback to Cobweb") && cover(pos, hit);
    }
    private boolean cover(BlockPos pos, BlockHitResult hit) {
        if (!bool("Interact")) return false;
        if (!Inv.holding(Items.COBWEB)) {
            if (is("Swap", "None") || Inv.find(Items.COBWEB) == null) return false;
            if (backSlot == -1) backSlot = Inv.selected();
            Inv.swap(Items.COBWEB);
            return true;
        }
        if (!is("Mode", "Silent Aim")) {
            if (!(mc.crosshairTarget instanceof BlockHitResult crosshair)) return false;
            hit = crosshair;
        }
        Inv.interactBlock(hit);
        drained.add(pos);
        waitingBack = backSlot != -1;
        return true;
    }

    private BlockHitResult lookedAt() {
        Vec3d eyes = mc.player.getEyePos(), look = mc.player.getRotationVec(1.0F);
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eyes, eyes.add(look.multiply(Inv.reach())),
            RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.SOURCE_ONLY, mc.player));
        return hit != null && hit.getType() == HitResult.Type.BLOCK ? hit : null;
    }
    private BlockHitResult nearest() {
        Vec3d eyes = mc.player.getEyePos();
        for (BlockPos pos : BlockPos.iterateOutwards(mc.player.getBlockPos(), 5, 5, 5)) {
            if (mc.player.getEntityPos().distanceTo(pos.toCenterPos()) > Inv.reach() || !drainable(pos)) continue;
            Box box = new Box(pos);
            Vec3d closest = new Vec3d(Math.max(box.minX, Math.min(eyes.x, box.maxX)), Math.max(box.minY, Math.min(eyes.y, box.maxY)), Math.max(box.minZ, Math.min(eyes.z, box.maxZ)));
            if (eyes.distanceTo(closest) > Inv.reach()) continue;
            BlockHitResult hit = mc.world.raycast(new RaycastContext(eyes, box.getCenter(), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.SOURCE_ONLY, mc.player));
            if (hit.getType() != HitResult.Type.MISS && hit.getBlockPos().getManhattanDistance(pos) == 0) return hit;
        }
        return null;
    }
    private boolean drainable(BlockPos pos) {
        Block block = mc.world.getBlockState(pos).getBlock();
        if (!liquid(block) || !mc.world.getFluidState(pos).isStill() || drained.contains(pos) || own.contains(pos)) return false;
        if (multi("Liquid", "Water") && block == Blocks.WATER || multi("Liquid", "Lava") && block == Blocks.LAVA) return true;
        return multi("Liquid", "Water On Web") && block == Blocks.WATER && nextToWeb(pos) || multi("Liquid", "Lava On Web") && block == Blocks.LAVA && nextToWeb(pos);
    }
    private static boolean liquid(Block block) { return block == Blocks.WATER || block == Blocks.LAVA; }
    private boolean nextToWeb(BlockPos pos) {
        for (Direction direction : Direction.values()) if (mc.world.getBlockState(pos.offset(direction)).getBlock() == Blocks.COBWEB) return true;
        return false;
    }
}
