package dev.koth.combatengine.client.modules.impl.utility;

import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public final class AntiTrapTargeting {
   private AntiTrapTargeting() {
   }

   public static boolean blocksInteraction(BlockState state, boolean signs, boolean hangingSigns, Predicate<Block> selectedBlocks) {
      if (state != null && !state.isAir()) {
         if (!signs || !state.isIn(BlockTags.STANDING_SIGNS) && !state.isIn(BlockTags.WALL_SIGNS)) {
            return !hangingSigns || !state.isIn(BlockTags.CEILING_HANGING_SIGNS) && !state.isIn(BlockTags.WALL_HANGING_SIGNS)
               ? selectedBlocks.test(state.getBlock())
               : true;
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   public static boolean blocksEntity(
      EntityType<?> type, boolean armorStands, boolean itemFrames, boolean glowFrames, boolean paintings, boolean chestMinecarts
   ) {
      return type == null
         ? false
         : armorStands && type == EntityType.ARMOR_STAND
            || itemFrames && type == EntityType.ITEM_FRAME
            || glowFrames && type == EntityType.GLOW_ITEM_FRAME
            || paintings && type == EntityType.PAINTING
            || chestMinecarts && type == EntityType.CHEST_MINECART;
   }

   public static boolean shouldCancelBlockInteraction(MinecraftClient client, boolean noInteract, BlockHitResult hit, Predicate<BlockState> blockedBlocks) {
      return noInteract
         && client.player != null
         && client.world != null
         && hit != null
         && hit.getType() == Type.BLOCK
         && blockedBlocks.test(client.world.getBlockState(hit.getBlockPos()));
   }

   public static boolean shouldCancelEntityInteraction(boolean noInteract, Entity entity, Predicate<EntityType<?>> blockedTypes) {
      return noInteract && entity != null && blockedTypes.test(entity.getType());
   }

   public static void updateCrosshair(MinecraftClient client, boolean noInteract, Predicate<BlockState> blockedBlocks, Predicate<EntityType<?>> blockedTypes) {
      if (noInteract
         && client.player != null
         && client.world != null
         && client.crosshairTarget instanceof BlockHitResult blockHit
         && blockedBlocks.test(client.world.getBlockState(blockHit.getBlockPos()))) {
         HitResult replacement = pickPastBlockedBlocks(client, blockedBlocks, blockedTypes);
         client.crosshairTarget = replacement;
         client.targetedEntity = replacement instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
      }
   }

   public static HitResult pickPastBlockedBlocks(MinecraftClient client, Predicate<BlockState> blockedBlocks, Predicate<EntityType<?>> blockedTypes) {
      ClientPlayerEntity player = client.player;
      float tickProgress = client.getRenderTickCounter().getTickProgress(false);
      Vec3d eye = player.getCameraPosVec(1.0F);
      Vec3d look = player.getRotationVec(tickProgress);
      double blockReach = player.getBlockInteractionRange();
      double entityReach = player.getEntityInteractionRange();
      double reach = Math.max(blockReach, entityReach);
      Vec3d end = eye.add(look.multiply(reach));
      BlockHitResult blockHit = raycastPastBlockedBlocks(client.world, eye, end, player, blockedBlocks);
      double maximumDistanceSquared = reach * reach;
      double entityRayLength = reach;
      if (blockHit.getType() != Type.MISS) {
         maximumDistanceSquared = eye.squaredDistanceTo(blockHit.getPos());
         entityRayLength = Math.sqrt(maximumDistanceSquared);
      }

      Vec3d entityRayEnd = eye.add(look.multiply(entityRayLength));
      Box searchBox = player.getBoundingBox().stretch(look.multiply(entityRayLength)).expand(1.0, 1.0, 1.0);
      EntityHitResult entityHit = ProjectileUtil.raycast(
         player, eye, entityRayEnd, searchBox, entity -> EntityPredicates.CAN_HIT.test(entity) && !blockedTypes.test(entity.getType()), maximumDistanceSquared
      );
      if (entityHit != null && entityHit.getPos().squaredDistanceTo(eye) < maximumDistanceSquared) {
         return limitToReach(entityHit, eye, entityReach);
      } else {
         return (HitResult)(blockHit.getType() != Type.MISS ? limitToReach(blockHit, eye, blockReach) : miss(end, look));
      }
   }

   public static BlockHitResult raycastPastBlockedBlocks(
      ClientWorld world, Vec3d start, Vec3d end, ClientPlayerEntity player, Predicate<BlockState> blockedBlocks
   ) {
      Vec3d cursor = start;

      for (int attempt = 0; attempt < 16; attempt++) {
         BlockHitResult hit = world.raycast(new RaycastContext(cursor, end, ShapeType.OUTLINE, FluidHandling.NONE, player));
         if (hit.getType() == Type.MISS) {
            return miss(end, end.subtract(start));
         }

         if (!blockedBlocks.test(world.getBlockState(hit.getBlockPos()))) {
            return hit;
         }

         cursor = advancePastHit(hit.getPos(), start, end);
      }

      return miss(end, end.subtract(start));
   }

   public static Vec3d advancePastHit(Vec3d hit, Vec3d start, Vec3d end) {
      Vec3d direction = end.subtract(start);
      return direction.lengthSquared() == 0.0 ? hit : hit.add(direction.normalize().multiply(0.001));
   }

   public static HitResult limitToReach(HitResult hit, Vec3d eye, double reach) {
      Vec3d position = hit.getPos();
      return (HitResult)(position.isInRange(eye, reach) ? hit : miss(position, position.subtract(eye)));
   }

   public static BlockHitResult miss(Vec3d position, Vec3d direction) {
      return BlockHitResult.createMissed(position, Direction.getFacing(direction.x, direction.y, direction.z), BlockPos.ofFloored(position));
   }
}
