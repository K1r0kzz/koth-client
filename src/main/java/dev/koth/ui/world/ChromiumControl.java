package dev.koth.ui.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Real clicks for Chromium-family apps (Spotify, Discord and other Electron apps, WebView2 apps). Such apps ignore
 * mouse messages posted to their window, so KOTH starts them with a local debugging port and sends input through the
 * Chrome DevTools Protocol instead. The port only listens on 127.0.0.1 and closes with the app.
 */
final class ChromiumControl implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger("KOTH");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(800)).build();
    /** Browsers keep their tabs and refuse a debugging port on the normal profile: KOTH does not restart them. */
    private static final Set<String> BROWSERS = Set.of("chrome", "msedge", "brave", "opera", "opera_gx", "vivaldi", "firefox", "arc");

    /** How a program draws its window. */
    enum Engine { NATIVE, CHROMIUM, WEBVIEW }

    private final WebSocket socket;
    private final AtomicInteger ids = new AtomicInteger(1);
    private final StringBuilder incoming = new StringBuilder();
    private volatile CompletableFuture<WebSocket> sending;
    private volatile int sizeRequest = -1;
    /** Page size in CSS pixels; client pixels / these = the device pixel ratio (and zoom). */
    private volatile double pageWidth, pageHeight, pixelRatio;
    private volatile boolean open = true;

    private ChromiumControl(WebSocket socket) {
        this.socket = socket;
        sending = CompletableFuture.completedFuture(socket);
    }

    /** The debugging port KOTH gives a program (always the same one for the same program). */
    static int port(String program) {
        if (program.equalsIgnoreCase("Spotify")) return 9555;
        return 9560 + Math.floorMod(program.toLowerCase(Locale.ROOT).hashCode(), 400);
    }

    /** Debugging port, and keep drawing while Minecraft covers the window (Chromium stops painting hidden windows). */
    static List<String> flags(int port) {
        return List.of("--remote-debugging-port=" + port, "--disable-features=CalculateNativeWinOcclusion",
            "--disable-backgrounding-occluded-windows", "--disable-renderer-backgrounding");
    }

    /** Connects to the app's page on its debugging port (the one titled like the window when there are several). */
    static CompletableFuture<ChromiumControl> connect(int port, String windowTitle) {
        HttpRequest list = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/json")).timeout(Duration.ofSeconds(2)).build();
        return HTTP.sendAsync(list, HttpResponse.BodyHandlers.ofString()).thenCompose(response -> {
            JsonArray pages = JsonParser.parseString(response.body()).getAsJsonArray();
            String url = null;
            int best = -1;
            String wanted = windowTitle == null ? "" : windowTitle.toLowerCase(Locale.ROOT);
            for (JsonElement element : pages) {
                JsonObject page = element.getAsJsonObject();
                String address = text(page, "url").toLowerCase(Locale.ROOT);
                if (!"page".equals(text(page, "type")) || !page.has("webSocketDebuggerUrl") || address.startsWith("devtools:")
                    || address.startsWith("chrome-extension:")) continue;
                String title = text(page, "title").toLowerCase(Locale.ROOT);
                int score = address.contains("xpui") ? 3 : !title.isEmpty() && (wanted.equals(title) || wanted.contains(title)) ? 2
                    : address.equals("about:blank") ? 0 : 1;
                if (score > best) {
                    best = score;
                    url = text(page, "webSocketDebuggerUrl");
                }
            }
            if (url == null) throw new IllegalStateException("No page to control on port " + port);
            ChromiumControl[] made = new ChromiumControl[1];
            return HTTP.newWebSocketBuilder().buildAsync(URI.create(url), new WebSocket.Listener() {
                @Override
                public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                    if (made[0] != null) made[0].received(data, last);
                    webSocket.request(1);
                    return null;
                }

                @Override
                public CompletionStage<?> onClose(WebSocket webSocket, int status, String reason) {
                    if (made[0] != null) made[0].open = false;
                    return null;
                }

                @Override
                public void onError(WebSocket webSocket, Throwable error) {
                    if (made[0] != null) made[0].open = false;
                }
            }).thenApply(webSocket -> {
                made[0] = new ChromiumControl(webSocket);
                made[0].refreshSize();
                return made[0];
            });
        });
    }

    /** Spotify's program file: the Microsoft Store alias, or the installer's copy; null when not installed. */
    static Path spotifyProgram() {
        String local = System.getenv("LOCALAPPDATA"), roaming = System.getenv("APPDATA");
        List<Path> places = new ArrayList<>();
        if (local != null) places.add(Path.of(local, "Microsoft", "WindowsApps", "Spotify.exe"));
        if (roaming != null) places.add(Path.of(roaming, "Spotify", "Spotify.exe"));
        for (Path place : places) if (Files.exists(place, LinkOption.NOFOLLOW_LINKS)) return place;
        return null;
    }

    /**
     * The file that starts a program again, or null when KOTH should not restart it (browsers) or cannot (a Store app
     * without a command alias).
     */
    static Path launcher(String program, String imagePath) {
        if (program.equalsIgnoreCase("Spotify")) return spotifyProgram();
        if (BROWSERS.contains(program.toLowerCase(Locale.ROOT)) || imagePath == null || startedMinecraft(program)) return null;
        if (imagePath.toLowerCase(Locale.ROOT).contains("\\windowsapps\\")) {
            String local = System.getenv("LOCALAPPDATA");
            Path alias = local == null ? null : Path.of(local, "Microsoft", "WindowsApps", program + ".exe");
            return alias != null && Files.exists(alias, LinkOption.NOFOLLOW_LINKS) ? alias : null;
        }
        Path path = Path.of(imagePath);
        return Files.exists(path) ? path : null;
    }

    /** True when the program is one of the processes that started this game (its launcher): never close it. */
    private static boolean startedMinecraft(String program) {
        String file = "\\" + program.toLowerCase(Locale.ROOT) + ".exe";
        java.util.Optional<ProcessHandle> parent = ProcessHandle.current().parent();
        for (int depth = 0; depth < 8 && parent.isPresent(); depth++) {
            ProcessHandle process = parent.get();
            if (process.info().command().map(path -> path.toLowerCase(Locale.ROOT).endsWith(file)).orElse(false)) return true;
            parent = process.parent();
        }
        return false;
    }

    /** Starts Spotify so KOTH can click in it. False when Spotify is not installed. */
    static boolean launchSpotify() {
        Path program = spotifyProgram();
        return program != null && launch(program, Engine.CHROMIUM, port("Spotify"));
    }

    /** Starts a program with its debugging port: as arguments for Chromium apps, through WebView2's variable otherwise. */
    static boolean launch(Path program, Engine engine, int port) {
        List<String> command = new ArrayList<>();
        command.add(program.toString());
        if (engine == Engine.CHROMIUM) command.addAll(flags(port));
        String webviewFlags = String.join(" ", flags(port));
        try {
            ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
            if (program.getParent() != null && !program.toString().toLowerCase(Locale.ROOT).contains("\\windowsapps\\")) {
                builder.directory(program.getParent().toFile());
            }
            builder.environment().put("WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS", webviewFlags);
            builder.start();
            return true;
        } catch (IOException direct) {
            // A Store alias some systems only open through the shell.
            List<String> shell = new ArrayList<>(List.of("cmd.exe", "/d", "/c", "start", "\"\""));
            shell.addAll(command);
            try {
                ProcessBuilder builder = new ProcessBuilder(shell).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
                builder.environment().put("WEBVIEW2_ADDITIONAL_BROWSER_ARGUMENTS", webviewFlags);
                builder.start();
                return true;
            } catch (IOException error) {
                LOG.warn("Could not start {}", program, error);
                return false;
            }
        }
    }

    /**
     * Closes every process of the program (unsaved work in it is lost), then starts it again with its debugging port.
     * Blocks; call off the render thread.
     */
    static boolean restart(String program, String imagePath, Engine engine) {
        Path launcher = launcher(program, imagePath);
        if (launcher == null) return false;
        String file = "\\" + program.toLowerCase(Locale.ROOT) + ".exe";
        List<ProcessHandle> running = ProcessHandle.allProcesses()
            .filter(process -> process.info().command().map(path -> path.toLowerCase(Locale.ROOT).endsWith(file)).orElse(false))
            .toList();
        running.forEach(ProcessHandle::destroy);
        try {
            // No /T: the program's children (Minecraft itself, when a launcher started it) must keep running.
            new ProcessBuilder("taskkill.exe", "/IM", program + ".exe", "/F").redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor(5, TimeUnit.SECONDS);
            long until = System.nanoTime() + 6_000_000_000L;
            while (System.nanoTime() < until && running.stream().anyMatch(ProcessHandle::isAlive)) Thread.sleep(100);
            Thread.sleep(600);
        } catch (IOException error) {
            LOG.debug("taskkill failed", error);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
        return launch(launcher, engine, port(program));
    }

    private static String text(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    boolean isOpen() {
        return open && !socket.isOutputClosed();
    }

    /** Asks the page for its size (it changes when the window is resized or zoomed). */
    void refreshSize() {
        int id = ids.getAndIncrement();
        sizeRequest = id;
        send("{\"id\":" + id + ",\"method\":\"Runtime.evaluate\",\"params\":{\"expression\":"
            + "\"JSON.stringify([innerWidth,innerHeight,devicePixelRatio])\",\"returnByValue\":true}}");
    }

    private void received(CharSequence data, boolean last) {
        incoming.append(data);
        if (!last) return;
        String message = incoming.toString();
        incoming.setLength(0);
        try {
            JsonObject json = JsonParser.parseString(message).getAsJsonObject();
            if (json.has("id") && json.get("id").getAsInt() == sizeRequest && json.has("result")) {
                String value = json.getAsJsonObject("result").getAsJsonObject("result").get("value").getAsString();
                JsonArray size = JsonParser.parseString(value).getAsJsonArray();
                pageWidth = size.get(0).getAsDouble();
                pageHeight = size.get(1).getAsDouble();
                pixelRatio = size.size() > 2 ? size.get(2).getAsDouble() : 0;
            }
        } catch (RuntimeException ignored) {
            // Events and other replies are not needed.
        }
    }

    /**
     * One mouse event at a point of the window's client area (pixels), scaled to the page's CSS pixels.
     * type: mouseMoved, mousePressed, mouseReleased or mouseWheel; button: none, left, right or middle.
     */
    void mouse(String type, double x, double y, int clientWidth, int clientHeight, String button, int buttons, int clicks,
               double wheelY) {
        double pageX, pageY;
        if (pixelRatio > 0 && pageHeight > 0) {
            // The page sits at the bottom of the window: anything above it (a browser's own title bar) is not page.
            double top = Math.max(0, clientHeight - pageHeight * pixelRatio);
            if (y < top) return;
            pageX = x / pixelRatio;
            pageY = (y - top) / pixelRatio;
        } else {
            pageX = pageWidth > 0 ? x * pageWidth / clientWidth : x;
            pageY = pageHeight > 0 ? y * pageHeight / clientHeight : y;
        }
        StringBuilder json = new StringBuilder(160).append("{\"id\":").append(ids.getAndIncrement())
            .append(",\"method\":\"Input.dispatchMouseEvent\",\"params\":{\"type\":\"").append(type)
            .append("\",\"x\":").append(String.format(Locale.ROOT, "%.1f", pageX))
            .append(",\"y\":").append(String.format(Locale.ROOT, "%.1f", pageY))
            .append(",\"button\":\"").append(button).append("\",\"buttons\":").append(buttons);
        if (clicks > 0) json.append(",\"clickCount\":").append(clicks);
        if (type.equals("mouseWheel")) json.append(",\"deltaX\":0,\"deltaY\":").append(String.format(Locale.ROOT, "%.1f", wheelY));
        send(json.append("}}").toString());
    }

    /** Messages go out one after another (a WebSocket takes one send at a time). */
    private synchronized void send(String json) {
        if (!isOpen()) return;
        sending = sending.thenCompose(ws -> ws.sendText(json, true)).exceptionally(error -> {
            open = false;
            LOG.debug("App control send failed", error);
            return socket;
        });
    }

    @Override
    public void close() {
        open = false;
        socket.abort();
    }
}
