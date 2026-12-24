package dev.koth.ui.screen;

import com.google.gson.JsonPrimitive;
import dev.koth.config.KothCatalog;
import dev.koth.config.KothKeyChord;
import dev.koth.config.KothSettings;
import dev.koth.module.KothBlatancy;
import dev.koth.module.KothRuntimeModules;
import dev.koth.ui.KothUiProfiler;
import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.SkinTextures;
import org.lwjgl.glfw.GLFW;

/**
 * KOTH Orbit, the third ClickGUI. The categories ride a tilted ring around the KOTH mark: the mouse wheel (or the
 * arrow keys) turns the ring, and Enter or a click on the front node opens that category as a grid of module cards.
 * Esc steps back one level (settings, page, ring, close); the GUI key goes straight from a page back to the ring.
 *
 * Everything animated is drawn at a fixed size and moved with the pose, and every animated colour goes through flat
 * tinted masks, so turning the ring never rasterises new textures.
 */
public final class KothOrbitGui extends DropdownSettings {
    private static final double OPEN_MS = 300, CLOSE_MS = 170;
    private static final String CONFIGS = "Configs", PROFILE = "Profile", SEARCH = "Search";
    private static final String COLUMN = "orbit";
    /** Diameter of a ring node before its depth scale. */
    private static final int NODE = 100;
    private static final int CARD_H = 100, CARD_GAP = 14, CARD_MIN_W = 300;

    private final List<String> nodes = new ArrayList<>();
    private final Map<String, int[]> counts = new HashMap<>();
    private final Map<String, List<String>> descriptions = new HashMap<>();
    private long countsAt;
    private int activeTotal;
    private String riskiest = "";
    private final List<KothCatalog.Entry> activeList = new ArrayList<>();

    // The ring: a continuous position that eases toward a whole-number target (not wrapped, so it never spins back).
    private double spin;
    private int target;
    private double wheelCarry;
    private long focusChangedAt;
    private String previousFocus = "";
    private long lastFrame;
    /** +1 when the ring last turned forward (nodes moving right), -1 backward: titles enter from the side they come from. */
    private int turnDirection = 1;
    private String pressedNode;
    private long pressedNodeAt;

    // Dragging the ring: a press on the ring screen turns it with the mouse; a press that never moves is a click.
    private boolean ringPressed, ringDragging;
    private double pressX, pressSpin, dragSpeed, lastDragSpin;
    private long lastDragAt;
    private Hit pressedHit;
    private float ringRx = 1;
    private int frontX, frontY;

    // Pages: page is where we are going (null = the ring); shownPage stays while the page fades out.
    private String page;
    private String shownPage;
    private double pageBlend;
    private long pageOpenedAt;
    private int filterMode;
    private String pageSearch = "";
    private int gridScroll;
    private double gridScrollShown;
    private int gridMax;

    // Keyboard on module pages: arrows walk the cards; moving the mouse hands control back to it.
    private int cardFocus = -1;
    private boolean keyboardNav;
    private List<KothCatalog.Entry> gridItems = List.of();
    private int gridCols = 1, gridViewH;
    private String revealModule;
    private int lastMouseX = Integer.MIN_VALUE, lastMouseY;
    private final Map<String, String> monograms = new HashMap<>();

    // Module settings panel beside the grid.
    private KothCatalog.Entry openModule;
    private KothCatalog.Entry shownModule;
    private double panelBlend;
    private int panelScroll;
    private double panelScrollShown;
    private int panelMax;
    /**
     * The settings rows are the Dropdown's compact drawer, sized for narrow columns. In the Orbit panel they are drawn
     * {@link #DRAWER_SCALE} times larger around (drawerOx, drawerOy): the mouse is mapped into the drawer's own units
     * while it draws and while one of its controls is clicked or dragged, and its hit boxes are mapped back to the page.
     */
    private static final float DRAWER_SCALE = 1.2f;
    private int drawerOx, drawerOy;
    private final java.util.Set<Hit> drawerHits = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private Popup drawerPopup;
    private boolean dragInDrawer;
    private String drawerShownFor;
    private String hoveredSettingLabel, hoveredSettingText;

    private String pressedCard;
    private long pressedAt;
    private long closingStarted;
    private String newConfig = "";
    private Supplier<SkinTextures> ownSkin;

    public KothOrbitGui(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
        for (String category : catalog.categories()) {
            if (catalog.modules().stream().anyMatch(item -> item.category().equals(category))) nodes.add(category);
        }
        nodes.add(CONFIGS);
        nodes.add(PROFILE);
        int last = Math.max(0, nodes.indexOf(settings.preferences.orbitFocus));
        target = last;
        spin = last;
        previousFocus = nodes.get(last);
        KothUiSounds.whoosh();
    }

    /** Opens the category of a module with its settings beside the grid (runtime hooks open modules this way). */
    public void focusModule(String name) {
        if (name == null || name.isBlank()) return;
        catalog.modules().stream().filter(entry -> entry.name().equals(name)).findFirst().ifPresent(item -> {
            int index = nodes.indexOf(item.category());
            if (index >= 0) { target = index; spin = index; previousFocus = item.category(); }
            if (!item.category().equals(page)) { gridScroll = 0; gridScrollShown = 0; }
            filterMode = 0;
            pageSearch = "";
            edit = null;
            page = item.category();
            shownPage = page;
            pageBlend = 1;
            pageOpenedAt = System.nanoTime();
            // Already open stays open (openSettings on the same module would close it).
            if (openModule == null || !openModule.name().equals(item.name())) openSettings(item);
            panelBlend = 1;
            revealModule = item.name();
        });
    }

    /** Turns the ring to a node, or opens its page too (the developer screenshot check drives the GUI this way). */
    public void showNode(String node, boolean open) {
        int index = nodes.indexOf(node);
        if (index < 0) return;
        turnTo(index);
        if (open) openPage(node);
    }

    // =====================================================================================================
    // Frame
    // =====================================================================================================

    @Override public void close() {
        if (settings.preferences.motion && closingStarted == 0) {
            closingStarted = System.nanoTime();
            KothUiSounds.panelClose();
            return;
        }
        client.setScreen(parentScreen);
    }

    private float windowVisibility() {
        if (!settings.preferences.motion) return 1;
        double in = Math.clamp((frameTime - opened) / (OPEN_MS * 1_000_000.0), 0, 1);
        double appear = 1 - Math.pow(1 - in, 3);
        if (closingStarted == 0) return (float) appear;
        double out = Math.clamp((frameTime - closingStarted) / (CLOSE_MS * 1_000_000.0), 0, 1);
        return (float) (appear * (1 - out * out));
    }

    @Override public void renderBackground(DrawContext g, int x, int y, float delta) {
        if (client != null && client.world == null && dev.koth.ui.menu.KothMenus.styled()) dev.koth.ui.menu.KothMenus.background(g, width, height);
    }

    @Override
    public void render(DrawContext g, int x, int y, float delta) {
        KothUiProfiler.frameStarted();
        graphics = g;
        frameTime = System.nanoTime();
        frameHoveredModule = null;
        frameHoveredWarning = null;
        frameConflictNote = null;
        hoveredSettingLabel = null;
        hoveredSettingText = null;
        settingsOpened.values().removeIf(start -> frameTime - start >= 450_000_000L);
        switchChanged.values().removeIf(start -> frameTime - start >= 320_000_000L);
        typography.family(settings.preferences.uiFont);
        typography.beginFrame();
        paint.beginFrame();
        hits.clear();
        drawerHits.clear();
        scrollers.clear();
        hitClip = null;
        // Laid out for 1080p and scaled with the window, like the Dashboard.
        int fbW = Math.max(1, client.getWindow().getFramebufferWidth()), fbH = Math.max(1, client.getWindow().getFramebufferHeight());
        float ui = dev.koth.ui.KothUiScale.resolution(fbW, fbH);
        screenWidth = Math.max(320, Math.round(fbW / ui));
        screenHeight = Math.max(240, Math.round(fbH / ui));
        unitX = (float) width / screenWidth;
        unitY = (float) height / screenHeight;
        mouseX = (int) (x / unitX);
        mouseY = (int) (y / unitY);
        if (x != lastMouseX || y != lastMouseY) {
            if (lastMouseX != Integer.MIN_VALUE) keyboardNav = false;
            lastMouseX = x;
            lastMouseY = y;
        }
        applyThemeLook(dev.koth.ui.theme.KothThemeEngine.DASHBOARD, settings.preferences.dashboardTheme, settings.accent(),
            0xFF19141D, 0xFF70465C, 0xFF564355);
        if (closingStarted != 0 && frameTime - closingStarted >= CLOSE_MS * 1_000_000.0) { client.setScreen(parentScreen); return; }
        refreshCounts();
        stepMotion();

        float visibility = windowVisibility();
        var pose = g.getMatrices();
        pose.pushMatrix();
        try {
            pose.scale(unitX, unitY);
            drawBackdrop(visibility);
            float toPage = (float) easeOut(pageBlend);
            if (toPage < .998f) drawRing(visibility * (1 - toPage), toPage);
            if (shownPage != null && toPage > .002f) drawPage(visibility * toPage, 1 - toPage);
            if (colorPicker != null) drawColorPicker(colorPicker);
            else if (popup != null) drawOrbitPopup();
            playHoverSound();
            drawThemeTransition(new Box(0, 0, screenWidth, screenHeight));
        } finally {
            pose.popMatrix();
        }
        settings.notices.draw(g);
        KothUiProfiler.frameFinished();
    }

    /** Ring spin, page and panel blends: exponential ease-outs, frame-rate independent. */
    private void stepMotion() {
        double seconds = lastFrame == 0 ? 0 : Math.clamp((frameTime - lastFrame) / 1_000_000_000.0, 0, .05);
        lastFrame = frameTime;
        boolean motion = settings.preferences.motion;
        if (ringPressed && GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS) {
            // The release went elsewhere (focus lost mid-drag): never leave the ring held.
            ringPressed = false;
            pressedHit = null;
            if (ringDragging) { ringDragging = false; setTarget((int) Math.round(spin)); }
        }
        if (!ringDragging) {
            spin += (target - spin) * (motion ? -Math.expm1(-11 * seconds) : 1);
            if (Math.abs(target - spin) < .0005) spin = target;
        }
        double pageTarget = page != null ? 1 : 0;
        pageBlend += (pageTarget - pageBlend) * (motion ? -Math.expm1(-14 * seconds) : 1);
        if (Math.abs(pageTarget - pageBlend) < .003) pageBlend = pageTarget;
        if (pageBlend == 0) shownPage = null;
        double panelTarget = openModule != null ? 1 : 0;
        panelBlend += (panelTarget - panelBlend) * (motion ? -Math.expm1(-16 * seconds) : 1);
        if (Math.abs(panelTarget - panelBlend) < .003) panelBlend = panelTarget;
        if (panelBlend == 0) shownModule = null;
        gridScrollShown += (gridScroll - gridScrollShown) * (motion ? -Math.expm1(-18 * seconds) : 1);
        if (Math.abs(gridScroll - gridScrollShown) < .5) gridScrollShown = gridScroll;
        panelScrollShown += (panelScroll - panelScrollShown) * (motion ? -Math.expm1(-18 * seconds) : 1);
        if (Math.abs(panelScroll - panelScrollShown) < .5) panelScrollShown = panelScroll;
    }

    private void refreshCounts() {
        if (!counts.isEmpty() && frameTime - countsAt < 250_000_000L) return;
        countsAt = frameTime;
        counts.clear();
        activeList.clear();
        activeTotal = 0;
        int worst = -1;
        riskiest = "";
        for (var item : catalog.modules()) {
            int[] count = counts.computeIfAbsent(item.category(), ignored -> new int[2]);
            count[1]++;
            if (!enabled(item.name())) continue;
            count[0]++;
            activeTotal++;
            activeList.add(item);
            int level = KothBlatancy.score(item.name()).level();
            if (level > worst) { worst = level; riskiest = KothCatalog.displayName(item.name()) + " · " + level + "/10"; }
        }
        // Riskiest first: the profile's list is where you check what could get you flagged.
        activeList.sort(java.util.Comparator.comparingInt((KothCatalog.Entry item) -> -KothBlatancy.score(item.name()).level())
            .thenComparing(item -> KothCatalog.displayName(item.name())));
    }

    private void drawBackdrop(float visibility) {
        // The world stays readable behind the ring but steps back; the bottom falls off a little darker.
        fill(0, 0, screenWidth, screenHeight, alpha(0xFF050409, .56f * visibility));
        int band = screenHeight / 3;
        gradient(0, 0, screenWidth, band, alpha(0xFF000000, .30f * visibility), 0);
        gradient(0, screenHeight - band, screenWidth, band, 0, alpha(0xFF000000, .42f * visibility));
    }

    // =====================================================================================================
    // The ring
    // =====================================================================================================

    private int focusIndex() { return Math.floorMod(target, nodes.size()); }

    private String focusNode() { return nodes.get(focusIndex()); }

    private void turn(int steps) {
        if (steps != 0) setTarget(target + steps);
    }

    /** Moves the ring's goal; a new node in front ticks once, like a detent. */
    private void setTarget(int next) {
        if (nodes.isEmpty() || next == target) return;
        String before = focusNode();
        turnDirection = next > target ? 1 : -1;
        target = next;
        if (before.equals(focusNode())) return;
        previousFocus = before;
        focusChangedAt = System.nanoTime();
        settings.preferences.orbitFocus = focusNode();
        if (settings.preferences.dropdownAudioHaptics) KothUiSounds.sliderDetent(nodes.size() <= 1 ? .5f : focusIndex() / (nodes.size() - 1f));
        else KothUiSounds.hover();
    }

    /** Turns the shortest way round to a node. */
    private void turnTo(int index) {
        int n = nodes.size();
        int delta = Math.floorMod(index - focusIndex(), n);
        if (delta > n / 2) delta -= n;
        turn(delta);
    }

    private double angleOf(int index) {
        return (index - spin) * 2 * Math.PI / nodes.size() + Math.PI / 2;
    }

    private void drawRing(float fade, float zoom) {
        boolean live = page == null && closingStarted == 0;
        int hitsBefore = hits.size(), scrollersBefore = scrollers.size();
        float k = Math.clamp(Math.min(screenWidth / 1500f, screenHeight / 900f), .62f, 1.18f);
        int cx = screenWidth / 2, cy = Math.round(screenHeight * .44f);
        float rx = 400 * k, ry = 150 * k;
        ringRx = rx;
        frontX = cx;
        frontY = Math.round(cy + ry);
        // Pixel density before the fly-in zoom, so the zoom stretches the painted track instead of repainting it per frame.
        double ppu = pixelsPerUnit();
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            // Opening a node flies into it: the ring grows around the front slot as it fades, and the page rises from there.
            if (zoom > 0) {
                float s = 1 + .14f * zoom;
                pose.translate(frontX, frontY);
                pose.scale(s, s);
                pose.translate(-frontX, -frontY);
            }
            // Opening assembles the ring: the core first, then the track, then the nodes from the front outward.
            double sinceOpen = settings.preferences.motion ? (frameTime - opened) / 1_000_000.0 : Double.MAX_VALUE;
            float track = (float) easeOut(Math.clamp((sinceOpen - 40) / 380.0, 0, 1));
            paint.softGlow(graphics, cx, cy + Math.round(30 * k), Math.round(720 * k), accent, Math.round(34 * fade));
            drawOrbitPath(cx, cy, rx, ry, fade * track, ppu);
            drawCore(cx, cy, k, fade, live, ppu * k);
            drawReticle(frontX, frontY, k, fade * (float) easeOut(Math.clamp((sinceOpen - 180) / 320.0, 0, 1)));

            int n = nodes.size();
            Integer[] order = new Integer[n];
            for (int i = 0; i < n; i++) order[i] = i;
            java.util.Arrays.sort(order, (a, b) -> Double.compare(Math.sin(angleOf(a)), Math.sin(angleOf(b))));
            int focus = focusIndex();
            for (int index : order) {
                double angle = angleOf(index);
                int away = Math.min(Math.floorMod(index - focus, n), Math.floorMod(focus - index, n));
                float out = (float) easeOut(Math.clamp((sinceOpen - 70 - away * 45) / 420.0, 0, 1));
                if (out <= .01f) continue;
                float reach = .55f + .45f * out;
                float nx = cx + rx * reach * (float) Math.cos(angle), ny = cy + ry * reach * (float) Math.sin(angle);
                drawNode(index, nx, ny, (Math.sin(angle) + 1) / 2, k, fade * out, live);
            }
            drawFocusTitle(cx, frontY + Math.round(NODE / 2f * k) + 30, fade * (float) easeOut(Math.clamp((sinceOpen - 140) / 360.0, 0, 1)));
        } finally {
            pose.popMatrix();
        }
        // The corners and key hints stay put while the ring flies.
        drawRingChrome(fade, live);
        if (!live) {
            hits.subList(hitsBefore, hits.size()).clear();
            scrollers.subList(scrollersBefore, scrollers.size()).clear();
        }
    }

    /**
     * The orbit track: a dotted ellipse, brighter in front, lit in the accent where the chosen node sits. The dots are
     * round and antialiased at their exact positions: painted once per ring size as two white layers (the track and its
     * lit front) and tinted, so the theme colours and the fade cost nothing.
     */
    private void drawOrbitPath(int cx, int cy, float rx, float ry, float fade, double ppu) {
        int pad = 4;
        int w = Math.round(rx * 2) + pad * 2, h = Math.round(ry * 2) + pad * 2;
        int x = cx - w / 2, y = cy - h / 2;
        float ox = w / 2f, oy = h / 2f;
        vector("orbit-track", x, y, w, h, alpha(INK, fade), ppu, pen -> orbitDots(pen, ox, oy, rx, ry, false));
        vector("orbit-lit", x, y, w, h, alpha(accent, fade), ppu, pen -> orbitDots(pen, ox, oy, rx, ry, true));
    }

    private static void orbitDots(java.awt.Graphics2D pen, float cx, float cy, float rx, float ry, boolean litLayer) {
        int dots = 160;
        for (int i = 0; i < dots; i++) {
            double angle = i * 2 * Math.PI / dots;
            double sin = Math.sin(angle), depth = (sin + 1) / 2;
            double lit = Math.pow(Math.max(0, Math.cos(angle - Math.PI / 2)), 14);
            double strength = litLayer ? Math.min(1, .10 + .14 * depth + .50 * lit) * lit : (.10 + .14 * depth) * (1 - lit);
            if (strength < .004) continue;
            double size = 1.3 + 1.2 * depth;
            pen.setColor(new java.awt.Color(1f, 1f, 1f, (float) Math.min(1, strength)));
            pen.fill(new java.awt.geom.Ellipse2D.Double(cx + rx * Math.cos(angle) - size / 2, cy + ry * sin - size / 2, size, size));
        }
    }

    // =====================================================================================================
    // Antialiasing: shapes and small icons painted at their real pixel size
    // =====================================================================================================

    /** Screen pixels per layout unit under the current pose (window size, GUI scale and any scale animation). */
    private double pixelsPerUnit() {
        var pose = graphics.getMatrices();
        double scale = Math.max(Math.hypot(pose.m00(), pose.m01()), Math.hypot(pose.m10(), pose.m11()));
        return scale * client.getWindow().getFramebufferWidth() / (double) Math.max(1, graphics.getScaledWindowWidth());
    }

    /**
     * A white shape painted with Java2D antialiasing at {@code ppu} pixels per unit (in units: the pen is scaled), cached
     * per name and pixel size and drawn tinted. Pass a fixed {@code ppu} for shapes under a scale animation, so the
     * animation stretches one picture instead of painting a new one every frame.
     */
    private void vector(String name, int x, int y, int w, int h, int color, double ppu, Consumer<java.awt.Graphics2D> painter) {
        if ((color >>> 24) == 0 || w < 1 || h < 1) return;
        int pw = Math.max(1, (int) Math.ceil(w * ppu)), ph = Math.max(1, (int) Math.ceil(h * ppu));
        paint.bitmap(graphics, "orbit-vector:" + name + "@" + w + "x" + h + ":" + pw + "x" + ph, x, y, w, h, color, () -> {
            var bitmap = new java.awt.image.BufferedImage(pw, ph, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            var pen = bitmap.createGraphics();
            try {
                pen.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                pen.setRenderingHint(java.awt.RenderingHints.KEY_STROKE_CONTROL, java.awt.RenderingHints.VALUE_STROKE_PURE);
                pen.setRenderingHint(java.awt.RenderingHints.KEY_RENDERING, java.awt.RenderingHints.VALUE_RENDER_QUALITY);
                pen.scale(pw / (double) w, ph / (double) h);
                pen.setColor(java.awt.Color.WHITE);
                painter.accept(pen);
            } finally {
                pen.dispose();
            }
            return bitmap;
        });
    }

    private static java.awt.image.BufferedImage iconAtlas;
    private static boolean iconAtlasMissing;

    private java.awt.image.BufferedImage iconAtlas() {
        if (iconAtlas != null || iconAtlasMissing) return iconAtlas;
        try {
            var resource = client.getResourceManager().getResource(MODULE_ICONS);
            if (resource.isPresent()) {
                try (var in = resource.get().getInputStream()) { iconAtlas = javax.imageio.ImageIO.read(in); }
            }
        } catch (java.io.IOException | RuntimeException failed) {
            iconAtlas = null;
        }
        if (iconAtlas == null || iconAtlas.getWidth() < ICON_TILE * 4 || iconAtlas.getHeight() < ICON_TILE * 5) {
            iconAtlas = null;
            iconAtlasMissing = true;
        }
        return iconAtlas;
    }

    /**
     * Module icons come from a 48 px atlas; drawn at 14 to 24 px the GPU would skip most of its pixels and the edges
     * would stair-step. Below about 36 px the icon is shrunk on the CPU with area filtering to mip levels half an
     * octave apart, and the GPU only ever shrinks the nearest level by less than √2, which bilinear filtering does cleanly.
     */
    @Override
    protected void drawModuleIcon(int icon, int x, int y, int size, int tint) {
        if ((tint >>> 24) == 0 || size < 1) return;
        int needed = (int) Math.ceil(size * pixelsPerUnit());
        var atlas = icon >= 0 && icon < 20 && needed < ICON_TILE * 3 / 4 ? iconAtlas() : null;
        if (atlas == null) {
            super.drawModuleIcon(icon, x, y, size, tint);
            return;
        }
        int level = ICON_TILE;
        for (int next = (int) Math.round(level * .70710678); next >= Math.max(4, needed); next = (int) Math.round(level * .70710678)) level = next;
        int pixels = level;
        paint.bitmap(graphics, "orbit-icon:" + icon + "@" + pixels, x, y, size, size, tint,
            () -> shrink(atlas, (icon % 4) * ICON_TILE, (icon / 4) * ICON_TILE, ICON_TILE, pixels));
    }

    /** Box-filters a square of the atlas down to {@code out} pixels, averaging colour weighted by alpha (no dark fringes). */
    private static java.awt.image.BufferedImage shrink(java.awt.image.BufferedImage source, int sx, int sy, int tile, int out) {
        int[] pixels = source.getRGB(sx, sy, tile, tile, null, 0, tile);
        var result = new java.awt.image.BufferedImage(out, out, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        double step = tile / (double) out;
        for (int ty = 0; ty < out; ty++) {
            double y0 = ty * step, y1 = y0 + step;
            for (int tx = 0; tx < out; tx++) {
                double x0 = tx * step, x1 = x0 + step;
                double a = 0, r = 0, g = 0, b = 0, area = 0;
                for (int y = (int) y0; y < Math.min(tile, Math.ceil(y1)); y++) {
                    double wy = Math.min(y1, y + 1) - Math.max(y0, y);
                    for (int x = (int) x0; x < Math.min(tile, Math.ceil(x1)); x++) {
                        double weight = wy * (Math.min(x1, x + 1) - Math.max(x0, x));
                        if (weight <= 0) continue;
                        int p = pixels[y * tile + x];
                        double pa = (p >>> 24) / 255.0 * weight;
                        a += pa;
                        r += (p >> 16 & 255) * pa;
                        g += (p >> 8 & 255) * pa;
                        b += (p & 255) * pa;
                        area += weight;
                    }
                }
                int alpha = area <= 0 ? 0 : (int) Math.round(a / area * 255);
                int color = a <= 0 ? 0xFFFFFF : (int) Math.round(r / a) << 16 | (int) Math.round(g / a) << 8 | (int) Math.round(b / a);
                result.setRGB(tx, ty, Math.clamp(alpha, 0, 255) << 24 | color);
            }
        }
        return result;
    }

    /**
     * The front slot: a thin accent ring with a sight on the track at either side. While the ring turns it stands a
     * little wider and dimmer, and it closes onto the node as the ring settles.
     */
    private void drawReticle(int x, int y, float k, float fade) {
        float settle = ringDragging ? 0 : (float) Math.clamp(1 - Math.abs(target - spin) * 2.5, 0, 1);
        float s = k * (1 + .07f * (1 - settle));
        int d = NODE + 24, r = d / 2;
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(x, y);
            pose.scale(s, s);
            paint.fadingPanel(graphics, -r, -r, d, d, r, 0, alpha(accent, (.16f + .40f * settle) * fade), 255);
            int sight = alpha(accent, (.22f + .48f * settle) * fade);
            // Rounded tiles rather than fills: under the ring's scale a fill's edges land between pixels and stair-step.
            paint.fadingPanel(graphics, -r - 14, -1, 9, 2, 1, sight, 0, 255);
            paint.fadingPanel(graphics, r + 5, -1, 9, 2, 1, sight, 0, 255);
        } finally {
            pose.popMatrix();
        }
    }

    /**
     * The dial inside the core: one tick per node and five between, turning with the ring under a fixed accent index at
     * six o'clock, so the core reads the ring's position like a watch face. Drawn in the core's own units.
     */
    private void drawDial(float fade, double ppu) {
        int n = nodes.size();
        int ticks = n * 6;
        int size = 140, half = size / 2;
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.rotate((float) (-spin * 2 * Math.PI / n));
            vector("dial:" + n, -half, -half, size, size, alpha(INK, .30f * fade), ppu, pen -> {
                var minor = new java.awt.BasicStroke(1f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND);
                var major = new java.awt.BasicStroke(1.4f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND);
                for (int i = 0; i < ticks; i++) {
                    boolean big = i % 6 == 0;
                    double a = i * 2 * Math.PI / ticks + Math.PI / 2;
                    double r0 = big ? 62 : 65.5, r1 = 69, c = Math.cos(a), s = Math.sin(a);
                    pen.setColor(new java.awt.Color(1f, 1f, 1f, big ? 1f : .45f));
                    pen.setStroke(big ? major : minor);
                    pen.draw(new java.awt.geom.Line2D.Double(half + c * r0, half + s * r0, half + c * r1, half + s * r1));
                }
            });
        } finally {
            pose.popMatrix();
        }
        // The fixed index: the chosen node's tick comes to rest under it, pointing down at the front slot.
        vector("dial-index", -2, 59, 4, 12, alpha(accent, fade), ppu, pen -> {
            pen.setStroke(new java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            pen.draw(new java.awt.geom.Line2D.Double(2, 2, 2, 10));
        });
    }

    private void drawCore(int cx, int cy, float k, float fade, boolean live, double ppu) {
        int d = 156, half = d / 2;
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(cx, cy);
            // The core settles in first when the GUI opens.
            float pop = settings.preferences.motion ? (float) easeOut(Math.clamp((frameTime - opened) / 1_000_000.0 / 320.0, 0, 1)) : 1;
            pose.scale(k * (.94f + .06f * pop), k * (.94f + .06f * pop));
            // Depth: a soft shadow offset below the disc, never a coloured halo.
            paint.softGlow(graphics, 0, 22, d + 80, 0xFF000000, Math.round(190 * fade));
            int disc = mix(mix(OBSIDIAN | 0xFF000000, CHROME | 0xFF000000, .5f), accent, .05f);
            paint.fadingPanel(graphics, -half, -half, d, d, half, alpha(disc, .97f * fade), alpha(mix(INK, accent, .45f), .16f * fade), 255);
            drawDial(fade, ppu);
            int logo = 78;
            graphics.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, -logo / 2, -logo / 2 - 8, 0, 0, logo, logo, 128, 128, 128, 128,
                alpha(0xFFFFFFFF, fade));
            dev.koth.ui.KothFestiveLogo.hat(graphics, -logo / 2, -logo / 2 - 8, logo, fade);
            String word = "KOTH";
            text(word, -textWidth(word, 12, true) / 2, 34, 12, alpha(INK, .78f * fade), true);
        } finally {
            pose.popMatrix();
        }
        int r = Math.round(half * k);
        if (live) tap(new Box(cx - r, cy - r, r * 2, r * 2), () -> openPage(focusNode()), null);
    }

    private void drawNode(int index, float x, float y, double depth, float k, float fade, boolean live) {
        String name = nodes.get(index);
        float focus = (float) Math.pow(depth, 7);
        float base = (float) (.50 + .50 * Math.pow(depth, 1.4)) * k;
        int radius = Math.round(NODE / 2f * base);
        Box area = new Box(Math.round(x) - radius, Math.round(y) - radius, radius * 2, radius * 2);
        boolean over = live && Math.hypot(mouseX - x, mouseY - y) <= radius;
        float hover = (float) ease(rowHover, "orbit-node:" + name, over ? 1 : 0, 20);
        float dip = 1;
        if (name.equals(pressedNode) && settings.preferences.motion) {
            // A short press dip, like the cards: the node answers the click.
            float t = (frameTime - pressedNodeAt) / 220_000_000f;
            if (t >= 0 && t < 1) dip = 1 - .06f * (float) Math.sin(Math.PI * t);
        }
        float scale = base * (1 + .06f * hover) * dip;
        float a = fade * (float) (.30 + .70 * depth);
        int r = NODE / 2;

        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(x, y);
            pose.scale(scale, scale);
            paint.softGlow(graphics, 0, 16, NODE + 44, 0xFF000000, Math.round(150 * a));
            int disc = mix(mix(OBSIDIAN | 0xFF000000, CHROME | 0xFF000000, .6f), accent, .04f + .14f * focus + .05f * hover);
            int rim = alpha(mix(INK, accent, .30f + .70f * focus), (.09f + .45f * Math.max(focus, hover * .6f)) * a);
            paint.fadingPanel(graphics, -r, -r, NODE, NODE, r, alpha(disc, .96f * a), rim, 255);
            if (PROFILE.equals(name)) {
                drawHead(-22, -22, 44, a);
            } else {
                int tint = mix(MUTED, mix(INK, accent, .15f), .30f + .70f * Math.max(focus, hover));
                drawModuleIcon(nodeIcon(name), -20, -20, 40, alpha(tint, a));
            }
            // Active count, only on the near half of the ring (on the far side it is noise).
            int[] count = counts.get(name);
            float badge = a * (float) Math.clamp((depth - .5) / .2, 0, 1);
            if (count != null && count[0] > 0 && badge > .02f) {
                String on = Integer.toString(count[0]);
                int w = Math.max(20, textWidth(on, 10, true) + 12);
                paint.fadingPanel(graphics, r - w + 4, -r + 4, w, 18, 9, alpha(accent, badge), alpha(0xFF000000, .35f * badge), 255);
                text(on, r - w + 4 + (w - textWidth(on, 10, true)) / 2, -r + 7, 10, alpha(onAccent(), badge), true);
            }
        } finally {
            pose.popMatrix();
        }

        // Names ride under the nodes; the front one is replaced by the big title below the ring.
        // Only the near half is named: further back the labels would run into the nodes in front of them.
        float labelA = a * (float) Math.clamp((depth - .5) / .18, 0, 1) * (1 - focus);
        if (labelA > .02f) {
            String label = name;
            text(label, Math.round(x) - textWidth(label, 12, false) / 2, Math.round(y + radius + 9), 12, alpha(mix(MUTED, INK, hover), labelA), false);
            int[] count = counts.get(name);
            if (count != null && hover > .02f) {
                String line = count[0] + " of " + count[1] + " on";
                text(line, Math.round(x) - textWidth(line, 10, false) / 2, Math.round(y + radius + 27), 10, alpha(MUTED, labelA * hover), false);
            }
        }
        if (live) {
            tap(area, () -> {
                pressedNode = name;
                pressedNodeAt = System.nanoTime();
                if (index == focusIndex() && Math.abs(target - spin) < .35) openPage(name);
                else turnTo(index);
            }, null);
        }
    }

    /** Dark text colour for labels sitting on the accent. */
    private int onAccent() { return luminance(accent) > .55f ? 0xFF0B0A0F : 0xFFFFFFFF; }

    private void drawFocusTitle(int cx, int y, float fade) {
        double t = focusChangedAt == 0 || !settings.preferences.motion ? 1
            : Math.clamp((frameTime - focusChangedAt) / 260_000_000.0, 0, 1);
        float e = (float) easeOut(t);
        // The title travels with the ring: the new name comes in from the side its node arrives from.
        int shift = 22 * turnDirection;
        if (e < 1 && !previousFocus.equals(focusNode())) drawTitleBlock(previousFocus, cx + Math.round(shift * e), y, fade * (1 - e));
        drawTitleBlock(focusNode(), cx - Math.round(shift * (1 - e)), y, fade * e);
    }

    private void drawTitleBlock(String node, int cx, int y, float fade) {
        if (fade <= .01f) return;
        text(node, cx - textWidth(node, 30, true) / 2, y, 30, alpha(INK, fade), true);
        int[] count = counts.get(node);
        if (count != null && count[0] > 0) {
            // The active part of a category's line carries the accent: the one fact worth a colour here.
            String total = count[1] + (count[1] == 1 ? " module" : " modules") + "  ·  ";
            String active = count[0] + " active";
            int w = textWidth(total, 12, false) + textWidth(active, 12, false);
            int sx = cx - w / 2;
            text(total, sx, y + 42, 12, alpha(MUTED, fade), false);
            text(active, sx + textWidth(total, 12, false), y + 42, 12, alpha(mix(accent, 0xFFFFFFFF, .2f), fade), false);
            // What is on in there, so the ring answers that without opening the page.
            StringBuilder names = new StringBuilder();
            for (var item : activeList) {
                if (!item.category().equals(node)) continue;
                if (!names.isEmpty()) names.append("   ·   ");
                names.append(KothCatalog.displayName(item.name()));
            }
            String line = fit(names.toString(), 640, 11, false);
            text(line, cx - textWidth(line, 11, false) / 2, y + 66, 11, alpha(MUTED, .72f * fade), false);
            return;
        }
        String sub = subtitle(node);
        text(sub, cx - textWidth(sub, 12, false) / 2, y + 42, 12, alpha(MUTED, fade), false);
    }

    private String subtitle(String node) {
        return switch (node) {
            case PROFILE -> client.getSession().getUsername() + "  ·  " + serverLabel();
            case CONFIGS -> {
                int saved = settings.preferences.profiles.size();
                String loaded = settings.preferences.loadedConfig;
                yield saved + (saved == 1 ? " saved config" : " saved configs") + "  ·  " + (loaded == null ? "none loaded" : loaded + " loaded");
            }
            case SEARCH -> "Every module";
            default -> {
                int[] count = counts.getOrDefault(node, new int[2]);
                yield count[1] + (count[1] == 1 ? " module" : " modules") + "  ·  " + count[0] + " active";
            }
        };
    }

    /** Top corners and the key hints along the bottom of the ring screen. */
    private void drawRingChrome(float fade, boolean live) {
        // Player chip, top left: opens the profile.
        Box chip = new Box(28, 26, 0, 38);
        String who = client.getSession().getUsername();
        String status = activeTotal + (activeTotal == 1 ? " module active" : " modules active");
        int chipW = 52 + Math.max(textWidth(who, 13, true), textWidth(status, 10, false)) + 16;
        chip = new Box(chip.x, chip.y, chipW, chip.h);
        boolean overChip = live && chip.has(mouseX, mouseY);
        float hc = (float) ease(rowHover, "orbit-chip", overChip ? 1 : 0, 20);
        paint.fadingPanel(graphics, chip.x, chip.y, chip.w, chip.h, 19, alpha(mix(CHROME | 0xFF000000, INK, .04f * hc), .82f * fade),
            alpha(INK, (.07f + .08f * hc) * fade), 255);
        drawHead(chip.x + 7, chip.y + 7, 24, fade);
        text(who, chip.x + 40, chip.y + 5, 13, alpha(INK, fade), true);
        text(status, chip.x + 40, chip.y + 21, 10, alpha(MUTED, fade), false);
        if (live) tap(chip, () -> { turnTo(nodes.indexOf(PROFILE)); openPage(PROFILE); }, null);

        // GUI style, top right: Orbit is chosen; the others switch and become the main GUI.
        String[] styles = {"Dashboard", "Dropdown", "Orbit"};
        int pad = 14, h = 34, total = 8;
        int[] widths = new int[styles.length];
        for (int i = 0; i < styles.length; i++) { widths[i] = textWidth(styles[i], 11, true) + pad * 2; total += widths[i]; }
        int x = screenWidth - 28 - total, y = 28;
        paint.fadingPanel(graphics, x, y, total, h, 17, alpha(CHROME | 0xFF000000, .82f * fade), alpha(INK, .07f * fade), 255);
        int sx = x + 4;
        for (int i = 0; i < styles.length; i++) {
            String style = styles[i];
            Box seg = new Box(sx, y + 4, widths[i], h - 8);
            boolean chosen = style.equals("Orbit");
            boolean over = live && seg.has(mouseX, mouseY);
            if (chosen) paint.fadingPanel(graphics, seg.x, seg.y, seg.w, seg.h, 13, alpha(accent, .20f * fade), alpha(accent, .45f * fade), 255);
            else if (over) paint.fadingPanel(graphics, seg.x, seg.y, seg.w, seg.h, 13, alpha(INK, .06f * fade), 0, 255);
            text(style, seg.x + pad, seg.y + 7, 11, alpha(chosen || over ? INK : MUTED, fade), true);
            if (live && !chosen) tap(seg, () -> switchGui(style), null);
            sx += widths[i];
        }

        String[][] hints = {{"Scroll", "Turn"}, {"Enter", "Open"}, {"Type", "Search"}, {"Esc", "Close"}};
        int gap = 22, width = 0;
        for (String[] hint : hints) width += textWidth(hint[0], 10, true) + 16 + 8 + textWidth(hint[1], 11, false);
        width += gap * (hints.length - 1);
        int hx = (screenWidth - width) / 2, hy = screenHeight - 56;
        for (String[] hint : hints) hx = keycap(hint[0], hint[1], hx, hy, fade) + gap;
    }

    /** A key cap with its action after it; returns the x where it ends. */
    private int keycap(String key, String action, int x, int y, float fade) {
        int w = textWidth(key, 10, true) + 16;
        paint.fadingPanel(graphics, x, y, w, 22, 6, alpha(INK, .06f * fade), alpha(INK, .13f * fade), 255);
        text(key, x + 8, y + 5, 10, alpha(INK, .9f * fade), true);
        text(action, x + w + 8, y + 4, 11, alpha(MUTED, fade), false);
        return x + w + 8 + textWidth(action, 11, false);
    }

    private static int nodeIcon(String node) {
        return switch (node) {
            case CONFIGS -> 12;
            case SEARCH -> 8;
            default -> categoryIcon(node);
        };
    }

    // =====================================================================================================
    // Pages
    // =====================================================================================================

    private void openPage(String name) {
        if (name == null || closingStarted != 0) return;
        if (!name.equals(shownPage)) {
            gridScroll = 0;
            gridScrollShown = 0;
            if (!SEARCH.equals(name)) pageSearch = "";
            cardFocus = keyboardNav ? 0 : -1;
        }
        if (!name.equals(page)) pageOpenedAt = System.nanoTime();
        ringPressed = false;
        ringDragging = false;
        pressedHit = null;
        page = name;
        shownPage = name;
        if (openModule != null && !openModule.category().equals(name) && !SEARCH.equals(name)) openModule = null;
        popup = null;
        if (edit != null && !"orbit-search".equals(edit.id)) edit = null;
        int index = nodes.indexOf(name);
        if (index >= 0 && index != focusIndex()) turnTo(index);
        KothUiSounds.panelOpen();
    }

    private void backToRing() {
        if (page == null) return;
        page = null;
        openModule = null;
        edit = null;
        popup = null;
        keyCapture = null;
        pageSearch = "";
        if (colorPicker != null) closeColorPicker();
        KothUiSounds.panelClose();
    }

    private void openSearch(String first) {
        openPage(SEARCH);
        pageSearch = first;
        focusSearch();
    }

    private void focusSearch() {
        keyboardNav = false;
        edit = new Edit("orbit-search", null, pageSearch, next -> { pageSearch = next; gridScroll = 0; }, () -> {
            var results = pageModules();
            if (!results.isEmpty()) openSettings(results.getFirst());
        });
    }

    private void openSettings(KothCatalog.Entry item) {
        if (openModule != null && openModule.name().equals(item.name())) {
            openModule = null;
            KothUiSounds.panelClose();
            return;
        }
        openModule = item;
        shownModule = item;
        drawerShownFor = null;
        panelScroll = 0;
        panelScrollShown = 0;
        selectedModule = item.name();
        var recent = settings.preferences.recentModules;
        recent.remove(item.name());
        recent.addFirst(item.name());
        while (recent.size() > 8) recent.removeLast();
        popup = null;
        keyCapture = null;
        if (edit != null && !"orbit-search".equals(edit.id)) edit = null;
        KothUiSounds.panelOpen();
    }

    /** Goes to a module from anywhere (the profile's recent list): its category, its card in view, its settings open. */
    private void showModule(KothCatalog.Entry item) {
        filterMode = 0;
        openPage(item.category());
        pageSearch = "";
        if (openModule == null || !openModule.name().equals(item.name())) openSettings(item);
        revealModule = item.name();
    }

    /** Scrolls the grid just enough to show the keyboard-focused card. */
    private void revealFocus() {
        if (cardFocus < 0) return;
        int top = cardFocus / Math.max(1, gridCols) * (CARD_H + CARD_GAP), bottom = top + CARD_H;
        if (top < gridScroll) gridScroll = top;
        else if (bottom > gridScroll + gridViewH) gridScroll = bottom - gridViewH;
        gridScroll = Math.clamp(gridScroll, 0, Math.max(0, gridMax));
    }

    private Box pageFrame() {
        int w = Math.min(1520, screenWidth - 80), h = Math.min(940, screenHeight - 104);
        return new Box((screenWidth - w) / 2, (screenHeight - h) / 2 - 6, w, h);
    }

    private void drawPage(float fade, float rise) {
        boolean live = page != null && closingStarted == 0;
        int hitsBefore = hits.size(), scrollersBefore = scrollers.size();
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (rise > 0) {
                // The page grows out of the front slot of the ring, where the chosen node sat.
                float s = 1 - .06f * rise;
                float ox = frontY == 0 ? screenWidth / 2f : frontX, oy = frontY == 0 ? screenHeight / 2f : frontY;
                pose.translate(ox, oy);
                pose.scale(s, s);
                pose.translate(-ox, -oy);
            }
            Box frame = pageFrame();
            int window = mix(OBSIDIAN | 0xFF000000, CHROME | 0xFF000000, .35f);
            paint.fadingPanel(graphics, frame.x, frame.y, frame.w, frame.h, 18, alpha(window, .95f * fade), alpha(INK, .07f * fade), 255);
            int pad = 28;
            int tabsBottom = drawPageHeader(frame, pad, fade, live);
            fill(frame.x + pad, tabsBottom + 14, frame.w - pad * 2, 1, alpha(INK, .06f * fade));
            Box body = new Box(frame.x + pad, tabsBottom + 30, frame.w - pad * 2, frame.bottom() - 26 - (tabsBottom + 30));
            switch (shownPage) {
                case PROFILE -> drawProfile(body, fade, live);
                case CONFIGS -> drawConfigs(body, fade, live);
                default -> drawModulesBody(body, fade, live);
            }
            String hint = switch (shownPage) {
                case PROFILE, CONFIGS -> "Tab  next page   ·   Esc  back to the ring";
                case SEARCH -> keyboardNav ? "Arrows  move   ·   Enter  toggle   ·   Space  settings   ·   Esc  back"
                    : "Click  toggle   ·   Right-click  settings   ·   Middle-click  favorite   ·   Down  to the results   ·   Esc  back";
                default -> keyboardNav ? "Arrows  move   ·   Enter  toggle   ·   Space  settings   ·   Tab  next category   ·   Esc  back"
                    : "Click  toggle   ·   Right-click  settings   ·   Middle-click  favorite   ·   Arrows  keyboard   ·   Esc  back";
            };
            text(hint, (screenWidth - textWidth(hint, 10, false)) / 2, frame.bottom() + 14, 10, alpha(MUTED, .8f * fade), false);
        } finally {
            pose.popMatrix();
        }
        if (!live) {
            hits.subList(hitsBefore, hits.size()).clear();
            scrollers.subList(scrollersBefore, scrollers.size()).clear();
        }
    }

    /** Back button, title, filters and search, then the strip of every node. Returns the bottom of the strip. */
    private int drawPageHeader(Box frame, int pad, float fade, boolean live) {
        int top = frame.y + 24;
        Box back = new Box(frame.x + pad, top + 4, 42, 42);
        boolean overBack = live && back.has(mouseX, mouseY);
        float hb = (float) ease(rowHover, "orbit-back", overBack ? 1 : 0, 20);
        paint.fadingPanel(graphics, back.x, back.y, back.w, back.h, 21, alpha(INK, (.04f + .05f * hb) * fade), alpha(INK, (.09f + .08f * hb) * fade), 255);
        drawChevron(back.x + 15 - Math.round(2 * hb), back.y + 13, alpha(INK, fade));
        if (live) tap(back, this::backToRing, null);

        int tx = back.right() + 16;
        if (PROFILE.equals(shownPage)) drawHead(tx, top + 6, 38, fade);
        else {
            paint.fadingPanel(graphics, tx, top + 4, 42, 42, 12, alpha(accent, .14f * fade), 0, 255);
            drawModuleIcon(nodeIcon(shownPage), tx + 10, top + 14, 22, alpha(mix(accent, 0xFFFFFFFF, .25f), fade));
        }
        String title = SEARCH.equals(shownPage) ? "Search" : shownPage;
        text(title, tx + 56, top + 2, 24, alpha(INK, fade), true);
        String sub = SEARCH.equals(shownPage)
            ? (pageSearch.isBlank() ? "Type to find any module" : pageModules().size() + " results for “" + pageSearch.strip() + "”")
            : subtitle(shownPage);
        text(sub, tx + 56, top + 32, 12, alpha(MUTED, fade), false);

        boolean modules = !PROFILE.equals(shownPage) && !CONFIGS.equals(shownPage);
        if (modules) {
            int right = frame.right() - pad;
            Box search = new Box(right - 260, top + 6, 260, 38);
            boolean focused = edit != null && "orbit-search".equals(edit.id);
            paint.fadingPanel(graphics, search.x, search.y, search.w, search.h, 12, alpha(CHROME | 0xFF000000, .9f * fade),
                alpha(focused ? accent : INK, (focused ? .55f : .09f) * fade), 255);
            drawModuleIcon(8, search.x + 11, search.y + 11, 16, alpha(MUTED, fade));
            orbitField("orbit-search", new Box(search.x + 32, search.y, search.w - 42, search.h), pageSearch,
                SEARCH.equals(shownPage) ? "Search every module" : "Search " + shownPage,
                next -> { pageSearch = next; gridScroll = 0; }, () -> {
                    var results = pageModules();
                    if (!results.isEmpty()) openSettings(results.getFirst());
                }, fade, live);

            String[] filters = {"All", "Active", "Favorites"};
            int fw = 0;
            int[] widths = new int[filters.length];
            for (int i = 0; i < filters.length; i++) { widths[i] = textWidth(filters[i], 11, true) + 26; fw += widths[i]; }
            int fx = search.x - 14 - fw - 8;
            paint.fadingPanel(graphics, fx, search.y, fw + 8, search.h, 12, alpha(CHROME | 0xFF000000, .9f * fade), alpha(INK, .07f * fade), 255);
            int sx = fx + 4;
            for (int i = 0; i < filters.length; i++) {
                Box seg = new Box(sx, search.y + 4, widths[i], search.h - 8);
                boolean chosen = filterMode == i;
                boolean over = live && seg.has(mouseX, mouseY);
                if (chosen) paint.fadingPanel(graphics, seg.x, seg.y, seg.w, seg.h, 9, alpha(accent, .18f * fade), alpha(accent, .42f * fade), 255);
                else if (over) paint.fadingPanel(graphics, seg.x, seg.y, seg.w, seg.h, 9, alpha(INK, .06f * fade), 0, 255);
                text(filters[i], seg.x + 13, seg.y + 9, 11, alpha(chosen || over ? INK : MUTED, fade), true);
                int mode = i;
                if (live) tap(seg, () -> { filterMode = mode; gridScroll = 0; }, null);
                sx += widths[i];
            }
        }

        // Strip of every node: switch category without going back to the ring.
        int stripY = top + 64, chipH = 34, gap = 6;
        int available = frame.w - pad * 2;
        int[] widths = new int[nodes.size()];
        int full = 0;
        for (int i = 0; i < nodes.size(); i++) { widths[i] = 38 + textWidth(nodes.get(i), 12, true) + 14; full += widths[i] + gap; }
        boolean compact = full - gap > available;
        int x = frame.x + pad;
        int selectedX = -1, selectedW = 0;
        for (int i = 0; i < nodes.size(); i++) {
            String node = nodes.get(i);
            boolean chosen = node.equals(shownPage);
            int w = compact && !chosen ? 40 : widths[i];
            Box chipBox = new Box(x, stripY, w, chipH);
            boolean over = live && chipBox.has(mouseX, mouseY);
            float h = (float) ease(rowHover, "orbit-tab:" + node, over ? 1 : 0, 22);
            if (chosen) { selectedX = x; selectedW = w; }
            int fillC = chosen ? alpha(accent, .13f * fade) : alpha(INK, .045f * h * fade);
            paint.fadingPanel(graphics, chipBox.x, chipBox.y, chipBox.w, chipBox.h, 10, fillC, chosen ? alpha(accent, .30f * fade) : 0, 255);
            int tint = chosen ? mix(accent, 0xFFFFFFFF, .25f) : mix(MUTED, INK, h);
            if (PROFILE.equals(node)) drawHead(x + 12, stripY + 9, 16, fade);
            else drawModuleIcon(nodeIcon(node), x + 12, stripY + 9, 16, alpha(tint, fade));
            if (!compact || chosen) text(node, x + 36, stripY + 10, 12, alpha(chosen ? INK : mix(MUTED, INK, h), fade), chosen);
            if (live && !chosen) tap(chipBox, () -> openPage(node), null);
            x += w + gap;
        }
        // The underline glides between tabs (a 2 px fill, so moving it costs nothing).
        if (selectedX >= 0) {
            float ux = (float) glide("orbit-tab-line-x", selectedX + 10, 20);
            float uw = (float) glide("orbit-tab-line-w", selectedW - 20, 20);
            fill(Math.round(ux), stripY + chipH + 5, Math.max(4, Math.round(uw)), 2, alpha(accent, fade));
        }
        return stripY + chipH;
    }

    /** A left-pointing chevron, one antialiased round-capped stroke (10 × 16 units). */
    private void drawChevron(int x, int y, int color) {
        vector("chevron", x, y, 10, 16, color, pixelsPerUnit(), pen -> {
            pen.setStroke(new java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            var path = new java.awt.geom.Path2D.Float();
            path.moveTo(7.5f, 2f);
            path.lineTo(2.5f, 8f);
            path.lineTo(7.5f, 14f);
            pen.draw(path);
        });
    }

    private List<KothCatalog.Entry> pageModules() {
        String query = pageSearch.strip().toLowerCase(Locale.ROOT);
        boolean everything = SEARCH.equals(shownPage) || SEARCH.equals(page);
        String category = page != null ? page : shownPage;
        List<KothCatalog.Entry> found = new ArrayList<>();
        List<KothCatalog.Entry> loose = new ArrayList<>();
        for (var item : catalog.modules()) {
            if (!everything && !item.category().equals(category)) continue;
            if (filterMode == 1 && !enabled(item.name())) continue;
            if (filterMode == 2 && !favorite(item.name())) continue;
            if (query.isEmpty()) { found.add(item); continue; }
            String name = KothCatalog.displayName(item.name()).toLowerCase(Locale.ROOT);
            if (name.contains(query) || item.name().toLowerCase(Locale.ROOT).contains(query)) found.add(item);
            else if (moduleDescription(item).toLowerCase(Locale.ROOT).contains(query)) loose.add(item);
        }
        if (query.isEmpty() && everything) {
            // Search before typing: what you opened last, then favorites, then what is on, then everything else.
            var recent = settings.preferences.recentModules;
            found.sort(java.util.Comparator.comparingInt((KothCatalog.Entry item) -> {
                int opened = recent.indexOf(item.name());
                if (opened >= 0) return opened;
                return favorite(item.name()) ? 100 : enabled(item.name()) ? 200 : 300;
            }));
        }
        if (!query.isEmpty()) {
            // Names that start with the query first, then other name matches, then description matches.
            found.sort(java.util.Comparator.comparingInt((KothCatalog.Entry item) -> KothCatalog.displayName(item.name()).toLowerCase(Locale.ROOT).startsWith(query) ? 0 : 1));
            found.addAll(loose);
        }
        return found;
    }

    private void drawModulesBody(Box body, float fade, boolean live) {
        float panel = (float) easeOut(panelBlend);
        int panelW = Math.min(440, Math.max(340, body.w * 2 / 5));
        int gridW = body.w - Math.round((panelW + 18) * panel);
        drawGrid(new Box(body.x, body.y, gridW, body.h), pageModules(), fade, live);
        if (shownModule != null && panel > .01f) {
            drawSettingsPanel(new Box(body.right() - panelW, body.y, panelW, body.h), shownModule, fade * panel, panel, live && openModule != null);
        }
    }

    private void drawGrid(Box area, List<KothCatalog.Entry> items, float fade, boolean live) {
        int cols = Math.max(1, (area.w + CARD_GAP) / (CARD_MIN_W + CARD_GAP));
        int cardW = (area.w - CARD_GAP * (cols - 1)) / cols;
        int rows = (items.size() + cols - 1) / cols;
        int content = rows * (CARD_H + CARD_GAP) - CARD_GAP;
        gridMax = Math.max(0, content - area.h);
        gridItems = items;
        gridCols = cols;
        gridViewH = area.h;
        if (cardFocus >= items.size()) cardFocus = items.size() - 1;
        if (revealModule != null) {
            // A module opened from elsewhere: bring its card to the middle of the view.
            for (int i = 0; i < items.size(); i++) {
                if (!items.get(i).name().equals(revealModule)) continue;
                gridScroll = i / cols * (CARD_H + CARD_GAP) - (area.h - CARD_H) / 2;
                if (keyboardNav) cardFocus = i;
                break;
            }
            revealModule = null;
        }
        gridScroll = Math.clamp(gridScroll, 0, gridMax);
        if (live) {
            scrollers.add(new Scroll(area, delta -> gridScroll = Math.clamp(gridScroll + delta, 0, gridMax),
                delta -> delta < 0 ? gridScroll > 0 : gridScroll < gridMax));
        }
        if (items.isEmpty()) {
            String empty = filterMode == 1 ? "Nothing on here yet" : filterMode == 2 ? "No favorites here yet" : "No modules match";
            String help = filterMode == 2 ? "Middle-click a card to favorite it." : filterMode == 1 ? "Click a card to turn its module on." : "Try another word or clear the search.";
            int cy = area.y + area.h / 3;
            text(empty, area.x + (area.w - textWidth(empty, 16, true)) / 2, cy, 16, alpha(INK, fade), true);
            text(help, area.x + (area.w - textWidth(help, 12, false)) / 2, cy + 28, 12, alpha(MUTED, fade), false);
            return;
        }
        clip(new Box(area.x - 4, area.y - 4, area.w + 8, area.h + 8));
        int scroll = (int) Math.round(gridScrollShown);
        for (int i = 0; i < items.size(); i++) {
            var item = items.get(i);
            int row = i / cols, col = i % cols;
            // Layout slots glide when the grid reflows (settings panel opening, filters); scrolling moves them directly.
            float lx = (float) glide("orbit-card-x:" + item.name(), col * (cardW + CARD_GAP), 18);
            float ly = (float) glide("orbit-card-y:" + item.name(), row * (CARD_H + CARD_GAP), 18);
            int y = area.y + Math.round(ly) - scroll;
            if (y + CARD_H < area.y - 4 || y > area.bottom() + 4) continue;
            float enter = 1;
            if (settings.preferences.motion) {
                double ms = (frameTime - pageOpenedAt) / 1_000_000.0 - Math.min(i, 16) * 18.0;
                enter = (float) easeOut(Math.clamp(ms / 280.0, 0, 1));
            }
            if (enter <= .01f) continue;
            // Cards cut by the top or bottom of the view fade with how much of them is hidden, so the edge reads soft.
            float edge = 1;
            if (gridMax > 0) {
                float shownBelow = Math.clamp((area.bottom() - y) / (float) CARD_H, 0, 1);
                float shownAbove = Math.clamp((y + CARD_H - area.y) / (float) CARD_H, 0, 1);
                edge = shownBelow * shownBelow * shownAbove * shownAbove;
                if (edge <= .01f) continue;
            }
            drawModuleCard(item, new Box(area.x + Math.round(lx), y + Math.round(10 * (1 - enter)), cardW, CARD_H), fade * enter * edge, live,
                keyboardNav && i == cardFocus);
        }
        unclip();
        if (gridMax > 0) {
            int track = area.h;
            int length = Math.max(28, track * area.h / content);
            int ty = area.y + (int) ((track - length) * (gridScrollShown / gridMax));
            paint.fadingPanel(graphics, area.right() + 6, ty, 3, length, 1, alpha(INK, .16f * fade), 0, 255);
        }
    }

    private void drawModuleCard(KothCatalog.Entry item, Box box, float fade, boolean live, boolean focused) {
        String name = item.name();
        boolean on = enabled(name);
        boolean implemented = KothRuntimeModules.implemented(name);
        boolean over = live && !keyboardNav && box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        boolean picked = openModule != null && openModule.name().equals(name);
        float h = (float) ease(rowHover, "orbit-card:" + name, over || focused ? 1 : 0, 20);
        float lit = (float) ease(rowHover, "orbit-on:" + name, on ? 1 : 0, 18);

        var pose = graphics.getMatrices();
        boolean pressed = name.equals(pressedCard) && frameTime - pressedAt < 200_000_000L && settings.preferences.motion;
        pose.pushMatrix();
        try {
            if (pressed) {
                // A short press dip, then back: the card answers the click physically.
                float t = (frameTime - pressedAt) / 200_000_000f;
                float s = 1 - .022f * (float) Math.sin(Math.PI * t);
                pose.translate(box.x + box.w / 2f, box.y + box.h / 2f);
                pose.scale(s, s);
                pose.translate(-(box.x + box.w / 2f), -(box.y + box.h / 2f));
            }
            // Hover lifts the card a hair; with the brighter rim it reads as picked up, not just recoloured.
            if (settings.preferences.motion && h > .01f) pose.translate(0, -2f * h);
            int fillC = blend(blend(ROW_FILL, ROW_HOVER, h), alpha(accent, (ROW_FILL >>> 24) / 255f), .07f * lit);
            int rim = picked || focused ? alpha(accent, focused ? .9f : .75f) : blend(alpha(INK, .06f + .07f * h), alpha(accent, .42f), lit);
            // Keyboard focus: a second ring just outside the card, so it reads apart from "on" and "open".
            if (focused) paint.fadingPanel(graphics, box.x - 4, box.y - 4, box.w + 8, box.h + 8, 16, 0, alpha(accent, .32f * fade), 255);
            paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 13, fade(fillC, fade), fade(rim, fade), 255);

            int bx = box.x + 16, by = box.y + 16;
            paint.fadingPanel(graphics, bx, by, 40, 40, 12, fade(blend(alpha(INK, .05f), alpha(accent, .20f), lit), fade), 0, 255);
            drawBadgeMark(item, bx, by, 40, alpha(mix(MUTED, mix(accent, 0xFFFFFFFF, .25f), Math.max(lit, h * .5f)), fade));

            int nx = bx + 54;
            int textRight = box.right() - 44;
            String title = KothCatalog.displayName(name);
            String shown = fit(title, textRight - nx, 14, true);
            text(shown, nx, box.y + 15, 14, alpha(INK, fade), true);
            if (favorite(name)) text("★", nx + textWidth(shown, 14, true) + 6, box.y + 16, 11, alpha(accent, fade), false);

            var lines = describe(item, textRight - nx + 30);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                String line = lines.get(i);
                if (i == 1 && lines.size() > 2) line = fit(line + "…", box.right() - 16 - nx, 11, false);
                text(line, nx, box.y + 36 + i * 15, 11, alpha(MUTED, fade), false);
            }

            int fy = box.bottom() - 26;
            StringBuilder meta = new StringBuilder();
            if (KothRuntimeModules.hasModuleKey(name) && KothRuntimeModules.moduleKeyCode(name) > 0) meta.append("Key ").append(KothRuntimeModules.moduleKey(name));
            int settingsCount = (int) item.settings().stream().filter(option -> showsSetting(name, option)).count();
            if (settingsCount > 0) { if (!meta.isEmpty()) meta.append("   ·   "); meta.append(settingsCount).append(settingsCount == 1 ? " setting" : " settings"); }
            if (!implemented) { if (!meta.isEmpty()) meta.append("   ·   "); meta.append("Settings only"); }
            text(fit(meta.toString(), box.right() - 120 - nx, 10, false), nx, fy + 4, 10, alpha(mix(MUTED, 0xFF000000, .15f), fade), false);
            int level = KothBlatancy.score(name).level();
            if (level >= 4) {
                String risk = "Risk " + level;
                int rw = textWidth(risk, 10, true);
                int rx = box.right() - 16 - (implemented ? 46 : 0) - rw - 10;
                text(risk, rx, fy + 4, 10, alpha(KothBlatancy.color(level), fade), true);
            }

            // Settings affordance, top right: brighter on hover.
            Box gear = new Box(box.right() - 34, box.y + 12, 22, 22);
            boolean overGear = over && gear.has(mouseX, mouseY);
            drawModuleIcon(6, gear.x + 4, gear.y + 4, 14, alpha(overGear || picked ? INK : MUTED, fade * (.16f + .84f * Math.max(h, picked ? 1 : 0))));

            Runnable openSettings = () -> openSettings(item);
            Runnable toggle = () -> { press(name); if (implemented) toggleModule(name, enabled(name)); else openSettings(item); };
            Runnable star = () -> {
                var state = state(name);
                state.favorite = !state.favorite;
                KothUiSounds.keyLatch();
            };
            if (live) tap(box, toggle, openSettings, star);
            if (implemented) orbitSwitch(new Box(box.right() - 16 - 36, fy, 36, 20), "orbit-sw:" + name, on, fade, live, toggle);
            if (live) tap(gear, openSettings, openSettings);
            if (over) frameHoveredModule = name;
        } finally {
            pose.popMatrix();
        }
    }

    private void press(String name) {
        pressedCard = name;
        pressedAt = System.nanoTime();
    }

    /**
     * The mark inside a module's badge: its own icon when it has one, otherwise a two-letter monogram, so a category
     * of modules is not a wall of the same symbol.
     */
    private void drawBadgeMark(KothCatalog.Entry item, int x, int y, int size, int color) {
        int icon = moduleIcon(item);
        if (icon != categoryIcon(item.category())) {
            int s = size / 2;
            drawModuleIcon(icon, x + (size - s) / 2, y + (size - s) / 2, s, color);
            return;
        }
        String mark = monograms.computeIfAbsent(item.name(), KothOrbitGui::monogram);
        int textSize = size >= 44 ? 15 : 14;
        text(mark, x + (size - textWidth(mark, textSize, true)) / 2, y + (size - textSize - 2) / 2, textSize, color, true);
    }

    /** "Kill Aura" and "KillAura" give KA; a single plain word gives its first two letters, like "Ve". */
    private static String monogram(String name) {
        String display = KothCatalog.displayName(name).strip();
        if (display.isEmpty()) return "?";
        String[] words = display.split("[\\s_\\-]+");
        StringBuilder mark = new StringBuilder();
        if (words.length >= 2) {
            for (String word : words) {
                if (!word.isEmpty() && mark.length() < 2 && Character.isLetterOrDigit(word.charAt(0))) mark.append(Character.toUpperCase(word.charAt(0)));
            }
        } else {
            String word = words.length == 0 ? display : words[0];
            mark.append(Character.toUpperCase(word.charAt(0)));
            for (int i = 1; i < word.length() && mark.length() < 2; i++) {
                if (Character.isUpperCase(word.charAt(i)) || Character.isDigit(word.charAt(i))) mark.append(word.charAt(i));
            }
            if (mark.length() < 2 && word.length() > 1) mark.append(Character.toLowerCase(word.charAt(1)));
        }
        return mark.isEmpty() ? display.substring(0, 1).toUpperCase(Locale.ROOT) : mark.toString();
    }

    private List<String> describe(KothCatalog.Entry item, int width) {
        return descriptions.computeIfAbsent(item.name() + "@" + width, ignored -> wrap(KothCatalog.displayDescription(cardDescription(item)), width));
    }

    /**
     * The module's description; a module with only the generic "Configure X." says what it lets you set instead,
     * by the names of its settings, which is more use on a card than repeating its name.
     */
    private String cardDescription(KothCatalog.Entry item) {
        String description = moduleDescription(item);
        if (!description.equals("Configure " + KothCatalog.displayName(item.name()) + ".")) return description;
        var names = new ArrayList<String>();
        for (var option : item.settings()) {
            if (option.isEmpty() || !showsSetting(item.name(), option)) continue;
            String label = label(option);
            if (!label.isBlank() && !names.contains(label)) names.add(label);
        }
        if (names.isEmpty()) return description;
        if (names.size() == 1) return names.getFirst() + ".";
        if (names.size() <= 3) return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.getLast() + ".";
        return String.join(", ", names.subList(0, 3)) + " and " + (names.size() - 3) + " more.";
    }

    /** Toggle switch that fades with its card (the shared switches draw at full strength). */
    private void orbitSwitch(Box box, String key, boolean on, float fade, boolean live, Runnable toggle) {
        float t = (float) glide(key, on ? 1 : 0, 22);
        int radius = settings.preferences.classicSwitch ? 4 : box.h / 2;
        paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, radius, alpha(mix(0x24FFFFFF, accent, t), (.24f + .76f * t) * fade),
            alpha(INK, .14f * (1 - t) * fade), 255);
        int knob = box.h - 6;
        // The knob stretches as it travels and settles round at either end.
        int stretch = settings.preferences.motion ? Math.round(5 * (float) Math.sin(Math.PI * Math.clamp(t, 0, 1))) : 0;
        int knobW = knob + stretch;
        int kx = box.x + 3 + Math.round((box.w - knobW - 6) * t);
        paint.fadingPanel(graphics, kx, box.y + 3, knobW, knob, settings.preferences.classicSwitch ? 2 : knob / 2,
            alpha(on ? 0xFFFFFFFF : mix(MUTED, INK, .4f), fade), 0, 255);
        if (live) tap(box, toggle, null);
    }

    /** Like {@code mix}, but the alpha moves too (KothPaint.mix always returns an opaque colour). */
    private static int blend(int a, int b, float amount) {
        float t = Math.clamp(amount, 0, 1);
        int from = a >>> 24, to = b >>> 24;
        return (mix(a, b, t) & 0xFFFFFF) | Math.round(from + (to - from) * t) << 24;
    }

    private static int fade(int color, float amount) {
        return alpha(color, (color >>> 24) / 255f * amount);
    }

    /** Draws the shared settings drawer {@link #DRAWER_SCALE} times larger, with the mouse and hit boxes mapped. */
    private void drawScaledDrawer(KothCatalog.Entry item, Box local, int scroll) {
        drawerOx = local.x;
        drawerOy = local.y;
        int savedX = mouseX, savedY = mouseY;
        Box savedClip = hitClip;
        int hitsFrom = hits.size(), scrollersFrom = scrollers.size();
        mouseX = (int) Math.floor(toDrawerX(mouseX));
        mouseY = (int) Math.floor(toDrawerY(mouseY));
        hitClip = savedClip == null ? null : toDrawer(savedClip);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(drawerOx, drawerOy);
            pose.scale(DRAWER_SCALE, DRAWER_SCALE);
            pose.translate(-drawerOx, -drawerOy);
            drawInlineDrawer(COLUMN, item, new Box(local.x, local.y - scroll, local.w, local.h), null);
        } finally {
            pose.popMatrix();
            mouseX = savedX;
            mouseY = savedY;
            hitClip = savedClip;
        }
        for (int i = hitsFrom; i < hits.size(); i++) {
            Hit hit = hits.get(i);
            Hit mapped = new Hit(toPage(hit.area), hit.left, hit.right, hit.middle);
            hits.set(i, mapped);
            drawerHits.add(mapped);
        }
        for (int i = scrollersFrom; i < scrollers.size(); i++) {
            Scroll scroll2 = scrollers.get(i);
            scrollers.set(i, new Scroll(toPage(scroll2.area), scroll2.move, scroll2.canMove));
        }
    }

    /** The Orbit panel frames the drawer already: no second tray inside it. */
    @Override protected boolean drawerTray() { return false; }

    /** Orbit switches read by their fill alone: the halo smudged the dark panel around them. */
    @Override protected boolean switchGlow() { return false; }

    private double toDrawerX(double x) { return drawerOx + (x - drawerOx) / DRAWER_SCALE; }
    private double toDrawerY(double y) { return drawerOy + (y - drawerOy) / DRAWER_SCALE; }

    /** A box in the drawer's units as it sits on the page. */
    private Box toPage(Box box) {
        int x1 = (int) Math.floor(drawerOx + (box.x - drawerOx) * DRAWER_SCALE);
        int y1 = (int) Math.floor(drawerOy + (box.y - drawerOy) * DRAWER_SCALE);
        int x2 = (int) Math.ceil(drawerOx + (box.right() - drawerOx) * DRAWER_SCALE);
        int y2 = (int) Math.ceil(drawerOy + (box.bottom() - drawerOy) * DRAWER_SCALE);
        return new Box(x1, y1, x2 - x1, y2 - y1);
    }

    /** A page box in the drawer's units. */
    private Box toDrawer(Box box) {
        int x1 = (int) Math.floor(toDrawerX(box.x)), y1 = (int) Math.floor(toDrawerY(box.y));
        int x2 = (int) Math.ceil(toDrawerX(box.right())), y2 = (int) Math.ceil(toDrawerY(box.bottom()));
        return new Box(x1, y1, x2 - x1, y2 - y1);
    }

    // =====================================================================================================
    // Settings panel
    // =====================================================================================================

    private void drawSettingsPanel(Box area, KothCatalog.Entry item, float fade, float slide, boolean live) {
        int hitsBefore = hits.size(), scrollersBefore = scrollers.size();
        Box panel = new Box(area.x + Math.round(30 * (1 - slide)), area.y, area.w, area.h);
        paint.fadingPanel(graphics, panel.x, panel.y, panel.w, panel.h, 16, fade(PANEL_FILL | 0xFF000000, .97f * fade),
            alpha(INK, .08f * fade), 255);
        String name = item.name();
        boolean implemented = KothRuntimeModules.implemented(name);
        boolean on = enabled(name);

        int x = panel.x + 20, y = panel.y + 20;
        paint.fadingPanel(graphics, x, y, 44, 44, 13, alpha(accent, (on ? .22f : .10f) * fade), 0, 255);
        drawBadgeMark(item, x, y, 44, alpha(mix(accent, 0xFFFFFFFF, .25f), fade));
        int textX = x + 58, textRight = panel.right() - 20 - (implemented ? 54 : 0) - 30;
        text(fit(KothCatalog.displayName(name), textRight - textX, 20, true), textX, y, 20, alpha(INK, fade), true);
        var score = KothBlatancy.score(name);
        String sub = item.category() + "  ·  " + score.label() + " " + score.level() + "/10";
        text(fit(sub, textRight - textX, 12, false), textX, y + 27, 12, alpha(score.level() >= 4 ? KothBlatancy.color(score.level()) : MUTED, fade), false);

        Box close = new Box(panel.right() - 42, y + 8, 28, 28);
        boolean overClose = live && close.has(mouseX, mouseY);
        if (overClose) paint.fadingPanel(graphics, close.x, close.y, close.w, close.h, 14, alpha(INK, .07f * fade), 0, 255);
        text("×", close.x + 9, close.y + 4, 16, alpha(overClose ? INK : MUTED, fade), false);
        if (live) tap(close, () -> { openModule = null; KothUiSounds.panelClose(); }, null);
        if (implemented) orbitSwitch(new Box(close.x - 50, y + 12, 40, 22), "orbit-panel-sw:" + name, on, fade, live,
            () -> toggleModule(name, enabled(name)));

        y += 60;
        // Wrapped at the 11 px measure, scaled for the 12 px text drawn here.
        var lines = describe(item, (panel.w - 40) * 11 / 12);
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            text(lines.get(i), x, y + i * 18, 12, alpha(mix(MUTED, INK, .15f), fade), false);
        }
        y += Math.min(3, lines.size()) * 18 + 14;
        fill(x, y, panel.w - 40, 1, alpha(INK, .06f * fade));
        y += 10;

        int footer = 50;
        Box view = new Box(panel.x + 10, y, panel.w - 20, panel.bottom() - footer - y);
        // The shared settings rows draw at full strength, so they come in once the panel has nearly arrived.
        if (slide > .82f && fade > .6f && view.h > 20) {
            if (!name.equals(drawerShownFor)) {
                drawerShownFor = name;
                settingsOpened.put(name, System.nanoTime());
            }
            int localW = Math.round(view.w / DRAWER_SCALE);
            int localContent = measureInlineDrawer(item, localW);
            int content = Math.round(localContent * DRAWER_SCALE);
            panelMax = Math.max(0, content - view.h);
            panelScroll = Math.clamp(panelScroll, 0, panelMax);
            if (live) {
                scrollers.add(new Scroll(view, delta -> panelScroll = Math.clamp(panelScroll + delta, 0, panelMax),
                    delta -> delta < 0 ? panelScroll > 0 : panelScroll < panelMax));
            }
            clip(view);
            drawScaledDrawer(item, new Box(view.x, view.y, localW, localContent), (int) Math.round(panelScrollShown / DRAWER_SCALE));
            unclip();
            // Rows running under the top or bottom of the view fade into the panel instead of being cut off.
            int panelColor = fade(PANEL_FILL | 0xFF000000, .97f * fade);
            int clear = panelColor & 0xFFFFFF;
            if (panelScrollShown > .5) gradient(view.x, view.y, view.w, 22, panelColor, clear);
            if (panelScrollShown < panelMax - .5) gradient(view.x, view.bottom() - 30, view.w, 30, clear, panelColor);
            if (panelMax > 0) {
                int length = Math.max(28, view.h * view.h / content);
                int ty = view.y + (int) ((view.h - length) * (panelScrollShown / panelMax));
                paint.fadingPanel(graphics, panel.right() - 7, ty, 3, length, 1, alpha(INK, .16f * fade), 0, 255);
            }
        }

        fill(x, panel.bottom() - footer, panel.w - 40, 1, alpha(INK, .05f * fade));
        String tip = hoveredSettingText != null && !hoveredSettingText.isBlank() ? hoveredSettingText
            : "Hover a setting to read what it does.";
        var tipLines = wrap(tip, panel.w - 40);
        for (int i = 0; i < Math.min(2, tipLines.size()); i++) {
            String line = i == 1 && tipLines.size() > 2 ? fit(tipLines.get(i) + "…", panel.w - 40, 11, false) : tipLines.get(i);
            text(line, x, panel.bottom() - footer + 11 + i * 15, 11, alpha(hoveredSettingText != null ? INK : MUTED, .85f * fade), false);
        }
        if (!live) {
            hits.subList(hitsBefore, hits.size()).clear();
            scrollers.subList(scrollersBefore, scrollers.size()).clear();
        }
    }

    // =====================================================================================================
    // Profile and Configs
    // =====================================================================================================

    private void drawProfile(Box area, float fade, boolean live) {
        var player = client.player;
        int idW = Math.min(380, area.w / 3);
        int head = 120;
        // The identity card is as tall as what it holds, not the whole page.
        Box id = new Box(area.x, area.y, idW, Math.min(area.h, 48 + head + 26 + 36 + (sessionLength().isEmpty() ? 20 : 40) + 40 + 56));
        paint.fadingPanel(graphics, id.x, id.y, id.w, id.h, 16, fade(ROW_FILL, fade), alpha(INK, .06f * fade), 255);
        int cx = id.x + id.w / 2;
        paint.softGlow(graphics, cx, id.y + 48 + head / 2 + 14, head + 70, 0xFF000000, Math.round(160 * fade));
        drawHead(cx - head / 2, id.y + 48, head, fade);
        String who = client.getSession().getUsername();
        int ny = id.y + 48 + head + 26;
        text(who, cx - textWidth(who, 24, true) / 2, ny, 24, alpha(INK, fade), true);
        String where = player == null ? "In the menus" : serverLabel();
        text(where, cx - textWidth(where, 12, false) / 2, ny + 36, 12, alpha(MUTED, fade), false);
        String session = sessionLength();
        if (!session.isEmpty()) {
            String line = "Playing for " + session;
            text(line, cx - textWidth(line, 12, false) / 2, ny + 56, 12, alpha(MUTED, fade), false);
        }
        int setupW = 164;
        pill(new Box(cx - setupW / 2, id.bottom() - 22 - 38, setupW, 38), "Run setup again", false, fade, live,
            () -> client.setScreen(new dev.koth.ui.menu.KothSetupWizard(this)));
        drawRecent(new Box(id.x, id.bottom() + 26, id.w, area.bottom() - id.bottom() - 26), fade, live);

        int sx = id.right() + 36, sw = area.right() - sx;
        int colW = sw >= 760 ? (sw - 40) / 2 : sw;
        List<String[]> game = new ArrayList<>();
        if (player != null) {
            game.add(new String[]{"Server", serverLabel()});
            int ping = ping();
            if (ping >= 0) game.add(new String[]{"Ping", ping + " ms"});
            game.add(new String[]{"World", dimension()});
            var pos = player.getBlockPos();
            game.add(new String[]{"Position", pos.getX() + "   " + pos.getY() + "   " + pos.getZ()});
            game.add(new String[]{"Health", Math.round(player.getHealth()) + " / " + Math.round(player.getMaxHealth())});
        } else {
            game.add(new String[]{"World", "Not in a world"});
        }
        game.add(new String[]{"FPS", Integer.toString(client.getCurrentFps())});
        game.add(new String[]{"Minecraft", MINECRAFT_VERSION});

        List<String[]> koth = new ArrayList<>();
        koth.add(new String[]{"Version", KOTH_VERSION});
        koth.add(new String[]{"Active modules", activeTotal + " of " + catalog.modules().size()});
        koth.add(new String[]{"Riskiest active", riskiest.isEmpty() ? "None" : riskiest});
        long favorites = settings.preferences.modules.values().stream().filter(state -> state.favorite).count();
        koth.add(new String[]{"Favorites", Long.toString(favorites)});
        String loaded = settings.preferences.loadedConfig;
        koth.add(new String[]{"Config", loaded == null ? "None loaded" : loaded});
        var theme = catalog.themes().get(settings.preferences.dashboardTheme);
        String themeName = theme == null || theme.isEmpty() ? "Custom" : theme.getFirst().getAsString();
        if (themeName.startsWith("KOTH ")) themeName = themeName.substring(5);
        koth.add(new String[]{"Theme", themeName});
        koth.add(new String[]{"Main GUI", settings.preferences.guiStyle});

        if (colW == sw) {
            int y = specSheet("Game", game, sx, area.y, colW, fade);
            y = specSheet("KOTH", koth, sx, y + 26, colW, fade);
            drawActive(new Box(sx, y + 34, colW, area.bottom() - y - 34), fade, live);
        } else {
            int y = specSheet("Game", game, sx, area.y, colW, fade);
            specSheet("KOTH", koth, sx + colW + 40, area.y, colW, fade);
            drawActive(new Box(sx, y + 34, colW, area.bottom() - y - 34), fade, live);
        }
    }

    /** Every module that is on, riskiest first, each with its own switch: the loadout at a glance. */
    private void drawActive(Box area, float fade, boolean live) {
        if (area.h < 34 + 40) return;
        text("Active now", area.x, area.y + 4, 15, alpha(INK, fade), true);
        String total = Integer.toString(activeList.size());
        text(total, area.x + textWidth("Active now", 15, true) + 10, area.y + 7, 12, alpha(MUTED, fade), false);
        int y = area.y + 34;
        if (activeList.isEmpty()) {
            fill(area.x, y, area.w, 1, alpha(INK, .06f * fade));
            text("Nothing is on. Turn modules on from any category.", area.x, y + 13, 12, alpha(MUTED, fade), false);
            return;
        }
        int fits = Math.max(1, (area.bottom() - y) / 40);
        int shown = activeList.size() > fits ? fits - 1 : activeList.size();
        for (int i = 0; i < shown; i++) {
            var item = activeList.get(i);
            String name = item.name();
            Box row = new Box(area.x, y, area.w, 40);
            boolean over = live && row.has(mouseX, mouseY);
            float h = (float) ease(rowHover, "orbit-active:" + name, over ? 1 : 0, 20);
            fill(area.x, y, area.w, 1, alpha(INK, .06f * fade));
            if (h > .01f) paint.fadingPanel(graphics, row.x - 8, row.y + 3, row.w + 16, row.h - 5, 9, alpha(INK, .045f * h * fade), 0, 255);
            int level = KothBlatancy.score(name).level();
            String right = item.category() + (level >= 4 ? "  ·  Risk " + level : "");
            int switchW = KothRuntimeModules.implemented(name) ? 36 + 14 : 0;
            int rightW = textWidth(right, 11, false);
            text(fit(KothCatalog.displayName(name), row.w - rightW - switchW - 24, 13, true), row.x, row.y + 12, 13, alpha(mix(MUTED, INK, .8f + .2f * h), fade), true);
            text(right, row.right() - switchW - rightW, row.y + 13, 11, alpha(level >= 4 ? KothBlatancy.color(level) : MUTED, fade), false);
            if (live) tap(row, () -> showModule(item), null);
            if (switchW > 0) orbitSwitch(new Box(row.right() - 36, row.y + 10, 36, 20), "orbit-active-sw:" + name, true, fade, live,
                () -> { toggleModule(name, enabled(name)); countsAt = 0; });
            y += 40;
        }
        fill(area.x, y, area.w, 1, alpha(INK, .06f * fade));
        if (shown < activeList.size()) {
            int more = activeList.size() - shown;
            text("and " + more + " more", area.x, y + 13, 12, alpha(MUTED, fade), false);
        }
    }

    /** The modules whose settings were opened last, newest first: one click goes back to each. */
    private void drawRecent(Box area, float fade, boolean live) {
        if (area.h < 34 + 40) return;
        List<KothCatalog.Entry> recent = new ArrayList<>();
        for (String name : settings.preferences.recentModules) {
            if (recent.size() >= 6) break;
            catalog.modules().stream().filter(entry -> entry.name().equals(name)).findFirst().ifPresent(recent::add);
        }
        text("Recently opened", area.x, area.y + 4, 15, alpha(INK, fade), true);
        int y = area.y + 34;
        if (recent.isEmpty()) {
            fill(area.x, y, area.w, 1, alpha(INK, .06f * fade));
            text("Modules you open settings for show up here.", area.x, y + 13, 12, alpha(MUTED, fade), false);
            return;
        }
        for (var item : recent) {
            if (y + 40 > area.bottom()) break;
            Box row = new Box(area.x, y, area.w, 40);
            boolean over = live && row.has(mouseX, mouseY);
            float h = (float) ease(rowHover, "orbit-recent:" + item.name(), over ? 1 : 0, 20);
            fill(area.x, y, area.w, 1, alpha(INK, .06f * fade));
            if (h > .01f) paint.fadingPanel(graphics, row.x - 8, row.y + 3, row.w + 16, row.h - 5, 9, alpha(INK, .045f * h * fade), 0, 255);
            boolean on = enabled(item.name());
            // A small dot says whether it is on, without another switch to read.
            paint.fadingPanel(graphics, row.x + 2, row.y + 17, 7, 7, 4, alpha(on ? accent : INK, (on ? 1 : .18f) * fade), 0, 255);
            String category = item.category();
            int catW = textWidth(category, 11, false);
            text(fit(KothCatalog.displayName(item.name()), row.w - catW - 40, 13, true), row.x + 20, row.y + 12, 13, alpha(mix(MUTED, INK, .7f + .3f * h), fade), true);
            text(category, row.right() - catW, row.y + 13, 11, alpha(MUTED, fade), false);
            if (live) tap(row, () -> showModule(item), null);
            y += 40;
        }
        fill(area.x, y, area.w, 1, alpha(INK, .06f * fade));
    }

    /** A heading and label/value rows divided by hairlines; returns the y under the last row. */
    private int specSheet(String heading, List<String[]> rows, int x, int y, int w, float fade) {
        text(heading, x, y + 4, 15, alpha(INK, fade), true);
        y += 34;
        for (String[] row : rows) {
            fill(x, y, w, 1, alpha(INK, .06f * fade));
            text(row[0], x, y + 12, 12, alpha(MUTED, fade), false);
            String value = fit(row[1], w - textWidth(row[0], 12, false) - 24, 13, true);
            text(value, x + w - textWidth(value, 13, true), y + 11, 13, alpha(INK, fade), true);
            y += 40;
        }
        fill(x, y, w, 1, alpha(INK, .06f * fade));
        return y;
    }

    private void drawConfigs(Box area, float fade, boolean live) {
        int w = Math.min(820, area.w);
        int x = area.x + (area.w - w) / 2;
        int y = area.y;
        Box name = new Box(x, y, w - 160, 42);
        boolean focused = edit != null && "orbit-new-config".equals(edit.id);
        paint.fadingPanel(graphics, name.x, name.y, name.w, name.h, 12, alpha(CHROME | 0xFF000000, .9f * fade),
            alpha(focused ? accent : INK, (focused ? .55f : .09f) * fade), 255);
        orbitField("orbit-new-config", new Box(name.x + 14, name.y, name.w - 28, name.h), newConfig, "Name a new config", next -> newConfig = next,
            this::createConfig, fade, live);
        pill(new Box(name.right() + 12, y, 148, 42), "Save current", true, fade, live, this::createConfig);
        y += 64;

        var names = new ArrayList<>(settings.preferences.profiles.keySet());
        if (names.isEmpty()) {
            // Sits in the upper third of the empty space, under a quiet disc with the configs icon.
            String empty = "No saved configs yet";
            String help = "Name one above to save every module and setting you have now.";
            String also = "Load it later to put everything back the way it was.";
            int top = y + Math.max(28, (area.bottom() - y - 220) / 3);
            int cx = x + w / 2;
            paint.fadingPanel(graphics, cx - 36, top, 72, 72, 36, alpha(mix(CHROME | 0xFF000000, accent, .10f), .9f * fade),
                alpha(accent, .22f * fade), 255);
            drawModuleIcon(nodeIcon(CONFIGS), cx - 15, top + 21, 30, alpha(mix(accent, 0xFFFFFFFF, .25f), fade));
            text(empty, cx - textWidth(empty, 17, true) / 2, top + 98, 17, alpha(INK, fade), true);
            text(help, cx - textWidth(help, 12, false) / 2, top + 128, 12, alpha(MUTED, fade), false);
            text(also, cx - textWidth(also, 12, false) / 2, top + 148, 12, alpha(MUTED, .7f * fade), false);
            return;
        }
        String loaded = settings.preferences.loadedConfig;
        int rowH = 62;
        Box list = new Box(x, y, w, area.bottom() - y);
        int content = names.size() * (rowH + 10);
        int max = Math.max(0, content - list.h);
        gridScroll = Math.clamp(gridScroll, 0, max);
        if (live) scrollers.add(new Scroll(list, delta -> gridScroll = Math.clamp(gridScroll + delta, 0, max),
            delta -> delta < 0 ? gridScroll > 0 : gridScroll < max));
        clip(list);
        int scroll = (int) Math.round(gridScrollShown);
        for (int i = 0; i < names.size(); i++) {
            String config = names.get(i);
            Box row = new Box(x, y + i * (rowH + 10) - scroll, w, rowH);
            if (row.bottom() < list.y || row.y > list.bottom()) continue;
            boolean current = config.equals(loaded);
            boolean over = live && row.has(mouseX, mouseY);
            float h = (float) ease(rowHover, "orbit-config:" + config, over ? 1 : 0, 20);
            paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 13, fade(blend(ROW_FILL, ROW_HOVER, h), fade),
                current ? alpha(accent, .45f * fade) : alpha(INK, (.06f + .05f * h) * fade), 255);
            paint.fadingPanel(graphics, row.x + 14, row.y + 13, 36, 36, 11, alpha(current ? accent : INK, (current ? .18f : .05f) * fade), 0, 255);
            drawModuleIcon(12, row.x + 23, row.y + 22, 18, alpha(current ? mix(accent, 0xFFFFFFFF, .25f) : MUTED, fade));
            text(fit(config, row.w - 330, 14, true), row.x + 64, row.y + 13, 14, alpha(INK, fade), true);
            String detail = configDetail(settings.preferences.profiles.get(config));
            if (current) {
                String now = "Loaded now   ·   ";
                text(now, row.x + 64, row.y + 34, 11, alpha(accent, fade), false);
                text(fit(detail, row.w - 330 - textWidth(now, 11, false), 11, false), row.x + 64 + textWidth(now, 11, false), row.y + 34, 11, alpha(MUTED, fade), false);
            } else {
                text(fit(detail, row.w - 330, 11, false), row.x + 64, row.y + 34, 11, alpha(MUTED, fade), false);
            }
            Box load = new Box(row.right() - 14 - 104, row.y + 13, 104, 36);
            Box save = new Box(load.x - 10 - 118, row.y + 13, 118, 36);
            pill(save, "Overwrite", false, fade, live, () -> overwriteConfig(config));
            pill(load, current ? "Reload" : "Load", !current, fade, live, () -> loadConfig(config));
        }
        unclip();
    }

    /** What a saved config holds, in a line: how many modules it turns on and its theme. */
    private String configDetail(KothSettings.Profile profile) {
        if (profile == null) return "Saved config";
        long on;
        if (profile.runtimeModules() != null && !profile.runtimeModules().isEmpty()) {
            on = profile.runtimeModules().values().stream().filter(state -> state != null && Boolean.TRUE.equals(state.enabled())).count();
        } else if (profile.modules() != null) {
            on = profile.modules().values().stream().filter(state -> state != null && state.enabled).count();
        } else {
            on = 0;
        }
        String line = on + (on == 1 ? " module on" : " modules on");
        var theme = profile.theme() == null ? null : catalog.themes().get(profile.theme());
        if (theme != null && !theme.isEmpty()) line += "   ·   " + theme.getFirst().getAsString();
        return line;
    }

    /** A text field drawn on the caller's own surface: placeholder, typed text and a blinking caret, all fading with the page. */
    private void orbitField(String id, Box box, String value, String placeholder, Consumer<String> input, Runnable accept, float fade, boolean live) {
        boolean focused = focusedField(id, box);
        if (focused) { edit.action = input; edit.accept = accept; }
        String typed = focused ? edit.text : value;
        int size = 12, y = box.y + (box.h - 16) / 2;
        String shown = typed.isEmpty() ? placeholder : typed;
        // Long text keeps its end in view while typing.
        String visible = fit(shown, box.w - 6, size, false);
        if (focused && !typed.isEmpty() && textWidth(typed, size, false) > box.w - 6) {
            visible = typed;
            while (visible.length() > 1 && textWidth("…" + visible, size, false) > box.w - 6) visible = visible.substring(1);
            visible = "…" + visible;
        }
        text(visible, box.x, y, size, alpha(typed.isEmpty() ? MUTED : INK, fade), false);
        if (focused && (!settings.preferences.motion || (frameTime / 530_000_000L) % 2 == 0)) {
            int caret = box.x + (typed.isEmpty() ? 0 : textWidth(visible, size, false) - 2);
            fill(caret, y + 1, 1, 15, alpha(accent, fade));
        }
        if (live) tap(box, () -> edit = new Edit(id, box, typed, input, accept), null);
    }

    /** A rounded action button that fades with the page. */
    private void pill(Box box, String label, boolean primary, float fade, boolean live, Runnable action) {
        boolean over = live && box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float h = (float) ease(buttonHover, "orbit-pill:" + label + box.x + ":" + box.y, over ? 1 : 0, 22);
        int fillC = primary ? mix(accent, 0xFFFFFFFF, .10f * h) : alpha(INK, .05f + .05f * h);
        paint.fadingPanel(graphics, box.x, box.y, box.w, box.h, 11, fade(fillC, fade), primary ? 0 : alpha(INK, (.10f + .08f * h) * fade), 255);
        int color = primary ? onAccent() : mix(MUTED, INK, .5f + .5f * h);
        text(label, box.x + (box.w - textWidth(label, 12, true)) / 2, box.y + (box.h - 14) / 2, 12, alpha(color, fade), true);
        if (live) tap(box, action, null);
    }

    private void createConfig() {
        String name = newConfig.strip();
        if (name.isEmpty()) {
            edit = new Edit("orbit-new-config", null, newConfig, next -> newConfig = next, this::createConfig);
            KothUiSounds.reject();
            return;
        }
        try {
            settings.createConfig(name);
            settings.notices.add("config", "Saved config " + name, true);
            newConfig = "";
            edit = null;
            KothUiSounds.panelOpen();
        } catch (java.io.IOException | RuntimeException failed) {
            settings.notices.add("config", "Could not save " + name, false);
            KothUiSounds.reject();
        }
    }

    private void overwriteConfig(String name) {
        try {
            settings.overwriteConfig(name);
            settings.notices.add("config", "Saved over " + name, true);
            KothUiSounds.keyLatch();
        } catch (java.io.IOException | RuntimeException failed) {
            settings.notices.add("config", "Could not save " + name, false);
            KothUiSounds.reject();
        }
    }

    private void loadConfig(String name) {
        try {
            boolean ok = settings.loadConfig(name);
            int issues = settings.lastApplyProblems.size();
            settings.notices.add("config", !ok ? "Could not load " + name
                : issues == 0 ? "Config " + name + " loaded"
                : "Config " + name + " loaded, " + issues + (issues == 1 ? " module" : " modules") + " would not change", ok && issues == 0);
            countsAt = 0;
            KothUiSounds.panelOpen();
        } catch (java.io.IOException missing) {
            KothUiSounds.reject();
        }
    }

    // =====================================================================================================
    // Player and game facts
    // =====================================================================================================

    private static final String MINECRAFT_VERSION = modVersion("minecraft");
    private static final String KOTH_VERSION = modVersion("kothclient");

    private static String modVersion(String id) {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(id)
            .map(container -> container.getMetadata().getVersion().getFriendlyString()).orElse("Unknown");
    }

    private void drawHead(int x, int y, int size, float fade) {
        SkinTextures skin = null;
        if (client.player != null && client.getNetworkHandler() != null) {
            var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) skin = entry.getSkinTextures();
        }
        if (skin == null) {
            if (ownSkin == null) ownSkin = client.getSkinProvider().supplySkinTextures(client.getGameProfile(), true);
            skin = ownSkin.get();
        }
        if (skin == null) skin = net.minecraft.client.util.DefaultSkinHelper.getSteve();
        PlayerSkinDrawer.draw(graphics, skin, x, y, size, alpha(0xFFFFFFFF, fade));
    }

    private String serverLabel() {
        if (client.world == null) return "In the menus";
        if (client.isInSingleplayer()) return "Singleplayer";
        var server = client.getCurrentServerEntry();
        return server == null ? "Multiplayer" : server.address;
    }

    private int ping() {
        if (client.player == null || client.getNetworkHandler() == null || client.isInSingleplayer()) return -1;
        var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        return entry == null ? -1 : entry.getLatency();
    }

    private String dimension() {
        if (client.world == null) return "None";
        String path = client.world.getRegistryKey().getValue().getPath();
        return switch (path) {
            case "overworld" -> "Overworld";
            case "the_nether" -> "Nether";
            case "the_end" -> "The End";
            default -> path.isEmpty() ? path : Character.toUpperCase(path.charAt(0)) + path.substring(1).replace('_', ' ');
        };
    }

    private String sessionLength() {
        long joined = dev.koth.ui.menu.KothPauseOverlay.joinedAt;
        if (joined <= 0 || client.world == null) return "";
        long minutes = (System.currentTimeMillis() - joined) / 60_000;
        return minutes < 60 ? minutes + " min" : minutes / 60 + " h " + minutes % 60 + " min";
    }

    private void switchGui(String style) {
        settings.preferences.guiStyle = style;
        settings.save();
        KothUiSounds.whoosh();
        client.setScreen(style.equals("Dropdown")
            ? new KothDropdownGui(settings, catalog, parentScreen)
            : new KothDashboard(settings, catalog, parentScreen));
    }

    // =====================================================================================================
    // Popup (select settings)
    // =====================================================================================================

    private ColorPicker pickerShown;
    private Long pickerOpened;

    /**
     * The colour picker in Orbit's look: the same frame and shadow as Orbit's lists, as wide as the control it opened
     * from, with a larger plane, so it reads at the size of the settings panel around it.
     */
    @Override protected void drawColorPicker(ColorPicker picker) {
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        if (picker != pickerShown) { pickerShown = picker; pickerOpened = frameTime; }
        Box anchor = picker.anchor;
        int margin = 8, gap = 6, pad = 16;
        int w = Math.clamp(anchor.w, 280, 420);
        int planeH = Math.round(w * .38f), barH = 12, fieldH = 32;
        int h = pad + 26 + planeH + 14 + barH + (picker.transparency ? 12 + barH : 0) + 16 + fieldH + pad;
        int x = Math.clamp(anchor.x, margin, Math.max(margin, screenWidth - w - margin));
        int below = screenHeight - anchor.bottom() - margin - gap;
        boolean down = below >= h || below >= anchor.y - margin - gap;
        int y = Math.clamp(down ? anchor.bottom() + gap : anchor.y - gap - h, margin, Math.max(margin, screenHeight - h - margin));
        float open = (float) progress(pickerOpened, 170);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1f) pose.translate(0, (down ? -6 : 6) * (1 - open));
            paint.dialogShadow(graphics, x, y, w, h);
            paint.fadingPanel(graphics, x, y, w, h, 14, LEVEL_3 | 0xFF000000, alpha(accent, .35f), 255);

            text(fit(picker.label, w - pad * 2 - 30, 13, true), x + pad, y + pad - 1, 13, INK, true);
            Box close = new Box(x + w - pad - 22, y + pad - 5, 24, 24);
            boolean overClose = close.has(mouseX, mouseY);
            if (overClose) paint.fadingPanel(graphics, close.x, close.y, close.w, close.h, 12, alpha(INK, .08f), 0, 255);
            text("×", close.x + 7, close.y + 3, 15, overClose ? INK : MUTED, false);
            tap(close, this::closeColorPicker, null);

            Box plane = new Box(x + pad, y + pad + 26, w - pad * 2, planeH);
            fill(plane.x, plane.y, plane.w, plane.h, java.awt.Color.HSBtoRGB(picker.hue, 1, 1));
            drawColorTexture(COLOR_PLANE, plane, COLOR_TEXTURE_SIZE);
            fill(plane.x, plane.y, plane.w, 1, alpha(INK, .08f));
            int markerX = plane.x + Math.round(picker.saturation * (plane.w - 1));
            int markerY = plane.y + Math.round((1 - picker.brightness) * (plane.h - 1));
            plate(new Box(markerX - 7, markerY - 7, 15, 15), 7, 0, 0, 0xFF151219);
            plate(new Box(markerX - 6, markerY - 6, 13, 13), 6, 0, 0, 0xFFFFFFFF);
            tap(plane, () -> beginColorDrag(plane, false), null);

            Box hues = new Box(plane.x, plane.bottom() + 14, plane.w, barH);
            drawColorTexture(COLOR_HUES, hues, 1);
            colorHandle(hues, picker.hue);
            tap(hues, () -> beginColorDrag(hues, true), null);

            int bottom = hues.bottom();
            if (picker.transparency) {
                Box opacity = new Box(plane.x, hues.bottom() + 12, plane.w, barH);
                int opaque = picker.rgb() | 0xFF000000;
                for (int i = 0; i < opacity.w; i++) {
                    fill(opacity.x + i, opacity.y, 1, opacity.h, i / 6 % 2 == 0 ? 0xFF606068 : 0xFF303038);
                    fill(opacity.x + i, opacity.y, 1, opacity.h, alpha(opaque, (float) i / (opacity.w - 1)));
                }
                colorHandle(opacity, picker.opacity);
                tap(opacity, () -> {
                    colorDrag = new ColorDrag(opacity, 2);
                    colorDrag.set(picker, mouseX, mouseY);
                }, null);
                bottom = opacity.bottom();
            }

            int rgb = picker.rgb();
            int fy = bottom + 16;
            paint.fadingPanel(graphics, plane.x, fy, fieldH, fieldH, 9, rgb | 0xFF000000, alpha(INK, .14f), 255);
            Box field = new Box(plane.x + fieldH + 10, fy, plane.w - fieldH - 10, fieldH);
            String id = "orbit-color/" + picker.label;
            boolean focused = edit != null && id.equals(edit.id);
            paint.fadingPanel(graphics, field.x, field.y, field.w, field.h, 9, alpha(CHROME | 0xFF000000, .9f),
                alpha(focused ? accent : INK, focused ? .55f : .09f), 255);
            String hex = picker.transparency ? String.format(java.util.Locale.ROOT, "#%08X", rgb) : hexColor(rgb);
            orbitField(id, new Box(field.x + 12, field.y, field.w - 24, field.h), hex, picker.transparency ? "#AARRGGBB" : "#RRGGBB", text -> {
                if (text.matches(picker.transparency ? "#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?" : "#[0-9a-fA-F]{6}")) {
                    picker.setRgb(color(text, rgb));
                    picker.commit();
                }
            }, () -> edit = null, 1, true);
        } finally {
            pose.popMatrix();
        }
    }

    /** A white handle across a colour bar at 0..1 of its width. */
    private void colorHandle(Box bar, float at) {
        int hx = bar.x + Math.round(at * (bar.w - 1));
        plate(new Box(hx - 4, bar.y - 3, 9, bar.h + 6), 4, 0, 0, 0xFF151219);
        plate(new Box(hx - 3, bar.y - 2, 7, bar.h + 4), 3, 0, 0, 0xFFFFFFFF);
    }

    private void drawOrbitPopup() {
        if (popup == null) return;
        hits.clear();
        scrollers.clear();
        hitClip = null;
        graphics.createNewRootLayer();
        Popup shown = popup;
        boolean fromDrawer = shown == drawerPopup;
        Box anchor = fromDrawer ? toPage(shown.anchor) : shown.anchor;
        // A list opened from the settings panel is read at the panel's scale, so its rows match the control above it.
        int size = fromDrawer ? 13 : 11;
        int margin = 8, gap = 5, rowH = fromDrawer ? 32 : 28, inset = 5;
        int w = Math.max(140, anchor.w);
        int x = Math.clamp(anchor.x, margin, Math.max(margin, screenWidth - w - margin));
        int below = screenHeight - anchor.bottom() - margin - gap;
        int above = anchor.y - margin - gap;
        int wanted = Math.min(9, shown.values.size()) * rowH + inset * 2;
        boolean down = below >= wanted || below >= above;
        int available = down ? below : above;
        shown.visible = Math.min(shown.values.size(), Math.clamp((available - inset * 2) / rowH, 1, 9));
        int h = shown.visible * rowH + inset * 2;
        int y = Math.clamp(down ? anchor.bottom() + gap : anchor.y - gap - h, margin, Math.max(margin, screenHeight - h - margin));
        Box list = new Box(x, y, w, h);
        shown.offset = Math.clamp(shown.offset, 0, shown.values.size() - shown.visible);
        if (shown.focused < shown.offset) shown.focused = shown.offset;
        if (shown.focused >= shown.offset + shown.visible) shown.focused = shown.offset + shown.visible - 1;
        float open = (float) progress(shown.opened, 170);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            if (open < 1f) pose.translate(0, (down ? -6 : 6) * (1 - open));
            paint.dialogShadow(graphics, x, y, w, h);
            paint.fadingPanel(graphics, x, y, w, h, 12, LEVEL_3 | 0xFF000000, alpha(accent, .35f), 255);
            scrollers.add(new Scroll(list, delta -> shown.offset = Math.clamp(shown.offset + Integer.signum(delta), 0, shown.values.size() - shown.visible)));
            for (int i = 0; i < shown.visible; i++) {
                int index = i + shown.offset;
                String value = shown.values.get(index);
                Box row = new Box(x + inset, y + inset + i * rowH, w - inset * 2, rowH);
                boolean selected = value.equals(shown.current);
                boolean hi = row.has(mouseX, mouseY) || shown.keyboard && index == shown.focused;
                float g = (float) ease(rowHover, "orbit-pop:" + i, hi ? 1 : 0, 22);
                if (g > .01f) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 8, alpha(accent, .16f), 0, Math.round(255 * g));
                int ty = row.y + (rowH - size) / 2;
                text(fit(value, row.w - 28, size, selected), row.x + 10, ty, size, selected ? accent : mix(MUTED, INK, .55f + .45f * g), selected);
                if (selected) right("✓", row.right() - 9, ty, size, accent);
                tap(row, () -> { popup = null; shown.select.accept(value); }, null);
            }
        } finally {
            pose.popMatrix();
        }
    }

    // =====================================================================================================
    // Input
    // =====================================================================================================

    @Override
    public boolean mouseClicked(Click event, boolean twice) {
        if (closingStarted != 0) return true;
        if (keyCapture != null) {
            var capture = keyCapture;
            keyCapture = null;
            int modifiers = capture.setting.isEmpty() ? 0 : event.buttonInfo().modifiers();
            capture.update.accept(new JsonPrimitive(KothKeyChord.encode(1000 + event.button(), modifiers)));
            settings.save();
            KothUiSounds.keyLatch();
            return true;
        }
        mouseX = (int) (event.x() / unitX);
        mouseY = (int) (event.y() / unitY);
        themeChannel.pointer(mouseX, mouseY);
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_4 && popup == null && colorPicker == null) { stepBack(); return true; }
        if (edit != null && edit.commitOnBlur) edit.accept.run();
        edit = null;
        if (page == null && popup == null && colorPicker == null && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            // On the ring a left press waits: moving drags the ring round, letting go in place clicks what was under it.
            ringPressed = true;
            ringDragging = false;
            pressX = mouseX;
            pressSpin = spin;
            lastDragSpin = spin;
            lastDragAt = System.nanoTime();
            dragSpeed = 0;
            pressedHit = null;
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit hit = hits.get(i);
                if (hit.left != null && hit.area.has(mouseX, mouseY)) { pressedHit = hit; break; }
            }
            return true;
        }
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            Runnable action = switch (event.button()) {
                case GLFW.GLFW_MOUSE_BUTTON_LEFT -> hit.left;
                case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> hit.right;
                case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> hit.middle;
                default -> null;
            };
            if (action != null && hit.area.has(mouseX, mouseY)) {
                int sounds = KothUiSounds.playedCount();
                if (drawerHits.contains(hit)) runInDrawer(action);
                else action.run();
                if (KothUiSounds.playedCount() == sounds) KothUiSounds.click();
                if (drag == null && rangeDrag == null && colorDrag == null) settings.save();
                return true;
            }
        }
        if (popup != null) { popup = null; return true; }
        if (colorPicker != null) { closeColorPicker(); return true; }
        return true;
    }

    /**
     * Autotest: presses the last slider of the settings drawer a quarter of the way along, drags it to three quarters
     * and lets go, through the same mapping a real click uses. Returns what happened, for the log.
     */
    public String autotestDrawerSlider() {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!drawerHits.contains(hit) || hit.left == null) continue;
            Box area = hit.area;
            if (area.h < 16 || area.h > 21 || area.w < 200) continue;
            mouseX = area.x + area.w / 4;
            mouseY = area.y + area.h / 2;
            runInDrawer(hit.left);
            boolean started = drag != null;
            boolean mapped = dragInDrawer;
            double lx = area.x + area.w * .75;
            if (drag != null) drag.set(dragInDrawer ? toDrawerX(lx) : lx);
            drag = null;
            rangeDrag = null;
            dragInDrawer = false;
            settings.save();
            return "slider " + area + " drag=" + started + " mapped=" + mapped;
        }
        return "no slider in the drawer";
    }

    /**
     * Autotest: clicks the drawer's full-width controls top to bottom until one opens a choice popup ({@code picker}
     * false) or a colour picker (true), through the same mapping a real click uses. Returns where it opened, for the log.
     */
    public String autotestDrawerOpen(boolean picker) {
        var why = new java.util.HashSet<>(whyExpanded);
        for (Hit hit : List.copyOf(hits)) {
            if (!drawerHits.contains(hit) || hit.left == null) continue;
            if (hit.area.h < 22 || hit.area.h > 27 || hit.area.w < 250) continue;
            mouseX = hit.area.x + hit.area.w / 2;
            mouseY = hit.area.y + hit.area.h / 2;
            runInDrawer(hit.left);
            if (!picker && popup != null) {
                Box at = popup == drawerPopup ? toPage(popup.anchor) : popup.anchor;
                return "popup anchored at " + boxText(at) + " for the control at " + boxText(hit.area);
            }
            if (picker && colorPicker != null) {
                return "picker anchored at " + boxText(colorPicker.anchor) + " for the control at " + boxText(hit.area);
            }
            popup = null;
            colorPicker = null;
            edit = null;
            keyCapture = null;
            drag = null;
            rangeDrag = null;
            dragInDrawer = false;
            whyExpanded.clear();
            whyExpanded.addAll(why);
        }
        return "nothing opened";
    }

    /** Autotest: picks the second entry of the open choice popup (its rows are the last frame's hits). */
    public String autotestPopupPick() {
        if (popup == null) return "no popup open";
        if (hits.size() < 2) return "popup has no second row";
        Hit row = hits.get(1);
        row.left.run();
        settings.save();
        return "picked the row at " + boxText(row.area) + ", popup " + (popup == null ? "closed" : "still open");
    }

    /** Autotest: closes any popup or colour picker left open. */
    public void autotestCloseOverlays() {
        popup = null;
        if (colorPicker != null) closeColorPicker();
    }

    private static String boxText(Box box) { return box.x + "," + box.y + " " + box.w + "x" + box.h; }

    /** Runs a drawer control's click with the mouse in drawer units; drags, popups and pickers it opens stay mapped. */
    private void runInDrawer(Runnable action) {
        int savedX = mouseX, savedY = mouseY;
        var popupBefore = popup;
        var pickerBefore = colorPicker;
        var dragBefore = drag;
        var rangeBefore = rangeDrag;
        mouseX = (int) Math.floor(toDrawerX(mouseX));
        mouseY = (int) Math.floor(toDrawerY(mouseY));
        try {
            action.run();
        } finally {
            mouseX = savedX;
            mouseY = savedY;
        }
        if (popup != null && popup != popupBefore) drawerPopup = popup;
        if (colorPicker != null && colorPicker != pickerBefore) {
            var picker = colorPicker;
            colorPicker = new ColorPicker(toPage(picker.anchor), picker.label, picker.rgb(), picker.save, picker.transparency);
        }
        if ((drag != null && drag != dragBefore) || (rangeDrag != null && rangeDrag != rangeBefore)) dragInDrawer = true;
    }

    @Override
    public boolean mouseDragged(Click event, double dx, double dy) {
        double lx = event.x() / unitX, ly = event.y() / unitY;
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        if (ringPressed && page == null) { dragRing(lx); return true; }
        if (colorDrag != null) { colorDrag.set(colorPicker, lx, ly); return true; }
        double dragX = dragInDrawer ? toDrawerX(lx) : lx;
        if (rangeDrag != null) { rangeDrag.set(dragX); return true; }
        if (drag != null) { drag.set(dragX); return true; }
        return false;
    }

    /** The ring follows the mouse one node per arc length between nodes; the front node ticks as it changes. */
    private void dragRing(double x) {
        if (!ringDragging) {
            if (Math.abs(x - pressX) < 6 || nodes.isEmpty()) return;
            ringDragging = true;
            pressX = x;
            pressSpin = spin;
            lastDragSpin = spin;
            lastDragAt = System.nanoTime();
        }
        double perNode = Math.max(40, ringRx * 2 * Math.PI / nodes.size());
        spin = pressSpin + (x - pressX) / perNode;
        long now = System.nanoTime();
        double seconds = (now - lastDragAt) / 1_000_000_000.0;
        // Speed is measured over at least 8 ms, so several mouse events in one frame do not read as a fling.
        if (seconds >= .008) {
            double speed = (spin - lastDragSpin) / seconds;
            dragSpeed = dragSpeed * .5 + speed * .5;
            lastDragSpin = spin;
            lastDragAt = now;
        }
        setTarget((int) Math.round(spin));
    }

    @Override
    public boolean mouseReleased(Click event) {
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        double lx = event.x() / unitX, ly = event.y() / unitY;
        if (ringPressed) {
            ringPressed = false;
            Hit hit = pressedHit;
            pressedHit = null;
            if (ringDragging) {
                ringDragging = false;
                // A fling carries on a little (at most three nodes); a drag that stopped before letting go just settles.
                double idle = (System.nanoTime() - lastDragAt) / 1_000_000_000.0;
                double speed = idle > .08 ? 0 : dragSpeed;
                setTarget((int) Math.round(spin + Math.clamp(speed * .16, -3, 3)));
                return true;
            }
            if (page == null && closingStarted == 0 && hit != null && hit.area.has(lx, ly)) {
                int sounds = KothUiSounds.playedCount();
                hit.left.run();
                if (KothUiSounds.playedCount() == sounds) KothUiSounds.click();
                settings.save();
            }
            return true;
        }
        if (colorDrag != null) {
            colorDrag.set(colorPicker, lx, ly);
            colorPicker.commit();
            colorDrag = null;
            settings.save();
            return true;
        }
        if (rangeDrag != null || drag != null) {
            rangeDrag = null;
            drag = null;
            dragInDrawer = false;
            peekOwnerColumn = null;
            peekOwnerModule = null;
            settings.save();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (closingStarted != 0) return true;
        if (page == null && popup == null && colorPicker == null) {
            if (ringDragging) return true;
            // One notch turns the ring one node; trackpads add up their small steps first.
            if (vertical != 0 && Math.signum(-vertical) != Math.signum(wheelCarry)) wheelCarry = 0;
            wheelCarry += -vertical;
            int steps = (int) wheelCarry;
            if (steps != 0) {
                wheelCarry -= steps;
                turn(Math.clamp(steps, -3, 3));
            }
            return true;
        }
        double lx = x / unitX, ly = y / unitY;
        double wheelPixels = -vertical * 40;
        if (wheelPixels != 0 && Math.signum(wheelPixels) != Math.signum(wheelRemainder)) wheelRemainder = 0;
        wheelRemainder += wheelPixels;
        int delta = (int) wheelRemainder;
        if (delta == 0) return vertical != 0;
        wheelRemainder -= delta;
        for (int i = scrollers.size() - 1; i >= 0; i--) {
            Scroll item = scrollers.get(i);
            if (item.area.has(lx, ly) && item.canMove.test(delta)) {
                item.move.accept(delta);
                return true;
            }
        }
        return false;
    }

    /** Esc: one level back (colour picker, typing, settings panel, page, ring), then close. */
    private void stepBack() {
        if (colorPicker != null) { closeColorPicker(); return; }
        if (popup != null) { popup = null; return; }
        if (edit != null && !SEARCH.equals(page)) { edit = null; return; }
        if (openModule != null) { openModule = null; KothUiSounds.panelClose(); return; }
        if (page != null) { backToRing(); return; }
        close();
    }

    @Override
    public boolean keyPressed(KeyInput event) {
        int key = event.key();
        if (closingStarted != 0) return true;
        if (keyCapture != null) {
            KeyCapture capture = keyCapture;
            if (!capture.setting.isEmpty() && KothKeyChord.isModifier(key)) return true;
            keyCapture = null;
            if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_UNKNOWN) {
                boolean clear = key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE;
                int mods = clear || capture.setting.isEmpty() ? 0 : event.modifiers();
                capture.update.accept(new JsonPrimitive(KothKeyChord.encode(clear ? -1 : key, mods)));
                settings.save();
                KothUiSounds.keyLatch();
            }
            return true;
        }
        if (popup != null) {
            Popup shown = popup;
            switch (key) {
                case GLFW.GLFW_KEY_ESCAPE, GLFW.GLFW_KEY_TAB -> popup = null;
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                    popup = null;
                    shown.select.accept(shown.values.get(shown.focused));
                }
                case GLFW.GLFW_KEY_UP -> shown.move(Math.floorMod(shown.focused - 1, shown.values.size()));
                case GLFW.GLFW_KEY_DOWN -> shown.move((shown.focused + 1) % shown.values.size());
                default -> {}
            }
            return true;
        }
        boolean control = (event.modifiers() & dev.koth.render.KothPlatform.SHORTCUT) != 0;
        boolean shift = (event.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;

        if (key == GLFW.GLFW_KEY_ESCAPE) { stepBack(); return true; }
        if (edit == null && frameTime - opened > 200_000_000L && isGuiToggleKey(event)) {
            // The GUI key leaves a page straight for the ring, and closes from the ring.
            if (colorPicker != null) closeColorPicker();
            if (page != null) backToRing(); else close();
            return true;
        }
        if (control && edit == null && colorPicker == null && (key == GLFW.GLFW_KEY_Y || key == GLFW.GLFW_KEY_Z && shift)) { redoLast(); return true; }
        if (control && edit == null && colorPicker == null && key == GLFW.GLFW_KEY_Z) { undoLast(); return true; }

        if (edit != null) {
            if ((key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_TAB && !shift) && "orbit-search".equals(edit.id) && !gridItems.isEmpty()) {
                // From the search field straight onto the first result.
                edit = null;
                keyboardNav = true;
                cardFocus = 0;
                revealFocus();
                KothUiSounds.hover();
                return true;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE && !edit.text.isEmpty()) {
                edit.set(edit.text.substring(0, edit.text.offsetByCodePoints(edit.text.length(), -1)));
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                edit.accept.run();
            } else if (control && key == GLFW.GLFW_KEY_A) {
                edit.set("");
            } else if (control && key == GLFW.GLFW_KEY_V) {
                String pasted = client.keyboard.getClipboard().replace('\r', ' ').replace('\n', ' ');
                int room = Math.max(0, edit.limit - edit.text.length());
                edit.set(edit.text + pasted.substring(0, Math.min(room, pasted.length())));
            }
            return true;
        }
        if (colorPicker != null) return false;

        if (page == null) {
            switch (key) {
                case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_UP -> { turn(-1); return true; }
                case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_DOWN -> { turn(1); return true; }
                case GLFW.GLFW_KEY_TAB -> { turn(shift ? -1 : 1); return true; }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> { openPage(focusNode()); return true; }
                default -> {}
            }
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9 && key - GLFW.GLFW_KEY_1 < nodes.size()) {
                turnTo(key - GLFW.GLFW_KEY_1);
                return true;
            }
            return false;
        }

        boolean modules = !PROFILE.equals(page) && !CONFIGS.equals(page);
        if (modules && ((control && key == GLFW.GLFW_KEY_F) || key == GLFW.GLFW_KEY_SLASH)) { focusSearch(); return true; }
        if (key == GLFW.GLFW_KEY_BACKSPACE) { stepBack(); return true; }
        // Tab walks the pages in ring order, on every page but Search.
        if (key == GLFW.GLFW_KEY_TAB && !SEARCH.equals(page)) {
            int index = nodes.indexOf(page);
            if (index >= 0) openPage(nodes.get(Math.floorMod(index + (shift ? -1 : 1), nodes.size())));
            return true;
        }
        if (!modules) {
            if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT) {
                int index = nodes.indexOf(page);
                if (index >= 0) openPage(nodes.get(Math.floorMod(index + (key == GLFW.GLFW_KEY_RIGHT ? 1 : -1), nodes.size())));
                return true;
            }
            return false;
        }
        return cardKey(key);
    }

    /** Arrows walk the module cards; Enter toggles the focused one and Space opens its settings. */
    private boolean cardKey(int key) {
        var items = gridItems;
        boolean arrow = key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN;
        if (arrow) {
            if (items.isEmpty()) return true;
            if (!keyboardNav || cardFocus < 0 || cardFocus >= items.size()) {
                // The first arrow only shows where the focus is.
                keyboardNav = true;
                cardFocus = Math.clamp(cardFocus, 0, items.size() - 1);
                revealFocus();
                KothUiSounds.hover();
                return true;
            }
            int cols = Math.max(1, gridCols);
            int next = switch (key) {
                case GLFW.GLFW_KEY_LEFT -> cardFocus - 1;
                case GLFW.GLFW_KEY_RIGHT -> cardFocus + 1;
                case GLFW.GLFW_KEY_UP -> cardFocus - cols;
                default -> cardFocus + cols;
            };
            if (key == GLFW.GLFW_KEY_DOWN && next >= items.size() && cardFocus / cols < (items.size() - 1) / cols) next = items.size() - 1;
            if (next < 0 || next >= items.size()) {
                if (key == GLFW.GLFW_KEY_UP && SEARCH.equals(page)) { keyboardNav = false; focusSearch(); }
                else KothUiSounds.reject();
                return true;
            }
            cardFocus = next;
            revealFocus();
            KothUiSounds.hover();
            return true;
        }
        if (!keyboardNav || cardFocus < 0 || cardFocus >= items.size()) return false;
        var item = items.get(cardFocus);
        String name = item.name();
        switch (key) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                press(name);
                if (KothRuntimeModules.implemented(name)) {
                    int sounds = KothUiSounds.playedCount();
                    toggleModule(name, enabled(name));
                    if (KothUiSounds.playedCount() == sounds) KothUiSounds.click();
                } else openSettings(item);
                settings.save();
                return true;
            }
            case GLFW.GLFW_KEY_SPACE -> { openSettings(item); return true; }
            default -> { return false; }
        }
    }

    @Override
    public boolean charTyped(CharInput event) {
        if (!event.isValidChar() || closingStarted != 0) return false;
        String ch = event.asString();
        if (keyCapture != null) return true;
        if (edit != null) {
            if (edit.text.length() < edit.limit) edit.set(edit.text + ch);
            return true;
        }
        if (colorPicker != null || popup != null || ch.isBlank() || ch.equals("/")) return false;
        if (page == null) { openSearch(ch); return true; }
        if (!PROFILE.equals(page) && !CONFIGS.equals(page)) {
            focusSearch();
            edit.set(edit.text + ch);
            return true;
        }
        return false;
    }

    private boolean isGuiToggleKey(KeyInput event) {
        if (client == null || client.options == null) return false;
        for (var binding : client.options.allKeys) {
            String id = binding.getId();
            if ((id.equals("key.kothclient.open") || id.equals("key.kothclient.open_alternate") || id.equals("key.kothclient.open_dropdown")
                    || id.equals("key.kothclient.open_orbit")) && binding.matchesKey(event)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void removed() {
        if (colorPicker != null) closeColorPicker();
        settings.save();
        if (skyPreview != null) skyPreview.close();
        closeShowcase();
        super.removed();
    }

    @Override protected float glassOpacity() { return 1f; }

    @Override protected void restartCatalog() { descriptions.clear(); }

    @Override protected void showPopup(Box origin, List<String> options, Consumer<String> select) {
        showPopup(origin, null, options, select);
    }

    @Override protected void showPopup(Box origin, String current, List<String> options, Consumer<String> select) {
        if (!options.isEmpty()) popup = new Popup(origin, current, options, select);
    }

    @Override protected void onSettingHovered(String label, String description) {
        hoveredSettingLabel = label;
        hoveredSettingText = description;
    }

    private static double easeOut(double t) {
        return 1 - Math.pow(1 - Math.clamp(t, 0, 1), 3);
    }
}
