package dev.koth.combat;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;

/** Pvp combat.DamageUtil: explosion damage with exposure, difficulty, resistance, armour and protection. */
public final class Damage {
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    private Damage() {}

    /** Damage from an explosion of this power at center (crystal = 6, anchor = 5, TNT cart ~ 4 + speed). */
    public static double explosion(LivingEntity entity, Vec3d center, double power) {
        return explosion(entity, center, power, null, null, null, false);
    }
    /**
     * @param air       treated as air (for example the block that explodes)
     * @param placeAt   a block you are about to place there...
     * @param placeState ...with this state
     */
    public static double explosion(LivingEntity entity, Vec3d center, double power, BlockPos air, BlockPos placeAt, BlockState placeState, boolean ignoreTerrain) {
        if (entity instanceof PlayerEntity player && player.getAbilities().creativeMode) return 0.0;
        // Pvp DamageUtil.i: radius 4 + 1.5 * min(power, 5), reach twice that.
        double reach = (4.0 + 1.5 * Math.min(power, 5.0)) * 2.0;
        return blast(entity, center, reach, air, placeAt, placeState, ignoreTerrain);
    }
    /** Respawn anchor (Pvp DamageUtil.k / l): reach 10 and the anchor block itself counts as air. */
    public static double anchor(LivingEntity entity, Vec3d center) { return anchor(entity, center, null, null); }
    public static double anchor(LivingEntity entity, Vec3d center, BlockPos placeAt, BlockState placeState) {
        if (entity instanceof PlayerEntity player && player.getAbilities().creativeMode) return 0.0;
        return blast(entity, center, 10.0, BlockPos.ofFloored(center), placeAt, placeState, false);
    }
    private static double blast(LivingEntity entity, Vec3d center, double reach, BlockPos air, BlockPos placeAt, BlockState placeState, boolean ignoreTerrain) {
        double distance = Math.sqrt(entity.squaredDistanceTo(center));
        if (distance > reach) return 0.0;
        double exposure = exposure(center, entity, ignoreTerrain, air, placeAt, placeState);
        double impact = (1.0 - distance / reach) * exposure;
        double damage = (impact * impact + impact) / 2.0 * 7.0 * reach + 1.0;
        damage = difficulty(damage);
        damage = resistance(entity, damage);
        DamageSource source = mc.world.getDamageSources().explosion(null);
        damage = net.minecraft.entity.DamageUtil.getDamageLeft(entity, (float)damage, source, entity.getArmor(),
            (float)entity.getAttributeInstance(EntityAttributes.ARMOR_TOUGHNESS).getValue());
        damage = protection(entity, damage, source);
        return damage < 0.0 ? 0.0 : damage;
    }

    /**
     * End crystal damage (power 6) with obsidian assumed at base and the entity moved by offset
     * (Pvp DamageUtil.b / d, used by Auto Obby Crystal).
     */
    public static double crystal(LivingEntity entity, Vec3d center, BlockPos base, Vec3d offset) {
        if (entity instanceof PlayerEntity player && player.getAbilities().creativeMode) return 0.0;
        double reach = 12.0;
        Vec3d at = entity.getEntityPos().add(offset);
        double distance = Math.sqrt(at.squaredDistanceTo(center));
        if (distance > reach) return 0.0;
        Box box = entity.getBoundingBox().offset(offset);
        double exposure = exposure(center, box, entity, false, null, base, Blocks.OBSIDIAN.getDefaultState());
        double impact = (1.0 - distance / reach) * exposure;
        double damage = (impact * impact + impact) / 2.0 * 7.0 * reach + 1.0;
        damage = resistance(entity, difficulty(damage));
        DamageSource source = mc.world.getDamageSources().explosion(null);
        damage = net.minecraft.entity.DamageUtil.getDamageLeft(entity, (float)damage, source, entity.getArmor(),
            (float)entity.getAttributeInstance(EntityAttributes.ARMOR_TOUGHNESS).getValue());
        damage = protection(entity, damage, source);
        return damage < 0.0 ? 0.0 : damage;
    }

    private static double difficulty(double damage) {
        return switch (mc.world.getDifficulty()) {
            case PEACEFUL -> 0.0;
            case EASY -> Math.min(damage / 2.0 + 1.0, damage);
            case HARD -> damage * 3.0 / 2.0;
            default -> damage;
        };
    }
    private static double resistance(LivingEntity entity, double damage) {
        var effect = entity.getStatusEffect(StatusEffects.RESISTANCE);
        if (effect != null) damage *= 1.0 - (effect.getAmplifier() + 1) * 0.2;
        return damage < 0.0 ? 0.0 : damage;
    }
    private static double protection(LivingEntity entity, double damage, DamageSource source) {
        if (source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)) return damage;
        int total = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var stack = entity.getEquippedStack(slot);
            total += Math.max(0, Inv.level(stack, Enchantments.PROTECTION));
            if (source.isIn(DamageTypeTags.IS_FIRE)) total += 2 * Inv.level(stack, Enchantments.FIRE_PROTECTION);
            if (source.isIn(DamageTypeTags.IS_EXPLOSION)) total += 2 * Inv.level(stack, Enchantments.BLAST_PROTECTION);
            if (source.isIn(DamageTypeTags.IS_PROJECTILE)) total += 2 * Inv.level(stack, Enchantments.PROJECTILE_PROTECTION);
            if (source.isIn(DamageTypeTags.IS_FALL)) total += 3 * Inv.level(stack, Enchantments.FEATHER_FALLING);
        }
        return net.minecraft.entity.DamageUtil.getInflictedDamage((float)damage, total);
    }

    /**
     * Whether a raised shield takes a blast from center when its holder stands at this place: the front half of it, seen
     * from where the head looks. One from behind goes through whole. A bit past the side still counts as covered, because
     * the holder goes on turning until the blast.
     */
    public static boolean shielded(LivingEntity entity, Vec3d at, Vec3d center) {
        if (!entity.isUsingItem() || !entity.getActiveItem().contains(net.minecraft.component.DataComponentTypes.BLOCKS_ATTACKS)) return false;
        Vec3d from = new Vec3d(center.x - at.x, 0.0, center.z - at.z);
        return from.lengthSquared() < 1.0E-6 || from.normalize().dotProduct(Vec3d.fromPolar(0.0F, entity.getHeadYaw())) > -0.15;
    }

    /** Fraction of the entity box visible from the explosion (vanilla grid sampling with block overrides). */
    public static double exposure(Vec3d center, Entity entity, boolean ignoreTerrain, BlockPos air, BlockPos placeAt, BlockState placeState) {
        return exposure(center, entity.getBoundingBox(), entity, ignoreTerrain, air, placeAt, placeState);
    }
    public static double exposure(Vec3d center, Box box, Entity entity, boolean ignoreTerrain, BlockPos air, BlockPos placeAt, BlockState placeState) {
        double stepX = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0), stepY = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0), stepZ = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
        double offsetX = (1.0 - Math.floor(1.0 / stepX) * stepX) / 2.0, offsetZ = (1.0 - Math.floor(1.0 / stepZ) * stepZ) / 2.0;
        if (stepX < 0.0 || stepY < 0.0 || stepZ < 0.0) return 0.0;
        int visible = 0, total = 0;
        for (double x = 0.0; x <= 1.0; x += stepX) for (double y = 0.0; y <= 1.0; y += stepY) for (double z = 0.0; z <= 1.0; z += stepZ) {
            Vec3d point = new Vec3d(MathHelper.lerp(x, box.minX, box.maxX) + offsetX, MathHelper.lerp(y, box.minY, box.maxY), MathHelper.lerp(z, box.minZ, box.maxZ) + offsetZ);
            var context = new RaycastContext(point, center, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, entity);
            if (raycast(context, ignoreTerrain, air, placeAt, placeState).getType() == HitResult.Type.MISS) visible++;
            total++;
        }
        return (double)visible / total;
    }
    private static BlockHitResult raycast(RaycastContext context, boolean ignoreTerrain, BlockPos air, BlockPos placeAt, BlockState placeState) {
        return BlockView.raycast(context.getStart(), context.getEnd(), context, (ctx, pos) -> {
            BlockState state;
            if (air != null && pos.equals(air)) state = Blocks.AIR.getDefaultState();
            else if (placeAt != null && pos.equals(placeAt)) state = placeState;
            else {
                state = mc.world.getBlockState(pos);
                if (ignoreTerrain && state.getBlock().getBlastResistance() < 600.0F) state = Blocks.AIR.getDefaultState();
            }
            VoxelShape shape = ctx.getBlockShape(state, mc.world, pos);
            return mc.world.raycastBlock(ctx.getStart(), ctx.getEnd(), pos, shape, state);
        }, ctx -> {
            Vec3d back = ctx.getStart().subtract(ctx.getEnd());
            return BlockHitResult.createMissed(ctx.getEnd(), Direction.getFacing(back.x, back.y, back.z), BlockPos.ofFloored(ctx.getEnd()));
        });
    }
}
