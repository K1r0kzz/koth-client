package dev.koth.engine.categories.donutsmp;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

final class SusV2ZoneNoticePolicy {
   private SusV2ZoneNoticePolicy() {
   }

   static List<SusV2ZoneNoticePolicy.Notice> select(
      List<SusV2ZoneNoticePolicy.Candidate> candidates, List<? extends Set<Long>> zones, Set<Long> announcedChunks
   ) {
      ArrayList<SusV2ZoneNoticePolicy.Candidate> ordered = new ArrayList<>(candidates);
      ordered.sort(Comparator.comparingDouble(SusV2ZoneNoticePolicy.Candidate::score).reversed());
      ArrayList<SusV2ZoneNoticePolicy.Notice> notices = new ArrayList<>();

      for (SusV2ZoneNoticePolicy.Candidate candidate : ordered) {
         Set<Long> zone = Set.of(candidate.chunkKey());

         for (Set<Long> possibleZone : zones) {
            if (possibleZone.contains(candidate.chunkKey())) {
               zone = possibleZone;
               break;
            }
         }

         boolean anotherMemberWasAnnounced = false;

         for (long chunkKey : zone) {
            if (chunkKey != candidate.chunkKey() && announcedChunks.contains(chunkKey)) {
               anotherMemberWasAnnounced = true;
               break;
            }
         }

         announcedChunks.add(candidate.chunkKey());
         if (!anotherMemberWasAnnounced) {
            notices.add(new SusV2ZoneNoticePolicy.Notice(candidate));
         }
      }

      return List.copyOf(notices);
   }

   static List<SusV2ZoneNoticePolicy.Notice> limitPerMinute(List<SusV2ZoneNoticePolicy.Notice> notices, ArrayDeque<Long> emittedAt, long now) {
      while (!emittedAt.isEmpty() && now >= emittedAt.peekFirst() && now - emittedAt.peekFirst() >= 60000L) {
         emittedAt.removeFirst();
      }

      ArrayList<SusV2ZoneNoticePolicy.Notice> accepted = new ArrayList<>(Math.min(3, notices.size()));

      for (SusV2ZoneNoticePolicy.Notice notice : notices) {
         if (emittedAt.size() >= 3) {
            break;
         }

         emittedAt.addLast(now);
         accepted.add(notice);
      }

      return List.copyOf(accepted);
   }

   record Candidate(long chunkKey, double centerX, double centerZ, float score, String reason) {
   }

   record Notice(SusV2ZoneNoticePolicy.Candidate candidate) {
   }
}
