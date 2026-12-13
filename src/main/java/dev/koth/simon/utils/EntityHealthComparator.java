package dev.koth.simon.utils;

import java.util.Comparator;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** chat-v4 gg.simon.utils.EntityHealthComparator. */
public class EntityHealthComparator implements Comparator<Entity> {
   private float getHealth(Entity entity) {
      return entity instanceof LivingEntity living ? living.getHealth() : 0.0F;
   }

   public int compare(Entity entity, Entity entity2) {
      return Float.compare(this.getHealth(entity), this.getHealth(entity2));
   }
}
