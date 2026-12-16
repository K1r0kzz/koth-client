package dev.koth.combatengine.client.utils.targeting;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public final class BlockRaycasts implements MinecraftAccess {
   private BlockRaycasts() {
   }

   public static BlockHitResult raycast(float yaw, float pitch) {
      return CLIENT.player != null && CLIENT.world != null ? raycast(CLIENT.player.getCameraPosVec(1.0F), yaw, pitch) : null;
   }

   public static BlockHitResult raycast(Vec3d origin, float yaw, float pitch) {
      if (CLIENT.player != null && CLIENT.world != null) {
         Vec3d end = origin.add(CLIENT.player.getRotationVector(pitch, yaw).multiply(CLIENT.player.getBlockInteractionRange()));
         return CLIENT.world.raycast(new RaycastContext(origin, end, ShapeType.OUTLINE, FluidHandling.NONE, CLIENT.player));
      } else {
         return null;
      }
   }

   public static HitResult raycastTo(Vec3d end, float tickDelta) {
      if (CLIENT.player != null && CLIENT.world != null) {
         Vec3d origin = CLIENT.player.getCameraPosVec(tickDelta);
         return CLIENT.world.raycast(new RaycastContext(origin, end, ShapeType.OUTLINE, FluidHandling.NONE, CLIENT.player));
      } else {
         return null;
      }
   }

   public static boolean matchesHit(BlockHitResult expected, boolean requireSameSide) {
      BlockHitResult actual = raycast(
         KothCombatClient.handlerManager.getRotationManager().effectiveRotation().yaw(),
         KothCombatClient.handlerManager.getRotationManager().effectiveRotation().pitch()
      );
      if (actual == null || actual.getType() != Type.BLOCK || !actual.getBlockPos().equals(expected.getBlockPos())) {
         return false;
      } else if (requireSameSide && actual.getSide() != expected.getSide()) {
         return false;
      } else {
         Vec3d origin = CLIENT.player.getCameraPosVec(1.0F);
         return ProjectileUtil.raycast(
               CLIENT.player, origin, actual.getPos(), new Box(origin, actual.getPos()).expand(1.0), Entity::canHit, origin.squaredDistanceTo(actual.getPos())
            )
            == null;
      }
   }

   public static boolean intersectsBlock(float yaw, float pitch, BlockPos position) {
      if (CLIENT.player != null && position != null) {
         Vec3d origin = CLIENT.player.getCameraPosVec(1.0F);
         Vec3d direction = CLIENT.player.getRotationVector(pitch, yaw);
         Vec3d end = origin.add(direction.multiply(CLIENT.player.getBlockInteractionRange()));
         return new Box(position).expand(1.0E-4).raycast(origin, end).isPresent();
      } else {
         return false;
      }
   }
}
