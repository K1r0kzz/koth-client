package dev.koth.simon.utils;

import java.util.Comparator;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;

/** chat-v4 gg.simon.utils.EntityEquipmentValueComparator (SilentAura "Armor": sum of worn armor scores). */
public class EntityEquipmentValueComparator implements Comparator<Entity> {
   private static final EquipmentSlot[] ARMOR = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};

   public int compare(Entity firstEntity, Entity secondEntity) {
      return this.compareByEquipmentValue(firstEntity, secondEntity);
   }

   public int compareByEquipmentValue(Entity firstEntity, Entity secondEntity) {
      if (firstEntity instanceof PlayerEntity && secondEntity instanceof PlayerEntity) {
         return Double.compare(this.calculateEquipmentValue(firstEntity), this.calculateEquipmentValue(secondEntity));
      } else {
         Entity player = MinecraftClient.getInstance().player;
         return Float.compare(player.distanceTo(firstEntity), player.distanceTo(secondEntity));
      }
   }

   private double calculateEquipmentValue(Entity entity) {
      double equipmentValue = 0.0;

      for (EquipmentSlot slot : ARMOR) {
         equipmentValue += ItemStackScoreUtil.L(((PlayerEntity)entity).getEquippedStack(slot));
      }

      return equipmentValue;
   }
}
