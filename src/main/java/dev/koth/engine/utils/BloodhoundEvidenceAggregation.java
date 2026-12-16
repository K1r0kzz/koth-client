package dev.koth.engine.utils;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

public final class BloodhoundEvidenceAggregation {
   private BloodhoundEvidenceAggregation() {
   }

   public static BloodhoundEvidenceAggregation.Aggregate aggregate(Collection<BloodhoundEvidenceAggregation.Evidence> evidence) {
      Map<BloodhoundEvidenceAggregation.ClueKey, Integer> byClue = new HashMap<>();
      int direct = 0;
      int directSense = 0;
      int remembered = 0;
      int rememberedSense = 0;
      if (evidence != null) {
         for (BloodhoundEvidenceAggregation.Evidence hit : evidence) {
            if (hit != null && !hit.expired() && !hit.ignored() && hit.key() != null && hit.sense() != null && hit.kind() != null) {
               int raw = Math.max(0, hit.value());
               if (hit.kind() == BloodhoundEvidenceAggregation.EvidenceKind.DIRECT && raw > direct) {
                  direct = raw;
                  directSense = hit.sense().ordinal();
               } else if (hit.kind() == BloodhoundEvidenceAggregation.EvidenceKind.REMEMBERED && Math.min(100, raw) > remembered) {
                  remembered = Math.min(100, raw);
                  rememberedSense = hit.sense().ordinal();
               }
               int contribution = switch (hit.kind()) {
                  case DIRECT -> BloodhoundScoring.structuralBonus(raw);
                  case REMEMBERED -> Math.min(10, raw);
                  case SUPPORT -> Math.min(Math.min(10, Math.max(0, hit.cap())), raw);
               };
               if (contribution > 0) {
                  BloodhoundEvidenceAggregation.ClueKey key = new BloodhoundEvidenceAggregation.ClueKey(hit.key(), hit.sense(), hit.kind());
                  if (hit.kind() == BloodhoundEvidenceAggregation.EvidenceKind.SUPPORT) {
                     int cap = Math.min(10, Math.max(0, hit.cap()));
                     byClue.merge(key, contribution, (oldValue, newValue) -> Math.min(cap, oldValue + newValue));
                  } else {
                     byClue.merge(key, contribution, Math::max);
                  }
               }
            }
         }
      }

      int[] strongest = new int[BloodhoundEvidenceAggregation.Sense.values().length];
      int[] qualifyingTypes = new int[strongest.length];
      boolean[] hasPrimary = new boolean[strongest.length];

      for (Entry<BloodhoundEvidenceAggregation.ClueKey, Integer> entry : byClue.entrySet()) {
         int index = entry.getKey().sense().ordinal();
         int value = entry.getValue();
         if (value >= 3) {
            qualifyingTypes[index]++;
         }

         if (entry.getKey().kind() != BloodhoundEvidenceAggregation.EvidenceKind.SUPPORT) {
            hasPrimary[index] = true;
         }

         strongest[index] = Math.max(strongest[index], value);
      }

      int[] caps = new int[]{10, 8, 10, 8, 8, 10};

      for (int i = 0; i < strongest.length; i++) {
         int bonus = strongest[i] >= 10 ? 0 : Math.min(2, Math.max(0, qualifyingTypes[i] - (strongest[i] >= 3 ? 1 : 0)));
         strongest[i] = Math.min(hasPrimary[i] ? 10 : caps[i], strongest[i] + bonus);
      }

      return new BloodhoundEvidenceAggregation.Aggregate(direct, directSense, remembered, rememberedSense, strongest);
   }

   public record Aggregate(int directStrength, int directSense, int rememberedStrength, int rememberedSense, int[] strengths) {
      public BloodhoundSiteClassification.Result classify(int sensitivity) {
         return BloodhoundSiteClassification.classify(
            sensitivity, this.directStrength, this.directSense, this.rememberedStrength, this.rememberedSense, (int[])this.strengths.clone()
         );
      }
   }

   private record ClueKey(String id, BloodhoundEvidenceAggregation.Sense sense, BloodhoundEvidenceAggregation.EvidenceKind kind) {
   }

   public record Evidence(
      String key,
      BloodhoundEvidenceAggregation.Sense sense,
      BloodhoundEvidenceAggregation.EvidenceKind kind,
      int value,
      int cap,
      boolean expired,
      boolean ignored
   ) {
   }

   public static enum EvidenceKind {
      DIRECT,
      REMEMBERED,
      SUPPORT;
   }

   public static enum Sense {
      BUILD,
      STORAGE,
      LIGHT,
      THINGS,
      ACTIVITY,
      PLAYERS;
   }
}
