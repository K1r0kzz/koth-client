package dev.koth.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Song lyrics for the Spotify HUD. Looks the playing song up on LRCLIB (lrclib.net: free, open, no account) by
 * title, artist and length only, prefers time-synced lyrics, and keeps every answer in memory and on disk
 * (.minecraft/koth/lyrics) so a song is only looked up once. Lookups run on their own thread; {@link #get} never blocks.
 */
public final class KothLyrics {
    public enum State { OFF, LOADING, FOUND, NONE, INSTRUMENTAL, ERROR }

    /** One lyric line; {@code start} in ms from the song start (0 for plain, unsynced lyrics). Empty text = a pause. */
    public record Line(long start, String text) {}

    public record Doc(String key, State state, List<Line> lines, boolean synced) {
        /** Index of the line being sung at {@code ms}, or -1 before the first line. */
        public int index(long ms) {
            if (!synced || lines.isEmpty()) return -1;
            int low = 0, high = lines.size() - 1, found = -1;
            while (low <= high) {
                int middle = (low + high) >>> 1;
                if (lines.get(middle).start() <= ms) { found = middle; low = middle + 1; }
                else high = middle - 1;
            }
            return found;
        }

        /** When the line at {@code index} ends: the next line's start, or {@code fallback} for the last line. */
        public long end(int index, long fallback) {
            return index + 1 < lines.size() ? lines.get(index + 1).start() : Math.max(fallback, index >= 0 ? lines.get(index).start() + 4000 : 0);
        }
    }

    private static final Doc OFF = new Doc("", State.OFF, List.of(), false);
    private static final int MEMORY = 64;
    private static final long RETRY_NS = 60_000_000_000L;
    private static final long NONE_RECHECK_MS = 3L * 24 * 3600 * 1000;
    private static final Map<String, Doc> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(MEMORY, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Doc> eldest) { return size() > MEMORY; }
    });
    private static final Map<String, Long> FAILED_AT = new ConcurrentHashMap<>();
    private static final Set<String> IN_FLIGHT = ConcurrentHashMap.newKeySet();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        var thread = new Thread(r, "KOTH lyrics");
        thread.setDaemon(true);
        return thread;
    });
    private static volatile HttpClient http;

    private KothLyrics() {}

    /**
     * The lyrics for a song, starting a lookup the first time it is asked for. {@code online} false only reads what
     * is already cached on this PC.
     */
    public static Doc get(String title, String artist, long durationMs, boolean online) {
        if (title == null || title.isBlank()) return OFF;
        String key = key(title, artist, durationMs);
        Doc cached = CACHE.get(key);
        Long failed = FAILED_AT.get(key);
        boolean stale = cached == null
            || online && cached.state() == State.OFF
            || online && cached.state() == State.ERROR && (failed == null || System.nanoTime() - failed >= RETRY_NS);
        if (!stale) return cached;
        if (IN_FLIGHT.add(key)) {
            String songArtist = artist == null ? "" : artist;
            WORKER.execute(() -> {
                try { resolve(key, title.strip(), songArtist.strip(), durationMs, online); }
                finally { IN_FLIGHT.remove(key); }
            });
        }
        return new Doc(key, State.LOADING, List.of(), false);
    }

    private static String key(String title, String artist, long durationMs) {
        return (title.strip() + "\u001f" + (artist == null ? "" : artist.strip()) + "\u001f" + Math.round(durationMs / 1000.0))
            .toLowerCase(Locale.ROOT);
    }

    private static void resolve(String key, String title, String artist, long durationMs, boolean online) {
        Doc disk = readDisk(key);
        if (disk != null) { CACHE.put(key, disk); return; }
        if (!online) { CACHE.put(key, new Doc(key, State.OFF, List.of(), false)); return; }
        try {
            JsonObject best = search(title, artist, durationMs);
            if (best == null) {
                String cleanTitle = cleanTitle(title), mainArtist = mainArtist(artist);
                if (!cleanTitle.equalsIgnoreCase(title) || !mainArtist.equalsIgnoreCase(artist)) best = search(cleanTitle, mainArtist, durationMs);
            }
            Doc doc = best == null ? new Doc(key, State.NONE, List.of(), false) : toDoc(key, best);
            CACHE.put(key, doc);
            FAILED_AT.remove(key);
            writeDisk(key, doc);
        } catch (Exception error) {
            CACHE.put(key, new Doc(key, State.ERROR, List.of(), false));
            FAILED_AT.put(key, System.nanoTime());
            org.slf4j.LoggerFactory.getLogger("KOTH").debug("Lyrics lookup failed", error);
        }
    }

    // ---- LRCLIB ------------------------------------------------------------------------------------------------

    private static HttpClient http() {
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
        return http;
    }

    /** Best LRCLIB match for the song, or null: same title, same artist, length within a few seconds, synced first. */
    private static JsonObject search(String title, String artist, long durationMs) throws Exception {
        String query = "track_name=" + encode(title) + (artist.isBlank() ? "" : "&artist_name=" + encode(artist));
        var request = HttpRequest.newBuilder(URI.create("https://lrclib.net/api/search?" + query))
            .timeout(Duration.ofSeconds(10))
            .header("User-Agent", "KOTH-Client lyrics HUD")
            .header("Accept", "application/json")
            .build();
        var response = http().send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() == 404) return null;
        if (response.statusCode() / 100 != 2) throw new IllegalStateException("LRCLIB answered " + response.statusCode());
        JsonElement root = JsonParser.parseString(response.body());
        if (!root.isJsonArray()) return null;
        String wantTitle = normal(title), wantArtist = normal(artist);
        double wantSeconds = durationMs / 1000.0;
        JsonObject best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (JsonElement element : (JsonArray)root) {
            if (!element.isJsonObject()) continue;
            JsonObject result = element.getAsJsonObject();
            boolean synced = hasText(result, "syncedLyrics"), plain = hasText(result, "plainLyrics");
            boolean instrumental = result.has("instrumental") && !result.get("instrumental").isJsonNull() && result.get("instrumental").getAsBoolean();
            if (!synced && !plain && !instrumental) continue;
            double seconds = result.has("duration") && !result.get("duration").isJsonNull() ? result.get("duration").getAsDouble() : -1;
            double gap = wantSeconds > 0 && seconds > 0 ? Math.abs(seconds - wantSeconds) : 0;
            // A different length usually means another version (live, remix): its timing would be off.
            if (wantSeconds > 0 && seconds > 0 && gap > 8) continue;
            String gotTitle = normal(string(result, "trackName")), gotArtist = normal(string(result, "artistName"));
            double score = (gotTitle.equals(wantTitle) ? 6 : gotTitle.startsWith(wantTitle) || wantTitle.startsWith(gotTitle) ? 3 : 0)
                + (!wantArtist.isEmpty() && (gotArtist.contains(wantArtist) || wantArtist.contains(gotArtist)) ? 4 : 0)
                + (synced ? 3 : 0) - gap * .6;
            if (score > bestScore) { bestScore = score; best = result; }
        }
        return bestScore >= 3 ? best : null;
    }

    private static Doc toDoc(String key, JsonObject result) {
        boolean instrumental = result.has("instrumental") && !result.get("instrumental").isJsonNull() && result.get("instrumental").getAsBoolean();
        if (hasText(result, "syncedLyrics")) {
            var lines = parseLrc(result.get("syncedLyrics").getAsString());
            if (!lines.isEmpty()) return new Doc(key, State.FOUND, lines, true);
        }
        if (hasText(result, "plainLyrics")) {
            var lines = new ArrayList<Line>();
            for (String line : result.get("plainLyrics").getAsString().split("\\R")) {
                String text = line.strip();
                if (!text.isEmpty()) lines.add(new Line(0, text));
            }
            if (!lines.isEmpty()) return new Doc(key, State.FOUND, List.copyOf(lines), false);
        }
        return new Doc(key, instrumental ? State.INSTRUMENTAL : State.NONE, List.of(), false);
    }

    private static final Pattern STAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern WORD_STAMP = Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>");
    private static final Pattern OFFSET = Pattern.compile("^\\[offset:\\s*([+-]?\\d+)\\s*]", Pattern.CASE_INSENSITIVE);

    /** Parses LRC: several stamps per line, word stamps stripped, the [offset:] tag honoured; sorted by time. */
    static List<Line> parseLrc(String lrc) {
        var lines = new ArrayList<Line>();
        long offset = 0;
        for (String raw : lrc.split("\\R")) {
            String line = raw.strip();
            Matcher shift = OFFSET.matcher(line);
            if (shift.find()) { try { offset = Long.parseLong(shift.group(1)); } catch (NumberFormatException ignored) { } continue; }
            Matcher stamp = STAMP.matcher(line);
            var starts = new ArrayList<Long>();
            int textStart = 0;
            while (stamp.find() && stamp.start() == textStart) {
                long minutes = Long.parseLong(stamp.group(1)), seconds = Long.parseLong(stamp.group(2));
                String fraction = stamp.group(3);
                long millis = fraction == null ? 0 : fraction.length() == 1 ? Long.parseLong(fraction) * 100
                    : fraction.length() == 2 ? Long.parseLong(fraction) * 10 : Long.parseLong(fraction);
                starts.add(minutes * 60_000 + seconds * 1000 + millis);
                textStart = stamp.end();
            }
            if (starts.isEmpty()) continue;
            String text = WORD_STAMP.matcher(line.substring(textStart)).replaceAll("").replaceAll("\\s+", " ").strip();
            for (long start : starts) lines.add(new Line(Math.max(0, start - offset), text));
        }
        lines.sort((a, b) -> Long.compare(a.start(), b.start()));
        // Drop pauses that merely repeat (two empty lines in a row) so the dots don't flicker.
        var tidy = new ArrayList<Line>();
        for (Line line : lines) {
            if (line.text().isEmpty() && !tidy.isEmpty() && tidy.getLast().text().isEmpty()) continue;
            tidy.add(line);
        }
        while (!tidy.isEmpty() && tidy.getLast().text().isEmpty()) tidy.removeLast();
        return List.copyOf(tidy);
    }

    // ---- Disk cache --------------------------------------------------------------------------------------------

    private static Path file(String key) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-1").digest(key.getBytes(StandardCharsets.UTF_8));
            return FabricLoader.getInstance().getGameDir().resolve("koth").resolve("lyrics")
                .resolve(java.util.HexFormat.of().formatHex(digest) + ".json");
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static Doc readDisk(String key) {
        try {
            Path path = file(key);
            if (!Files.isRegularFile(path) || Files.size(path) > 512 * 1024) return null;
            JsonObject root = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
            String state = string(root, "state");
            if (state.equals("NONE")) {
                long at = root.has("at") ? root.get("at").getAsLong() : 0;
                return System.currentTimeMillis() - at < NONE_RECHECK_MS ? new Doc(key, State.NONE, List.of(), false) : null;
            }
            if (state.equals("INSTRUMENTAL")) return new Doc(key, State.INSTRUMENTAL, List.of(), false);
            var lines = new ArrayList<Line>();
            for (JsonElement element : root.getAsJsonArray("lines")) {
                JsonArray pair = element.getAsJsonArray();
                lines.add(new Line(pair.get(0).getAsLong(), pair.get(1).getAsString()));
            }
            if (lines.isEmpty()) return null;
            return new Doc(key, State.FOUND, List.copyOf(lines), root.has("synced") && root.get("synced").getAsBoolean());
        } catch (Exception unreadable) {
            return null;
        }
    }

    private static void writeDisk(String key, Doc doc) {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("state", doc.state().name());
            root.addProperty("at", System.currentTimeMillis());
            root.addProperty("synced", doc.synced());
            JsonArray lines = new JsonArray();
            for (Line line : doc.lines()) {
                JsonArray pair = new JsonArray();
                pair.add(line.start());
                pair.add(line.text());
                lines.add(pair);
            }
            root.add("lines", lines);
            Path path = file(key);
            Files.createDirectories(path.getParent());
            Files.writeString(path, root.toString(), StandardCharsets.UTF_8);
        } catch (Exception error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").debug("Cannot cache lyrics", error);
        }
    }

    // ---- Helpers -----------------------------------------------------------------------------------------------

    private static final Pattern NOISE = Pattern.compile(
        "\\s*(?:[-–]\\s*(?:\\d{4}\\s+)?(?:remaster(?:ed)?|live|radio edit|single version|mono|stereo|bonus track|edit|version)\\b.*"
        + "|[(\\[](?:feat\\.?|ft\\.?|with|remaster(?:ed)?|\\d{4} remaster|live|radio edit|explicit|clean)[^)\\]]*[)\\]])",
        Pattern.CASE_INSENSITIVE);

    /** "Song (feat. X) - Remastered 2011" becomes "Song". */
    static String cleanTitle(String title) {
        String clean = NOISE.matcher(title).replaceAll("").strip();
        return clean.isEmpty() ? title : clean;
    }

    static String mainArtist(String artist) {
        String first = artist.split(",|&| feat\\.? | x | and ", 2)[0].strip();
        return first.isEmpty() ? artist : first;
    }

    private static String normal(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    private static boolean hasText(JsonObject object, String field) {
        return object.has(field) && object.get(field).isJsonPrimitive() && !object.get(field).getAsString().isBlank();
    }

    private static String string(JsonObject object, String field) {
        return object.has(field) && object.get(field).isJsonPrimitive() ? object.get(field).getAsString() : "";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
