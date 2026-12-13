package dev.koth.simon.utils;

import java.util.Comparator;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;

/** chat-v4 gg.simon.utils.EntityArmorValueComparator (SilentAura "Threat": held weapon score, x Strength). */
public class EntityArmorValueComparator implements Comparator<Entity> {
   public int compare(Entity firstEntity, Entity secondEntity) {
      return this.compareByArmorValue(firstEntity, secondEntity);
   }

   public int compareByArmorValue(Entity firstEntity, Entity secondEntity) {
      if (firstEntity instanceof PlayerEntity && secondEntity instanceof PlayerEntity) {
         return Float.compare(this.calculateArmorValue(firstEntity), this.calculateArmorValue(secondEntity));
      } else {
         Entity player = MinecraftClient.getInstance().player;
         return Float.compare(player.distanceTo(firstEntity), player.distanceTo(secondEntity));
      }
   }

   private float calculateArmorValue(Entity entity) {
      float armorValue = 0.0F;
      PlayerEntity player = (PlayerEntity)entity;
      if (!player.getMainHandStack().isEmpty()) {
         armorValue += ItemStackScoreUtil.weaponScore(player.getMainHandStack());
         StatusEffectInstance potionEffect;
         if (player.hasStatusEffect(StatusEffects.STRENGTH) && (potionEffect = player.getStatusEffect(StatusEffects.STRENGTH)).getDuration() > 0) {
            armorValue = (float)(armorValue * (1.375 * potionEffect.getAmplifier()));
         }
      }

      return armorValue;
   }
}
