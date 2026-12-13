package dev.koth.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.koth.client.KothClient;
import dev.koth.config.KothSettings;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.emote.KothEmotes;
import dev.koth.render.KothUiTexture;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.URI;
import java.net.UnixDomainSocketAddress;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * KOTH Client Discord Rich Presence &amp; Discord Account Link (Windows named pipes &amp; Linux/macOS IPC sockets).
 *
 * <p>Displays your live Minecraft 1.21.11 session on Discord with the official KOTH Client logo,
 * live play timer, current activity/emote, and a clickable {@code Join KOTH Discord} button pointing
 * to {@value #DISCORD_INVITE}.
 */
public final class KothDiscordProfile {
    public static final String MODULE = "Discord RPC";
    public static final String DISCORD_INVITE = "https://discord.gg/hvVKFmf2f";
    public static final String DISCORD_INVITE_SHORT = "discord.gg/hvVKFmf2f";
    /** Official KOTH Client Discord server icon hosted on Discord's native CDN. */
    public static final String KOTH_LOGO_URL =
        "https://cdn.discordapp.com/icons/1571594911566798953/b9e058b12f6224cf08b52933d1467f57.png?size=512";
    /** Bundled offline KOTH Client logo texture for the in-game Discord preview card &amp; mod icon. */
    public static final Identifier KOTH_LOGO_TEX = Identifier.of("kothclient", "textures/gui/koth-logo.png");
    /** Optional default Discord Application ID (set via build or -Dkoth.discordAppId=...). */
    public static final String DEFAULT_APP_ID = System.getProperty("koth.discordAppId", "").strip();

    public enum State { IDLE, CONNECTING, READY, NOT_RUNNING, NEEDS_APP_ID, FAILED }

    public record User(String id, String username, String globalName, String avatarHash) {
        public String display() { return globalName == null || globalName.isBlank() ? username : globalName; }
    }

    private static final Identifier AVATAR = Identifier.of("kothclient", "profile/discord_avatar");
    private static final long STARTED = System.currentTimeMillis() / 1000L;
    private static volatile State state = State.IDLE;
    private static volatile User user;
    private static volatile String problem = "";
    private static volatile boolean avatarReady;
    private static volatile String appId = "";
    private static volatile String activity;
    private static volatile String latestDetails = "Playing Minecraft 1.21.11 with KOTH Client";
    private static volatile String latestState = "Main Menu · " + DISCORD_INVITE_SHORT;
    private static volatile boolean reconnect;
    private static Thread worker;
    private static int ticks;

    private KothDiscordProfile() {}

    public static State state() { return state; }
    public static User user() { return user; }
    public static String problem() { return problem; }
    public static Identifier avatar() { return avatarReady ? AVATAR : null; }
    public static String currentDetails() { return latestDetails; }
    public static String currentState() { return latestState; }

    /** Formatted live session elapsed time (e.g. {@code 15:03} or {@code 1:04:22}) matching Discord's timer. */
    public static String elapsedLabel() {
        long secs = Math.max(0L, (System.currentTimeMillis() / 1000L) - STARTED);
        long h = secs / 3600L;
        long m = (secs % 3600L) / 60L;
        long s = secs % 60L;
        return h > 0
            ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
            : String.format(Locale.ROOT, "%02d:%02d", m, s);
    }

    /** Opens the official KOTH Client Discord server invite in the browser and copies it to clipboard. */
    public static void openDiscordInvite() {
        var client = MinecraftClient.getInstance();
        if (client != null && client.keyboard != null) {
            client.keyboard.setClipboard(DISCORD_INVITE);
        }
        try {
            Util.getOperatingSystem().open(URI.create(DISCORD_INVITE));
        } catch (RuntimeException ignored) {}
        var settings = KothClient.settings();
        if (settings != null) {
            settings.notices.add("koth-discord", "Opened KOTH Discord (" + DISCORD_INVITE_SHORT + ")", true);
        }
        KothUiSounds.sparkle();
    }

    /** Opens Discord Developer Portal so the user can create/copy their "KOTH Client" Application ID. */
    public static void openDeveloperPortal() {
        try {
            Util.getOperatingSystem().open(URI.create("https://discord.com/developers/applications"));
        } catch (RuntimeException ignored) {}
        var settings = KothClient.settings();
        if (settings != null) {
            settings.notices.add("koth-discord-portal", "Name app 'KOTH Client' & paste Application ID in Settings", true);
        }
        KothUiSounds.click();
    }

    public static boolean action(String key) {
        if ("Join KOTH Discord".equals(key)) { openDiscordInvite(); return true; }
        if ("Open Discord Portal".equals(key)) { openDeveloperPortal(); return true; }
        if ("Reconnect Discord".equals(key)) {
            reset();
            var s = KothClient.settings();
            if (s != null) s.notices.add("koth-discord-reconn", "Reconnecting to Discord...", true);
            return true;
        }
        return false;
    }

    /** Called every client tick: keeps the Discord IPC connection alive and presence updated. */
    public static void tick(MinecraftClient client, KothSettings settings, java.util.function.IntSupplier enabledModules) {
        if (++ticks % 40 != 1) return;
        var prefs = settings.preferences;
        String effectiveId = (prefs.discordAppId == null || prefs.discordAppId.isBlank()) ? DEFAULT_APP_ID : prefs.discordAppId;
        request(effectiveId);

        boolean rpcEnabled = prefs.discordPresence && KothRuntimeModules.nativeEnabled(MODULE);
        if (!rpcEnabled) {
            activity = null;
            return;
        }

        boolean showServer = prefs.discordShowServer || KothRuntimeModules.flag(MODULE, "Show Server", false);
        boolean showButton = KothRuntimeModules.flag(MODULE, "Show Discord Button", true);
        boolean showEmote = KothRuntimeModules.flag(MODULE, "Show Active Emote", true);
        boolean showModules = KothRuntimeModules.flag(MODULE, "Show Module Count", false);

        String details = "Playing Minecraft 1.21.11 with KOTH Client";
        String stateLine;
        var activeEmote = showEmote ? KothEmotes.activeEmote() : null;
        if (activeEmote != null) {
            stateLine = "Dancing: " + activeEmote.name() + " · " + DISCORD_INVITE_SHORT;
        } else if (client.world == null) {
            stateLine = "Main Menu · " + DISCORD_INVITE_SHORT;
        } else if (client.isIntegratedServerRunning()) {
            stateLine = "Singleplayer · " + DISCORD_INVITE_SHORT;
        } else {
            var server = client.getCurrentServerEntry();
            if (showServer && server != null && server.address != null && !dev.koth.module.KothStreamer.hideAddress()) {
                stateLine = "Playing on " + server.address;
            } else {
                stateLine = "Multiplayer · " + DISCORD_INVITE_SHORT;
            }
        }
        if (showModules) {
            int enabled = enabledModules.getAsInt();
            stateLine = enabled + (enabled == 1 ? " module" : " modules") + " · " + stateLine;
        }

        latestDetails = details;
        latestState = stateLine;

        StringBuilder json = new StringBuilder(256);
        json.append("{\"type\":0")
            .append(",\"details\":").append(quote(details))
            .append(",\"state\":").append(quote(stateLine))
            .append(",\"timestamps\":{\"start\":").append(STARTED).append('}')
            .append(",\"assets\":{\"large_image\":").append(quote(KOTH_LOGO_URL))
            .append(",\"large_text\":").append(quote("KOTH Client · Minecraft 1.21.11"))
            .append('}');
        if (showButton) {
            json.append(",\"buttons\":[{\"label\":\"Join KOTH Discord\",\"url\":")
                .append(quote(DISCORD_INVITE)).append("}]");
        }
        json.append('}');
        activity = json.toString();
    }

    /** Starts the connection, or restarts it when the application ID changes. */
    public static synchronized void request(String id) {
        String cleaned = id == null ? "" : id.strip();
        if (!cleaned.matches("\\d{15,22}")) {
            if (state != State.READY) state = State.NEEDS_APP_ID;
            appId = "";
            return;
        }
        if (!cleaned.equals(appId)) {
            appId = cleaned;
            reconnect = true;
            user = null;
            state = State.CONNECTING;
        }
        if (worker == null) {
            worker = new Thread(KothDiscordProfile::run, "KOTH Discord");
            worker.setDaemon(true);
            worker.start();
        }
    }

    /** Try again now (for example after starting Discord or changing the ID). */
    public static void reset() {
        reconnect = true;
        if (state != State.READY) state = State.CONNECTING;
    }

    private static void run() {
        while (true) {
            String id = appId;
            reconnect = false;
            if (id.isEmpty()) { sleep(1000); continue; }
            Connection connection = open(id);
            if (connection == null) { sleep(10_000); continue; }
            try (connection) {
                String sent = "";
                long lastSent = 0;
                while (!reconnect && id.equals(appId)) {
                    String wanted = activity == null ? "null" : activity;
                    long now = System.currentTimeMillis();
                    if (!wanted.equals(sent) || now - lastSent > 60_000) {
                        connection.write(1, "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":" + ProcessHandle.current().pid()
                            + ",\"activity\":" + wanted + "},\"nonce\":\"" + UUID.randomUUID() + "\"}");
                        Frame reply = connection.read();
                        if (reply.op == 2) throw new IOException("Discord closed the connection");
                        sent = wanted;
                        lastSent = now;
                    }
                    sleep(1000);
                }
            } catch (IOException | RuntimeException lost) {
                problem = lost.getMessage() == null ? lost.getClass().getSimpleName() : lost.getMessage();
                user = null;
                state = State.NOT_RUNNING;
                sleep(5000);
            }
        }
    }

    /** Connects and completes the handshake; returns null when no Discord client answers. */
    private static Connection open(String id) {
        boolean anySocket = false;
        for (int index = 0; index < 10; index++) {
            for (Connection connection : connections(index)) {
                anySocket = true;
                try {
                    connection.write(0, "{\"v\":1,\"client_id\":\"" + id + "\"}");
                    for (int frames = 0; frames < 4; frames++) {
                        Frame frame = connection.read();
                        JsonObject body = JsonParser.parseString(frame.json).getAsJsonObject();
                        if (frame.op == 1 && "READY".equals(text(body, "evt"))) {
                            JsonObject account = body.getAsJsonObject("data").getAsJsonObject("user");
                            user = new User(text(account, "id"), text(account, "username"),
                                text(account, "global_name"), text(account, "avatar"));
                            state = State.READY;
                            loadAvatar(user);
                            return connection;
                        }
                        if (frame.op == 2 || "ERROR".equals(text(body, "evt"))) {
                            JsonObject data = body.has("data") && body.get("data").isJsonObject() ? body.getAsJsonObject("data") : body;
                            problem = text(data, "message");
                            break;
                        }
                    }
                } catch (IOException | RuntimeException error) {
                    problem = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
                }
                try { connection.close(); } catch (IOException ignored) { }
            }
        }
        state = anySocket ? State.FAILED : State.NOT_RUNNING;
        return null;
    }

    private static void sleep(long millis) {
        long end = System.currentTimeMillis() + millis;
        while (!reconnect && System.currentTimeMillis() < end) {
            try { Thread.sleep(200); } catch (InterruptedException stop) { return; }
        }
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private static String text(JsonObject object, String key) {
        return object != null && object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : null;
    }

    private static void loadAvatar(User account) {
        avatarReady = false;
        String url = account.avatarHash() == null
            ? "https://cdn.discordapp.com/embed/avatars/" + (Long.parseUnsignedLong(account.id()) >>> 22) % 6 + ".png"
            : "https://cdn.discordapp.com/avatars/" + account.id() + "/" + account.avatarHash() + ".png?size=128";
        try {
            HttpResponse<byte[]> response = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build()
                .send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) return;
            NativeImage image = NativeImage.read(new ByteArrayInputStream(response.body()));
            MinecraftClient client = MinecraftClient.getInstance();
            client.execute(() -> {
                client.getTextureManager().registerTexture(AVATAR, new KothUiTexture(() -> "Discord avatar", image));
                avatarReady = true;
            });
        } catch (IOException | InterruptedException | RuntimeException ignored) {
            // The name still shows; the card falls back to the initial.
        }
    }

    private record Frame(int op, String json) {}

    private interface Connection extends AutoCloseable {
        void write(int op, String json) throws IOException;
        Frame read() throws IOException;
        @Override void close() throws IOException;
    }

    private static List<Connection> connections(int index) {
        List<Connection> found = new ArrayList<>();
        String name = "discord-ipc-" + index;
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
            try {
                found.add(new PipeConnection(new RandomAccessFile("\\\\.\\pipe\\" + name, "rw")));
            } catch (IOException notRunning) {
                // No Discord client on this pipe number.
            }
            return found;
        }
        List<String> roots = new ArrayList<>();
        for (String variable : List.of("XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP")) {
            String value = System.getenv(variable);
            if (value != null && !value.isBlank()) roots.add(value);
        }
        roots.add("/tmp");
        for (String root : roots) {
            for (String sub : List.of("", "app/com.discordapp.Discord/", "snap.discord/", "snap.discord-canary/")) {
                Path socket = Path.of(root, sub + name);
                if (!Files.exists(socket)) continue;
                try {
                    SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
                    channel.connect(UnixDomainSocketAddress.of(socket));
                    found.add(new SocketConnection(channel));
                } catch (IOException | UnsupportedOperationException unavailable) {
                    // Try the next location.
                }
            }
        }
        return found;
    }

    private static byte[] encode(int op, String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer frame = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
        frame.putInt(op).putInt(body.length).put(body);
        return frame.array();
    }

    private record PipeConnection(RandomAccessFile pipe) implements Connection {
        public void write(int op, String json) throws IOException { pipe.write(encode(op, json)); }
        public Frame read() throws IOException {
            byte[] header = new byte[8];
            pipe.readFully(header);
            ByteBuffer values = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            int op = values.getInt(), length = values.getInt();
            if (length < 0 || length > 1 << 20) throw new IOException("Unexpected Discord frame");
            byte[] body = new byte[length];
            pipe.readFully(body);
            return new Frame(op, new String(body, StandardCharsets.UTF_8));
        }
        public void close() throws IOException { pipe.close(); }
    }

    private record SocketConnection(SocketChannel channel) implements Connection {
        public void write(int op, String json) throws IOException { channel.write(ByteBuffer.wrap(encode(op, json))); }
        public Frame read() throws IOException {
            ByteBuffer header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
            while (header.hasRemaining()) if (channel.read(header) < 0) throw new IOException("Discord closed the socket");
            header.flip();
            int op = header.getInt(), length = header.getInt();
            if (length < 0 || length > 1 << 20) throw new IOException("Unexpected Discord frame");
            ByteBuffer body = ByteBuffer.allocate(length);
            while (body.hasRemaining()) if (channel.read(body) < 0) throw new IOException("Discord closed the socket");
            return new Frame(op, new String(body.array(), StandardCharsets.UTF_8));
        }
        public void close() throws IOException { channel.close(); }
    }
}
