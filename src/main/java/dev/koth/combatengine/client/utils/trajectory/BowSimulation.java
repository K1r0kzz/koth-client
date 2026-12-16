package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class BowSimulation extends ProjectileSimulation {
   private static final double GRAVITY = 0.05;
   private static final float AIR_DRAG = 0.99F;
   private static final float FLUID_DRAG = 0.6F;

   public BowSimulation(PlayerEntity player, int useTicks, float tickDelta) {
      super(
         new Vec3d(
            MathHelper.lerp(tickDelta, player.lastX, player.getX()),
            MathHelper.lerp(tickDelta, player.lastY, player.getY()) + player.getStandingEyeHeight(),
            MathHelper.lerp(tickDelta, player.lastZ, player.getZ())
         ),
         launchVelocity(player.getPitch(tickDelta), player.getYaw(tickDelta), BowItem.getPullProgress(useTicks) * 3.0F),
         player
      );
      Vec3d playerVelocity = player.getVelocity();
      this.velocity = this.velocity.add(playerVelocity.x, player.isOnGround() ? 0.0 : playerVelocity.y, playerVelocity.z);
   }

   public BowSimulation(Vec3d position, float pitch, float yaw, float pullProgress) {
      super(position, launchVelocity(pitch, yaw, pullProgress * 3.0F), MinecraftClient.getInstance().player);
   }

   static Vec3d launchVelocity(float pitch, float yaw, float speed) {
      float radians = (float) (Math.PI / 180.0);
      float x = -MathHelper.sin(yaw * radians) * MathHelper.cos(pitch * radians);
      float y = -MathHelper.sin(pitch * radians);
      float z = MathHelper.cos(yaw * radians) * MathHelper.cos(pitch * radians);
      return new Vec3d(x, y, z).normalize().multiply(speed);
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

   public BlockHitResult findBlockHit(int maxSteps) {
      return this.findStoppingBlock(maxSteps);
   }
}
