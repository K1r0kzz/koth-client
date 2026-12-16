/*
 * Decompiled with CFR 0.2.2 (FabricMC 7c48b8c4).
 */
package dev.koth.engine.inventory;

import dev.koth.engine.categories.combat.SilentAim;
import dev.koth.engine.inventory.FlagInventoryUtils;
import dev.koth.engine.utils.EntityDamageUtils;
import dev.koth.engine.world.MathClampUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttackRangeComponent;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

public final class EntityPlayerUtilsGliding {
    private static ClientPlayerEntity player;
    private static final MinecraftClient entityPlayerMinecraftClient;
    private static double y;

    public static void updatePlayer() {
        player = null;
        y = Double.NaN;
    }

    public static int getSpaceInstance(int spaceValue) {
        ClientPlayerEntity player = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        if (player != null && EntityPlayerUtilsGliding.entityPlayerMinecraftClient.world != null && !player.isOnGround()) {
            Vec3d velocity = player.getVelocity();
            double[] spaceValues = FlagInventoryUtils.getAmounts(velocity.y, player.getFinalGravity(), spaceValue);
            Box boundingBox = player.getBoundingBox();
            double spaceValue2 = 0.0;
            double spaceValue3 = 0.0;
            double spaceValue4 = 0.0;
            for (int i = 0; i < spaceValues.length; ++i) {
                Box stretch;
                double spaceValue7;
                double spaceFactor = i + 1;
                double spaceValue5 = velocity.x * spaceFactor;
                double spaceValue6 = velocity.z * spaceFactor;
                if (EntityPlayerUtilsGliding.entityPlayerMinecraftClient.world.isSpaceEmpty((Entity)player, boundingBox.offset(spaceValue5, spaceValue4, spaceValue6))) {
                    spaceValue2 = spaceValue5;
                    spaceValue3 = spaceValue6;
                }
                if ((spaceValue7 = spaceValues[i] - spaceValue4) < 0.0 && (!EntityPlayerUtilsGliding.entityPlayerMinecraftClient.world.isSpaceEmpty((Entity)player, stretch = boundingBox.offset(spaceValue2, spaceValue4, spaceValue3).stretch(0.0, spaceValue7, 0.0)) || EntityPlayerUtilsGliding.entityPlayerMinecraftClient.world.containsFluid(stretch))) {
                    return i;
                }
                spaceValue4 = spaceValues[i];
            }
            return spaceValues.length;
        }
        return 0;
    }

    public static boolean canFlag(Entity entity, int entityPlayerValue) {
        return FlagInventoryUtils.canFlag(EntityPlayerUtilsGliding.getSpaceInstance(4), EntityPlayerUtilsGliding.canTargetingMin(entity), entityPlayerValue);
    }

    public static void updateGlidingVehicle() {
        ClientPlayerEntity player2 = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        if (player2 != player) {
            player = player2;
            y = Double.NaN;
        }
        if (player2 != null && (player2.isOnGround() || player2.fallDistance <= 0.0 || player2.isTouchingWater() || player2.hasVehicle() || player2.isGliding())) {
            y = Double.NaN;
        }
    }

    public static Vec3d getRotationVector() {
        ClientPlayerEntity player = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        if (MathClampUtils.isClampActive()) {
            return MathClampUtils.getCosSin(MathClampUtils.getYaw(), MathClampUtils.getClamp());
        }
        return player == null ? Vec3d.ZERO : player.getRotationVector();
    }

    private EntityPlayerUtilsGliding() {
    }

    public static boolean isGlidingGround() {
        ClientPlayerEntity player = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        if (player != null && !player.isOnGround()) {
            if (!FlagInventoryUtils.canFlag(EntityPlayerUtilsGliding.getPlayerFall(), player.isGliding(), 1.5)) {
                return false;
            }
            y = player.getY();
            return true;
        }
        return false;
    }

    private static double getReductionsStream(BlocksAttacksComponent blocksAttacksComponent, RegistryKey<DamageType> registryKey) {
        double reductionsStreamBound = -1.0;
        for (BlocksAttacksComponent.DamageReduction damageReduction : blocksAttacksComponent.damageReductions()) {
            if (damageReduction.base() <= 0.0f && damageReduction.factor() <= 0.0f || damageReduction.type().isPresent() && ((RegistryEntryList)damageReduction.type().get()).stream().noneMatch(registryEntry -> ((net.minecraft.registry.entry.RegistryEntry)registryEntry).matchesKey(registryKey))) continue;
            reductionsStreamBound = Math.max(reductionsStreamBound, (double)damageReduction.horizontalBlockingAngle());
        }
        return reductionsStreamBound < 0.0 ? Double.NaN : FlagInventoryUtils.getCos(reductionsStreamBound);
    }

    public static boolean canGlidingGround(double glidingGroundValue) {
        ClientPlayerEntity player = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        return player != null && !player.isOnGround() ? FlagInventoryUtils.canFlag(EntityPlayerUtilsGliding.getPlayerFall(), player.isGliding(), glidingGroundValue) : false;
    }

    public static boolean canVectorRotation(Entity entity, ItemStack stack) {
        ClientPlayerEntity player = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        if (player == null || entity == null) {
            return false;
        }
        return entity == SilentAim.getLockedHitTarget() ? true : EntityPlayerUtilsGliding.canRangeTargeting(player, entity, stack, player.getRotationVector());
    }

    public static boolean canDelayHead(Entity entity, Vec3d vec, RegistryKey<DamageType> registryKey) {
        LivingEntity livingEntity;
        ClientPlayerEntity player = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        if (player == null || vec == null || !(entity instanceof LivingEntity) || (livingEntity = (LivingEntity)entity) == player) {
            return false;
        }
        if (!livingEntity.isUsingItem()) {
            return false;
        }
        BlocksAttacksComponent activeitem = (BlocksAttacksComponent)livingEntity.getActiveItem().get(DataComponentTypes.BLOCKS_ATTACKS);
        if (activeitem == null) {
            return false;
        }
        double reductionsStream = EntityPlayerUtilsGliding.getReductionsStream(activeitem, registryKey);
        if (Double.isNaN(reductionsStream)) {
            return false;
        }
        int delayHeadValue = FlagInventoryUtils.getValue(EntityDamageUtils.getCachedHurtTimeLimit());
        if (!FlagInventoryUtils.canFlag(livingEntity.getItemUseTime(), delayHeadValue, activeitem.getBlockDelayTicks())) {
            return false;
        }
        Vec3d rotationVector = livingEntity.getRotationVector(0.0f, livingEntity.getHeadYaw());
        Vec3d entityPos = livingEntity.getEntityPos();
        return FlagInventoryUtils.canFlag(rotationVector.x, rotationVector.z, vec.x - entityPos.x, vec.z - entityPos.z, reductionsStream, 0.2);
    }

    public static boolean canInstancePlayer(Entity entity, ItemStack stack) {
        ClientPlayerEntity player = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        return player != null && entity != null ? EntityPlayerUtilsGliding.canRangeTargeting(player, entity, stack, EntityPlayerUtilsGliding.getRotationVector()) : false;
    }

    public static boolean canPlayerInstance(Entity entity) {
        return EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player != null && EntityPlayerUtilsGliding.canDelayHead(entity, EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player.getEntityPos(), (RegistryKey<DamageType>)DamageTypes.PLAYER_ATTACK);
    }

    public static double getPlayerFall() {
        ClientPlayerEntity player2 = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        if (player2 == null) {
            return 0.0;
        }
        if (player2 != player) {
            player = player2;
            y = Double.NaN;
        }
        return FlagInventoryUtils.getAmount(player2.fallDistance, y, player2.getY());
    }

    public static boolean canTargetingMin(Entity entity) {
        ClientPlayerEntity player = EntityPlayerUtilsGliding.entityPlayerMinecraftClient.player;
        if (player != null && entity != null) {
            Vec3d add = player.getEyePos().add(player.getVelocity());
            Vec3d vec3d = new Vec3d(entity.getX() - entity.lastX, entity.getY() - entity.lastY, entity.getZ() - entity.lastZ);
            Box expand = entity.getBoundingBox().offset(vec3d).expand((double)entity.getTargetingMargin());
            Vec3d rotationVector = EntityPlayerUtilsGliding.getRotationVector();
            double targetingValue = FlagInventoryUtils.getAmount(add.x, add.y, add.z, rotationVector.x, rotationVector.y, rotationVector.z, expand.minX, expand.minY, expand.minZ, expand.maxX, expand.maxY, expand.maxZ);
            return !FlagInventoryUtils.canFlag(targetingValue, player.getEntityInteractionRange() - 0.25);
        }
        return true;
    }

    public static boolean isFlag() {
        return EntityPlayerUtilsGliding.canGlidingGround(1.5);
    }

    private static boolean canRangeTargeting(ClientPlayerEntity player, Entity entity, ItemStack stack, Vec3d vec) {
        Vec3d eyePos = player.getEyePos();
        Box expand = entity.getBoundingBox().expand((double)entity.getTargetingMargin());
        double rangeTargetingValue = FlagInventoryUtils.getAmount(eyePos.x, eyePos.y, eyePos.z, vec.x, vec.y, vec.z, expand.minX, expand.minY, expand.minZ, expand.maxX, expand.maxY, expand.maxZ);
        if (rangeTargetingValue == Double.POSITIVE_INFINITY) {
            return false;
        }
        AttackRangeComponent attackRangeComponent = stack != null && !stack.isEmpty() ? (AttackRangeComponent)stack.get(DataComponentTypes.ATTACK_RANGE) : null;
        return attackRangeComponent != null ? attackRangeComponent.isWithinRange((LivingEntity)player, eyePos.add(vec.normalize().multiply(rangeTargetingValue))) : FlagInventoryUtils.canFlag(rangeTargetingValue, player.getEntityInteractionRange());
    }

    static {
        entityPlayerMinecraftClient = MinecraftClient.getInstance();
        y = Double.NaN;
    }
}

