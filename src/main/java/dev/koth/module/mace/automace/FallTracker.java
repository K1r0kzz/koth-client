package dev.koth.module.mace.automace;

import net.minecraft.client.network.ClientPlayerEntity;

/**
 * The fall distance the server has for you, which is what decides whether a mace hit smashes. The client's own counter
 * is not the same: the server starts again from 0 whenever you move up (a Wind Burst, a wind charge, a hit you take in
 * the air) and after every smash that counted, and the client does neither. With the client's number a hit in the first
 * tick of the way down looked like a smash and was a plain one.
 */
public final class FallTracker {
   /** Falling moves at most about 4 blocks a tick; more than this is a teleport. */
   private static final double TELEPORT = 5.0;
   private ClientPlayerEntity player;
   private double lastY;
   private double fall;
   /** The fall before the last smash, given back when the server does not confirm it. */
   private double spent;
   private int spentAge;

   /** Once per tick, before anything decides on the fall. {@code roundTrip}: ping in ticks. */
   public void tick(ClientPlayerEntity player, int roundTrip) {
      double y = player.getY();
      double moved = y - this.lastY;
      if (this.player != player || Math.abs(moved) > TELEPORT) {
         this.fall = this.player == player ? 0.0 : player.fallDistance;
         this.player = player;
         this.spent = 0.0;
      } else if (moved > 0.0 || player.isOnGround()) {
         this.fall = 0.0;
         this.spent = 0.0;
      } else {
         this.fall -= moved;
         // A smash that counted stops your fall one round trip later. Still falling after that: it did not count.
         if (this.spent > 0.0 && (player.age < this.spentAge || player.age - this.spentAge > roundTrip + 3)) {
            this.fall += this.spent;
            this.spent = 0.0;
         }
      }

      this.lastY = y;
      this.fall = Math.min(this.fall, player.fallDistance);
   }

   /** A smash went out: the server starts counting again. */
   public void smashed(ClientPlayerEntity player) {
      if (this.player == player && this.fall > 0.0) {
         this.spent = this.fall;
         this.spentAge = player.age;
         this.fall = 0.0;
      }
   }

   public double fall(ClientPlayerEntity player) {
      return this.player == player ? this.fall : player.fallDistance;
   }

   public void reset() {
      this.player = null;
      this.fall = this.spent = 0.0;
   }
}
