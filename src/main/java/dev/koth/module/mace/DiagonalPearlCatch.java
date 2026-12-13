package dev.koth.module.mace;

import dev.koth.combat.Aim;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Timer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp DiagonalPearlCatch: throws a pearl where you look, simulates where you and the pearl will be, and
 * throws a wind charge at the tick and angle that makes you meet the pearl. Macro mode just throws both with a delay.
 */
public final class DiagonalPearlCatch extends PortModule implements Rotation.Source {
    private static final double MAX_MISS = 0.4;
    private static final int MAX_WAIT = 15, PEARL_TICKS = 30;
    private enum State { IDLE, THROW_PEARL, WAIT_FOR_LAUNCH, THROW_WIND_CHARGE }
    private record Body(Vec3d pos, Vec3d velocity, boolean onGround) {}
    private record Plan(int tick, float yaw, float pitch, double miss, int pearlIndex) {}

    private State state = State.IDLE;
    private int wait;
    private List<Vec3d> pearlPath;
    private Plan plan;
    private final Timer timer = new Timer();
    private boolean pearlThrown;
    private Rotation locked;
    private boolean lockConfirmed, applied, used, finishAfterUse;
    private Object world;

    public DiagonalPearlCatch() { super("Diagonal Pearl Catch"); }

    @Override public void onEnable() { reset(); Rotations.add(this); }
    @Override public void onDisable() { reset(); world = null; Rotations.remove(this); }
    @Override public void onJoin() { reset(); }

    private void reset() {
        state = State.IDLE;
        wait = 0;
        pearlPath = null;
        plan = null;
        pearlThrown = false;
        timer.reset();
        releaseLock();
        world = mc.world;
    }

    @Override public void onTick() {
        if (world != mc.world) reset();
        if (!Rotations.canRotate()) { reset(); return; }
        if (!mc.isWindowFocused() || mc.currentScreen != null) { if (!used) releaseLock(); return; }
        int charge = slot(stack -> !stack.isEmpty() && Inv.windCharge(stack));
        if (charge == -1) { toggle(); return; }
        boolean needPearl = is("Mode", "Macro") ? !pearlThrown : state == State.IDLE || state == State.THROW_PEARL;
        int pearl = -1;
        if (needPearl) {
            pearl = slot(stack -> !stack.isEmpty() && stack.getItem() == Items.ENDER_PEARL);
            if (pearl == -1) { toggle(); return; }
        }
        if (is("Mode", "Macro")) macro(pearl, charge); else trajectory(pearl, charge);
    }

    private void macro(int pearl, int charge) {
        if (!pearlThrown) {
            if (use(pearl, look())) { pearlThrown = true; timer.reset(); }
        } else if (timer.passed(num("Wind Charge Delay"))) {
            if (use(charge, look())) finishAfterUse = true;
        }
    }

    private void trajectory(int pearl, int charge) {
        switch (state) {
            case IDLE -> {
                if (!plan(look())) { toggle(); return; }
                state = State.THROW_PEARL;
            }
            case THROW_PEARL -> {
                if (lockConfirmed && !used && !Rotations.actedThisTick() && !plan(locked)) { toggle(); return; }
                if (use(pearl, look())) {
                    wait = plan.tick();
                    state = wait > 0 ? State.WAIT_FOR_LAUNCH : State.THROW_WIND_CHARGE;
                }
            }
            case WAIT_FOR_LAUNCH -> {
                if (--wait <= 0) { state = State.THROW_WIND_CHARGE; throwCharge(charge); }
            }
            case THROW_WIND_CHARGE -> throwCharge(charge);
        }
    }

    private void throwCharge(int charge) {
        boolean thrown = use(charge, chargeRotation());
        if (!thrown && !used) toggle(); else finishAfterUse = true;
    }

    @Override public Rotation rotation() {
        if (world != mc.world) reset();
        if (!Rotations.canRotate()) { reset(); return null; }
        if (locked != null) return locked;
        if (!is("Mode", "Macro")) {
            if (state == State.THROW_PEARL) return lock(look());
            if (state == State.WAIT_FOR_LAUNCH) {
                Rotation aimed = aimed();
                return aimed == null && wait > 2 ? null : lock(aimed != null ? aimed : look());
            }
            return state == State.THROW_WIND_CHARGE ? lock(chargeRotation()) : null;
        }
        boolean soon = !pearlThrown || timer.elapsed() + 55.0F >= num("Wind Charge Delay");
        return soon ? lock(look()) : null;
    }

    /** The planned wind-charge rotation, when Silent Aim may use it. */
    private Rotation aimed() {
        if (!is("Mode", "Trajectory") || !bool("Silent Aim") || mc.player == null || plan == null) return null;
        if (state != State.WAIT_FOR_LAUNCH && state != State.THROW_WIND_CHARGE) return null;
        float delta = Math.abs(Aim.wrap(plan.yaw() - mc.player.getYaw()));
        return delta > num("Max Yaw Delta") ? null : new Rotation(plan.yaw(), plan.pitch());
    }
    private Rotation chargeRotation() { var aimed = aimed(); return aimed != null ? aimed : look(); }
    private Rotation look() { return new Rotation(mc.player.getYaw(), mc.player.getPitch()); }

    // ---- simulation ----------------------------------------------------------------------------
    private boolean plan(Rotation rotation) {
        List<Body> body = simulateBody(mc.player.getEyePos(), mc.player.getVelocity(), mc.player.isOnGround(), 17);
        pearlPath = simulatePearl(body.getFirst(), rotation.yaw, rotation.pitch);
        plan = best(body, pearlPath);
        return plan != null;
    }

    private static List<Body> simulateBody(Vec3d pos, Vec3d velocity, boolean onGround, int ticks) {
        var path = new ArrayList<Body>(ticks + 1);
        path.add(new Body(pos, velocity, onGround));
        for (int i = 0; i < ticks; i++) {
            pos = pos.add(velocity);
            velocity = new Vec3d(velocity.x * 0.91, (velocity.y - 0.08) * 0.98, velocity.z * 0.91);
            path.add(new Body(pos, velocity, false));
        }
        return path;
    }
    private static Vec3d launch(Vec3d direction, double speed, Vec3d inherited, boolean onGround) {
        return direction.multiply(speed).add(inherited.x, onGround ? 0.0 : inherited.y, inherited.z);
    }
    private static List<Vec3d> simulatePearl(Body from, float yaw, float pitch) {
        var path = new ArrayList<Vec3d>(PEARL_TICKS + 1);
        Vec3d velocity = launch(direction(yaw, pitch), 1.5, from.velocity(), from.onGround());
        Vec3d pos = from.pos();
        path.add(pos);
        for (int i = 0; i < PEARL_TICKS; i++) {
            pos = pos.add(velocity);
            velocity = velocity.multiply(0.99).subtract(0.0, 0.03, 0.0);
            path.add(pos);
            if (pos.y < from.pos().y - 256.0) break;
        }
        return path;
    }
    private static List<Vec3d> simulateCharge(Body from, float yaw, float pitch, int ticks) {
        var path = new ArrayList<Vec3d>(ticks + 1);
        Vec3d velocity = launch(direction(yaw, pitch), 1.5, from.velocity(), from.onGround());
        Vec3d pos = from.pos();
        path.add(pos);
        for (int i = 0; i < ticks; i++) {
            pos = pos.add(velocity);
            velocity = velocity.multiply(0.99);
            path.add(pos);
        }
        return path;
    }

    private Plan best(List<Body> body, List<Vec3d> pearl) {
        Plan best = null;
        double bestMiss = Double.MAX_VALUE;
        int pearlSize = pearl.size(), bodySize = body.size();
        for (int tick = 2; tick <= MAX_WAIT && tick < pearlSize - 1 && tick < bodySize; tick++) {
            Body at = body.get(tick);
            for (int index = tick + 1; index < pearlSize; index++) {
                int ticks = index - tick;
                Vec3d offset = pearl.get(index).subtract(at.pos());
                if (offset.lengthSquared() < 1.0E-6) continue;
                Vec3d drift = at.onGround() ? new Vec3d(at.velocity().x, 0.0, at.velocity().z) : at.velocity();
                Vec3d needed = offset.subtract(drift.multiply(ticks));
                float yaw = (float)Math.toDegrees(Math.atan2(-needed.x, needed.z));
                double horizontal = Math.sqrt(needed.x * needed.x + needed.z * needed.z);
                float pitch = (float)Math.toDegrees(-Math.atan2(needed.y, horizontal));
                for (float p = pitch - 5.0F; p <= pitch + 5.0F; p += 0.5F) {
                    for (float y = yaw - 5.0F; y <= yaw + 5.0F; y += 0.5F) {
                        Plan candidate = test(at, pearl, tick, ticks + 4, y, p);
                        if (candidate != null && candidate.miss() < bestMiss) { bestMiss = candidate.miss(); best = candidate; }
                    }
                }
            }
        }
        if (best == null) return null;
        Body at = body.get(best.tick());
        for (float p = best.pitch() - 0.5F; p <= best.pitch() + 0.5F; p += 0.05F) {
            for (float y = best.yaw() - 1.0F; y <= best.yaw() + 1.0F; y += 0.1F) {
                Plan candidate = refine(at, pearl, best.tick(), y, p);
                if (candidate != null && candidate.miss() < best.miss()) best = candidate;
            }
        }
        return best.miss() > MAX_MISS ? null : best;
    }
    private static Plan test(Body at, List<Vec3d> pearl, int tick, int ticks, float yaw, float pitch) {
        return closest(simulateCharge(at, yaw, pitch, ticks), pearl, tick, yaw, pitch);
    }
    private static Plan refine(Body at, List<Vec3d> pearl, int tick, float yaw, float pitch) {
        int remaining = pearl.size() - tick;
        if (remaining <= 1) return null;
        return closest(simulateCharge(at, yaw, pitch, remaining), pearl, tick, yaw, pitch);
    }
    private static Plan closest(List<Vec3d> charge, List<Vec3d> pearl, int tick, float yaw, float pitch) {
        double best = Double.MAX_VALUE;
        int index = tick;
        for (int i = 1; i < charge.size(); i++) {
            int pearlIndex = tick + i;
            if (pearlIndex >= pearl.size()) break;
            double distance = charge.get(i).squaredDistanceTo(pearl.get(pearlIndex));
            if (distance < best) { best = distance; index = pearlIndex; }
        }
        return best == Double.MAX_VALUE ? null : new Plan(tick, yaw, pitch, Math.sqrt(best), index);
    }
    private static Vec3d direction(float yaw, float pitch) {
        float yawRad = (float)Math.toRadians(yaw), pitchRad = (float)Math.toRadians(pitch);
        double x = -MathHelper.sin(yawRad) * MathHelper.cos(pitchRad), y = -MathHelper.sin(pitchRad), z = MathHelper.cos(yawRad) * MathHelper.cos(pitchRad);
        double length = Math.sqrt(x * x + y * y + z * z);
        return length < 1.0E-9 ? new Vec3d(0.0, 0.0, 1.0) : new Vec3d(x / length, y / length, z / length);
    }

    // ---- locked rotation use ------------------------------------------------------------------
    private Rotation lock(Rotation rotation) {
        if (locked == null) {
            float yaw = rotation.yaw;
            if (mc.player != null) yaw = mc.player.getYaw() + Aim.wrap(yaw - mc.player.getYaw());
            locked = new Rotation(yaw, rotation.pitch);
            lockConfirmed = false; applied = false; used = false;
        }
        Rotations.claim(this, locked);
        return locked;
    }
    private boolean use(int slot, Rotation rotation) {
        if (Rotations.actedThisTick()) return false;
        Rotation target = lock(rotation);
        if (!lockConfirmed || used) return false;
        Inv.select(slot);
        float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
        try {
            mc.player.setYaw(target.yaw);
            mc.player.setPitch(target.pitch);
            boolean accepted = Inv.use(Hand.MAIN_HAND);
            used = true;
            return accepted;
        } finally {
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
        }
    }
    @Override public void onMotion(Motion motion) {
        if (locked == null) return;
        if (motion.pre) {
            if (!Rotations.claim(this, locked)) applied = false;
            else { motion.set(locked.yaw, locked.pitch); applied = true; }
        } else if (applied) {
            applied = false;
            if (!Rotations.holds(this)) return;
            if (used) {
                boolean finish = finishAfterUse;
                releaseLock();
                if (finish && isEnabled()) toggle();
            } else lockConfirmed = true;
        }
    }
    private void releaseLock() {
        Rotations.release(this);
        locked = null;
        lockConfirmed = applied = used = finishAfterUse = false;
    }
    private int slot(Predicate<ItemStack> test) {
        for (int slot = 0; slot < 9; slot++) if (test.test(mc.player.getInventory().getStack(slot))) return slot;
        return -1;
    }
}
