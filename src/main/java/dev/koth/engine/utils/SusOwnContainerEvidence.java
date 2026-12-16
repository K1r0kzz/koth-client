package dev.koth.engine.utils;

import dev.koth.engine.utils.sus.automatic.C0072;
import java.util.ArrayDeque;
import java.util.Iterator;

final class SusOwnContainerEvidence {
   private static final long RESPONSE_WINDOW = 1500L;
   private final ArrayDeque<SusOwnContainerEvidence.Touch> touches = new ArrayDeque<>();
   private long screenTime;

   void use(int x, int y, int z, long time) {
      if (this.touches.size() == 16) {
         this.touches.removeFirst();
      }

      this.touches.addLast(new SusOwnContainerEvidence.Touch(x, y, z, time));
   }

   void screen(long time) {
      this.screenTime = time;
   }

   void confirm(C0072 engine, int x, int y, int z, long eventTime, long now, boolean anchor, SusOwnContainerEvidence.Probe probe) {
      Iterator<SusOwnContainerEvidence.Touch> iterator = this.touches.iterator();

      while (iterator.hasNext()) {
         SusOwnContainerEvidence.Touch touch = iterator.next();
         if (touch.matches(eventTime) && Math.abs(touch.x - x) + Math.abs(touch.y - y) + Math.abs(touch.z - z) <= 1) {
            if (anchor || !probe.nearContainerMob(touch.x, touch.y, touch.z)) {
               engine.IIlIl(touch.x, touch.y, touch.z, anchor, now);
               iterator.remove();
            }

            return;
         }
      }
   }

   void tick(C0072 engine, SusOwnContainerEvidence.Probe probe, long now) {
      if (this.screenTime != 0L) {
         Iterator<SusOwnContainerEvidence.Touch> iterator = this.touches.descendingIterator();

         while (iterator.hasNext()) {
            SusOwnContainerEvidence.Touch touch = iterator.next();
            if (touch.matches(this.screenTime)) {
               if (probe.isContainer(touch.x, touch.y, touch.z) && !probe.nearContainerMob(touch.x, touch.y, touch.z)) {
                  engine.IIlIl(touch.x, touch.y, touch.z, false, now);
                  iterator.remove();
               }
               break;
            }
         }

         this.screenTime = 0L;
      }

      this.touches.removeIf(touchx -> now - touchx.time > 3000L);
   }

   interface Probe {
      default boolean nearContainerMob(int x, int y, int z) {
         return false;
      }

      default boolean isContainer(int x, int y, int z) {
         return false;
      }
   }

   private record Touch(int x, int y, int z, long time) {
      boolean matches(long response) {
         return response >= this.time && response - this.time <= 1500L;
      }
   }
}
