package dev.koth.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.combat.KothPvpCombat;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

/**
 * Community Configs client: browse, publish, rate and download configs through the free KOTH Worker
 * (see koth-configs-api/). Only Java's HttpClient and Minecraft's Gson are used. Every request runs on one
 * daemon thread with a 5 s connect and 8 s response timeout, so the render and tick threads never wait.
 * Listings, votes and downloaded configs are kept in .minecraft/koth/configs/community/ and survive jar updates.
 * The jar holds no secret: only the public Worker URL.
 */
public final class KothCommunityConfigs {
    /** Public URL of the deployed Worker, e.g. https://koth-configs-api.example.workers.dev. Empty until deployed. */
    public static final String API_BASE_URL = "https://koth-configs-api.koth-configs-api.workers.dev";
    public static final List<String> CATEGORIES = List.of("Crystal", "Cart", "Mace", "Spear-Mace", "Visuals", "Movement", "SMP", "Legit", "Other");
    public static final int MAX_PAYLOAD_BYTES = 32 * 1024;

    public static final List<String> VISIBILITIES = List.of("public", "unlisted", "private");
    public static final List<String> REPORT_REASONS = List.of("Broken", "Unsafe", "Stolen", "Spam");
    /** Modules at this risk level or higher are never turned on by an import unless you allow it. */
    public static final int RISKY_LEVEL = 7;

    /**
     * One shared config. visibility: public (listed), unlisted (code only) or private (only you and share codes).
     * reports and hidden are only known for your own configs.
     */
    public record Listing(String id, String code, String name, String author, String category, String clientVersion,
                          String description, double ratingAvg, int ratingCount, int downloads, long createdAt,
                          String visibility, List<String> tags, boolean featured, boolean verified, int version,
                          long updatedAt, int reports, boolean hidden, String authorRole, int likes, int dislikes) {
        Listing withRating(double avg, int count) {
            return new Listing(id, code, name, author, category, clientVersion, description, avg, count, downloads, createdAt,
                visibility, tags, featured, verified, version, updatedAt, reports, hidden, authorRole, likes, dislikes);
        }
        Listing withVotes(int likeCount, int dislikeCount) {
            return new Listing(id, code, name, author, category, clientVersion, description, ratingAvg, ratingCount, downloads, createdAt,
                visibility, tags, featured, verified, version, updatedAt, reports, hidden, authorRole, likeCount, dislikeCount);
        }
        /** True when the uploader is the KOTH owner (set on the server by owner key, so a name can't fake it). */
        public boolean byOwner() { return "owner".equals(authorRole); }
        public boolean byCoOwner() { return "coowner".equals(authorRole); }
        /** The second owner (owner2): an OWNER too, listed right after the main owner. */
        public boolean bySecondOwner() { return "owner2".equals(authorRole); }
        /** Owner and co-owner configs are pinned to the top of the list. */
        public boolean pinned() { return byOwner() || bySecondOwner() || byCoOwner(); }
    }
    public record Published(String code, String deleteToken) {}
    public record Imported(String configName, boolean versionMismatch, String publishedVersion, boolean loaded) {}
    public record Version(int version, String note, String clientVersion, long createdAt) {}
    /** Who downloaded one of your configs: named players (newest first) and players on old clients without a name. */
    public record Downloaders(int players, List<Downloader> named, int unnamed) {}
    public record Downloader(String name, long at) {}
    /** usesLeft is -1 when unlimited; expiresAt is 0 when it never expires. */
    public record ShareCode(String code, long expiresAt, int usesLeft) {}
    /**
     * What an import will do, worked out before anything is saved: modules it turns on and off compared with your
     * current setup, modules whose settings change, what is kept from yours, and risky modules held off.
     */
    public record ImportPlan(String id, String name, String author, String authorRole, int version, String publishedVersion, boolean versionMismatch,
                             List<String> turnOn, List<String> turnOff, List<String> changed, List<String> kept, List<String> risky,
                             JsonObject profile, JsonObject source) {}
    /** What to keep from your own setup when importing. */
    public record KeepMine(boolean keybinds, boolean hud, boolean visuals) {}
    public enum Status { IDLE, LOADING, READY, ERROR }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor(runnable -> {
        var thread = new Thread(runnable, "KOTH community configs");
        thread.setDaemon(true);
        return thread;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(8);
    /** Option keys and string values that may hold private data; never published. */
    private static final Pattern PRIVATE_KEY = Pattern.compile("(?i).*(webhook|token|password|secret|session|account|e-?mail|cookie|\\bip\\b|server|address|path|file|folder|directory|url|uuid|discord).*");
    /** Switches about showing your server, address or Discord: a shared config must not change them for others. */
    private static final Pattern PRIVACY_SWITCH = Pattern.compile("(?i).*(address|discord|show server|server info).*");
    /** Setting types whose value can't hold text, so a name like "Render Path" is no reason to leave them out. */
    private static final Set<String> TEXTLESS_KINDS = Set.of("check", "number", "range", "color");
    private static final Pattern PRIVATE_VALUE = Pattern.compile("(?i)^(https?://.*|[a-z]:[\\\\/].*|/.*|.*\\b\\d{1,3}(\\.\\d{1,3}){3}\\b.*|.*\\.(png|jpe?g|gif|json|txt|zip)$)");

    private static volatile Status status = Status.IDLE;
    private static volatile String error = "";
    private static volatile List<Listing> listings = List.of();
    private static volatile boolean hasMore;
    private static volatile boolean fromCache;
    private static final AtomicInteger requestSequence = new AtomicInteger();
    private static final Map<String, Integer> votes = new HashMap<>();
    private static boolean votesLoaded;
    private static final Map<String, Integer> likes = new HashMap<>();
    private static boolean likesLoaded;
    // Which saved config each of your uploads came from (listing id -> config name), for one-click updates.
    private static final Map<String, String> links = new HashMap<>();
    private static boolean linksLoaded;
    private static volatile List<Listing> myListings = List.of();
    private static volatile Status mineStatus = Status.IDLE;
    private static volatile String mineError = "";
    private static final AtomicInteger mineSequence = new AtomicInteger();

    private KothCommunityConfigs() {}

    // ---- state read by the UI each frame --------------------------------------------------------------------------
    public static Status status() { return status; }
    public static String error() { return error; }
    public static List<Listing> listings() { return listings; }
    /** Every config you own on the server, private ones too (after {@link #refreshMine}). */
    public static List<Listing> myListings() { return myListings; }
    public static Status mineStatus() { return mineStatus; }
    public static String mineError() { return mineError; }
    public static boolean hasMore() { return hasMore; }
    /** True when the shown list is the saved copy from the last successful request (offline). */
    public static boolean fromCache() { return fromCache; }
    public static synchronized int myVote(String id) { loadVotes(); return votes.getOrDefault(id, 0); }
    /** Your like (1), dislike (-1) or nothing (0) on a config. */
    public static synchronized int myLike(String id) { loadLikes(); return likes.getOrDefault(id, 0); }

    public static String baseUrl(KothSettings settings) {
        String custom = settings == null ? null : settings.preferences.communityApiUrl;
        String url = custom != null && !custom.isBlank() ? custom.strip() : API_BASE_URL;
        return url.replaceAll("/+$", "");
    }
    public static boolean configured(KothSettings settings) {
        String url = baseUrl(settings);
        return url.startsWith("https://") || url.startsWith("http://localhost") || url.startsWith("http://127.0.0.1");
    }

    /** A config the server sent without an id (or one not uploaded yet) has no address: nothing is asked for it. */
    private static boolean missing(String id) { return id == null || id.isBlank() || id.equals("null"); }
    private static <T> CompletableFuture<T> noId() { return CompletableFuture.failedFuture(new IOException("This config is not on the server")); }

    // ---- browse ---------------------------------------------------------------------------------------------------

    /** Loads one page. Results of an older request that finishes late are ignored. */
    public static void refresh(KothSettings settings, String category, String sort, String query, int page) {
        refresh(settings, category, sort, query, page, false);
    }

    /** Loads a page of the public list; {@code fresh} skips the server's 30-second cache (the Refresh button). */
    public static void refresh(KothSettings settings, String category, String sort, String query, int page, boolean fresh) {
        if (!configured(settings)) { status = Status.ERROR; error = "not-configured"; return; }
        int sequence = requestSequence.incrementAndGet();
        status = Status.LOADING;
        StringBuilder url = new StringBuilder(baseUrl(settings)).append("/api/configs?sort=").append(encode(sort)).append("&page=").append(page);
        if (category != null && !category.isEmpty()) url.append("&category=").append(encode(category));
        if (query != null && !query.isBlank()) url.append("&q=").append(encode(query.strip()));
        if (fresh) url.append("&fresh=1");
        send(HttpRequest.newBuilder(URI.create(url.toString())).GET()).whenComplete((body, failure) -> {
            if (sequence != requestSequence.get()) return;
            if (failure != null) {
                var cached = readCachedListing();
                if (cached != null && page == 1 && (query == null || query.isBlank())) {
                    listings = category == null || category.isEmpty() ? cached
                        : cached.stream().filter(item -> category.equals(item.category())).toList();
                    fromCache = true;
                }
                // The list on screen is not page 1 of what was asked for, so there is no next page to add to it.
                if (page == 1) hasMore = false;
                error = message(failure);
                status = Status.ERROR;
                return;
            }
            try {
                JsonObject root = body.getAsJsonObject();
                List<Listing> parsed = new ArrayList<>();
                for (JsonElement element : root.getAsJsonArray("configs")) parsed.add(listing(element.getAsJsonObject()));
                listings = page > 1 ? concat(listings, parsed) : List.copyOf(parsed);
                hasMore = root.has("hasMore") && root.get("hasMore").getAsBoolean();
                fromCache = false;
                error = "";
                status = Status.READY;
                // Only the full list is saved: a category would replace it with fewer configs, or none.
                if (page == 1 && (query == null || query.isBlank()) && (category == null || category.isEmpty())) writeAtomic(dir().resolve("listing-cache.json"), GSON.toJson(root));
            } catch (RuntimeException | IOException parseError) {
                error = "The server sent an unexpected answer";
                status = Status.ERROR;
            }
        });
    }

    // ---- download and import --------------------------------------------------------------------------------------

    /**
     * Downloads a config by Quick-Code (KOTH-ABCD2345), share code (KOTH-ABCDE23456) or id, optionally an older
     * version, cleans it against the module catalog (unknown modules and settings dropped, numbers clamped), keeps
     * the parts of your own setup you asked to keep, and works out what loading it would change. Nothing is saved
     * until {@link #install}. Completes on the client thread.
     */
    public static CompletableFuture<ImportPlan> preview(KothSettings settings, String code, KeepMine keep, int version) {
        String id = normalizeCode(code), share = id == null ? normalizeShareCode(code) : null;
        if (id == null && share == null) return CompletableFuture.failedFuture(new IOException("Codes look like KOTH-ABCD2345"));
        if (!configured(settings)) return CompletableFuture.failedFuture(new IOException("Community server is not set up"));
        String path = share != null ? "/api/share/" + share : "/api/configs/" + id + (version > 0 ? "?version=" + version : "");
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + path)).GET())
            .thenApplyAsync(JsonElement::getAsJsonObject, NETWORK)
            .thenComposeAsync(root -> onClient(() -> plan(settings, root, keep)));
    }

    /** The same downloaded config with other parts of your setup kept (client thread); nothing is downloaded again. */
    public static ImportPlan replan(KothSettings settings, ImportPlan plan, KeepMine keep) { return plan(settings, plan.source(), keep); }

    private static ImportPlan plan(KothSettings settings, JsonObject root, KeepMine keep) {
        JsonObject payload = root.getAsJsonObject("payload");
        JsonObject profile = sanitize(payload.has("profile") ? payload.getAsJsonObject("profile") : payload);
        JsonObject mine = GSON.toJsonTree(settings.snapshot()).getAsJsonObject();
        keepMine(profile, mine, keep);
        Map<String, Boolean> before = enabledStates(mine), after = enabledStates(profile);
        List<String> turnOn = new ArrayList<>(), turnOff = new ArrayList<>(), changed = new ArrayList<>(), risky = new ArrayList<>();
        after.forEach((name, on) -> {
            if (on && !before.getOrDefault(name, false)) {
                turnOn.add(name);
                if (dev.koth.module.KothBlatancy.score(name).level() >= RISKY_LEVEL) risky.add(name);
            }
        });
        // A module the config leaves out is off in that setup (see KothSettings.apply).
        before.forEach((name, on) -> { if (on && !after.getOrDefault(name, false) && !"Notifications".equals(name)) turnOff.add(name); });
        JsonObject inModules = profile.getAsJsonObject("modules"), myModules = mine.has("modules") ? mine.getAsJsonObject("modules") : new JsonObject();
        for (var entry : inModules.entrySet()) {
            JsonObject options = entry.getValue().getAsJsonObject().getAsJsonObject("options");
            JsonObject current = myModules.has(entry.getKey()) && myModules.get(entry.getKey()).isJsonObject()
                && myModules.getAsJsonObject(entry.getKey()).has("options") ? myModules.getAsJsonObject(entry.getKey()).getAsJsonObject("options") : new JsonObject();
            for (var option : options.entrySet()) {
                if (option.getKey().startsWith("__Koth ")) continue;
                if (!option.getValue().equals(current.get(option.getKey()))) { changed.add(entry.getKey()); break; }
            }
        }
        List<String> kept = new ArrayList<>();
        if (keep != null && keep.keybinds()) kept.add("Keybinds");
        if (keep != null && keep.hud()) kept.add("HUD layout");
        if (keep != null && keep.visuals()) kept.add("Visual modules");
        turnOn.sort(String.CASE_INSENSITIVE_ORDER);
        turnOff.sort(String.CASE_INSENSITIVE_ORDER);
        changed.sort(String.CASE_INSENSITIVE_ORDER);
        risky.sort(String.CASE_INSENSITIVE_ORDER);
        String published = root.has("client_version") ? string(root.get("client_version"), "", 40) : "";
        return new ImportPlan(string(root.get("id"), "", 16), string(root.get("name"), "Community config", 40), string(root.get("author"), "Unknown", 24),
            string(root.get("author_role"), "", 16), integer(root.get("version"), integer(root.get("current_version"), 1)), published,
            !published.isEmpty() && !published.equals(clientVersion()), List.copyOf(turnOn), List.copyOf(turnOff), List.copyOf(changed),
            List.copyOf(kept), List.copyOf(risky), profile, root);
    }

    /** Module name to on/off, from both the dashboard states and the runtime states of a profile. */
    private static Map<String, Boolean> enabledStates(JsonObject profile) {
        Map<String, Boolean> states = new HashMap<>();
        for (String section : List.of("modules", "runtimeModules")) {
            if (!profile.has(section) || !profile.get(section).isJsonObject()) continue;
            for (var entry : profile.getAsJsonObject(section).entrySet()) {
                if (!entry.getValue().isJsonObject()) continue;
                JsonElement enabled = entry.getValue().getAsJsonObject().get("enabled");
                boolean on = enabled != null && enabled.isJsonPrimitive() && enabled.getAsJsonPrimitive().isBoolean() && enabled.getAsBoolean();
                states.merge(entry.getKey(), on, Boolean::logicalOr);
            }
        }
        return states;
    }

    /**
     * Adds the previewed config to your configs (client thread). Risky modules it would turn on stay off unless
     * allowRisky; with load, it is loaded straight away.
     */
    public static Imported install(KothSettings settings, ImportPlan plan, boolean allowRisky, boolean load) throws IOException {
        JsonObject profile = plan.profile().deepCopy();
        if (!allowRisky) {
            for (String name : plan.risky()) {
                for (String section : List.of("modules", "runtimeModules")) {
                    if (profile.has(section) && profile.getAsJsonObject(section).has(name))
                        profile.getAsJsonObject(section).getAsJsonObject(name).addProperty("enabled", false);
                }
            }
        }
        JsonObject file = new JsonObject();
        file.addProperty("format", "koth-config");
        file.addProperty("version", 1);
        file.addProperty("name", plan.name());
        file.add("profile", profile);
        Path target = dir().resolve("downloads").resolve((plan.id().isEmpty() ? "shared" : plan.id()) + "-v" + plan.version() + ".json");
        writeAtomic(target, GSON.toJson(file));
        String name = settings.importConfig(target);
        boolean loaded = load && settings.loadConfig(name);
        return new Imported(name, plan.versionMismatch(), plan.publishedVersion(), loaded);
    }

    // ---- publish --------------------------------------------------------------------------------------------------

    /** The shareable payload of one of your saved configs, or an IOException saying why it can't be shared. */
    private static JsonObject payloadOf(KothSettings settings, String configName) throws IOException {
        var profile = settings.preferences.profiles.get(configName);
        if (profile == null) throw new IOException("Config not found");
        JsonObject payload;
        try { payload = compact(GSON.toJsonTree(profile).getAsJsonObject()); }
        catch (RuntimeException failure) { throw new IOException("Could not read the config"); }
        if (payload.toString().getBytes(StandardCharsets.UTF_8).length > MAX_PAYLOAD_BYTES)
            throw new IOException("Config is over 32 KB; turn off unused modules and save it again");
        return payload;
    }

    /** Publishes one of your saved configs. Private data is removed first; ownership stays with this account's key. */
    public static CompletableFuture<Published> publish(KothSettings settings, String configName, String title, String category,
                                                       String description, String visibility, List<String> tags) {
        if (!configured(settings)) return CompletableFuture.failedFuture(new IOException("Community server is not set up"));
        JsonObject payload;
        try { payload = payloadOf(settings, configName); } catch (IOException failure) { return CompletableFuture.failedFuture(failure); }
        JsonObject body = new JsonObject();
        body.addProperty("name", title.strip());
        body.addProperty("author", playerName());
        body.addProperty("authorHash", playerHash());
        body.addProperty("category", CATEGORIES.contains(category) ? category : "Other");
        body.addProperty("clientVersion", clientVersion());
        body.addProperty("description", description.strip());
        body.addProperty("visibility", VISIBILITIES.contains(visibility) ? visibility : "public");
        JsonArray tagList = new JsonArray();
        if (tags != null) tags.forEach(tagList::add);
        body.add("tags", tagList);
        body.add("payload", payload);
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())))
            .thenApplyAsync(answer -> {
                JsonObject root = answer.getAsJsonObject();
                var published = new Published(root.get("code").getAsString(), root.get("deleteToken").getAsString());
                rememberToken(root.get("id").getAsString(), published.deleteToken());
                link(root.get("id").getAsString(), configName);
                markClaimed(root.get("id").getAsString());
                refreshMine(settings);
                return published;
            }, NETWORK);
    }

    /** Uploads a saved config as the next version of one of yours; the Quick-Code stays the same. Returns the new number. */
    public static CompletableFuture<Integer> uploadVersion(KothSettings settings, String id, String configName, String note) {
        if (missing(id)) return noId();
        JsonObject body = new JsonObject();
        try { body.add("payload", payloadOf(settings, configName)); } catch (IOException failure) { return CompletableFuture.failedFuture(failure); }
        body.addProperty("note", note == null || note.isBlank() ? "Updated from " + configName : note.strip());
        body.addProperty("clientVersion", clientVersion());
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/versions"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())))
            .thenApplyAsync(answer -> {
                link(id, configName);
                refreshMine(settings);
                return answer.getAsJsonObject().get("version").getAsInt();
            }, NETWORK);
    }

    /**
     * Your uploads that came from a saved config: the ones published or updated from it, plus older uploads with the
     * same name that are not tied to another config.
     */
    public static synchronized List<Listing> publishedFrom(String configName) {
        loadLinks();
        var out = new ArrayList<Listing>();
        for (Listing item : myListings) {
            String linked = links.get(item.id());
            if (configName.equals(linked) || linked == null && item.name().equalsIgnoreCase(configName)) out.add(item);
        }
        return out;
    }

    /**
     * Uploads a saved config as the next version of every upload that came from it (public, unlisted and private
     * alike), so the copies on the server match it. Codes stay the same. Returns the new version numbers.
     */
    public static CompletableFuture<List<Integer>> updatePublished(KothSettings settings, String configName) {
        var targets = publishedFrom(configName);
        if (targets.isEmpty()) return CompletableFuture.failedFuture(new IOException("This config is not shared yet"));
        CompletableFuture<List<Integer>> chain = CompletableFuture.completedFuture(new ArrayList<>());
        for (Listing item : targets) {
            chain = chain.thenCompose(done -> uploadVersion(settings, item.id(), configName, "Updated from " + configName)
                .thenApply(version -> { done.add(version); return done; }));
        }
        return chain;
    }

    /** Keeps uploads tied to a saved config after it is renamed. */
    public static synchronized void renameLinks(String from, String to) {
        var moved = publishedFrom(from);
        if (moved.isEmpty()) return;
        for (Listing item : moved) links.put(item.id(), to);
        saveLinks();
    }

    private static synchronized void link(String id, String configName) {
        loadLinks();
        if (configName.equals(links.put(id, configName))) return;
        saveLinks();
    }

    private static synchronized void loadLinks() {
        if (linksLoaded) return;
        linksLoaded = true;
        try {
            Path file = dir().resolve("links.json");
            if (!Files.exists(file)) return;
            for (var entry : JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet())
                if (entry.getValue().isJsonPrimitive()) links.put(entry.getKey(), entry.getValue().getAsString());
        } catch (IOException | RuntimeException unreadable) { links.clear(); }
    }

    private static void saveLinks() {
        JsonObject root = new JsonObject();
        synchronized (KothCommunityConfigs.class) { links.forEach(root::addProperty); }
        try { writeAtomic(dir().resolve("links.json"), GSON.toJson(root)); } catch (IOException ignored) {
            // Without the file, updates fall back to matching uploads by name.
        }
    }

    /** Players who downloaded one of your configs (owner only). */
    public static CompletableFuture<Downloaders> downloaders(KothSettings settings, String id) {
        if (missing(id)) return noId();
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/downloads")).GET())
            .thenApplyAsync(answer -> {
                JsonObject root = answer.getAsJsonObject();
                List<Downloader> named = new ArrayList<>();
                for (JsonElement element : root.getAsJsonArray("named")) {
                    JsonObject row = element.getAsJsonObject();
                    named.add(new Downloader(string(row.get("name"), "", 24), longValue(row.get("at"))));
                }
                return new Downloaders(integer(root.get("players"), named.size()), List.copyOf(named), integer(root.get("unnamed"), 0));
            }, NETWORK);
    }

    /** Version history of a config, newest first (the server keeps the last 10). */
    public static CompletableFuture<List<Version>> versions(KothSettings settings, String id) {
        if (missing(id)) return noId();
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/versions")).GET())
            .thenApplyAsync(answer -> {
                List<Version> out = new ArrayList<>();
                for (JsonElement element : answer.getAsJsonObject().getAsJsonArray("versions")) {
                    JsonObject row = element.getAsJsonObject();
                    out.add(new Version(integer(row.get("version"), 1), string(row.get("note"), "", 80),
                        string(row.get("client_version"), "", 40), longValue(row.get("created_at"))));
                }
                return List.copyOf(out);
            }, NETWORK);
    }

    /** Public (listed), unlisted (anyone with the code) or private (you and share codes only). */
    public static CompletableFuture<Listing> setVisibility(KothSettings settings, String id, String visibility) {
        if (missing(id)) return noId();
        JsonObject body = new JsonObject();
        body.addProperty("visibility", visibility);
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id))
                .header("Content-Type", "application/json").method("PATCH", HttpRequest.BodyPublishers.ofString(body.toString())))
            .thenApplyAsync(answer -> {
                Listing updated = listing(answer.getAsJsonObject());
                myListings = myListings.stream().map(item -> item.id().equals(id) ? updated : item).toList();
                if (!"public".equals(visibility)) listings = listings.stream().filter(item -> !item.id().equals(id)).toList();
                return updated;
            }, NETWORK);
    }

    // ---- share codes ----------------------------------------------------------------------------------------------

    /** Active share codes of one of your configs. */
    public static CompletableFuture<List<ShareCode>> shareCodes(KothSettings settings, String id) {
        if (missing(id)) return noId();
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/codes")).GET())
            .thenApplyAsync(answer -> {
                List<ShareCode> out = new ArrayList<>();
                for (JsonElement element : answer.getAsJsonObject().getAsJsonArray("codes")) out.add(shareCode(element.getAsJsonObject()));
                return List.copyOf(out);
            }, NETWORK);
    }

    /** A code that opens one of your configs, private ones too. hours 0 = never expires, uses 0 = unlimited. */
    public static CompletableFuture<ShareCode> createShareCode(KothSettings settings, String id, int hours, int uses) {
        if (missing(id)) return noId();
        JsonObject body = new JsonObject();
        body.addProperty("hours", hours);
        body.addProperty("uses", uses);
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/codes"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())))
            .thenApplyAsync(answer -> shareCode(answer.getAsJsonObject()), NETWORK);
    }

    public static CompletableFuture<Void> revokeShareCode(KothSettings settings, String code) {
        String clean = normalizeShareCode(code);
        if (clean == null) return CompletableFuture.failedFuture(new IOException("Not a share code"));
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/share/" + clean)).DELETE())
            .thenApplyAsync(answer -> (Void) null, NETWORK);
    }

    private static ShareCode shareCode(JsonObject row) {
        JsonElement uses = row.get("uses_left");
        return new ShareCode(string(row.get("code"), "", 20), longValue(row.get("expires_at")),
            uses == null || uses.isJsonNull() ? -1 : integer(uses, -1));
    }

    // ---- rate and report ------------------------------------------------------------------------------------------

    /** Rates 1-10. The vote shows at once (optimistic) and rolls back if the server refuses it. */
    public static CompletableFuture<Listing> rate(KothSettings settings, String id, int score) {
        if (missing(id)) return noId();
        int clamped = Math.clamp(score, 1, 10);
        int previous;
        synchronized (KothCommunityConfigs.class) { loadVotes(); previous = votes.getOrDefault(id, 0); votes.put(id, clamped); }
        JsonObject body = new JsonObject();
        body.addProperty("voterHash", playerHash());
        body.addProperty("score", clamped);
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/rate"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())))
            .handleAsync((answer, failure) -> {
                if (failure != null) {
                    synchronized (KothCommunityConfigs.class) { if (previous == 0) votes.remove(id); else votes.put(id, previous); }
                    throw new java.util.concurrent.CompletionException(failure);
                }
                saveVotes();
                JsonObject root = answer.getAsJsonObject();
                double avg = root.get("ratingAvg").getAsDouble();
                int count = root.get("ratingCount").getAsInt();
                Listing updated = null;
                List<Listing> next = new ArrayList<>(listings);
                for (int i = 0; i < next.size(); i++) {
                    if (!next.get(i).id().equals(id)) continue;
                    updated = next.get(i).withRating(avg, count);
                    next.set(i, updated);
                }
                listings = List.copyOf(next);
                return updated;
            }, NETWORK);
    }

    /**
     * Likes (1), dislikes (-1) or clears (0) your vote. It shows at once with the counts adjusted and rolls back if
     * the server refuses it (for example on your own config).
     */
    public static CompletableFuture<Listing> like(KothSettings settings, String id, int value) {
        if (missing(id)) return noId();
        int wanted = Integer.signum(value), previous;
        synchronized (KothCommunityConfigs.class) {
            loadLikes();
            previous = likes.getOrDefault(id, 0);
            if (wanted == 0) likes.remove(id); else likes.put(id, wanted);
        }
        if (previous != wanted) listings = listings.stream().map(item -> !item.id().equals(id) ? item : item.withVotes(
            Math.max(0, item.likes() + (wanted == 1 ? 1 : 0) - (previous == 1 ? 1 : 0)),
            Math.max(0, item.dislikes() + (wanted == -1 ? 1 : 0) - (previous == -1 ? 1 : 0)))).toList();
        JsonObject body = new JsonObject();
        body.addProperty("voterHash", playerHash());
        body.addProperty("value", wanted);
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/like"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())))
            .handleAsync((answer, failure) -> {
                if (failure != null) {
                    synchronized (KothCommunityConfigs.class) { if (previous == 0) likes.remove(id); else likes.put(id, previous); }
                    if (previous != wanted) listings = listings.stream().map(item -> !item.id().equals(id) ? item : item.withVotes(
                        Math.max(0, item.likes() - (wanted == 1 ? 1 : 0) + (previous == 1 ? 1 : 0)),
                        Math.max(0, item.dislikes() - (wanted == -1 ? 1 : 0) + (previous == -1 ? 1 : 0)))).toList();
                    throw new java.util.concurrent.CompletionException(failure);
                }
                saveLikes();
                JsonObject root = answer.getAsJsonObject();
                int likeCount = integer(root.get("likes"), 0), dislikeCount = integer(root.get("dislikes"), 0);
                Listing updated = null;
                List<Listing> next = new ArrayList<>(listings);
                for (int i = 0; i < next.size(); i++) {
                    if (!next.get(i).id().equals(id)) continue;
                    updated = next.get(i).withVotes(likeCount, dislikeCount);
                    next.set(i, updated);
                }
                listings = List.copyOf(next);
                return updated;
            }, NETWORK);
    }

    /** Reports a config (one report per player; enough reports hide it from the list until it is reviewed). */
    public static CompletableFuture<Void> report(KothSettings settings, String id, String reason) {
        if (missing(id)) return noId();
        JsonObject body = new JsonObject();
        body.addProperty("reporterHash", playerHash());
        body.addProperty("reason", REPORT_REASONS.contains(reason) ? reason : "Other");
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/report"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())))
            .thenApplyAsync(answer -> (Void) null, NETWORK);
    }

    // ---- your configs ---------------------------------------------------------------------------------------------

    /** Loads every config you own. Uploads made before owner keys are adopted first with their delete tokens. */
    public static void refreshMine(KothSettings settings) {
        if (!configured(settings)) { mineStatus = Status.ERROR; mineError = "not-configured"; return; }
        int sequence = mineSequence.incrementAndGet();
        mineStatus = Status.LOADING;
        claimLegacy(settings)
            .thenCompose(ignored -> send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/mine")).GET()))
            .whenComplete((body, failure) -> {
                if (sequence != mineSequence.get()) return;
                if (failure != null) { mineError = message(failure); mineStatus = Status.ERROR; return; }
                try {
                    List<Listing> parsed = new ArrayList<>();
                    for (JsonElement element : body.getAsJsonObject().getAsJsonArray("configs")) parsed.add(listing(element.getAsJsonObject()));
                    myListings = List.copyOf(parsed);
                    mineError = "";
                    mineStatus = Status.READY;
                } catch (RuntimeException parseError) {
                    mineError = "The server sent an unexpected answer";
                    mineStatus = Status.ERROR;
                }
            });
    }

    /** Proves ownership of older uploads (published.json delete tokens) once, so they show under your configs. */
    private static CompletableFuture<Void> claimLegacy(KothSettings settings) {
        List<String> pending;
        synchronized (KothCommunityConfigs.class) {
            pending = tokens().keySet().stream().filter(id -> !missing(id) && !owner().claimed.contains(id)).toList();
        }
        CompletableFuture<Void> chain = CompletableFuture.completedFuture(null);
        for (String id : pending) {
            String token = tokens().get(id);
            chain = chain.thenCompose(ignored -> send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id + "/claim"))
                    .header("X-Author-Token", token).POST(HttpRequest.BodyPublishers.noBody()))
                .handle((answer, failure) -> {
                    String reason = failure == null ? "" : message(failure);
                    if (failure == null || reason.startsWith("Already owned") || reason.equals("Not allowed")) markClaimed(id);
                    else if (reason.equals("Config not found")) synchronized (KothCommunityConfigs.class) { tokens().remove(id); saveTokens(id); }
                    return null;
                }));
        }
        return chain;
    }

    // ---- payload cleaning -----------------------------------------------------------------------------------------

    /** Catalog rows by module name, then by setting label. */
    private static Map<String, Map<String, List<JsonElement>>> catalogRows() {
        Map<String, Map<String, List<JsonElement>>> rows = new HashMap<>();
        List<KothCatalog.Entry> entries = new ArrayList<>(KothRuntimeModules.catalog(KothCatalog.read()).modules());
        entries.addAll(KothPvpCombat.entries());
        for (var entry : entries) {
            var settings = rows.computeIfAbsent(entry.name(), ignored -> new LinkedHashMap<>());
            if (entry.settings() != null) for (var row : entry.settings()) if (row != null && !row.isEmpty()) settings.put(row.get(0).getAsString(), row);
        }
        return rows;
    }
    private static final Set<String> VISUAL_CATEGORIES = Set.of("Visuals");
    private static Set<String> visualModules() {
        List<KothCatalog.Entry> entries = new ArrayList<>(KothRuntimeModules.catalog(KothCatalog.read()).modules());
        entries.addAll(KothPvpCombat.entries());
        java.util.HashSet<String> names = new java.util.HashSet<>();
        for (var entry : entries) if (VISUAL_CATEGORIES.contains(entry.category())) names.add(entry.name());
        return names;
    }

    /** Untrusted profile in, safe profile out: known modules and settings only, values clamped, unknown keys ignored. */
    static JsonObject sanitize(JsonObject incoming) {
        var rows = catalogRows();
        JsonObject out = new JsonObject();
        out.add("modules", cleanStates(incoming.get("modules"), rows, false));
        if (incoming.has("runtimeModules")) out.add("runtimeModules", cleanStates(incoming.get("runtimeModules"), rows, true));
        out.addProperty("theme", string(incoming.get("theme"), "default", 32));
        out.addProperty("accent", integer(incoming.get("accent"), 0));
        out.addProperty("customAccent", integer(incoming.get("customAccent"), 0));
        out.addProperty("opacity", Math.clamp(integer(incoming.get("opacity"), 80), 0, 100));
        for (String flag : List.of("translucent", "frosted", "ambient", "classicSwitch", "compactHud", "showHud")) {
            JsonElement value = incoming.get(flag);
            if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) out.add(flag, value);
        }
        if (incoming.has("hudOpacity")) out.addProperty("hudOpacity", Math.clamp(integer(incoming.get("hudOpacity"), 100), 45, 100));
        if (incoming.has("hud") && incoming.get("hud").isJsonObject()) out.add("hud", cleanHud(incoming.getAsJsonObject("hud")));
        return out;
    }

    private static JsonObject cleanStates(JsonElement value, Map<String, Map<String, List<JsonElement>>> rows, boolean runtime) {
        JsonObject out = new JsonObject();
        if (value == null || !value.isJsonObject()) return out;
        for (var entry : value.getAsJsonObject().entrySet()) {
            var known = rows.get(entry.getKey());
            if (known == null || !entry.getValue().isJsonObject()) continue;
            JsonObject state = entry.getValue().getAsJsonObject(), clean = new JsonObject();
            for (String flag : runtime ? List.of("enabled") : List.of("enabled", "favorite", "explicitlySet")) {
                JsonElement flagValue = state.get(flag);
                if (flagValue != null && flagValue.isJsonPrimitive() && flagValue.getAsJsonPrimitive().isBoolean()) clean.add(flag, flagValue);
            }
            if (runtime && state.has("key") && state.get("key").isJsonPrimitive() && state.getAsJsonPrimitive("key").isNumber())
                clean.addProperty("key", Math.clamp(state.get("key").getAsInt(), -1, 400));
            JsonObject options = new JsonObject();
            if (state.has("options") && state.get("options").isJsonObject()) {
                for (var option : state.getAsJsonObject("options").entrySet()) {
                    String key = option.getKey();
                    if (key.startsWith("__Koth ")) {
                        if (option.getValue().isJsonPrimitive()) options.add(key, option.getValue());
                        continue;
                    }
                    var row = known.get(key);
                    if (row == null) continue;
                    JsonElement cleaned = clamp(entry.getKey(), row, option.getValue());
                    if (cleaned != null) options.add(key, cleaned);
                }
            }
            clean.add("options", options);
            out.add(entry.getKey(), clean);
        }
        return out;
    }

    /** A value fitted to its catalog row, or null to drop it (the module then uses its default). */
    private static JsonElement clamp(String module, List<JsonElement> row, JsonElement value) {
        if (value == null || value.isJsonNull() || row.size() < 3) return null;
        try {
            String kind = row.get(1).getAsString();
            return switch (kind) {
                case "number" -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() && Double.isFinite(value.getAsDouble())
                    ? new JsonPrimitive(Math.clamp(value.getAsDouble(), row.get(4).getAsDouble(), row.get(5).getAsDouble())) : null;
                case "range" -> {
                    if (!value.isJsonArray() || value.getAsJsonArray().size() != 2) yield null;
                    double min = row.get(4).getAsDouble(), max = row.get(5).getAsDouble();
                    double a = Math.clamp(finite(value.getAsJsonArray().get(0), min), min, max), b = Math.clamp(finite(value.getAsJsonArray().get(1), max), min, max);
                    JsonArray pair = new JsonArray();
                    pair.add(Math.min(a, b));
                    pair.add(Math.max(a, b));
                    yield pair;
                }
                case "check" -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() ? value : null;
                case "select" -> row.get(4).getAsJsonArray().contains(value) ? value : null;
                case "multi" -> {
                    if (!value.isJsonArray()) yield null;
                    JsonArray kept = new JsonArray();
                    for (JsonElement option : value.getAsJsonArray()) if (row.get(4).getAsJsonArray().contains(option) && !kept.contains(option)) kept.add(option);
                    yield kept;
                }
                case "color" -> {
                    if (!value.isJsonPrimitive() || !value.getAsString().matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) yield null;
                    // Only Auto Crystal colours carry alpha; others keep the RGB part.
                    yield dev.koth.module.combat.KothPvpCrystalEvents.owns(module) || value.getAsString().length() == 7
                        ? value : new JsonPrimitive(value.getAsString().substring(0, 7));
                }
                case "key" -> value.isJsonPrimitive() && value.getAsString().matches("-?\\d{1,3}") ? value : null;
                default -> value.isJsonPrimitive() && !(value.getAsJsonPrimitive().isString() && PRIVATE_VALUE.matcher(value.getAsString()).matches()) ? value : null;
            };
        } catch (RuntimeException malformed) { return null; }
    }

    private static JsonObject cleanHud(JsonObject hud) {
        JsonObject out = new JsonObject();
        for (var entry : hud.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject placement = entry.getValue().getAsJsonObject(), clean = new JsonObject();
            boolean ok = true;
            for (var field : placement.entrySet()) {
                JsonElement value = field.getValue();
                if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                    double number = value.getAsDouble();
                    if (!Double.isFinite(number)) { ok = false; break; }
                    clean.addProperty(field.getKey(), field.getKey().equals("scale") ? Math.clamp(number, 0.25, 4) : number);
                } else if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) clean.add(field.getKey(), value);
            }
            if (ok) out.add(entry.getKey(), clean);
        }
        return out;
    }

    /** Replaces parts of the incoming profile with your own, as chosen in the import dialog. */
    private static void keepMine(JsonObject incoming, JsonObject mine, KeepMine keep) {
        if (keep == null) return;
        if (keep.hud()) incoming.remove("hud");
        JsonObject inModules = incoming.getAsJsonObject("modules"), myModules = mine.has("modules") ? mine.getAsJsonObject("modules") : new JsonObject();
        if (keep.visuals()) {
            for (String name : visualModules()) {
                inModules.remove(name);
                if (myModules.has(name)) inModules.add(name, myModules.get(name).deepCopy());
            }
            if (incoming.has("runtimeModules") && mine.has("runtimeModules")) {
                JsonObject inRuntime = incoming.getAsJsonObject("runtimeModules"), myRuntime = mine.getAsJsonObject("runtimeModules");
                for (String name : visualModules()) {
                    inRuntime.remove(name);
                    if (myRuntime.has(name)) inRuntime.add(name, myRuntime.get(name).deepCopy());
                }
            }
        }
        if (keep.keybinds()) {
            var rows = catalogRows();
            for (var entry : inModules.entrySet()) {
                JsonObject options = entry.getValue().getAsJsonObject().getAsJsonObject("options");
                JsonObject myOptions = myModules.has(entry.getKey()) && myModules.getAsJsonObject(entry.getKey()).has("options")
                    ? myModules.getAsJsonObject(entry.getKey()).getAsJsonObject("options") : new JsonObject();
                for (String bind : List.of("__Koth Bind", "__Koth Hold")) {
                    options.remove(bind);
                    if (myOptions.has(bind)) options.add(bind, myOptions.get(bind));
                }
                var known = rows.getOrDefault(entry.getKey(), Map.of());
                for (var row : known.values()) {
                    if (!"key".equals(row.get(1).getAsString())) continue;
                    String label = row.get(0).getAsString();
                    options.remove(label);
                    if (myOptions.has(label)) options.add(label, myOptions.get(label));
                }
            }
            if (incoming.has("runtimeModules")) {
                JsonObject myRuntime = mine.has("runtimeModules") ? mine.getAsJsonObject("runtimeModules") : new JsonObject();
                for (var entry : incoming.getAsJsonObject("runtimeModules").entrySet()) {
                    JsonObject state = entry.getValue().getAsJsonObject();
                    state.remove("key");
                    if (myRuntime.has(entry.getKey()) && myRuntime.getAsJsonObject(entry.getKey()).has("key"))
                        state.add("key", myRuntime.getAsJsonObject(entry.getKey()).get("key"));
                }
            }
        }
    }

    /**
     * Smallest shareable form of a profile: only modules you turned on or changed, only settings that differ from
     * their defaults, and nothing that looks private (webhooks, servers, IPs, file paths, URLs, account data).
     */
    static JsonObject compact(JsonObject profile) {
        var rows = catalogRows();
        JsonObject out = new JsonObject();
        out.add("modules", compactStates(profile.get("modules"), rows, false));
        if (profile.has("runtimeModules")) out.add("runtimeModules", compactStates(profile.get("runtimeModules"), rows, true));
        for (String key : List.of("theme", "accent", "customAccent", "opacity", "translucent", "frosted", "ambient", "classicSwitch",
                "hudOpacity", "compactHud", "showHud", "hud")) {
            if (profile.has(key) && !profile.get(key).isJsonNull()) out.add(key, profile.get(key).deepCopy());
        }
        return out;
    }

    /** True when a setting named like private data is a plain switch, number or colour that is fine to share. */
    private static boolean textless(String module, String key, List<JsonElement> row, JsonElement value) {
        return row != null && row.size() > 2 && TEXTLESS_KINDS.contains(row.get(1).getAsString())
            && !PRIVACY_SWITCH.matcher(key).matches() && clamp(module, row, value) != null;
    }

    private static JsonObject compactStates(JsonElement value, Map<String, Map<String, List<JsonElement>>> rows, boolean runtime) {
        JsonObject out = new JsonObject();
        if (value == null || !value.isJsonObject()) return out;
        for (var entry : value.getAsJsonObject().entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonObject state = entry.getValue().getAsJsonObject(), clean = new JsonObject();
            var known = rows.getOrDefault(entry.getKey(), Map.of());
            JsonObject options = new JsonObject();
            if (state.has("options") && state.get("options").isJsonObject()) {
                for (var option : state.getAsJsonObject("options").entrySet()) {
                    String key = option.getKey();
                    JsonElement current = option.getValue();
                    if (current == null || current.isJsonNull()) continue;
                    if (PRIVATE_KEY.matcher(key).matches() && !textless(entry.getKey(), key, known.get(key), current)) continue;
                    if (current.isJsonPrimitive() && current.getAsJsonPrimitive().isString() && PRIVATE_VALUE.matcher(current.getAsString()).matches()) continue;
                    var row = known.get(key);
                    if (row != null && row.size() > 2 && row.get(2).equals(current)) continue;
                    if (row == null && !key.startsWith("__Koth ")) continue;
                    options.add(key, current.deepCopy());
                }
            }
            boolean enabled = state.has("enabled") && state.get("enabled").isJsonPrimitive() && state.get("enabled").getAsBoolean();
            if (!enabled && options.isEmpty()) continue;
            if (state.has("enabled")) clean.add("enabled", state.get("enabled"));
            if (!runtime && state.has("explicitlySet")) clean.add("explicitlySet", state.get("explicitlySet"));
            if (runtime && state.has("key")) clean.add("key", state.get("key"));
            clean.add("options", options);
            out.add(entry.getKey(), clean);
        }
        return out;
    }

    // ---- star leaderboard (title screen mini-game) -----------------------------------------------------------------

    /** Adds star points caught since the last report to this month's leaderboard (at most 60 per report). */
    public static CompletableFuture<JsonElement> submitStars(KothSettings settings, int points) {
        JsonObject body = new JsonObject();
        body.addProperty("points", points);
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/stars"))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())));
    }

    /** This month's leaderboard: top players, your place and last month's winner. */
    public static CompletableFuture<JsonElement> starBoard(KothSettings settings) {
        return send(HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/stars")).GET());
    }

    // ---- plumbing -------------------------------------------------------------------------------------------------

    private static CompletableFuture<JsonElement> send(HttpRequest.Builder request) {
        request.timeout(READ_TIMEOUT).header("Accept", "application/json").header("User-Agent", "KOTH-Client/" + clientVersion())
            .header("X-Owner-Key", ownerKey()).header("X-Player-Hash", playerHash())
            .header("X-Player-Name", playerName().replaceAll("[^A-Za-z0-9_]", ""));
        return HTTP.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).thenApplyAsync(response -> {
            String text = response.body() == null ? "" : response.body();
            JsonElement parsed;
            try { parsed = JsonParser.parseString(text); } catch (RuntimeException malformed) { parsed = null; }
            if (response.statusCode() / 100 != 2) {
                String reason = parsed != null && parsed.isJsonObject() && parsed.getAsJsonObject().has("error")
                    ? parsed.getAsJsonObject().get("error").getAsString() : "Server error " + response.statusCode();
                throw new java.util.concurrent.CompletionException(new IOException(reason));
            }
            if (parsed == null) throw new java.util.concurrent.CompletionException(new IOException("The server sent an unexpected answer"));
            return parsed;
        }, NETWORK);
    }

    private interface IoSupplier<T> { T get() throws IOException; }
    /** Runs on the client thread (settings and catalog live there) and completes with its result. */
    private static <T> CompletableFuture<T> onClient(IoSupplier<T> work) {
        var result = new CompletableFuture<T>();
        MinecraftClient.getInstance().execute(() -> {
            try { result.complete(work.get()); }
            catch (IOException | RuntimeException failure) { result.completeExceptionally(failure); }
        });
        return result;
    }

    public static String message(Throwable failure) {
        Throwable cause = failure;
        while ((cause instanceof java.util.concurrent.CompletionException || cause instanceof java.util.concurrent.ExecutionException) && cause.getCause() != null) cause = cause.getCause();
        if (cause instanceof java.net.http.HttpTimeoutException) return "The server took too long to answer";
        if (cause instanceof java.net.ConnectException || cause instanceof java.nio.channels.UnresolvedAddressException) return "Can't reach the community server";
        String text = cause.getMessage();
        return text == null || text.isBlank() ? "Something went wrong" : text;
    }

    public static String normalizeCode(String code) {
        if (code == null) return null;
        String id = code.strip().toUpperCase(Locale.ROOT).replaceFirst("^KOTH-?", "");
        return id.matches("[2-9A-HJKMNP-Z]{8}") ? id : null;
    }

    /** The 10-character part of a share code (KOTH-ABCDE23456), or null. */
    public static String normalizeShareCode(String code) {
        if (code == null) return null;
        String id = code.strip().toUpperCase(Locale.ROOT).replaceFirst("^KOTH-?", "");
        return id.matches("[2-9A-HJKMNP-Z]{10}") ? id : null;
    }

    private static Listing listing(JsonObject row) {
        List<String> tags = new ArrayList<>();
        if (row.has("tags") && row.get("tags").isJsonArray())
            for (JsonElement tag : row.getAsJsonArray("tags")) if (tags.size() < 5) tags.add(string(tag, "", 16));
        tags.removeIf(String::isEmpty);
        String visibility = string(row.get("visibility"), "public", 10);
        return new Listing(string(row.get("id"), "", 16), string(row.get("code"), "", 24), string(row.get("name"), "Untitled", 40),
            string(row.get("author"), "Unknown", 24), string(row.get("category"), "Other", 16), string(row.get("client_version"), "", 40),
            string(row.get("description"), "", 160), finite(row.get("rating_avg"), 0), integer(row.get("rating_count"), 0),
            integer(row.get("downloads"), 0), longValue(row.get("created_at")),
            VISIBILITIES.contains(visibility) ? visibility : "public", List.copyOf(tags), bool(row.get("featured")), bool(row.get("verified")),
            Math.max(1, integer(row.get("current_version"), 1)), longValue(row.get("updated_at")), integer(row.get("reports"), 0),
            bool(row.get("hidden")), string(row.get("author_role"), "", 16), Math.max(0, integer(row.get("likes"), 0)),
            Math.max(0, integer(row.get("dislikes"), 0)));
    }

    private static long longValue(JsonElement value) {
        try { return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : 0; }
        catch (RuntimeException malformed) { return 0; }
    }

    private static boolean bool(JsonElement value) {
        return value != null && value.isJsonPrimitive() && (value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean()
            : value.getAsJsonPrimitive().isNumber() && value.getAsInt() != 0);
    }

    private static List<Listing> readCachedListing() {
        try {
            Path file = dir().resolve("listing-cache.json");
            if (!Files.exists(file)) return null;
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            List<Listing> parsed = new ArrayList<>();
            for (JsonElement element : root.getAsJsonArray("configs")) parsed.add(listing(element.getAsJsonObject()));
            return List.copyOf(parsed);
        } catch (IOException | RuntimeException unreadable) { return null; }
    }

    private static synchronized void loadVotes() {
        if (votesLoaded) return;
        votesLoaded = true;
        try {
            Path file = dir().resolve("votes.json");
            if (!Files.exists(file)) return;
            for (var entry : JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet())
                if (entry.getValue().isJsonPrimitive()) votes.put(entry.getKey(), Math.clamp(entry.getValue().getAsInt(), 1, 10));
        } catch (IOException | RuntimeException unreadable) { votes.clear(); }
    }

    private static synchronized void loadLikes() {
        if (likesLoaded) return;
        likesLoaded = true;
        try {
            Path file = dir().resolve("likes.json");
            if (!Files.exists(file)) return;
            for (var entry : JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet())
                if (entry.getValue().isJsonPrimitive()) {
                    int value = Integer.signum(entry.getValue().getAsInt());
                    if (value != 0) likes.put(entry.getKey(), value);
                }
        } catch (IOException | RuntimeException unreadable) { likes.clear(); }
    }

    private static void saveLikes() {
        JsonObject root = new JsonObject();
        synchronized (KothCommunityConfigs.class) { likes.forEach(root::addProperty); }
        try { writeAtomic(dir().resolve("likes.json"), GSON.toJson(root)); } catch (IOException ignored) {
            // The server keeps the vote; the local copy only remembers which button you pressed.
        }
    }

    private static void saveVotes() {
        JsonObject root = new JsonObject();
        synchronized (KothCommunityConfigs.class) { votes.forEach(root::addProperty); }
        try { writeAtomic(dir().resolve("votes.json"), GSON.toJson(root)); } catch (IOException ignored) {
            // Votes are also stored on the server; the local copy only remembers which number you picked.
        }
    }

    private static Map<String, String> tokens;

    /** Delete tokens of the configs you published from this game folder (published.json). */
    private static synchronized Map<String, String> tokens() {
        if (tokens != null) return tokens;
        tokens = new java.util.HashMap<>();
        try {
            Path file = dir().resolve("published.json");
            if (Files.exists(file)) {
                for (var entry : JsonParser.parseString(Files.readString(file)).getAsJsonObject().entrySet()) {
                    if (entry.getValue().isJsonPrimitive()) tokens.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
        } catch (IOException | RuntimeException unreadable) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Could not read published.json", unreadable);
        }
        return tokens;
    }

    /** True for a config you own: shared from this game folder, or listed by the server under your owner key. */
    public static boolean mine(String id) {
        if (tokens().containsKey(id)) return true;
        for (Listing item : myListings) if (item.id().equals(id)) return true;
        return false;
    }

    /** owner.json: one random owner key per Minecraft account (the server only stores its hash) and adopted uploads. */
    private static final class Owner {
        Map<String, String> keys = new HashMap<>();
        java.util.Set<String> claimed = new java.util.HashSet<>();
    }
    private static Owner owner;

    private static synchronized Owner owner() {
        if (owner != null) return owner;
        owner = new Owner();
        try {
            Path file = dir().resolve("owner.json");
            if (Files.exists(file)) {
                Owner read = GSON.fromJson(Files.readString(file), Owner.class);
                if (read != null) {
                    if (read.keys != null) read.keys.forEach((account, key) -> { if (key != null && key.matches("[0-9a-f]{64}")) owner.keys.put(account, key); });
                    if (read.claimed != null) owner.claimed.addAll(read.claimed);
                }
            }
        } catch (IOException | RuntimeException unreadable) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Could not read owner.json", unreadable);
        }
        return owner;
    }

    /** This account's owner key, created on first use. Sent as X-Owner-Key; never shown or logged. */
    private static synchronized String ownerKey() {
        String account = playerHash();
        String key = owner().keys.get(account);
        if (key != null) return key;
        byte[] bytes = new byte[32];
        new java.security.SecureRandom().nextBytes(bytes);
        key = HexFormat.of().formatHex(bytes);
        owner().keys.put(account, key);
        saveOwner();
        return key;
    }

    private static synchronized void markClaimed(String id) {
        if (owner().claimed.add(id)) saveOwner();
    }

    private static synchronized void saveOwner() {
        try { writeAtomic(dir().resolve("owner.json"), GSON.toJson(owner())); }
        catch (IOException | RuntimeException failure) { org.slf4j.LoggerFactory.getLogger("KOTH").warn("Could not save owner.json", failure); }
    }

    private static synchronized void rememberToken(String id, String token) {
        tokens().put(id, token);
        saveTokens(id);
    }

    private static synchronized void saveTokens(String id) {
        try {
            JsonObject root = new JsonObject();
            tokens().forEach(root::addProperty);
            writeAtomic(dir().resolve("published.json"), GSON.toJson(root));
        } catch (IOException | RuntimeException failure) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Could not save the delete token for community config {}", id, failure);
        }
    }

    /** Deletes one of your configs from the community server (owner key, or the delete token of an older upload). */
    public static CompletableFuture<Void> unpublish(KothSettings settings, String id) {
        if (missing(id)) return noId();
        if (!mine(id)) return CompletableFuture.failedFuture(new IOException("Only your own configs can be deleted"));
        String token = tokens().get(id);
        var request = HttpRequest.newBuilder(URI.create(baseUrl(settings) + "/api/configs/" + id)).DELETE();
        if (token != null) request.header("X-Author-Token", token);
        return send(request)
            .handleAsync((answer, failure) -> {
                if (failure != null) {
                    String reason = message(failure);
                    // Already gone on the server: forget the token as well.
                    if (!reason.equals("Config not found")) throw new java.util.concurrent.CompletionException(failure);
                }
                synchronized (KothCommunityConfigs.class) { tokens().remove(id); saveTokens(id); }
                listings = listings.stream().filter(item -> !item.id().equals(id)).toList();
                myListings = myListings.stream().filter(item -> !item.id().equals(id)).toList();
                return null;
            }, NETWORK);
    }

    /** .minecraft/koth/configs/community/ */
    public static Path dir() { return FabricLoader.getInstance().getGameDir().resolve("koth").resolve("configs").resolve("community"); }

    /** Write to a temp file, flush to disk, then move over the target in one step. */
    static void writeAtomic(Path target, String text) throws IOException {
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), "koth-community-", ".tmp");
        try {
            try (var channel = java.nio.channels.FileChannel.open(temp, java.nio.file.StandardOpenOption.WRITE, java.nio.file.StandardOpenOption.TRUNCATE_EXISTING)) {
                channel.write(java.nio.ByteBuffer.wrap(text.getBytes(StandardCharsets.UTF_8)));
                channel.force(true);
            }
            try { Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }

    public static String clientVersion() {
        for (String id : List.of("kothclient", "kothengine")) {
            var container = FabricLoader.getInstance().getModContainer(id);
            if (container.isPresent()) return container.get().getMetadata().getVersion().getFriendlyString();
        }
        return "unknown";
    }

    private static String playerName() {
        var session = MinecraftClient.getInstance().getSession();
        String name = session == null ? "" : session.getUsername();
        return name == null || name.isBlank() ? "Player" : name.substring(0, Math.min(24, name.length()));
    }

    /** SHA-256 of the account UUID (or name offline): identifies your uploads and votes without sending the UUID. */
    private static String playerHash() {
        var session = MinecraftClient.getInstance().getSession();
        Object uuid = session == null ? null : session.getUuidOrNull();
        String source = "koth-community:" + (uuid != null ? uuid.toString() : playerName().toLowerCase(Locale.ROOT));
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(source.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private static List<Listing> concat(List<Listing> a, List<Listing> b) { var all = new ArrayList<>(a); all.addAll(b); return List.copyOf(all); }
    private static String string(JsonElement value, String fallback, int max) {
        if (value == null || !value.isJsonPrimitive()) return fallback;
        String text = value.getAsString().replaceAll("\\p{Cntrl}", "").strip();
        return text.isEmpty() ? fallback : text.substring(0, Math.min(max, text.length()));
    }
    private static int integer(JsonElement value, int fallback) {
        try { return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsInt() : fallback; }
        catch (RuntimeException malformed) { return fallback; }
    }
    private static double finite(JsonElement value, double fallback) {
        try {
            double number = value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsDouble() : fallback;
            return Double.isFinite(number) ? number : fallback;
        } catch (RuntimeException malformed) { return fallback; }
    }
}
