package dev.koth.visuals.packages.client.lyrics.sync;

import dev.koth.visuals.hud.music.lyrics.Lyrics;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LrcParser {
   private static final Pattern TAG = Pattern.compile("^\\[([^\\]]*)]");
   private static final Pattern TIME = Pattern.compile(
      "^\\s*(\\d{1,4}):(\\d{1,2})(?:[.:](\\d{1,3}))?\\s*$"
   );
   private static final Pattern WORD = Pattern.compile(
      "<(\\d{1,4}):(\\d{1,2})(?:[.:](\\d{1,3}))?>"
   );
   private static final Pattern OFFSET = Pattern.compile(
      "^\\s*offset\\s*:\\s*([+-]?\\d+)\\s*$", 2
   );

   private LrcParser() {
   }

   public static Lyrics parse(String text) {
      ArrayList<Lyrics.Line> lines = new ArrayList<>();
      long time = 0L;

      for (String rawLine : text.split("\r\n|\r|\n")) {
         String strip = rawLine.strip();
         ArrayList<Long> longs = new ArrayList<>(2);

         Matcher matcher;
         while ((matcher = TAG.matcher(strip)).find()) {
            String group = matcher.group(1);
            Matcher parseMatcher = TIME.matcher(group);
            if (parseMatcher.matches()) {
               longs.add(millis(parseMatcher.group(1), parseMatcher.group(2), parseMatcher.group(3)));
            } else {
               Matcher otherMatcher = OFFSET.matcher(group);
               if (otherMatcher.matches()) {
                  try {
                     time = Long.parseLong(otherMatcher.group(1).replace("+", ""));
                  } catch (NumberFormatException numberFormatException) {
                  }
               }
            }

            strip = strip.substring(matcher.end());
         }

         if (!longs.isEmpty()) {
            LrcParser.ParsedLine parsedLine = words(strip);
            String clean = clean(WORD.matcher(strip).replaceAll(""));
            long minEnd = Long.MIN_VALUE;
            long end = parsedLine.words().isEmpty() ? parsedLine.end() : parsedLine.words().getFirst().startMs();

            for (long parseMinEnd : longs) {
               if (end >= 0L && parseMinEnd <= end && parseMinEnd > minEnd) {
                  minEnd = parseMinEnd;
               }
            }

            for (long start : longs) {
               long deltaTime = minEnd == Long.MIN_VALUE ? 0L : start - minEnd;
               lines.add(new Lyrics.Line(start, clean, moved(parsedLine.words(), deltaTime), parsedLine.end() >= 0L ? parsedLine.end() + deltaTime : -1L));
            }
         }
      }

      if (lines.isEmpty()) {
         return Lyrics.NONE;
      } else {
         long deltaTime = -time;
         ArrayList<Lyrics.Line> parseLines = new ArrayList<>(lines.size());
         lines.sort(Comparator.comparingLong(Lyrics.Line::startMs));

         for (Lyrics.Line line : lines) {
            long startMs = Math.max(0L, line.startMs() + deltaTime);
            List list = moved(line.words(), deltaTime);
            long endMs = line.endMs() >= 0L ? Math.max(startMs, line.endMs() + deltaTime) : -1L;
            if (!line.isBreak() || parseLines.isEmpty() || !(parseLines.getLast()).isBreak()) {
               parseLines.add(new Lyrics.Line(startMs, line.text(), List.copyOf(list), endMs));
            }
         }

         boolean totalIsBreak = false;

         for (Lyrics.Line line : parseLines) {
            totalIsBreak |= !line.isBreak();
         }

         return totalIsBreak ? new Lyrics(Lyrics.Kind.SYNCED, parseLines, "") : Lyrics.NONE;
      }
   }

   private static LrcParser.ParsedLine words(String strip) {
      Matcher matcher = WORD.matcher(strip);
      ArrayList<Lyrics.WordTiming> wordTimings = new ArrayList<>();
      long maxStartMs = -1L;

      int end;
      for (end = 0; matcher.find(); end = matcher.end()) {
         if (maxStartMs >= 0L) {
            segment(wordTimings, maxStartMs, strip.substring(end, matcher.start()));
         }

         maxStartMs = millis(matcher.group(1), matcher.group(2), matcher.group(3));
      }

      long time = -1L;
      if (maxStartMs >= 0L) {
         time = clean(strip.substring(end), false).isEmpty() ? maxStartMs : -1L;
         segment(wordTimings, maxStartMs, strip.substring(end));
      }

      return new LrcParser.ParsedLine((List<Lyrics.WordTiming>)(wordTimings.size() > 1 ? wordTimings : List.of()), time);
   }

   private static void segment(List<Lyrics.WordTiming> wordTimings, long maxStartMs, String substring) {
      String text = clean(substring, false);
      if (!text.isEmpty()) {
         wordTimings.add(new Lyrics.WordTiming(maxStartMs, text));
      } else {
         if (!wordTimings.isEmpty()) {
            Lyrics.WordTiming wordTiming = wordTimings.getLast();
            if (maxStartMs > wordTiming.startMs() && !wordTiming.hasEnd()) {
               wordTimings.set(wordTimings.size() - 1, new Lyrics.WordTiming(wordTiming.startMs(), wordTiming.text(), maxStartMs));
            }
         }
      }
   }

   private static List<Lyrics.WordTiming> moved(List<Lyrics.WordTiming> words, long deltaTime) {
      if (deltaTime != 0L && !words.isEmpty()) {
         ArrayList<Lyrics.WordTiming> arrayList = new ArrayList<>(words.size());

         for (Lyrics.WordTiming word : words) {
            arrayList.add(new Lyrics.WordTiming(Math.max(0L, word.startMs() + deltaTime), word.text(), word.hasEnd() ? Math.max(0L, word.endMs() + deltaTime) : -1L));
         }

         return arrayList;
      } else {
         return words;
      }
   }

   private static long millis(String group, String text, String millisGroup) {
      long millis = Long.parseLong(group) * 60000L + Long.parseLong(text) * 1000L;
      if (millisGroup != null && !millisGroup.isEmpty()) {
         millis += switch (millisGroup.length()) {
            case 1 -> Long.parseLong(millisGroup) * 100L;
            case 2 -> Long.parseLong(millisGroup) * 10L;
            default -> Long.parseLong(millisGroup);
         };
      }

      return millis;
   }

   private static String clean(String replaceAll) {
      return clean(replaceAll, true);
   }

   private static String clean(String substring, boolean trim) {
      StringBuilder builder = new StringBuilder(substring.length());
      boolean pendingSpace = false;
      int minSubstringLength = 0;

      while (minSubstringLength < substring.length()) {
         int codePointAt = substring.codePointAt(minSubstringLength);
         minSubstringLength += Character.charCount(codePointAt);
         if (Character.isWhitespace(codePointAt) || codePointAt == 160) {
            pendingSpace = true;
         } else if (!Character.isISOControl(codePointAt)) {
            if (pendingSpace && !builder.isEmpty()) {
               builder.append(' ');
            }

            pendingSpace = false;
            builder.appendCodePoint(codePointAt);
         }
      }

      if (pendingSpace && !trim && !builder.isEmpty()) {
         builder.append(' ');
      }

      return builder.toString();
   }

   private record ParsedLine(List<Lyrics.WordTiming> words, long end) {
   }
}
