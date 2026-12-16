package dev.koth.combatengine.client.utils.targeting;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.mixin.accessor.ClientPlayerInteractionManagerAccessor;
import dev.koth.combatengine.client.mixin.accessor.LivingEntityAccessor;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PiercingWeaponComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;

public final class WeaponAttributes implements MinecraftAccess {
   private static int lastSwingTick = -1;

   private WeaponAttributes() {
   }

   public static void recordSwingTick(PlayerEntity player) {
      if (player != null) {
         lastSwingTick = player.age;
      }
   }

   public static double remainingCooldownSeconds(PlayerEntity player, ItemStack stack, float tickDelta) {
      float delayTicks = projectedAttackDelayTicks(player, stack);
      if (delayTicks <= 0.0F) {
         return 0.0;
      } else {
         float remainingTicks = delayTicks - (elapsedCooldownTicks(player) + tickDelta);
         return Math.max(0.0, remainingTicks / 20.0);
      }
   }

   private static int elapsedCooldownTicks(PlayerEntity player) {
      if (player == null) {
         return 0;
      } else {
         int ticksSinceEquipping = ((LivingEntityAccessor)player).getTicksSinceHandEquipping();
         return lastSwingTick >= 0 && lastSwingTick <= player.age ? Math.min(ticksSinceEquipping, player.age - lastSwingTick) : ticksSinceEquipping;
      }
   }

   private static float projectedAttackDelayTicks(PlayerEntity player, ItemStack stack) {
      if (player != null && stack != null && !stack.isEmpty()) {
         EntityAttributeInstance attackSpeed = player.getAttributeInstance(EntityAttributes.ATTACK_SPEED);
         if (attackSpeed == null) {
            return player.getAttackCooldownProgressPerTick();
         } else {
            double[] additive = new double[]{0.0};
            double[] baseMultiplier = new double[]{0.0};
            double[] totalMultiplier = new double[]{1.0};

            for (EntityAttributeModifier modifier : attackSpeed.getModifiers()) {
               if (!modifier.idMatches(Item.BASE_ATTACK_SPEED_MODIFIER_ID)) {
                  accumulateModifier(modifier, additive, baseMultiplier, totalMultiplier);
               }
            }

            stack.applyAttributeModifiers(EquipmentSlot.MAINHAND, (attribute, modifierx) -> {
               if (attribute.equals(EntityAttributes.ATTACK_SPEED)) {
                  accumulateModifier(modifierx, additive, baseMultiplier, totalMultiplier);
               }
            });
            double projectedSpeed = (attackSpeed.getBaseValue() + additive[0]) * (1.0 + baseMultiplier[0]) * totalMultiplier[0];
            projectedSpeed = ((EntityAttribute)EntityAttributes.ATTACK_SPEED.value()).clamp(projectedSpeed);
            return projectedSpeed <= 0.0 ? 0.0F : (float)(20.0 / projectedSpeed);
         }
      } else {
         return 0.0F;
      }
   }

   private static void accumulateModifier(EntityAttributeModifier modifier, double[] additive, double[] baseMultiplier, double[] totalMultiplier) {
      switch (modifier.operation()) {
         case ADD_VALUE:
            additive[0] += modifier.value();
            break;
         case ADD_MULTIPLIED_BASE:
            baseMultiplier[0] += modifier.value();
            break;
         case ADD_MULTIPLIED_TOTAL:
            totalMultiplier[0] *= 1.0 + modifier.value();
      }
   }

   public static void performPiercingAttack() {
      if (CLIENT.player != null && CLIENT.interactionManager != null) {
         PiercingWeaponComponent weapon = (PiercingWeaponComponent)CLIENT.player.getMainHandStack().get(DataComponentTypes.PIERCING_WEAPON);
         if (weapon != null) {
            ((ClientPlayerInteractionManagerAccessor)CLIENT.interactionManager).invokeAttackWithPiercingWeapon(weapon);
            CLIENT.player.swingHand(Hand.MAIN_HAND);
         }
      }
   }
}
