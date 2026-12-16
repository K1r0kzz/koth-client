package dev.koth.combatengine.client.event.render;

import dev.koth.combatengine.client.event.Event;
import net.minecraft.entity.Entity;

public class EntityOutlineEvent extends Event {
   private final Entity entity;
   private boolean outlined;

   public EntityOutlineEvent(Entity entity, boolean outlined) {
      this.entity = entity;
      this.outlined = outlined;
   }

   public Entity getEntity() {
      return this.entity;
   }

   public boolean isOutlined() {
      return this.outlined;
   }

   public void setOutlined(boolean outlined) {
      this.outlined = outlined;
   }
}
