package dev.koth.combatengine.client.event.interaction;

import dev.koth.combatengine.client.event.Event;
import dev.koth.combatengine.client.event.EventPhase;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

public class EntityAttackEvent extends Event {
   private final PlayerEntity player;
   private final Entity target;
   private static String[] attackSentinel;

   public EntityAttackEvent(EventPhase phase, PlayerEntity player, Entity target) {
      super(phase);
      this.player = player;
      this.target = target;
   }

   public PlayerEntity getPlayer() {
      return this.player;
   }

   public Entity getTarget() {
      return this.target;
   }

   public static void setAttackSentinel(String[] sentinel) {
      attackSentinel = sentinel;
   }

   public static String[] getAttackSentinel() {
      return attackSentinel;
   }

   static {
      if (getAttackSentinel() != null) {
         setAttackSentinel(new String[5]);
      }
   }

   public static class Post extends EntityAttackEvent {
      public Post(PlayerEntity player, Entity target) {
         super(EventPhase.POST, player, target);
      }
   }

   public static class Pre extends EntityAttackEvent {
      public Pre(PlayerEntity player, Entity target) {
         super(EventPhase.PRE, player, target);
      }
   }
}
