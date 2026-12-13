package dev.koth.module.combat;

import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Pvp PearlFollow: when an enemy throws a pearl it predicts where it lands and throws your own pearl to land
 * on the same spot (searching the pitch with the fastest, lowest, most accurate arc).
 */
public final class PearlFollow extends PortModule implements Rotation.Source {
    private record Shot(float pitch, double error, int ticks, double apex) {}
    private record Landing(Vec3d pos, int ticks, double apex) {}
    private static final int MAX_TICKS = 400;
    /** Pearl Follow is busy (Pvp PearlFollow.a). */
    public static boolean busy;
    private final Range delay = range("Delay"), backDelay = range("Swap Back Delay");
    private final Set<Integer> seen = new HashSet<>();
    private final Timer timer = new Timer(), back = new Timer();
    private int backSlot = -1;
    private Vec3d landing;

    public PearlFollow() { super("Pearl Follow"); }

    @Override public void onEnable() { Rotations.add(this); seen.clear(); landing = null; backSlot = -1; busy = false; }
    @Override public void onDisable() {
        Rotations.remove(this);
        if (backSlot != -1 && mc.player != null) Inv.select(backSlot);
        seen.clear(); landing = null; backSlot = -1; busy = false;
    }

    @Override public void onTick() {
        if (backSlot != -1 && back.passed(backDelay)) { Inv.select(backSlot); backSlot = -1; }
        busy = backSlot != -1 || landing != null;
        Set<Integer> present = new HashSet<>();
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EnderPearlEntity pearl)) continue;
            present.add(pearl.getId());
            if (!seen.add(pearl.getId())) continue;
            if (!(pearl.getOwner() instanceof PlayerEntity owner) || owner.equals(mc.player) || Targets.friend(owner)) continue;
            if (bool("Target Only")) {
                PlayerEntity target = Targets.closestPlayer();
                if (target == null || !owner.getUuid().equals(target.getUuid())) continue;
            } else if (mc.player.distanceTo(owner) > num("Thrower Range")) continue;
            Landing land = simulate(pearl.getEntityPos(), pearl.getVelocity());
            if (land == null) continue;
            double distance = mc.player.getEyePos().distanceTo(land.pos());
            if (distance < num("Min Landing Distance") || distance > num("Landing Range")) continue;
            landing = land.pos();
            timer.reset();
            delay.reroll();
            break;
        }
        seen.retainAll(present);
    }

    @Override public Rotation rotation() {
        if (landing == null || mc.currentScreen != null || !mc.isWindowFocused()) return null;
        if (bool("Only On Ground") && !mc.player.isOnGround()) return null;
        if (!timer.passed(delay)) return null;
        Integer pearl = Inv.find(Items.ENDER_PEARL);
        if (pearl == null) { landing = null; return null; }
        Rotation aim = solve(mc.player.getEyePos(), landing);
        if (aim == null) { landing = null; return null; }
        int current = Inv.selected();
        boolean swapped = current != pearl;
        if (swapped) Inv.select(pearl);
        float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
        mc.player.setYaw(aim.yaw);
        mc.player.setPitch(aim.pitch);
        Inv.use(Hand.MAIN_HAND);
        mc.player.setYaw(yaw);
        mc.player.setPitch(pitch);
        if (swapped && backSlot == -1) backSlot = current;
        if (backSlot != -1) { back.reset(); backDelay.reroll(); }
        landing = null;
        return aim;
    }

    private Rotation solve(Vec3d from, Vec3d to) {
        float yaw = (float)Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
        List<Shot> all = new ArrayList<>(), valid = new ArrayList<>();
        for (float pitch = -85.0F; pitch <= 85.0F; pitch += 2.0F) {
            Shot shot = shot(from, to, yaw, pitch);
            all.add(shot);
            if (shot != null) valid.add(shot);
        }
        if (valid.isEmpty()) return null;
        double maxError = num("Max Error");
        Shot best = best(valid, maxError);
        for (Shot minimum : localMinima(all)) refine(from, to, yaw, minimum, valid);
        if (best != null && localMinima(all).stream().noneMatch(m -> Math.abs(m.pitch() - best.pitch()) < 0.1F)) refine(from, to, yaw, best, valid);
        Shot chosen = closest(valid, maxError);
        return chosen == null ? null : new Rotation(yaw, chosen.pitch());
    }
    private List<Shot> localMinima(List<Shot> shots) {
        List<Shot> minima = new ArrayList<>();
        for (int i = 0; i < shots.size(); i++) {
            Shot shot = shots.get(i);
            if (shot == null) continue;
            double before = i > 0 && shots.get(i - 1) != null ? shots.get(i - 1).error() : Double.POSITIVE_INFINITY;
            double after = i + 1 < shots.size() && shots.get(i + 1) != null ? shots.get(i + 1).error() : Double.POSITIVE_INFINITY;
            if (shot.error() <= before && shot.error() <= after) minima.add(shot);
        }
        List<Shot> picked = new ArrayList<>();
        while (picked.size() < 3) {
            Shot next = null;
            for (Shot shot : minima) {
                boolean near = picked.stream().anyMatch(p -> Math.abs(p.pitch() - shot.pitch()) < 6.0F);
                if (!near && (next == null || shot.error() < next.error())) next = shot;
            }
            if (next == null) break;
            picked.add(next);
        }
        return picked;
    }
    private void refine(Vec3d from, Vec3d to, float yaw, Shot around, List<Shot> into) {
        for (int i = -11; i <= 11; i++) {
            float pitch = around.pitch() + i * 0.2F;
            if (pitch < -85.0F || pitch > 85.0F) continue;
            Shot shot = shot(from, to, yaw, pitch);
            if (shot != null) into.add(shot);
        }
    }
    private Shot closest(List<Shot> shots, double maxError) {
        double min = Double.POSITIVE_INFINITY;
        for (Shot shot : shots) if (shot.error() <= maxError) min = Math.min(min, shot.error());
        if (!Double.isFinite(min)) return null;
        double limit = Math.min(maxError, min + 0.25);
        Shot best = null;
        for (Shot shot : shots) if (shot.error() <= limit) best = better(best, shot);
        return best;
    }
    private Shot best(List<Shot> shots, double maxError) {
        Shot best = null;
        for (Shot shot : shots) if (shot.error() <= maxError) best = better(best, shot);
        return best;
    }
    /** Fewer ticks, then lower apex, then smaller error, then higher pitch. */
    private static Shot better(Shot current, Shot candidate) {
        if (current == null) return candidate;
        int ticks = Integer.compare(candidate.ticks(), current.ticks());
        if (ticks != 0) return ticks < 0 ? candidate : current;
        int apex = Double.compare(candidate.apex(), current.apex());
        if (apex != 0) return apex < 0 ? candidate : current;
        int error = Double.compare(candidate.error(), current.error());
        if (error != 0) return error < 0 ? candidate : current;
        return candidate.pitch() > current.pitch() ? candidate : current;
    }
    private Shot shot(Vec3d from, Vec3d to, float yaw, float pitch) {
        float yawRad = yaw * (float)(Math.PI / 180.0), pitchRad = pitch * (float)(Math.PI / 180.0);
        Vec3d velocity = new Vec3d(-MathHelper.sin(yawRad) * MathHelper.cos(pitchRad), -MathHelper.sin(pitchRad),
            MathHelper.cos(yawRad) * MathHelper.cos(pitchRad)).normalize().multiply(1.5);
        Landing land = simulate(from, velocity);
        return land == null ? null : new Shot(pitch, land.pos().distanceTo(to), land.ticks(), land.apex());
    }
    /** Pvp PearlFollow: ticks a PearlFollowHelper (here PearlSim) up to 400 times; apex includes the landing tick. */
    private Landing simulate(Vec3d pos, Vec3d velocity) {
        PearlSim sim = new PearlSim(mc.world, mc.player, Items.ENDER_PEARL.getDefaultStack());
        sim.setPosition(pos.x, pos.y, pos.z);
        sim.setVelocity(velocity);
        int ticks = 0;
        double apex;
        for (apex = pos.y; !sim.landed && ticks < MAX_TICKS; apex = Math.max(apex, sim.getY())) { sim.tick(); ticks++; }
        return sim.landed ? new Landing(new Vec3d(sim.getX(), sim.getY(), sim.getZ()), ticks, apex) : null;
    }
}
