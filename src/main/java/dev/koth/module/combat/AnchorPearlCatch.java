package dev.koth.module.combat;

import dev.koth.combat.Aim;
import dev.koth.combat.Anchors;
import dev.koth.combat.Damage;
import dev.koth.combat.Flags;
import dev.koth.combat.Inv;
import dev.koth.combat.PortModule;
import dev.koth.combat.Render3D;
import dev.koth.combat.Rotation;
import dev.koth.combat.Rotations;
import dev.koth.combat.Targets;
import dev.koth.combat.Timer;
import dev.koth.combat.World;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Pvp AnchorPearlCatch: when an enemy throws a pearl it predicts where they land, prepares a respawn anchor next
 * to that spot (optionally with a Safe Block in front of you), charges it and detonates it as they arrive.
 */
public final class AnchorPearlCatch extends PortModule implements Rotation.Source {
    private enum State { IDLE, WAIT, PLACE_ANCHOR, SAFE_COVER, CHARGE_ANCHOR, DETONATE }
    private record Landing(Vec3d pos, int ticks) {}
    private record Spot(BlockPos anchor, BlockPos support, Vec3d hit, BlockPos safe, BlockPos safeSupport, Vec3d safeHit, boolean existing) {}
    private static final int[][] SAFE_OFFSETS = {{-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, -1}, {-1, 0, 1}, {1, 0, -1}, {1, 0, 1}};
    private final Range placeDelay = range("Place Delay"), chargeDelay = range("Charge Delay"), detonateDelay = range("Detonate Delay");
    private final Timer safeTimer = new Timer(), chargeTimer = new Timer(), detonateTimer = new Timer(), progress = new Timer(), notice = new Timer();
    private final Set<UUID> handled = new HashSet<>();
    private State state = State.IDLE;
    private UUID pearlId, throwerId;
    private Vec3d landing;
    private int landingTicks = -1, originalSlot = -1, misses, ticks, waitTicks, landWaits, awayTicks;
    private BlockPos anchor, support, safe, safeSupport;
    private Vec3d anchorHit, safeHit;

    public AnchorPearlCatch() { super("Anchor Pearl Catch"); }

    @Override public void onEnable() { clear(); handled.clear(); Rotations.add(this); }
    @Override public void onDisable() {
        if (originalSlot != -1 && bool("Swap Back") && Rotations.actedThisTick()) { int slot = originalSlot; Rotations.runNextTick(() -> Inv.select(slot)); originalSlot = -1; }
        restoreSlot();
        clear();
        Rotations.remove(this);
        Anchors.pearlCatch = false;
    }
    @Override public void onJoin() { clear(); handled.clear(); Anchors.pearlCatch = false; }

    private boolean acting() { return state == State.PLACE_ANCHOR || state == State.SAFE_COVER || state == State.CHARGE_ANCHOR; }
    @Override public boolean onAttackKey() { return acting(); }
    @Override public boolean onBlockBreaking() { return acting(); }
    @Override public boolean onUseKey() { return acting(); }

    // ---- prediction ---------------------------------------------------------------------------
    private static Landing land(EnderPearlEntity pearl) {
        double x = pearl.getX(), y = pearl.getY(), z = pearl.getZ();
        Vec3d v = pearl.getVelocity();
        double vx = v.x, vy = v.y, vz = v.z;
        for (int tick = 1; tick <= 200; tick++) {
            Vec3d from = new Vec3d(x, y, z);
            x += vx; y += vy; z += vz;
            vx *= 0.99; vz *= 0.99; vy = vy * 0.99 - 0.03;
            BlockHitResult hit = mc.world.raycast(new RaycastContext(from, new Vec3d(x, y, z), RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, pearl));
            if (hit != null && hit.getType() == HitResult.Type.BLOCK) return new Landing(hit.getPos(), tick);
            if (y < -65.0) break;
        }
        return null;
    }
    private EnderPearlEntity pearl() {
        if (pearlId == null) return null;
        for (Entity entity : mc.world.getEntities()) if (entity instanceof EnderPearlEntity pearl && entity.getUuid().equals(pearlId)) return pearl;
        return null;
    }
    private PlayerEntity thrower() {
        if (throwerId == null) return null;
        for (Entity entity : mc.world.getEntities()) if (entity instanceof PlayerEntity player && entity.getUuid().equals(throwerId)) return player;
        return null;
    }
    /** Anchor damage guess at a landing point with three line-of-sight samples (feet, body, head). */
    private double guess(Vec3d at, Vec3d center) {
        double distance = Math.sqrt(at.squaredDistanceTo(center)) / 10.0;
        if (distance > 1.0) return 0.0;
        int visible = 0;
        for (double height : new double[]{0.2, 1.0, 1.7}) {
            BlockHitResult hit = mc.world.raycast(new RaycastContext(center, at.add(0.0, height, 0.0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit == null || hit.getType() == HitResult.Type.MISS) visible++;
        }
        double impact = (1.0 - distance) * (visible / 3.0);
        return (impact * impact + impact) / 2.0 * 7.0 * 10.0 + 1.0;
    }
    private Spot best(Vec3d at) {
        BlockPos feet = BlockPos.ofFloored(at), head = feet.up();
        Vec3d eyes = mc.player.getEyePos();
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        Block safeBlock = is("Safe Block", "Glowstone") ? Blocks.GLOWSTONE : Blocks.OBSIDIAN;
        boolean haveSafe = Inv.find(safeBlock.asItem()) != null;
        Spot best = null;
        double bestScore = -Double.MAX_VALUE;
        for (int x = -3; x <= 3; x++) for (int y = -1; y <= 2; y++) for (int z = -3; z <= 3; z++) {
            BlockPos pos = feet.add(x, y, z);
            if (pos.equals(feet) || pos.equals(head)) continue;
            Vec3d center = pos.toCenterPos();
            if (eyes.squaredDistanceTo(center) > 19.36) continue;
            boolean existing = World.is(pos, Blocks.RESPAWN_ANCHOR);
            BlockPos supportPos = null;
            Vec3d hit = null;
            if (!existing) {
                if (World.solid(pos) || World.occupied(pos)) continue;
                Object[] face = face(pos, eyes);
                if (face == null) continue;
                supportPos = (BlockPos)face[0];
                hit = (Vec3d)face[1];
            }
            double damage = guess(at, center);
            if (damage < num("Min Damage")) continue;
            double self = Damage.anchor(mc.player, center);
            if (bool("Anti Suicide") && self >= health * 2.0F) continue;
            BlockPos cover = null, coverSupport = null;
            Vec3d coverHit = null;
            double finalSelf = self;
            if (bool("Safe Anchor") && haveSafe && self > 6.0) {
                double lowest = self;
                for (int[] offset : SAFE_OFFSETS) {
                    BlockPos candidate = pos.add(offset[0], offset[1], offset[2]);
                    if (candidate.equals(feet) || candidate.equals(head) || World.solid(candidate) || World.occupied(candidate)) continue;
                    Object[] face = face(candidate, eyes);
                    if (face == null) continue;
                    double covered = Damage.anchor(mc.player, center, candidate, safeBlock.getDefaultState());
                    if (!(covered >= lowest) && !(self - covered < 2.0)) { lowest = covered; cover = candidate; coverSupport = (BlockPos)face[0]; coverHit = (Vec3d)face[1]; }
                }
                if (cover != null) finalSelf = lowest;
            }
            if (finalSelf > num("Max Self Damage") || bool("Anti Suicide") && finalSelf >= health - 1.0F) continue;
            double score = damage - 0.5 * at.distanceTo(center) + (existing ? 3.0 : 0.0);
            if (score > bestScore) { bestScore = score; best = new Spot(pos.toImmutable(), supportPos, hit, cover, coverSupport, coverHit, existing); }
        }
        return best;
    }
    private Object[] face(BlockPos pos, Vec3d eyes) {
        BlockPos best = null;
        Vec3d bestHit = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction direction : Direction.values()) {
            BlockPos against = pos.offset(direction);
            if (mc.world.getBlockState(against).isReplaceable()) continue;
            Direction face = direction.getOpposite();
            Vec3d point = against.toCenterPos().add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
            double distance = eyes.squaredDistanceTo(point);
            if (!(distance > 18.0625) && !(distance >= bestDistance)) { bestDistance = distance; best = against; bestHit = point; }
        }
        return best == null ? null : new Object[]{best, bestHit};
    }

    private void scan() {
        if (Inv.find(Items.RESPAWN_ANCHOR) == null || Inv.find(Items.GLOWSTONE) == null || nonGlowstone() == -1) return;
        double range = num("Scan Range");
        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof EnderPearlEntity pearl) || handled.contains(pearl.getUuid())) continue;
            Vec3d pos = new Vec3d(pearl.getX(), pearl.getY(), pearl.getZ());
            if (mc.player.getEyePos().squaredDistanceTo(pos) > range * range) continue;
            if (!(pearl.getOwner() instanceof PlayerEntity owner) || owner.equals(mc.player) || !Targets.valid(owner) || Targets.friend(owner)) continue;
            Landing land = land(pearl);
            if (land == null || land.ticks() > 100) continue;
            Spot spot = best(land.pos());
            if (spot == null) continue;
            pearlId = pearl.getUuid();
            throwerId = owner.getUuid();
            landing = land.pos();
            landingTicks = land.ticks();
            anchor = spot.anchor(); support = spot.support(); anchorHit = spot.hit();
            safe = spot.safe(); safeSupport = spot.safeSupport(); safeHit = spot.safeHit();
            ticks = waitTicks = landWaits = awayTicks = misses = 0;
            progress.reset();
            safeTimer.reset(); placeDelay.reroll();
            chargeTimer.reset(); chargeDelay.reroll();
            detonateTimer.reset(); detonateDelay.reroll();
            state = State.WAIT;
            return;
        }
    }
    /** Ticks the whole sequence needs before the pearl lands. */
    private int leadTicks() {
        int lead = 4 + Math.max(1, Math.round(placeDelay.rolled() / 50.0F));
        if (bool("Safe Anchor") && safe != null) lead += 3;
        lead += Math.max(1, Math.round(chargeDelay.rolled() / 50.0F));
        return lead + 3 + 2;
    }
    private void waitForPearl() {
        PlayerEntity thrower = thrower();
        if (thrower != null && !Targets.valid(thrower)) { stop(null, true); return; }
        if (++waitTicks > 120) { stop(null, true); return; }
        EnderPearlEntity pearl = pearl();
        if (pearl != null) {
            Landing land = land(pearl);
            if (land == null) { stop(null, true); return; }
            landingTicks = land.ticks();
            if (land.pos().distanceTo(landing) > 2.5) { stop(null, false); return; }
            if (land.ticks() <= leadTicks()) start();
        } else if (thrower != null && thrower.getEntityPos().distanceTo(landing) <= 3.0) start();
        else stop(null, true);
    }
    private void start() {
        ticks = landWaits = awayTicks = misses = 0;
        progress.reset();
        chargeTimer.reset(); chargeDelay.reroll();
        if (World.is(anchor, Blocks.RESPAWN_ANCHOR)) {
            state = bool("Safe Anchor") && safe != null ? State.SAFE_COVER : charges(anchor) > 0 ? State.DETONATE : State.CHARGE_ANCHOR;
            if (state == State.DETONATE) { detonateTimer.reset(); detonateDelay.reroll(); }
        } else state = State.PLACE_ANCHOR;
    }
    private boolean landed() {
        if (pearlId == null) return true;
        EnderPearlEntity pearl = pearl();
        if (pearl == null) return true;
        Landing land = land(pearl);
        return land == null || land.ticks() <= 1;
    }
    private boolean detonateNow() {
        if (!landed()) return false;
        PlayerEntity thrower = thrower();
        if (thrower != null) {
            if (thrower.getEntityPos().distanceTo(anchor.toCenterPos()) > 4.0) return false;
            if (bool("Damage Tick") && thrower.hurtTime > 0) return false;
        }
        return true;
    }

    // ---- tick / rotation ----------------------------------------------------------------------
    @Override public void onTick() {
        if (state == State.WAIT) {
            waitForPearl();
            Anchors.pearlCatch = state == State.WAIT && landingTicks >= 0 && landingTicks <= leadTicks() + 8;
            return;
        }
        if (mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem()) { Anchors.pearlCatch = false; return; }
        if (Flags.obbyCrystalBusy || Anchors.autoAnchor) { if (state != State.IDLE) stop(null, true); Anchors.pearlCatch = false; return; }
        if (state != State.IDLE) {
            if (++ticks > 160) { stop("timed out", true); return; }
            if (state != State.DETONATE && progress.passed(200.0F)) { stop("stalled", true); return; }
            if (state == State.DETONATE) holdForDetonation();
        } else { restoreSlot(); scan(); }
        if (state != State.IDLE && state != State.WAIT && !bool("Rotate Silently") && !Rotations.actedThisTick() && ready()) {
            Vec3d point = aimPoint();
            if (point != null && mc.player.getEyePos().distanceTo(point) > 4.4) stop("the anchor left our reach", true);
            else if (point == null) miss();
            else { Rotation look = Aim.to(point); Aim.look(look); act(look); }
        }
        Anchors.pearlCatch = state != State.IDLE;
    }
    private void holdForDetonation() {
        if (World.is(anchor, Blocks.RESPAWN_ANCHOR) && charges(anchor) <= 0) { state = State.CHARGE_ANCHOR; misses = landWaits = 0; progress.reset(); chargeTimer.reset(); chargeDelay.reroll(); return; }
        EnderPearlEntity pearl = pearl();
        if (pearl == null) landingTicks = 0;
        else { Landing land = land(pearl); landingTicks = land != null ? land.ticks() : 0; }
        if (++landWaits > 30 && !landed()) { stop("the pearl never landed", true); return; }
        if (Inv.holding(Items.GLOWSTONE) && !Rotations.actedThisTick()) {
            int slot = nonGlowstone();
            if (slot != -1) { Inv.select(slot); Rotations.acted(); }
        }
        if (landed()) {
            PlayerEntity thrower = thrower();
            if (thrower != null && thrower.getEntityPos().distanceTo(anchor.toCenterPos()) > 4.5 && ++awayTicks > 10) stop("they got away from the anchor", true);
        }
    }

    @Override public Rotation rotation() {
        if (!bool("Rotate Silently") || mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem()) return null;
        if (state == State.IDLE || anchor == null || Flags.obbyCrystalBusy || Anchors.autoAnchor || Rotations.actedThisTick()) return null;
        boolean waiting = state == State.WAIT;
        if (waiting && !(landingTicks >= 0 && landingTicks <= leadTicks() + 8)) return null;
        Vec3d point = waiting ? preAim() : aimPoint();
        if (point == null) { if (!waiting) miss(); return null; }
        if (!waiting && mc.player.getEyePos().distanceTo(point) > 4.4) { stop("the anchor left our reach", true); return null; }
        Rotation rotation = Aim.jitter(Rotations.limitedTowards(point), point);
        if (Math.abs(Aim.wrap(rotation.yaw - mc.player.getYaw())) >= num("Silent Aim FOV")) {
            if (!waiting) stop("outside silent aim FOV", true);
            return null;
        }
        if (!waiting && !rotation.flag && ready()) {
            act(rotation);
            return state != State.IDLE && state != State.WAIT ? rotation : null;
        }
        return rotation;
    }
    private Vec3d preAim() {
        if (!World.is(anchor, Blocks.RESPAWN_ANCHOR)) return anchorHit;
        return bool("Safe Anchor") && safe != null && safeHit != null ? safeHit : Anchors.topPoint(anchor);
    }
    private boolean ready() {
        return switch (state) {
            case PLACE_ANCHOR -> true;
            case SAFE_COVER -> safeTimer.passed(placeDelay);
            case CHARGE_ANCHOR -> chargeTimer.passed(chargeDelay);
            case DETONATE -> detonateTimer.passed(detonateDelay);
            default -> false;
        };
    }
    private Vec3d aimPoint() {
        return switch (state) {
            case PLACE_ANCHOR -> anchorHit;
            case SAFE_COVER -> safeHit;
            case CHARGE_ANCHOR, DETONATE -> Anchors.topPoint(anchor);
            default -> null;
        };
    }
    private void miss() { if (++misses >= 3) stop("lost the click line", true); }

    private void act(Rotation rotation) {
        switch (state) {
            case PLACE_ANCHOR -> placeAnchor(rotation);
            case SAFE_COVER -> placeSafe(rotation);
            case CHARGE_ANCHOR -> charge(rotation);
            case DETONATE -> detonate(rotation);
            default -> {}
        }
    }
    private BlockHitResult ray(Rotation rotation) { return Aim.raycast(rotation) instanceof BlockHitResult hit ? hit : null; }
    private boolean useSlot(int slot, BlockHitResult hit) {
        misses = 0;
        if (originalSlot == -1) originalSlot = Inv.selected();
        if (Inv.selected() != slot) { Inv.select(slot); Rotations.acted(); progress.reset(); return false; }
        boolean accepted = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted();
        Rotations.acted();
        if (accepted) mc.player.swingHand(Hand.MAIN_HAND);
        progress.reset();
        return true;
    }
    private void placeAnchor(Rotation rotation) {
        if (World.is(anchor, Blocks.RESPAWN_ANCHOR)) { afterAnchor(); return; }
        if (World.solid(anchor)) { stop("the anchor spot got blocked", true); return; }
        Integer slot = Inv.find(Items.RESPAWN_ANCHOR);
        if (slot == null) { error("No respawn anchor in hotbar."); return; }
        BlockHitResult hit = ray(rotation);
        if (hit == null || !hit.getBlockPos().equals(support) || !hit.getBlockPos().offset(hit.getSide()).equals(anchor)) { miss(); return; }
        if (useSlot(slot, hit)) { safeTimer.reset(); placeDelay.reroll(); afterAnchor(); }
    }
    private void afterAnchor() {
        if (bool("Safe Anchor") && safe != null) state = State.SAFE_COVER; else toCharge();
        misses = 0;
    }
    private void placeSafe(Rotation rotation) {
        if (safe == null || safeSupport == null || safeHit == null || World.solid(safe)) { toCharge(); return; }
        Block block = is("Safe Block", "Glowstone") ? Blocks.GLOWSTONE : Blocks.OBSIDIAN;
        Integer slot = Inv.find(block.asItem());
        if (slot == null) { toCharge(); return; }
        BlockHitResult hit = ray(rotation);
        if (hit == null || !hit.getBlockPos().equals(safeSupport) || !hit.getBlockPos().offset(hit.getSide()).equals(safe)) { miss(); return; }
        if (useSlot(slot, hit)) toCharge();
    }
    private void toCharge() { state = State.CHARGE_ANCHOR; misses = 0; chargeTimer.reset(); chargeDelay.reroll(); progress.reset(); }
    private void charge(Rotation rotation) {
        if (!World.is(anchor, Blocks.RESPAWN_ANCHOR)) { miss(); return; }
        if (charges(anchor) > 0) { toDetonate(); return; }
        Integer slot = Inv.find(Items.GLOWSTONE);
        if (slot == null) { error("No glowstone in hotbar."); return; }
        BlockHitResult hit = ray(rotation);
        if (hit == null || !hit.getBlockPos().equals(anchor)) { miss(); return; }
        if (useSlot(slot, hit)) toDetonate();
    }
    private void toDetonate() { state = State.DETONATE; misses = landWaits = awayTicks = 0; detonateTimer.reset(); detonateDelay.reroll(); progress.reset(); }
    private void detonate(Rotation rotation) {
        if (!World.is(anchor, Blocks.RESPAWN_ANCHOR)) { miss(); return; }
        if (charges(anchor) <= 0) { toCharge(); return; }
        if (!detonateNow()) return;
        double self = Damage.anchor(mc.player, anchor.toCenterPos());
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        if (self > num("Max Self Damage")) { stop("too much self damage", true); return; }
        if (bool("Anti Suicide") && self >= health - 1.0F) { stop("it would kill you", true); return; }
        if (Inv.holding(Items.GLOWSTONE)) {
            int slot = originalSlot != -1 ? originalSlot : nonGlowstone();
            if (slot == -1) { error("No non-glowstone slot to detonate with."); return; }
            Inv.select(slot);
            Rotations.acted();
            progress.reset();
            return;
        }
        BlockHitResult hit = ray(rotation);
        if (hit == null || !hit.getBlockPos().equals(anchor)) { miss(); return; }
        misses = 0;
        boolean accepted = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted();
        Rotations.acted();
        if (accepted) mc.player.swingHand(Hand.MAIN_HAND);
        Anchors.exploded(anchor);
        if (pearlId != null) handled.add(pearlId);
        restoreSlot();
        clear();
    }

    private int charges(BlockPos pos) { var state = mc.world.getBlockState(pos); return state.isOf(Blocks.RESPAWN_ANCHOR) ? state.get(Properties.CHARGES) : 0; }
    private int nonGlowstone() {
        for (int slot = 0; slot < 9; slot++) if (mc.player.getInventory().getStack(slot).getItem() != Items.GLOWSTONE) return slot;
        return -1;
    }
    private void error(String message) { if (notice.passed(3000.0F)) { notice(message); notice.reset(); } stop(null, true); }
    private void stop(String why, boolean forget) {
        if (why != null && notice.passed(3000.0F)) { notice("Anchor Pearl Catch: " + why); notice.reset(); }
        if (forget && pearlId != null) handled.add(pearlId);
        restoreSlot();
        clear();
    }
    private void restoreSlot() {
        if (originalSlot == -1 || mc.player == null || Rotations.actedThisTick()) return;
        if (bool("Swap Back")) { Inv.select(originalSlot); Rotations.acted(); }
        originalSlot = -1;
    }
    private void clear() {
        state = State.IDLE;
        pearlId = throwerId = null;
        landing = null;
        landingTicks = -1;
        anchor = support = safe = safeSupport = null;
        anchorHit = safeHit = null;
        misses = ticks = waitTicks = landWaits = awayTicks = 0;
        Anchors.pearlCatch = false;
    }

    @Override public void onRenderWorld(float tickDelta) {
        if (!bool("Render") || state == State.IDLE) return;
        if (state == State.WAIT && landing != null) Render3D.box(new Box(BlockPos.ofFloored(landing)), 0, color("Landing Color"));
        if (anchor != null && state != State.WAIT) Render3D.box(new Box(anchor), 0, color("Anchor Color"));
        if (state == State.SAFE_COVER && safe != null) Render3D.box(new Box(safe), 0, color("Safe Color"));
    }
}
