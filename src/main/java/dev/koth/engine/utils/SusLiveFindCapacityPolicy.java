package dev.koth.engine.utils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

final class SusLiveFindCapacityPolicy {
   static final int MAX_ACTIVE_FINDINGS = 48;
   private final Map<Long, SusLiveTracker.Find> active = new LinkedHashMap<>();
   private final SusLiveFindAdmissionPolicy admission = new SusLiveFindAdmissionPolicy();

   SusLiveFindCapacityPolicy.Update update(List<SusLiveTracker.Find> findings, long now) {
      LinkedHashMap<Long, SusLiveTracker.Find> current = new LinkedHashMap<>();

      for (SusLiveTracker.Find finding : findings) {
         current.put(key(finding), finding);
      }

      this.active.keySet().removeIf(key -> !current.containsKey(key));

      for (Entry<Long, SusLiveTracker.Find> entry : this.active.entrySet()) {
         entry.setValue(current.get(entry.getKey()));
      }

      ArrayList<SusLiveTracker.Find> candidates = new ArrayList<>();

      for (SusLiveTracker.Find finding : findings) {
         if (!this.active.containsKey(key(finding)) && !this.admission.coolingDown(finding.chunkX(), finding.chunkZ(), now)) {
            candidates.add(finding);
         }
      }

      candidates.sort(Comparator.comparingDouble(SusLiveTracker.Find::score).reversed());
      ArrayList<SusLiveTracker.Find> fresh = new ArrayList<>();

      for (SusLiveTracker.Find candidate : candidates) {
         SusLiveFindAdmissionPolicy.Freshness freshness = this.admission.classify(candidate.chunkX(), candidate.chunkZ(), now);
         if (freshness != SusLiveFindAdmissionPolicy.Freshness.RATE_LIMITED) {
            if (this.active.size() >= 48) {
               Entry<Long, SusLiveTracker.Find> weakest = this.active
                  .entrySet()
                  .stream()
                  .min(Comparator.comparingDouble(entry -> entry.getValue().score()))
                  .orElse(null);
               if (weakest == null || !(candidate.score() > weakest.getValue().score())) {
                  break;
               }

               this.active.remove(weakest.getKey());
            }

            this.active.put(key(candidate), candidate);
            this.admission.recordAdmission(candidate.chunkX(), candidate.chunkZ(), now, freshness);
            if (freshness == SusLiveFindAdmissionPolicy.Freshness.FRESH) {
               fresh.add(candidate);
            }
         }
      }

      ArrayList<SusLiveTracker.Find> ordered = new ArrayList<>(this.active.values());
      ordered.sort(Comparator.comparingDouble(SusLiveTracker.Find::score).reversed());
      return new SusLiveFindCapacityPolicy.Update(List.copyOf(ordered), List.copyOf(fresh));
   }

   void clear() {
      this.active.clear();
      this.admission.clear();
   }

   private static long key(SusLiveTracker.Find finding) {
      return finding.chunkX() & 4294967295L | (long)finding.chunkZ() << 32;
   }

   record Update(List<SusLiveTracker.Find> activeFindings, List<SusLiveTracker.Find> freshFindings) {
   }
}
