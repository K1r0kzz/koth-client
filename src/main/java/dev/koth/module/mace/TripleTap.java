package dev.koth.module.mace;

import dev.koth.combat.Inv;
import dev.koth.combat.Render3D;
import dev.koth.combat.Rotation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.explosion.ExplosionImpl;

/**
 * Triple Tap: when you hit a player it runs a three-part combo.
 * 1. Knockback: places obsidian and an end crystal between you and the target and breaks it, launching them away.
 * 2. Sword: hits them with your sword while they fly.
 * 3. Double pop: places obsidian and crystals near where they are and breaks them one after the other (Pop Delay
 *    apart, so each blast lands after their hurt time and can pop another totem).
 *
 * One action per tick, at the start of the tick, through vanilla clicks (place = right click on a block face,
 * break/hit = left click on the entity). Rotations are the combat engine's Silent Aim, so your camera doesn't move.
 */
public final class TripleTap extends WindThrowModule {
    private static final int STEP_TIMEOUT = 20, SPAWN_TIMEOUT = 8;
    private enum Step { IDLE, KNOCK_BASE, KNOCK_CRYSTAL, KNOCK_BREAK, SWORD, POP_PLAN, POP_BASE, POP_CRYSTAL, POP_BREAK }

    private Step step = Step.IDLE;
    private LivingEntity target;
    private BlockPos knockBase;
    private final List<BlockPos> popBases = new ArrayList<>();
    private int popIndex, stepTick, nextActionTick, originalSlot = -1;
    private boolean attacking;
    // Pre Rotate: the rotation that went out last tick and what it was for.
    private Object preparedFor;
    private int preparedTick = Integer.MIN_VALUE;

    public TripleTap() { super("Triple Tap"); }

    @Override public void onEnable() { reset(false); }
    @Override public void onDisable() { reset(true); }
    @Override public void onJoin() { super.onJoin(); reset(false); }

    // ---- trigger -----------------------------------------------------------------------------------
    @Override public boolean onAttackEntity(Entity hit) {
        if (attacking || step != Step.IDLE || mc.player == null) return false;
        if (!(hit instanceof LivingEntity living) || !living.isAlive()) return false;
        if (bool("Players Only") && !(hit instanceof PlayerEntity)) return false;
        if (bool("Only With Sword") && !Inv.sword(mc.player.getMainHandStack())) return false;
        if (Inv.find(Items.END_CRYSTAL) == null) { notice("No end crystals in your hotbar"); return false; }
        target = living;
        originalSlot = Inv.selected();
        knockBase = null;
        popBases.clear();
        popIndex = 0;
        go(Step.KNOCK_BASE);
        nextActionTick = mc.player.age + 1; // your own hit happens this tick
        return false;
    }

    // ---- combo -------------------------------------------------------------------------------------
    @Override public void onTickHead() {
        if (step == Step.IDLE || mc.currentScreen != null) return;
        int age = mc.player.age;
        if (target == null || !target.isAlive() || target.isRemoved() || mc.player.distanceTo(target) > num("Target Range")) {
            reset(true);
            return;
        }
        if (age < nextActionTick || EngineModule.engineSwapping() || mc.player.isUsingItem()) return;
        if (age - stepTick > STEP_TIMEOUT && step != Step.POP_BREAK) {
            // A part that can't finish is skipped instead of freezing the combo.
            if (step.ordinal() < Step.SWORD.ordinal()) go(Step.SWORD);
            else if (step == Step.SWORD) go(Step.POP_PLAN);
            else { reset(true); return; }
        }
        switch (step) {
            case KNOCK_BASE -> {
                if (knockBase == null) knockBase = findKnockBase();
                if (knockBase == null) { go(Step.SWORD); return; }
                if (isBase(knockBase)) { go(Step.KNOCK_CRYSTAL); onTickHead(); return; }
                if (placeObsidian(knockBase)) go(Step.KNOCK_CRYSTAL);
            }
            case KNOCK_CRYSTAL -> {
                if (!crystalFits(knockBase)) { go(Step.SWORD); return; }
                if (placeCrystal(knockBase)) go(Step.KNOCK_BREAK);
            }
            case KNOCK_BREAK -> {
                EndCrystalEntity crystal = crystalOn(knockBase);
                if (crystal == null) { if (age - stepTick > SPAWN_TIMEOUT) go(Step.SWORD); return; }
                if (hit(crystal)) go(Step.SWORD);
            }
            case SWORD -> {
                if (mc.player.getAttackCooldownProgress(0.5F) < num("Hit Cooldown")) return;
                Integer sword = swordSlot();
                if (sword == null) { go(Step.POP_PLAN); return; }
                if (reachPoint(target.getBoundingBox()) == null) return; // wait until they are in reach
                if (Inv.selected() != sword) { Inv.select(sword); nextActionTick = age + 1; return; }
                if (hit(target)) go(Step.POP_PLAN);
            }
            case POP_PLAN -> {
                findPopBases();
                if (popBases.isEmpty()) { reset(true); return; }
                popIndex = 0;
                go(Step.POP_BASE);
                onTickHead();
            }
            case POP_BASE -> {
                BlockPos base = popBases.get(popIndex);
                if (isBase(base)) { go(Step.POP_CRYSTAL); onTickHead(); return; }
                if (placeObsidian(base)) go(Step.POP_CRYSTAL);
            }
            case POP_CRYSTAL -> {
                BlockPos base = popBases.get(popIndex);
                if (!crystalFits(base)) { nextPop(); return; }
                if (placeCrystal(base)) nextPop();
            }
            case POP_BREAK -> {
                EndCrystalEntity crystal = crystalOn(popBases.get(popIndex));
                if (crystal == null) {
                    if (age - stepTick > SPAWN_TIMEOUT) breakNext(age);
                    return;
                }
                if (hit(crystal)) breakNext(age);
            }
            default -> {}
        }
    }

    private void nextPop() {
        if (popIndex + 1 < popBases.size()) { popIndex++; go(Step.POP_BASE); }
        else { popIndex = 0; go(Step.POP_BREAK); }
    }
    private void breakNext(int age) {
        if (popIndex + 1 >= popBases.size()) { reset(true); return; }
        popIndex++;
        go(Step.POP_BREAK);
        nextActionTick = age + Math.max(1, integer("Pop Delay"));
    }

    private void go(Step next) {
        step = next;
        stepTick = mc.player == null ? 0 : mc.player.age;
        if (mc.player != null) nextActionTick = Math.max(nextActionTick, mc.player.age + integer("Action Delay"));
    }

    private void reset(boolean restoreSlot) {
        if (restoreSlot && bool0("Switch Back") && originalSlot >= 0 && mc.player != null) Inv.select(originalSlot);
        step = Step.IDLE;
        target = null;
        knockBase = null;
        popBases.clear();
        popIndex = 0;
        originalSlot = -1;
        preparedFor = null;
    }
    /** Setting read that also works while the module is being switched off. */
    private boolean bool0(String key) { try { return bool(key); } catch (RuntimeException error) { return true; } }

    // ---- planning ----------------------------------------------------------------------------------
    /** Obsidian spot between you and the target whose crystal blast pushes them away from you. */
    private BlockPos findKnockBase() {
        Vec3d away = target.getEntityPos().subtract(mc.player.getEntityPos()).multiply(1, 0, 1);
        BlockPos best = null;
        double bestScore = -Double.MAX_VALUE;
        BlockPos feet = target.getBlockPos();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -2; dy <= 0; dy++) {
            BlockPos base = feet.add(dx, dy - 1, dz);
            if (!usableBase(base)) continue;
            Vec3d blast = blastCenter(base);
            Vec3d push = target.getEntityPos().subtract(blast).multiply(1, 0, 1);
            if (push.lengthSquared() > 1.0E-4 && away.lengthSquared() > 1.0E-4 && push.normalize().dotProduct(away.normalize()) < 0.2) continue;
            float self = damage(mc.player, blast), hurt = damage(target, blast);
            if (!selfSafe(self)) continue;
            double score = hurt - self * 0.5 - blast.distanceTo(target.getEntityPos()) + (isBase(base) ? 2.0 : 0.0);
            if (score > bestScore) { bestScore = score; best = base; }
        }
        return best;
    }

    /** Up to Pop Crystals spots near the target that hurt them most, far enough apart for two crystals. */
    private void findPopBases() {
        record Spot(BlockPos pos, double score) {}
        List<Spot> spots = new ArrayList<>();
        BlockPos feet = target.getBlockPos();
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -4; dy <= 0; dy++) {
            BlockPos base = feet.add(dx, dy - 1, dz);
            if (!usableBase(base)) continue;
            Vec3d blast = blastCenter(base);
            float self = damage(mc.player, blast), hurt = damage(target, blast);
            if (hurt < num("Min Damage") || !selfSafe(self)) continue;
            spots.add(new Spot(base, hurt - self * 0.5 + (isBase(base) ? 1.0 : 0.0)));
        }
        spots.sort((a, b) -> Double.compare(b.score(), a.score()));
        int wanted = Math.max(1, integer("Pop Crystals"));
        for (Spot spot : spots) {
            boolean apart = true;
            for (BlockPos chosen : popBases)
                if (Math.abs(chosen.getX() - spot.pos().getX()) < 2 && Math.abs(chosen.getZ() - spot.pos().getZ()) < 2) apart = false;
            if (!apart) continue;
            popBases.add(spot.pos());
            if (popBases.size() >= wanted) break;
        }
    }

    /** A crystal can stand on it now or after one obsidian placement, and you can reach it to place and break. */
    private boolean usableBase(BlockPos base) {
        if (!isBase(base)) {
            if (Inv.find(Items.OBSIDIAN) == null || !mc.world.getBlockState(base).isReplaceable() || support(base) == null) return false;
            if (!mc.world.getOtherEntities(null, new Box(base)).isEmpty()) return false;
        }
        if (!crystalFits(base)) return false;
        if (eyeDistance(topCenter(base)) > mc.player.getBlockInteractionRange()) return false;
        return reachPoint(crystalBox(base)) != null;
    }
    private boolean isBase(BlockPos pos) {
        var block = mc.world.getBlockState(pos).getBlock();
        return block == Blocks.OBSIDIAN || block == Blocks.BEDROCK;
    }
    /** Vanilla end crystal rule: air above and no entity in the 1x2 space above the block. */
    private boolean crystalFits(BlockPos base) {
        BlockPos up = base.up();
        if (!mc.world.isAir(up)) return false;
        return mc.world.getOtherEntities(null, new Box(up.getX(), up.getY(), up.getZ(), up.getX() + 1, up.getY() + 2, up.getZ() + 1)).isEmpty();
    }
    private boolean selfSafe(float damage) {
        if (damage > num("Max Self Damage")) return false;
        return !bool("Anti Suicide") || damage < mc.player.getHealth() + mc.player.getAbsorptionAmount() - 1.0F;
    }

    // ---- actions (one per tick) --------------------------------------------------------------------
    private boolean placeObsidian(BlockPos pos) {
        Direction side = support(pos);
        if (side == null) return false;
        BlockPos against = pos.offset(side);
        Direction face = side.getOpposite();
        Vec3d point = Vec3d.ofCenter(against).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
        return use(Items.OBSIDIAN, point, new BlockHitResult(point, face, against, false), pos);
    }
    private boolean placeCrystal(BlockPos base) {
        Vec3d point = topCenter(base);
        return use(Items.END_CRYSTAL, point, new BlockHitResult(point, Direction.UP, base, false), base.up());
    }
    /** Vanilla right click with the item on a block face, aimed at that face. */
    private boolean use(Item item, Vec3d point, BlockHitResult click, Object key) {
        if (eyeDistance(point) > mc.player.getBlockInteractionRange()) return false;
        Integer slot = mc.player.getMainHandStack().getItem() == item ? Integer.valueOf(Inv.selected()) : Inv.find(item);
        if (slot == null) return false;
        if (!aim(point, key)) return false;
        if (Inv.selected() != slot) Inv.select(slot);
        EngineRotations.useOn(click);
        dev.koth.combat.Rotations.acted();
        return true;
    }
    /** Vanilla left click on the entity (attack packet, then swing), aimed at the closest point of its hitbox. */
    private boolean hit(Entity entity) {
        Vec3d point = reachPoint(entity.getBoundingBox());
        if (point == null || !aim(point, entity)) return false;
        attacking = true;
        try {
            mc.interactionManager.attackEntity(mc.player, entity);
            mc.player.swingHand(Hand.MAIN_HAND);
        } finally { attacking = false; }
        dev.koth.combat.Rotations.acted();
        return true;
    }
    /** Turns to the point (engine Silent Aim, or your camera). With Pre Rotate the action waits one tick after turning. */
    private boolean aim(Vec3d point, Object key) {
        Rotation rotation = nearPlayer(rotationOf(point.subtract(mc.player.getEyePos())));
        boolean silent = bool("Silent Aim");
        int age = mc.player.age;
        boolean ready = !bool("Pre Rotate") || (key.equals(preparedFor) && preparedTick == age - 1);
        if (silent) { if (!EngineRotations.aim(rotation.yaw, rotation.pitch)) return false; }
        else { mc.player.setYaw(rotation.yaw); mc.player.setPitch(rotation.pitch); }
        preparedFor = key;
        preparedTick = age;
        return ready;
    }

    // ---- geometry and damage -----------------------------------------------------------------------
    private Direction support(BlockPos pos) {
        for (Direction side : new Direction[] {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP}) {
            BlockPos against = pos.offset(side);
            var state = mc.world.getBlockState(against);
            if (!state.isReplaceable() && state.isFullCube(mc.world, against) && !state.hasBlockEntity()) return side;
        }
        return null;
    }
    private Integer swordSlot() {
        if (Inv.sword(mc.player.getMainHandStack())) return Inv.selected();
        for (int slot = 0; slot <= 8; slot++) if (Inv.sword(mc.player.getInventory().getStack(slot))) return slot;
        return null;
    }
    private static Vec3d topCenter(BlockPos base) { return new Vec3d(base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5); }
    private static Vec3d blastCenter(BlockPos base) { return topCenter(base); }
    private static Box crystalBox(BlockPos base) {
        return new Box(base.getX() - 0.5, base.getY() + 1.0, base.getZ() - 0.5, base.getX() + 1.5, base.getY() + 3.0, base.getZ() + 1.5);
    }
    private double eyeDistance(Vec3d point) { return mc.player.getEyePos().distanceTo(point); }
    /** Closest point of the box to your eyes if it is within attack reach, else null. */
    private Vec3d reachPoint(Box box) {
        Vec3d eye = mc.player.getEyePos();
        Vec3d point = new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX), MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ));
        return eye.distanceTo(point) <= mc.player.getEntityInteractionRange() - 0.05 ? point : null;
    }
    /** End crystal blast damage (power 6) to the entity, after difficulty and armor, like the server computes it. */
    static float damage(LivingEntity entity, Vec3d center) {
        double distance = Math.sqrt(entity.squaredDistanceTo(center)) / 12.0;
        if (distance > 1.0) return 0.0F;
        double impact = (1.0 - distance) * ExplosionImpl.calculateReceivedDamage(center, entity);
        float damage = (float)((impact * impact + impact) / 2.0 * 7.0 * 12.0 + 1.0);
        if (entity instanceof PlayerEntity) {
            switch (mc.world.getDifficulty()) {
                case PEACEFUL -> damage = 0.0F;
                case EASY -> damage = Math.min(damage / 2.0F + 1.0F, damage);
                case HARD -> damage = damage * 1.5F;
                default -> {}
            }
        }
        return net.minecraft.entity.DamageUtil.getDamageLeft(entity, damage, mc.world.getDamageSources().explosion(null, null),
            entity.getArmor(), (float) entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS));
    }
    private EndCrystalEntity crystalOn(BlockPos base) {
        for (Entity entity : mc.world.getOtherEntities(null, crystalBox(base)))
            if (entity instanceof EndCrystalEntity crystal && crystal.getBlockPos().equals(base.up())) return crystal;
        return null;
    }

    // ---- render ------------------------------------------------------------------------------------
    @Override public void onRenderWorld(float tickDelta) {
        if (step == Step.IDLE || !bool("Render")) return;
        int color = color("Color");
        if (knockBase != null && step.ordinal() <= Step.KNOCK_BREAK.ordinal()) Render3D.box(new Box(knockBase), Render3D.alpha(color, 0.25F), color);
        for (BlockPos base : popBases) Render3D.box(new Box(base), Render3D.alpha(color, 0.25F), color);
    }
}
