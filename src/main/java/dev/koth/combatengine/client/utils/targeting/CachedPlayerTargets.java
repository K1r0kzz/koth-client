package dev.koth.combatengine.client.utils.targeting;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.modules.internals.Targets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;

public final class CachedPlayerTargets {
   private static final List<CachedPlayerTargets.PlayerRule> RULES = List.of(
      new CachedPlayerTargets.NameRule(),
      new CachedPlayerTargets.BlissRule(),
      new CachedPlayerTargets.MovementRule(),
      new CachedPlayerTargets.ScaleRule(),
      new CachedPlayerTargets.PlayerListRule(),
      new CachedPlayerTargets.TextureProfileRule()
   );
   private static final Map<PlayerEntity, Long> RESULTS = new WeakHashMap<>();

   private CachedPlayerTargets() {
   }

   public static boolean isBot(PlayerEntity player, Targets targets) {
      Long cached = RESULTS.get(player);
      if (cached != null && cached >> 1 == player.age) {
         return (cached & 1L) != 0L;
      } else {
         boolean result = classify(player, targets);
         RESULTS.put(player, (long)player.age << 1 | (result ? 1L : 0L));
         return result;
      }
   }

   private static boolean classify(PlayerEntity player, Targets targets) {
      for (CachedPlayerTargets.PlayerRule rule : RULES) {
         if (rule.isBot(player, targets)) {
            return true;
         }
      }

      return false;
   }

   private static final class BlissRule implements CachedPlayerTargets.PlayerRule {
      private static final int REQUIRED_AIRBORNE_CHECKS = 2;
      private final Map<UUID, Integer> airborneChecks = new HashMap<>();
      private final Set<UUID> seenFalling = new HashSet<>();
      private final Set<UUID> seenGliding = new HashSet<>();

      @Override
      public CharSequence name() {
         return Targets.BLISS;
      }

      @Override
      public boolean isBot(PlayerEntity player, Targets targets) {
         if (!Targets.antiBotChecks.isSelected(this.name())) {
            this.resetAll(player);
            return false;
         } else {
            if (player.isGliding()) {
               this.seenGliding.add(player.getUuid());
            }

            if (this.seenGliding.contains(player.getUuid())) {
               this.resetTransient(player);
               return false;
            } else if (!player.isAlive() || player.isRemoved()) {
               this.resetAll(player);
               return false;
            } else if (!this.hasAnyArmor(player)) {
               this.resetAll(player);
               return false;
            } else if (player.isOnGround()) {
               this.resetAll(player);
               return false;
            } else {
               UUID id = player.getUuid();
               if (player.fallDistance > 0.0) {
                  this.seenFalling.add(id);
               }

               int count = this.airborneChecks.getOrDefault(id, 0) + 1;
               this.airborneChecks.put(id, count);
               return count < 2 ? false : !this.seenFalling.contains(id);
            }
         }
      }

      private boolean hasAnyArmor(PlayerEntity player) {
         return !player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.CHEST).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.LEGS).isEmpty()
            || !player.getEquippedStack(EquipmentSlot.FEET).isEmpty();
      }

      private void resetAll(PlayerEntity player) {
         UUID id = player.getUuid();
         this.resetTransient(player);
         this.seenGliding.remove(id);
      }

      private void resetTransient(PlayerEntity player) {
         UUID id = player.getUuid();
         this.airborneChecks.remove(id);
         this.seenFalling.remove(id);
      }
   }

   private static final class MovementRule implements CachedPlayerTargets.PlayerRule {
      private final Set<UUID> movedPlayers = new HashSet<>();

      @Override
      public CharSequence name() {
         return Targets.MOVEMENT;
      }

      @Override
      public boolean isBot(PlayerEntity player, Targets targets) {
         return !Targets.antiBotChecks.isSelected(this.name()) ? false : !this.hasMoved(player);
      }

      private boolean hasMoved(PlayerEntity player) {
         if (MinecraftAccess.CLIENT.getNetworkHandler() == null) {
            return false;
         } else {
            if (player.lastX != player.getX() || player.lastZ != player.getZ()) {
               this.movedPlayers.add(player.getUuid());
            }

            return this.movedPlayers.contains(player.getUuid());
         }
      }
   }

   private static final class NameRule implements CachedPlayerTargets.PlayerRule {
      @Override
      public CharSequence name() {
         return Targets.NAME;
      }

      @Override
      public boolean isBot(PlayerEntity player, Targets targets) {
         if (!Targets.antiBotChecks.isSelected(this.name())) {
            return false;
         } else {
            String name = this.normalizedDisplayName(player);
            return name.isEmpty() || name.contains(":") || name.contains("+") || name.contains(" ") || name.startsWith("cit") || name.startsWith("npc");
         }
      }

      private String normalizedDisplayName(PlayerEntity player) {
         if (player.getDisplayName() == null) {
            return "";
         } else {
            String name = player.getDisplayName().getString();
            return name == null ? "" : name.toLowerCase();
         }
      }
   }

   private static final class PlayerListRule implements CachedPlayerTargets.PlayerRule {
      @Override
      public CharSequence name() {
         return Targets.TAB_LIST;
      }

      @Override
      public boolean isBot(PlayerEntity player, Targets targets) {
         if (!Targets.antiBotChecks.isSelected(this.name())) {
            return false;
         } else {
            return MinecraftAccess.CLIENT.getNetworkHandler() == null
               ? false
               : MinecraftAccess.CLIENT.getNetworkHandler().getPlayerListEntry(player.getUuid()) == null;
         }
      }
   }

   private interface PlayerRule {
      CharSequence name();

      boolean isBot(PlayerEntity var1, Targets var2);
   }

   private static final class ScaleRule implements CachedPlayerTargets.PlayerRule {
      @Override
      public CharSequence name() {
         return Targets.SCALE;
      }

      @Override
      public boolean isBot(PlayerEntity player, Targets targets) {
         if (!Targets.antiBotChecks.isSelected(this.name())) {
            return false;
         } else {
            double scale = player.getAttributeValue(EntityAttributes.SCALE);
            return scale < 0.75 || scale > 1.25;
         }
      }
   }

   private static final class TextureProfileRule implements CachedPlayerTargets.PlayerRule {
      private static final int MINIMUM_ENTITY_ID = 200000;

      @Override
      public CharSequence name() {
         return Targets.ZETA_MMC;
      }

      @Override
      public boolean isBot(PlayerEntity player, Targets targets) {
         if (!Targets.antiBotChecks.isSelected(this.name())) {
            return false;
         } else {
            return player.getId() < 200000 ? false : !player.getGameProfile().properties().containsKey("textures");
         }
      }
   }
}
