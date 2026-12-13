package dev.koth.combat;

import java.util.Map;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.*;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Shared anchor helpers: Pvp MathUtil3 + NetworkUtil2 (recently broken blocks, explosions, own placements),
 * ArmorUtil (use-key guard while an anchor module runs) and RaycastUtil (visible points on a block).
 */
public final class Anchors {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private static final Map<BlockPos, Long> broken = new java.util.concurrent.ConcurrentHashMap<>(), explosions = new java.util.concurrent.ConcurrentHashMap<>(), placed = new java.util.concurrent.ConcurrentHashMap<>();
    /** Busy flags of the anchor modules (AutoAnchor.B, AnchorExploder.o, AnchorPlacer.k, DoubleAnchor.s, AnchorPearlCatch.C). */
    public static volatile boolean autoAnchor, exploder, placer, doubleAnchor, pearlCatch, safeAnchor;
    private Anchors() {}

    /** MathUtil3.b: remembers an explosion we triggered at a position. */
    public static void exploded(BlockPos pos) { explosions.put(pos.toImmutable(), System.currentTimeMillis()); }
    /** MathUtil3.a_boolean: the block was just broken (300 ms) or an explosion happened near it (100 ms, 6.5 blocks). */
    public static boolean recentlyBroken(BlockPos pos) {
        long now = System.currentTimeMillis();
        Long time = broken.get(pos);
        if (time != null && now - time < 300L) return true;
        for (var entry : explosions.entrySet()) {
            if (now - entry.getValue() <= 100L && entry.getKey().getSquaredDistance(pos) <= 42.25) return true;
        }
        return false;
    }
    /** MathUtil3.b_boolean: we placed a block there in the last 120 ms. */
    public static boolean recentlyPlaced(BlockPos pos) {
        Long time = placed.get(pos);
        return time != null && System.currentTimeMillis() - time < 120L;
    }

    static void packetIn(Packet<?> packet) {
        long now = System.currentTimeMillis();
        if (packet instanceof BlockUpdateS2CPacket update) {
            if (update.getState() != null && (update.getState().isAir() || update.getState().getBlock() == Blocks.FIRE)) broken.put(update.getPos().toImmutable(), now);
        } else if (packet instanceof ChunkDeltaUpdateS2CPacket delta) {
            delta.visitUpdates((pos, state) -> { if (state.isAir() || state.getBlock() == Blocks.FIRE) broken.put(pos.toImmutable(), now); });
        } else if (packet instanceof ExplosionS2CPacket explosion) {
            Vec3d center = explosion.center();
            explosions.put(BlockPos.ofFloored(center.x, center.y, center.z), now);
        }
        prune(now);
    }
    static void packetOut(Packet<?> packet) {
        if (!(packet instanceof PlayerInteractBlockC2SPacket place) || mc.player == null || mc.world == null) return;
        if (!(mc.player.getStackInHand(place.getHand()).getItem() instanceof BlockItem)) return;
        BlockHitResult hit = place.getBlockHitResult();
        BlockPos pos = hit.getBlockPos();
        if (mc.world.getBlockState(pos).getBlock() == Blocks.RESPAWN_ANCHOR) return;
        long now = System.currentTimeMillis();
        placed.put(pos.offset(hit.getSide()).toImmutable(), now);
        if (mc.world.getBlockState(pos).isReplaceable()) placed.put(pos.toImmutable(), now);
        prune(now);
    }
    private static void prune(long now) {
        if (broken.size() > 256) broken.entrySet().removeIf(entry -> now - entry.getValue() > 2000L);
        if (explosions.size() > 64) explosions.entrySet().removeIf(entry -> now - entry.getValue() > 2000L);
        if (placed.size() > 256) placed.entrySet().removeIf(entry -> now - entry.getValue() > 2000L);
    }

    /** ArmorUtil.a: blocks the vanilla use key while an anchor module is busy (unless you use food/bows/etc). */
    public static boolean guardUse() {
        if (mc.player == null || mc.world == null) return false;
        if (!(autoAnchor || exploder || placer || doubleAnchor || pearlCatch || safeAnchor)) return false;
        if (mc.player.getMainHandStack().getItem() == Items.RESPAWN_ANCHOR || mc.player.getOffHandStack().getItem() == Items.RESPAWN_ANCHOR) return true;
        if (!(mc.crosshairTarget instanceof BlockHitResult hit)) return false;
        if (mc.world.getBlockState(hit.getBlockPos()).getBlock() != Blocks.RESPAWN_ANCHOR) return false;
        return !usable(mc.player.getMainHandStack()) && !usable(mc.player.getOffHandStack());
    }
    private static boolean usable(ItemStack stack) {
        Item item = stack.getItem();
        return stack.get(DataComponentTypes.FOOD) != null || item instanceof BowItem || item instanceof CrossbowItem
            || item instanceof EnderPearlItem || item instanceof SnowballItem || item instanceof EggItem || item instanceof TridentItem
            || item instanceof WindChargeItem || item instanceof PotionItem || item instanceof ExperienceBottleItem
            || item instanceof ShieldItem || item instanceof BucketItem || item instanceof FishingRodItem;
    }

    private static final Vec3d[] SIDES = {
        new Vec3d(0.5, 1.0, 0.5), new Vec3d(0.5, 0.5, 0.0), new Vec3d(0.0, 0.5, 0.5), new Vec3d(1.0, 0.5, 0.5), new Vec3d(0.5, 0.5, 1.0),
        new Vec3d(1.0, 0.0, 1.0), new Vec3d(0.0, 0.0, 1.0), new Vec3d(1.0, 0.0, 0.0), new Vec3d(0.0, 0.0, 0.0),
        new Vec3d(1.0, 1.0, 1.0), new Vec3d(0.0, 1.0, 1.0), new Vec3d(1.0, 1.0, 0.0), new Vec3d(0.0, 1.0, 0.0)};
    private static final Vec3d[] TOP = {
        new Vec3d(0.5, 1.0, 0.5), new Vec3d(0.1, 1.0, 0.1), new Vec3d(0.9, 1.0, 0.1), new Vec3d(0.1, 1.0, 0.9), new Vec3d(0.9, 1.0, 0.9)};

    /** RaycastUtil.a: closest visible, unobstructed point of a block (face centres first, then corners). */
    public static Vec3d visiblePoint(BlockPos pos) {
        Vec3d best = null;
        for (int i = 0; i < SIDES.length && i <= 4; i++) {
            Vec3d point = Vec3d.of(pos).add(SIDES[i]);
            if (Math.sqrt(mc.player.getEyePos().squaredDistanceTo(point)) > 4.25 || !clear(point)) continue;
            if (best == null || mc.player.getEyePos().distanceTo(point) < mc.player.getEyePos().distanceTo(best)) {
                if (i == 0) return point;
                best = point;
            }
        }
        if (best != null) return best;
        for (Vec3d offset : SIDES) {
            Vec3d point = Vec3d.of(pos).add(offset);
            if (Math.sqrt(mc.player.getEyePos().squaredDistanceTo(point)) > 4.25 || !clear(point)) continue;
            if (best == null || mc.player.getEyePos().distanceTo(point) < mc.player.getEyePos().distanceTo(best)) best = point;
        }
        return best;
    }
    /** RaycastUtil.b: visible point on the top face (only when your eyes are above it). */
    public static Vec3d topPoint(BlockPos pos) {
        if (mc.player.getEyePos().getY() < pos.getY() + 1.0) return null;
        Vec3d best = null;
        for (int i = 0; i < TOP.length; i++) {
            Vec3d point = Vec3d.of(pos).add(TOP[i]);
            if (mc.player.getEyePos().distanceTo(point) > 4.25 || !clear(point)) continue;
            if (i == 0) return point;
            if (best == null || mc.player.getEyePos().distanceTo(point) < mc.player.getEyePos().distanceTo(best)) best = point;
        }
        return best;
    }
    private static boolean clear(Vec3d point) {
        HitResult hit = mc.world.raycast(new RaycastContext(mc.player.getEyePos(), point, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit == null || hit.getPos().distanceTo(point) >= 0.1F) return false;
        Vec3d camera = mc.player.getCameraPosVec(1.0F);
        var entity = ProjectileUtil.raycast(mc.player, camera, point,
            mc.player.getBoundingBox().stretch(point.subtract(mc.player.getEntityPos())).expand(1.0, 1.0, 1.0),
            e -> !e.isSpectator() && e.canHit(), point.distanceTo(camera));
        return entity == null;
    }
}
