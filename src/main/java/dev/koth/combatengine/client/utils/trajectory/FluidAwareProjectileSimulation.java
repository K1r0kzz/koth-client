package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public class FluidAwareProjectileSimulation extends ProjectileSimulation {
   private static final double GRAVITY = 0.03;
   private static final float AIR_DRAG = 0.99F;
   private static final float WATER_DRAG = 0.8F;
   private int simulatedTicks;

   public FluidAwareProjectileSimulation(Vec3d position, Vec3d velocity) {
      this(position, velocity, MinecraftClient.getInstance().player);
   }

   public FluidAwareProjectileSimulation(Vec3d position, Vec3d velocity, Entity source) {
      super(position, velocity, source);
   }

   @Override
   public void step() {
      if (!this.stopped && MinecraftClient.getInstance().world != null) {
         this.velocity = this.velocity.subtract(0.0, 0.03, 0.0);
         this.velocity = this.velocity.multiply(this.isSubmergedInWater() ? 0.8F : 0.99F);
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

   private boolean isSubmergedInWater() {
      BlockPos block = BlockPos.ofFloored(this.position);
      FluidState fluid = MinecraftClient.getInstance().world.getFluidState(block);
      return fluid.isIn(FluidTags.WATER) && this.position.y - (block.getY() + fluid.getHeight(MinecraftClient.getInstance().world, block)) < 0.0;
   }
}
