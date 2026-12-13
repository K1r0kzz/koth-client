package dev.koth.combat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Pvp PositionUtil / WorldUtil2 helpers about positions and the world. */
public final class World {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private World() {}

    /** PositionUtil.a_double: distance to the block below (256 when nothing is below). */
    public static double heightAboveGround(PlayerEntity player) {
        Vec3d from = player.getEntityPos(), to = from.add(0.0, -256.0, 0.0);
        var hit = mc.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? player.getY() - hit.getPos().y : 256.0;
    }
    public static net.minecraft.block.BlockState state(net.minecraft.util.math.BlockPos pos) { return mc.world.getBlockState(pos); }
    /** WorldUtil2.b / k: the block at pos is this block. */
    public static boolean is(net.minecraft.util.math.BlockPos pos, net.minecraft.block.Block block) { return state(pos).isOf(block); }
    /** WorldUtil2.a_int: respawn anchor charges. */
    public static int charges(net.minecraft.util.math.BlockPos pos) { return state(pos).get(net.minecraft.state.property.Properties.CHARGES); }
    /** WorldUtil2.e: a block you can place against (solid, fire, short grass or one snow layer). */
    public static boolean solid(net.minecraft.util.math.BlockPos pos) {
        var state = state(pos);
        return !state.isReplaceable() || state.isOf(net.minecraft.block.Blocks.FIRE) || state.isOf(net.minecraft.block.Blocks.SHORT_GRASS)
            || state.isOf(net.minecraft.block.Blocks.SNOW) && state.get(net.minecraft.state.property.Properties.LAYERS) == 1;
    }
    /** WorldUtil2.a_class_2338: the block next to the hit face. */
    public static net.minecraft.util.math.BlockPos offset(net.minecraft.util.hit.BlockHitResult hit) { return hit.getBlockPos().offset(hit.getSide()); }
    /** WorldUtil2.f: obsidian/bedrock with free air above (crystal spot). */
    public static boolean crystalBase(net.minecraft.util.math.BlockPos pos) {
        return (is(pos, net.minecraft.block.Blocks.OBSIDIAN) || is(pos, net.minecraft.block.Blocks.BEDROCK)) && is(pos.up(), net.minecraft.block.Blocks.AIR) && occupied(pos.up()) == false;
    }
    /** WorldUtil2.g: a non-item entity is inside the block. */
    public static boolean occupied(net.minecraft.util.math.BlockPos pos) {
        var box = new net.minecraft.util.math.Box(pos);
        return !mc.world.getOtherEntities(null, box, entity -> !(entity instanceof net.minecraft.entity.ItemEntity)).isEmpty();
    }
    /** WorldUtil2.a: a cobweb lies between your eyes and the entity's eyes. */
    public static boolean webBetween(net.minecraft.entity.Entity entity) {
        Vec3d from = mc.player.getEyePos(), to = entity.getEyePos(), step = to.subtract(from).normalize();
        var box = entity.getBoundingBox();
        double length = from.distanceTo(to);
        for (double d = 0.0; d < length; d += 0.1) {
            Vec3d point = from.add(step.multiply(d));
            if (box != null && box.contains(point)) return false;
            if (mc.world.getBlockState(net.minecraft.util.math.BlockPos.ofFloored(point)).getBlock() == net.minecraft.block.Blocks.COBWEB) return true;
        }
        return false;
    }
    /** WorldUtil2.a_List: block positions around the player within a cube radius matching a test. */
    public static java.util.List<net.minecraft.util.math.BlockPos> around(int radius, java.util.function.Predicate<net.minecraft.util.math.BlockPos> test) {
        var list = new java.util.ArrayList<net.minecraft.util.math.BlockPos>();
        var center = mc.player.getBlockPos();
        var mutable = new net.minecraft.util.math.BlockPos.Mutable();
        for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) for (int z = -radius; z <= radius; z++) {
            mutable.set(center.getX() + x, center.getY() + y, center.getZ() + z);
            if (test.test(mutable)) list.add(mutable.toImmutable());
        }
        return list;
    }
    /** PositionUtil.c: last tick position. */
    public static Vec3d lastPos(net.minecraft.entity.Entity entity) { return new Vec3d(entity.lastX, entity.lastY, entity.lastZ); }
}
