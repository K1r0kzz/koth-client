package dev.koth.combatengine.client.utils.targeting;

import net.minecraft.component.type.AttackRangeComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

public final class AttackRange {
   private AttackRange() {
   }

   public static AttackRangeComponent getAttackRange(LivingEntity entity, ItemStack stack) {
      return entity.getAttackRange();
   }

   public static boolean canAttack(PlayerEntity player, Entity target) {
      return player != null && target != null ? player.canAttackEntityIn(target.getBoundingBox(), 0.0) : false;
   }

   public static boolean isWithinRange(PlayerEntity player, Vec3d point) {
      return player != null && point != null ? player.getAttackRange().isWithinRange(player, point) : false;
   }

   public static double getEffectiveMaxRange(PlayerEntity player) {
      return player.getAttackRange().getEffectiveMaxRange(player);
   }
}
