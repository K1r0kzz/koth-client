package dev.koth.visuals.hud.music.lyrics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import dev.koth.visuals.annotations.Nullable;

public final class LyricsService {
   private static final int CACHE_VERSION = 4;
   private static final long FORGET_NONE_AFTER = Duration.ofHours(6L).toMillis();
   private static final long FORGET_PLAIN_AFTER = Duration.ofDays(1L).toMillis();
   private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5L);
   private static final long GONE_FOR = Duration.ofHours(1L).toMillis();
   private static final long[] RETRIES = new long[]{600L, 1500L};
   private static final long RETRY_WAIT_MAX = 2500L;
   private static final long COOLDOWN = Duration.ofSeconds(8L).toMillis();
   private static final long COOLDOWN_MAX = Duration.ofMinutes(1L).toMillis();
   private static final int DISK_ENTRIES = 600;
   private static final Pattern VERSION = Pattern.compile(
      "(?i)\\s+[-–—]\\s+(?:\\d{4}\\s+)?(?:remaster|re-?master|live|radio|single|album|edit|mono|stereo|version|acoustic|from|feat|with|bonus|deluxe|original|extended|re-?recorded|sped|slowed|instrumental|demo|mix|remix|bonus).*$"
   );
   private static final Pattern FEATURE = Pattern.compile("(?i)\\s*[(\\[](?:feat\\.?|ft\\.?|featuring|with|prod\\.?)\\s[^)\\]]*[)\\]]");
   private static final Pattern PAREN_VERSION = Pattern.compile(
      "(?i)\\s*[(\\[](?:\\d{4}\\s+)?(?:re-?master(?:ed)?|remaster(?:ed)?|radio edit|single version|album version|mono|stereo)(?:\\s[^)\\]]*)?[)\\]]"
   );
   static final double MAX_LENGTH_OFF = 4.0;
   private static final Pattern ARTIST_SPLIT = Pattern.compile("(?i)\\s*(?:,|;|&|/|\\sfeat\\.?\\s|\\sft\\.?\\s|\\sx\\s|\\sand\\s|\\sen\\s)\\s*");
   private final LyricsService.Transport transport;
   private final long[] retries;
   private final String userAgent;
   @Nullable
   private final Path cache;
   @Nullable
   private final Consumer<String> log;
   private final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "KOTH Lyrics");
      thread.setDaemon(true);
      return thread;
   });
   private final AtomicLong generation = new AtomicLong();
   private final Map<String, Long> cooldowns = new LinkedHashMap<>();
   private final Map<String, Long> gone = new LinkedHashMap<>();
   private final Map<String, LyricsService.CacheEntry> memory = new LinkedHashMap<String, LyricsService.CacheEntry>(64, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, LyricsService.CacheEntry> entry) {
         return this.size() > 48;
      }
   };

   public LyricsService(String userAgent, @Nullable Path now, @Nullable Consumer<String> log) {
      this(userAgent, now, log, network());
   }

   LyricsService(String userAgent, @Nullable Path now, @Nullable Consumer<String> log, LyricsService.Transport network) {
      this(userAgent, now, log, network, RETRIES);
   }

   LyricsService(String userAgent, @Nullable Path cache, @Nullable Consumer<String> log, LyricsService.Transport network, long[] retryDelays) {
      this.userAgent = userAgent;
      this.cache = cache;
      this.log = log;
      this.transport = network;
      this.retries = retryDelays.clone();
   }

   private static LyricsService.Transport network() {
      HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3L)).followRedirects(Redirect.NORMAL).build();
      return request -> {
         CompletableFuture<java.net.http.HttpResponse<String>> future = httpClient.sendAsync(request, BodyHandlers.ofString(StandardCharsets.UTF_8));
         CompletableFuture responseFuture = future.thenApply(
            response -> new LyricsService.Response(response.statusCode(), response.body(), response.headers().firstValue("Retry-After").orElse(""))
         );
         responseFuture.whenComplete((item, error) -> {
            if (responseFuture.isCancelled()) {
               future.cancel(true);
            }
         });
         return responseFuture;
      };
   }

   @Nullable
   public synchronized Lyrics cached(LyricsService.Request request) {
      LyricsService.CacheEntry cacheEntry = this.memory.get(request.key());
      if (cacheEntry != null && cacheEntry.expiresAt() > System.currentTimeMillis()) {
         return cacheEntry.upgrade() ? null : cacheEntry.lyrics();
      } else {
         this.memory.remove(request.key());
         return null;
      }
   }

   public synchronized boolean wordsPending(LyricsService.Request request) {
      LyricsService.CacheEntry cacheEntry = this.memory.get(request.key());
      return cacheEntry != null && cacheEntry.upgrade();
   }

   public CompletableFuture<Lyrics> lookup(LyricsService.Request request) {
      long generation = this.generation.incrementAndGet();
      Lyrics cached = this.cached(request);
      if (cached != null) {
         return CompletableFuture.completedFuture(cached);
      } else {
         CompletableFuture future = new CompletableFuture();
         CompletableFuture.runAsync(() -> {
            try {
               LyricsService.CacheEntry resolve = this.resolve(request, generation);
               synchronized (this) {
                  this.checkCurrent(generation);
                  this.memory.put(request.key(), resolve);
               }

               future.complete(resolve.lyrics());
            } catch (LyricsService.Cancelled cancelled) {
               future.cancel(false);
            } catch (Throwable error) {
               future.completeExceptionally(error);
            }
         }, this.worker);
         return future;
      }
   }

   private void checkCurrent(long generation) {
      if (generation != this.generation.get()) {
         throw new LyricsService.Cancelled();
      }
   }

   private LyricsService.CacheEntry resolve(LyricsService.Request request, long generation) throws LyricsService.FetchException {
      this.checkCurrent(generation);
      LyricsService.CacheEntry disk = this.readDisk(request);
      if (disk != null && !disk.upgrade()) {
         return disk;
      } else if (disk != null) {
         Lyrics wordTimed = this.wordTimed(request, disk.lyrics(), generation);
         this.checkCurrent(generation);
         if (wordTimed != null) {
            LyricsService.CacheEntry upgradedEntry = new LyricsService.CacheEntry(wordTimed.synced() ? wordTimed : disk.lyrics(), disk.expiresAt());
            this.writeDisk(request, upgradedEntry);
            return upgradedEntry;
         } else {
            return disk;
         }
      } else {
         LyricsService.FetchResult fetch = this.fetch(request, generation);
         this.checkCurrent(generation);
         if (!fetch.complete()) {
            throw new LyricsService.FetchException("Some lyrics sources could not be checked; retry later", fetch.lyrics());
         } else {
            boolean upgrade = fetch.lyrics().synced() && !fetch.lyrics().wordTimed() && !fetch.wordsAsked();
            LyricsService.CacheEntry freshEntry = new LyricsService.CacheEntry(fetch.lyrics(), expiry(fetch.lyrics(), System.currentTimeMillis()), upgrade);
            this.writeDisk(request, freshEntry);
            return freshEntry;
         }
      }
   }

   @Nullable
   private Lyrics wordTimed(LyricsService.Request request, Lyrics lyrics, long generation) {
      boolean allSourcesOk = true;

      for (LyricsSources.Source source : LyricsSources.sources(request)) {
         if (source.words()) {
            try {
               JsonElement receive = this.receive(this.send(source.url(), generation), generation);
               Lyrics wordTimedLyrics = source.parse().apply(receive);
               if (wordTimedLyrics.synced() && wordTimedLyrics.wordTimed()) {
                  return wordTimedLyrics;
               }

               Lyrics merged = otherRecording(source, receive, lyrics);
               if (merged != null) {
                  return merged;
               }
            } catch (LyricsService.Cancelled cancelled) {
               throw cancelled;
            } catch (RuntimeException | LyricsService.FetchException fetchException) {
               allSourcesOk = false;
            }
         }
      }

      return allSourcesOk ? Lyrics.NONE : null;
   }

   private LyricsService.FetchResult fetch(LyricsService.Request request, long generation) throws LyricsService.FetchException {
      if (!request.title().isBlank() && !request.artist().isBlank()) {
         List<LyricsSources.Source> fetchSources = LyricsSources.sources(request);
         Lyrics fallback = Lyrics.NONE;
         boolean complete = true;
         ArrayList<dev.koth.visuals.hud.music.lyrics.LyricsSources.Source> sources = new ArrayList<>();
         ArrayList<LyricsService.PendingRequest> pending = new ArrayList();

         try {
            for (LyricsSources.Source source : fetchSources) {
               if (source.first()) {
                  sources.add(source);
                  pending.add(this.send(source.url(), generation));
               }
            }
         } catch (LyricsService.Cancelled cancelled) {
            pending.forEach(LyricsService.PendingRequest::cancel);
            throw cancelled;
         }

         ArrayList<Lyrics> parsedLyrics = new ArrayList();
         ArrayList payloads = new ArrayList();
         boolean wordsAsked = true;
         boolean gotWordTimed = false;
         boolean gotWords = false;

         for (int i = 0; i < sources.size(); i++) {
            LyricsSources.Source source = sources.get(i);

            try {
               JsonElement json = this.receive(pending.get(i), generation);
               Lyrics parsed = source.parse().apply(json);
               payloads.add(json);
               parsedLyrics.add(parsed);
               gotWordTimed |= parsed.synced() && parsed.wordTimed();
               gotWords |= source.words() && json != null;
            } catch (LyricsService.Cancelled cancelled) {
               pending.forEach(LyricsService.PendingRequest::cancel);
               throw cancelled;
            } catch (RuntimeException | LyricsService.FetchException error) {
               payloads.add(null);
               parsedLyrics.add(null);
               complete = false;
               wordsAsked &= !source.words();
               this.logFailure(source, error);
            }
         }

         for (LyricsSources.Source source : fetchSources) {
            if (!gotWordTimed && !gotWords && !source.first() && source.words()) {
               sources.add(source);

               try {
                  JsonElement json = this.receive(this.send(source.url(), generation), generation);
                  Lyrics parsed = source.parse().apply(json);
                  payloads.add(json);
                  parsedLyrics.add(parsed);
                  gotWordTimed = parsed.synced() && parsed.wordTimed();
               } catch (LyricsService.Cancelled cancelled) {
                  throw cancelled;
               } catch (RuntimeException | LyricsService.FetchException error) {
                  payloads.add(null);
                  parsedLyrics.add(null);
                  complete = false;
                  wordsAsked = false;
                  this.logFailure(source, error);
               }
            }
         }

         for (Lyrics parsedLyric : parsedLyrics) {
            if (parsedLyric != null && parsedLyric.synced() && parsedLyric.wordTimed()) {
               return new LyricsService.FetchResult(parsedLyric, true);
            }
         }

         for (int j = 0; j < sources.size(); j++) {
            Lyrics exactLyrics = parsedLyrics.get(j);
            if (exactLyrics != null && (sources.get(j)).exact() && exactLyrics.synced()) {
               for (int k = 0; k < sources.size(); k++) {
                  Lyrics merged = otherRecording(sources.get(k), (JsonElement)payloads.get(k), exactLyrics);
                  if (merged != null) {
                     return new LyricsService.FetchResult(merged, true);
                  }
               }
            }
         }

         for (Lyrics lyrics : parsedLyrics) {
            if (lyrics != null && lyrics.synced() && endsKnown(lyrics)) {
               return new LyricsService.FetchResult(lyrics, true, wordsAsked);
            }
         }

         for (boolean wantExact : new boolean[]{true, false}) {
            for (int minSourcesCount = 0; minSourcesCount < sources.size(); minSourcesCount++) {
               Lyrics parsedLyric = parsedLyrics.get(minSourcesCount);
               if (parsedLyric != null && parsedLyric.synced() && (!wantExact || (sources.get(minSourcesCount)).exact())) {
                  return new LyricsService.FetchResult(parsedLyric, true, wordsAsked);
               }
            }
         }

         for (int index = 0; index < sources.size(); index++) {
            Lyrics parsedLyric = parsedLyrics.get(index);
            if (parsedLyric != null && (sources.get(index)).exact() && parsedLyric.kind() == Lyrics.Kind.INSTRUMENTAL) {
               return new LyricsService.FetchResult(parsedLyric, true);
            }

            if (parsedLyric != null && fallback.kind() == Lyrics.Kind.NONE && parsedLyric.kind() == Lyrics.Kind.UNSYNCED) {
               fallback = parsedLyric;
            }
         }

         for (LyricsSources.Source source : fetchSources) {
            if (!sources.contains(source)) {
               this.checkCurrent(generation);

               try {
                  Lyrics parsed = source.parse().apply(this.receive(this.send(source.url(), generation), generation));
                  if (parsed.synced() || source.exact() && parsed.kind() == Lyrics.Kind.INSTRUMENTAL) {
                     return new LyricsService.FetchResult(parsed, true, wordsAsked);
                  }

                  if (fallback.kind() == Lyrics.Kind.NONE && parsed.kind() == Lyrics.Kind.UNSYNCED) {
                     fallback = parsed;
                  }
               } catch (LyricsService.Cancelled cancelled) {
                  throw cancelled;
               } catch (RuntimeException | LyricsService.FetchException error) {
                  complete = false;
                  this.logFailure(source, error);
               }
            }
         }

         if (fallback.kind() == Lyrics.Kind.NONE && !complete) {
            throw new LyricsService.FetchException("Some lyrics sources could not be checked; retry later");
         } else {
            return new LyricsService.FetchResult(fallback, complete);
         }
      } else {
         return new LyricsService.FetchResult(Lyrics.NONE, true);
      }
   }

   private static boolean endsKnown(Lyrics lyrics) {
      int lineCount = 0;
      int endCount = 0;

      for (Lyrics.Line line : lyrics.lines()) {
         if (!line.isBreak()) {
            lineCount++;
            endCount += line.hasEnd() ? 1 : 0;
         }
      }

      return lineCount > 0 && endCount * 2 >= lineCount;
   }

   @Nullable
   private static Lyrics otherRecording(LyricsSources.Source source, @Nullable JsonElement receive, Lyrics exactLyrics) {
      if (source.otherRecording() != null && receive != null && exactLyrics.synced() && !exactLyrics.wordTimed()) {
         try {
            Lyrics words = source.otherRecording().apply(receive);
            if (words.synced() && words.wordTimed()) {
               Lyrics merged = WordTimingMerger.wordsOnto(exactLyrics, words);
               return merged != null && merged.wordTimed() ? merged : null;
            } else {
               return null;
            }
         } catch (RuntimeException exception) {
            return null;
         }
      } else {
         return null;
      }
   }

   private void logFailure(LyricsSources.Source source, Exception error) {
      if (this.log != null && error instanceof RuntimeException) {
         this.log.accept("Lyrics source " + source.name() + " unavailable (" + error.getClass().getSimpleName() + "); trying next source");
      }
   }

   private LyricsService.PendingRequest send(String url, long generation) {
      this.checkCurrent(generation);
      URI uri = URI.create(url);
      String host = uri.getHost();
      long now = System.currentTimeMillis();
      if (this.gone.getOrDefault(host, 0L) > now) {
         return new LyricsService.PendingRequest(url, host, System.nanoTime(), null, null);
      } else if (this.cooldowns.getOrDefault(host, 0L) > now) {
         return new LyricsService.PendingRequest(url, host, System.nanoTime(), null, new LyricsService.FetchException("Source is cooling down"));
      } else {
         try {
            HttpRequest request = HttpRequest.newBuilder(uri)
               .timeout(REQUEST_TIMEOUT)
               .header("User-Agent", this.userAgent)
               .header("Accept", "application/json")
               .GET()
               .build();
            return new LyricsService.PendingRequest(url, host, System.nanoTime(), this.transport.send(request), null);
         } catch (RuntimeException exception) {
            this.cooldowns.put(host, now + COOLDOWN);
            return new LyricsService.PendingRequest(url, host, System.nanoTime(), null, new LyricsService.FetchException(exception.getClass().getSimpleName()));
         }
      }
   }

   @Nullable
   private JsonElement receive(LyricsService.PendingRequest send, long generation) throws LyricsService.FetchException {
      if (send.refused() != null) {
         throw send.refused();
      } else if (send.future() == null) {
         return null;
      } else {
         String host = send.host();
         int attempt = 0;

         while (true) {
            CompletableFuture future = send.future();
            long waitMs = -1L;

            String reason;
            try {
               LyricsService.Response await = this.await(send, generation);
               int status = await.status();
               if (status == 404 || status == 204) {
                  return null;
               }

               if (status == 401 || status == 403) {
                  this.gone.put(host, System.currentTimeMillis() + GONE_FOR);
                  if (this.log != null) {
                     this.log.accept("Lyrics source " + host + " refused the request (HTTP " + status + "); skipping it for an hour");
                  }

                  return null;
               }

               if (status >= 200 && status < 300) {
                  JsonElement element = JsonParser.parseString(await.body());
                  if (!element.isJsonObject() && !element.isJsonArray()) {
                     throw new LyricsService.FetchException("Invalid JSON response");
                  }

                  return element;
               }

               reason = "HTTP " + status;
               if (status == 429) {
                  long retryAfterMs = retryAfter(await.retryAfter());
                  waitMs = retryAfterMs > 0L ? retryAfterMs : COOLDOWN_MAX;
               } else if (status >= 500) {
                  waitMs = retryAfter(await.retryAfter());
               }
            } catch (LyricsService.Cancelled cancelled) {
               throw cancelled;
            } catch (InterruptedException interruptedException) {
               Thread.currentThread().interrupt();
               throw new LyricsService.FetchException("Interrupted");
            } catch (ExecutionException executionException) {
               reason = executionException.getCause() != null ? executionException.getCause().getClass().getSimpleName() : executionException.getClass().getSimpleName();
               waitMs = 0L;
            } catch (RuntimeException | LyricsService.FetchException fetchException) {
               reason = fetchException instanceof LyricsService.FetchException ? fetchException.getMessage() : fetchException.getClass().getSimpleName();
            } finally {
               if (!future.isDone()) {
                  future.cancel(true);
               }
            }

            if (waitMs < 0L || attempt >= this.retries.length || waitMs > 2500L) {
               this.cooldowns.put(host, System.currentTimeMillis() + Math.min(COOLDOWN_MAX, Math.max(COOLDOWN, waitMs)));
               if (this.log != null) {
                  this.log.accept("Lyrics source " + host + " unavailable (" + reason + "); trying next source");
               }

               throw new LyricsService.FetchException(reason);
            }

            this.pause(Math.max(waitMs, this.retries[attempt]), generation);
            send = this.send(send.url(), generation);
            if (send.future() == null) {
               return this.receive(send, generation);
            }

            attempt++;
         }
      }
   }

   private LyricsService.Response await(LyricsService.PendingRequest send, long generation) throws LyricsService.FetchException, InterruptedException, ExecutionException {
      CompletableFuture future = send.future();
      long deadline = send.sentAt() + REQUEST_TIMEOUT.toNanos();

      while (true) {
         this.checkCurrent(generation);

         try {
            LyricsService.Response response = (LyricsService.Response)future.get(100L, TimeUnit.MILLISECONDS);
            this.checkCurrent(generation);
            return response;
         } catch (TimeoutException timeoutException) {
            if (System.nanoTime() >= deadline) {
               throw new LyricsService.FetchException("Request timed out");
            }
         }
      }
   }

   private void pause(long millis, long generation) throws LyricsService.FetchException {
      long deadline = System.nanoTime() + millis * 1000000L;

      try {
         while (true) {
            this.checkCurrent(generation);
            long remaining = (deadline - System.nanoTime()) / 1000000L;
            if (remaining <= 0L) {
               return;
            }

            Thread.sleep(Math.min(50L, remaining));
         }
      } catch (InterruptedException interruptedException) {
         Thread.currentThread().interrupt();
         throw new LyricsService.FetchException("Interrupted");
      }
   }

   private static long retryAfter(String retryAfter) {
      if (retryAfter != null && !retryAfter.isBlank()) {
         try {
            return Math.max(0L, Math.min(3600L, Long.parseLong(retryAfter.strip()))) * 1000L;
         } catch (NumberFormatException numberFormatException) {
            try {
               long epochMillis = ZonedDateTime.parse(retryAfter.strip(), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
               return Math.max(0L, Math.min(Duration.ofHours(1L).toMillis(), epochMillis - System.currentTimeMillis()));
            } catch (DateTimeException dateTimeException) {
               return 0L;
            }
         }
      } else {
         return 0L;
      }
   }

   static Lyrics fromRecord(JsonObject bestMatch) {
      String synced = string(bestMatch, "syncedLyrics");
      if (!synced.isBlank()) {
         Lyrics lrcParserParse = ClientBridge.lrcParserParse(synced);
         if (lrcParserParse.synced()) {
            return lrcParserParse;
         }
      }

      String plain = string(bestMatch, "plainLyrics");
      if (!plain.isBlank()) {
         return Lyrics.unsynced(plain);
      } else {
         JsonElement element = bestMatch.get("instrumental");
         return element != null && element.isJsonPrimitive() && element.getAsBoolean() ? Lyrics.INSTRUMENTAL : Lyrics.NONE;
      }
   }

   @Nullable
   static JsonObject bestMatch(JsonArray asJsonArray, LyricsService.Request request) {
      return bestMatch(asJsonArray, request, 4.0);
   }

   @Nullable
   static JsonObject bestMatch(JsonArray asJsonArray, LyricsService.Request request, double maxDurationDiff) {
      String title = normalize(cleanTitle(request.title()));
      String artist = normalize(request.artist());
      String primary = normalize(primaryArtist(request.artist()));
      double durationSec = request.durationMs() / 1000.0;
      JsonObject best = null;
      double bestScore = 0.0;

      for (JsonElement element : asJsonArray) {
         if (element.isJsonObject()) {
            JsonObject json = element.getAsJsonObject();
            Lyrics lyrics = fromRecord(json);
            if (lyrics.kind() != Lyrics.Kind.NONE && lyrics.kind() != Lyrics.Kind.INSTRUMENTAL) {
               double titleScore = similarity(normalize(cleanTitle(string(json, "trackName"))), title);
               String otherArtist = normalize(string(json, "artistName"));
               double artistScore = Math.max(
                  similarity(otherArtist, artist), Math.max(similarity(otherArtist, primary), (" " + otherArtist + " ").contains(" " + primary + " ") && !primary.isEmpty() ? 0.9 : 0.0)
               );
               if (!(titleScore < 0.8) && !(artistScore < 0.7)) {
                  double score = titleScore * 4.0 + artistScore * 3.0;
                  JsonElement durationElement = json.get("duration");
                  if (durationSec > 0.0 && durationElement != null && !durationElement.isJsonNull()) {
                     double recordDuration = number(json, "duration");
                     if (recordDuration <= 0.0) {
                        continue;
                     }

                     double durationDiff = Math.abs(recordDuration - durationSec);
                     if (durationDiff > maxDurationDiff) {
                        continue;
                     }

                     score += (durationDiff <= 2.0 ? 3.0 : (durationDiff <= 5.0 ? 1.5 : 0.0)) - durationDiff * 0.1;
                  }

                  if (lyrics.synced()) {
                     score += 10.0;
                  } else if (lyrics.kind() == Lyrics.Kind.UNSYNCED) {
                     score++;
                  }

                  if (!request.album().isBlank() && normalize(string(json, "albumName")).equals(normalize(request.album()))) {
                     score++;
                  }

                  if (score > bestScore) {
                     bestScore = score;
                     best = json;
                  }
               }
            }
         }
      }

      return best;
   }

   public static String cleanTitle(String title) {
      String cleaned = FEATURE.matcher(title).replaceAll("");
      cleaned = PAREN_VERSION.matcher(cleaned).replaceAll("");
      cleaned = VERSION.matcher(cleaned).replaceAll("");
      cleaned = cleaned.strip();
      return cleaned.isEmpty() ? title.strip() : cleaned;
   }

   public static String primaryArtist(String artist) {
      String[] split = ARTIST_SPLIT.split(artist.strip(), 2);
      return split.length == 0 ? "" : split[0].strip();
   }

   public static String normalize(String text) {
      String lower = Normalizer.normalize(text, Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).replace("&", " and ");
      StringBuilder builder = new StringBuilder(lower.length());
      boolean pendingSpace = false;
      int index = 0;

      while (index < lower.length()) {
         int codePoint = lower.codePointAt(index);
         index += Character.charCount(codePoint);
         if (Character.isLetterOrDigit(codePoint)) {
            if (pendingSpace && !builder.isEmpty()) {
               builder.append(' ');
            }

            pendingSpace = false;
            builder.appendCodePoint(codePoint);
         } else if (codePoint != 39 && codePoint != 8217) {
            pendingSpace = true;
         }
      }

      return builder.toString();
   }

   static double similarity(String first, String second) {
      if (first.equals(second)) {
         return first.isEmpty() ? 0.0 : 1.0;
      } else if (!first.isEmpty() && !second.isEmpty()) {
         List<String> words = List.of(first.split(" "));
         ArrayList results = new ArrayList<>(List.of(second.split(" ")));
         int common = 0;

         for (String text : words) {
            if (results.remove(text)) {
               common++;
            }
         }

         return 2.0 * common / (words.size() + second.split(" ").length);
      } else {
         return 0.0;
      }
   }

   static String string(JsonObject json, String text) {
      JsonElement element = json.get(text);
      return element != null && !element.isJsonNull() && element.isJsonPrimitive() ? element.getAsString() : "";
   }

   static double number(JsonObject json, String text) {
      try {
         double value = Double.parseDouble(string(json, text));
         return Double.isFinite(value) ? value : -1.0;
      } catch (NumberFormatException numberFormatException) {
         return -1.0;
      }
   }

   static String encode(String text) {
      return URLEncoder.encode(text, StandardCharsets.UTF_8);
   }

   @Nullable
   private Path file(LyricsService.Request request) {
      if (this.cache == null) {
         return null;
      } else {
         try {
            byte[] hash = MessageDigest.getInstance("SHA-1").digest(request.key().getBytes(StandardCharsets.UTF_8));
            return this.cache.resolve(HexFormat.of().formatHex(hash, 0, 12) + ".json");
         } catch (NoSuchAlgorithmException noSuchAlgorithmException) {
            return null;
         }
      }
   }

   private static long expiry(Lyrics lyrics, long now) {
      return switch (lyrics.kind()) {
         case NONE -> now + FORGET_NONE_AFTER;
         case UNSYNCED -> now + FORGET_PLAIN_AFTER;
         default -> Long.MAX_VALUE;
      };
   }

   @Nullable
   private LyricsService.CacheEntry readDisk(LyricsService.Request request) {
      Path path = this.file(request);
      if (path != null && Files.isRegularFile(path)) {
         try {
            JsonObject asJsonObject = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
            Lyrics.Kind kind = Lyrics.Kind.valueOf(string(asJsonObject, "kind"));
            long asLong = asJsonObject.has("time") ? asJsonObject.get("time").getAsLong() : 0L;
            boolean plain = kind == Lyrics.Kind.NONE || kind == Lyrics.Kind.UNSYNCED;
            double version = number(asJsonObject, "v");
            if (plain && version != 4.0) {
               return null;
            } else {
               Files.setLastModifiedTime(path, FileTime.fromMillis(System.currentTimeMillis()));

               Lyrics lyrics = switch (kind) {
                  case NONE -> Lyrics.NONE;
                  case UNSYNCED -> Lyrics.unsynced(string(asJsonObject, "plain"));
                  case SYNCED -> {
                     Lyrics parsed = ClientBridge.lrcParserParse(string(asJsonObject, "lrc"));
                     yield parsed.synced() ? parsed : null;
                  }
                  case INSTRUMENTAL -> Lyrics.INSTRUMENTAL;
               };
               if (lyrics != null && (kind != Lyrics.Kind.UNSYNCED || !lyrics.plain().isBlank())) {
                  long expires = asJsonObject.has("expires") ? asJsonObject.get("expires").getAsLong() : expiry(lyrics, asLong);
                  boolean upgrade = lyrics.synced() && !lyrics.wordTimed() && (version < 4.0 || string(asJsonObject, "words").equals("later"));
                  return expires > System.currentTimeMillis() ? new LyricsService.CacheEntry(lyrics, expires, upgrade) : null;
               } else {
                  return null;
               }
            }
         } catch (Exception exception) {
            return null;
         }
      } else {
         return null;
      }
   }

   private void writeDisk(LyricsService.Request request, LyricsService.CacheEntry upgradedEntry) {
      Path path = this.file(request);
      if (path != null) {
         JsonObject json = new JsonObject();
         Lyrics lyrics = upgradedEntry.lyrics();
         json.addProperty("v", 4);
         json.addProperty("kind", lyrics.kind().name());
         json.addProperty("time", System.currentTimeMillis());
         json.addProperty("expires", upgradedEntry.expiresAt());
         if (upgradedEntry.upgrade()) {
            json.addProperty("words", "later");
         }

         if (lyrics.synced()) {
            json.addProperty("lrc", toLrc(lyrics));
         } else if (lyrics.kind() == Lyrics.Kind.UNSYNCED) {
            json.addProperty("plain", lyrics.plain());
         }

         try {
            Files.createDirectories(path.getParent());
            Path temp = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temp, json.toString(), StandardCharsets.UTF_8);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            this.trimDisk();
         } catch (IOException exception) {
         }
      }
   }

   private void trimDisk() throws IOException {
      if (this.cache != null) {
         List list;
         try (Stream<Path> stream = Files.list(this.cache)) {
            list = stream.filter(path -> path.getFileName().toString().endsWith(".json")).toList();
         }

         if (list.size() > 600) {
            ArrayList<Path> results = new ArrayList<>(list);
            results.sort(Comparator.comparingLong(path -> {
               try {
                  return Files.getLastModifiedTime(path).toMillis();
               } catch (IOException exception) {
                  return 0L;
               }
            }));

            for (int i = 0; i < results.size() - 600; i++) {
               Files.deleteIfExists(results.get(i));
            }
         }
      }
   }

   static String toLrc(Lyrics lyrics) {
      StringBuilder builder = new StringBuilder();

      for (Lyrics.Line line : lyrics.lines()) {
         builder.append(stamp('[', line.startMs(), ']'));
         List words = line.words();
         if (words.isEmpty()) {
            builder.append(line.text());
            if (line.hasEnd()) {
               builder.append(stamp('<', line.endMs(), '>'));
            }
         } else {
            for (int i = 0; i < words.size(); i++) {
               Lyrics.WordTiming word = (Lyrics.WordTiming)words.get(i);
               builder.append(stamp('<', word.startMs(), '>')).append(word.text());
               boolean last = i + 1 == words.size();
               long end = word.hasEnd() ? word.endMs() : (last && line.hasEnd() ? line.endMs() : -1L);
               if (end > word.startMs() && (last || end < ((Lyrics.WordTiming)words.get(i + 1)).startMs())) {
                  builder.append(stamp('<', end, '>'));
               }
            }
         }

         builder.append('\n');
      }

      return builder.toString();
   }

   private static String stamp(char open, long millis, char close) {
      return String.format(Locale.ROOT, "%c%02d:%02d.%03d%c", open, millis / 60000L, millis / 1000L % 60L, millis % 1000L, close);
   }

   private record CacheEntry(Lyrics lyrics, long expiresAt, boolean upgrade) {
      CacheEntry(Lyrics lyrics, long expiresAt) {
         this(lyrics, expiresAt, false);
      }
   }

   @FunctionalInterface
   interface Transport {
      CompletableFuture<LyricsService.Response> send(HttpRequest request);
   }

   public record Request(String title, String artist, String album, long durationMs) {
      String key() {
         return LyricsService.normalize(this.title)
            + "|"
            + LyricsService.normalize(this.artist)
            + "|"
            + LyricsService.normalize(this.album)
            + "|"
            + Math.round(this.durationMs / 1000.0);
      }
   }

   private record PendingRequest(String url, String host, long sentAt, @Nullable CompletableFuture<LyricsService.Response> future, @Nullable LyricsService.FetchException refused) {
      void cancel() {
         if (this.future != null && !this.future.isDone()) {
            this.future.cancel(true);
         }
      }
   }

   private static final class Cancelled extends RuntimeException {
      Cancelled() {
         super(null, null, false, false);
      }
   }

   record Response(int status, String body, String retryAfter) {
   }

   public static final class FetchException extends Exception {
      private final Lyrics found;

      public FetchException(String text) {
         this(text, Lyrics.NONE);
      }

      public FetchException(String text, Lyrics lyrics) {
         super(text);
         this.found = lyrics;
      }

      public Lyrics found() {
         return this.found;
      }
   }

   private record FetchResult(Lyrics lyrics, boolean complete, boolean wordsAsked) {
      FetchResult(Lyrics lyrics, boolean complete) {
         this(lyrics, complete, true);
      }
   }
}
