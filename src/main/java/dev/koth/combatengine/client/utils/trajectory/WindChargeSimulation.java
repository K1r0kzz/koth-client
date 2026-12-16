package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.projectile.AbstractWindChargeEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Vec3d;

public class WindChargeSimulation extends ProjectileSimulation {
   private int simulatedTicks;

   public WindChargeSimulation(Vec3d position, Vec3d velocity) {
      this(position, velocity, MinecraftClient.getInstance().player);
   }

   public WindChargeSimulation(Vec3d position, Vec3d velocity, Entity source) {
      super(position, velocity, source);
   }

   @Override
   public void step() {
      if (!this.stopped && MinecraftClient.getInstance().world != null) {
         Vec3d end = this.position.add(this.velocity);
         this.updateLeftOwner(end);
         BlockHitResult blockHit = this.raycastBlocks(this.position, end, this.collisionSource());
         float margin = Math.max(0.0F, Math.min(0.3F, (this.simulatedTicks - 2) / 20.0F));
         EntityHitResult entityHit = this.collideEntities(end, margin);
         this.simulatedTicks++;
         if (this.entityHitComesFirst(blockHit, entityHit)) {
            this.stopAt(entityHit.getPos());
         } else if (blockHit.getType() != Type.MISS) {
            this.stopAt(blockHit.getPos());
         } else {
            this.position = end;
         }
      }
   }

   @Override
   protected boolean canHit(Entity candidate) {
      return candidate.canBeHitByProjectile()
         && !candidate.noClip
         && !(candidate instanceof AbstractWindChargeEntity)
         && candidate.getType() != EntityType.END_CRYSTAL
         && this.canHitOwner(candidate);
   }
}
