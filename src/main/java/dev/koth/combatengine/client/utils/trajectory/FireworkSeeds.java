package dev.koth.combatengine.client.utils.trajectory;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ItemStack;

public final class FireworkSeeds {
   private static final long SEED_BASE = -7046029254386353131L;
   private static final long ENTITY_MULTIPLIER = -4658895280553007687L;
   private static final long SHOT_MULTIPLIER = -7723592293110705685L;
   private static final long STACK_MULTIPLIER = -2960836687051489901L;

   private FireworkSeeds() {
   }

   public static long forShot(PlayerEntity player, ItemStack stack, int shotIndex) {
      long seed = -7046029254386353131L;
      seed ^= player.getId() * -4658895280553007687L;
      seed ^= shotIndex * -7723592293110705685L;
      return seed ^ ItemStack.hashCode(stack) * -2960836687051489901L;
   }

   public static long forRocket(FireworkRocketEntity rocket) {
      long seed = -7046029254386353131L;
      seed ^= rocket.getId() * -4658895280553007687L;
      return seed ^ ItemStack.hashCode(rocket.getStack()) * -2960836687051489901L;
   }
}
