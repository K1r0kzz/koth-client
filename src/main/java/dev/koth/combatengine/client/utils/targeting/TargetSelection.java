package dev.koth.combatengine.client.utils.targeting;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.modules.internals.Targets;
import dev.koth.combatengine.client.settings.MultiChoiceSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

public class TargetSelection implements MinecraftAccess {
   private static LivingEntity currentTarget;
   private static LivingEntity lastAttackedTarget;
   private static int lastAttackTick;

   private TargetSelection() {
   }

   public static void recordAttack(Entity entity) {
      if (CLIENT.player != null && entity instanceof LivingEntity living) {
         lastAttackedTarget = living;
         lastAttackTick = CLIENT.player.age;
         if (isValidTarget(living)) {
            currentTarget = living;
         }
      }
   }

   public static boolean isValidTarget(LivingEntity entity) {
      if (entity != null && entity.isAlive() && !entity.isRemoved() && !entity.isDead() && !entity.isSpectator() && CLIENT.player != null) {
         Targets targets = targets();
         if (targets == null) {
            return true;
         } else {
            MultiChoiceSetting types = Targets.entityTypes;
            boolean hasSelection = false;

            for (Boolean selected : types.getOptions().values()) {
               if (selected) {
                  hasSelection = true;
                  break;
               }
            }

            if (hasSelection && EntityPredicates.isUnarmored(entity) && !types.isSelected(Targets.NAKED)) {
               return false;
            } else if (hasSelection && entity.isInvisible() && !types.isSelected(Targets.INVISIBLE)) {
               return false;
            } else if (EntityPredicates.isPlayer(entity)) {
               return isPlayerAllowed(entity, targets, hasSelection);
            } else if (entity instanceof ArmorStandEntity) {
               return !hasSelection || types.isSelected(Targets.ARMOR_STANDS);
            } else if (EntityPredicates.isHostile(entity)) {
               return !hasSelection || types.isSelected(Targets.HOSTILE);
            } else if (EntityPredicates.isPassive(entity)) {
               return !hasSelection || types.isSelected(Targets.PASSIVE);
            } else {
               return !EntityPredicates.isNeutral(entity) ? !hasSelection : !hasSelection || types.isSelected(Targets.NEUTRAL);
            }
         }
      } else {
         return false;
      }
   }

   public static LivingEntity resolveTarget(LivingEntity suggested) {
      if (!isKeepTargetEnabled()) {
         return suggested;
      } else if (prefersLastAttacked()) {
         return resolveLastAttacked();
      } else if (canKeepTarget(currentTarget)) {
         return currentTarget;
      } else if (!canKeepTarget(suggested)) {
         currentTarget = null;
         return null;
      } else {
         currentTarget = suggested;
         return currentTarget;
      }
   }

   public static LivingEntity findNearestTarget(Vec3d origin, float tickDelta) {
      if (origin != null && CLIENT.world != null && CLIENT.player != null) {
         LivingEntity nearest = null;
         double nearestDistanceSquared = Double.MAX_VALUE;

         for (Entity entity : CLIENT.world.getEntities()) {
            if (entity instanceof LivingEntity living && entity != CLIENT.player && isValidTarget(living)) {
               LivingEntity resolved = resolveTarget(living);
               if (resolved != null) {
                  double distanceSquared = origin.squaredDistanceTo(resolved.getLerpedPos(tickDelta));
                  if (distanceSquared < nearestDistanceSquared) {
                     nearestDistanceSquared = distanceSquared;
                     nearest = resolved;
                  }
               }
            }
         }

         return nearest;
      } else {
         return null;
      }
   }

   public static void selectTarget(LivingEntity entity) {
      if (canKeepTarget(entity)) {
         currentTarget = entity;
      }
   }

   public static void clearTarget() {
      currentTarget = null;
   }

   public static void clearTargets() {
      currentTarget = null;
      lastAttackedTarget = null;
      lastAttackTick = 0;
   }

   public static LivingEntity recentlyAttacked(int maximumAgeTicks) {
      if (CLIENT.player != null && isLastAttackedValid()) {
         return CLIENT.player.age - lastAttackTick > maximumAgeTicks ? null : lastAttackedTarget;
      } else {
         return null;
      }
   }

   public static boolean isBot(LivingEntity entity) {
      Targets targets = targets();
      return targets != null && isBot(entity, targets);
   }

   public static boolean hasDeadPlayerWithin(double distance) {
      if (CLIENT.player != null && CLIENT.world != null) {
         double distanceSquared = distance * distance;

         for (PlayerEntity player : CLIENT.world.getPlayers()) {
            if (player != CLIENT.player && player.isDead() && CLIENT.player.squaredDistanceTo(player) < distanceSquared) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static LivingEntity resolveLastAttacked() {
      LivingEntity attacked = validLastAttacked();
      if (attacked != null) {
         currentTarget = attacked;
      }

      if (canKeepTarget(currentTarget)) {
         return currentTarget;
      } else {
         currentTarget = null;
         return null;
      }
   }

   private static LivingEntity validLastAttacked() {
      return isLastAttackedValid() ? lastAttackedTarget : null;
   }

   private static boolean isLastAttackedValid() {
      return lastAttackedTarget != null
            && CLIENT.player != null
            && lastAttackedTarget.getEntityWorld() == CLIENT.world
            && lastAttackedTarget.isAlive()
            && !lastAttackedTarget.isRemoved()
         ? isValidTarget(lastAttackedTarget)
         : false;
   }

   private static boolean canKeepTarget(LivingEntity entity) {
      if (entity != null && CLIENT.player != null && entity.isAlive() && !entity.isRemoved() && entity.getEntityWorld() == CLIENT.world) {
         double range = keepTargetRange();
         return CLIENT.player.squaredDistanceTo(entity) > range * range ? false : isValidTarget(entity);
      } else {
         return false;
      }
   }

   private static double keepTargetRange() {
      return targets() == null ? 16.0 : Targets.keepTargetRange.getValue();
   }

   private static boolean isKeepTargetEnabled() {
      return targets() != null && Targets.keepTarget.getValue();
   }

   private static boolean prefersLastAttacked() {
      return targets() != null && Targets.keepTarget.getValue() && Targets.lastAttacked.getValue();
   }

   private static boolean isPlayerAllowed(LivingEntity entity, Targets targets, boolean hasSelection) {
      if (hasSelection && !Targets.entityTypes.isSelected(Targets.PLAYERS)) {
         return false;
      } else if (Targets.antiBot.getValue() && isBot(entity, targets)) {
         return false;
      } else if (Targets.ignoreTeams.getValue() && targets.isSameTeam(entity)) {
         return false;
      } else {
         if (Targets.ignoreFriends.getValue()) {
            String name = entity.getName().getString();
            if (KothCombatClient.friendManager != null && KothCombatClient.friendManager.contains(name)) {
               return false;
            }
         }

         return true;
      }
   }

   private static boolean isBot(LivingEntity entity, Targets targets) {
      return entity instanceof PlayerEntity player && CachedPlayerTargets.isBot(player, targets);
   }

   private static Targets targets() {
      return KothCombatClient.ModuleManager == null ? null : (Targets)KothCombatClient.ModuleManager.findFeature(Targets.class);
   }
}
