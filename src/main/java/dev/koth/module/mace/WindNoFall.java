package dev.koth.module.mace;

import dev.koth.combat.Rotation;
import net.minecraft.block.Blocks;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Wind No Fall: while you fall from at least Min Fall blocks, throws a wind charge at the ground right before you land.
 * A wind charge you throw yourself makes the server measure your fall from where its blast hit you, so you land
 * without damage.
 *
 * Every tick it simulates your fall and the charge's flight and throws on the tick where the blast reaches you
 * closest to Blast Height above the ground. Auto Aim also aims the charge at the spot under where you will be.
 */
public final class WindNoFall extends WindThrowModule {
    /** Feet-to-blast distance that still counts (the server allows 2.4 for a wind charge). */
    private static final double BLAST_REACH = 2.2;
    private static final double MIN_HEIGHT = 0.15;
    private static final int LOOK_AHEAD = 60;
    private boolean pending, pendingSilent;
    private Rotation pendingRotation;

    public WindNoFall() { super("Wind No Fall"); }

    @Override public void onEnable() { pending = false; }
    @Override public void onDisable() { pending = false; super.onDisable(); }
    @Override public void onJoin() { pending = false; super.onJoin(); }

    @Override public void onTickHead() {
        if (pending) {
            // Pre Rotate: the rotation went out with last tick's movement packet; throw with it now.
            pending = false;
            if (pendingRotation != null && falling()) throwItem(Items.WIND_CHARGE, pendingRotation, pendingSilent, bool("Switch Back"));
            return;
        }
        if (!falling() || !canThrow(Items.WIND_CHARGE) || coolingDown(Items.WIND_CHARGE) || mc.player.isUsingItem()) return;
        if (EngineModule.engineSwapping()) return;

        Double ground = groundBelow();
        if (ground == null) return;
        double height = mc.player.getY() - ground;
        if (mc.player.fallDistance + height < num("Min Fall")) return;

        // Your fall, tick by tick, as the client will move you (no input).
        Vec3d[] path = new Vec3d[LOOK_AHEAD + 1];
        Vec3d position = mc.player.getEntityPos(), velocity = mc.player.getVelocity();
        double gravity = mc.player.getFinalGravity();
        int landing = -1;
        for (int tick = 0; tick <= LOOK_AHEAD; tick++) {
            path[tick] = position;
            if (landing == -1 && position.y <= ground) landing = tick;
            position = position.add(velocity);
            velocity = new Vec3d(velocity.x * 0.91, (velocity.y - gravity) * 0.98, velocity.z * 0.91);
        }
        if (landing == -1) return;

        int lead = bool("Pre Rotate") ? 1 : 0;
        double target = num("Blast Height");
        int best = -1;
        double bestScore = Double.MAX_VALUE;
        Rotation bestRotation = null;
        for (int tick = lead; tick < landing && tick <= lead + 12; tick++) {
            Plan plan = plan(path, tick, landing, ground);
            if (plan == null) continue;
            double score = Math.abs(plan.height - target) + plan.distance * 0.25;
            if (score < bestScore) { bestScore = score; best = tick; bestRotation = plan.rotation; }
        }
        if (best != lead || bestRotation == null) return;
        boolean silent = bool("Silent Aim");
        if (lead == 1) {
            // Turn first (server-side, or your camera without Silent Aim) and throw next tick.
            pendingSilent = silent;
            pendingRotation = bestRotation;
            if (silent) pending = preRotate(bestRotation);
            else { mc.player.setYaw(bestRotation.yaw); mc.player.setPitch(bestRotation.pitch); pending = true; }
        } else throwItem(Items.WIND_CHARGE, bestRotation, silent, bool("Switch Back"));
    }

    private record Plan(Rotation rotation, double height, double distance) {}

    /** A throw at the start of tick `tick`: where it blasts and how high you are then. Null if it can't save you. */
    private Plan plan(Vec3d[] path, int tick, int landing, double ground) {
        Vec3d from = path[tick];
        Vec3d inherited = tick == 0 ? knownMovement() : path[tick].subtract(path[tick - 1]);
        if (tick == 0 && inherited.lengthSquared() < 1.0E-6) inherited = mc.player.getVelocity();
        Vec3d spawn = from.add(0.0, mc.player.getStandingEyeHeight() - 0.1, 0.0);
        Vec3d direction = new Vec3d(0.0, -1.0, 0.0);
        if (!bool("Auto Aim")) direction = direction(mc.player.getYaw(), 90.0F);
        Vec3d velocity = null;
        double steps = 0;
        int blast = 0;
        for (int pass = 0; pass < (bool("Auto Aim") ? 4 : 1); pass++) {
            velocity = direction.multiply(1.5).add(inherited);
            if (velocity.y > -0.05) return null;
            steps = (spawn.y - ground) / -velocity.y;
            blast = tick + Math.max(1, (int)Math.ceil(steps - 1.0E-6));
            if (blast >= path.length || !bool("Auto Aim")) break;
            // Aim so the charge lands under where you will be when it blasts.
            Vec3d under = path[blast];
            double needX = ((under.x - spawn.x) / steps - inherited.x) / 1.5;
            double needZ = ((under.z - spawn.z) / steps - inherited.z) / 1.5;
            double flat = Math.sqrt(needX * needX + needZ * needZ);
            if (flat > 0.85) { needX *= 0.85 / flat; needZ *= 0.85 / flat; flat = 0.85; }
            direction = new Vec3d(needX, -Math.sqrt(1.0 - flat * flat), needZ);
        }
        if (blast >= landing || blast >= path.length) return null;
        Vec3d impact = spawn.add(velocity.multiply(steps));
        Vec3d you = path[blast];
        double height = you.y - ground;
        if (height < MIN_HEIGHT) return null;
        double distance = you.distanceTo(impact);
        if (distance > BLAST_REACH) return null;
        // The way down must be clear.
        var hit = mc.world.raycast(new RaycastContext(spawn, impact.add(velocity.normalize().multiply(0.3)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        if (hit.getType() != HitResult.Type.MISS && hit.getPos().y > ground + 0.3) return null;
        var rotation = bool("Auto Aim") ? nearPlayer(rotationOf(direction)) : new Rotation(mc.player.getYaw(), 90.0F);
        return new Plan(rotation, height, distance);
    }

    /** You are falling in a way that hurts: not flying, gliding, swimming, climbing or slowed. */
    private boolean falling() {
        var player = mc.player;
        if (player.isOnGround() || player.getVelocity().y >= -0.1 || player.hasVehicle() || player.isSpectator()) return false;
        if (player.getAbilities().flying || player.getAbilities().invulnerable || player.isGliding()) return false;
        if (player.isTouchingWater() || player.isInLava() || player.isClimbing()) return false;
        if (player.hasStatusEffect(StatusEffects.SLOW_FALLING) || player.hasStatusEffect(StatusEffects.LEVITATION)) return false;
        return mc.currentScreen == null;
    }

    /** Highest ground under your hitbox, or null if there is none or the landing doesn't hurt (water, slime...). */
    private Double groundBelow() {
        var box = mc.player.getBoundingBox();
        double inset = 0.01, bottom = box.minY;
        double[][] corners = {
            {(box.minX + box.maxX) / 2, (box.minZ + box.maxZ) / 2},
            {box.minX + inset, box.minZ + inset}, {box.maxX - inset, box.minZ + inset},
            {box.minX + inset, box.maxZ - inset}, {box.maxX - inset, box.maxZ - inset}};
        Double ground = null;
        BlockPos landing = null;
        for (double[] corner : corners) {
            Vec3d start = new Vec3d(corner[0], bottom, corner[1]);
            Vec3d end = new Vec3d(corner[0], Math.max(mc.world.getBottomY() - 1, bottom - 384), corner[1]);
            var hit = mc.world.raycast(new RaycastContext(start, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.WATER, mc.player));
            if (hit.getType() == HitResult.Type.MISS) continue;
            if (ground == null || hit.getPos().y > ground) { ground = hit.getPos().y; landing = hit.getBlockPos(); }
        }
        if (ground == null) return null;
        if (!mc.world.getFluidState(landing).isEmpty()) return null;
        var block = mc.world.getBlockState(landing).getBlock();
        if (block == Blocks.SLIME_BLOCK || block == Blocks.COBWEB || block == Blocks.POWDER_SNOW || block == Blocks.SCAFFOLDING) return null;
        return ground;
    }
}
