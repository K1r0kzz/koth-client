package dev.koth.simon.utils;

/** chat-v4 gg.simon.utils.TimerUtil. */
public class TimerUtil {
   protected long Q;

   public long long_B() {
      return this.Q;
   }

   public boolean hasTimeElapsed(long l) {
      return this.getLastMS() >= l;
   }

   public void x(long l) {
      this.Q = System.currentTimeMillis() + l;
   }

   public TimerUtil() {
      this.reset();
   }

   public void reset() {
      this.Q = System.currentTimeMillis();
   }

   public long getLastMS() {
      return System.currentTimeMillis() - this.Q;
   }
}
