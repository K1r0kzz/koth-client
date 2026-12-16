package dev.koth.combatengine.client.utils.trajectory;

import dev.koth.combatengine.client.mixin.accessor.FireworkRocketEntityAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public class FireworkSimulation {
   private static final float LAUNCH_SPEED = 1.6F;
   private static final double SEARCH_EXPANSION = 1.0;
   private static final long LIFETIME_SEED_SALT = 7640891576956012809L;
   private Vec3d position;
   private Vec3d velocity;
   private final Entity source;
   private final Entity owner;
   private final boolean shotAtAngle;
   private final int lifetime;
   private int life;
   private boolean leftOwner;
   private boolean stopped;

   public FireworkSimulation(PlayerEntity player, float angleDegrees, ItemStack stack, int shotIndex, float tickDelta) {
      Vec3d direction = Vec3d.fromPolar(player.getPitch(tickDelta), player.getYaw(tickDelta)).normalize();
      Vec3d axis = player.getOppositeRotationVector(tickDelta).normalize();
      Vec3d rotated = FireworkTrajectoryMath.rotateAroundAxis(direction, axis, angleDegrees);
      double x = MathHelper.lerp(tickDelta, player.lastX, player.getX());
      double y = MathHelper.lerp(tickDelta, player.lastY, player.getY()) + player.getStandingEyeHeight() - 0.15F;
      double z = MathHelper.lerp(tickDelta, player.lastZ, player.getZ());
      this.position = new Vec3d(x, y, z);
      this.velocity = FireworkTrajectoryMath.applyDivergence(rotated, FireworkSeeds.forShot(player, stack, shotIndex)).multiply(1.6F);
      Vec3d playerVelocity = player.getVelocity();
      this.velocity = this.velocity.add(playerVelocity.x, player.isOnGround() ? 0.0 : playerVelocity.y, playerVelocity.z);
      this.source = player;
      this.owner = player;
      this.shotAtAngle = true;
      this.leftOwner = false;
      this.life = 0;
      this.lifetime = FireworkTrajectoryMath.lifetime(stack, FireworkSeeds.forShot(player, stack, shotIndex) ^ 7640891576956012809L);
      this.stopped = false;
   }

   public FireworkSimulation(FireworkRocketEntity rocket) {
      this.position = rocket.getEntityPos();
      this.velocity = rocket.getVelocity();
      this.source = rocket;
      this.owner = rocket.getOwner();
      this.shotAtAngle = rocket.wasShotAtAngle();
      int trackedLife = ((FireworkRocketEntityAccessor)rocket).getLife();
      int trackedLifetime = ((FireworkRocketEntityAccessor)rocket).getLifeTime();
      boolean lifetimeKnown = trackedLifetime > 0;
      this.life = Math.max(0, lifetimeKnown ? trackedLife : rocket.age);
      this.lifetime = lifetimeKnown
         ? trackedLifetime
         : FireworkTrajectoryMath.lifetime(rocket.getStack(), FireworkSeeds.forRocket(rocket) ^ 7640891576956012809L);
      this.leftOwner = this.owner == null;
      this.stopped = false;
   }

   public void step() {
      if (!this.stopped && MinecraftClient.getInstance().world != null) {
         if (!this.shotAtAngle) {
            this.velocity = this.velocity.multiply(1.15, 1.0, 1.15).add(0.0, 0.04, 0.0);
         }

         Vec3d end = this.position.add(this.velocity);
         this.updateLeftOwner(end);
         BlockHitResult blockHit = MinecraftClient.getInstance()
            .world
            .raycast(
               new RaycastContext(
                  this.position,
                  end,
                  ShapeType.COLLIDER,
                  FluidHandling.NONE,
                  (Entity)(this.source != null ? this.source : MinecraftClient.getInstance().player)
               )
            );
         EntityHitResult entityHit = this.raycastEntities(end);
         if (entityHit == null
            || blockHit.getType() != Type.MISS && !(this.position.squaredDistanceTo(entityHit.getPos()) <= this.position.squaredDistanceTo(blockHit.getPos()))) {
            if (blockHit.getType() != Type.MISS) {
               this.position = blockHit.getPos();
               this.stopped = true;
            } else {
               this.position = end;
               this.life++;
               if (this.life > this.lifetime) {
                  this.stopped = true;
               }
            }
         } else {
            this.position = entityHit.getPos();
            this.stopped = true;
         }
      }
   }

   public Vec3d getPosition() {
      return this.position;
   }

   public boolean isStopped() {
      return this.stopped;
   }

   private EntityHitResult raycastEntities(Vec3d end) {
      Box swept = new Box(this.position, end).expand(1.0);
      return ProjectileUtil.raycast(
         (Entity)(this.source != null ? this.source : MinecraftClient.getInstance().player),
         this.position,
         end,
         swept,
         this::canHit,
         this.position.squaredDistanceTo(end)
      );
   }

   private boolean canHit(Entity candidate) {
      return candidate.canBeHitByProjectile() && (this.owner == null || this.leftOwner || !this.owner.isConnectedThroughVehicle(candidate));
   }

   private void updateLeftOwner(Vec3d end) {
      if (!this.leftOwner && this.owner != null) {
         Box swept = new Box(this.position, end).expand(1.0);
         this.leftOwner = this.owner.getRootVehicle().streamSelfAndPassengers().noneMatch(entity -> swept.intersects(entity.getBoundingBox()));
      }
   }
}
