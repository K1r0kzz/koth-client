package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public class BlockImpactProjectileSimulation extends ProjectileSimulation {
   private static final double GRAVITY = 0.05;
   private static final float AIR_DRAG = 0.99F;
   private static final float FLUID_DRAG = 0.6F;
   private int age;
   private BlockHitResult blockImpact;

   public BlockImpactProjectileSimulation(Vec3d position, Vec3d velocity) {
      this(position, velocity, null);
   }

   public BlockImpactProjectileSimulation(Vec3d position, Vec3d velocity, Entity source) {
      super(position, velocity, source);
      this.age = source == null ? 0 : source.age;
   }

   @Override
   public void step() {
      if (!this.stopped && MinecraftClient.getInstance().world != null) {
         this.age++;
         boolean inFluid = !MinecraftClient.getInstance().world.getFluidState(BlockPos.ofFloored(this.position)).isEmpty();
         Vec3d end = this.position.add(this.velocity);
         this.updateLeftOwner(end);
         BlockHitResult blockHit = this.raycastBlocks(this.position, end, this.collisionSource());
         EntityHitResult entityHit = this.collideEntities(end, Math.max(0.0F, Math.min(0.3F, (this.age - 2) / 20.0F)));
         if (this.entityHitComesFirst(blockHit, entityHit)) {
            this.stopAt(entityHit.getPos());
         } else if (blockHit.getType() != Type.MISS) {
            this.position = blockHit.getPos();
            this.blockImpact = blockHit;
            this.stopped = true;
         } else {
            this.position = end;
            this.velocity = this.velocity.multiply(inFluid ? 0.6F : 0.99F);
            this.velocity = this.velocity.subtract(0.0, 0.05, 0.0);
         }
      }
   }

   @Override
   protected boolean canHit(Entity candidate) {
      return candidate.canBeHitByProjectile() && this.canDamagePlayer(candidate) && this.canHitOwner(candidate);
   }

   public void advance(int maxSteps) {
      for (int tick = 0; tick < maxSteps && !this.stopped; tick++) {
         this.step();
      }
   }

   public BlockHitResult findBlockHit(int maxSteps) {
      this.advance(maxSteps);
      return this.blockImpact;
   }

   public BlockHitResult getBlockImpact() {
      return this.blockImpact;
   }
}
