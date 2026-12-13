package dev.koth.simon.utils;

import dev.koth.combat.Targets;
import dev.koth.simon.rotation.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/** chat-v4 gg.simon.utils.RotationUtil (the methods SilentAura, AutoMace and the comparators use). */
public final class RotationUtil {
   private RotationUtil() {
   }

   private static ClientPlayerEntity player() {
      return MinecraftClient.getInstance().player;
   }

   /** Horizontal angle between entity's yaw and the direction to entity2, 0..180. */
   public static int a(Entity entity, Entity entity2) {
      double d = 0.0;
      double d2 = entity2.getX() - entity.getX();
      double d3 = entity2.getZ() - entity.getZ();
      if (d3 > 0.0 && d2 > 0.0) {
         d = Math.toDegrees(-Math.atan(d2 / d3));
      } else if (d3 > 0.0 && d2 < 0.0) {
         d = Math.toDegrees(-Math.atan(d2 / d3));
      } else if (d3 < 0.0 && d2 > 0.0) {
         d = -90.0 + Math.toDegrees(Math.atan(d3 / d2));
      } else if (d3 < 0.0 && d2 < 0.0) {
         d = 90.0 + Math.toDegrees(Math.atan(d3 / d2));
      }

      int n = (int)(Math.abs(d - entity.getYaw()) % 360.0);
      return n > 180 ? 360 - n : n;
   }

   /** Distance from the point the managed yaw looks at (at the entity's distance) to the entity, horizontally. */
   public static double L(Entity entity) {
      ClientPlayerEntity entityPlayerSP = player();
      double d = entityPlayerSP.distanceTo(entity);
      double d2 = RotationManager.INSTANCE.getManagedYaw();
      double d3 = Math.cos(Math.toRadians(d2 + 90.0)) * d;
      double d4 = Math.sin(Math.toRadians(d2 + 90.0)) * d;
      double d5 = entityPlayerSP.getX() + d3;
      double d6 = entityPlayerSP.getZ() + d4;
      return y(d5, 0.0, d6, entity.getX(), 0.0, entity.getZ());
   }

   /** Pitch from the entity's feet position to a point (chat-v4 h). */
   public static double h(Entity entity, double d, double d2, double d3) {
      double d4 = entity.getX() - d;
      double d5 = entity.getZ() - d3;
      // chat-v4 ForgeVersion.MC_1_7_10.Y() (version > 1.7.10, true on 1.21.11): boundingBox.minY + 1.6 - d2
      double d6 = entity.getBoundingBox().minY + 1.6 - d2;
      double d7 = MathUtil.sqrt(d4 * d4 + d5 * d5);
      return Math.atan2(d6, d7) * 180.0 / Math.PI;
   }

   /** Closest point on a box to the entity's eyes (chat-v4 T). */
   public static Vec3d T(LivingEntity entityLivingBase, Box axisAlignedBB, double d, double d2, double d3) {
      double d4 = axisAlignedBB.minX + d;
      double d5 = axisAlignedBB.minY + d2;
      double d6 = axisAlignedBB.minZ + d3;
      double d7 = axisAlignedBB.maxX + d;
      double d8 = axisAlignedBB.maxY + d2;
      double d9 = axisAlignedBB.maxZ + d3;
      double d10 = entityLivingBase.getX();
      // chat-v4 O(0.0F) = getEyePosition(0): previous-tick position + eye height
      double d11 = entityLivingBase.getCameraPosVec(0.0F).getY();
      double d12 = entityLivingBase.getZ();
      double d13 = k(d10, d4, d7);
      double d14 = k(d11, d5, d8);
      double d15 = k(d12, d6, d9);
      if (d13 == d10) {
         d13 = d10 + 0.01;
      }

      if (d15 == d12) {
         d15 = d12 + 0.01;
      }

      return new Vec3d(d13, d14, d15);
   }

   public static double k(double d, double d2, double d3) {
      if (d < d3 && d > d2) {
         return d;
      } else if (d > d3) {
         return d3;
      } else {
         return d < d2 ? d2 : d;
      }
   }

   /** Falling for a mace smash: moving down, fall distance over 1.5, not gliding. */
   public static boolean u(Entity entity) {
      // chat-v4 N() - W(): posY - lastTickPosY (Yarn lastRenderY)
      double d = entity.getY() - entity.lastRenderY;
      boolean bl = d < 0.0;
      boolean bl2 = entity instanceof LivingEntity living && living.isGliding();
      return bl && entity.fallDistance > 1.5F && !bl2;
   }

   public static float f(PlayerEntity player, Hand hand) {
      ItemStack itemStack;
      if (hand != null && !(itemStack = player.getStackInHand(hand)).isEmpty()) {
         // chat-v4 EntityLivingBase.d(hand): activeItemStackUseCount when getActiveHand() is this hand, else 0
         float f = player.getActiveHand() == hand ? player.getItemUseTimeLeft() : 0;
         int n = itemStack.getMaxUseTime(player);
         if (f > 0.0F) {
            return n - f;
         }
      }

      return 0.0F;
   }

   /** chat-v4 k(EntityLivingBase): invisible with nothing held (players: and no armor slot stack). */
   public static boolean k(LivingEntity entityLivingBase) {
      if (entityLivingBase == null) {
         return false;
      } else if (entityLivingBase instanceof PlayerEntity entityPlayer) {
         boolean bl = false;

         // chat-v4 ItemStack.isNull() is isEmpty() on 1.21.11
         for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
               ItemStack itemStack = entityPlayer.getEquippedStack(slot);
               if (!itemStack.isEmpty()) {
                  bl = true;
               }
            }
         }

         return entityLivingBase.isInvisible() && entityLivingBase.getMainHandStack().isEmpty() && !bl;
      } else {
         return entityLivingBase.isInvisible() && entityLivingBase.getMainHandStack().isEmpty();
      }
   }

   /** chat-v4 b(EntityLivingBase): a player with nothing held and no armor (item id 0 = air). */
   public static boolean b$src$Z$reqs95(LivingEntity entityLivingBase) {
      if (!(entityLivingBase instanceof PlayerEntity entityPlayer)) {
         return false;
      } else {
         boolean bl = false;

         for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
               ItemStack itemStack = entityPlayer.getEquippedStack(slot);
               if (itemStack != null && Registries.ITEM.getRawId(itemStack.getItem()) != 0) {
                  bl = true;
               }
            }
         }

         return entityLivingBase.getMainHandStack().isEmpty() && !bl;
      }
   }

   public static boolean isBlockingShield(PlayerEntity player) {
      Hand hand = q(player);
      return hand != null && f(player, hand) > 0.0F;
   }

   @Nullable
   public static Hand q(PlayerEntity player) {
      ItemStack itemStack = player.getStackInHand(Hand.MAIN_HAND);
      if (!itemStack.isEmpty() && itemStack.getItem() instanceof ShieldItem) {
         return Hand.MAIN_HAND;
      } else {
         ItemStack itemStack2 = player.getStackInHand(Hand.OFF_HAND);
         return !itemStack2.isEmpty() && itemStack2.getItem() instanceof ShieldItem ? Hand.OFF_HAND : null;
      }
   }

   /** First other player within distance d and angle d2 of entity's yaw (chat-v4 m). */
   @Nullable
   public static PlayerEntity m(Entity entity, double d, double d2, boolean bl) {
      for (PlayerEntity other : MinecraftClient.getInstance().world.getPlayers()) {
         // chat-v4: world player list entries that are EntityOtherPlayerMP
         if (other instanceof net.minecraft.client.network.OtherClientPlayerEntity
            && other != entity
            && (!bl || !Targets.friend(other))
            && !(other.distanceTo(entity) >= d)
            && a(entity, other) < d2) {
            return other;
         }
      }

      return null;
   }

   public static double y(double d, double d2, double d3, double d4, double d5, double d6) {
      double d7 = d - d4;
      double d8 = d2 - d5;
      double d9 = d3 - d6;
      return MathUtil.sqrt(d7 * d7 + d8 * d8 + d9 * d9);
   }
}
