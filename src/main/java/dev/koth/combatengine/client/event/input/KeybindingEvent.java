package dev.koth.combatengine.client.event.input;

import dev.koth.combatengine.client.event.Event;

public abstract class KeybindingEvent extends Event {
   private final int initialClickCount;
   private int clickCount;
   private static String[] inputSentinel;

   protected KeybindingEvent(int clickCount) {
      this.initialClickCount = clickCount;
      this.clickCount = clickCount;
   }

   public int getClickCount() {
      return this.clickCount;
   }

   public int getClickCountDelta() {
      return this.clickCount - this.initialClickCount;
   }

   public void setClickCount(int clickCount) {
      this.clickCount = Math.max(0, clickCount);
   }

   public void addClick() {
      this.clickCount++;
   }

   public boolean hasClicks() {
      String[] sentinel = getInputSentinel();
      int count = this.clickCount;
      return sentinel != null ? (count & 1) != 0 : count > 0;
   }

   public static String[] getInputSentinel() {
      return inputSentinel;
   }

   public static void setInputSentinel(String[] sentinel) {
      inputSentinel = sentinel;
   }

   static {
      if (getInputSentinel() != null) {
         setInputSentinel(new String[2]);
      }
   }
}
