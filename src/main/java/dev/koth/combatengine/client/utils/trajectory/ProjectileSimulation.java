package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public abstract class ProjectileSimulation {
   protected static final double SEARCH_EXPANSION = 1.0;
   protected Vec3d position;
   protected Vec3d velocity;
   protected final Entity source;
   protected final Entity owner;
   protected boolean leftOwner;
   protected boolean stopped;

   protected ProjectileSimulation(Vec3d position, Vec3d velocity, Entity source) {
      this.position = position;
      this.velocity = velocity;
      this.source = source;
      this.owner = resolveOwner(source);
      this.leftOwner = this.owner == null;
      this.stopped = false;
   }

   protected static Entity resolveOwner(Entity source) {
      return source instanceof ProjectileEntity projectile ? projectile.getOwner() : source;
   }

   public final Vec3d getPosition() {
      return this.position;
   }

   public final Vec3d getVelocity() {
      return this.velocity;
   }

   public final boolean isStopped() {
      return this.stopped;
   }

   public abstract void step();

   protected final Entity collisionSource() {
      return (Entity)(this.source != null ? this.source : MinecraftClient.getInstance().player);
   }

   protected final BlockHitResult raycastBlocks(Vec3d start, Vec3d end, Entity context) {
      return MinecraftClient.getInstance().world.raycast(new RaycastContext(start, end, ShapeType.COLLIDER, FluidHandling.NONE, context));
   }

   protected final EntityHitResult raycastEntities(Vec3d end) {
      Box searchBounds = new Box(this.position, end).expand(1.0);
      return ProjectileUtil.raycast(this.collisionSource(), this.position, end, searchBounds, this::canHit, this.position.squaredDistanceTo(end));
   }

   protected final EntityHitResult collideEntities(Vec3d end, float margin) {
      Box searchBounds = new Box(this.position, end).expand(1.0);
      return ProjectileUtil.getEntityCollision(
         MinecraftClient.getInstance().world, this.collisionSource(), this.position, end, searchBounds, this::canHit, margin
      );
   }

   protected boolean canHit(Entity candidate) {
      return candidate.canBeHitByProjectile() && this.canHitOwner(candidate);
   }

   protected final boolean canHitOwner(Entity candidate) {
      return this.owner == null || this.leftOwner || !this.owner.isConnectedThroughVehicle(candidate);
   }

   protected final boolean canDamagePlayer(Entity candidate) {
      return !(candidate instanceof PlayerEntity target && this.owner instanceof PlayerEntity player && !player.shouldDamagePlayer(target));
   }

   protected final void updateLeftOwner(Vec3d end) {
      if (!this.leftOwner && this.owner != null) {
         Box swept = new Box(this.position, end).expand(1.0);
         this.leftOwner = this.owner.getRootVehicle().streamSelfAndPassengers().noneMatch(entity -> intersectsOwner(swept, entity));
      }
   }

   private static boolean intersectsOwner(Box swept, Entity entity) {
      return swept.intersects(entity.getBoundingBox());
   }

   protected final boolean entityHitComesFirst(BlockHitResult blockHit, EntityHitResult entityHit) {
      return entityHit != null
         && (blockHit.getType() == Type.MISS || this.position.squaredDistanceTo(entityHit.getPos()) <= this.position.squaredDistanceTo(blockHit.getPos()));
   }

   protected final void stopAt(Vec3d hitPosition) {
      this.position = hitPosition;
      this.stopped = true;
   }

   protected final BlockHitResult findStoppingBlock(int maxSteps) {
      for (int tick = 0; tick < maxSteps && !this.stopped; tick++) {
         Vec3d start = this.position;
         this.step();
         if (this.stopped) {
            return this.raycastBlocks(start, this.position, MinecraftClient.getInstance().player);
         }
      }

      return null;
   }
}
