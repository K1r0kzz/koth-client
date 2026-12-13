package dev.koth.ui.screen;

import dev.koth.config.KothCatalog;
import dev.koth.config.KothSettings;
import dev.koth.module.KothBlatancy;
import dev.koth.module.KothRuntimeModules;
import dev.koth.ui.KothScrollMotion;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Column state, layout choreographies, magnetic snap solver, velocity tilt physics,
 * smart X-Ray search/tag filtering and live blatancy telemetry for {@link KothDropdownGui}.
 */
final class DropdownLayout {
    static final String SMART_FAVORITES = "__favorites";
    static final String SMART_ACTIVE = "__active";
    static final String SMART_LOADOUTS = "__loadouts";

    static final List<String> LAYOUT_PRESETS = List.of("Grid", "Wing", "Dock", "Focus");
    static final List<String> SORT_MODES = List.of("Default", "Enabled", "Favorites", "Safest", "Recent");

    static final int HEADER_HEIGHT = 40;
    static final int GUTTER = 12;
    static final int SIDE_MARGIN = 16;
    static final int DOCK_BASE_CLEARANCE = 70;
    /** Room the category bar under the search bar takes. */
    static final int SELECTOR_SPACE = 38;
    /** How long a panel takes to pop out when closed from the category bar. */
    static final long PANEL_CLOSE_NS = 190_000_000L;
    static final int BOTTOM_CLEARANCE = 34;
    private static final double SNAP_RADIUS = 9.0;

    static final class Column {
        final String key;
        final String title;
        final boolean smart;
        double x, y;
        double targetX, targetY;
        boolean positioned;
        double lastDragX;
        float tiltDeg;
        double openProgress = 1.0;
        int scrollTarget;
        final KothScrollMotion scrollMotion = new KothScrollMotion();
        int lastBodyHeight;
        int lastRenderedHeight = HEADER_HEIGHT;
        int entranceIndex;
        // Liquid sliding hover-pill inside this column (glides smoothly from row to row!)
        double hoverPillY = Double.NaN;
        double hoverPillAlpha;
        // Snap-lock visual & audio pulse tracking
        long lastSnapFlash;
        boolean snappedX, snappedY;
        // Header active-count spring pop tracking
        int lastActiveCount = -1;
        long activeCountPopAt;
        // Soft elastic scroll boundary glow (-1 top, +1 bottom)
        double scrollBump;
        // Pop-in when opened from the category bar (0 = part of the opening cascade) and pop-out when closed
        long bornAt;
        long closingAt;

        Column(String key, String title, boolean smart, int entranceIndex) {
            this.key = key;
            this.title = title;
            this.smart = smart;
            this.entranceIndex = entranceIndex;
        }
    }

    record GuideLine(boolean vertical, int coord, int from, int to) {}
    record SnapResult(double x, double y, List<GuideLine> guides) {}
    record ModuleMatch(KothCatalog.Entry entry, boolean matches, boolean passesRisk, String matchedSetting, int score) {}
    record RiskEntry(String name, int level, String label, int color) {}
    record RiskReport(int peakRisk, int enabledCount, int riskyCount, int conflictCount, List<RiskEntry> topRisks) {}

    private final KothSettings settings;
    private final KothCatalog catalog;
    private final List<Column> columns = new ArrayList<>();
    private final Map<String, Column> byKey = new HashMap<>();
    private int lastScreenW, lastScreenH, lastColW, lastMaxH;
    private String lastDockPos = "";
    private String lastLayoutName = "";
    private int lastColumnCount = -1;

    DropdownLayout(KothSettings settings, KothCatalog catalog) {
        this.settings = settings;
        this.catalog = catalog;
        syncColumns();
    }

    List<Column> columns() { return columns; }

    /** Panels closed from the category bar that are still popping out (key -> when). */
    private final Map<String, Long> closing = new HashMap<>();
    private boolean initialized;

    /** Space kept free at the dock's edge: the dock plus the category bar when it is shown. */
    int dockClearance() {
        return DOCK_BASE_CLEARANCE + (settings.preferences.dropdownSelectorBar ? SELECTOR_SPACE : 0);
    }

    /** Whether a category or smart panel is open. */
    boolean panelOpen(String key) {
        var prefs = settings.preferences;
        return switch (key) {
            case SMART_FAVORITES -> prefs.dropdownShowFavoritesCol;
            case SMART_ACTIVE -> prefs.dropdownShowActiveCol;
            case SMART_LOADOUTS -> prefs.dropdownShowLoadoutsCol;
            default -> prefs.dropdownOpenPanels == null || prefs.dropdownOpenPanels.contains(key);
        };
    }

    /** Opens or closes a panel; a closed one pops out before it leaves, the rest glide into the free space. */
    void setPanelOpen(String key, boolean open) {
        var prefs = settings.preferences;
        if (panelOpen(key) == open) return;
        switch (key) {
            case SMART_FAVORITES -> prefs.dropdownShowFavoritesCol = open;
            case SMART_ACTIVE -> prefs.dropdownShowActiveCol = open;
            case SMART_LOADOUTS -> prefs.dropdownShowLoadoutsCol = open;
            default -> {
                if (prefs.dropdownOpenPanels == null) prefs.dropdownOpenPanels = new ArrayList<>(catalog.categories());
                if (open) {
                    if (!prefs.dropdownOpenPanels.contains(key)) prefs.dropdownOpenPanels.add(key);
                } else {
                    prefs.dropdownOpenPanels.remove(key);
                }
            }
        }
        if (open) closing.remove(key);
        else if (byKey.containsKey(key)) closing.put(key, System.nanoTime());
        syncColumns();
    }

    /** 0..1 while a panel pops in after being opened from the category bar (1 when settled). */
    static double popIn(Column col, long now) {
        if (col.bornAt == 0) return 1;
        return Math.clamp((now - col.bornAt) / 170_000_000.0, 0, 1);
    }

    /** 1..0 while a closed panel pops out (1 when not closing). */
    static double popOut(Column col, long now) {
        if (col.closingAt == 0) return 1;
        return 1 - Math.clamp((now - col.closingAt) / (double) PANEL_CLOSE_NS, 0, 1);
    }

    Column column(String key) { return byKey.get(key); }

    KothSettings.DropdownColumnState persisted(String key) {
        return settings.preferences.dropdownColumns.computeIfAbsent(key, ignored -> new KothSettings.DropdownColumnState());
    }

    /** Ensures category columns + active smart columns match current preferences while preserving z-order. */
    void syncColumns() {
        var prefs = settings.preferences;
        List<String> wantedKeys = new ArrayList<>();
        Map<String, String> titles = new HashMap<>();
        Set<String> smartSet = new HashSet<>();
        long now = System.nanoTime();
        closing.values().removeIf(started -> now - started >= PANEL_CLOSE_NS);

        if (prefs.dropdownShowFavoritesCol || closing.containsKey(SMART_FAVORITES)) {
            wantedKeys.add(SMART_FAVORITES);
            titles.put(SMART_FAVORITES, "Favorites");
            smartSet.add(SMART_FAVORITES);
        }
        if (prefs.dropdownShowActiveCol || closing.containsKey(SMART_ACTIVE)) {
            wantedKeys.add(SMART_ACTIVE);
            titles.put(SMART_ACTIVE, "Active Now");
            smartSet.add(SMART_ACTIVE);
        }
        if (prefs.dropdownShowLoadoutsCol || closing.containsKey(SMART_LOADOUTS)) {
            wantedKeys.add(SMART_LOADOUTS);
            titles.put(SMART_LOADOUTS, "Loadouts");
            smartSet.add(SMART_LOADOUTS);
        }
        for (String cat : catalog.categories()) {
            if (prefs.dropdownOpenPanels != null && !prefs.dropdownOpenPanels.contains(cat) && !closing.containsKey(cat)) continue;
            wantedKeys.add(cat);
            titles.put(cat, cat);
        }

        Set<String> wanted = new HashSet<>(wantedKeys);
        columns.removeIf(col -> {
            if (!wanted.contains(col.key)) {
                byKey.remove(col.key);
                return true;
            }
            return false;
        });

        int idx = 0;
        for (String key : wantedKeys) {
            if (!byKey.containsKey(key)) {
                var col = new Column(key, titles.get(key), smartSet.contains(key), idx);
                col.bornAt = initialized ? now : 0;
                var saved = persisted(key);
                col.openProgress = saved.collapsed ? 0.0 : 1.0;
                if (saved.x >= 0 && saved.y >= 0) {
                    col.x = col.targetX = saved.x;
                    col.y = col.targetY = saved.y;
                    // Reopened from the category bar: appear straight in the arranged spot (custom layouts keep theirs).
                    col.positioned = col.bornAt == 0 || "Custom".equals(prefs.dropdownLayout);
                }
                columns.add(col);
                byKey.put(key, col);
            }
            idx++;
        }
        for (Column col : columns) col.closingAt = closing.getOrDefault(col.key, 0L);
        // Keep entrance indices clean left-to-right based on logical list order.
        for (int i = 0; i < columns.size(); i++) columns.get(i).entranceIndex = i;
        initialized = true;
    }

    private int liveColumnCount() {
        int count = 0;
        for (Column col : columns) if (col.closingAt == 0) count++;
        return count;
    }

    void bringToFront(Column col) {
        if (columns.remove(col)) columns.add(col);
    }

    /** Recomputes layout when viewport, dock side, column size, or column set changes. */
    void ensureLayout(int screenW, int screenH, int colW, int maxBodyH) {
        syncColumns();
        var prefs = settings.preferences;
        boolean dockChanged = !prefs.dropdownDockPos.equals(lastDockPos);
        boolean resized = screenW != lastScreenW || screenH != lastScreenH || colW != lastColW || maxBodyH != lastMaxH;
        boolean countChanged = liveColumnCount() != lastColumnCount;
        boolean layoutChanged = !prefs.dropdownLayout.equals(lastLayoutName);
        boolean anyUnpositioned = columns.stream().anyMatch(c -> !c.positioned);

        if (resized || dockChanged || countChanged || layoutChanged || anyUnpositioned) {
            // Only the first layout snaps; panels opened later appear in place and the rest glide.
            boolean snap = lastScreenW == 0;
            if ("Custom".equals(prefs.dropdownLayout) && !anyUnpositioned) {
                clampAllToViewport(screenW, screenH, colW);
            } else {
                String preset = "Custom".equals(prefs.dropdownLayout) ? "Grid" : prefs.dropdownLayout;
                applyLayout(preset, screenW, screenH, colW, maxBodyH, snap, false);
            }
            lastScreenW = screenW;
            lastScreenH = screenH;
            lastColW = colW;
            lastMaxH = maxBodyH;
            lastDockPos = prefs.dropdownDockPos;
            lastLayoutName = prefs.dropdownLayout;
            lastColumnCount = liveColumnCount();
        }
    }

    /** Applies one of the four choreographies: Grid, Wing, Dock, or Focus. */
    void applyLayout(String preset, int screenW, int screenH, int colW, int maxBodyH, boolean snapImmediate, boolean updateCollapse) {
        syncColumns();
        var prefs = settings.preferences;
        prefs.dropdownLayout = preset;
        lastLayoutName = preset;
        boolean dockTop = !"Bottom".equals(prefs.dropdownDockPos);
        int topY = dockTop ? dockClearance() : SIDE_MARGIN;
        int bottomY = screenH - (dockTop ? SIDE_MARGIN : dockClearance());
        int usableW = Math.max(colW, screenW - SIDE_MARGIN * 2);
        int usableH = Math.max(HEADER_HEIGHT + 80, bottomY - topY);

        // Sort into canonical visual order for clean choreography without disturbing z-order permanently.
        List<Column> ordered = canonicalOrder();
        int n = ordered.size();
        if (n == 0) return;

        switch (preset) {
            case "Wing" -> {
                // Frame the center wide open: left half on left side, right half on right side.
                int leftCount = (n + 1) / 2;
                int rightCount = n - leftCount;
                int maxWingCols = Math.max(1, Math.min(2, (usableW / 2 - 80) / (colW + GUTTER)));
                placeWing(ordered.subList(0, leftCount), true, SIDE_MARGIN, screenW - SIDE_MARGIN, topY, usableH, colW, maxBodyH, maxWingCols, snapImmediate, updateCollapse);
                placeWing(ordered.subList(leftCount, n), false, SIDE_MARGIN, screenW - SIDE_MARGIN, topY, usableH, colW, maxBodyH, maxWingCols, snapImmediate, updateCollapse);
            }
            case "Dock" -> {
                // Minimalist horizontal dock along the top; collapse panels so 85%+ of the world stays visible.
                int perRow = Math.max(1, (usableW + GUTTER) / (colW + GUTTER));
                int rows = (n + perRow - 1) / perRow;
                for (int r = 0; r < rows; r++) {
                    int start = r * perRow;
                    int end = Math.min(n, start + perRow);
                    int count = end - start;
                    int rowW = count * colW + (count - 1) * GUTTER;
                    int startX = Math.max(SIDE_MARGIN, (screenW - rowW) / 2);
                    int y = topY + r * (HEADER_HEIGHT + 10);
                    for (int i = start; i < end; i++) {
                        Column col = ordered.get(i);
                        setColumnTarget(col, startX + (i - start) * (colW + GUTTER), y, snapImmediate);
                        if (updateCollapse) persisted(col.key).collapsed = true;
                    }
                }
            }
            case "Focus" -> {
                // Tidy two-column rail on the left leaving the right/center wide open for world & 3D showcase.
                int colSlots = Math.max(1, Math.min(2, (usableW / 2) / (colW + GUTTER)));
                int stepY = HEADER_HEIGHT + 10;
                for (int i = 0; i < n; i++) {
                    Column col = ordered.get(i);
                    int slot = i < colSlots ? i : (i - colSlots) % colSlots;
                    int x = SIDE_MARGIN + slot * (colW + GUTTER);
                    int y = i < colSlots ? topY : topY + Math.min(usableH - HEADER_HEIGHT - 8, 280 + ((i - colSlots) / colSlots) * stepY);
                    setColumnTarget(col, x, y, snapImmediate);
                    if (updateCollapse) persisted(col.key).collapsed = i >= colSlots;
                }
            }
            default -> {
                // "Grid": smart single-row fit whenever possible so columns extend all the way down the screen!
                int perRow = Math.max(1, (usableW + GUTTER) / (colW + GUTTER));
                int rows = (n + perRow - 1) / perRow;
                int rowStep = rows <= 1 ? 0 : Math.max(HEADER_HEIGHT + 160, (usableH - GUTTER) / rows);
                for (int r = 0; r < rows; r++) {
                    int start = r * perRow;
                    int end = Math.min(n, start + perRow);
                    int count = end - start;
                    int rowW = count * colW + (count - 1) * GUTTER;
                    int startX = Math.max(SIDE_MARGIN, (screenW - rowW) / 2);
                    int y = Math.min(bottomY - HEADER_HEIGHT - 12, topY + r * rowStep);
                    for (int i = start; i < end; i++) {
                        Column col = ordered.get(i);
                        setColumnTarget(col, startX + (i - start) * (colW + GUTTER), y, snapImmediate);
                        if (updateCollapse) persisted(col.key).collapsed = false;
                    }
                }
            }
        }
        // Save computed coordinates as baseline.
        for (Column col : columns) {
            var state = persisted(col.key);
            state.x = (float) col.targetX;
            state.y = (float) col.targetY;
            if (snapImmediate) col.openProgress = state.collapsed ? 0.0 : 1.0;
        }
        // Update stagger indices left-to-right.
        List<Column> byX = new ArrayList<>(columns);
        byX.sort(Comparator.comparingDouble(c -> c.targetX + c.targetY * 0.05));
        for (int i = 0; i < byX.size(); i++) byX.get(i).entranceIndex = i;
    }

    private void placeWing(List<Column> list, boolean leftSide, int leftBound, int rightBound, int topY, int usableH,
                           int colW, int maxBodyH, int maxWingCols, boolean snapImmediate, boolean updateCollapse) {
        if (list.isEmpty()) return;
        int cols = Math.min(maxWingCols, list.size());
        int rows = (list.size() + cols - 1) / cols;
        int rowStep = rows <= 1 ? 0 : Math.max(HEADER_HEIGHT + 90, Math.min(maxBodyH + HEADER_HEIGHT + GUTTER, (usableH - GUTTER) / rows));
        for (int i = 0; i < list.size(); i++) {
            int c = i % cols;
            int r = i / cols;
            int x = leftSide
                ? leftBound + c * (colW + GUTTER)
                : rightBound - colW - c * (colW + GUTTER);
            int y = topY + r * rowStep;
            Column col = list.get(i);
            setColumnTarget(col, x, y, snapImmediate);
            if (updateCollapse) persisted(col.key).collapsed = false;
        }
    }

    private void setColumnTarget(Column col, double x, double y, boolean snapImmediate) {
        col.targetX = x;
        col.targetY = y;
        if (snapImmediate || !col.positioned) {
            col.x = x;
            col.y = y;
            col.positioned = true;
        }
    }

    private List<Column> canonicalOrder() {
        List<Column> list = new ArrayList<>();
        String[] priority = {SMART_FAVORITES, SMART_ACTIVE, "Combat", "Movement", "Visuals", "Utilities", "Bots", "Network", "Client settings", SMART_LOADOUTS};
        for (String key : priority) {
            Column c = byKey.get(key);
            if (c != null) list.add(c);
        }
        for (Column c : columns) if (!list.contains(c)) list.add(c);
        list.removeIf(c -> c.closingAt != 0);
        return list;
    }

    void clampAllToViewport(int screenW, int screenH, int colW) {
        int maxX = Math.max(SIDE_MARGIN, screenW - colW - SIDE_MARGIN);
        int maxY = Math.max(SIDE_MARGIN, screenH - HEADER_HEIGHT - SIDE_MARGIN);
        for (Column col : columns) {
            col.targetX = Math.clamp(col.targetX, SIDE_MARGIN, maxX);
            col.targetY = Math.clamp(col.targetY, SIDE_MARGIN, maxY);
            col.x = Math.clamp(col.x, SIDE_MARGIN, maxX);
            col.y = Math.clamp(col.y, SIDE_MARGIN, maxY);
            var state = persisted(col.key);
            state.x = (float) col.targetX;
            state.y = (float) col.targetY;
        }
    }

    /** Steps frame-rate-independent column glides, collapse accordions, and drag velocity tilt. */
    void stepPhysics(double seconds, Column dragging, boolean motion) {
        double posRate = motion ? -Math.expm1(-18.0 * seconds) : 1.0;
        double accRate = motion ? -Math.expm1(-20.0 * seconds) : 1.0;
        double tiltRate = motion ? -Math.expm1(-16.0 * seconds) : 1.0;
        boolean allowTilt = motion && settings.preferences.dropdownDragTilt;

        for (Column col : columns) {
            if (col == dragging) {
                col.x = col.targetX;
                col.y = col.targetY;
                if (allowTilt && seconds > 1e-4) {
                    double vx = (col.x - col.lastDragX) / seconds;
                    float wantedTilt = (float) Math.clamp(vx * 0.0022, -2.6, 2.6);
                    col.tiltDeg += (wantedTilt - col.tiltDeg) * (float) tiltRate;
                } else {
                    col.tiltDeg = 0;
                }
                col.lastDragX = col.x;
            } else {
                col.x += (col.targetX - col.x) * posRate;
                col.y += (col.targetY - col.y) * posRate;
                if (Math.abs(col.targetX - col.x) < 0.15) col.x = col.targetX;
                if (Math.abs(col.targetY - col.y) < 0.15) col.y = col.targetY;
                if (Math.abs(col.tiltDeg) > 0.02f) {
                    col.tiltDeg += (0f - col.tiltDeg) * (float) tiltRate;
                } else {
                    col.tiltDeg = 0;
                }
                col.lastDragX = col.x;
            }
            double targetOpen = persisted(col.key).collapsed ? 0.0 : 1.0;
            col.openProgress += (targetOpen - col.openProgress) * accRate;
            if (Math.abs(targetOpen - col.openProgress) < 0.003) col.openProgress = targetOpen;
        }
    }

    /** Magnetic snap solver for dragging a column cleanly against screen edges and sibling columns. */
    SnapResult snap(Column dragging, double rawX, double rawY, int colW, int screenW, int screenH, boolean bypassSnap) {
        int maxX = Math.max(SIDE_MARGIN, screenW - colW - SIDE_MARGIN);
        int maxY = Math.max(SIDE_MARGIN, screenH - HEADER_HEIGHT - SIDE_MARGIN);
        double x = Math.clamp(rawX, SIDE_MARGIN, maxX);
        double y = Math.clamp(rawY, SIDE_MARGIN, maxY);
        if (bypassSnap || !settings.preferences.dropdownSnapGrid) return new SnapResult(x, y, List.of());

        boolean dockTop = !"Bottom".equals(settings.preferences.dropdownDockPos);
        int topEdge = dockTop ? dockClearance() : SIDE_MARGIN;
        int bottomEdge = screenH - (dockTop ? SIDE_MARGIN : dockClearance());

        double bestDx = SNAP_RADIUS + 1;
        double snappedX = x;
        GuideLine guideX = null;

        double bestDy = SNAP_RADIUS + 1;
        double snappedY = y;
        GuideLine guideY = null;

        // Screen edge & center candidates.
        double[] screenX = {SIDE_MARGIN, (screenW - colW) / 2.0, screenW - SIDE_MARGIN - colW};
        for (int i = 0; i < screenX.length; i++) {
            double d = Math.abs(x - screenX[i]);
            if (d < bestDx) {
                bestDx = d;
                snappedX = screenX[i];
                int lineCoord = i == 1 ? screenW / 2 : (i == 0 ? SIDE_MARGIN : screenW - SIDE_MARGIN);
                guideX = new GuideLine(true, lineCoord, topEdge, bottomEdge);
            }
        }
        double dTop = Math.abs(y - topEdge);
        if (dTop < bestDy) {
            bestDy = dTop;
            snappedY = topEdge;
            guideY = new GuideLine(false, topEdge, SIDE_MARGIN, screenW - SIDE_MARGIN);
        }

        // Sibling column edges and uniform gutters.
        for (Column other : columns) {
            if (other == dragging) continue;
            int minY = Math.min((int) Math.round(y), (int) Math.round(other.y));
            int maxSpanY = Math.max((int) Math.round(y) + dragging.lastRenderedHeight, (int) Math.round(other.y) + other.lastRenderedHeight);
            int minX = Math.min((int) Math.round(x), (int) Math.round(other.x));
            int maxSpanX = Math.max((int) Math.round(x) + colW, (int) Math.round(other.x) + colW);

            // X snaps: same left, right+gutter, left-colW-gutter
            double[][] xCandidates = {
                {other.targetX, other.targetX},
                {other.targetX + colW + GUTTER, other.targetX + colW + GUTTER},
                {other.targetX - colW - GUTTER, other.targetX - GUTTER}
            };
            for (double[] cand : xCandidates) {
                double d = Math.abs(x - cand[0]);
                if (d < bestDx) {
                    bestDx = d;
                    snappedX = Math.clamp(cand[0], SIDE_MARGIN, maxX);
                    guideX = new GuideLine(true, (int) Math.round(cand[1]), minY - 6, maxSpanY + 6);
                }
            }

            // Y snaps: same top, below other + gutter, above other - gutter
            double[][] yCandidates = {
                {other.targetY, other.targetY},
                {other.targetY + other.lastRenderedHeight + GUTTER, other.targetY + other.lastRenderedHeight + GUTTER},
                {other.targetY - dragging.lastRenderedHeight - GUTTER, other.targetY - GUTTER}
            };
            for (double[] cand : yCandidates) {
                double d = Math.abs(y - cand[0]);
                if (d < bestDy) {
                    bestDy = d;
                    snappedY = Math.clamp(cand[0], SIDE_MARGIN, maxY);
                    guideY = new GuideLine(false, (int) Math.round(cand[1]), minX - 6, maxSpanX + 6);
                }
            }
        }

        List<GuideLine> guides = new ArrayList<>(2);
        if (guideX != null) guides.add(guideX);
        if (guideY != null) guides.add(guideY);
        return new SnapResult(snappedX, snappedY, guides);
    }

    /** Filters, tags, matches, and sorts modules belonging to a column. */
    List<ModuleMatch> modulesFor(Column col, String rawQuery, String pvpMode,
                                 java.util.function.Predicate<KothCatalog.Entry> pvpPredicate,
                                 java.util.function.Function<String, String> conflictChecker) {
        if (SMART_LOADOUTS.equals(col.key)) return List.of();
        var prefs = settings.preferences;
        int maxRisk = prefs.dropdownMaxRisk;

        // Parse tags (#on, #off, #bound, #fav, #legit, #closet, #risky, #blatant, #changed, #conflict, #pinned)
        List<String> tags = new ArrayList<>();
        List<String> words = new ArrayList<>();
        if (rawQuery != null && !rawQuery.isBlank()) {
            for (String token : rawQuery.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                if (token.startsWith("#") && token.length() > 1) tags.add(token.substring(1));
                else if (!token.isEmpty() && !token.equals("#")) words.add(token);
            }
        }
        String query = String.join(" ", words);
        boolean filtering = !query.isEmpty() || !tags.isEmpty();

        List<KothCatalog.Entry> base = new ArrayList<>();
        for (var entry : catalog.modules()) {
            boolean belongs = switch (col.key) {
                case SMART_FAVORITES -> isFavorite(entry.name());
                case SMART_ACTIVE -> KothRuntimeModules.implemented(entry.name()) && KothRuntimeModules.enabled(entry.name());
                default -> entry.category().equals(col.key);
            };
            if (belongs && pvpPredicate.test(entry)) base.add(entry);
        }

        List<ModuleMatch> out = new ArrayList<>(base.size());
        for (var entry : base) {
            String name = entry.name();
            int risk = KothBlatancy.score(name).level();
            boolean passesRisk = risk <= maxRisk;
            boolean tagOk = matchesSmartTags(entry, tags, risk, conflictChecker);
            int score = 0;
            String matchedSetting = null;
            if (tagOk) {
                if (query.isEmpty()) {
                    score = 1000;
                } else {
                    score = KothDashboard.fuzzyScore(query, KothCatalog.displayName(name));
                    if (score < 0) {
                        for (var option : entry.settings()) {
                            String optLabel = option.getFirst().getAsString();
                            int s = KothDashboard.fuzzyScore(query, optLabel);
                            if (s >= 600) {
                                score = s - 250;
                                matchedSetting = optLabel;
                                break;
                            }
                        }
                    }
                }
            } else {
                score = -1;
            }
            boolean matches = !filtering || score >= 0;
            // When actively searching/filtering, show matching modules (hide non-matches so columns stay razor focused).
            if (filtering && !matches) continue;
            out.add(new ModuleMatch(entry, matches, passesRisk, matchedSetting, score));
        }

        String sortMode = persisted(col.key).sort;
        if (sortMode == null) sortMode = "Default";
        final String mode = sortMode;
        var pinned = prefs.pinnedModules;
        var recent = prefs.recentModules;

        out.sort((a, b) -> {
            // Pinned modules always float to the top of their column!
            boolean pinA = pinned.contains(a.entry().name());
            boolean pinB = pinned.contains(b.entry().name());
            if (pinA != pinB) return pinA ? -1 : 1;

            if (filtering && a.score() != b.score()) return Integer.compare(b.score(), a.score());

            return switch (mode) {
                case "Enabled" -> {
                    boolean onA = KothRuntimeModules.implemented(a.entry().name()) && KothRuntimeModules.enabled(a.entry().name());
                    boolean onB = KothRuntimeModules.implemented(b.entry().name()) && KothRuntimeModules.enabled(b.entry().name());
                    yield onA != onB ? (onA ? -1 : 1) : compareNames(a, b);
                }
                case "Favorites" -> {
                    boolean fA = isFavorite(a.entry().name());
                    boolean fB = isFavorite(b.entry().name());
                    yield fA != fB ? (fA ? -1 : 1) : compareNames(a, b);
                }
                case "Safest" -> {
                    int rA = KothBlatancy.score(a.entry().name()).level();
                    int rB = KothBlatancy.score(b.entry().name()).level();
                    yield rA != rB ? Integer.compare(rA, rB) : compareNames(a, b);
                }
                case "Recent" -> {
                    int iA = recent.indexOf(a.entry().name());
                    int iB = recent.indexOf(b.entry().name());
                    int oA = iA < 0 ? Integer.MAX_VALUE : iA;
                    int oB = iB < 0 ? Integer.MAX_VALUE : iB;
                    yield oA != oB ? Integer.compare(oA, oB) : compareNames(a, b);
                }
                default -> compareNames(a, b);
            };
        });
        return out;
    }

    private static int compareNames(ModuleMatch a, ModuleMatch b) {
        return KothCatalog.displayName(a.entry().name()).compareToIgnoreCase(KothCatalog.displayName(b.entry().name()));
    }

    private boolean matchesSmartTags(KothCatalog.Entry item, List<String> tags, int risk,
                                     java.util.function.Function<String, String> conflictChecker) {
        String name = item.name();
        for (String tag : tags) {
            boolean ok = switch (tag) {
                case "on", "enabled", "active" -> KothRuntimeModules.implemented(name) && KothRuntimeModules.enabled(name);
                case "off", "disabled" -> KothRuntimeModules.implemented(name) && !KothRuntimeModules.enabled(name);
                case "bound", "bind", "key" -> KothRuntimeModules.moduleKeyCode(name) >= 0;
                case "unbound" -> KothRuntimeModules.hasModuleKey(name) && KothRuntimeModules.moduleKeyCode(name) < 0;
                case "fav", "favorite", "favourite", "star" -> isFavorite(name);
                case "pin", "pinned" -> settings.preferences.pinnedModules.contains(name);
                case "legit", "safe" -> risk <= 2;
                case "closet" -> risk <= 4;
                case "risky" -> risk >= 7;
                case "blatant" -> risk >= 9;
                case "changed", "modified", "custom" -> hasModifiedSettings(name);
                case "conflict", "clash" -> conflictChecker.apply(name) != null;
                default -> item.category().toLowerCase(Locale.ROOT).replace(" ", "").startsWith(tag);
            };
            if (!ok) return false;
        }
        return true;
    }

    boolean hasModifiedSettings(String module) {
        var state = settings.preferences.modules.get(module);
        if (state == null || state.options == null || state.options.isEmpty()) return false;
        for (String key : state.options.keySet()) {
            if (!key.startsWith("__")) return true;
        }
        return false;
    }

    boolean isFavorite(String name) {
        var state = settings.preferences.modules.get(name);
        return state != null && state.favorite;
    }

    boolean isPinned(String name) {
        return settings.preferences.pinnedModules.contains(name);
    }

    boolean togglePin(String name) {
        var pinned = settings.preferences.pinnedModules;
        if (pinned.remove(name)) return false;
        pinned.addFirst(name);
        return true;
    }

    /** Computes the dynamic max body height for a column so it fills cleanly all the way down the screen. */
    int bodyBudgetFor(Column col, int screenH, int configuredMaxH, boolean fillHeight, boolean dockTop) {
        int bottomLimit = screenH - (dockTop ? BOTTOM_CLEARANCE : dockClearance() + 10);
        int toBottom = Math.max(120, bottomLimit - (int) Math.round(col.y) - HEADER_HEIGHT);
        // Check if another column sits directly underneath this one (2-row layout): stop cleanly above it!
        int colW = Math.clamp(settings.preferences.dropdownColumnWidth, 200, 320);
        for (Column other : columns) {
            if (other == col) continue;
            boolean sameLane = Math.abs(other.targetX - col.targetX) < colW * 0.65;
            if (sameLane && other.targetY > col.targetY + HEADER_HEIGHT + 40) {
                toBottom = Math.min(toBottom, Math.max(120, (int) Math.round(other.targetY - col.y) - HEADER_HEIGHT - GUTTER));
            }
        }
        return fillHeight ? toBottom : Math.min(configuredMaxH, toBottom);
    }

    /** Counts how many non-default settings are customized on a specific module. */
    int modifiedSettingCount(String module) {
        var state = settings.preferences.modules.get(module);
        if (state == null || state.options == null || state.options.isEmpty()) return 0;
        int n = 0;
        for (String key : state.options.keySet()) if (!key.startsWith("__")) n++;
        return n;
    }

    /** Returns the module's live active primary Mode string (e.g. "Adaptive", "Velocity", "Manual"), or null. */
    String primaryMode(KothCatalog.Entry entry) {
        for (var opt : entry.settings()) {
            if (opt.size() < 3 || !"select".equals(opt.get(1).getAsString())) continue;
            String k = opt.get(0).getAsString();
            if (k.equals("Mode") || k.equals("Preset") || k.equals("Style") || k.equals("Activation") || k.equals("Bind Mode") || k.equals("Sort")) {
                var st = settings.preferences.modules.get(entry.name());
                var fb = opt.get(2);
                var saved = st == null ? fb : st.options.getOrDefault(k, fb);
                var val = KothRuntimeModules.settingValue(entry.name(), k, saved);
                if (val != null && val.isJsonPrimitive()) {
                    String s = val.getAsString();
                    if (!s.isBlank() && !"None".equalsIgnoreCase(s) && !"Default".equalsIgnoreCase(s)) return s;
                }
            }
        }
        return null;
    }

    /** Counts how many modules currently have non-default custom tweaked settings. */
    int modifiedModuleCount() {
        int n = 0;
        for (var entry : catalog.modules()) {
            if (hasModifiedSettings(entry.name())) n++;
        }
        return n;
    }

    /** Returns every active keybind mapped by key code -> module names (for the Keybinds Quick-Map popover). */
    Map<Integer, List<String>> activeKeybinds() {
        Map<Integer, List<String>> map = new java.util.LinkedHashMap<>();
        for (var entry : catalog.modules()) {
            String name = entry.name();
            if (!KothRuntimeModules.hasModuleKey(name)) continue;
            int code = KothRuntimeModules.moduleKeyCode(name);
            if (code >= 0) map.computeIfAbsent(code, ignored -> new ArrayList<>()).add(name);
        }
        return map;
    }
    /** Computes live session-wide blatancy & conflict telemetry across all active modules. */
    RiskReport riskReport(java.util.function.Function<String, String> conflictChecker) {
        int peak = 0;
        int enabledCount = 0;
        int riskyCount = 0;
        int conflicts = 0;
        List<RiskEntry> activeRisks = new ArrayList<>();

        for (var entry : catalog.modules()) {
            String name = entry.name();
            if (conflictChecker.apply(name) != null) conflicts++;
            if (!KothRuntimeModules.implemented(name) || !KothRuntimeModules.enabled(name)) continue;
            enabledCount++;
            var score = KothBlatancy.score(name);
            peak = Math.max(peak, score.level());
            if (score.level() >= 6) riskyCount++;
            activeRisks.add(new RiskEntry(name, score.level(), score.label(), score.color()));
        }
        activeRisks.sort((a, b) -> b.level() != a.level()
            ? Integer.compare(b.level(), a.level())
            : KothCatalog.displayName(a.name()).compareToIgnoreCase(KothCatalog.displayName(b.name())));
        return new RiskReport(peak, enabledCount, riskyCount, conflicts, List.copyOf(activeRisks));
    }
}
