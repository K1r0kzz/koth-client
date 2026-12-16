package dev.koth.combatengine.client.event.movement;

import dev.koth.combatengine.client.event.Event;

public class RotationEvent extends Event {
   private final RotationContext context;
   private final float tickDelta;
   private float yaw;
   private float pitch;

   private RotationEvent(RotationContext context, float yaw, float pitch, float tickDelta) {
      this.context = context;
      this.tickDelta = tickDelta;
      this.yaw = yaw;
      this.pitch = pitch;
   }

   public static RotationEvent dispatch(RotationContext context, float yaw, float pitch) {
      return dispatch(context, yaw, pitch, 1.0F);
   }

   public static RotationEvent dispatch(RotationContext context, float yaw, float pitch, float tickDelta) {
      RotationEvent event = new RotationEvent(context, yaw, pitch, tickDelta);
      event.post();
      return event;
   }

   public RotationContext getContext() {
      return this.context;
   }

   public float getTickDelta() {
      return this.tickDelta;
   }

   public float getYaw() {
      return this.yaw;
   }

   public float getPitch() {
      return this.pitch;
   }

   public void setYaw(float yaw) {
      this.yaw = yaw;
   }

   public void setPitch(float pitch) {
      this.pitch = pitch;
   }
}
