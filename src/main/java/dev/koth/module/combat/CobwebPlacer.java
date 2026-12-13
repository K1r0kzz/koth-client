package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp CobwebPlacer. Manual: places one cobweb where you look and switches off. Auto: predicts where the closest
 * enemy will be (or land, with Only When Falling) and places a cobweb there with a server-side aim.
 */
public final class CobwebPlacer extends PortModule implements Rotation.Source {
    private final Range delay = range("Delay");
    private final Timer timer = new Timer();
    private int stage, websThisFall, returnSlot = -1, inventoryBack = -1, inventoryHotbar = -1;
    private Integer originalSlot;
    private Vec3d predicted;
    private java.util.UUID fallTarget;

    public CobwebPlacer() { super("Cobweb Placer"); }

    @Override public void onEnable() { stage = 0; originalSlot = null; predicted = null; fallTarget = null; websThisFall = 0; returnSlot = inventoryBack = inventoryHotbar = -1; Rotations.add(this); }
    @Override public void onDisable() { restore(); Rotations.remove(this); predicted = null; }

    // ---- Manual -------------------------------------------------------------------------------
    @Override public void onMotion(Motion motion) {
        if (!motion.pre || is("Mode", "Auto") || mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem()) return;
        if (Rotations.actedThisTick() || !timer.passed(delay)) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) { toggle(); return; }
        if (mc.world.getBlockState(hit.getBlockPos()).isReplaceable()) { toggle(); return; }
        if (bool("Silent")) {
            if (Inv.withItem(Blocks.COBWEB, () -> Inv.interactBlock(hit), true)) toggle();
            return;
        }
        switch (stage) {
            case 0 -> {
                originalSlot = Inv.selected();
                if (!Inv.swap(Blocks.COBWEB)) { toggle(); return; }
                next();
            }
            case 1 -> { Inv.interactBlock(hit); next(); }
            case 2 -> {
                if (is("Switch Back", "Slot")) Inv.select(integer("Switch Slot") - 1);
                else if (is("Switch Back", "Original") && originalSlot != null) Inv.select(originalSlot);
                toggle();
            }
            default -> {}
        }
    }
    private void next() { timer.reset(); delay.reroll(); stage++; }

    // ---- Auto ---------------------------------------------------------------------------------
    @Override public void onTick() {
        if (!is("Mode", "Auto")) return;
        if (inventoryBack != -1 && !Rotations.actedThisTick()) { Inv.swapSlot(inventoryBack, inventoryHotbar); inventoryBack = inventoryHotbar = -1; }
        if (returnSlot != -1 && !Rotations.actedThisTick()) { Inv.select(returnSlot); returnSlot = -1; }
    }

    @Override public Rotation rotation() {
        if (!is("Mode", "Auto")) { predicted = null; return null; }
        if (mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem() || Rotations.actedThisTick() || !timer.passed(delay)) return null;
        PlayerEntity target = Targets.closestPlayer();
        if (target == null || mc.player.distanceTo(target) > num("Target Range") || World.webBetween(target)) { predicted = null; return null; }
        Integer hotbar = Inv.find(Blocks.COBWEB);
        int inventory = -1;
        if (hotbar == null && bool("From Inventory")) {
            List<Integer> slots = Inv.all(Items.COBWEB, false);
            if (!slots.isEmpty()) inventory = slots.getFirst();
        }
        if (hotbar == null && inventory == -1) { predicted = null; return null; }
        boolean noSwap = is("Swap", "None");
        if (noSwap && !Inv.holding(Items.COBWEB) && inventory == -1) { predicted = null; return null; }
        Vec3d spot;
        if (!bool("Only When Falling")) spot = predict(target);
        else {
            if (fallTarget == null || !fallTarget.equals(target.getUuid()) || World.heightAboveGround(target) < 0.3F) { fallTarget = target.getUuid(); websThisFall = 0; }
            if (websThisFall >= integer("Max Webs Per Fall")) { predicted = null; return null; }
            spot = landing(target);
            if (spot == null || spot.y >= target.getEntityPos().y - 0.5) { predicted = null; return null; }
        }
        if (spot == null) return null;
        predicted = spot;
        BlockPos base = BlockPos.ofFloored(spot);
        BlockPos[] spots = bool("Head Trap") ? new BlockPos[]{base, base.up()} : new BlockPos[]{base};
        Rotation best = null, fallback = null;
        BlockHitResult bestHit = null;
        double bestAngle = Double.MAX_VALUE;
        Vec3d eyes = mc.player.getEyePos();
        double reach = Inv.reach();
        BlockPos feet = mc.player.getBlockPos(), head = feet.up();
        for (BlockPos pos : spots) {
            if (pos.equals(feet) || pos.equals(head)) continue;
            BlockState state = mc.world.getBlockState(pos);
            if (!state.isReplaceable() || !state.getFluidState().isEmpty()) continue;
            for (Direction direction : Direction.values()) {
                BlockPos against = pos.offset(direction);
                BlockState support = mc.world.getBlockState(against);
                if (support.isAir() || support.isReplaceable() || !support.getFluidState().isEmpty()) continue;
                Direction face = direction.getOpposite();
                Vec3d point = new Vec3d(against.getX() + 0.5 + face.getOffsetX() * 0.5, against.getY() + 0.5 + face.getOffsetY() * 0.5, against.getZ() + 0.5 + face.getOffsetZ() * 0.5);
                if (eyes.distanceTo(point) > reach) continue;
                Rotation rotation = Rotations.limitedTowards(point);
                float yaw = Aim.wrap(rotation.yaw - mc.player.getYaw());
                if (rotation.flag) { if (fallback == null) fallback = rotation; continue; }
                if (!(Aim.raycast(rotation) instanceof BlockHitResult hit) || !hit.getBlockPos().equals(against) || hit.getSide() != face || eyes.distanceTo(hit.getPos()) > reach) continue;
                float pitch = rotation.pitch - mc.player.getPitch();
                double angle = Math.sqrt(yaw * yaw + pitch * pitch);
                if (angle < bestAngle) { bestAngle = angle; best = rotation; bestHit = hit; }
            }
        }
        if (best == null) return fallback;
        if (!Inv.holding(Items.COBWEB) && !noSwap && hotbar != null) {
            Inv.select(hotbar);
            Rotations.acted();
            return best;
        }
        Rotation last = Rotations.last();
        if (last != null) {
            if (!(Aim.raycast(last) instanceof BlockHitResult confirm) || !confirm.getBlockPos().equals(bestHit.getBlockPos()) || confirm.getSide() != bestHit.getSide()) return best;
            bestHit = confirm;
        }
        if (!Inv.holding(Items.COBWEB) && inventory != -1) {
            int current = Inv.selected();
            Inv.swapSlot(inventory, current);
            Inv.interactBlock(bestHit);
            inventoryBack = inventory;
            inventoryHotbar = current;
        } else {
            Inv.interactBlock(bestHit);
            switchBack(hotbar);
        }
        placed();
        return best;
    }

    private void switchBack(Integer cobwebSlot) {
        switch (mode("Auto Switch Back")) {
            case "Slot" -> returnSlot = integer("Auto Switch Slot") - 1;
            case "Original" -> { if (originalSlot != null) returnSlot = originalSlot; }
            default -> {}
        }
    }
    private void placed() {
        if (bool("Only When Falling")) websThisFall++;
        timer.reset();
        delay.reroll();
    }
    private void restore() {
        if (mc.player == null) return;
        if (inventoryBack != -1) { Inv.swapSlot(inventoryBack, inventoryHotbar); inventoryBack = inventoryHotbar = -1; }
        if (returnSlot != -1) { Inv.select(returnSlot); returnSlot = -1; }
    }

    /** Where the target will stand after Lead Ticks (ground path) or where it lands (air path). */
    private Vec3d predict(PlayerEntity target) {
        return World.heightAboveGround(target) < 0.3F ? groundPath(target) : airPath(target);
    }
    private Vec3d airPath(PlayerEntity target) {
        Vec3d pos = target.getEntityPos(), last = World.lastPos(target), velocity = target.getVelocity();
        Vec3d motion = new Vec3d(pos.x - last.x, Math.min(pos.y - last.y, velocity.y), pos.z - last.z), previous = pos;
        int ticks = integer("Lead Ticks"), bottom = mc.world.getBottomY();
        for (int i = 0; i < ticks; i++) {
            previous = pos;
            pos = pos.add(motion);
            BlockPos below = BlockPos.ofFloored(pos.x, pos.y - 0.1, pos.z);
            if (!mc.world.getBlockState(below).isAir()) return new Vec3d(pos.x, below.getY() + 1.0, pos.z);
            if (pos.y <= bottom) return null;
            motion = motion.subtract(0.0, 0.08, 0.0).multiply(0.91, 0.98, 0.91);
        }
        return previous;
    }
    private Vec3d groundPath(PlayerEntity target) {
        Vec3d pos = target.getEntityPos(), last = World.lastPos(target);
        Vec3d motion = new Vec3d(pos.x - last.x, 0.0, pos.z - last.z);
        int ticks = integer("Lead Ticks");
        for (int i = 0; i < ticks; i++) {
            pos = pos.add(motion.x, 0.0, motion.z);
            if (mc.world.getBlockState(BlockPos.ofFloored(pos.x, pos.y - 0.1, pos.z)).isAir()) break;
            motion = motion.multiply(0.999, 1.0, 0.999);
            if (Math.abs(motion.x) < 0.005 && Math.abs(motion.z) < 0.005) break;
        }
        return pos;
    }
    /** Fall simulation in quarter steps until the target's feet touch a collidable block. */
    private Vec3d landing(PlayerEntity target) {
        Vec3d pos = target.getEntityPos(), last = World.lastPos(target), velocity = target.getVelocity();
        Vec3d motion = new Vec3d(pos.x - last.x, Math.min(pos.y - last.y, velocity.y), pos.z - last.z);
        Box box = target.getBoundingBox();
        double half = Math.max((box.maxX - box.minX) / 2.0, 0.15);
        int bottom = mc.world.getBottomY();
        double x = pos.x, y = pos.y, z = pos.z;
        for (int tick = 0; tick < 80; tick++) {
            for (int step = 0; step < 4; step++) {
                double nx = x + motion.x / 4, ny = y + motion.y / 4, nz = z + motion.z / 4;
                if (motion.y <= 0.0 && grounded(nx, ny, nz, half)) return new Vec3d(nx, MathHelper.floor(ny - 1.0E-4) + 1.0, nz);
                x = nx; y = ny; z = nz;
            }
            if (y <= bottom) return null;
            motion = motion.subtract(0.0, 0.08, 0.0).multiply(0.91, 0.98, 0.91);
        }
        return null;
    }
    private boolean grounded(double x, double y, double z, double half) {
        int minX = MathHelper.floor(x - half + 0.001), maxX = MathHelper.floor(x + half - 0.001);
        int minZ = MathHelper.floor(z - half + 0.001), maxZ = MathHelper.floor(z + half - 0.001), by = MathHelper.floor(y - 0.001);
        for (int bx = minX; bx <= maxX; bx++) for (int bz = minZ; bz <= maxZ; bz++) {
            BlockPos pos = new BlockPos(bx, by, bz);
            BlockState state = mc.world.getBlockState(pos);
            if (!state.isAir() && !state.getCollisionShape(mc.world, pos).isEmpty()) return true;
        }
        return false;
    }

    @Override public void onRenderWorld(float tickDelta) {
        if (!is("Mode", "Auto") || !bool("Render") || predicted == null) return;
        BlockPos pos = BlockPos.ofFloored(predicted);
        int color = color("Render Color");
        Render3D.box(new Box(pos), 0, color);
        if (bool("Head Trap")) Render3D.box(new Box(pos.up()), 0, color);
    }
}
