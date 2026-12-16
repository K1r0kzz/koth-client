package dev.koth.engine.utils;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

public final class SusMobActivityFilter {
   private SusMobActivityFilter() {
   }

   public static boolean mobOnly(ClientWorld world, PlayerEntity self, int x, int y, int z, double radius) {
      SusMobProximityPolicy.Bounds mobBounds = SusMobProximityPolicy.mobBounds(x, y, z, radius);
      Box mobs = new Box(mobBounds.minX(), mobBounds.minY(), mobBounds.minZ(), mobBounds.maxX(), mobBounds.maxY(), mobBounds.maxZ());
      if (world.getEntitiesByClass(MobEntity.class, mobs, Entity::isAlive).isEmpty()) {
         return false;
      } else {
         SusMobProximityPolicy.Bounds playerBounds = SusMobProximityPolicy.playerBounds(x, y, z);
         Box players = new Box(playerBounds.minX(), playerBounds.minY(), playerBounds.minZ(), playerBounds.maxX(), playerBounds.maxY(), playerBounds.maxZ());
         return world.getEntitiesByClass(PlayerEntity.class, players, other -> SusMobProximityPolicy.includesPlayer(other == self, other.isSpectator()))
            .isEmpty();
      }
   }
}
