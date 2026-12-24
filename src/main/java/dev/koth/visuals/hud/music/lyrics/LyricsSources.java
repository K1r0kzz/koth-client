package dev.koth.visuals.hud.music.lyrics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import dev.koth.visuals.annotations.Nullable;

final class LyricsSources {
   static final double WORD_LENGTH_OFF = 2.5;
   static final double LYRICSPLUS_LONGER = 5.43;
   private static final long SAME_AS_NEXT = 60L;

   private LyricsSources() {
   }

   static List<LyricsSources.Source> sources(LyricsService.Request request) {
      String encodedTitle = LyricsService.encode(LyricsService.cleanTitle(request.title()));
      String encodedArtist = LyricsService.encode(LyricsService.primaryArtist(request.artist()));
      String durationParam = request.durationMs() > 0L ? "&duration=" + request.durationMs() / 1000.0 : "";
      String lrclibUrl = "https://lrclib.net/api/get?track_name=" + LyricsService.encode(request.title()) + "&artist_name=" + LyricsService.encode(request.artist());
      if (!request.album().isBlank()) {
         lrclibUrl = lrclibUrl + "&album_name=" + LyricsService.encode(request.album());
      }

      String lyricsPlusQuery = "title=" + LyricsService.encode(request.title()) + "&artist=" + LyricsService.encode(request.artist());
      if (!request.album().isBlank()) {
         lyricsPlusQuery = lyricsPlusQuery + "&album=" + LyricsService.encode(request.album());
      }

      ArrayList sources = new ArrayList<>(
         List.of(
            new LyricsSources.Source("LRCLIB exact", lrclibUrl + durationParam, true, true, false, element -> element == null ? Lyrics.NONE : LyricsService.fromRecord(object(element))),
            new LyricsSources.Source(
               "LyricsPlus",
               "https://lyricsplus.binimum.org/v2/lyrics/get?" + lyricsPlusQuery + durationParam,
               false,
               true,
               true,
               element -> lyricsPlus(element, request),
               element -> lyricsPlus(element, request, Double.MAX_VALUE)
            )
         )
      );
      String searchQuery = "title=" + encodedTitle + "&artist=" + encodedArtist;
      if (!searchQuery.equals(lyricsPlusQuery)) {
         sources.add(
            new LyricsSources.Source(
               "LyricsPlus search",
               "https://lyricsplus.binimum.org/v2/lyrics/get?" + searchQuery + durationParam,
               false,
               false,
               true,
               element -> lyricsPlus(element, request),
               element -> lyricsPlus(element, request, Double.MAX_VALUE)
            )
         );
      }

      sources.addAll(
         List.of(
            new LyricsSources.Source(
               "LRCLIB search", "https://lrclib.net/api/search?track_name=" + encodedTitle + "&artist_name=" + encodedArtist, false, false, false, element -> match(element, request)
            ),
            new LyricsSources.Source("LRCLIB text search", "https://lrclib.net/api/search?q=" + encodedTitle + "+" + encodedArtist, false, false, false, element -> match(element, request)),
            new LyricsSources.Source("LrcAPI", "https://api.lrc.cx/jsonapi?title=" + encodedTitle + "&artist=" + encodedArtist, false, false, false, element -> lrcApi(element, request)),
            new LyricsSources.Source(
               "Better Lyrics",
               "https://api.betterlyrics.org/getLyrics?s="
                  + LyricsService.encode(request.title())
                  + "&a="
                  + LyricsService.encode(request.artist())
                  + "&al="
                  + LyricsService.encode(request.album())
                  + (request.durationMs() > 0L ? "&d=" + Math.round(request.durationMs() / 1000.0) : ""),
               false,
               false,
               false,
               element -> element == null ? Lyrics.NONE : TtmlParser.parse(LyricsService.string(object(element), "ttml"))
            ),
            new LyricsSources.Source(
               "lyrics.ovh", "https://api.lyrics.ovh/v1/" + encodedArtist.replace("+", "%20") + "/" + encodedTitle.replace("+", "%20"), false, false, false, LyricsSources::ovh
            )
         )
      );
      return List.copyOf(sources);
   }

   private static JsonObject object(JsonElement element) {
      if (!element.isJsonObject()) {
         throw new IllegalArgumentException("Expected a lyrics object");
      } else {
         JsonObject asJsonObject = element.getAsJsonObject();
         JsonElement errorElement = asJsonObject.get("error");
         if (errorElement != null && !errorElement.isJsonNull() && !errorElement.toString().equals("false")) {
            throw new IllegalArgumentException("Provider returned an error");
         } else {
            return asJsonObject;
         }
      }
   }

   private static Lyrics match(@Nullable JsonElement element, LyricsService.Request request) {
      if (element == null) {
         return Lyrics.NONE;
      } else if (!element.isJsonArray()) {
         throw new IllegalArgumentException("Expected lyrics search results");
      } else {
         JsonObject bestMatch = LyricsService.bestMatch(element.getAsJsonArray(), request);
         return bestMatch == null ? Lyrics.NONE : LyricsService.fromRecord(bestMatch);
      }
   }

   static Lyrics lrcApi(@Nullable JsonElement element, LyricsService.Request request) {
      if (element == null) {
         return Lyrics.NONE;
      } else if (!element.isJsonArray()) {
         throw new IllegalArgumentException("Expected LrcAPI results");
      } else {
         JsonArray array = new JsonArray();

         for (JsonElement entryElement : element.getAsJsonArray()) {
            if (entryElement.isJsonObject()) {
               JsonObject entryObject = entryElement.getAsJsonObject();
               JsonObject recordObject = new JsonObject();
               recordObject.addProperty("trackName", LyricsService.string(entryObject, "title"));
               recordObject.addProperty("artistName", LyricsService.string(entryObject, "artist"));
               recordObject.addProperty("albumName", LyricsService.string(entryObject, "album"));
               if (entryObject.has("duration")) {
                  recordObject.add("duration", entryObject.get("duration"));
               }

               recordObject.addProperty("syncedLyrics", LyricsService.string(entryObject, "lrc"));
               array.add(recordObject);
            }
         }

         return match(array, request);
      }
   }

   static Lyrics lyricsPlus(@Nullable JsonElement element, LyricsService.Request request) {
      return lyricsPlus(element, request, 2.5);
   }

   static Lyrics lyricsPlus(@Nullable JsonElement element, LyricsService.Request request, double tolerance) {
      if (element == null) {
         return Lyrics.NONE;
      } else {
         JsonObject lyricsObject = object(element);
         String text = LyricsService.string(lyricsObject, "type");
         if (!text.equalsIgnoreCase("Word") && !text.equalsIgnoreCase("Line")) {
            return Lyrics.NONE;
         } else if (lyricsObject.has("lyrics") && lyricsObject.get("lyrics").isJsonArray()) {
            JsonObject metadata = lyricsObject.has("metadata") && lyricsObject.get("metadata").isJsonObject() ? lyricsObject.getAsJsonObject("metadata") : new JsonObject();
            JsonObject recordObject = new JsonObject();
            recordObject.addProperty("trackName", LyricsService.string(metadata, "title"));
            recordObject.addProperty("artistName", LyricsService.string(metadata, "artist"));
            recordObject.addProperty("albumName", LyricsService.string(metadata, "album"));
            long totalDurationMs = TtmlParser.time(LyricsService.string(metadata, "totalDuration"));
            if (totalDurationMs > 0L) {
               double totalSeconds = totalDurationMs / 1000.0;
               double adjustedSeconds = totalSeconds - 5.43;
               double requestSeconds = request.durationMs() / 1000.0;
               recordObject.addProperty("duration", requestSeconds > 0.0 && Math.abs(adjustedSeconds - requestSeconds) < Math.abs(totalSeconds - requestSeconds) ? adjustedSeconds : totalSeconds);
            }

            ArrayList<dev.koth.visuals.hud.music.lyrics.Lyrics.Line> lines = new ArrayList<>();

            for (JsonElement lineElement : lyricsObject.getAsJsonArray("lyrics")) {
               if (lineElement.isJsonObject()) {
                  JsonObject lineObject = lineElement.getAsJsonObject();
                  double lineTime = LyricsService.number(lineObject, "time");
                  String lineText = LyricsService.string(lineObject, "text");
                  if (!(lineTime < 0.0) && !(lineTime > 8.64E7) && !lineText.isBlank()) {
                     double lineDuration = LyricsService.number(lineObject, "duration");
                     long lineEndMs = lineDuration > 0.0 ? (long)(lineTime + lineDuration) : -1L;
                     ArrayList<dev.koth.visuals.hud.music.lyrics.Lyrics.WordTiming> arrayList = new ArrayList<>();
                     StringBuilder builder = new StringBuilder();
                     long cursorMs = (long)lineTime;
                     if (lineObject.has("syllabus") && lineObject.get("syllabus").isJsonArray()) {
                        for (JsonElement syllableElement : lineObject.getAsJsonArray("syllabus")) {
                           if (syllableElement.isJsonObject()) {
                              JsonObject syllableObject = syllableElement.getAsJsonObject();
                              double syllableTime = LyricsService.number(syllableObject, "time");
                              String syllableText = LyricsService.string(syllableObject, "text");
                              if (!(syllableTime < 0.0) && !(syllableTime > 8.64E7) && !syllableText.isEmpty()) {
                                 long syllableStartMs = Math.max(cursorMs, (long)syllableTime);
                                 double syllableDuration = LyricsService.number(syllableObject, "duration");
                                 long syllableEndMs = syllableDuration > 0.0 ? (long)(syllableTime + syllableDuration) : -1L;
                                 arrayList.add(new Lyrics.WordTiming(syllableStartMs, syllableText, syllableEndMs > syllableStartMs ? syllableEndMs : -1L));
                                 cursorMs = syllableStartMs;
                                 builder.append(syllableText);
                                 lineEndMs = Math.max(lineEndMs, syllableEndMs);
                              }
                           }
                        }
                     }

                     if (!builder.toString().strip().equals(lineText.strip())) {
                        arrayList.clear();
                     }

                     lines.add(new Lyrics.Line((long)lineTime, lineText, List.copyOf(arrayList), lineEndMs));
                  }
               }
            }

            lines.sort(Comparator.comparingLong(Lyrics.Line::startMs));

            for (int index = 0; index + 1 < lines.size(); index++) {
               Lyrics.Line line = lines.get(index);
               if (line.hasEnd() && Math.abs(line.endMs() - (lines.get(index + 1)).startMs()) <= 60L && !line.wordTimed()) {
                  lines.set(index, new Lyrics.Line(line.startMs(), line.text(), line.words(), -1L));
               }
            }

            recordObject.addProperty("syncedLyrics", LyricsService.toLrc(new Lyrics(Lyrics.Kind.SYNCED, lines, "")));
            JsonArray array = new JsonArray();
            array.add(recordObject);
            JsonObject bestMatch = LyricsService.bestMatch(array, request, tolerance);
            return bestMatch == null ? Lyrics.NONE : LyricsService.fromRecord(bestMatch);
         } else {
            return Lyrics.NONE;
         }
      }
   }

   private static Lyrics ovh(@Nullable JsonElement element) {
      if (element == null) {
         return Lyrics.NONE;
      } else {
         String lyricsText = LyricsService.string(object(element), "lyrics").strip();
         if (lyricsText.isEmpty()) {
            return Lyrics.NONE;
         } else {
            Lyrics parsed = ClientBridge.lrcParserParse(lyricsText);
            return parsed.synced() ? parsed : Lyrics.unsynced(lyricsText);
         }
      }
   }

   record Source(
      String name,
      String url,
      boolean exact,
      boolean first,
      boolean words,
      Function<JsonElement, Lyrics> parse,
      @Nullable Function<JsonElement, Lyrics> otherRecording
   ) {
      Source(String name, String url, boolean exact, boolean first, boolean words, Function<JsonElement, Lyrics> parse) {
         this(name, url, exact, first, words, parse, null);
      }
   }
}
