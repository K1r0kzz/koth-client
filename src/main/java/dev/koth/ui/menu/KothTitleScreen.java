package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import com.google.gson.JsonParser;
import dev.koth.client.KothClient;
import dev.koth.module.KothRuntimeModules;
import dev.koth.module.KothSpotifyBridge;
import dev.koth.module.visual.halo.KothHalo;
import dev.koth.module.visual.wings.KothWings;
import dev.koth.render.KothLiquidGlass;
import dev.koth.render.KothUiTexture;
import dev.koth.ui.KothMinecraftProfile;
import dev.koth.ui.KothUiSounds;
import dev.koth.ui.preview.PreviewAvatar;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.network.NetworkingBackend;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.lwjgl.glfw.GLFW;

/**
 * KOTH main menu. A living sky (stars dodge the cursor, click for shockwaves, catch the bright stars,
 * shooting stars, aurora at night), the brand with secrets (click the logo, type "koth", the Konami code,
 * type "snake"), your skin next to the menu, quick join with live ping, the current Spotify track and a
 * "What's new" card. All motion is float-translated through the matrix so it glides sub-pixel.
 */
public final class KothTitleScreen extends Screen {
    private static final Identifier LOGO = Identifier.of("kothclient", "textures/gui/summit.png");
    /** Synthetic italic: Inter sheared ~12 degrees through the matrix, crisp at any scale. */
    private static final Matrix3x2f ITALIC = new Matrix3x2f(1, 0, -.21f, 1, 0, 0);
    private static final int[] KONAMI = {GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_DOWN,
        GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_A};
    private static final ExecutorService PING = Executors.newFixedThreadPool(2, r -> {
        var thread = new Thread(r, "KOTH menu ping");
        thread.setDaemon(true);
        return thread;
    });
    private static boolean shownOnce;
    /** The sky keeps its state when you come back to the menu. */
    private static final KothMenuStars SKY = new KothMenuStars();

    private record Hit(String key, int x, int y, int w, int h, Runnable action) {
        boolean contains(double px, double py) { return px >= x && py >= y && px < x + w && py < y + h; }
    }

    private static final class Popup { float x, y, age; String text; }

    private final List<Hit> hits = new ArrayList<>();
    private final List<ServerInfo> servers = new ArrayList<>();
    private final List<Identifier> serverIcons = new ArrayList<>();
    private static final Map<String, Identifier> ICONS = new HashMap<>();
    private static final Map<String, Integer> ICON_HASH = new HashMap<>();
    private static int iconSequence;
    private final Map<String, Long> sheenStart = new HashMap<>();
    private final List<Popup> popups = new ArrayList<>();
    private final AtomicBoolean iconsDirty = new AtomicBoolean();
    private MultiplayerServerListPinger pinger;

    private long openedAt;
    private final double introLength;
    private String pressed;
    private long pressedAt;
    private int keyFocus = -1;
    private float leanX, leanY;
    private long lastFrame;
    private float dt;

    // secrets
    private final float[] letterPos = new float[4], letterVel = new float[4];
    private final StringBuilder typed = new StringBuilder();
    private int konami;
    private final List<Long> logoClicks = new ArrayList<>();
    private long logoKick;
    private float logoX, logoY, logoR;
    private KothSnake snake;
    /** Wallpaper picker overlay. */
    private boolean picker;
    private long pickerAt;
    private final List<Hit> pickerHits = new ArrayList<>();

    private boolean modal() { return snake != null || picker; }
    private String toast;
    private long toastAt;
    private long lastCatchAt;

    // avatar
    private long avatarJumpAt;
    private float avatarX, avatarY, avatarW, avatarH;
    private boolean avatarShown;
    /** Drag-to-rotate: extra body yaw the player gave the model (kept after release). */
    private float avatarYaw, avatarDragX, avatarDragYaw;
    private boolean avatarHeld, avatarDragged;

    // what's new
    private String changelogVersion;
    private List<String> changelog = List.of();
    private String changelogTitle = "What's new";
    private long changelogClosedAt;

    public KothTitleScreen() {
        super(Text.literal("KOTH Client"));
        introLength = shownOnce ? .45 : 1.0;
        shownOnce = true;
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void init() {
        servers.clear();
        serverIcons.clear();
        try {
            var list = new ServerList(client);
            list.loadFile();
            // Pinned servers (right-click in Quick Join) first, in the order they were pinned.
            var all = new java.util.ArrayList<ServerInfo>();
            for (int i = 0; i < list.size(); i++) all.add(list.get(i));
            var pinned = pinnedServers();
            all.sort(java.util.Comparator.comparingInt(info -> {
                int index = pinned.indexOf(info.address);
                return index < 0 ? Integer.MAX_VALUE : index;
            }));
            for (int i = 0; i < all.size() && servers.size() < 3; i++) servers.add(all.get(i));
        } catch (RuntimeException ignored) {}
        for (ServerInfo info : servers) serverIcons.add(icon(info));
        startPings();
        loadChangelog();
    }

    private static List<String> pinnedServers() {
        var settings = KothClient.settings();
        return settings == null || settings.preferences.pinnedServers == null ? List.of() : settings.preferences.pinnedServers;
    }

    /** Right-click on a Quick Join row: pins the server to the top, or unpins it. */
    private void togglePin(int index) {
        var settings = KothClient.settings();
        if (settings == null || index < 0 || index >= servers.size()) return;
        String address = servers.get(index).address;
        var pinned = settings.preferences.pinnedServers;
        boolean pin = !pinned.remove(address);
        if (pin) pinned.add(address);
        settings.save();
        // Reorder what is shown without pinging again: pinned rows first, the rest keep their order.
        var order = new java.util.ArrayList<Integer>();
        for (int i = 0; i < servers.size(); i++) order.add(i);
        order.sort(java.util.Comparator.comparingInt(i -> {
            int at = pinned.indexOf(servers.get(i).address);
            return at < 0 ? Integer.MAX_VALUE : at;
        }));
        var sortedServers = new java.util.ArrayList<ServerInfo>();
        var sortedIcons = new java.util.ArrayList<Identifier>();
        for (int i : order) {
            sortedServers.add(servers.get(i));
            if (i < serverIcons.size()) sortedIcons.add(serverIcons.get(i));
        }
        servers.clear();
        servers.addAll(sortedServers);
        serverIcons.clear();
        serverIcons.addAll(sortedIcons);
        KothUiSounds.click();
    }

    private void startPings() {
        if (pinger != null) pinger.cancel();
        pinger = new MultiplayerServerListPinger();
        var current = pinger;
        boolean nativeTransport = client.options.shouldUseNativeTransport();
        for (ServerInfo info : servers) {
            info.setStatus(ServerInfo.Status.PINGING);
            PING.execute(() -> {
                try {
                    current.add(info, () -> {}, () -> iconsDirty.set(true), NetworkingBackend.remote(nativeTransport));
                } catch (Exception unreachable) {
                    info.setStatus(ServerInfo.Status.UNREACHABLE);
                    info.ping = -1;
                }
            });
        }
    }

    private void loadChangelog() {
        var settings = KothClient.settings();
        changelogVersion = FabricLoader.getInstance().getModContainer("kothclient")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
        if (settings == null || changelogVersion.isEmpty() || changelogVersion.equals(settings.preferences.seenChangelog)) {
            changelog = List.of();
            return;
        }
        try (var reader = client.getResourceManager().getResource(Identifier.of("kothclient", "whats-new.json")).orElseThrow().getReader()) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            changelogTitle = json.has("title") ? json.get("title").getAsString() : "What's new";
            var items = new ArrayList<String>();
            json.getAsJsonArray("items").forEach(item -> items.add(item.getAsString()));
            changelog = List.copyOf(items);
        } catch (Exception missing) {
            changelog = List.of();
        }
    }

    @Override
    public void tick() {
        if (pinger != null) pinger.tick();
    }

    @Override
    public void removed() {
        if (pinger != null) pinger.cancel();
        pinger = null;
    }

    private Identifier icon(ServerInfo info) {
        byte[] favicon = info.getFavicon();
        if (favicon == null || info.address == null) return null;
        int hash = Arrays.hashCode(favicon);
        Identifier known = ICONS.get(info.address);
        if (known != null && ICON_HASH.getOrDefault(info.address, 0) == hash && alive(known)) return known;
        try {
            var image = NativeImage.read(favicon);
            Identifier id = Identifier.of("kothclient", "menu/server_" + iconSequence++);
            client.getTextureManager().registerTexture(id, new KothUiTexture(() -> "KOTH server icon", image));
            if (known != null) client.getTextureManager().destroyTexture(known);
            ICONS.put(info.address, id);
            ICON_HASH.put(info.address, hash);
            return id;
        } catch (Exception broken) {
            return null;
        }
    }

    private boolean alive(Identifier id) {
        var texture = client.getTextureManager().getTexture(id);
        return texture instanceof KothUiTexture && texture.getGlTexture() != null && !texture.getGlTexture().isClosed();
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean shouldPause() { return false; }

    // ------------------------------------------------------------------ motion helpers

    private double elapsed() { return openedAt == 0 ? 0 : (System.nanoTime() - openedAt) / 1e9 / introLength; }

    /** Intro progress for an element appearing {@code order} steps in (staggered 60 ms, 520 ms each, quintic ease-out). */
    private float intro(int order) {
        double t = Math.clamp((elapsed() - order * .06) / .52, 0, 1);
        return (float)(1 - Math.pow(1 - t, 5));
    }

    private void push(DrawContext g, float dx, float dy) {
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(dx, dy);
    }

    private void pop(DrawContext g) { g.getMatrices().popMatrix(); }

    private void italic(DrawContext g, String text, float x, float y, int size, int color, boolean bold) {
        push(g, x, y + size);
        g.getMatrices().mul(ITALIC);
        type().draw(g, text, 0, -size, size, color, bold);
        pop(g);
    }

    private int italicWidth(String text, int size, boolean bold) { return type().width(text, size, bold) + Math.round(size * .21f); }

    private void toast(String text) {
        toast = text;
        toastAt = System.nanoTime();
    }

    // ------------------------------------------------------------------ frame

    /**
     * GUI units per menu unit. The menu is laid out in its own units (1080p framebuffer = 960x540, same as GUI
     * scale 2) so it looks the same at every GUI scale, including Auto; only the window size changes it.
     */
    private float k = 1;

    private float menuScale() {
        var window = client.getWindow();
        double gui = Math.max(1, window.getScaleFactor());
        double unit = Math.min(window.getFramebufferHeight() / 540.0, window.getFramebufferWidth() / 760.0);
        unit = Math.max(1, unit);
        return (float)(unit / gui);
    }

    private float vx(double guiCoordinate) { return (float)(guiCoordinate / k); }

    /** Runs {@code body} with width, height and the pose in menu units. */
    private void scaled(DrawContext g, Runnable body) {
        k = menuScale();
        int guiWidth = width, guiHeight = height;
        width = Math.max(1, Math.round(guiWidth / k));
        height = Math.max(1, Math.round(guiHeight / k));
        g.getMatrices().pushMatrix();
        try {
            g.getMatrices().scale(k, k);
            body.run();
        } finally {
            g.getMatrices().popMatrix();
            width = guiWidth;
            height = guiHeight;
        }
    }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        scaled(g, () -> renderBackgroundScaled(g, Math.round(vx(mouseX)), Math.round(vx(mouseY)), delta));
    }

    private void renderBackgroundScaled(DrawContext g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        if (openedAt == 0) {
            openedAt = now;
            if (introLength >= 1) KothMenus.welcomeOnce();
        }
        dt = lastFrame == 0 ? 0 : Math.min(.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        beginFrame();
        background(g, width, height, mouseX, mouseY, false);
        SKY.render(g, width, height, mouseX, mouseY, dt, starAlpha(), !modal(), this::caught);
    }

    private static final boolean LOG_FPS = Boolean.getBoolean("koth.logFps");
    private long fpsLoggedAt;

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        scaled(g, () -> renderScaled(g, Math.round(vx(mouseX)), Math.round(vx(mouseY)), delta));
    }

    private void renderScaled(DrawContext g, int mouseX, int mouseY, float delta) {
        long nowNs = System.nanoTime();
        // First launch: the setup steps open once over the menu.
        var setup = KothClient.settings();
        if (setup != null && !setup.preferences.onboarded && client.world == null) {
            client.setScreen(new KothSetupWizard(this));
            return;
        }
        // Dev only: -Dkoth.logFps=true logs the menu frame rate every 3 seconds (performance checks). No effect otherwise.
        if (LOG_FPS && nowNs - fpsLoggedAt > 3_000_000_000L) {
            fpsLoggedAt = nowNs;
            org.slf4j.LoggerFactory.getLogger("KOTH").info("Menu FPS {} (wallpaper {})", client.getCurrentFps(), KothWallpapers.current().label);
        }
        hits.clear();
        var type = type();
        var paint = paint();
        int accent = accent();
        double now = nowNs / 1e9;
        boolean compact = height < 300;

        // Letter springs (typing "koth" makes them jump).
        for (int i = 0; i < 4; i++) {
            letterVel[i] += (-letterPos[i] * 260 - letterVel[i] * 14) * dt;
            letterPos[i] += letterVel[i] * dt;
        }

        // The centre block leans toward the cursor; damped, so it glides.
        float k = 1 - (float)Math.exp(-dt * 4);
        leanX += ((mouseX / (float)Math.max(1, width) - .5f) * -7 - leanX) * k;
        leanY += ((mouseY / (float)Math.max(1, height) - .5f) * -5 - leanY) * k;
        int hitDX = Math.round(leanX), hitDY = Math.round(leanY);

        int logo = compact ? 34 : 44;
        int title = compact ? 38 : 50;
        int script = compact ? 13 : 16;
        int bw = compact ? 118 : 138, bh = compact ? 26 : 30, gap = 8;
        int quickH = servers.isEmpty() ? 34 : 18 + servers.size() * 24 + 4;
        int blockH = logo + 8 + title + script + 18 + bh + 10 + quickH;
        int top = Math.max(compact ? 30 : 40, (height - 40 - blockH) / 2);
        int cx = width / 2;

        avatar(g, mouseX, mouseY, intro(4), now);

        push(g, leanX, leanY);

        // ---- logo: springs in, floats, tilts toward the cursor, bounces when clicked; a halo breathes behind it
        float la = intro(0);
        float pop = easeBack(elapsed() / .6);
        float bob = (float)Math.sin(now * 1.5) * 1.6f;
        float breathe = .5f + .5f * (float)Math.sin(now * 1.05);
        float kick = logoKick == 0 ? 0 : 1 - ease((nowNs - logoKick) / 1e9 / .45);
        int halo = logo + 28, ring = logo + 14;
        logoX = cx + hitDX;
        logoY = top + logo / 2f + hitDY;
        logoR = logo / 2f + 6;
        boolean overLogo = Math.hypot(mouseX - logoX, mouseY - logoY) < logoR;
        float logoHover = hover("logo", overLogo);
        push(g, 0, bob);
        paint.fadingPanel(g, cx - halo / 2, top + logo / 2 - halo / 2, halo, halo, halo / 2, alpha(accent, .10f + .08f * logoHover), 0,
            Math.round(255 * la * (.5f + .5f * breathe)));
        paint.fadingPanel(g, cx - ring / 2, top + logo / 2 - ring / 2, ring, ring, ring / 2, 0, alpha(accent, .5f),
            Math.round(255 * la * Math.min(1, .22f + .38f * breathe + .4f * logoHover + kick)));
        float scale = (.72f + .28f * pop) * (1 + .12f * kick * (float)Math.sin(kick * Math.PI * 3)) * (1 + .04f * logoHover);
        float tilt = Math.clamp((mouseX - logoX) / 260f, -.12f, .12f) * (.4f + .6f * logoHover);
        push(g, cx, top + logo / 2f);
        g.getMatrices().rotate(tilt);
        g.getMatrices().scale(scale, scale);
        g.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, -logo / 2, -logo / 2, 0, 0, logo, logo, 128, 128, 128, 128, alpha(0xFFFFFFFF, la));
        dev.koth.ui.KothFestiveLogo.hat(g, -logo / 2, -logo / 2, logo, la);
        pop(g);
        pop(g);

        // ---- KOTH: letters rise one by one and can jump; a light sweep crosses them every few seconds
        String word = "KOTH";
        int[] widths = new int[word.length()];
        int spacing = Math.max(1, Math.round(title * .03f)), ww = -spacing;
        for (int i = 0; i < word.length(); i++) { widths[i] = type.width(word.substring(i, i + 1), title, true); ww += widths[i] + spacing; }
        int baseY = top + logo + 6;
        int lx = cx - ww / 2;
        for (int i = 0; i < word.length(); i++) {
            float a = intro(1 + i);
            String letter = word.substring(i, i + 1);
            float jump = letterPos[i];
            push(g, 0, 14 * (1 - a) + jump);
            type.draw(g, letter, lx, baseY + 3 - Math.round(jump * .25f), title, alpha(accent, .36f * a), true);
            type.draw(g, letter, lx, baseY, title, alpha(mix(mix(INK, accent, .06f), mix(accent, 0xFFFFFFFF, .3f), Math.min(1, -jump / 12)), a), true);
            pop(g);
            lx += widths[i] + spacing;
        }
        double sweep = (now % 5.0) / 1.2;
        if (sweep < 1 && intro(6) >= 1) {
            int band = 26;
            float sx0 = cx - ww / 2f - band + (float)(ease(sweep) * (ww + band * 2));
            for (int layer = 0; layer < 3; layer++) {
                int inset = layer * 6;
                g.enableScissor(Math.round(sx0) + inset, baseY - 2, Math.round(sx0) + band - inset, baseY + title + 8);
                lx = cx - ww / 2;
                for (int i = 0; i < word.length(); i++) {
                    type.draw(g, word.substring(i, i + 1), lx, baseY, title, alpha(mix(accent, 0xFFFFFFFF, .6f), .28f), true);
                    lx += widths[i] + spacing;
                }
                g.disableScissor();
            }
        }

        // ---- "client" in italic, flanked by hairlines that draw outward
        float sa = intro(6);
        String sub = "client";
        int sw = italicWidth(sub, script, false);
        float subY = baseY + title + 2 + 6 * (1 - sa);
        italic(g, sub, cx - sw / 2f, subY, script, alpha(mix(accent, 0xFFFFFFFF, .25f), sa), false);
        // Fixed-width hairlines that fade in (no width animation), fading out toward their far ends.
        float lineIn = ease((elapsed() - .5) / .5);
        int ly = Math.round(subY + script / 2f + 1);
        if (lineIn > .01f) {
            hairline(g, cx - sw / 2 - 8 - 26, ly, 26, alpha(accent, .7f * sa * lineIn), true);
            hairline(g, cx + sw / 2 + 8, ly, 26, alpha(accent, .7f * sa * lineIn), false);
        }

        // ---- primary buttons
        int by = baseY + title + script + 16;
        float ba = intro(7);
        push(g, 0, 10 * (1 - ba));
        primary(g, "multiplayer", "Multiplayer", cx - bw - gap / 2, by, bw, bh, mouseX - hitDX, mouseY - hitDY, ba, this::multiplayer, hitDX, hitDY);
        secondary(g, "singleplayer", "Singleplayer", cx + gap / 2, by, bw, bh, mouseX - hitDX, mouseY - hitDY, ba, () -> client.setScreen(new SelectWorldScreen(this)), hitDX, hitDY);
        pop(g);

        // ---- quick join with live ping
        if (iconsDirty.getAndSet(false)) for (int i = 0; i < servers.size(); i++) serverIcons.set(i, icon(servers.get(i)));
        int cw = bw * 2 + gap;
        quickJoin(g, cx - cw / 2, by + bh + 10, cw, mouseX - hitDX, mouseY - hitDY, intro(8), hitDX, hitDY, now);

        pop(g); // lean

        // ---- corners
        float ca = intro(3);
        push(g, 0, -8 * (1 - ca));
        profile(g, 10, 10, ca, mouseX, mouseY);
        stats(g, ca);
        pop(g);
        combo(g, nowNs);

        // ---- side cards
        whatsNew(g, mouseX, mouseY, intro(11), nowNs);
        spotify(g, mouseX, mouseY, intro(12));

        // ---- dock
        float da = intro(10);
        push(g, 0, 14 * (1 - da));
        dock(g, mouseX, mouseY, da);
        pop(g);

        // ---- footer
        float fa = intro(12);
        italic(g, "KOTH Client", 10, height - 16, 8, alpha(INK, fa * .55f), true);
        type.draw(g, dev.koth.KothEdition.versionName(), 10 + italicWidth("KOTH Client", 8, true) + 4, height - 16, 8, alpha(accent, fa * .75f), false);
        String classic = "Classic menu";
        int clw = type.width(classic, 8, false);
        boolean overClassic = mouseX >= width - 10 - clw && mouseX < width - 10 && mouseY >= height - 18 && mouseY < height - 6;
        float ch = hover("classic", overClassic);
        type.draw(g, classic, width - 10 - clw, height - 16, 8, alpha(mix(MUTED, accent, ch), fa * (.6f + .4f * ch)), false);
        g.fill(width - 10 - clw, height - 6, width - 10, height - 5, alpha(accent, .8f * ch * fa));
        hits.add(new Hit("classic", width - 10 - clw, height - 18, clw, 12, this::classicMenu));

        popups(g);
        toastLayer(g, nowNs);
        if (snake != null) snake.render(g, width, height, dt);
        if (picker) picker(g, mouseX, mouseY);

        // ---- first launch: fade up from black
        if (introLength >= 1) {
            float black = 1 - ease(((nowNs - openedAt) / 1e9) / .5);
            if (black > 0) g.fill(0, 0, width, height, alpha(0xFF000000, black));
        }
        if (pressed != null && nowNs - pressedAt > 400_000_000L) pressed = null;
    }

    // ------------------------------------------------------------------ pieces

    /** A 1-px horizontal line whose opacity falls off toward one end ({@code fadeLeft}: toward the left). */
    private static void hairline(DrawContext g, int x, int y, int w, int color, boolean fadeLeft) {
        float base = (color >>> 24) / 255f;
        for (int i = 0; i < w; i++) {
            float f = (i + .5f) / w;
            float k = fadeLeft ? f : 1 - f;
            g.fill(x + i, y, x + i + 1, y + 1, alpha(color, base * k * k));
        }
    }

    private float pressFlash(String key) {
        if (!key.equals(pressed)) return 0;
        return 1 - ease((System.nanoTime() - pressedAt) / 1e9 / .25);
    }

    private static boolean over(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
    }

    private boolean focused(String key) {
        return keyFocus >= 0 && keyFocus < focusKeys().size() && focusKeys().get(keyFocus).equals(key);
    }

    private static List<String> focusKeys() { return List.of("multiplayer", "singleplayer"); }

    private void primary(DrawContext g, String key, String label, int x, int y, int w, int h, int mx, int my, float opacity, Runnable action, int dx, int dy) {
        var paint = paint();
        int accent = accent();
        boolean hovered = !modal() && over(mx, my, x, y, w, h);
        float hv = hover(key, hovered || focused(key));
        int op = Math.round(255 * opacity);
        push(g, 0, -1.5f * hv);
        if (hv > .01f) paint.fadingPanel(g, x - 4, y - 2, w + 8, h + 8, 10, alpha(accent, .18f), 0, Math.round(op * hv));
        paint.fadingPanel(g, x, y, w, h, 7, mix(accent, 0xFF000000, .04f), 0x40FFFFFF, op);
        if (hv > .01f) paint.fadingPanel(g, x, y, w, h, 7, mix(accent, 0xFFFFFFFF, .16f), 0x66FFFFFF, Math.round(op * hv));
        sheen(g, key, x, y, w, h, hovered);
        float flash = pressFlash(key);
        if (flash > 0) paint.fadingPanel(g, x, y, w, h, 7, 0x55FFFFFF, 0, Math.round(op * flash));
        int tw = type().width(label, 11, true);
        type().draw(g, label, x + (w - tw) / 2, y + (h - 11) / 2 - 1, 11, alpha(0xFFFFFFFF, opacity), true);
        pop(g);
        hits.add(new Hit(key, x + dx, y + dy, w, h, action));
    }

    private void secondary(DrawContext g, String key, String label, int x, int y, int w, int h, int mx, int my, float opacity, Runnable action, int dx, int dy) {
        boolean hovered = !modal() && over(mx, my, x, y, w, h);
        float hv = hover(key + ".lift", hovered || focused(key));
        push(g, 0, -1.5f * hv);
        button(g, key, x, y, w, h, hovered, focused(key), true, opacity);
        sheen(g, key, x, y, w, h, hovered);
        float flash = pressFlash(key);
        if (flash > 0) paint().fadingPanel(g, x, y, w, h, 6, 0x40FFFFFF, 0, Math.round(255 * opacity * flash));
        int tw = type().width(label, 11, true);
        type().draw(g, label, x + (w - tw) / 2, y + (h - 11) / 2 - 1, 11, alpha(mix(0xFFD9D5E2, 0xFFFFFFFF, hv), opacity), true);
        pop(g);
        hits.add(new Hit(key, x + dx, y + dy, w, h, action));
    }

    /** A soft light sweep across a button, once each time the cursor arrives (420 ms). Scissor follows the matrix. */
    private void sheen(DrawContext g, String key, int x, int y, int w, int h, boolean hovered) {
        if (!hovered) { sheenStart.remove(key); return; }
        long start = sheenStart.computeIfAbsent(key, ignored -> System.nanoTime());
        double t = (System.nanoTime() - start) / 1e9 / .42;
        if (t >= 1) return;
        int band = Math.max(14, h);
        float bx = x - band + ease(t) * (w + band);
        g.enableScissor(x + 2, y + 1, x + w - 2, y + h - 1);
        push(g, bx - (int)bx, 0);
        for (int i = 0; i < band; i++) {
            float f = 1 - Math.abs(i - band / 2f) / (band / 2f);
            int px = (int)bx + i;
            g.fill(px, y, px + 1, y + h, alpha(0xFFFFFFFF, .14f * f * f * (1 - (float)t * .5f)));
        }
        pop(g);
        g.disableScissor();
    }

    private void quickJoin(DrawContext g, int x, int y, int w, int mx, int my, float opacity, int dx, int dy, double now) {
        var type = type();
        var paint = paint();
        int accent = accent();
        int row = 24;
        int h = servers.isEmpty() ? 34 : 18 + servers.size() * row + 4;
        int op = Math.round(255 * opacity);
        push(g, 0, 10 * (1 - opacity));
        paint.fadingPanel(g, x, y, w, h, 7, 0xB00E0A16, 0x1FFFFFFF, op);
        if (servers.isEmpty()) {
            boolean hovered = !modal() && over(mx, my, x, y, w, h);
            float hv = hover("quick.empty", hovered);
            if (hv > .01f) paint.fadingPanel(g, x, y, w, h, 7, 0, alpha(accent, .7f), Math.round(op * hv));
            paint.fadingPanel(g, x + 7, y + 7, 20, 20, 5, mix(accent, 0xFF140E1E, .7f), 0x30FFFFFF, op);
            type.draw(g, "+", x + 14, y + 10, 11, alpha(INK, opacity), true);
            type.draw(g, "No servers yet", x + 34, y + 8, 10, alpha(INK, opacity), true);
            italic(g, "Add one in Multiplayer", x + 34, y + 20, 8, alpha(MUTED, opacity), false);
            hits.add(new Hit("quick.empty", x + dx, y + dy, w, h, this::multiplayer));
            pop(g);
            return;
        }
        type.draw(g, "QUICK JOIN", x + 9, y + 6, 7, alpha(MUTED, opacity), true);
        if (!modal() && over(mx, my, x, y, w, h)) {
            String hint = "right-click to pin";
            type.draw(g, hint, x + w - 9 - type.width(hint, 7, false), y + 6, 7, alpha(MUTED, opacity * .8f), false);
        }
        var pinned = pinnedServers();
        for (int i = 0; i < servers.size(); i++) {
            ServerInfo info = servers.get(i);
            Identifier icon = i < serverIcons.size() ? serverIcons.get(i) : null;
            float rowIn = intro(9 + i);
            float rowOpacity = opacity * rowIn;
            int ry = y + 16 + i * row;
            String key = "quick." + i;
            boolean hovered = !modal() && over(mx, my, x + 3, ry, w - 6, row - 2);
            float hv = hover(key, hovered);
            int rop = Math.round(255 * rowOpacity);
            if (hv > .01f) paint.fadingPanel(g, x + 3, ry, w - 6, row - 2, 5, alpha(mix(accent, 0xFF140E1E, .6f), .9f), 0, Math.round(rop * hv));
            float flash = pressFlash(key);
            if (flash > 0) paint.fadingPanel(g, x + 3, ry, w - 6, row - 2, 5, 0x40FFFFFF, 0, Math.round(rop * flash));
            push(g, 12 * (1 - rowIn), 0);
            int ix = x + 7;
            if (icon != null) {
                paint.fadingPanel(g, ix - 1, ry + 1, 20, 20, 5, 0xFF0E0A16, 0x30FFFFFF, rop);
                if (hv > .01f) paint.fadingPanel(g, ix - 1, ry + 1, 20, 20, 5, 0, alpha(accent, .85f), Math.round(rop * hv));
                g.drawTexture(RenderPipelines.GUI_TEXTURED, icon, ix, ry + 2, 0, 0, 18, 18, 64, 64, 64, 64, alpha(0xFFFFFFFF, rowOpacity));
            } else {
                String letter = info.name == null || info.name.isBlank() ? "?" : info.name.substring(0, 1).toUpperCase(Locale.ROOT);
                paint.fadingPanel(g, ix, ry + 2, 18, 18, 5, mix(accent, 0xFF140E1E, .55f), 0x30FFFFFF, rop);
                type.draw(g, letter, ix + 9 - type.width(letter, 10, true) / 2, ry + 5, 10, alpha(INK, rowOpacity), true);
            }
            if (pinned.contains(info.address)) paint.fadingPanel(g, ix + 14, ry + 1, 6, 6, 3, accent, 0x60FFFFFF, rop);
            int textW = w - 130;
            push(g, 2.5f * hv, 0);
            type.draw(g, type.fit(info.name, textW, 10, true), ix + 24, ry + 1, 10, alpha(INK, rowOpacity), true);
            type.draw(g, type.fit(dev.koth.module.KothStreamer.address(info.address), textW, 8, false), ix + 24, ry + 12, 8, alpha(mix(MUTED, accent, .4f * hv), rowOpacity), false);
            pop(g);
            pop(g);
            // Live status on the right; "Join" slides over it on hover.
            pingStatus(g, info, x + w - 10, ry, rowOpacity * (1 - hv), now);
            String join = "Join →";
            int jw = type.width(join, 9, true);
            push(g, 6 * (1 - hv), 0);
            type.draw(g, join, x + w - 12 - jw, ry + 6, 9, alpha(mix(accent, 0xFFFFFFFF, .2f), rowOpacity * hv), true);
            pop(g);
            hits.add(new Hit(key, x + 3 + dx, ry + dy, w - 6, row - 2, () -> join(info)));
        }
        pop(g);
    }

    private void pingStatus(DrawContext g, ServerInfo info, int right, int ry, float opacity, double now) {
        if (opacity < .02f) return;
        var type = type();
        var status = info.getStatus();
        String top, bottom;
        int dot;
        if (status == ServerInfo.Status.SUCCESSFUL) {
            long ms = info.ping;
            dot = ms < 0 ? MUTED : ms < 80 ? 0xFF5FD38D : ms < 160 ? 0xFFE8C55A : 0xFFE0566B;
            top = ms < 0 ? "?" : ms + " ms";
            bottom = info.players == null ? "" : String.format(Locale.ROOT, "%,d online", info.players.online());
        } else if (status == ServerInfo.Status.UNREACHABLE) {
            dot = 0xFFE0566B; top = "offline"; bottom = "";
        } else if (status == ServerInfo.Status.INCOMPATIBLE) {
            dot = 0xFFE8C55A; top = "outdated"; bottom = "";
        } else {
            int dots = (int)(now * 3) % 4;
            dot = MUTED; top = "pinging" + ".".repeat(dots); bottom = "";
        }
        int tw = type.width(top, 8, true);
        float pulse = status == ServerInfo.Status.SUCCESSFUL ? .75f + .25f * (float)Math.sin(now * 3) : .6f;
        KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, right - tw - 5, ry + 6, 7, alpha(dot, opacity * pulse * .45f));
        KothMenuSprites.draw(g, KothMenuSprites.Sprite.DOT, right - tw - 5, ry + 6, 4, alpha(dot, opacity * pulse));
        type.draw(g, top, right - tw, ry + 2, 8, alpha(INK, opacity * .9f), true);
        if (!bottom.isEmpty()) type.draw(g, bottom, right - type.width(bottom, 7, false), ry + 12, 7, alpha(MUTED, opacity), false);
    }

    private void profile(DrawContext g, int x, int y, float opacity, int mx, int my) {
        var type = type();
        var settings = KothClient.settings();
        String override = settings == null ? "" : settings.preferences.minecraftName;
        String name = KothMinecraftProfile.name(override);
        int hour = LocalTime.now().getHour();
        String greeting = hour < 5 ? "Good night" : hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        int caught = settings == null ? 0 : settings.preferences.starsCaught;
        String stars = String.valueOf(caught);
        int starW = caught > 0 ? type.width(stars, 9, true) + 22 : 0;
        int w = Math.max(type.width(name, 10, true), italicWidth(greeting, 8, false)) + 40 + starW;
        paint().fadingPanel(g, x, y, w, 28, 7, 0xB00E0A16, 0x1FFFFFFF, Math.round(255 * opacity));
        // With In-Game Account Switcher installed, your name card opens the account list.
        if (KothAccounts.available()) {
            float hv = hover("profile", !modal() && over(mx, my, x, y, w, 28));
            if (hv > .01f) {
                paint().fadingPanel(g, x, y, w, 28, 7, alpha(mix(accent(), 0xFF140E1E, .7f), .9f), alpha(accent(), .6f), Math.round(255 * opacity * hv));
                italic(g, "Switch account", x + 4, y + 33, 8, alpha(mix(MUTED, accent(), .4f), opacity * hv), false);
            }
            hits.add(new Hit("profile", x, y, w, 28, () -> { if (!KothAccounts.open(this)) toast("Account switcher unavailable"); }));
        }
        try {
            PlayerSkinDrawer.draw(g, KothMinecraftProfile.skin(override), x + 6, y + 6, 16);
        } catch (RuntimeException ignored) {}
        italic(g, greeting, x + 28, y + 4, 8, alpha(mix(MUTED, accent(), .35f), opacity), false);
        type.draw(g, name, x + 28, y + 14, 10, alpha(INK, opacity), true);
        if (caught > 0) {
            int sx = x + w - starW + 4;
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.SPARKLE, sx + 6.5f, y + 14.5f, 12, alpha(accent(), opacity));
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, sx + 6.5f, y + 14.5f, 4, alpha(0xFFFFFFFF, opacity));
            type.draw(g, stars, sx + 15, y + 9, 9, alpha(INK, opacity), true);
            // Your star count opens the monthly leaderboard.
            float sh = hover("stars", !modal() && over(mx, my, sx, y, starW - 4, 28));
            if (sh > .01f) italic(g, "Monthly leaderboard", sx - 10, y + 33, 8, alpha(mix(MUTED, accent(), .4f), opacity * sh), false);
            hits.add(new Hit("stars", sx, y, starW - 4, 28, () -> client.setScreen(new KothStarBoard.BoardScreen(this))));
        }
    }

    private void stats(DrawContext g, float opacity) {
        var type = type();
        String fps = client.getCurrentFps() + "";
        int x = width - 10;
        type.draw(g, fps, x - type.width(fps, 9, true), 12, 9, alpha(INK, opacity), true);
        x -= type.width(fps, 9, true) + 4;
        type.draw(g, "FPS", x - type.width("FPS", 9, false), 12, 9, alpha(MUTED, opacity), false);
        x -= type.width("FPS", 9, false) + 12;
        String version = client.getGameVersion();
        type.draw(g, version, x - type.width(version, 9, false), 12, 9, alpha(MUTED, opacity * .8f), false);
    }

    private void combo(DrawContext g, long nowNs) {
        int combo = SKY.combo();
        float fade = 1 - ease((nowNs - lastCatchAt) / 1e9 / 2.2);
        if (combo < 2 || fade <= 0) return;
        String text = "COMBO ×" + combo;
        var type = type();
        int tw = type.width(text, 9, true);
        float pop = 1 - ease((nowNs - lastCatchAt) / 1e9 / .25);
        push(g, width / 2f, 14);
        g.getMatrices().scale(1 + .25f * pop, 1 + .25f * pop);
        type.draw(g, text, -tw / 2, -5, 9, alpha(mix(accent(), 0xFFFFFFFF, .3f), fade), true);
        pop(g);
    }

    private void popups(DrawContext g) {
        for (Iterator<Popup> it = popups.iterator(); it.hasNext(); ) {
            Popup p = it.next();
            p.age += dt;
            if (p.age > .9f) { it.remove(); continue; }
            float a = 1 - ease(p.age / .9f);
            push(g, p.x, p.y - 18 * ease(p.age / .9f));
            type().draw(g, p.text, -type().width(p.text, 10, true) / 2, -6, 10, alpha(mix(accent(), 0xFFFFFFFF, .4f), a), true);
            pop(g);
        }
    }

    private void toastLayer(DrawContext g, long nowNs) {
        if (toast == null) return;
        double age = (nowNs - toastAt) / 1e9;
        if (age > 2.4) { toast = null; return; }
        float a = (float)Math.min(ease(age / .25), 1 - ease((age - 1.9) / .5));
        var type = type();
        int tw = italicWidth(toast, 10, true);
        int w = tw + 24, h = 22, x = width / 2 - w / 2, y = height - 76;
        push(g, 0, 8 * (1 - ease(age / .3)));
        paint().fadingPanel(g, x, y, w, h, 8, 0xE00E0A16, alpha(accent(), .7f), Math.round(255 * a));
        italic(g, toast, x + 12, y + 6, 10, alpha(INK, a), true);
        pop(g);
    }

    /** Your skin beside the menu: looks at the cursor, waves on hover, jumps and spins when clicked. */
    private void avatar(DrawContext g, int mouseX, int mouseY, float opacity, double now) {
        avatarShown = width >= 560 && height >= 300 && opacity > .05f;
        if (!avatarShown) return;
        float size = Math.min(height * .2f, Math.min(width * .09f, 86));
        float cx = width * .17f, feet = height * .78f;
        float jumpT = avatarJumpAt == 0 ? 1 : (float)((System.nanoTime() - avatarJumpAt) / 1e9 / .7);
        float lift = jumpT < 1 ? 4 * jumpT * (1 - jumpT) * size * .5f : 0;
        float spin = jumpT < 1 ? 360 * (float)(.5 - .5 * Math.cos(Math.PI * jumpT)) : 0;
        float centre = feet - size * .9625f - lift;
        avatarX = cx - size * .6f;
        avatarY = feet - size * 2f - lift;
        avatarW = size * 1.2f;
        avatarH = size * 2f;
        boolean hovered = !modal() && mouseX >= avatarX && mouseX < avatarX + avatarW && mouseY >= avatarY && mouseY < avatarY + avatarH;
        float hv = hover("avatar", hovered);

        // Pedestal: a low glass disc in the accent colour the model stands on.
        int accent = accent();
        int pedestalW = Math.round(size * 1.5f), pedestalH = Math.max(8, Math.round(size * .13f));
        int pedestalX = Math.round(cx - pedestalW / 2f), pedestalY = Math.round(feet - pedestalH / 2f);
        int pedestalOpacity = Math.round(255 * opacity);
        paint().fadingPanel(g, pedestalX, pedestalY, pedestalW, pedestalH, pedestalH / 2,
            alpha(mix(0xFF140E1E, accent, .22f + .12f * hv), .88f), alpha(accent, .45f + .3f * hv), pedestalOpacity);
        paint().fadingPanel(g, pedestalX + pedestalW / 6, pedestalY + pedestalH, pedestalW * 2 / 3, 3, 1,
            alpha(accent, .18f), 0, pedestalOpacity);

        // Soft ground shadow, lighter while airborne.
        float air = lift / (size * .5f);
        paint().fadingPanel(g, Math.round(cx - size * .45f), Math.round(feet - 2), Math.round(size * .9f), 5, 2, 0x70000000, 0,
            Math.round(255 * opacity * (1 - .6f * air)));

        var settings = KothClient.settings();
        String override = settings == null ? "" : settings.preferences.minecraftName;
        var state = PreviewAvatar.state(PreviewAvatar.STEVE, false);
        try {
            state.skinTextures = KothMinecraftProfile.skin(override);
        } catch (RuntimeException ignored) {}
        // Wave while hovered; swing again during the jump.
        state.handSwingProgress = hv > .5f || jumpT < 1 ? (float)((now * 1.7) % 1) : 0;
        state.limbSwingAnimationProgress = (float)(now * 2.2);
        state.limbSwingAmplitude = jumpT < 1 ? .6f : .05f + .1f * hv;
        if (KothRuntimeModules.nativeEnabled(KothWings.NAME)) KothWings.tagPreview(state, KothWings.NAME, true);
        else if (KothRuntimeModules.nativeEnabled(KothHalo.NAME)) KothWings.tagPreview(state, KothHalo.NAME, true);
        float headYaw = (float)Math.clamp(Math.atan((cx - mouseX) / 40.0) * 22, -45, 45);
        float headPitch = (float)Math.clamp(-Math.atan(((feet - size * 1.6f) - mouseY) / 40.0) * 20, -30, 30);
        float idle = (float)Math.sin(now * .6) * 8;
        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.identity();
            // The entity preview is drawn in GUI units (it ignores the pose), so menu units are converted back.
            int halfW = Math.round(size * 1.7f * k), halfH = Math.round(size * 1.45f * k);
            int px = Math.round(cx * k), py = Math.round(centre * k);
            PreviewAvatar.draw(g, state, px - halfW, py - halfH, px + halfW, py + halfH, size * k, -18 + idle + spin + avatarYaw, headYaw, headPitch, 6);
        } catch (RuntimeException ignored) {
            avatarShown = false;
        } finally {
            pose.popMatrix();
        }
        // Hint under the feet the first few seconds of hover.
        if (hv > .01f) {
            String hint = "click or drag to turn";
            italic(g, hint, cx - italicWidth(hint, 8, false) / 2f, feet + pedestalH / 2f + 7, 8, alpha(MUTED, hv * opacity * .9f), false);
        }
    }

    private void whatsNew(DrawContext g, int mx, int my, float opacity, long nowNs) {
        if (changelog.isEmpty() || width < 560) return;
        float out = changelogClosedAt == 0 ? 0 : ease((nowNs - changelogClosedAt) / 1e9 / .35);
        if (out >= 1) { changelog = List.of(); return; }
        var type = type();
        var paint = paint();
        int accent = accent();
        int w = 168, lineH = 13;
        int h = 34 + changelog.size() * lineH + 30;
        int x = width - w - 12, y = Math.max(34, height / 2 - h / 2 - 10);
        float a = opacity * (1 - out);
        push(g, 20 * (1 - opacity) + 30 * out, 0);
        paint.fadingPanel(g, x, y, w, h, 9, 0xD80E0A16, alpha(accent, .35f), Math.round(255 * a));
        paint.fadingPanel(g, x + 10, y + 10, 4, 4, 2, accent, 0, Math.round(255 * a * (.6f + .4f * (float)Math.sin(nowNs / 1e9 * 3))));
        type.draw(g, changelogTitle, x + 20, y + 7, 10, alpha(INK, a), true);
        italic(g, dev.koth.KothEdition.versionName(), x + 20, y + 19, 7, alpha(mix(accent, INK, .3f), a), false);
        for (int i = 0; i < changelog.size(); i++) {
            float li = intro(13 + i) * (1 - out);
            int ly = y + 34 + i * lineH;
            push(g, 8 * (1 - li), 0);
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.DOT, x + 13, ly + 5, 3, alpha(accent, li * a));
            type.draw(g, type.fit(changelog.get(i), w - 30, 8, false), x + 19, ly, 8, alpha(mix(MUTED, INK, .5f), li * a), false);
            pop(g);
        }
        int bx = x + w - 62, byy = y + h - 24, bw = 52, bh = 16;
        boolean hovered = !modal() && over(mx, my, bx, byy, bw, bh);
        float hv = hover("whatsnew.ok", hovered);
        paint.fadingPanel(g, bx, byy, bw, bh, 5, mix(accent, 0xFF140E1E, .35f), 0x30FFFFFF, Math.round(255 * a));
        if (hv > .01f) paint.fadingPanel(g, bx, byy, bw, bh, 5, accent, 0x60FFFFFF, Math.round(255 * a * hv));
        String ok = "Got it";
        type.draw(g, ok, bx + bw / 2 - type.width(ok, 8, true) / 2, byy + 4, 8, alpha(0xFFFFFFFF, a), true);
        pop(g);
        if (changelogClosedAt == 0) {
            hits.add(new Hit("whatsnew.ok", bx, byy, bw, bh, this::closeChangelog));
            hits.add(new Hit("whatsnew.open", x, y, w, h, () -> client.setScreen(new KothChangelogScreen(this))));
            float card = hover("whatsnew.card", !modal() && over(mx, my, x, y, w, h) && !hovered);
            if (card > .01f) {
                String more = "See everything \u2192";
                type.draw(g, more, x + 12, byy + 4, 8, alpha(mix(accent, INK, .3f), a * card), true);
            }
        }
    }

    private void openPicker() {
        picker = true;
        pickerAt = System.nanoTime();
        KothUiSounds.panelOpen();
    }

    private void closePicker() {
        picker = false;
        KothUiSounds.panelClose();
    }

    /** Wallpaper picker: a painted preview of every wallpaper; the chosen one gets an accent ring. */
    private void picker(DrawContext g, int mx, int my) {
        pickerHits.clear();
        var type = type();
        var paint = paint();
        int accent = accent();
        float in = ease((System.nanoTime() - pickerAt) / 1e9 / .3);
        g.fill(0, 0, width, height, alpha(0xFF05030A, .6f * in));
        var all = KothWallpapers.Wallpaper.values();
        int tileW = 96, tileH = 54, gap = 12;
        int cols = Math.clamp((width - 80) / (tileW + gap), 2, all.length);
        int rows = (all.length + cols - 1) / cols;
        int pw = cols * tileW + (cols - 1) * gap + 40, ph = 52 + rows * (tileH + 34) + 40;
        int px = width / 2 - pw / 2, py = Math.max(10, height / 2 - ph / 2);
        push(g, 0, 14 * (1 - in));
        paint.fadingPanel(g, px, py, pw, ph, 12, 0xEE0E0A16, alpha(accent, .4f), Math.round(255 * in));
        type.draw(g, "Wallpaper", px + 20, py + 16, 14, alpha(INK, in), true);
        italic(g, "Pick the sky behind your menus", px + 20, py + 33, 8, alpha(mix(MUTED, accent, .3f), in), false);
        var current = KothWallpapers.current();
        long now = System.nanoTime();
        for (int i = 0; i < all.length; i++) {
            var wallpaper = all[i];
            int col = i % cols, row = i / cols;
            int tx = px + 20 + col * (tileW + gap), ty = py + 52 + row * (tileH + 34);
            float ti = ease(((now - pickerAt) / 1e9 - .05 - i * .05) / .35) * in;
            boolean hovered = over(mx, my, tx, ty, tileW, tileH + 26);
            float hv = hover("wallpaper." + i, hovered);
            boolean chosen = wallpaper == current;
            push(g, 0, 8 * (1 - ti) - 2 * hv);
            if (chosen) paint.fadingPanel(g, tx - 3, ty - 3, tileW + 6, tileH + 6, 9, 0, alpha(accent, .95f), Math.round(255 * ti));
            else if (hv > .01f) paint.fadingPanel(g, tx - 3, ty - 3, tileW + 6, tileH + 6, 9, 0, alpha(0xFFFFFFFF, .35f), Math.round(255 * ti * hv));
            Identifier preview = KothWallpapers.preview(wallpaper);
            int pW = KothWallpapers.previewWidth(), pH = KothWallpapers.previewHeight();
            if (preview != null) {
                g.getMatrices().pushMatrix();
                g.getMatrices().translate(tx, ty);
                g.getMatrices().scale(tileW / (float)pW, tileH / (float)pH);
                g.drawTexture(RenderPipelines.GUI_TEXTURED, preview, 0, 0, 0, 0, pW, pH, pW, pH, pW, pH, alpha(0xFFFFFFFF, ti));
                g.getMatrices().popMatrix();
                // A few stars so the tile reads as a night sky.
                for (int k = 0; k < 9; k++) {
                    float sx = tx + 6 + ((k * 37 + i * 13) % (tileW - 12)), sy = ty + 5 + ((k * 23 + i * 7) % (tileH - 10));
                    KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, sx, sy, k % 3 == 0 ? 3 : 2, alpha(0xFFFFFFFF, ti * .8f));
                }
            } else {
                paint.fadingPanel(g, tx, ty, tileW, tileH, 6, 0xFF0B0912, 0x22FFFFFF, Math.round(255 * ti));
                float pulse = .5f + .5f * (float)Math.sin(now / 1e9 * 5);
                KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, tx + tileW / 2f, ty + tileH / 2f, 6, alpha(accent, ti * pulse));
            }
            type.draw(g, wallpaper.label, tx, ty + tileH + 6, 9, alpha(chosen ? mix(accent, INK, .2f) : INK, ti), true);
            if (chosen) KothMenuSprites.draw(g, KothMenuSprites.Sprite.DOT, tx + tileW - 4, ty + tileH + 10, 4, alpha(accent, ti));
            type.draw(g, type.fit(wallpaper.description, tileW, 7, false), tx, ty + tileH + 18, 7, alpha(MUTED, ti), false);
            pop(g);
            final int cx = tx, cy = ty;
            pickerHits.add(new Hit("wallpaper." + i, tx, ty, tileW, tileH + 26, () -> {
                if (KothWallpapers.current() != wallpaper) {
                    KothWallpapers.select(wallpaper);
                    KothUiSounds.pop(1.05f + .05f * wallpaper.ordinal());
                    SKY.burst(cx + tileW / 2f, cy + tileH / 2f, 14, accent(), .7f);
                }
            }));
        }
        int bw = 90, bh = 22, bx = px + pw / 2 - bw / 2, by = py + ph - 32;
        boolean hovered = over(mx, my, bx, by, bw, bh);
        float hv = hover("wallpaper.done", hovered);
        paint.fadingPanel(g, bx, by, bw, bh, 7, accent, 0x40FFFFFF, Math.round(255 * in));
        if (hv > .01f) paint.fadingPanel(g, bx, by, bw, bh, 7, mix(accent, 0xFFFFFFFF, .16f), 0x66FFFFFF, Math.round(255 * in * hv));
        type.draw(g, "Done", bx + bw / 2 - type.width("Done", 10, true) / 2, by + 6, 10, alpha(0xFFFFFFFF, in), true);
        pop(g);
        pickerHits.add(new Hit("wallpaper.done", bx, by, bw, bh, this::closePicker));
        pickerHits.add(new Hit("wallpaper.panel", px, py, pw, ph, () -> {}));
    }

    private void closeChangelog() {
        changelogClosedAt = System.nanoTime();
        var settings = KothClient.settings();
        if (settings != null) {
            settings.preferences.seenChangelog = changelogVersion;
            settings.save();
        }
    }

    /** The track playing in Spotify (only while the Spotify HUD module is on); click to play / pause. */
    private void spotify(DrawContext g, int mx, int my, float opacity) {
        if (!KothRuntimeModules.mediaServiceEnabled() || width < 480) return;
        KothSpotifyBridge.request(true);
        KothSpotifyBridge.tick();
        var song = KothSpotifyBridge.snapshot();
        if (song == null || "No active session".equals(song.artist()) || song.title() == null || song.title().isBlank()) return;
        var type = type();
        var paint = paint();
        int accent = accent();
        int w = 156, h = 34, x = width - w - 12, y = height - h - 26;
        // Hovering the card shows Spotify's own volume above it (Windows mixer); drag it or use the mouse wheel.
        int vy = y - 20, vh = 16;
        boolean hovered = !modal() && (over(mx, my, x, y, w, h) || volumeDrag || spotifyHover > .3f && over(mx, my, x, vy, w, vh + 4));
        float hv = hover("spotify", hovered);
        spotifyHover = hv;
        spotifyArea = hovered ? new int[]{x, vy, w, y + h - vy} : null;
        if (hovered) dev.koth.module.KothSpotifyVolume.refresh();
        float vv = hv;
        if (vv > .01f) volumeStrip(g, x, vy, w, vh, Math.round(255 * opacity * vv), accent);
        int op = Math.round(255 * opacity);
        push(g, 0, 10 * (1 - opacity));
        paint.fadingPanel(g, x, y, w, h, 8, 0xC80E0A16, 0x22FFFFFF, op);
        if (hv > .01f) paint.fadingPanel(g, x, y, w, h, 8, 0, alpha(accent, .7f), Math.round(op * hv));
        if (song.cover() != null) KothLiquidGlass.artwork(g, song.cover(), x + 5, y + 5, 24, 24, 4);
        else paint.fadingPanel(g, x + 5, y + 5, 24, 24, 4, mix(accent, 0xFF140E1E, .6f), 0, op);
        boolean playing = KothSpotifyBridge.playing(song.playing());
        type.draw(g, type.fit(song.title(), w - 58, 9, true), x + 35, y + 6, 9, alpha(INK, opacity), true);
        type.draw(g, type.fit(song.artist(), w - 58, 8, false), x + 35, y + 17, 8, alpha(MUTED, opacity), false);
        // Play / pause glyph: antialiased sprite.
        int gc = alpha(mix(accent, 0xFFFFFFFF, .3f + .5f * hv), opacity);
        KothMenuSprites.draw(g, playing ? KothMenuSprites.Sprite.PAUSE : KothMenuSprites.Sprite.PLAY, x + w - 13, y + h / 2f, 11, gc);
        int track = w - 40;
        g.fill(x + 35, y + h - 5, x + 35 + track, y + h - 4, alpha(0xFFFFFFFF, .1f * opacity));
        g.fill(x + 35, y + h - 5, x + 35 + Math.round(track * song.progress()), y + h - 4, alpha(accent, opacity));
        pop(g);
        hits.add(new Hit("spotify", x, y, w, h, () -> KothSpotifyBridge.control(KothSpotifyBridge.Control.TOGGLE)));
        if (vv > .3f) hits.add(new Hit("spotify.volume", x, vy, w, vh, () -> {
            volumeDrag = true;
            setVolumeAt(lastClickX);
        }));
    }

    private boolean volumeDrag;
    private float spotifyHover;
    private int[] spotifyArea;
    private int volumeTrackX, volumeTrackW;

    /** Spotify's volume above the Spotify card: speaker, track with knob, percentage. */
    private void volumeStrip(DrawContext g, int x, int y, int w, int h, int op, int accent) {
        var type = type();
        var paint = paint();
        float volume = dev.koth.module.KothSpotifyVolume.volume();
        paint.fadingPanel(g, x, y, w, h, 6, 0xC80E0A16, 0x22FFFFFF, op);
        float o = op / 255f;
        type.draw(g, "VOL", x + 7, y + 4, 7, alpha(MUTED, o), true);
        String label = volume < 0 ? "—" : Math.round(volume * 100) + "%";
        int labelW = type.width("100%", 7, true);
        type.draw(g, label, x + w - 7 - type.width(label, 7, true), y + 4, 7, alpha(INK, o), true);
        volumeTrackX = x + 30;
        volumeTrackW = w - 30 - labelW - 14;
        int ty = y + h / 2;
        g.fill(volumeTrackX, ty - 1, volumeTrackX + volumeTrackW, ty + 1, alpha(0xFFFFFFFF, .14f * o));
        if (volume >= 0) {
            int filled = Math.round(volumeTrackW * volume);
            g.fill(volumeTrackX, ty - 1, volumeTrackX + filled, ty + 1, alpha(accent, o));
            paint.fadingPanel(g, volumeTrackX + filled - 4, ty - 4, 8, 8, 4, alpha(mix(accent, 0xFFFFFFFF, .55f), 1f), 0, op);
        }
    }

    private void setVolumeAt(float mouseX) {
        if (volumeTrackW <= 0) return;
        dev.koth.module.KothSpotifyVolume.set((mouseX - volumeTrackX) / (float) volumeTrackW);
    }

    @Override
    public boolean mouseScrolled(double guiX, double guiY, double horizontal, double vertical) {
        int[] area = spotifyArea;
        double mouseX = vx(guiX), mouseY = vx(guiY);
        if (area != null && vertical != 0 && mouseX >= area[0] && mouseX < area[0] + area[2] && mouseY >= area[1] && mouseY < area[1] + area[3]) {
            dev.koth.module.KothSpotifyVolume.adjust(vertical > 0 ? .05f : -.05f);
            return true;
        }
        return super.mouseScrolled(guiX, guiY, horizontal, vertical);
    }

    private void dock(DrawContext g, int mx, int my, float opacity) {
        var type = type();
        var paint = paint();
        record Entry(String key, String label, Runnable action) {}
        List<Entry> entries = new ArrayList<>();
        entries.add(new Entry("options", "⚙  Options", () -> client.setScreen(new OptionsScreen(this, client.options))));
        if (FabricLoader.getInstance().isModLoaded("modmenu")) entries.add(new Entry("mods", "▦  Mods", this::mods));
        entries.add(new Entry("realms", "◇  Realms", () -> client.setScreen(new RealmsMainScreen(this))));
        if (KothAccounts.available())
            entries.add(new Entry("accounts", "◎  Accounts", () -> { if (!KothAccounts.open(this)) toast("Account switcher unavailable"); }));
        entries.add(new Entry("wallpaper", "▣  Wallpaper", this::openPicker));
        entries.add(new Entry("news", "◉  News", () -> client.setScreen(new KothChangelogScreen(this))));
        entries.add(new Entry("discord", "★  Discord", dev.koth.ui.KothDiscordProfile::openDiscordInvite));
        entries.add(new Entry("koth", "◈  KOTH", () -> KothClient.openDashboard(this)));
        entries.add(new Entry("quit", "✕  Quit", client::scheduleStop));
        int pad = 14, h = 24, divider = 11;
        int total = 6 + divider;
        for (Entry e : entries) total += type.width(e.label, 9, true) + pad * 2;
        int x = width / 2 - total / 2, y = height - h - 12;
        int op = Math.round(255 * opacity);
        paint.fadingPanel(g, x, y, total, h, 8, 0xC00C0913, 0x22FFFFFF, op);
        int accent = accent();
        int cursor = x + 3;
        for (Entry e : entries) {
            if (e.key.equals("quit")) {
                // Quit sits apart from the rest behind a thin divider.
                g.fill(cursor + divider / 2, y + 6, cursor + divider / 2 + 1, y + h - 6, alpha(0x33FFFFFF, opacity));
                cursor += divider;
            }
            int ew = type.width(e.label, 9, true) + pad * 2;
            boolean hovered = !modal() && over(mx, my, cursor, y + 3, ew, h - 6);
            float hv = hover("dock." + e.key, hovered);
            int tint = e.key.equals("quit") ? 0xFFE0566B : accent;
            if (hv > .01f) paint.fadingPanel(g, cursor, y + 3, ew, h - 6, 5, alpha(mix(tint, 0xFF140E1E, .62f), .95f), alpha(tint, .6f), Math.round(op * hv));
            float flash = pressFlash("dock." + e.key);
            if (flash > 0) paint.fadingPanel(g, cursor, y + 3, ew, h - 6, 5, 0x40FFFFFF, 0, Math.round(op * flash));
            int color = e.key.equals("koth") ? mix(accent, INK, .25f + .5f * hv)
                : e.key.equals("quit") ? mix(0xFFBDB8C8, 0xFFFF9AA8, hv) : mix(0xFFBDB8C8, 0xFFFFFFFF, hv);
            push(g, 0, -1 * hv);
            type.draw(g, e.label, cursor + pad, y + 7, 9, alpha(color, opacity), true);
            pop(g);
            hits.add(new Hit("dock." + e.key, cursor, y + 3, ew, h - 6, e.action));
            cursor += ew;
        }
    }

    // ------------------------------------------------------------------ actions

    private void multiplayer() {
        client.setScreen(client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
    }

    private void join(ServerInfo info) {
        ConnectScreen.connect(new MultiplayerScreen(this), client, ServerAddress.parse(info.address), info, false, null);
    }

    private void mods() {
        try {
            var type = Class.forName("com.terraformersmc.modmenu.gui.ModsScreen");
            client.setScreen((Screen)type.getConstructor(Screen.class).newInstance(this));
        } catch (ReflectiveOperationException | LinkageError error) {
            KothUiSounds.reject();
        }
    }

    private void classicMenu() {
        var settings = KothClient.settings();
        if (settings != null) {
            settings.preferences.customMenu = false;
            settings.save();
        }
        client.setScreen(new TitleScreen());
    }

    /** Star mini-game score. */
    private void caught(int points, int combo, boolean shooting) {
        lastCatchAt = System.nanoTime();
        var p = new Popup();
        p.x = lastClickX;
        p.y = lastClickY;
        p.text = "+" + points;
        popups.add(p);
        var settings = KothClient.settings();
        if (settings == null) return;
        settings.preferences.starsCaught += points;
        KothStarBoard.add(points);
        boolean record = combo > settings.preferences.starBestCombo;
        if (record) settings.preferences.starBestCombo = combo;
        settings.save();
        if (shooting) toast("Shooting star!  +5");
        else if (record && combo >= 3) toast("New best combo: ×" + combo);
    }

    private float lastClickX, lastClickY;

    private void logoClicked() {
        long now = System.nanoTime();
        logoKick = now;
        logoClicks.removeIf(t -> now - t > 2_500_000_000L);
        logoClicks.add(now);
        int count = logoClicks.size();
        KothUiSounds.pop(.9f + count * .1f);
        SKY.burst(logoX, logoY, 8 + count * 3, accent(), .8f);
        if (count >= 5) {
            logoClicks.clear();
            SKY.shower(14);
            hueShift();
            KothUiSounds.sparkle();
            toast("Star shower!");
        }
    }

    private void avatarClicked() {
        avatarJumpAt = System.nanoTime();
        KothUiSounds.pop(1.15f);
        SKY.burst(avatarX + avatarW / 2, avatarY + avatarH, 10, accent(), .6f);
    }

    private void jumpLetter(int index, float strength) {
        letterVel[index] -= 210 * strength;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && snake == null && !picker) {
            for (Hit hit : List.copyOf(hits)) {
                if (!hit.contains(vx(click.x()), vx(click.y())) || !hit.key().startsWith("quick.") || hit.key().equals("quick.empty")) continue;
                togglePin(Integer.parseInt(hit.key().substring(6)));
                return true;
            }
        }
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(click, doubled);
        float x = vx(click.x()), y = vx(click.y());
        lastClickX = x;
        lastClickY = y;
        if (snake != null) {
            snake = null;
            KothUiSounds.panelClose();
            return true;
        }
        if (picker) {
            for (Hit hit : List.copyOf(pickerHits)) {
                if (!hit.contains(x, y)) continue;
                if (!hit.key().equals("wallpaper.panel")) { KothUiSounds.click(); hit.action().run(); }
                return true;
            }
            closePicker();
            return true;
        }
        for (Hit hit : List.copyOf(hits)) {
            if (!hit.contains(x, y)) continue;
            press(hit);
            return true;
        }
        if (Math.hypot(x - logoX, y - logoY) < logoR) { logoClicked(); return true; }
        if (avatarShown && x >= avatarX && x < avatarX + avatarW && y >= avatarY && y < avatarY + avatarH) {
            // Press and drag turns the model; a click without dragging makes it jump.
            avatarDragX = x;
            avatarDragYaw = avatarYaw;
            avatarDragged = false;
            avatarHeld = true;
            return true;
        }
        SKY.click(x, y, this::caught);
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (volumeDrag && click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            setVolumeAt(vx(click.x()));
            return true;
        }
        if (avatarHeld && click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            float moved = vx(click.x()) - avatarDragX;
            if (Math.abs(moved) > 3) avatarDragged = true;
            avatarYaw = avatarDragYaw + moved * 1.6f;
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (volumeDrag && click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            volumeDrag = false;
            return true;
        }
        if (avatarHeld && click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            avatarHeld = false;
            if (!avatarDragged) avatarClicked();
            return true;
        }
        return super.mouseReleased(click);
    }

    private void press(Hit hit) {
        pressed = hit.key;
        pressedAt = System.nanoTime();
        KothUiSounds.click();
        hit.action.run();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (snake != null) {
            if (!snake.key(key)) {
                snake = null;
                KothUiSounds.panelClose();
            }
            return true;
        }
        if (picker) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) closePicker();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && !changelog.isEmpty() && changelogClosedAt == 0) { closeChangelog(); return true; }

        // Konami code: rainbow sky.
        konami = key == KONAMI[konami] ? konami + 1 : key == KONAMI[0] ? 1 : 0;
        if (konami == KONAMI.length) {
            konami = 0;
            rainbow = !rainbow;
            KothUiSounds.sparkle();
            SKY.shower(8);
            toast(rainbow ? "Rainbow sky unlocked" : "Rainbow sky off");
            return true;
        }

        // Typed words: letters of KOTH jump; "koth" makes a wave; "snake" opens Snake.
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) {
            char c = (char)('a' + key - GLFW.GLFW_KEY_A);
            typed.append(c);
            if (typed.length() > 12) typed.delete(0, typed.length() - 12);
            int letter = "koth".indexOf(c);
            if (letter >= 0) {
                jumpLetter(letter, 1);
                KothUiSounds.pop(1 + letter * .12f);
            }
            String text = typed.toString();
            if (text.endsWith("koth")) {
                for (int i = 0; i < 4; i++) jumpLetter(i, 1.3f + i * .1f);
                SKY.burst(width / 2f, height * .38f, 30, accent(), 1.2f);
                KothUiSounds.sparkle();
                typed.setLength(0);
            } else if (text.endsWith("snake")) {
                var settings = KothClient.settings();
                int best = settings == null ? 0 : settings.preferences.snakeBest;
                snake = new KothSnake(best, value -> {
                    if (settings != null) { settings.preferences.snakeBest = value; settings.save(); }
                });
                KothUiSounds.panelOpen();
                typed.setLength(0);
            }
        }

        if (key == GLFW.GLFW_KEY_TAB || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_LEFT) {
            int size = focusKeys().size();
            keyFocus = keyFocus < 0 ? 0 : Math.floorMod(keyFocus + (key == GLFW.GLFW_KEY_LEFT ? -1 : 1), size);
            KothUiSounds.hover();
            return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) && keyFocus >= 0) {
            String wanted = focusKeys().get(keyFocus);
            for (Hit hit : List.copyOf(hits)) if (hit.key.equals(wanted)) { press(hit); return true; }
        }
        return super.keyPressed(input);
    }
}
