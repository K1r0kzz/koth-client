package dev.koth.combatengine.client.event.interaction;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.EventPhase;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;

public class BlockInteractEvent extends Event {
   private final PlayerEntity player;
   private final Hand hand;
   private final BlockHitResult hit;

   public BlockInteractEvent(EventPhase phase, PlayerEntity player, Hand hand, BlockHitResult hit) {
      super(phase);
      this.player = player;
      this.hand = hand;
      this.hit = hit;
   }

   public PlayerEntity getPlayer() {
      return this.player;
   }

   public Hand getHand() {
      return this.hand;
   }

   public BlockHitResult getHit() {
      return this.hit;
   }

   public static class Post extends BlockInteractEvent {
      public Post(PlayerEntity player, Hand hand, BlockHitResult hit) {
         super(EventPhase.POST, player, hand, hit);
      }
   }

   public static class Pre extends BlockInteractEvent {
      public Pre(PlayerEntity player, Hand hand, BlockHitResult hit) {
         super(EventPhase.PRE, player, hand, hit);
      }
   }
}
