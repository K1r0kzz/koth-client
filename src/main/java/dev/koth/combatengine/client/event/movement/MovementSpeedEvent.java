package dev.koth.combatengine.client.event.movement;

import dev.koth.combatengine.client.event.Event;

public class MovementSpeedEvent extends Event {
   private float activeItemSpeedMultiplier;
   private boolean blockedFromSprinting;
   private boolean slowDown;
   private boolean hasVehicle;

   public MovementSpeedEvent(float activeItemSpeedMultiplier, boolean blockedFromSprinting, boolean slowDown, boolean hasVehicle) {
      this.activeItemSpeedMultiplier = activeItemSpeedMultiplier;
      this.blockedFromSprinting = blockedFromSprinting;
      this.slowDown = slowDown;
      this.hasVehicle = hasVehicle;
   }

   public float getActiveItemSpeedMultiplier() {
      return this.activeItemSpeedMultiplier;
   }

   public boolean isBlockedFromSprinting() {
      return this.blockedFromSprinting;
   }

   public boolean shouldSlowDown() {
      return this.slowDown;
   }

   public boolean hasVehicle() {
      return this.hasVehicle;
   }

   public void setActiveItemSpeedMultiplier(float multiplier) {
      this.activeItemSpeedMultiplier = multiplier;
   }

   public void setBlockedFromSprinting(boolean blocked) {
      this.blockedFromSprinting = blocked;
   }

   public void setSlowDown(boolean slowDown) {
      this.slowDown = slowDown;
   }

   public void setHasVehicle(boolean hasVehicle) {
      this.hasVehicle = hasVehicle;
   }
}
