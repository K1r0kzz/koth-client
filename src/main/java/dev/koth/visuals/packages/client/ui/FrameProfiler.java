package dev.koth.visuals.packages.client.ui;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.Module;
import dev.koth.visuals.module.ModuleManager;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.world.ClientWorld;
import dev.koth.visuals.annotations.Nullable;

public final class FrameProfiler {
   private static final long ARM = 45000000L;
   private static final long REPORT = 140000000L;
   private static final long PAUSE = 5000000000L;
   private static final long IDLE = 10000000L;
   private static final long SAMPLE = 4000000L;
   private static final long QUIET = 20000000000L;
   private static final int MAX_REPORTS = 20;
   private static final int MAX_SAMPLES = 600;
   private static final long WINDOW = 500000000L;
   private static final long STRETCH = 2000000000L;
   private static final long STRETCH_SAMPLE = 5000000L;
   private static final long HITCH = 100000000L;
   private static final long STRETCH_QUIET = 60000000000L;
   private static final int HISTORY = 40;
   private static final int MAX_STRETCHES = 10;
   private static final float SLOW_SHARE = 0.6F;
   private static final float SLOW_FPS = 120.0F;
   private static volatile long frameStart;
   private static volatile boolean watching;
   @Nullable
   private static volatile Thread render;
   private static final ConcurrentLinkedQueue<FrameProfiler.FrameSample> SAMPLES = new ConcurrentLinkedQueue<>();
   private static long lastReport;
   private static int reports;
   private static volatile long seenGcCount;
   private static volatile long seenGcMillis;
   private static long frameGcCount;
   private static long frameGcMillis;
   @Nullable
   private static Object frameLevel;
   private static long levelChangedAt;
   private static final long SETTLE = 10000000000L;
   private static final List<GarbageCollectorMXBean> COLLECTORS = ManagementFactory.getGarbageCollectorMXBeans();
   private static long windowStart;
   private static int windowFrames;
   private static boolean windowHitch;
   private static final float[] history = new float[40];
   private static int historyCount;
   private static int historyAt;
   private static volatile long stretchUntil;
   private static final ConcurrentLinkedQueue<StackTraceElement[]> STRETCH_SAMPLES = new ConcurrentLinkedQueue<>();
   private static long stretchStart;
   private static long stretchGcCount;
   private static long stretchGcMillis;
   private static long lastStretch;
   private static int stretchFrames;
   private static int stretches;
   private static float stretchUsual;

   private FrameProfiler() {
   }

   public static void frame() {
      long now = System.nanoTime();
      long time = frameStart;
      if (render == null) {
         start();
      }

      boolean frameWatching = watching;
      watching = watchable();
      frameStart = now;
      long deltaNow = now - time;
      ClientWorld world = MinecraftClient.getInstance().world;
      if (world != frameLevel) {
         frameLevel = world;
         levelChangedAt = now;
      }

      boolean aboveDeltaNow = now - levelChangedAt > 10000000000L;
      if (time != 0L && frameWatching && watching && aboveDeltaNow && deltaNow > 140000000L && deltaNow < 5000000000L && reports < 20 && now - lastReport > 20000000000L) {
         lastReport = now;
         reports++;
         report(time, deltaNow, seenGcCount - frameGcCount, seenGcMillis - frameGcMillis);
      } else if (!SAMPLES.isEmpty()) {
         SAMPLES.clear();
      }

      frameGcCount = seenGcCount;
      frameGcMillis = seenGcMillis;
      stretch(now, deltaNow, world != null && aboveDeltaNow && watching && MinecraftClient.getInstance().currentScreen == null);
   }

   private static void stretch(long now, long deltaNow, boolean hasWorld) {
      if (stretchUntil == 0L) {
         if (!hasWorld || deltaNow >= 5000000000L) {
            windowStart = 0L;
         } else if (windowStart == 0L) {
            windowStart = now;
            windowFrames = 0;
            windowHitch = false;
         } else {
            windowFrames++;
            windowHitch |= deltaNow > 100000000L;
            long elapsed = now - windowStart;
            if (elapsed >= 500000000L) {
               float minStretchUsual = windowFrames * 1.0E9F / (float)elapsed;
               boolean shouldUsual = windowHitch;
               windowStart = now;
               windowFrames = 0;
               windowHitch = false;
               if (!shouldUsual) {
                  float otherStretchUsual = usual();
                  if (historyCount >= 10 && minStretchUsual < otherStretchUsual * 0.6F && minStretchUsual < 120.0F && stretches < 10 && now - lastStretch > 60000000000L) {
                     stretchStart = now;
                     stretchUsual = otherStretchUsual;
                     stretchFrames = 0;
                     stretchGcCount = seenGcCount;
                     stretchGcMillis = seenGcMillis;
                     STRETCH_SAMPLES.clear();
                     stretchUntil = now + 2000000000L;
                  } else {
                     history[historyAt] = minStretchUsual;
                     historyAt = (historyAt + 1) % 40;
                     historyCount = Math.min(40, historyCount + 1);
                  }
               }
            }
         }
      } else {
         if (hasWorld && deltaNow < 5000000000L) {
            stretchFrames++;
            if (now >= stretchUntil) {
               stretchUntil = 0L;
               float otherStretchFrames = stretchFrames * 1.0E9F / (float)(now - stretchStart);
               if (otherStretchFrames < stretchUsual * 0.6F) {
                  lastStretch = now;
                  stretches++;
                  reportStretch(now);
               } else {
                  STRETCH_SAMPLES.clear();
               }
            }
         } else {
            stretchUntil = 0L;
            STRETCH_SAMPLES.clear();
         }
      }
   }

   private static float usual() {
      if (historyCount == 0) {
         return 0.0F;
      } else {
         float[] copyOf = Arrays.copyOf(history, historyCount);
         Arrays.sort(copyOf);
         return copyOf[historyCount / 2];
      }
   }

   private static boolean watchable() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.getOverlay() == null && !client.getInactivityFpsLimiter().shouldDisableProfilerTimeout() && client.isWindowFocused()) {
         Screen currentScreen = client.currentScreen;
         return currentScreen == null
            || !(currentScreen instanceof LevelLoadingScreen)
               && !(currentScreen instanceof ConnectScreen)
               && !(currentScreen instanceof ProgressScreen)
               && !(currentScreen instanceof MessageScreen);
      } else {
         return false;
      }
   }

   private static synchronized void start() {
      if (render == null) {
         Thread thread = Thread.currentThread();
         render = thread;
         Thread startThread = new Thread(() -> watch(thread), "KOTH Lag Watch");
         startThread.setDaemon(true);
         startThread.setPriority(5);
         startThread.start();
      }
   }

   private static void watch(Thread thread) {
      while (thread.isAlive()) {
         seenGcCount = gcCount();
         seenGcMillis = gcMillis();
         long time = frameStart;
         boolean otherStretchUntil = stretchUntil != 0L && System.nanoTime() < stretchUntil && STRETCH_SAMPLES.size() < 600;
         boolean stalled = time != 0L && watching && System.nanoTime() - time > 45000000L && SAMPLES.size() < 600;
         if (!otherStretchUntil && !stalled) {
            LockSupport.parkNanos(10000000L);
         } else {
            StackTraceElement[] stackTrace = thread.getStackTrace();
            if (otherStretchUntil) {
               STRETCH_SAMPLES.add(stackTrace);
            }

            if (stalled && frameStart == time) {
               SAMPLES.add(new FrameProfiler.FrameSample(time, stackTrace));
            }

            LockSupport.parkNanos(otherStretchUntil ? 5000000L : 4000000L);
         }
      }
   }

   private static void report(long time, long deltaNow, long deltaSeenGcCount, long deltaSeenGcMillis) {
      ArrayList<StackTraceElement[]> stacks = new ArrayList<>();

      for (FrameProfiler.FrameSample frameSample : SAMPLES) {
         if (frameSample.frame() == time) {
            stacks.add(frameSample.stack());
         }
      }

      SAMPLES.clear();
      MinecraftClient client = MinecraftClient.getInstance();
      StringBuilder builder = new StringBuilder();
      builder.append(
         String.format(
            Locale.ROOT,
            "KOTH lag: a frame took %.0f ms (screen: %s, %s, garbage collections: %d, %d ms).",
            deltaNow / 1000000.0,
            client.currentScreen == null ? "none" : client.currentScreen.getClass().getName(),
            client.world == null ? "no world" : (client.isInSingleplayer() ? "singleplayer" : "multiplayer"),
            deltaSeenGcCount,
            deltaSeenGcMillis
         )
      );
      if (stacks.isEmpty()) {
         builder.append(" No samples: the time went before the watcher looked (a single long call right at the start of the frame).");
         KothBase.LOGGER.warn(builder.toString());
      } else {
         builder.append(" Where the render thread was (").append(stacks.size()).append(" samples from ").append(45L).append(" ms on):");
         places(builder, stacks);
         KothBase.LOGGER.warn(builder.toString());
      }
   }

   private static void reportStretch(long now) {
      ArrayList<StackTraceElement[]> stackTraceElementList = new ArrayList<>(STRETCH_SAMPLES);
      STRETCH_SAMPLES.clear();
      MinecraftClient client = MinecraftClient.getInstance();
      double deltaNow = (now - stretchStart) / 1.0E9;
      StringBuilder builder = new StringBuilder();
      builder.append(
         String.format(
            Locale.ROOT,
            "KOTH lag: the frame rate fell to %.0f fps (usually %.0f) for %.1f s (%s, garbage collections: %d, %d ms).",
            stretchFrames / deltaNow,
            stretchUsual,
            deltaNow,
            client.isInSingleplayer() ? "singleplayer" : "multiplayer",
            seenGcCount - stretchGcCount,
            seenGcMillis - stretchGcMillis
         )
      );
      if (stackTraceElementList.isEmpty()) {
         KothBase.LOGGER.warn(builder.toString());
      } else {
         HashMap<String, Integer> map = new HashMap<>();
         int count = 0;

         for (StackTraceElement[] stackTraceElements : stackTraceElementList) {
            ArrayList<String> results = new ArrayList<>(4);

            for (StackTraceElement element : stackTraceElements) {
               String className = element.getClassName();
               if (className.startsWith("dev.koth.visuals.") && !className.startsWith("dev.koth.visuals.mixin")) {
                  int indexOf = className.indexOf(46, "dev.koth.visuals.".length());
                  String text = indexOf < 0 ? className : className.substring("dev.koth.visuals.".length(), indexOf);
                  if (!results.contains(text)) {
                     results.add(text);
                     map.merge(text, 1, Integer::sum);
                  }
               }
            }

            if (waitsForGpu(stackTraceElements)) {
               count++;
            }
         }

         ArrayList<Entry<String, Integer>> entries = new ArrayList<>(map.entrySet());
         entries.sort((entry, innerEntry) -> innerEntry.getValue() - entry.getValue());
         builder.append(String.format(Locale.ROOT, "%n  waiting for the graphics card %.0f%%; KOTH parts:", 100.0 * count / stackTraceElementList.size()));

         for (int i = 0; i < Math.min(8, entries.size()); i++) {
            builder.append(
               String.format(
                  Locale.ROOT,
                  " %s %.0f%%",
                  ((Entry)entries.get(i)).getKey(),
                  100.0 * ((Integer)((Entry)entries.get(i)).getValue()).intValue() / stackTraceElementList.size()
               )
            );
         }

         builder.append(System.lineSeparator()).append("  modules on:");

         for (Module module : ModuleManager.all()) {
            if (module.enabled()) {
               builder.append(' ').append(module.id());
            }
         }

         builder.append(System.lineSeparator()).append("  where the render thread was (").append(stackTraceElementList.size()).append(" samples):");
         places(builder, stackTraceElementList);
         KothBase.LOGGER.warn(builder.toString());
      }
   }

   private static void places(StringBuilder builder, List<StackTraceElement[]> stackTraceElementList) {
      HashMap<String, Integer> map = new HashMap<>();
      HashMap<String, StackTraceElement[]> placesMap = new HashMap<>();

      for (StackTraceElement[] stackTraceElements : stackTraceElementList) {
         String text = place(stackTraceElements);
         map.merge(text, 1, Integer::sum);
         placesMap.putIfAbsent(text, stackTraceElements);
      }

      ArrayList<Entry<String, Integer>> entries = new ArrayList<>(map.entrySet());
      entries.sort((entry, innerEntry) -> innerEntry.getValue() - entry.getValue());

      for (int i = 0; i < Math.min(5, entries.size()); i++) {
         Entry entry = entries.get(i);
         builder.append(String.format(Locale.ROOT, "%n  %3.0f%%  %s", 100.0 * ((Integer)entry.getValue()).intValue() / stackTraceElementList.size(), entry.getKey()));
         StackTraceElement[] stackTraceElements = placesMap.get(entry.getKey());
         int depth = depth(stackTraceElements, (String)entry.getKey());

         for (int j = 0; j < Math.min(8, stackTraceElements.length); j++) {
            builder.append(System.lineSeparator()).append("          at ").append(stackTraceElements[j]);
         }

         if (depth >= 8) {
            builder.append(System.lineSeparator()).append("          ...");
         }

         for (int k = Math.max(8, depth - 3); k < Math.min(stackTraceElements.length, Math.max(8, depth + 4)); k++) {
            builder.append(System.lineSeparator()).append("          at ").append(stackTraceElements[k]);
         }
      }
   }

   private static boolean waitsForGpu(StackTraceElement[] stackTraceElements) {
      for (int i = 0; i < Math.min(6, stackTraceElements.length); i++) {
         String methodName = stackTraceElements[i].getMethodName();
         if (methodName.contains("SwapBuffers")
            || methodName.contains("ClientWaitSync")
            || methodName.contains("glFinish")
            || methodName.contains("GetQueryObject")
            || methodName.contains("MapBuffer")) {
            return true;
         }
      }

      return false;
   }

   private static int depth(StackTraceElement[] stackTraceElements, String text) {
      for (int i = 0; i < stackTraceElements.length; i++) {
         if (text.startsWith(stackTraceElements[i].getClassName() + "." + stackTraceElements[i].getMethodName())) {
            return i;
         }
      }

      return 0;
   }

   private static String place(StackTraceElement[] stackTraceElements) {
      for (StackTraceElement stackTraceElement : stackTraceElements) {
         if (stackTraceElement.getClassName().startsWith("dev.koth.visuals.") && !stackTraceElement.getClassName().startsWith("dev.koth.visuals.mixin")) {
            return stackTraceElement.getClassName() + "." + stackTraceElement.getMethodName() + " (KOTH)";
         }
      }

      for (StackTraceElement stackTraceElement : stackTraceElements) {
         String className = stackTraceElement.getClassName();
         if (!className.startsWith("java.") && !className.startsWith("jdk.") && !className.startsWith("sun.") && !className.startsWith("org.lwjgl.")) {
            return className + "." + stackTraceElement.getMethodName();
         }
      }

      return stackTraceElements.length == 0 ? "(empty stack)" : stackTraceElements[0].getClassName() + "." + stackTraceElements[0].getMethodName();
   }

   private static long gcCount() {
      long gcCount = 0L;

      for (GarbageCollectorMXBean garbageCollectorMXBean : COLLECTORS) {
         gcCount += Math.max(0L, garbageCollectorMXBean.getCollectionCount());
      }

      return gcCount;
   }

   private static long gcMillis() {
      long gcMillis = 0L;

      for (GarbageCollectorMXBean garbageCollectorMXBean : COLLECTORS) {
         gcMillis += Math.max(0L, garbageCollectorMXBean.getCollectionTime());
      }

      return gcMillis;
   }

   private record FrameSample(long frame, StackTraceElement[] stack) {
   }
}
