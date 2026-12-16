package dev.koth.engine.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BloodhoundTrustGate {
   private BloodhoundTrustGate() {
   }

   public static List<Integer> rankedIndices(int... scores) {
      List<Integer> indices = new ArrayList<>(scores == null ? 0 : scores.length);
      if (scores == null) {
         return indices;
      } else {
         for (int i = 0; i < scores.length; i++) {
            indices.add(i);
         }

         indices.sort(Comparator.<Integer>comparingInt(ix -> scores[ix]).reversed().thenComparingInt(ix -> ix));
         return indices;
      }
   }

   public static long settleDelayMs(boolean baseTier, boolean conditionA, boolean conditionB) {
      if (baseTier) {
         return 4000L;
      } else if (conditionA) {
         return 3000L;
      } else {
         return conditionB ? 1500L : 4000L;
      }
   }

   public static long observationDelayMs(boolean baseTier, boolean conditionA, boolean conditionB) {
      return baseTier && !conditionA && !conditionB ? 5000L : 20000L;
   }

   public static double distanceToBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, double x, double y, double z) {
      double dx = Math.max(0.0, Math.max(minX - x, x - (maxX + 1.0)));
      double dy = Math.max(0.0, Math.max(minY - y, y - (maxY + 1.0)));
      double dz = Math.max(0.0, Math.max(minZ - z, z - (maxZ + 1.0)));
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   public static BloodhoundTrustGate.Verdict evaluate(BloodhoundTrustGate.Input input) {
      if (input.rejectionReason() != null) {
         return BloodhoundTrustGate.Verdict.REJECTED;
      } else if (input.suppressed()) {
         return BloodhoundTrustGate.Verdict.SUPPRESSED;
      } else if (input.nearbyAgeMs() >= 0L && input.nearbyAgeMs() < 20000L && input.nearbyDistance() <= 96.0) {
         return BloodhoundTrustGate.Verdict.RECENT_NEARBY;
      } else if (input.observed()
         && input.observationAgeMs() >= 0L
         && input.observationAgeMs() < observationDelayMs(input.baseTier(), input.conditionA(), input.conditionB())) {
         return BloodhoundTrustGate.Verdict.RECENT_OBSERVATION;
      } else if (input.lastChangedMs() > 0L && input.nowMs() - input.lastChangedMs() < settleDelayMs(input.baseTier(), input.conditionA(), input.conditionB())) {
         return BloodhoundTrustGate.Verdict.SETTLING;
      } else if (input.needsConfirmation() && !input.confirmed()) {
         return BloodhoundTrustGate.Verdict.NEEDS_CONFIRMATION;
      } else {
         return input.recentCount() >= 3 ? BloodhoundTrustGate.Verdict.RATE_LIMITED : BloodhoundTrustGate.Verdict.ACCEPTED;
      }
   }

   public record Input(
      String rejectionReason,
      boolean suppressed,
      long nearbyAgeMs,
      double nearbyDistance,
      boolean observed,
      long observationAgeMs,
      long lastChangedMs,
      boolean baseTier,
      boolean conditionA,
      boolean conditionB,
      boolean needsConfirmation,
      boolean confirmed,
      int recentCount,
      long nowMs
   ) {
   }

   public static final class Rate {
      private final ArrayDeque<Long> timestamps = new ArrayDeque<>();

      public void record(long nowMs) {
         this.count(nowMs);
         this.timestamps.addLast(nowMs);
      }

      public void clear() {
         this.timestamps.clear();
      }

      public int count(long nowMs) {
         while (!this.timestamps.isEmpty() && nowMs - this.timestamps.peekFirst() >= 60000L) {
            this.timestamps.removeFirst();
         }

         return this.timestamps.size();
      }
   }

   public static enum Verdict {
      REJECTED,
      SUPPRESSED,
      RECENT_NEARBY,
      RECENT_OBSERVATION,
      SETTLING,
      NEEDS_CONFIRMATION,
      RATE_LIMITED,
      ACCEPTED;

      public boolean shouldWait() {
         return this == RECENT_NEARBY || this == RECENT_OBSERVATION || this == SETTLING;
      }

      public boolean isRejected() {
         return this == REJECTED || this == SUPPRESSED;
      }
   }
}
