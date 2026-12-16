package dev.koth.combatengine.client.handlers;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.event.network.PacketReceiveEvent;
import dev.koth.combatengine.client.utils.network.PlayerLatency;
import java.util.Arrays;
import net.minecraft.network.packet.c2s.query.QueryPingC2SPacket;
import net.minecraft.network.packet.s2c.query.PingResultS2CPacket;
import net.minecraft.util.Util;

public final class LatencyTracker extends ClientHandler {
   private static final int PROBE_INTERVAL_TICKS = 10;
   private static final int SAMPLE_CAPACITY = 5;
   private static final long STALE_AFTER_MILLIS = 5000L;
   private static final int[] samples = new int[5];
   private static int writeIndex;
   private static int sampleCount;
   private static volatile int medianMillis = -1;
   private static volatile long lastSampleMillis;
   private int ticks;

   public static int milliseconds() {
      int measured = medianMillis;
      return measured >= 0 && Util.getMeasuringTimeMs() - lastSampleMillis <= 5000L ? measured : PlayerLatency.milliseconds();
   }

   @Subscribe
   private void onTick(ClientTickEvent event) {
      if (CLIENT.player == null || CLIENT.getNetworkHandler() == null) {
         clearSamples();
      } else if (!CLIENT.getDebugHud().shouldShowPacketSizeAndPingCharts()) {
         if (++this.ticks % 10 == 0) {
            CLIENT.getNetworkHandler().sendPacket(new QueryPingC2SPacket(Util.getMeasuringTimeMs()));
         }
      }
   }

   @Subscribe
   private void onPacketReceived(PacketReceiveEvent event) {
      if (event.getPacket() instanceof PingResultS2CPacket pong) {
         recordSample((int)(Util.getMeasuringTimeMs() - pong.startTime()));
      }
   }

   private static synchronized void recordSample(int elapsedMillis) {
      if (elapsedMillis >= 0) {
         samples[writeIndex] = elapsedMillis;
         writeIndex = (writeIndex + 1) % 5;
         if (sampleCount < 5) {
            sampleCount++;
         }

         int[] ordered = Arrays.copyOf(samples, sampleCount);
         Arrays.sort(ordered);
         medianMillis = ordered[sampleCount / 2];
         lastSampleMillis = Util.getMeasuringTimeMs();
      }
   }

   private static synchronized void clearSamples() {
      writeIndex = 0;
      sampleCount = 0;
      medianMillis = -1;
   }
}
