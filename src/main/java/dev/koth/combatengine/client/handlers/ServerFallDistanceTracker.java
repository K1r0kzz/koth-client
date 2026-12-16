package dev.koth.combatengine.client.handlers;

import dev.koth.combatengine.client.event.EventPriority;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.interaction.EntityAttackEvent;
import dev.koth.combatengine.client.event.network.PacketSendEvent;
import dev.koth.combatengine.client.utils.targeting.EntityPredicates;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;

public final class ServerFallDistanceTracker extends ClientHandler {
   private static final double MACE_SMASH_THRESHOLD = 1.5;
   private static ClientPlayerEntity trackedPlayer;
   private static double fallDistance;
   private static double lastSentY;
   private static boolean hasSentPosition;

   public static double fallDistance(PlayerEntity player) {
      return player != null && player == trackedPlayer ? Math.min(fallDistance, player.fallDistance) : 0.0;
   }

   @Subscribe(
      priority = EventPriority.LOWEST
   )
   private void onPacketSent(PacketSendEvent event) {
      if (!event.cancelled && CLIENT.player != null) {
         if (CLIENT.player != trackedPlayer) {
            trackedPlayer = CLIENT.player;
            fallDistance = 0.0;
            hasSentPosition = false;
         }

         if (event.getPacket() instanceof TeleportConfirmC2SPacket) {
            fallDistance = 0.0;
            hasSentPosition = false;
         } else if (event.getPacket() instanceof PlayerMoveC2SPacket movement) {
            double var7 = movement.getY(lastSentY);
            double deltaY = hasSentPosition ? var7 - lastSentY : 0.0;
            if (movement.changesPosition()) {
               lastSentY = var7;
               hasSentPosition = true;
            }

            if (deltaY < 0.0 && !CLIENT.player.isTouchingWater()) {
               fallDistance -= deltaY;
            }

            if (movement.isOnGround() || deltaY > 0.0) {
               fallDistance = 0.0;
            }
         }
      }
   }

   @Subscribe
   private void onAttack(EntityAttackEvent.Post event) {
      PlayerEntity attacker = event.getPlayer();
      if (attacker != null && attacker == trackedPlayer && event.getTarget() instanceof LivingEntity target) {
         if (attacker.getMainHandStack().isOf(Items.MACE) && !attacker.isGliding() && !(fallDistance(attacker) <= 1.5)) {
            if (!(target instanceof PlayerEntity player && EntityPredicates.isBlocking(player) && !EntityPredicates.isOutsideBlockingArc(player))) {
               fallDistance = 0.0;
            }
         }
      }
   }
}
