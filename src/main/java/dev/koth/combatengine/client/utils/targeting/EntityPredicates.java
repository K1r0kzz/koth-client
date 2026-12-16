package dev.koth.combatengine.client.utils.targeting;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.handlers.BlockingTicksTracker;
import dev.koth.combatengine.client.handlers.LatencyTracker;
import dev.koth.combatengine.client.modules.internals.Targets;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BlocksAttacksComponent;
import net.minecraft.component.type.BlocksAttacksComponent.DamageReduction;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.SlimeEntity;
import net.minecraft.entity.mob.ZombifiedPiglinEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.UseAction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class EntityPredicates {
   private static final int LATENCY_GRACE_MILLIS = 25;
   private static final int MILLIS_PER_TICK = 50;

   public static boolean isUsingBlockingItem(PlayerEntity player) {
      if (player != null && player.isUsingItem()) {
         ItemStack activeItem = player.getActiveItem();
         return activeItem.isEmpty() ? false : activeItem.getItem().getUseAction(activeItem) == UseAction.BLOCK;
      } else {
         return false;
      }
   }

   public static boolean isBlocking(PlayerEntity player) {
      if (player == null) {
         return false;
      } else if (Targets.usesVanillaShieldDetection()) {
         return player.isBlocking();
      } else {
         int requiredTicks = Targets.shieldTicks.getValue();
         if (Targets.pingCompensation.getValue()) {
            requiredTicks -= Math.max(0, LatencyTracker.milliseconds() - 25) / 50;
         }

         return BlockingTicksTracker.ticksBlocking(player) >= Math.max(requiredTicks, 1);
      }
   }

   public static boolean isOutsideBlockingArc(PlayerEntity player) {
      if (MinecraftAccess.CLIENT.player != null && player != null) {
         Vec3d localPosition = MinecraftAccess.CLIENT.player.getEntityPos();
         Vec3d playerPosition = player.getEntityPos();
         Vec3d direction = localPosition.subtract(playerPosition);
         direction = new Vec3d(direction.x, 0.0, direction.z);
         if (direction.lengthSquared() == 0.0) {
            return false;
         } else {
            direction = direction.normalize();
            Vec3d facing = player.getRotationVector(0.0F, player.getHeadYaw());
            double angle = Math.acos(MathHelper.clamp(direction.dotProduct(facing), -1.0, 1.0));
            BlocksAttacksComponent blocking = (BlocksAttacksComponent)player.getActiveItem().get(DataComponentTypes.BLOCKS_ATTACKS);
            if (blocking == null) {
               ItemStack heldItem = player.getStackInHand(player.getActiveHand());
               blocking = (BlocksAttacksComponent)heldItem.get(DataComponentTypes.BLOCKS_ATTACKS);
            }

            double maximumAngleDegrees = 90.0;
            if (blocking != null && !blocking.damageReductions().isEmpty()) {
               maximumAngleDegrees = 0.0;

               for (DamageReduction reduction : blocking.damageReductions()) {
                  maximumAngleDegrees = Math.max(maximumAngleDegrees, (double)reduction.horizontalBlockingAngle());
               }
            }

            return angle > (Math.PI / 180.0) * maximumAngleDegrees;
         }
      } else {
         return false;
      }
   }

   public static PlayerEntity nearestPlayer() {
      if (MinecraftAccess.CLIENT.player != null && MinecraftAccess.CLIENT.world != null) {
         PlayerEntity nearest = null;
         double nearestSquaredDistance = Double.MAX_VALUE;

         for (PlayerEntity player : MinecraftAccess.CLIENT.world.getPlayers()) {
            if (player != MinecraftAccess.CLIENT.player && !player.isDead() && !player.isSpectator()) {
               double squaredDistance = MinecraftAccess.CLIENT.player.squaredDistanceTo(player);
               if (squaredDistance < nearestSquaredDistance) {
                  nearestSquaredDistance = squaredDistance;
                  nearest = player;
               }
            }
         }

         return nearest;
      } else {
         return null;
      }
   }

   public static LivingEntity nearestLivingEntity(int range) {
      if (MinecraftAccess.CLIENT.player != null && MinecraftAccess.CLIENT.world != null) {
         LivingEntity nearest = null;
         double nearestSquaredDistance = Double.MAX_VALUE;
         Box searchBox = MinecraftAccess.CLIENT.player.getBoundingBox().expand(range);

         for (LivingEntity entity : MinecraftAccess.CLIENT.world.getEntitiesByClass(LivingEntity.class, searchBox, EntityPredicates::isLivingCandidate)) {
            double squaredDistance = MinecraftAccess.CLIENT.player.squaredDistanceTo(entity);
            if (squaredDistance < nearestSquaredDistance) {
               nearestSquaredDistance = squaredDistance;
               nearest = entity;
            }
         }

         return nearest;
      } else {
         return null;
      }
   }

   private static boolean isLivingCandidate(LivingEntity entity) {
      return entity != MinecraftAccess.CLIENT.player && !entity.isDead();
   }

   public static double verticalDifference(PlayerEntity player) {
      return MinecraftAccess.CLIENT.player != null && player != null ? MinecraftAccess.CLIENT.player.getY() - player.getY() : 0.0;
   }

   public static double horizontalDistance(PlayerEntity player) {
      if (MinecraftAccess.CLIENT.player != null && player != null) {
         double x = MinecraftAccess.CLIENT.player.getX() - player.getX();
         double z = MinecraftAccess.CLIENT.player.getZ() - player.getZ();
         return Math.sqrt(x * x + z * z);
      } else {
         return 0.0;
      }
   }

   public static double distanceTo(PlayerEntity player) {
      if (MinecraftAccess.CLIENT.player != null && player != null) {
         double x = MinecraftAccess.CLIENT.player.getX() - player.getX();
         double y = MinecraftAccess.CLIENT.player.getY() - player.getY();
         double z = MinecraftAccess.CLIENT.player.getZ() - player.getZ();
         return Math.sqrt(x * x + y * y + z * z);
      } else {
         return 0.0;
      }
   }

   public static double heightAboveGround() {
      if (MinecraftAccess.CLIENT.player != null && MinecraftAccess.CLIENT.world != null) {
         double playerY = MinecraftAccess.CLIENT.player.getY();

         for (int y = (int)Math.floor(playerY); y >= 0; y--) {
            if (!MinecraftAccess.CLIENT.world.getBlockState(MinecraftAccess.CLIENT.player.getBlockPos().withY(y)).isAir()) {
               return playerY - y - 1.0;
            }
         }

         return playerY;
      } else {
         return 0.0;
      }
   }

   public static boolean isPlayer(Entity entity) {
      return entity instanceof PlayerEntity;
   }

   public static boolean isHostile(Entity entity) {
      if (entity instanceof HostileEntity) {
         return !(entity instanceof ZombifiedPiglinEntity piglin && !piglin.isAttacking());
      } else {
         return entity instanceof SlimeEntity slime && slime.isSmall()
            ? false
            : entity instanceof Monster || entity instanceof MobEntity mob && mob.isAttacking();
      }
   }

   public static boolean isPassive(Entity entity) {
      return entity instanceof PassiveEntity;
   }

   public static boolean isNeutral(Entity entity) {
      return entity instanceof MobEntity && !isHostile(entity) && !isPassive(entity);
   }

   public static boolean isUnarmored(LivingEntity entity) {
      if (entity == null) {
         return false;
      } else {
         ItemStack chest = entity.getEquippedStack(EquipmentSlot.CHEST);
         if (!entity.getEquippedStack(EquipmentSlot.HEAD).isEmpty()) {
            return false;
         } else {
            return !chest.isEmpty() && chest.getItem() != Items.ELYTRA
               ? false
               : entity.getEquippedStack(EquipmentSlot.LEGS).isEmpty() && entity.getEquippedStack(EquipmentSlot.FEET).isEmpty();
         }
      }
   }
}
