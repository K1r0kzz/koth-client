package dev.koth.combatengine.client.event.interaction;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.EventPhase;
import dev.koth.combatengine.client.event.input.KeybindingEvent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

public abstract class ItemUseEvent extends Event {
   private final PlayerEntity player;
   private final Hand hand;
   private final ItemStack stack;
   private final HitResult hit;

   public ItemUseEvent(EventPhase phase, PlayerEntity player, Hand hand, ItemStack stack, HitResult hit) {
      super(phase);
      this.player = player;
      this.hand = hand;
      this.stack = stack;
      this.hit = hit;
   }

   public PlayerEntity getPlayer() {
      return this.player;
   }

   public Hand getHand() {
      return this.hand;
   }

   public ItemStack getStack() {
      return this.stack;
   }

   public HitResult getHit() {
      return this.hit;
   }

   public boolean isBlockHit() {
      return this.hit instanceof BlockHitResult;
   }

   public boolean isEntityHit() {
      return this.hit instanceof EntityHitResult;
   }

   public BlockHitResult getBlockHit() {
      return KeybindingEvent.getInputSentinel() == null && !this.isBlockHit() ? null : (BlockHitResult)this.hit;
   }

   public EntityHitResult getEntityHit() {
      return KeybindingEvent.getInputSentinel() == null && !this.isEntityHit() ? null : (EntityHitResult)this.hit;
   }

   public static class Post extends ItemUseEvent {
      public Post(PlayerEntity player, Hand hand, ItemStack stack, HitResult hit) {
         super(EventPhase.POST, player, hand, stack, hit);
      }
   }

   public static class Pre extends ItemUseEvent {
      public Pre(PlayerEntity player, Hand hand, ItemStack stack, HitResult hit) {
         super(EventPhase.PRE, player, hand, stack, hit);
      }
   }
}
