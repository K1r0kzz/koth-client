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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Pvp AutoAnchor: picks the best respawn-anchor spot around the closest enemy (damage to them, damage to you,
 * distance, existing anchors), places the anchor, optionally covers you with a Safe Block, charges it with glowstone
 * and detonates it - aiming silently or with the camera.
 */
public final class AutoAnchor extends PortModule implements Rotation.Source {
    private enum State { IDLE, PLACE_ANCHOR, SAFE_COVER, CHARGE_ANCHOR, DETONATE }
    private record Candidate(BlockPos pos, BlockPos support, Vec3d hit, boolean existing, int charges, double distance,
                             boolean sameLevel, boolean adjacent, int index, double nowDamage, double predictedDamage, double score) {}
    private record Plan(BlockPos anchor, BlockPos support, Vec3d hit, boolean existing, BlockPos safe, BlockPos safeSupport, Vec3d safeHit) {}
    private static final int[][] SAFE_OFFSETS = {{-1, 0, 0}, {1, 0, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, -1}, {-1, 0, 1}, {1, 0, -1}, {1, 0, 1}, {0, 1, 0}};
    private final Range placeDelay = range("Place Delay"), chargeDelay = range("Charge Delay"), detonateDelay = range("Detonate Delay");
    private final Timer safeTimer = new Timer(), chargeTimer = new Timer(), detonateTimer = new Timer(), progress = new Timer(), notice = new Timer();
    private final Map<BlockPos, Long> blacklist = new HashMap<>();
    private final List<BlockPos> placed = new ArrayList<>();
    private State state = State.IDLE;
    private long tick;
    private int misses, hurtWaits, originalSlot = -1;
    private PlayerEntity target;
    private BlockPos anchor, support, safe, safeSupport, targetStart;
    private Vec3d anchorHit, safeHit, sentEyes;
    private BlockPos drawTarget, drawAnchor, drawSafe;
    private float fadeTarget, fadeAnchor, fadeSafe;

    public AutoAnchor() { super("Auto Anchor"); }

    @Override public void onEnable() { reset(); Rotations.add(priority); }
    @Override public void onDisable() {
        if (originalSlot != -1 && bool("Swap Back") && Rotations.actedThisTick()) { int slot = originalSlot; Rotations.runNextTick(() -> Inv.select(slot)); originalSlot = -1; }
        restoreSlot();
        reset();
        Rotations.remove(priority);
    }
    @Override public void onJoin() { reset(); placed.clear(); }

    /** Pvp gives Auto Anchor rotation priority 20. */
    private final PriorityRotation priority = new PriorityRotation();
    private final class PriorityRotation implements Rotation.Source {
        @Override public Rotation rotation() { return AutoAnchor.this.rotation(); }
        @Override public int priority() { return 20; }
        @Override public boolean equals(Object other) { return other instanceof PriorityRotation; }
        @Override public int hashCode() { return 20; }
    }

    @Override public boolean onAttackKey() { return state != State.IDLE; }
    @Override public boolean onBlockBreaking() { return state != State.IDLE; }
    @Override public boolean onUseKey() { return state != State.IDLE; }
    @Override public void onMotion(Motion motion) { if (motion.pre && mc.player != null) sentEyes = mc.player.getEyePos(); }

    @Override public void onTick() {
        tick++;
        if (!blacklist.isEmpty()) blacklist.entrySet().removeIf(entry -> tick - entry.getValue() > 40L);
        if (mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem()) { Anchors.autoAnchor = false; return; }
        if (Flags.obbyCrystalBusy || Anchors.pearlCatch) { if (state != State.IDLE) abort(); restoreSlot(); Anchors.autoAnchor = false; return; }
        if (state != State.IDLE && (!targetValid() || targetMoved())) abort();
        if (state != State.IDLE && progress.passed(200.0F)) abort();
        if (state == State.IDLE) { restoreSlot(); search(); }
        else if (!bool("Rotate Silently")) {
            if (Rotations.actedThisTick() || !ready()) { Anchors.autoAnchor = state != State.IDLE; return; }
            Vec3d point = aimPoint();
            if (tooFar(point)) abort();
            else if (point == null) miss();
            else { Rotation look = Aim.to(point); Aim.look(look); act(look); }
        }
        Anchors.autoAnchor = state != State.IDLE;
    }

    @Override public Rotation rotation() {
        if (!bool("Rotate Silently") || mc.currentScreen != null || !mc.isWindowFocused() || mc.player.isUsingItem()) return null;
        if (state == State.IDLE || anchor == null || target == null || Flags.obbyCrystalBusy || Rotations.actedThisTick() || !ready()) return null;
        Vec3d point = aimPoint();
        if (tooFar(point)) { abort(); return null; }
        if (point == null) { miss(); return null; }
        Rotation rotation = Aim.jitter(Rotations.limitedTowards(point), point);
        if (Math.abs(Aim.wrap(rotation.yaw - mc.player.getYaw())) >= 60.0F) { abort(); return null; }
        if (rotation.flag) return rotation;
        act(rotation);
        return state == State.IDLE ? null : rotation;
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
    private boolean tooFar(Vec3d point) {
        return point != null && (mc.player.getEyePos().distanceTo(point) > 4.4 || sentEyes != null && sentEyes.distanceTo(point) > 4.4);
    }
    private void miss() { if (++misses >= 3) abort(); }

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
    /** Selects the slot first (one tick), then uses it. Returns true when the item was used. */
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
        if (World.solid(anchor)) { abort(); return; }
        Integer slot = Inv.find(Items.RESPAWN_ANCHOR);
        if (slot == null) { error("No respawn anchor in hotbar."); return; }
        BlockHitResult hit = ray(rotation);
        if (hit == null || !hit.getBlockPos().equals(support) || !hit.getBlockPos().offset(hit.getSide()).equals(anchor)) { miss(); return; }
        if (useSlot(slot, hit)) { placed.add(anchor); safeTimer.reset(); placeDelay.reroll(); afterAnchor(); }
    }
    private void afterAnchor() { state = bool("Safe Anchor") && safe != null ? State.SAFE_COVER : State.CHARGE_ANCHOR; misses = 0; }
    private void placeSafe(Rotation rotation) {
        if (safe == null || safeSupport == null || safeHit == null || World.solid(safe)) { toCharge(); return; }
        Block block = is("Safe Block", "Glowstone") ? Blocks.GLOWSTONE : Blocks.OBSIDIAN;
        Integer slot = Inv.find(block.asItem());
        if (slot == null) { toCharge(); return; }
        BlockHitResult hit = ray(rotation);
        if (hit == null || !hit.getBlockPos().equals(safeSupport) || !hit.getBlockPos().offset(hit.getSide()).equals(safe)) { miss(); return; }
        if (useSlot(slot, hit)) { chargeTimer.reset(); chargeDelay.reroll(); state = State.CHARGE_ANCHOR; misses = 0; }
    }
    private void toCharge() { state = State.CHARGE_ANCHOR; misses = 0; progress.reset(); }
    private void charge(Rotation rotation) {
        if (!World.is(anchor, Blocks.RESPAWN_ANCHOR)) { miss(); return; }
        if (charges(anchor) > 0) { toDetonate(); return; }
        Integer slot = Inv.find(Items.GLOWSTONE);
        if (slot == null) { error("No glowstone in hotbar."); return; }
        BlockHitResult hit = ray(rotation);
        if (hit == null || !hit.getBlockPos().equals(anchor)) { miss(); return; }
        if (useSlot(slot, hit)) { detonateTimer.reset(); detonateDelay.reroll(); toDetonate(); }
    }
    private void toDetonate() { state = State.DETONATE; misses = 0; progress.reset(); }
    private void detonate(Rotation rotation) {
        if (!World.is(anchor, Blocks.RESPAWN_ANCHOR)) { miss(); return; }
        if (charges(anchor) <= 0) { toCharge(); return; }
        if (target != null && target.hurtTime > 2) { progress.reset(); if (++hurtWaits <= 12) return; }
        hurtWaits = 0;
        double self = Damage.anchor(mc.player, anchor.toCenterPos());
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        if (self > num("Max Self Damage")) { blacklist.put(anchor.toImmutable(), tick); abort(); return; }
        if (bool("Anti Suicide") && self >= health - 1.0F) { abort(); return; }
        if (Inv.holding(Items.GLOWSTONE)) {
            int slot = originalSlot != -1 ? originalSlot : nonGlowstoneSlot();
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
        abort();
    }

    // ---- search -------------------------------------------------------------------------------
    private void search() {
        PlayerEntity enemy = Targets.closestPlayer();
        if (enemy == null || !enemy.isAlive() || mc.player.distanceTo(enemy) > num("Target Range")) return;
        target = enemy;
        Plan plan = plan();
        if (plan == null) { target = null; return; }
        anchor = plan.anchor(); support = plan.support(); anchorHit = plan.hit();
        safe = plan.safe(); safeSupport = plan.safeSupport(); safeHit = plan.safeHit();
        targetStart = target.getBlockPos();
        if (plan.existing()) {
            int charges = charges(anchor);
            state = bool("Safe Anchor") && safe != null ? State.SAFE_COVER : charges > 0 ? State.DETONATE : State.CHARGE_ANCHOR;
        } else state = State.PLACE_ANCHOR;
        misses = 0;
        progress.reset();
        safeTimer.reset(); placeDelay.reroll();
        chargeTimer.reset(); chargeDelay.reroll();
        detonateTimer.reset(); detonateDelay.reroll();
    }

    private Vec3d predicted() {
        Vec3d pos = target.getEntityPos(), velocity = target.getVelocity();
        if (velocity.lengthSquared() < 1.0E-6) return pos;
        int ping = 0;
        var entry = mc.player.networkHandler.getPlayerListEntry(target.getUuid());
        if (entry != null) ping = Math.max(0, entry.getLatency());
        float ticks = MathHelper.clamp(3.0F + ping / 50.0F, 0.0F, 20.0F);
        Vec3d lead = new Vec3d(velocity.x * ticks, 0.0, velocity.z * ticks);
        if (lead.lengthSquared() > 9.0) lead = lead.normalize().multiply(3.0);
        return pos.add(lead);
    }

    private Plan plan() {
        Vec3d eyes = mc.player.getEyePos(), now = target.getEntityPos(), future = predicted(), lead = future.subtract(now);
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        List<Candidate> candidates = candidates(eyes, now, future);
        candidates.sort((a, b) -> { int c = Double.compare(b.score(), a.score()); return c != 0 ? c : Integer.compare(a.index(), b.index()); });
        Block safeBlock = is("Safe Block", "Glowstone") ? Blocks.GLOWSTONE : Blocks.OBSIDIAN;
        BlockState safeState = safeBlock.getDefaultState();
        boolean haveSafe = Inv.find(safeBlock.asItem()) != null;
        Plan best = null;
        double bestScore = -Double.MAX_VALUE;
        int bestIndex = Integer.MAX_VALUE;
        for (Candidate candidate : candidates) {
            if (best != null && !beats(candidate.score(), candidate.index(), bestScore, bestIndex)) break;
            Vec3d center = candidate.pos().toCenterPos(), top = Anchors.topPoint(candidate.pos());
            if (candidate.existing() && top == null) continue;
            Vec3d aim = top != null ? top : center.add(0.0, 0.5, 0.0);
            if (eyes.squaredDistanceTo(aim) > 19.36) continue;
            if (bool("Rotate Silently") && Math.abs(Aim.wrap(Aim.to(aim).yaw - mc.player.getYaw())) >= 60.0F) continue;
            double damage = targetDamage(candidate, center, lead);
            if (damage < num("Min Damage")) continue;
            if (best != null && !beats(score(damage, 0.0, candidate), candidate.index(), bestScore, bestIndex)) continue;
            double self = Damage.anchor(mc.player, center);
            if (bool("Anti Suicide") && self >= health * 2.0F) continue;
            BlockPos cover = null, coverSupport = null;
            Vec3d coverHit = null;
            double finalSelf = self;
            if (bool("Safe Anchor") && haveSafe && self > 6.0) {
                double lowest = self;
                for (int[] offset : SAFE_OFFSETS) {
                    BlockPos pos = candidate.pos().add(offset[0], offset[1], offset[2]);
                    if (World.solid(pos) || World.occupied(pos)) continue;
                    Object[] face = face(pos, eyes);
                    if (face == null) continue;
                    double covered = Damage.anchor(mc.player, center, pos, safeState);
                    if (!(covered >= lowest) && !(self - covered < 2.0)) { lowest = covered; cover = pos; coverSupport = (BlockPos)face[0]; coverHit = (Vec3d)face[1]; }
                }
                if (cover != null) finalSelf = lowest;
            }
            if (finalSelf > num("Max Self Damage") || bool("Anti Suicide") && finalSelf >= health - 1.0F) continue;
            double score = score(damage, finalSelf, candidate);
            if (beats(score, candidate.index(), bestScore, bestIndex)) {
                bestScore = score;
                bestIndex = candidate.index();
                best = new Plan(candidate.pos(), candidate.support(), candidate.hit(), candidate.existing(), cover, coverSupport, coverHit);
            }
        }
        return best;
    }
    private static boolean beats(double score, int index, double bestScore, int bestIndex) { return score > bestScore || score == bestScore && index < bestIndex; }

    private List<Candidate> candidates(Vec3d eyes, Vec3d now, Vec3d future) {
        List<Candidate> list = new ArrayList<>();
        BlockPos center = target.getBlockPos();
        boolean haveAnchor = Inv.find(Items.RESPAWN_ANCHOR) != null, haveGlow = Inv.find(Items.GLOWSTONE) != null;
        if (nonGlowstoneSlot() == -1) return list;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        int index = 0;
        for (int x = -5; x <= 5; x++) for (int y = -1; y <= 1; y++) for (int z = -5; z <= 5; z++, index++) {
            pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
            Vec3d middle = new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            double squared = eyes.squaredDistanceTo(middle);
            if (squared > 21.16 || blacklist.containsKey(pos)) continue;
            boolean existing = World.is(pos, Blocks.RESPAWN_ANCHOR);
            BlockPos at = pos.toImmutable(), supportPos = null;
            Vec3d hit = null;
            if (!existing) {
                if (!haveAnchor || !haveGlow || bool("Only Existing") || World.solid(pos) || World.occupied(pos)) continue;
                Object[] face = face(at, eyes);
                if (face == null) continue;
                supportPos = (BlockPos)face[0];
                hit = (Vec3d)face[1];
            }
            int charges = existing ? charges(at) : 0;
            if (existing && charges <= 0 && !haveGlow) continue;
            double nowDamage = estimate(now, middle), futureDamage = estimate(future, middle), estimate = Math.max(nowDamage, futureDamage);
            if (estimate < num("Min Damage")) continue;
            boolean sameLevel = at.getY() == center.getY();
            boolean adjacent = sameLevel && Math.max(Math.abs(at.getX() - center.getX()), Math.abs(at.getZ() - center.getZ())) == 1;
            double distance = Math.sqrt(squared);
            list.add(new Candidate(at, supportPos, hit, existing, charges, distance, sameLevel, adjacent, index, nowDamage, futureDamage,
                score(estimate, 0.0, distance, sameLevel, adjacent, existing, charges)));
        }
        return list;
    }
    /** Closest face of a solid neighbour you can click to place at pos (within 4.25 blocks). */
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
    /** Quick anchor damage guess without exposure (power 5). */
    private static double estimate(Vec3d from, Vec3d center) {
        double distance = from.distanceTo(center);
        if (distance > 10.0) return 0.0;
        double impact = 1.0 - distance / 10.0;
        return Math.nextUp((float)(((impact * impact + impact) * 0.5 * 7.0 * 10.0 + 1.0) * 1.5));
    }
    private double targetDamage(Candidate candidate, Vec3d center, Vec3d lead) {
        if (lead.lengthSquared() < 1.0E-6) return Damage.anchor(target, center);
        if (candidate.predictedDamage() > candidate.nowDamage()) {
            double moved = Damage.anchor(target, center.subtract(lead));
            return candidate.nowDamage() <= moved ? moved : Math.max(moved, Damage.anchor(target, center));
        }
        double here = Damage.anchor(target, center);
        return candidate.predictedDamage() <= here ? here : Math.max(here, Damage.anchor(target, center.subtract(lead)));
    }
    private static double score(double damage, double self, Candidate candidate) {
        return score(damage, self, candidate.distance(), candidate.sameLevel(), candidate.adjacent(), candidate.existing(), candidate.charges());
    }
    private static double score(double damage, double self, double distance, boolean sameLevel, boolean adjacent, boolean existing, int charges) {
        double score = damage - 0.6 * self - 0.15 * distance - 0.15 * distance * distance;
        if (sameLevel) score += 4.0;
        if (adjacent) score += 3.5;
        if (existing) {
            double close = Math.max(0.0, 1.0 - distance / 4.4);
            score += 5.0 * close;
            if (charges > 0) score += 6.0 * close;
        }
        return score;
    }

    // ---- state helpers ------------------------------------------------------------------------
    private int charges(BlockPos pos) { var state = mc.world.getBlockState(pos); return state.isOf(Blocks.RESPAWN_ANCHOR) ? state.get(Properties.CHARGES) : 0; }
    private int nonGlowstoneSlot() {
        for (int slot = 0; slot < 9; slot++) if (mc.player.getInventory().getStack(slot).getItem() != Items.GLOWSTONE) return slot;
        return -1;
    }
    private boolean targetValid() { return target != null && target.isAlive() && mc.player.distanceTo(target) <= 12.0F && Targets.valid(target); }
    private boolean targetMoved() {
        if (targetStart == null || target == null) return false;
        BlockPos now = target.getBlockPos();
        return Math.max(Math.abs(now.getX() - targetStart.getX()), Math.max(Math.abs(now.getY() - targetStart.getY()), Math.abs(now.getZ() - targetStart.getZ()))) > 1;
    }
    private void error(String message) {
        if (notice.passed(3000.0F)) { notice(message); notice.reset(); }
        abort();
    }
    private void restoreSlot() {
        if (originalSlot == -1 || mc.player == null || Rotations.actedThisTick()) return;
        if (bool("Swap Back")) { Inv.select(originalSlot); Rotations.acted(); }
        originalSlot = -1;
    }
    private void abort() {
        restoreSlot();
        state = State.IDLE;
        target = null;
        anchor = support = safe = safeSupport = targetStart = null;
        anchorHit = safeHit = null;
        misses = hurtWaits = 0;
        Anchors.autoAnchor = false;
    }
    private void reset() {
        abort();
        originalSlot = -1;
        drawTarget = drawAnchor = drawSafe = null;
        fadeTarget = fadeAnchor = fadeSafe = 0.0F;
    }

    // ---- render -------------------------------------------------------------------------------
    @Override public void onRenderWorld(float tickDelta) {
        if (!bool("Render")) return;
        float pulse = 0.5F + 0.5F * (float)Math.sin(System.currentTimeMillis() / 900.0 * Math.PI * 2.0);
        if (target != null) drawTarget = target.getBlockPos();
        fadeTarget = fade(fadeTarget, target != null);
        draw(drawTarget, color("Target Color"), fadeTarget, pulse);
        if (anchor != null) drawAnchor = anchor;
        fadeAnchor = fade(fadeAnchor, anchor != null);
        draw(drawAnchor, color("Anchor Color"), fadeAnchor, pulse);
        boolean covering = safe != null && state == State.SAFE_COVER;
        if (covering) drawSafe = safe;
        fadeSafe = fade(fadeSafe, covering);
        draw(drawSafe, color("Safe Color"), fadeSafe, pulse);
    }
    private static float fade(float value, boolean shown) { return MathHelper.clamp(value + (shown ? 0.1F : -0.1F), 0.0F, 1.0F); }
    private static void draw(BlockPos pos, int color, float fade, float pulse) {
        if (pos == null || fade <= 0.01F) return;
        int alpha = Math.max(0, Math.min(255, Math.round(((color >>> 24) & 255) * fade * (0.6F + 0.4F * pulse))));
        if (alpha > 0) Render3D.box(new Box(pos), 0, (alpha << 24) | (color & 0xFFFFFF));
    }
}
