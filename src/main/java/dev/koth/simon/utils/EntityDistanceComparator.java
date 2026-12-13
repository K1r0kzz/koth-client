package dev.koth.simon.utils;

import java.util.Comparator;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;

/** chat-v4 gg.simon.utils.EntityDistanceComparator. */
public class EntityDistanceComparator implements Comparator<Entity> {
   public int compare(Entity firstEntity, Entity secondEntity) {
      return this.compareByDistance(firstEntity, secondEntity);
   }

   public int compareByDistance(Entity firstEntity, Entity secondEntity) {
      Entity player = MinecraftClient.getInstance().player;
      return Float.compare(player.distanceTo(firstEntity), player.distanceTo(secondEntity));
   }
}
