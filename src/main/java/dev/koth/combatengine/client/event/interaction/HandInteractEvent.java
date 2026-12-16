package dev.koth.combatengine.client.event.interaction;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.EventPhase;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;

public class HandInteractEvent extends Event {
   private final PlayerEntity player;
   private final Hand hand;

   public HandInteractEvent(EventPhase phase, PlayerEntity player, Hand hand) {
      super(phase);
      this.player = player;
      this.hand = hand;
   }

   public PlayerEntity getPlayer() {
      return this.player;
   }

   public Hand getHand() {
      return this.hand;
   }

   public static class Pre extends HandInteractEvent {
      public Pre(PlayerEntity player, Hand hand) {
         super(EventPhase.PRE, player, hand);
      }
   }
}
