package dev.koth.combatengine.client.utils;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

public class CooldownTimer {
   private long lastMillis;
   private long lastPlayerAge;

   public long currentMillis() {
      return System.nanoTime() / 1000000L;
   }

   private long currentPlayerAge() {
      ClientPlayerEntity player = MinecraftClient.getInstance().player;
      return player == null ? 0L : player.age;
   }

   public void reset() {
      this.lastMillis = this.currentMillis();
      this.lastPlayerAge = this.currentPlayerAge();
   }

   public boolean hasElapsedMillis(long milliseconds) {
      return this.currentMillis() - this.lastMillis >= milliseconds;
   }

   public long elapsedMillis() {
      return this.currentMillis() - this.lastMillis;
   }

   public boolean hasElapsedMillis(double milliseconds) {
      return milliseconds == 0.0 || this.currentMillis() - this.lastMillis >= milliseconds;
   }

   public boolean hasElapsedTicks(int ticks) {
      if (ticks == 0) {
         return true;
      } else {
         long age = this.currentPlayerAge();
         if (age < this.lastPlayerAge) {
            this.lastPlayerAge = age;
            return false;
         } else {
            return age - this.lastPlayerAge >= ticks;
         }
      }
   }

   public int elapsedTicks() {
      return (int)(this.currentPlayerAge() - this.lastPlayerAge);
   }
}
