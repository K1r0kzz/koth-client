package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class SusLiveChunkState {
   public static final int SIGNALS = 16;
   private static final long HALF_LIFE_MS = 600000L;
   private static final long[] COOLDOWN_MS = new long[]{
      10000L, 10000L, 10000L, 10000L, 5000L, 15000L, 8000L, 6000L, 6000L, 10000L, 15000L, 5000L, 5000L, 10000L, 4000L, 10000L
   };
   private static final int[] GROUP = new int[]{0, 0, 0, 2, 3, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 4};
   private static final int[] WEIGHT = new int[]{3, 2, 3, 4, 5, 10, 8, 6, 6, 9, 9, 5, 5, 3, 7, 2};
   private static final int[] CAP = new int[]{20, 5, 10, 8, 8, 6, 6, 6, 8, 6, 6, 8, 8, 6, 4, 3};
   private final float[] values = new float[16];
   private final long[] lastAdded = new long[16];
   private final long[] lastDecay = new long[16];
   private final int[] counts = new int[16];
   private final String[] details = new String[16];
   private final int[] recentMobIds = new int[8];
   private int recentMobCount;
   private final long[] recentBlockPositions = new long[16];
   private int recentCount;
   private int recentIndex;
   private final SusLiveChunkState.Position[] recentPositions = new SusLiveChunkState.Position[8];
   private int positionCount;
   private int positionIndex;
   private int minY = Integer.MAX_VALUE;
   private int maxY = Integer.MIN_VALUE;
   private long centerXTotal;
   private long centerZTotal;
   private int centerCount;
   private long firstActivity = Long.MAX_VALUE;
   private long lastActivity = Long.MIN_VALUE;

   public SusLiveChunkState() {
      Arrays.fill(this.lastAdded, Long.MIN_VALUE);
      Arrays.fill(this.lastDecay, Long.MIN_VALUE);
   }

   public boolean record(int signal, int x, int y, int z, long now) {
      return this.record(signal, x, y, z, now, "", -1);
   }

   public boolean record(int signal, int x, int y, int z, long now, String detail, int actorId) {
      if (signal >= 0 && signal < 16) {
         if (signal == 11) {
            long pos = (x & 67108863L) << 38 | (z & 67108863L) << 12 | y & 4095L;

            for (int i = 0; i < this.recentCount; i++) {
               if (this.recentBlockPositions[i] == pos) {
                  return false;
               }
            }

            this.recentBlockPositions[this.recentIndex] = pos;
            this.recentIndex = (this.recentIndex + 1) % this.recentBlockPositions.length;
            this.recentCount = Math.min(this.recentCount + 1, this.recentBlockPositions.length);
         }

         this.details[signal] = detail == null ? "" : detail;
         if (signal == 4 && actorId >= 0) {
            boolean known = false;

            for (int ix = 0; ix < this.recentMobCount; ix++) {
               if (this.recentMobIds[ix] == actorId) {
                  known = true;
                  break;
               }
            }

            if (!known && this.recentMobCount < this.recentMobIds.length) {
               this.recentMobIds[this.recentMobCount++] = actorId;
            }
         }

         long last = this.lastAdded[signal];
         if (signal != 1 && signal != 15) {
            this.firstActivity = Math.min(this.firstActivity, now);
            this.lastActivity = Math.max(this.lastActivity, now);
         }

         if (last == Long.MIN_VALUE || now >= last && now - last >= COOLDOWN_MS[signal]) {
            this.values[signal] = this.value(signal, now) + 1.0F;
            this.lastDecay[signal] = now;
            this.lastAdded[signal] = now;
            this.counts[signal]++;
            this.recentPositions[this.positionIndex] = new SusLiveChunkState.Position(x, y, z);
            this.positionIndex = (this.positionIndex + 1) % this.recentPositions.length;
            this.positionCount = Math.min(this.positionCount + 1, this.recentPositions.length);
            if (GROUP[signal] != 4) {
               this.minY = Math.min(this.minY, y);
               this.maxY = Math.max(this.maxY, y);
               this.centerXTotal += x;
               this.centerZTotal += z;
               this.centerCount++;
            }

            return true;
         } else {
            return false;
         }
      } else {
         throw new IllegalArgumentException("signal");
      }
   }

   public SusLiveChunkState.SpatialSnapshot spatialSnapshot(int chunkX, int chunkZ) {
      ArrayList<SusLiveChunkState.Position> positions = new ArrayList<>(this.positionCount);

      for (int offset = 1; offset <= this.positionCount; offset++) {
         int index = (this.positionIndex - offset + this.recentPositions.length) % this.recentPositions.length;
         positions.add(this.recentPositions[index]);
      }

      int low = this.minY == Integer.MAX_VALUE ? 64 : this.minY;
      int high = this.maxY == Integer.MIN_VALUE ? 64 : this.maxY;
      double centerX = this.centerCount == 0 ? chunkX * 16.0 + 8.0 : (double)this.centerXTotal / this.centerCount + 0.5;
      double centerZ = this.centerCount == 0 ? chunkZ * 16.0 + 8.0 : (double)this.centerZTotal / this.centerCount + 0.5;
      return new SusLiveChunkState.SpatialSnapshot(low, high, centerX, centerZ, positions);
   }

   public float value(int signal, long now) {
      float value = this.values[signal];
      long previous = this.lastDecay[signal];
      return !(value <= 0.0F) && now > previous ? (float)(value * Math.pow(0.5, (now - previous) / 600000.0)) : value;
   }

   float collectActivity(long now, float[] groups) {
      Arrays.fill(groups, 0.0F);
      float total = 0.0F;

      for (int signal = 0; signal < 16; signal++) {
         float activity = this.value(signal, now);
         groups[GROUP[signal]] = groups[GROUP[signal]] + activity;
         total += activity;
      }

      return total;
   }

   public int count(int signal) {
      return this.counts[signal];
   }

   public static int group(int signal) {
      return GROUP[signal];
   }

   public static int weight(int signal) {
      return WEIGHT[signal];
   }

   public static int cap(int signal) {
      return CAP[signal];
   }

   public SusLiveChunkState.Verdict evaluate(long now, int sensitivity, boolean smartAdjustment, int hint, float[] groupMultipliers) {
      return this.evaluateThreshold(now, SusLiveDetectionThresholds.v2Live(sensitivity), smartAdjustment, hint, groupMultipliers);
   }

   public SusLiveChunkState.Verdict evaluateThreshold(long now, int baseThreshold, boolean smartAdjustment, int hint, float[] groupMultipliers) {
      return this.evaluateThreshold(now, baseThreshold, smartAdjustment, hint, "", groupMultipliers);
   }

   public SusLiveChunkState.Verdict evaluateThreshold(
      long now, int baseThreshold, boolean smartAdjustment, int hint, String hintLabel, float[] groupMultipliers
   ) {
      if (groupMultipliers != null && groupMultipliers.length == 5) {
         float[] groupActivity = new float[5];
         float total = 0.0F;
         float hiddenLight = 0.0F;
         float meaningful = 0.0F;
         float[] contributions = new float[16];
         int events = 0;

         for (int signal = 0; signal < 16; signal++) {
            float value = this.value(signal, now);
            if (!(value <= 0.0F) && (signal != 3 || this.counts[3] >= 2)) {
               int group = GROUP[signal];
               float weighted = WEIGHT[signal] * Math.min((float)CAP[signal], value) * groupMultipliers[group];
               contributions[signal] = weighted;
               if (signal == 15) {
                  hiddenLight = weighted;
               } else {
                  total += weighted;
                  if (signal != 11 || this.counts[11] >= 3) {
                     groupActivity[group] += value;
                     if (signal != 1 && signal != 3) {
                        meaningful += value;
                     }

                     if (signal != 1) {
                        events += this.counts[signal];
                     }
                  }
               }
            }
         }

         int activeGroups = 0;

         for (int i = 0; i < 4; i++) {
            if (groupActivity[i] >= 0.5F) {
               activeGroups++;
            }
         }

         boolean noDirectActivity = groupActivity[1] < 0.5F;
         int threshold = Math.max(1, baseThreshold) + (noDirectActivity && smartAdjustment ? 12 : 0);
         long requiredSpan = noDirectActivity ? (smartAdjustment ? 120000L : 60000L) : 15000L;
         long span = this.lastActivity == Long.MIN_VALUE ? 0L : this.lastActivity - this.firstActivity;
         float score = meaningful >= 0.5F ? total + hiddenLight + Math.max(0, Math.min(6, hint)) : 0.0F;
         boolean accepted = meaningful >= 0.5F && events >= 2 && span >= requiredSpan && score >= threshold;
         int first = -1;
         int second = -1;

         for (int signalx = 0; signalx < 16; signalx++) {
            if (GROUP[signalx] != 4 && !(contributions[signalx] <= 0.0F)) {
               if (first < 0 || contributions[signalx] > contributions[first]) {
                  second = first;
                  first = signalx;
               } else if (second < 0 || contributions[signalx] > contributions[second]) {
                  second = signalx;
               }
            }
         }

         String reason = "";
         if (accepted && first >= 0) {
            reason = SusLiveReason.format(first, this.counts[first], this.details[first], this.recentMobCount);
            if (second >= 0) {
               reason = reason + " + " + SusLiveReason.format(second, this.counts[second], this.details[second], this.recentMobCount);
            } else if (hint > 0 && hintLabel != null && !hintLabel.isBlank()) {
               reason = reason + " + " + hintLabel;
            }
         }

         return new SusLiveChunkState.Verdict(accepted, score, threshold, span, events, meaningful >= 0.5F ? activeGroups : 0, reason);
      } else {
         throw new IllegalArgumentException("five group multipliers required");
      }
   }

   public record Position(int x, int y, int z) {
   }

   public record SpatialSnapshot(int minY, int maxY, double centerX, double centerZ, List<SusLiveChunkState.Position> positions) {
      public SpatialSnapshot(int minY, int maxY, double centerX, double centerZ, List<SusLiveChunkState.Position> positions) {
         positions = List.copyOf(positions);
         this.minY = minY;
         this.maxY = maxY;
         this.centerX = centerX;
         this.centerZ = centerZ;
         this.positions = positions;
      }
   }

   public record Verdict(boolean accepted, float score, int threshold, long spanMs, int eventCount, int activeGroups, String reason) {
   }
}
