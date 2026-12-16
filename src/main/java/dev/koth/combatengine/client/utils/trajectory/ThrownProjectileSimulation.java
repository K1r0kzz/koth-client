package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public class ThrownProjectileSimulation extends ProjectileSimulation {
   private static final double GRAVITY = 0.05;
   private static final float AIR_DRAG = 0.99F;
   private static final float FLUID_DRAG = 0.8F;

   public ThrownProjectileSimulation(Vec3d position, Vec3d velocity) {
      this(position, velocity, MinecraftClient.getInstance().player);
   }

   public ThrownProjectileSimulation(Vec3d position, Vec3d velocity, Entity source) {
      super(position, velocity, source);
   }

   @Override
   public void step() {
      if (!this.stopped && MinecraftClient.getInstance().world != null) {
         boolean inFluid = !MinecraftClient.getInstance().world.getFluidState(BlockPos.ofFloored(this.position)).isEmpty();
         this.velocity = this.velocity.subtract(0.0, 0.05, 0.0);
         this.velocity = this.velocity.multiply(inFluid ? 0.8F : 0.99F);
         Vec3d end = this.position.add(this.velocity);
         this.updateLeftOwner(end);
         BlockHitResult blockHit = this.raycastBlocks(this.position, end, this.collisionSource());
         EntityHitResult entityHit = this.raycastEntities(end);
         if (this.entityHitComesFirst(blockHit, entityHit)) {
            this.stopAt(entityHit.getPos());
         } else if (blockHit.getType() != Type.MISS) {
            this.stopAt(blockHit.getPos());
         } else {
            this.position = end;
         }
      }
   }

   public void advance(int maxSteps) {
      for (int tick = 0; tick < maxSteps && !this.stopped; tick++) {
         this.step();
      }
   }

   public BlockHitResult findBlockHit(int maxSteps) {
      return this.findStoppingBlock(maxSteps);
   }
}
