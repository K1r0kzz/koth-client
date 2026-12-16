package dev.koth.combatengine.client.utils.targeting;

import dev.koth.combatengine.client.MinecraftAccess;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

public final class CrosshairHits {
   public static HitResult createMissFromPlayer() {
      return MinecraftAccess.CLIENT.player == null
         ? null
         : createMiss(MinecraftAccess.CLIENT.player.getEyePos(), MinecraftAccess.CLIENT.player.getHorizontalFacing());
   }

   public static HitResult createMiss(Vec3d position, Direction side) {
      return position != null && side != null ? BlockHitResult.createMissed(position, side, BlockPos.ofFloored(position)) : null;
   }

   public static boolean isBlock(HitResult hit) {
      return hit != null && hit.getType() == Type.BLOCK;
   }

   public static boolean isEntity(HitResult hit) {
      return hit != null && hit.getType() == Type.ENTITY;
   }

   public static Entity getEntity(HitResult hit) {
      return !isEntity(hit) ? null : ((EntityHitResult)hit).getEntity();
   }

   public static BlockPos getBlockPos(HitResult hit) {
      return !isBlock(hit) ? null : ((BlockHitResult)hit).getBlockPos();
   }

   public static Vec3d getPosition(HitResult hit) {
      return hit == null ? null : hit.getPos();
   }

   public static Direction getSide(HitResult hit) {
      return !isBlock(hit) ? null : ((BlockHitResult)hit).getSide();
   }

   public static HitResult retargetForItemUse() {
      if (MinecraftAccess.CLIENT.crosshairTarget != null && isEntity(MinecraftAccess.CLIENT.crosshairTarget)) {
         HitResult previous = MinecraftAccess.CLIENT.crosshairTarget;
         HitResult replacement = createMissFromPlayer();
         if (replacement != null) {
            MinecraftAccess.CLIENT.crosshairTarget = replacement;
         }

         return previous;
      } else {
         return MinecraftAccess.CLIENT.crosshairTarget;
      }
   }

   public static void setCrosshairTarget(HitResult hit) {
      MinecraftAccess.CLIENT.crosshairTarget = hit;
   }

   public static void withItemUseHit(Runnable action) {
      HitResult previous = retargetForItemUse();

      try {
         action.run();
      } finally {
         setCrosshairTarget(previous);
      }
   }
}
