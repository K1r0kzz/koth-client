package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class CrossbowArrowSimulation extends ProjectileSimulation {
   private static final double LAUNCH_SPEED = 3.15;
   private static final double GRAVITY = 0.05;
   private static final float AIR_DRAG = 0.99F;
   private static final float FLUID_DRAG = 0.6F;

   public CrossbowArrowSimulation(PlayerEntity player, float angleDegrees, float tickDelta) {
      super(null, null, player);
      Vec3d direction = Vec3d.fromPolar(player.getPitch(tickDelta), player.getYaw(tickDelta)).normalize();
      Vec3d axis = player.getOppositeRotationVector(tickDelta).normalize();
      Vec3d rotated = rotateAroundAxis(direction, axis, angleDegrees);
      double x = MathHelper.lerp(tickDelta, player.lastX, player.getX());
      double y = MathHelper.lerp(tickDelta, player.lastY, player.getY()) + player.getStandingEyeHeight();
      double z = MathHelper.lerp(tickDelta, player.lastZ, player.getZ());
      this.position = new Vec3d(x, y, z);
      this.velocity = rotated.multiply(3.15);
      Vec3d playerVelocity = player.getVelocity();
      this.velocity = this.velocity.add(playerVelocity.x, player.isOnGround() ? 0.0 : playerVelocity.y, playerVelocity.z);
      this.leftOwner = false;
   }

   @Override
   public void step() {
      if (!this.stopped && MinecraftClient.getInstance().world != null) {
         boolean inFluid = !MinecraftClient.getInstance().world.getFluidState(BlockPos.ofFloored(this.position)).isEmpty();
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
            this.velocity = this.velocity.multiply(inFluid ? 0.6F : 0.99F);
            this.velocity = this.velocity.subtract(0.0, 0.05, 0.0);
         }
      }
   }

   @Override
   protected boolean canHit(Entity candidate) {
      return candidate.canBeHitByProjectile() && this.canDamagePlayer(candidate) && this.canHitOwner(candidate);
   }

   private static Vec3d rotateAroundAxis(Vec3d vector, Vec3d axis, float angleDegrees) {
      if (MathHelper.approximatelyEquals(angleDegrees, 0.0F)) {
         return vector;
      } else {
         Vec3d normalizedAxis = axis.normalize();
         double radians = angleDegrees * (float) (Math.PI / 180.0);
         double cosine = Math.cos(radians);
         double sine = Math.sin(radians);
         return vector.multiply(cosine)
            .add(normalizedAxis.crossProduct(vector).multiply(sine))
            .add(normalizedAxis.multiply(normalizedAxis.dotProduct(vector) * (1.0 - cosine)));
      }
   }
}
