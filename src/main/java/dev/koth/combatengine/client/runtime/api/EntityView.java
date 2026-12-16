package dev.koth.combatengine.client.runtime.api;

import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;

public class EntityView {
   protected final Entity entity;

   public EntityView(Entity entity) {
      this.entity = entity;
   }

   public Vector3View getPosition() {
      return new Vector3View(this.entity.getEntityPos());
   }

   public Vector3View getEyePosition() {
      return new Vector3View(this.entity.getEyePos());
   }

   public float getYaw() {
      return this.entity.getYaw();
   }

   public float getPitch() {
      return this.entity.getPitch();
   }

   public boolean isAlive() {
      return this.entity.isAlive();
   }

   public int getId() {
      return this.entity.getId();
   }

   public int getAge() {
      return this.entity.age;
   }

   public String getName() {
      return this.entity.getName().getString();
   }

   public String getDisplayName() {
      return this.entity.getDisplayName().getString();
   }

   public String getTypeId() {
      return Registries.ENTITY_TYPE.getId(this.entity.getType()).toString();
   }

   public boolean hasCustomName() {
      return this.entity.hasCustomName();
   }

   public double distanceTo(EntityView other) {
      return Math.sqrt(this.entity.squaredDistanceTo(other.entity));
   }

   public float getWidth() {
      return this.entity.getWidth();
   }

   public float getHeight() {
      return this.entity.getHeight();
   }
}
