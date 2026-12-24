package dev.koth.visuals.debug;

import com.sun.management.ThreadMXBean;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.render.Renderer;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class FrameProfiler {
   public static final int EXTRACT = 1;
   public static final int GUI = 2;
   public static final int UI = 3;
   private static final int CAPACITY = 65536;
   private static final long[] FRAMES = new long[CAPACITY];
   private static final long[] marks = new long[4];
   private static int count;
   private static long last;
   private static long lastCpu;
   private static long until;
   private static String label = "";
   private static long gcCount;
   private static long gcMillis;
   private static long allocated;
   private static long startedAt;
   private static double uiQuads;
   private static double uiBatches;
   private static double uiPasses;
   private static double uiCaptures;
   private static double uiCpu;
   private static double hudQuads;
   private static double hudCpu;
   private static double worldQuads;
   private static double worldCpu;
   private static final StringBuilder slow = new StringBuilder();
   private static int slowCount;
   private static final double[] phaseSum = new double[4];
   private static long slowNanos;
   private static long slowUntil;
   private static double slowSink;

   public static void slow(String text) {
      String[] split = text.split(";", 2);
      slowNanos = (long)(Float.parseFloat(split[0]) * 1000000.0);
      slowUntil = System.nanoTime() + (long)(Float.parseFloat(split.length > 1 ? split[1] : "3") * 1.0E9);
   }

   private static void slowFrame() {
      long now = System.nanoTime();
      if (now >= slowUntil) {
         slowUntil = 0L;
      } else {
         double totalSin = slowSink;

         while (System.nanoTime() < now + slowNanos) {
            for (int i = 0; i < 200; i++) {
               totalSin += Math.sin(i * 0.001 + totalSin);
            }
         }

         slowSink = totalSin;
      }
   }

   private FrameProfiler() {
   }

   public static void start(String text) {
      String[] split = text.split(";", 2);
      float seconds = Float.parseFloat(split[0]);
      label = split.length > 1 ? split[1] : "";
      count = 0;
      last = 0L;
      slow.setLength(0);
      slowCount = 0;
      Arrays.fill(phaseSum, 0.0);
      worldCpu = 0.0;
      worldQuads = 0.0;
      hudCpu = 0.0;
      hudQuads = 0.0;
      uiCpu = 0.0;
      uiCaptures = 0.0;
      uiPasses = 0.0;
      uiBatches = 0.0;
      uiQuads = 0.0;
      startedAt = System.nanoTime();
      until = startedAt + (long)(seconds * 1.0E9);
      gcCount = gcCount();
      gcMillis = gcMillis();
      allocated = allocated();
   }

   public static void mark(int markIndex) {
      if (until != 0L) {
         marks[markIndex] = System.nanoTime();
      }
   }

   public static void frame() {
      if (slowUntil != 0L) {
         slowFrame();
      }

      if (until != 0L) {
         long now = System.nanoTime();
         long time = cpu();
         if (last != 0L && count < CAPACITY) {
            long deltaNow = now - last;
            FRAMES[count++] = deltaNow;
            Renderer renderer = Renderer.get();
            uiQuads = uiQuads + renderer.stats().quads;
            uiBatches = uiBatches + renderer.stats().batches;
            uiPasses = uiPasses + renderer.stats().passes;
            uiCaptures = uiCaptures + renderer.stats().captures;
            uiCpu = uiCpu + renderer.stats().cpuMillis;
            hudQuads = hudQuads + renderer.hudStats().quads;
            hudCpu = hudCpu + renderer.hudStats().cpuMillis;
            worldQuads = worldQuads + renderer.worldStats().quads;
            worldCpu = worldCpu + renderer.worldStats().cpuMillis;
            boolean complete = marks[1] > last && marks[2] >= marks[1] && marks[3] >= marks[2] && now >= marks[3];
            double deltaMark = complete ? (marks[1] - last) / 1000000.0 : -1.0;
            double frameDeltaMark = complete ? (marks[2] - marks[1]) / 1000000.0 : -1.0;
            double otherDeltaMark = complete ? (marks[3] - marks[2]) / 1000000.0 : -1.0;
            double frameDeltaNow = complete ? (now - marks[3]) / 1000000.0 : -1.0;
            if (complete) {
               phaseSum[0] = phaseSum[0] + deltaMark;
               phaseSum[1] = phaseSum[1] + frameDeltaMark;
               phaseSum[2] = phaseSum[2] + otherDeltaMark;
               phaseSum[3] = phaseSum[3] + frameDeltaNow;
            }

            if (deltaNow > 33000000L && slowCount < 40) {
               slowCount++;
               slow.append(
                  String.format(
                     Locale.ROOT,
                     "%n    +%.2fs %.1f ms (cpu %.1f): extract %.1f, gui+hud %.1f, ui %.1f, rest %.1f",
                     (last - startedAt) / 1.0E9,
                     deltaNow / 1000000.0,
                     (time - lastCpu) / 1000000.0,
                     deltaMark,
                     frameDeltaMark,
                     otherDeltaMark,
                     frameDeltaNow
                  )
               );
            }
         }

         last = now;
         lastCpu = time;
         if (now >= until) {
            until = 0L;
            report(now);
         }
      }
   }

   private static void report(long now) {
      if (count == 0) {
         KothBase.LOGGER.info("[frames] {}: no frames", label);
      } else {
         long[] copyOf = Arrays.copyOf(FRAMES, count);
         Arrays.sort(copyOf);
         double total = 0.0;
         int reportCount = 0;
         int otherCount = 0;
         int nextCount = 0;

         for (int i = 0; i < count; i++) {
            total += copyOf[i];
            if (copyOf[i] > 33000000L) {
               reportCount++;
            }

            if (copyOf[i] > 50000000L) {
               otherCount++;
            }

            if (copyOf[i] > 100000000L) {
               nextCount++;
            }
         }

         double deltaNow = (now - startedAt) / 1.0E9;
         MemoryUsage heapMemoryUsage = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
         KothBase.LOGGER
            .info(
               String.format(
                  Locale.ROOT,
                  "[frames] %s: %d frames in %.1f s (%.0f fps), avg %.2f ms, p50 %.2f, p90 %.2f, p99 %.2f, max %.1f ms, >33ms %d, >50ms %d, >100ms %d; phases avg: extract %.2f, gui+hud %.2f, ui %.2f, rest %.2f; gc %d (%d ms); render thread allocated %.1f MB/s; heap %d/%d MB; ui quads %.0f batches %.1f passes %.1f captures %.1f cpu %.3f ms; hud quads %.0f cpu %.3f; world quads %.0f cpu %.3f%s",
                  label,
                  count,
                  deltaNow,
                  count / deltaNow,
                  total / count / 1000000.0,
                  ms(copyOf, 0.5),
                  ms(copyOf, 0.9),
                  ms(copyOf, 0.99),
                  copyOf[count - 1] / 1000000.0,
                  reportCount,
                  otherCount,
                  nextCount,
                  phaseSum[0] / count,
                  phaseSum[1] / count,
                  phaseSum[2] / count,
                  phaseSum[3] / count,
                  gcCount() - gcCount,
                  gcMillis() - gcMillis,
                  (allocated() - allocated) / 1000000.0 / deltaNow,
                  heapMemoryUsage.getUsed() >> 20,
                  heapMemoryUsage.getCommitted() >> 20,
                  uiQuads / count,
                  uiBatches / count,
                  uiPasses / count,
                  uiCaptures / count,
                  uiCpu / count,
                  hudQuads / count,
                  hudCpu / count,
                  worldQuads / count,
                  worldCpu / count,
                  slow
               )
            );
      }
   }

   private static double ms(long[] copyOf, double percentile) {
      return copyOf[Math.min(copyOf.length - 1, (int)(percentile * copyOf.length))] / 1000000.0;
   }

   private static long gcCount() {
      long gcCount = 0L;

      for (GarbageCollectorMXBean gc : gcs()) {
         gcCount += Math.max(0L, gc.getCollectionCount());
      }

      return gcCount;
   }

   private static long gcMillis() {
      long gcMillis = 0L;

      for (GarbageCollectorMXBean gc : gcs()) {
         gcMillis += Math.max(0L, gc.getCollectionTime());
      }

      return gcMillis;
   }

   private static List<GarbageCollectorMXBean> gcs() {
      return ManagementFactory.getGarbageCollectorMXBeans();
   }

   private static long allocated() {
      return ManagementFactory.getThreadMXBean() instanceof ThreadMXBean threadMXBean ? threadMXBean.getCurrentThreadAllocatedBytes() : 0L;
   }

   private static long cpu() {
      return ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
   }
}
