package dev.koth.visuals.hud.music.lyrics;

import java.util.ArrayList;
import java.util.List;
import dev.koth.visuals.annotations.Nullable;

final class WordTimingMerger {
   private static final long NEAR = 3000L;
   private static final int AGREE = 3;

   private WordTimingMerger() {
   }

   @Nullable
   static Lyrics wordsOnto(Lyrics base, Lyrics timed) {
      List<Lyrics.Line> lines = base.lines();
      ArrayList<Lyrics.Line> wordLines = new ArrayList<>();

      for (Lyrics.Line line : timed.lines()) {
         if (line.wordTimed()) {
            wordLines.add(line);
         }
      }

      if (wordLines.isEmpty()) {
         return null;
      } else {
         ArrayList<Long> offsets = new ArrayList<>();

         for (Lyrics.Line baseLine : lines) {
            if (!baseLine.isBreak()) {
               String normalize = LyricsService.normalize(baseLine.text());
               Lyrics.Line match = null;
               int matchCount = 0;

               for (Lyrics.Line wordLine : wordLines) {
                  if (LyricsService.normalize(wordLine.text()).equals(normalize)) {
                     match = wordLine;
                     matchCount++;
                  }
               }

               if (matchCount == 1 && occurrences(lines, normalize) == 1) {
                  offsets.add(baseLine.startMs() - match.startMs());
               }
            }
         }

         if (offsets.size() < 3) {
            return null;
         } else {
            offsets.sort(null);
            long medianOffset = offsets.get(offsets.size() / 2);
            ArrayList retimed = new ArrayList(lines.size());

            for (int i = 0; i < lines.size(); i++) {
               Lyrics.Line currentLine = lines.get(i);
               Lyrics.Line nearestLine = !currentLine.isBreak() && !currentLine.wordTimed() ? nearest(wordLines, currentLine, medianOffset) : null;
               long nextStart = base.nextStart(i, Long.MAX_VALUE);
               Lyrics.Line retimedLine = nearestLine == null ? null : retime(currentLine, nearestLine, nextStart);
               retimed.add(retimedLine != null ? retimedLine : currentLine);
            }

            return new Lyrics(Lyrics.Kind.SYNCED, retimed, base.plain());
         }
      }
   }

   private static int occurrences(List<Lyrics.Line> lines, String normalize) {
      int count = 0;

      for (Lyrics.Line line : lines) {
         if (!line.isBreak() && LyricsService.normalize(line.text()).equals(normalize)) {
            count++;
         }
      }

      return count;
   }

   @Nullable
   private static Lyrics.Line nearest(List<Lyrics.Line> wordLines, Lyrics.Line currentLine, long offset) {
      String normalize = LyricsService.normalize(currentLine.text());
      Lyrics.Line best = null;
      long bestDistance = 3000L;

      for (Lyrics.Line line : wordLines) {
         long distance = Math.abs(line.startMs() + offset - currentLine.startMs());
         if (distance <= bestDistance && LyricsService.normalize(line.text()).equals(normalize)) {
            best = line;
            bestDistance = distance;
         }
      }

      return best;
   }

   @Nullable
   private static Lyrics.Line retime(Lyrics.Line baseLine, Lyrics.Line timedLine, long limit) {
      String[] parts = words(baseLine.text());
      long[][] times = wordTimes(timedLine);
      if (times != null && times.length == parts.length && parts.length != 0) {
         long offset = baseLine.startMs() - timedLine.startMs();
         long maxEnd = limit == Long.MAX_VALUE ? Long.MAX_VALUE : limit - 1L;
         ArrayList<dev.koth.visuals.hud.music.lyrics.Lyrics.WordTiming> arrayList = new ArrayList<>(parts.length);
         long cursor = baseLine.startMs();

         for (int i = 0; i < parts.length; i++) {
            long start = Math.max(cursor, Math.min(maxEnd, times[i][0] + offset));
            long end = times[i][1] > 0L ? Math.min(maxEnd, times[i][1] + offset) : -1L;
            arrayList.add(new Lyrics.WordTiming(start, i + 1 < parts.length ? parts[i] + " " : parts[i], end > start ? end : -1L));
            cursor = start;
         }

         long endTime = timedLine.hasEnd() ? Math.min(maxEnd, timedLine.endMs() + offset) : -1L;
         return new Lyrics.Line(baseLine.startMs(), baseLine.text(), List.copyOf(arrayList), endTime > baseLine.startMs() ? endTime : -1L);
      } else {
         return null;
      }
   }

   private static String[] words(String text) {
      String stripped = text.strip();
      return stripped.isEmpty() ? new String[0] : stripped.split("\\s+");
   }

   @Nullable
   private static long[][] wordTimes(Lyrics.Line timedLine) {
      String text = timedLine.text();
      String[] parts = words(text);
      long[][] times = new long[parts.length][2];
      List list = timedLine.words();
      int[] wordStarts = new int[list.size()];
      int searchFrom = 0;

      for (int i = 0; i < list.size(); i++) {
         String strip = ((Lyrics.WordTiming)list.get(i)).text().strip();
         int position = text.indexOf(strip, searchFrom);
         if (strip.isEmpty() || position < 0) {
            return null;
         }

         wordStarts[i] = position;
         searchFrom = position + strip.length();
      }

      int from = 0;

      for (int j = 0; j < parts.length; j++) {
         int partStart = text.indexOf(parts[j], from);
         if (partStart < 0) {
            return null;
         }

         int partEnd = partStart + parts[j].length();
         from = partEnd;
         int firstWord = -1;
         int lastWord = -1;

         for (int k = 0; k < wordStarts.length; k++) {
            if (wordStarts[k] <= partStart) {
               firstWord = k;
            }

            if (wordStarts[k] < partEnd) {
               lastWord = k;
            }
         }

         if (firstWord < 0) {
            return null;
         }

         times[j][0] = ((Lyrics.WordTiming)list.get(firstWord)).startMs();
         times[j][1] = lastWord >= 0 && ((Lyrics.WordTiming)list.get(lastWord)).hasEnd() ? ((Lyrics.WordTiming)list.get(lastWord)).endMs() : -1L;
      }

      return times;
   }
}
