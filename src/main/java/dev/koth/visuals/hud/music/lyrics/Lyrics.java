package dev.koth.visuals.hud.music.lyrics;

import java.util.List;

public final class Lyrics {
   public static final Lyrics NONE = new Lyrics(Lyrics.Kind.NONE, List.of(), "");
   public static final Lyrics INSTRUMENTAL = new Lyrics(Lyrics.Kind.INSTRUMENTAL, List.of(), "");
   private final Lyrics.Kind kind;
   private final List<Lyrics.Line> lines;
   private final String plain;
   public float pace = -1.0F;

   public Lyrics(Lyrics.Kind kind, List<Lyrics.Line> lines, String plain) {
      this.kind = kind;
      this.lines = List.copyOf(lines);
      this.plain = plain;
   }

   public static Lyrics unsynced(String plain) {
      return new Lyrics(Lyrics.Kind.UNSYNCED, List.of(), plain);
   }

   public Lyrics.Kind kind() {
      return this.kind;
   }

   public boolean synced() {
      return this.kind == Lyrics.Kind.SYNCED && !this.lines.isEmpty();
   }

   public boolean wordTimed() {
      int lineCount = 0;
      int timedCount = 0;

      for (Lyrics.Line line : this.lines) {
         if (!line.isBreak()) {
            lineCount++;
            timedCount += line.wordTimed() ? 1 : 0;
         }
      }

      return lineCount > 0 && timedCount * 2 >= lineCount;
   }

   public List<Lyrics.Line> lines() {
      return this.lines;
   }

   public String plain() {
      return this.plain;
   }

   public int indexAt(long timeMs) {
      int low = 0;
      int high = this.lines.size() - 1;
      int found = -1;

      while (low <= high) {
         int mid = low + high >>> 1;
         if (this.lines.get(mid).startMs() <= timeMs) {
            found = mid;
            low = mid + 1;
         } else {
            high = mid - 1;
         }
      }

      return found;
   }

   public long nextStart(int index, long fallback) {
      return index + 1 < this.lines.size() ? this.lines.get(index + 1).startMs() : fallback;
   }

   public record WordTiming(long startMs, String text, long endMs) {
      public WordTiming(long startMs, String text) {
         this(startMs, text, -1L);
      }

      public boolean hasEnd() {
         return this.endMs > this.startMs;
      }
   }

   public static enum Kind {
      SYNCED,
      UNSYNCED,
      INSTRUMENTAL,
      NONE;
   }

   public record Line(long startMs, String text, List<Lyrics.WordTiming> words, long endMs) {
      public Line(long startMs, String text, List<Lyrics.WordTiming> wordTimings) {
         this(startMs, text, wordTimings, -1L);
      }

      public boolean isBreak() {
         return this.text.isBlank();
      }

      public boolean wordTimed() {
         return !this.words.isEmpty();
      }

      public boolean hasEnd() {
         return this.endMs > this.startMs;
      }
   }
}
