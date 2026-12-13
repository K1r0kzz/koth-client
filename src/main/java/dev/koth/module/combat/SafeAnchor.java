package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Anchors;
import dev.koth.combat.Damage;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Pvp SafeAnchor, copied line by line (fields keep Pvp's letters in the comments). */
public final class SafeAnchor extends PortModule implements Rotation.Source {
    /** Pvp SafeAnchorHelper: an anchor's own random delay, counted from when it was first seen. */
    private static final class Helper {
        final long since = System.currentTimeMillis();
        final float delay;
        Helper(float delay) { this.delay = delay; }
        boolean passed() { return (float)(System.currentTimeMillis() - since) >= delay; }
    }

    private final Range delay = range("Delay");                       // g
    private final Timer timer = new Timer();                          // r
    private final Map<BlockPos, Integer> covered = new HashMap<>();   // l
    private final Map<BlockPos, Helper> helpers = new HashMap<>();    // m
    private BlockPos lastAnchor;                                      // n
    private int lastCharges;                                          // o
    private final List<BlockPos> nearby = new ArrayList<>();          // p
    private final List<BlockPos> own = new ArrayList<>();             // q

    public SafeAnchor() { super("Safe Anchor"); }

    private Block block() { return is("Block", "Glowstone") ? Blocks.GLOWSTONE : Blocks.OBSIDIAN; }
    private float randomDelay() { return delay.low() + PortModule.RANDOM.nextFloat() * (delay.high() - delay.low()); }
    private static BlockPos offset(BlockHitResult hit) {
        return hit.getBlockPos().add(hit.getSide().getOffsetX(), hit.getSide().getOffsetY(), hit.getSide().getOffsetZ());
    }
    private boolean replaceable(BlockPos pos) { return World.is(pos, Blocks.FIRE) || World.is(pos, Blocks.SHORT_GRASS); }

    /** TickEvent3 */
    @Override public void onJoin() {
        covered.clear(); helpers.clear(); nearby.clear(); own.clear();
        lastAnchor = null; lastCharges = 0; Anchors.safeAnchor = false;
    }
    @Override public void onEnable() { Rotations.add(this); }
    @Override public void onDisable() {
        Rotations.remove(this);
        covered.clear(); helpers.clear(); nearby.clear();
        lastAnchor = null; lastCharges = 0; Anchors.safeAnchor = false;
    }

    /** j(): SafeAnchor.d() flag read by the other anchor modules. */
    private void updateFlag() {
        Anchors.safeAnchor = false;
        if (is("Mode", "Legit")) {
            if (lastAnchor == null) return;
            if (!World.is(lastAnchor, Blocks.RESPAWN_ANCHOR) || mc.player.getEntityPos().distanceTo(lastAnchor.toCenterPos()) > Inv.reach()
                || mc.player.getY() < lastAnchor.getY() || covered.getOrDefault(lastAnchor, 0) >= integer("Limit")) { lastCharges = 0; return; }
            int charges = World.charges(lastAnchor);
            if (charges > 0 && lastCharges == 0) { timer.reset(); delay.reroll(); }
            lastCharges = charges;
            if (!is("When", "Before Charge") && charges == 0) return;
            if (timer.passed(delay.rolled() + 250.0F)) return;
            if (is("Swap", "None") && !Inv.holding(block().asItem())) return;
            Anchors.safeAnchor = Damage.anchor(mc.player, lastAnchor.toCenterPos()) >= num("Min Damage");
        } else {
            for (BlockPos anchor : helpers.keySet()) {
                if (World.is(anchor, Blocks.RESPAWN_ANCHOR) && (!bool("Only Own") || own.contains(anchor)) && covered.getOrDefault(anchor, 0) < integer("Limit")) {
                    Helper helper = helpers.get(anchor);
                    boolean waiting = helper != null && !helper.passed() || !timer.passed(delay);
                    if (waiting && Damage.anchor(mc.player, anchor.toCenterPos()) >= num("Min Damage")) { Anchors.safeAnchor = true; return; }
                }
            }
        }
    }

    /** TickEvent19 */
    @Override public void onTick() {
        updateFlag();
        if (bool("Only Own")) own.removeIf(pos -> mc.world.getBlockState(pos).getBlock() != Blocks.RESPAWN_ANCHOR);
        covered.keySet().removeIf(pos -> !World.is(pos, Blocks.RESPAWN_ANCHOR));
        helpers.keySet().removeIf(pos -> !World.is(pos, Blocks.RESPAWN_ANCHOR));
        if (!is("Mode", "Legit") || mc.currentScreen != null || mc.player.isUsingItem() || !mc.player.isOnGround()) return;
        if (Rotations.actedThisTick() || lastAnchor == null) return;
        if (!World.is(lastAnchor, Blocks.RESPAWN_ANCHOR) || mc.player.getEntityPos().distanceTo(lastAnchor.toCenterPos()) > Inv.reach()) { lastAnchor = null; return; }
        if (!timer.passed(delay)) return;
        BlockPos anchor = lastAnchor;
        if (mc.player.getY() < anchor.getY()) return;
        Block block = block();
        if (is("Swap", "None") && !Inv.holding(block.asItem())) return;
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) return;
        if (Anchors.recentlyBroken(hit.getBlockPos()) || Anchors.recentlyPlaced(hit.getBlockPos())) return;
        BlockPos looked = hit.getBlockPos();
        if (anchor.equals(looked) || covered.getOrDefault(anchor, 0) >= integer("Limit")) return;
        if (is("When", "After Charge") && World.charges(anchor) == 0) return;
        if (Damage.anchor(mc.player, anchor.toCenterPos()) < num("Min Damage")) return;
        boolean level = !replaceable(looked) ? looked.getY() < anchor.getY() : looked.getY() <= anchor.getY();
        if (!level || looked.getY() < anchor.getY() - 1) return;
        BlockPos at = !replaceable(looked) ? offset(hit) : looked;
        BlockState old = mc.world.getBlockState(at);
        mc.world.setBlockState(at, block.getDefaultState());
        double damage = Damage.anchor(mc.player, anchor.toCenterPos());
        mc.world.setBlockState(at, old);
        if (damage > num("Max Damage")) return;
        covered.merge(anchor, 1, Integer::sum);
        Rotations.clear();
        Inv.withItem(block, () -> Inv.interactBlock(hit), is("Swap", "Silent"));
        notice("Safe Anchor: " + block.getName().getString() + " en " + at.toShortString() + " (anchor " + anchor.toShortString() + ")");
    }

    /** TickEvent5 */
    @Override public boolean onUseKey() { return Anchors.guardUse(); }

    /** PacketEvent2 */
    @Override public boolean onPacketOut(Packet<?> packet) {
        if (packet instanceof PlayerInteractBlockC2SPacket place) {
            var stack = place.getHand().equals(Hand.MAIN_HAND) ? mc.player.getMainHandStack() : mc.player.getOffHandStack();
            if (stack.getItem() == Items.RESPAWN_ANCHOR) {
                BlockHitResult hit = place.getBlockHitResult();
                BlockPos offset = offset(hit);
                if (!bool("Only Own") || own.contains(offset)) return false;
                own.add(!World.is(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR) && !replaceable(hit.getBlockPos()) ? offset : hit.getBlockPos());
            }
        }
        if (is("Mode", "Legit") && packet instanceof PlayerInteractBlockC2SPacket place) {
            var stack = place.getHand().equals(Hand.MAIN_HAND) ? mc.player.getMainHandStack() : mc.player.getOffHandStack();
            if (stack.getItem() == Items.RESPAWN_ANCHOR) {
                BlockHitResult hit = place.getBlockHitResult();
                lastAnchor = !World.is(hit.getBlockPos(), Blocks.RESPAWN_ANCHOR) && !replaceable(hit.getBlockPos()) ? offset(hit) : hit.getBlockPos();
                lastCharges = 0;
                timer.reset();
                delay.reroll();
            }
        }
        return false;
    }

    /** TickEvent27 (Blatant). */
    @Override public Rotation rotation() {
        if (Rotations.actedThisTick() || !is("Mode", "Blatant")) return null;
        if (mc.currentScreen != null || mc.player.isUsingItem()) return null;
        if (!timer.passed(delay)) return null;
        Block block = block();
        if (is("Swap", "None") && !Inv.holding(block.asItem())) return null;
        nearby.clear();
        for (BlockPos pos : World.around(10, p -> World.is(p, Blocks.RESPAWN_ANCHOR))) {
            if (mc.player.getEntityPos().distanceTo(pos.toCenterPos()) <= 10.0) {
                nearby.add(pos);
                helpers.computeIfAbsent(pos, key -> new Helper(randomDelay()));
            }
        }
        HitResult bestHit = null;
        Rotation best = null;
        BlockPos bestAnchor = null;
        double lowest = Double.MAX_VALUE;
        for (BlockPos anchor : nearby) {
            if (!own.contains(anchor) && bool("Only Own")) continue;
            Helper helper = helpers.get(anchor);
            if (helper == null || !helper.passed() || Damage.anchor(mc.player, anchor.toCenterPos()) < num("Min Damage")
                || covered.getOrDefault(anchor, 0) >= integer("Limit")) continue;
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    if (mc.player.getEntityPos().distanceTo(anchor.toCenterPos()) > Inv.reach()) continue;
                    BlockPos ground = anchor.add(x, -1, z);
                    if (!World.solid(ground) || World.occupied(ground.up())) continue;
                    BlockPos at = anchor.add(x, 0, z);
                    double damage = Damage.anchor(mc.player, anchor.toCenterPos(), at, block.getDefaultState());
                    if (damage > num("Max Damage")) continue;
                    Vec3d point = Anchors.topPoint(ground);
                    if (point == null) continue;
                    Rotation rotation = Rotations.limitedTowards(point);
                    float yaw = MathHelper.wrapDegrees(rotation.yaw - mc.player.getYaw());
                    if (yaw > num("FOV") || yaw < -num("FOV")) continue;
                    HitResult hit = Aim.raycast(rotation);
                    if (!(hit.getPos().distanceTo(point) > 0.5) && (bestHit == null || damage < lowest)) {
                        bestHit = hit; lowest = damage; best = rotation; bestAnchor = anchor;
                    }
                }
            }
        }
        if (bestHit == null) return null;
        if (best.flag) return best;
        HitResult chosen = bestHit;
        if (chosen instanceof BlockHitResult hit && (Anchors.recentlyBroken(hit.getBlockPos()) || Anchors.recentlyPlaced(hit.getBlockPos()))) return best;
        Inv.withItem(block, () -> Inv.interactBlock((BlockHitResult)chosen), is("Swap", "Silent"));
        BlockHitResult placed = (BlockHitResult)chosen;
        notice("Safe Anchor: " + block.getName().getString() + " en " + placed.getBlockPos().offset(placed.getSide()).toShortString()
            + " (anchor " + bestAnchor.toShortString() + ", dano " + String.format("%.1f", lowest) + ")");
        covered.merge(bestAnchor, 1, Integer::sum);
        timer.reset();
        delay.reroll();
        return best;
    }

    /** Distance from point to the segment a-b. */
    private static double lineDistance(Vec3d a, Vec3d b, Vec3d point) {
        Vec3d ab = b.subtract(a);
        double length = ab.lengthSquared();
        double t = length == 0.0 ? 0.0 : MathHelper.clamp(point.subtract(a).dotProduct(ab) / length, 0.0, 1.0);
        return point.distanceTo(a.add(ab.multiply(t)));
    }

    /** PacketEvent */
    @Override public boolean onPacketIn(Packet<?> packet) {
        if (packet instanceof BlockUpdateS2CPacket update) {
            if (update.getState() == null || update.getState().getBlock() == Blocks.RESPAWN_ANCHOR) return false;
            mc.execute(() -> own.remove(update.getPos()));
        }
        return false;
    }
}
