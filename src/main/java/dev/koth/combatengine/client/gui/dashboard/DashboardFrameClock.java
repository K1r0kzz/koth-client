package dev.koth.combatengine.client.gui.dashboard;

public final class DashboardFrameClock {
   private long previousFrameNanos;
   private float deltaSeconds;

   public DashboardFrameClock(long initialFrameNanos) {
      this.previousFrameNanos = initialFrameNanos;
   }

   public void update() {
      long now = System.nanoTime();
      this.deltaSeconds = Math.clamp((float)(now - this.previousFrameNanos) / 1.0E9F, 0.0F, 0.05F);
      this.previousFrameNanos = now;
   }

   public float deltaSeconds() {
      return this.deltaSeconds;
   }
}
