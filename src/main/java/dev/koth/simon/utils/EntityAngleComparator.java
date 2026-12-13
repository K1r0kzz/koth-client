package dev.koth.simon.utils;

import java.util.Comparator;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;

/** chat-v4 gg.simon.utils.EntityAngleComparator. */
public class EntityAngleComparator implements Comparator<Entity> {
   public int compare(Entity firstEntity, Entity secondEntity) {
      return this.compareByAngle(firstEntity, secondEntity);
   }

   public int compareByAngle(Entity firstEntity, Entity secondEntity) {
      Entity player = MinecraftClient.getInstance().player;
      return Integer.compare(RotationUtil.a(player, firstEntity), RotationUtil.a(player, secondEntity));
   }
}
