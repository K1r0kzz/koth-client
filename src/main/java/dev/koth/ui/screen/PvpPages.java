package dev.koth.ui.screen;

import dev.koth.module.KothRuntimeModules;
import dev.koth.ui.KothUiSounds;
import dev.koth.ui.screen.DashboardBase.Box;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * The OTHERS pages of the KOTH PvP GUI: Configs (search, create, config cards with Load / Update and a confirmed
 * delete), Friends (add field, friend rows with remove, empty state) and Themes (a two-column card grid that collapses
 * to one column: Main color, Accent color, Animation, Transparent, Sidebar speed).
 *
 * <p>The header matches the module pages: a toolbar row at {@code PAD} (where the module search sits) and the page
 * title at the same centre line, then a clipped, smoothly scrolling list. Every size comes from the frame's layout
 * system ({@link KothPvpGui#GRID} and friends) and every box is recomputed from {@code content} each frame, so the
 * pages reflow while the content width changes. Colours come from the frame palette, so Light and Dark both read.
 */
final class PvpPages {
    // ---- layout system (from the frame) ----
    static final int GRID = KothPvpGui.GRID, PAD = KothPvpGui.PAD, GAP = KothPvpGui.GAP;
    static final int R_CARD = KothPvpGui.RADIUS_CARD, R_PILL = KothPvpGui.RADIUS_PILL, R_CHIP = KothPvpGui.RADIUS_CHIP;
    static final int T_TITLE = KothPvpGui.TYPE_TITLE, T_HEADING = KothPvpGui.TYPE_HEADING, T_BODY = KothPvpGui.TYPE_BODY,
        T_LABEL = KothPvpGui.TYPE_LABEL, T_MICRO = KothPvpGui.TYPE_MICRO;

    // ---- page frame (same rows as the module pages) ----
    /** Header row: top at PAD, the module search's height; the title and the toolbar share its centre line. */
    static final int TOOLBAR_H = 8 * GRID;
    /** Space between the header row and the list. */
    static final int HEADER_GAP = 4 * GRID;
    static final int BOTTOM_PAD = 3 * GRID;
    /** Height of the fades at the clipped ends of a scrolled list. */
    static final int FADE = 4 * GRID;
    /** Room inside the clip so accent rings are never cut at the edges. */
    static final int INSET = GRID;

    // ---- controls ----
    static final int CARD_PAD = 4 * GRID;
    static final int CONTROL_H = 8 * GRID;
    static final int BUTTON_H = 6 * GRID;
    static final int ROW_H = 6 * GRID;
    static final int PILL_PAD_X = 3 * GRID;
    static final int ICON = 4 * GRID, ICON_SMALL = 3 * GRID, ICON_GAP = GRID + GRID / 2;
    static final int SEARCH_W = 60 * GRID, NAME_W = 50 * GRID, FIELD_MIN_W = 30 * GRID;
    static final int SWITCH_W = 9 * GRID, SWITCH_H = 5 * GRID;
    static final int KNOB = 3 * GRID;
    static final int EMPTY_ICON = 14 * GRID, EMPTY_TITLE = T_HEADING + GRID;

    // ---- Configs ----
    static final int CONFIG_MIN_W = 80 * GRID, CONFIG_H = 24 * GRID, THUMB = 16 * GRID;
    static final int CHIP_H = 4 * GRID;
    // ---- Friends ----
    static final int FRIEND_MIN_W = 70 * GRID, FRIEND_H = 16 * GRID, AVATAR = 8 * GRID;
    // ---- Themes ----
    static final int THEME_MIN_COL = 75 * GRID;
    /** Top of a theme card's body (below the icon, title and subtitle). */
    static final int BODY_TOP = 15 * GRID;
    static final int SWATCH = 6 * GRID, SWATCH_ROW = 8 * GRID, LABEL_ROW = 3 * GRID;
    static final int MAIN_H = BODY_TOP + CONTROL_H + CARD_PAD;
    static final int ANIM_H = BODY_TOP + CONTROL_H + GAP + ROW_H + CARD_PAD;
    static final int SLIDER_CARD_H = BODY_TOP + ROW_H + CARD_PAD;
    /** Accent card rows: swatches, Primary/Secondary labels, hex fields, gradient switch, gradient preview. */
    static final int ACCENT_LABELS = BODY_TOP + SWATCH_ROW + GAP;
    static final int ACCENT_FIELDS = ACCENT_LABELS + LABEL_ROW + GRID;
    static final int ACCENT_SWITCH = ACCENT_FIELDS + CONTROL_H + GAP;
    static final int ACCENT_BAR = ACCENT_SWITCH + ROW_H + 2 * GRID;
    static final int ACCENT_H = ACCENT_BAR + 2 * GRID + CARD_PAD;

    static final int RED = 0xFFEF4444;
    static final long CONFIRM_MS = 3000;
    static final int PRIMARY = 0, GHOST = 1, DANGER = 2;
    private static final String CONFIG_SEARCH_ID = "pvpPages.config-search";
    private static final String RENAME_ID = "pvpPages.rename-config";
    private static final String NEW_CONFIG_ID = "pvpPages.new-config";
    private static final String FRIEND_ID = "pvpPages.friend-name";
    static final DateTimeFormatter SAVED = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.ROOT);
    private static final int[] SWATCHES = {
        0xFF1A1A1A, 0xFFEF4444, 0xFFF97316, 0xFFEAB308, 0xFF22C55E, 0xFF06B6D4, 0xFF3B82F6, 0xFFA855F7, 0xFFEC4899
    };

    private final KothPvpGui gui;
    /** Hover easing values (keys prefixed "pvpPages."). */
    private final Map<String, Double> hovers = new HashMap<>();
    /** Eased positions that must not start from zero (segment pills, switches, loaded rings). */
    private final Map<String, Double> slides = new HashMap<>();
    /** Scroll targets per list. */
    private final Map<String, Integer> scrolls = new HashMap<>();
    private final Map<String, Float> capCache = new HashMap<>();
    /** Last tenth a slider passed (for the detent sound). */
    private final Map<String, Integer> detents = new HashMap<>();

    // ---- Configs state ----
    private String configSearch = "";
    private String newName = "";
    private String deleteArmed;
    private long deleteArmedAt;

    /** Config being renamed in its card, and the text typed so far. */
    private String renaming, renameText = "";
    /** Config waiting for an answer about unsaved changes. */
    private String pendingLoad;
    private final PvpOnline online;
    private static boolean uploadsChecked;

    // ---- Friends state ----
    private String friendName = "";

    /** Key of the slider being dragged (null when none). */
    private String dragKey;

    // ---- tooltip for this frame (drawn last on a page) ----
    private String tipText;
    private Box tipAnchor;

    PvpPages(KothPvpGui gui) {
        this.gui = gui;
        this.online = new PvpOnline(gui, this);
    }

    // =====================================================================
    // Configs
    // =====================================================================

    void drawConfigs(Box content) {
        beginPage();
        // Once per session: your uploads, so the cards of shared configs can offer their update.
        if (!uploadsChecked && dev.koth.config.KothCommunityConfigs.configured(gui.settings)) {
            uploadsChecked = true;
            dev.koth.config.KothCommunityConfigs.refreshMine(gui.settings);
        }
        if (online.communityTab) online.draw(content);
        else drawLocalConfigs(content);
        drawTip();
    }

    /** The row below the header: Your configs / Online / My uploads on the left; returns the free box on its right. */
    Box configTabs(Box content) {
        int x = content.x + PAD, w = content.w - PAD * 2, y = content.y + PAD + TOOLBAR_H + GAP;
        Box tabs = box(x, y, Math.min(84 * GRID, w), TOOLBAR_H);
        segmented("cfg.tabs", tabs, new String[] {"Your configs", "Online", "My uploads"}, null,
            !online.communityTab ? 0 : online.communityMine ? 2 : 1, index -> {
                online.communityTab = index > 0;
                online.communityMine = index == 2;
                gui.edit = null;
                renaming = null;
                pendingLoad = null;
                if (index == 1) online.communityRefresh(1);
                else if (index == 2) dev.koth.config.KothCommunityConfigs.refreshMine(gui.settings);
            });
        return box(tabs.right() + GAP, y, content.right() - PAD - tabs.right() - GAP, TOOLBAR_H);
    }

    /** A list area from {@code top} to the bottom of the page. */
    static Box viewportFrom(Box content, int top) {
        return box(content.x + PAD - INSET, top - INSET, content.w - (PAD - INSET) * 2, content.bottom() - BOTTOM_PAD - top + INSET);
    }

    /** Autosave, Import and the rest of the file tools, right-aligned in the tab row; what does not fit moves into More. */
    private void configTools(Box row, String loaded) {
        var prefs = gui.settings.preferences;
        int moreW = pillWidth("More", true, T_BODY), importW = pillWidth("Import", true, T_BODY);
        int saveW = gui.textWidth("Autosave", T_BODY, true) + GRID * 2 + SWITCH_W;
        Box more = box(row.right() - moreW, row.y, moreW, row.h);
        boolean showImport = row.w >= moreW + GRID * 2 + importW;
        boolean showSave = row.w >= moreW + importW + saveW + GRID * 8;
        if (row.w < moreW) return;
        pill("cfg.more", more, "More", "more", GHOST, true, () -> {
            List<String> options = new ArrayList<>();
            if (!showSave) options.add(prefs.configAutosave ? "Turn autosave off" : "Turn autosave on");
            options.add("Import from file");
            options.add("Export current setup");
            if (loaded != null) options.add("Export loaded config");
            options.add("Restore a backup");
            gui.showPopup(box(more.right() - 50 * GRID, more.y, 50 * GRID, more.h), null, options, chosen -> {
                switch (chosen) {
                    case "Import from file" -> online.configTransfer(null, false);
                    case "Export current setup" -> online.configTransfer(null, true);
                    case "Export loaded config" -> online.configTransfer(loaded, true);
                    case "Restore a backup" -> chooseBackup(more);
                    default -> toggleAutosave();
                }
            });
        });
        if (!showImport) return;
        Box load = box(more.x - GRID * 2 - importW, row.y, importW, row.h);
        pill("cfg.import", load, "Import", "save", GHOST, true, () -> online.configTransfer(null, false));
        if (over(load)) tip("Add a config from a .json file", load);
        if (!showSave) return;
        Box save = box(load.x - GRID * 4 - saveW, row.y, saveW, row.h);
        gui.text("Autosave", save.x, ty(save.y + save.h / 2, T_BODY, true), T_BODY, prefs.configAutosave ? gui.ink : gui.muted, true);
        switchControl("cfg.autosave", box(save.right() - SWITCH_W, save.y + (save.h - SWITCH_H) / 2, SWITCH_W, SWITCH_H), prefs.configAutosave, this::toggleAutosave);
        if (over(save)) tip(prefs.configAutosave ? "Changes are written into the loaded config" : "Changes stay out of the config until you press Update", save);
    }

    private void toggleAutosave() {
        var prefs = gui.settings.preferences;
        prefs.configAutosave = !prefs.configAutosave;
        gui.settings.save();
    }

    private void chooseBackup(Box anchor) {
        var backups = dev.koth.config.KothSafeMode.backups();
        if (backups.isEmpty()) {
            online.configNotice("No backups yet", "One is kept every 10 minutes while you change settings", false);
            return;
        }
        var labels = backups.stream().map(dev.koth.config.KothSafeMode.Backup::label).distinct().toList();
        gui.showPopup(box(anchor.right() - 50 * GRID, anchor.y, 50 * GRID, anchor.h), null, labels, chosen -> {
            var backup = backups.stream().filter(item -> item.label().equals(chosen)).findFirst().orElseThrow();
            try {
                int count = dev.koth.config.KothSafeMode.restore(gui.settings, backup);
                online.configNotice("Backup restored", count + (count == 1 ? " config added" : " configs added"), true);
            } catch (java.io.IOException failure) { online.configNotice("Restore failed", failure.getMessage(), false); }
        });
    }

    /** "Unsaved changes" bar: nothing is loaded until one of its buttons is pressed. */
    private void unsavedBar(Box bar, String loaded) {
        gui.plate(bar, R_CARD, gui.cardFill, gui.cardFill, DashboardBase.alpha(gui.accent, .55f));
        int by = bar.y + (bar.h - BUTTON_H) / 2;
        int saveW = pillWidth("Save & load", false, T_LABEL), dropW = pillWidth("Load anyway", false, T_LABEL), cancelW = pillWidth("Cancel", false, T_LABEL);
        Box save = box(bar.right() - GAP - saveW, by, saveW, BUTTON_H);
        Box drop = box(save.x - GRID * 2 - dropW, by, dropW, BUTTON_H);
        Box cancel = box(drop.x - GRID * 2 - cancelW, by, cancelW, BUTTON_H);
        String target = pendingLoad;
        String text = loaded == null ? "Your current setup is not saved in any config" : "“" + loaded + "” has changes you have not saved";
        int cy = bar.y + bar.h / 2;
        gui.text(gui.fit(text, cancel.x - GAP - bar.x - CARD_PAD, T_BODY, true), bar.x + CARD_PAD, ty(cy, T_BODY, true), T_BODY, gui.ink, true);
        pill("cfg.pending.cancel", cancel, "Cancel", null, GHOST, true, () -> pendingLoad = null);
        pill("cfg.pending.drop", drop, "Load anyway", null, DANGER, true, () -> { pendingLoad = null; loadNow(target); });
        if (over(drop)) tip("The unsaved changes are lost", drop);
        pill("cfg.pending.save", save, "Save & load", null, PRIMARY, true, () -> {
            try {
                if (loaded != null) gui.settings.overwriteConfig(loaded);
                else gui.settings.createConfig(dev.koth.config.KothConfigFiles.uniqueName("My setup", gui.settings.preferences.profiles));
            } catch (java.io.IOException failure) { online.configNotice("Save failed", failure.getMessage(), false); return; }
            pendingLoad = null;
            loadNow(target);
        });
    }

    /** Everything else you can do with one config. */
    private void configMenu(Box anchor, String name, boolean isLoaded) {
        boolean shared = !dev.koth.config.KothCommunityConfigs.publishedFrom(name).isEmpty();
        boolean linked = dev.koth.config.KothAutoConfig.linkedHere(gui.settings, name);
        List<String> options = new ArrayList<>();
        if (isLoaded) options.add("Discard changes");
        options.add("Rename");
        options.add("Share online");
        if (shared) options.add("Update online copy");
        options.add(linked ? "Stop loading on this server" : "Load on this server");
        options.add("Export to file");
        gui.showPopup(box(anchor.right() - 50 * GRID, anchor.y, 50 * GRID, anchor.h), null, options, chosen -> {
            switch (chosen) {
                case "Discard changes" -> loadNow(name);
                case "Rename" -> {
                    renaming = name;
                    renameText = name;
                    gui.edit = new DashboardBase.Edit(RENAME_ID, anchor, name, value -> renameText = value, () -> rename(name), 32);
                }
                case "Share online" -> { online.openPublish(name); }
                case "Update online copy" -> online.updatePublished(name, isLoaded);
                case "Export to file" -> online.configTransfer(name, true);
                default -> online.configNotice("Auto-load", dev.koth.config.KothAutoConfig.toggle(gui.settings, name),
                    !dev.koth.config.KothAutoConfig.current().isEmpty());
            }
        });
    }

    private void rename(String from) {
        String to = renameText.strip();
        if (!to.equals(from)) {
            String problem = gui.settings.configNameProblem(to, from);
            if (problem == null) {
                try {
                    gui.settings.renameConfig(from, to);
                    dev.koth.config.KothCommunityConfigs.renameLinks(from, to);
                } catch (java.io.IOException failure) { problem = failure.getMessage(); }
            }
            if (problem != null) {
                if (gui.edit != null) gui.edit.invalid = true;
                online.configNotice("Rename failed", problem, false);
                return;
            }
        }
        renaming = null;
        gui.edit = null;
    }

    private void drawLocalConfigs(Box content) {
        var prefs = gui.settings.preferences;
        if (renaming != null && (gui.edit == null || !RENAME_ID.equals(gui.edit.id))) renaming = null;
        if (deleteArmed != null && System.currentTimeMillis() - deleteArmedAt > CONFIRM_MS) deleteArmed = null;
        String loaded = prefs.loadedConfig != null && prefs.profiles.containsKey(prefs.loadedConfig) ? prefs.loadedConfig : null;

        // Header row like the module pages: title left; search, new config name and Create on the right. When the
        // row is narrow the search gives way first.
        int top = content.y + PAD;
        int titleW = gui.textWidth("Configs", T_TITLE, true);
        int createW = pillWidth("Create", true, T_BODY);
        int rest = content.w - PAD * 2 - titleW - GAP * 2 - createW - GRID * 2;
        int nameW, searchW;
        if (rest >= FIELD_MIN_W * 2 + GRID * 2) {
            nameW = Math.min(NAME_W, (rest - GRID * 2) / 2);
            searchW = Math.min(SEARCH_W, rest - GRID * 2 - nameW);
        } else {
            nameW = Math.min(NAME_W, Math.max(0, rest));
            searchW = 0;
        }
        Box create = box(content.right() - PAD - createW, top, createW, TOOLBAR_H);
        Box name = box(create.x - GRID * 2 - nameW, top, nameW, TOOLBAR_H);
        Box search = box(name.x - GRID * 2 - searchW, top, searchW, TOOLBAR_H);
        if (searchW >= CONTROL_H) {
            input(CONFIG_SEARCH_ID, search, configSearch, "Search...", 32, true, value -> {
                configSearch = value;
                scrolls.put("configs", 0);
            }, () -> gui.edit = null);
        }
        input(NEW_CONFIG_ID, name, newName, "New config name", 32, false, value -> newName = value, this::createConfig);
        pill("cfg.create", create, "Create", "plus", PRIMARY, !newName.isBlank(), this::createConfig);
        if (over(create)) tip(newName.isBlank() ? "Type a name first" : "Save the current setup as " + newName.strip(), create);

        int count = prefs.profiles.size();
        int controlsX = searchW >= CONTROL_H ? search.x : nameW >= CONTROL_H ? name.x : create.x;
        header(content, "Configs", count == 0 ? null : count == 1 ? "1 config" : count + " configs", controlsX - CARD_PAD);

        String query = searchW >= CONTROL_H ? configSearch.strip().toLowerCase(Locale.ROOT) : "";
        List<String> names = new ArrayList<>();
        for (String config : prefs.profiles.keySet()) if (query.isEmpty() || config.toLowerCase(Locale.ROOT).contains(query)) names.add(config);

        configTools(configTabs(content), loaded);
        int listTop = content.y + PAD + TOOLBAR_H + GAP + TOOLBAR_H + GAP;
        if (pendingLoad != null && !prefs.profiles.containsKey(pendingLoad)) pendingLoad = null;
        if (pendingLoad != null) {
            unsavedBar(box(content.x + PAD, listTop, content.w - PAD * 2, 11 * GRID), loaded);
            listTop += 11 * GRID + GAP;
        }
        Box view = viewportFrom(content, listTop);
        if (names.isEmpty()) {
            if (count == 0) emptyState(view, "No configs yet", "Name your current setup above and press Create.");
            else emptyState(view, "No configs match “" + query + "”", "Try a different name.");
            return;
        }

        int innerW = view.w - INSET * 2;
        int columns = columns(innerW, CONFIG_MIN_W);
        int cardW = (innerW - GAP * (columns - 1)) / columns;
        int rows = (names.size() + columns - 1) / columns;
        int total = rows * CONFIG_H + (rows - 1) * GAP + INSET * 2;
        int shown = scroll("configs", view, total);
        clipped(view, () -> {
            for (int i = 0; i < names.size(); i++) {
                int column = i % columns, row = i / columns;
                Box card = box(view.x + INSET + column * (cardW + GAP), view.y + INSET - shown + row * (CONFIG_H + GAP), cardW, CONFIG_H);
                if (card.bottom() < view.y || card.y > view.bottom()) continue;
                String config = names.get(i);
                configCard(card, config, config.equals(loaded));
            }
        });
        edgeFades(view, shown, total);
        scrollBar("configs", view, shown, total);
    }

    private void configCard(Box card, String name, boolean isLoaded) {
        var prefs = gui.settings.preferences;
        float h = hover("cfg.card." + name, over(card));
        float on = (float) slide("cfg.loaded." + name, isLoaded ? 1 : 0);
        int fill = blend(gui.cardFill, gui.cardHover, h);
        int border = blend(blend(gui.cardBorder, DashboardBase.alpha(gui.accent, .35f), h), gui.accent, on);
        gui.plate(card, R_CARD, fill, fill, border);
        // The loaded config: a second ring inside the first, so its outline reads as 2 px of accent.
        if (on > .01f) ring(card, 1, R_CARD - 1, DashboardBase.alpha(gui.accent, on));

        Box thumb = box(card.x + CARD_PAD, card.y + CARD_PAD, THUMB, THUMB);
        thumbnail(thumb);
        int textX = thumb.right() + CARD_PAD;
        int nameCy = card.y + CARD_PAD + BUTTON_H / 2;
        int actionCy = thumb.bottom() - BUTTON_H / 2;
        int metaCy = (nameCy + actionCy) / 2;

        // Delete (top right): the first click arms it and it widens into a red "Delete"; a second click deletes.
        boolean armed = name.equals(deleteArmed);
        float arm = (float) slide("cfg.arm." + name, armed ? 1 : 0);
        String confirm = "Delete";
        int confirmW = gui.textWidth(confirm, T_LABEL, true) + GRID * 2;
        int trashW = BUTTON_H + Math.round(confirmW * arm);
        Box trash = box(card.right() - CARD_PAD - trashW, card.y + CARD_PAD, trashW, BUTTON_H);
        boolean overTrash = over(trash);
        float th = Math.max(hover("cfg.trash." + name, overTrash), arm);
        if (th > .01f) {
            double pulse = armed && gui.settings.preferences.motion ? .5 + .5 * Math.sin(gui.frameTime / 1_000_000_000.0 * 6) : 1;
            int tint = DashboardBase.alpha(RED, .10f * th + .06f * arm * (float) pulse);
            gui.plate(trash, R_CHIP, tint, tint, DashboardBase.alpha(RED, .45f * arm));
        }
        int trashIcon = ICON_SMALL + 2;
        icon("trash", trash.x + (BUTTON_H - trashIcon) / 2, trash.y + (BUTTON_H - trashIcon) / 2, trashIcon,
            blend(DashboardBase.alpha(RED, .70f), RED, th));
        if (arm > .3f) {
            String label = gui.fit(confirm, trash.w - BUTTON_H - GRID, T_LABEL, true);
            gui.text(label, trash.x + BUTTON_H - GRID / 2, ty(trash.y + trash.h / 2, T_LABEL, true), T_LABEL,
                DashboardBase.alpha(RED, Math.clamp((arm - .3f) / .7f, 0f, 1f)), true);
        }
        gui.tap(trash, () -> {
            if (name.equals(deleteArmed) && System.currentTimeMillis() - deleteArmedAt <= CONFIRM_MS) {
                deleteArmed = null;
                deleteConfig(name);
            } else {
                deleteArmed = name;
                deleteArmedAt = System.currentTimeMillis();
                KothUiSounds.click();
            }
        }, null);
        if (overTrash) tip(armed ? "Click again to delete " + name : "Delete", trash);

        Box menu = box(trash.x - GRID - BUTTON_H, trash.y, BUTTON_H, BUTTON_H);
        iconButton("cfg.menu." + name, menu, "more", () -> configMenu(menu, name, isLoaded));
        if (over(menu)) tip("Rename, share, export and more", menu);

        // Name, with a "Loaded" chip on the loaded config; a text field while it is being renamed.
        int nameRoom = menu.x - GRID * 2 - textX;
        String chip = "Loaded";
        int chipW = gui.textWidth(chip, T_MICRO, true) + GRID * 3;
        boolean showChip = isLoaded && nameRoom > chipW + GRID * 10;
        if (name.equals(renaming)) {
            input(RENAME_ID, box(textX, card.y + CARD_PAD - GRID, nameRoom, BUTTON_H), renameText, "Config name", 32, false,
                value -> renameText = value, () -> rename(name));
            showChip = false;
        }
        String shownName = name.equals(renaming) ? "" : gui.fit(name, nameRoom - (showChip ? chipW + GRID * 2 : 0), T_HEADING, true);
        gui.text(shownName, textX, ty(nameCy, T_HEADING, true), T_HEADING, gui.ink, true);
        if (showChip) {
            Box tag = box(textX + gui.textWidth(shownName, T_HEADING, true) + GRID * 2, nameCy - CHIP_H / 2, chipW, CHIP_H);
            int tagFill = DashboardBase.alpha(gui.accent, .16f);
            gui.plate(tag, R_CHIP, tagFill, tagFill, DashboardBase.alpha(gui.accent, .35f));
            gui.text(chip, tag.x + (tag.w - gui.textWidth(chip, T_MICRO, true)) / 2, ty(nameCy, T_MICRO, true), T_MICRO, accentText(), true);
        }

        // Meta: enabled modules, last saved.
        int metaX = textX + ICON_SMALL + ICON_GAP;
        int modules = gui.settings.enabledModules(name);
        icon("layers", textX, metaCy - ICON_SMALL / 2, ICON_SMALL, gui.muted);
        var servers = dev.koth.config.KothAutoConfig.servers(gui.settings, name);
        var uploads = dev.koth.config.KothCommunityConfigs.publishedFrom(name);
        String extra = (servers.isEmpty() ? "" : " · auto on " + dev.koth.config.KothAutoConfig.place(servers.getFirst()))
            + (uploads.isEmpty() ? "" : " · shared v" + uploads.getFirst().version());
        gui.text(gui.fit(modules + (modules == 1 ? " module on" : " modules on") + extra, card.right() - CARD_PAD - metaX, T_LABEL, false),
            metaX, ty(metaCy, T_LABEL, false), T_LABEL, gui.muted, false);

        boolean loadedNow = isLoaded;
        String actionLabel = loadedNow ? "Update" : "Load";
        int actionW = pillWidth(actionLabel, true, T_LABEL);
        Box action = box(card.right() - CARD_PAD - actionW, actionCy - BUTTON_H / 2, actionW, BUTTON_H);
        Long saved = prefs.configSaved.get(name);
        String date = saved == null || saved <= 0 ? "Not saved yet" : SAVED.format(Instant.ofEpochMilli(saved).atZone(ZoneId.systemDefault()));
        icon("clock", textX, actionCy - ICON_SMALL / 2, ICON_SMALL, gui.muted);
        gui.text(gui.fit(date, action.x - GRID * 2 - metaX, T_LABEL, false), metaX, ty(actionCy, T_LABEL, false), T_LABEL, gui.muted, false);

        pill("cfg.action." + name, action, actionLabel, loadedNow ? "save" : "play", PRIMARY, true, () -> {
            if (loadedNow) overwrite(name);
            else loadConfig(name);
        });
        if (over(action)) tip(loadedNow ? "Save the current setup into " + name : "Apply " + name, action);
    }

    /** Loads a config, unless that would lose changes: then it asks first. */
    private void loadConfig(String name) {
        if (gui.settings.unsavedChanges()) {
            pendingLoad = name;
            KothUiSounds.reject();
        } else loadNow(name);
    }

    /** A small square button with only an icon. */
    void iconButton(String key, Box b, String iconName, Runnable action) {
        float h = hover("icon." + key, over(b));
        int tint = DashboardBase.alpha(gui.ink, .08f * h);
        if (h > .01f) gui.plate(b, R_CHIP, tint, tint, 0);
        int size = ICON_SMALL + 2;
        icon(iconName, b.x + (b.w - size) / 2, b.y + (b.h - size) / 2, size, blend(gui.muted, gui.ink, h));
        gui.tap(b, action, null);
    }

    private void loadNow(String name) {
        try {
            boolean ok = gui.settings.loadConfig(name);
            int issues = gui.settings.lastApplyProblems.size();
            gui.settings.notices.add("pvp-config", !ok ? "Could not load " + name + ", rolled back"
                : issues == 0 ? "Config " + name + " loaded"
                : "Config " + name + " loaded (" + issues + " skipped)", ok && issues == 0);
            if (ok) KothUiSounds.panelOpen();
            else KothUiSounds.reject();
        } catch (java.io.IOException failure) {
            gui.settings.notices.add("pvp-config-err", "Could not load " + name + ": " + failure.getMessage(), false);
            KothUiSounds.reject();
        }
    }

    private void overwrite(String name) {
        try {
            gui.settings.overwriteConfig(name);
            gui.settings.notices.add("pvp-config", "Config " + name + " updated", true);
            KothUiSounds.sparkle();
        } catch (java.io.IOException failure) {
            gui.settings.notices.add("pvp-config-err", "Save failed: " + failure.getMessage(), false);
            KothUiSounds.reject();
        }
    }

    private void deleteConfig(String name) {
        try {
            gui.settings.deleteConfig(name);
            gui.settings.notices.add("pvp-config", "Config " + name + " deleted", true);
            KothUiSounds.panelClose();
        } catch (java.io.IOException failure) {
            gui.settings.notices.add("pvp-config-err", "Delete failed: " + failure.getMessage(), false);
            KothUiSounds.reject();
        }
    }

    private void createConfig() {
        String clean = newName.strip();
        String problem = gui.settings.configNameProblem(clean, null);
        if (problem != null) {
            if (gui.edit != null && NEW_CONFIG_ID.equals(gui.edit.id)) gui.edit.invalid = true;
            gui.settings.notices.add("pvp-config-err", problem, false);
            KothUiSounds.reject();
            return;
        }
        try {
            gui.settings.createConfig(clean);
            newName = "";
            if (gui.edit != null && NEW_CONFIG_ID.equals(gui.edit.id)) gui.edit = null;
            gui.settings.notices.add("pvp-config", "Created config: " + clean, true);
            KothUiSounds.sparkle();
        } catch (java.io.IOException failure) {
            gui.settings.notices.add("pvp-config-err", failure.getMessage(), false);
            KothUiSounds.reject();
        }
    }

    // =====================================================================
    // Friends
    // =====================================================================

    void drawFriends(Box content) {
        beginPage();
        // Header row like the module pages: title left; the add field (where the search sits) and Add on the right.
        int top = content.y + PAD;
        int titleW = gui.textWidth("Friends", T_TITLE, true);
        int addW = pillWidth("Add", true, T_BODY);
        int fieldW = Math.min(SEARCH_W, Math.max(0, content.w - PAD * 2 - titleW - GAP * 2 - addW - GRID * 2));
        Box add = box(content.right() - PAD - addW, top, addW, TOOLBAR_H);
        Box field = box(add.x - GRID * 2 - fieldW, top, fieldW, TOOLBAR_H);
        input(FRIEND_ID, field, friendName, "Player name", 16, false, value -> friendName = value, this::addFriend);
        pill("friend.add", add, "Add", "user-plus", PRIMARY, !friendName.isBlank(), this::addFriend);
        if (over(add)) tip(friendName.isBlank() ? "Type a player name first" : "Add " + friendName.strip() + " to friends", add);

        List<String> friends = KothRuntimeModules.friends();
        header(content, "Friends", friends.isEmpty() ? null : friends.size() == 1 ? "1 friend" : friends.size() + " friends",
            (fieldW >= CONTROL_H ? field.x : add.x) - CARD_PAD);

        Box view = viewport(content);
        if (friends.isEmpty()) {
            emptyState(view, "You don't have any friends", "Add a player by name above. Friends are never targeted.");
            drawTip();
            return;
        }

        int innerW = view.w - INSET * 2;
        int columns = columns(innerW, FRIEND_MIN_W);
        int rowW = (innerW - GAP * (columns - 1)) / columns;
        int rows = (friends.size() + columns - 1) / columns;
        int total = rows * FRIEND_H + (rows - 1) * GAP + INSET * 2;
        int shown = scroll("friends", view, total);
        clipped(view, () -> {
            for (int i = 0; i < friends.size(); i++) {
                int column = i % columns, row = i / columns;
                Box card = box(view.x + INSET + column * (rowW + GAP), view.y + INSET - shown + row * (FRIEND_H + GAP), rowW, FRIEND_H);
                if (card.bottom() < view.y || card.y > view.bottom()) continue;
                friendRow(card, friends.get(i));
            }
        });
        edgeFades(view, shown, total);
        scrollBar("friends", view, shown, total);
        drawTip();
    }

    private void friendRow(Box card, String name) {
        float h = hover("friend.card." + name, over(card));
        int fill = blend(gui.cardFill, gui.cardHover, h);
        gui.plate(card, R_CARD, fill, fill, blend(gui.cardBorder, DashboardBase.alpha(gui.accent, .35f), h));

        // Avatar: the initial in an accent circle.
        Box avatar = box(card.x + CARD_PAD, card.y + (card.h - AVATAR) / 2, AVATAR, AVATAR);
        int avatarFill = DashboardBase.alpha(gui.accent, .18f + .06f * h);
        gui.plate(avatar, AVATAR / 2, avatarFill, avatarFill, DashboardBase.alpha(gui.accent, .45f));
        String initial = name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
        int cy = avatar.y + avatar.h / 2;
        gui.text(initial, avatar.x + (avatar.w - gui.textWidth(initial, T_HEADING, true)) / 2, ty(cy, T_HEADING, true), T_HEADING,
            accentText(), true);

        int removeW = pillWidth("Remove", true, T_LABEL);
        Box remove = box(card.right() - CARD_PAD - removeW, card.y + (card.h - BUTTON_H) / 2, removeW, BUTTON_H);
        int textX = avatar.right() + GAP;
        int room = remove.x - GRID * 2 - textX;
        int nameCy = card.y + card.h / 2 - GRID * 2 - GRID / 2;
        int subCy = card.y + card.h / 2 + GRID * 2 + GRID / 2;
        gui.text(gui.fit(name, room, T_HEADING, true), textX, ty(nameCy, T_HEADING, true), T_HEADING, gui.ink, true);
        gui.text(gui.fit("Friend, never targeted", room, T_LABEL, false), textX, ty(subCy, T_LABEL, false), T_LABEL, gui.muted, false);

        pill("friend.remove." + name, remove, "Remove", "x", DANGER, true, () -> {
            if (KothRuntimeModules.setFriend(name, false)) {
                gui.settings.notices.add("pvp-friend", "Removed " + name + " from friends", true);
                KothUiSounds.panelClose();
            } else {
                gui.settings.notices.add("pvp-friend-err", "Could not remove " + name, false);
                KothUiSounds.reject();
            }
        });
    }

    private void addFriend() {
        String name = friendName.strip();
        if (!name.matches("[A-Za-z0-9_.\\-]{1,16}")) {
            if (gui.edit != null && FRIEND_ID.equals(gui.edit.id)) gui.edit.invalid = true;
            gui.settings.notices.add("pvp-friend-err", name.isEmpty() ? "Type a player name first" : "That is not a valid player name", false);
            KothUiSounds.reject();
            return;
        }
        for (String friend : KothRuntimeModules.friends()) {
            if (friend.equalsIgnoreCase(name)) {
                gui.settings.notices.add("pvp-friend-err", friend + " is already a friend", false);
                KothUiSounds.reject();
                return;
            }
        }
        if (KothRuntimeModules.setFriend(name, true)) {
            gui.settings.notices.add("pvp-friend", "Added " + name + " to friends", true);
            friendName = "";
            if (gui.edit != null && FRIEND_ID.equals(gui.edit.id)) gui.edit.set("");
            KothUiSounds.sparkle();
        } else {
            gui.settings.notices.add("pvp-friend-err", "Could not add " + name, false);
            KothUiSounds.reject();
        }
    }

    // =====================================================================
    // Themes
    // =====================================================================

    void drawThemes(Box content) {
        beginPage();
        var prefs = gui.settings.preferences;
        // While the colour picker for Primary / Secondary is open, its colour applies live.
        if (gui.colorPicker != null && gui.colorPicker.rgb() != gui.colorPicker.saved) {
            if ("Primary color".equals(gui.colorPicker.label)) prefs.pvpAccent = gui.colorPicker.rgb() | 0xFF000000;
            else if ("Secondary color".equals(gui.colorPicker.label)) prefs.pvpAccent2 = gui.colorPicker.rgb() | 0xFF000000;
        }
        header(content, "Themes", null, content.right() - PAD);

        Box view = viewport(content);
        int innerW = view.w - INSET * 2;
        int columns = innerW >= THEME_MIN_COL * 2 + GAP ? 2 : 1;
        int colW = (innerW - GAP * (columns - 1)) / columns;

        // Masonry: each card goes to the shorter column; in one column they stack in this order.
        int[] heights = {MAIN_H, ACCENT_H, ANIM_H, MAIN_H, SLIDER_CARD_H, SLIDER_CARD_H};
        int[] px = new int[heights.length], py = new int[heights.length];
        int[] columnY = new int[columns];
        for (int i = 0; i < heights.length; i++) {
            int column = 0;
            for (int c = 1; c < columns; c++) if (columnY[c] < columnY[column]) column = c;
            px[i] = column * (colW + GAP);
            py[i] = columnY[column];
            columnY[column] += heights[i] + GAP;
        }
        int tallest = 0;
        for (int y : columnY) tallest = Math.max(tallest, y);
        int total = tallest - GAP + INSET * 2;
        int shown = scroll("themes", view, total);

        clipped(view, () -> {
            for (int i = 0; i < heights.length; i++) {
                Box card = box(view.x + INSET + px[i], view.y + INSET - shown + py[i], colW, heights[i]);
                if (card.bottom() < view.y || card.y > view.bottom()) continue;
                switch (i) {
                    case 0 -> mainColorCard(card);
                    case 1 -> accentCard(card);
                    case 2 -> animationCard(card);
                    case 3 -> fontCard(card);
                    case 4 -> {
                        themeCard(card, "transparent", "cube", "Transparent", "Make the GUI see-through.");
                        sliderRow("opacity", body(card, BODY_TOP, ROW_H), "Opacity", prefs.pvpOpacity, 20, 100, 1, "%",
                            value -> prefs.pvpOpacity = (int) Math.round(value));
                    }
                    default -> {
                        themeCard(card, "sidebar", "cube", "Sidebar speed", "How fast the sidebar expands.");
                        sliderRow("sidebar-speed", body(card, BODY_TOP, ROW_H), "Speed", prefs.pvpSidebarSpeed, 50, 600, 10, "ms",
                            value -> prefs.pvpSidebarSpeed = (int) Math.round(value));
                    }
                }
            }
        });
        edgeFades(view, shown, total);
        scrollBar("themes", view, shown, total);
        drawTip();
    }

    /** Card frame with an icon, a title and a muted subtitle; hover eases the fill and the border. */
    private void themeCard(Box b, String key, String iconName, String title, String subtitle) {
        float h = hover("theme.card." + key, over(b));
        int fill = blend(gui.cardFill, gui.cardHover, h * .6f);
        gui.plate(b, R_CARD, fill, fill, blend(gui.cardBorder, DashboardBase.alpha(gui.accent, .28f), h));
        int iconX = b.x + CARD_PAD, iconY = b.y + CARD_PAD;
        if ("wheel".equals(iconName)) {
            int size = pixels(ICON);
            gui.bitmap("pvpPages/wheel/" + size, iconX, iconY, ICON, ICON, 0xFFFFFFFF, () -> paintWheel(size));
        } else {
            icon(iconName, iconX, iconY, ICON, blend(gui.muted, gui.ink, .55f));
        }
        int titleX = iconX + ICON + GRID * 2;
        gui.text(gui.fit(title, b.right() - CARD_PAD - titleX, T_HEADING, true), titleX, ty(iconY + ICON / 2, T_HEADING, true),
            T_HEADING, gui.ink, true);
        gui.text(gui.fit(subtitle, b.w - CARD_PAD * 2, T_BODY, false), iconX, ty(b.y + BODY_TOP - CARD_PAD, T_BODY, false),
            T_BODY, gui.muted, false);
    }

    /** A full-width row of a card's body, {@code offset} below the card's top. */
    private static Box body(Box card, int offset, int height) {
        return box(card.x + CARD_PAD, card.y + offset, card.w - CARD_PAD * 2, height);
    }

    private void mainColorCard(Box b) {
        var prefs = gui.settings.preferences;
        themeCard(b, "main", "cube", "Main color", "Choose the main GUI theme.");
        segmented("main", body(b, BODY_TOP, CONTROL_H), new String[] {"Light", "Dark"}, new String[] {"sun", "moon"},
            prefs.pvpLight ? 0 : 1, index -> {
                prefs.pvpLight = index == 0;
                gui.settings.save();
            });
    }

    private static final String[] FONTS = {"Manrope", "Inter", "DM Sans"};

    private void fontCard(Box b) {
        var prefs = gui.settings.preferences;
        themeCard(b, "font", "cube", "Font", "Typeface of the GUI.");
        int index = Math.max(0, java.util.Arrays.asList(FONTS).indexOf(prefs.pvpFont));
        segmented("font", body(b, BODY_TOP, CONTROL_H), FONTS, null, index, chosen -> {
            prefs.pvpFont = FONTS[chosen];
            gui.settings.save();
        });
    }

    private void animationCard(Box b) {
        var prefs = gui.settings.preferences;
        themeCard(b, "animation", "cube", "Animation", "GUI open and close animation.");
        segmented("animation", body(b, BODY_TOP, CONTROL_H), new String[] {"Fade", "Tilt"}, null,
            "Tilt".equals(prefs.pvpAnimation) ? 1 : 0, index -> {
                prefs.pvpAnimation = index == 1 ? "Tilt" : "Fade";
                gui.settings.save();
            });
        sliderRow("anim-speed", body(b, BODY_TOP + CONTROL_H + GAP, ROW_H), "Speed", prefs.pvpAnimSpeed, 100, 1000, 10, "ms",
            value -> prefs.pvpAnimSpeed = (int) Math.round(value));
    }

    private void accentCard(Box b) {
        var prefs = gui.settings.preferences;
        themeCard(b, "accent", "wheel", "Accent color", "Accent color of the GUI.");

        // Swatches, spread over the full width; the selected one gets an eased ring.
        Box row = body(b, BODY_TOP, SWATCH_ROW);
        double step = (row.w - SWATCH) / (double) (SWATCHES.length - 1);
        int half = Math.max(SWATCH / 2, Math.min(SWATCH_ROW / 2, (int) Math.floor(step / 2)));
        int cy = row.y + row.h / 2;
        for (int i = 0; i < SWATCHES.length; i++) {
            int color = SWATCHES[i];
            int cx = row.x + SWATCH / 2 + (int) Math.round(step * i);
            Box hit = box(cx - half, row.y, half * 2, row.h);
            boolean selected = (prefs.pvpAccent & 0xFFFFFF) == (color & 0xFFFFFF);
            float h = hover("swatch." + i, over(hit));
            float sel = (float) slide("swatch.sel." + i, selected ? 1 : 0);
            boolean neutral = DashboardBase.luminance(color) < .15f;
            int ringColor = neutral ? gui.ink : color;
            int ringD = SWATCH + GRID * 2;
            if (sel > .01f) {
                Box ringBox = box(cx - ringD / 2, cy - ringD / 2, ringD, ringD);
                ring(ringBox, 0, ringD / 2, DashboardBase.alpha(ringColor, sel));
                ring(ringBox, 1, ringD / 2 - 1, DashboardBase.alpha(ringColor, sel));
            } else if (h > .01f) {
                ring(box(cx - ringD / 2, cy - ringD / 2, ringD, ringD), 0, ringD / 2, DashboardBase.alpha(ringColor, .45f * h));
            }
            int s = SWATCH - Math.round(GRID * sel) + Math.round(2 * h * (1 - sel));
            int edge = neutral ? (gui.light ? 0x26000000 : 0x2EFFFFFF) : 0;
            gui.plate(box(cx - s / 2, cy - s / 2, s, s), s / 2, color, color, edge);
            gui.tap(hit, () -> {
                prefs.pvpAccent = color;
                prefs.pvpAccent2 = secondaryFor(color);
                gui.settings.save();
                KothUiSounds.click();
            }, null);
        }

        // Primary / Secondary.
        Box labels = body(b, ACCENT_LABELS, LABEL_ROW);
        int halfW = (labels.w - GAP) / 2;
        int labelCy = labels.y + labels.h / 2;
        gui.text("Primary", labels.x, ty(labelCy, T_LABEL, false), T_LABEL, gui.muted, false);
        gui.text("Secondary", labels.x + halfW + GAP, ty(labelCy, T_LABEL, false), T_LABEL, gui.muted, false);
        Box fields = body(b, ACCENT_FIELDS, CONTROL_H);
        hexField("primary", box(fields.x, fields.y, halfW, fields.h), "Primary color", prefs.pvpAccent | 0xFF000000,
            value -> prefs.pvpAccent = value);
        hexField("secondary", box(fields.x + halfW + GAP, fields.y, halfW, fields.h), "Secondary color", prefs.pvpAccent2 | 0xFF000000,
            value -> prefs.pvpAccent2 = value);

        // Animation gradient: switch, then a live preview bar.
        Box toggleRow = body(b, ACCENT_SWITCH, ROW_H);
        int toggleCy = toggleRow.y + toggleRow.h / 2;
        Box toggle = box(toggleRow.right() - SWITCH_W, toggleCy - SWITCH_H / 2, SWITCH_W, SWITCH_H);
        gui.text(gui.fit("Animation gradient", toggle.x - GAP - toggleRow.x, T_BODY, true), toggleRow.x, ty(toggleCy, T_BODY, true),
            T_BODY, gui.ink, true);
        switchControl("gradient", toggle, prefs.pvpGradient, () -> {
            prefs.pvpGradient = !prefs.pvpGradient;
            gui.settings.save();
        });
        gradientBar(body(b, ACCENT_BAR, 2 * GRID));
    }

    private void hexField(String key, Box field, String label, int color, IntConsumer set) {
        boolean open = gui.colorPicker != null && label.equals(gui.colorPicker.label);
        boolean hovered = over(field);
        float h = hover("hex." + key, hovered || open);
        int fill = well(h);
        int border = open ? DashboardBase.alpha(gui.accent, .70f) : blend(fieldBorder(), DashboardBase.alpha(gui.accent, .45f), h);
        gui.plate(field, R_PILL, fill, fill, border);
        int cy = field.y + field.h / 2;
        gui.plate(box(field.x + GAP, cy - ICON_SMALL / 2, ICON_SMALL, ICON_SMALL), ICON_SMALL / 2, color, color,
            gui.light ? 0x1F000000 : 0x26FFFFFF);
        String hex = String.format(Locale.ROOT, "%06X", color & 0xFFFFFF);
        int textX = field.x + GAP + ICON_SMALL + GRID * 2;
        gui.text(gui.fit(hex, field.right() - GRID * 2 - textX, T_BODY, true), textX, ty(cy, T_BODY, true), T_BODY, gui.ink, true);
        gui.tap(field, () -> {
            if (open) { gui.closeColorPicker(); return; }
            gui.popup = null;
            gui.edit = null;
            gui.colorPicker = new DashboardBase.ColorPicker(field, label, color, json -> {
                int parsed = DashboardBase.color(json.getAsString(), color);
                set.accept(parsed | 0xFF000000);
                gui.settings.save();
            }, false);
            KothUiSounds.panelOpen();
        }, null);
        if (hovered && !open) tip("Pick the " + label.toLowerCase(Locale.ROOT), field);
    }

    private void gradientBar(Box bar) {
        int r = bar.h / 2;
        int left = gui.accentAt(0), right = gui.accentAt(1);
        gui.plate(box(bar.x, bar.y, bar.h, bar.h), r, left, left, 0);
        gui.plate(box(bar.right() - bar.h, bar.y, bar.h, bar.h), r, right, right, 0);
        int from = bar.x + r, to = bar.right() - r;
        for (int sx = from; sx < to; sx += 3) {
            int w = Math.min(3, to - sx);
            double t = (sx + w / 2.0 - bar.x) / Math.max(1.0, bar.w);
            gui.fill(sx, bar.y, w, bar.h, gui.accentAt(t));
        }
    }

    // =====================================================================
    // Client Settings
    // =====================================================================

    static final String CLIENT_SETTINGS = "Client Settings";
    private static final int TWO_ROWS_H = BODY_TOP + ROW_H + 2 * GRID + ROW_H + CARD_PAD;
    private static final int BUTTONS_H = BODY_TOP + CONTROL_H + CARD_PAD;

    /** Interface, streamproof, backup and reset cards, then the client's own modules (sounds, notifications, Discord...). */
    void drawClientSettings(Box content, PvpModuleGrid grid) {
        beginPage();
        header(content, CLIENT_SETTINGS, null, content.right() - PAD);
        Box view = viewport(content);
        var modules = gui.modules(CLIENT_SETTINGS);
        int innerW = view.w - INSET * 2;
        int columns = innerW >= THEME_MIN_COL * 2 + GAP ? 2 : 1;
        int colW = (innerW - GAP * (columns - 1)) / columns;
        int[] heights = {TWO_ROWS_H, TWO_ROWS_H, BUTTONS_H, BUTTONS_H};
        int cardsH = 0;
        int[] tops = new int[heights.length];
        // Cards side by side have the same height, so they sit in plain rows.
        for (int i = 0; i < heights.length; i += columns) {
            for (int c = 0; c < columns; c++) tops[i + c] = cardsH;
            cardsH += heights[i] + GAP;
        }
        int labelTop = cardsH + GRID, listTop = labelTop + 6 * GRID;
        int rows = (modules.size() + columns - 1) / columns, cardH = PvpModuleGrid.TALL_CARD_H;
        int total = INSET * 2 + (rows == 0 ? cardsH - GAP : listTop + rows * (cardH + GAP) - GAP);
        int shown = scroll("client-settings", view, total);
        int left = view.x + INSET, top = view.y + INSET - shown;
        boolean hoverable = view.has(gui.mouseX, gui.mouseY);

        clipped(view, () -> {
            for (int i = 0; i < heights.length; i++) {
                Box card = box(left + i % columns * (colW + GAP), top + tops[i], colW, heights[i]);
                if (card.bottom() < view.y || card.y > view.bottom()) continue;
                switch (i) {
                    case 0 -> interfaceCard(card);
                    case 1 -> streamproofCard(card);
                    case 2 -> backupCard(card);
                    default -> resetCard(card);
                }
            }
            if (rows > 0) gui.text("Client modules", left, ty(top + labelTop + 2 * GRID, T_HEADING, true), T_HEADING, gui.ink, true);
            for (int i = 0; i < modules.size(); i++) {
                Box card = box(left + i % columns * (colW + GAP), top + listTop + i / columns * (cardH + GAP), colW, cardH);
                if (card.bottom() < view.y || card.y > view.bottom()) continue;
                grid.card(card, modules.get(i), hoverable);
            }
        });
        edgeFades(view, shown, total);
        scrollBar("client-settings", view, shown, total);
        drawTip();
    }

    private void interfaceCard(Box b) {
        var prefs = gui.settings.preferences;
        themeCard(b, "interface", "sliders", "Interface", "Menu animations and sounds.");
        switchRow("motion", body(b, BODY_TOP, ROW_H), "Animations", prefs.motion, () -> {
            prefs.motion = !prefs.motion;
            gui.settings.save();
        });
        sliderRow("ui-volume", body(b, BODY_TOP + ROW_H + 2 * GRID, ROW_H), "Sound volume", prefs.uiVolume, 0, 200, 5, "%",
            value -> prefs.uiVolume = (int) Math.round(value));
    }

    private void streamproofCard(Box b) {
        var prefs = gui.settings.preferences;
        boolean active = dev.koth.hud.KothCapture.active();
        themeCard(b, "streamproof", "layers", "Streamproof",
            active ? dev.koth.hud.KothCapture.status() : "Hides KOTH from recordings. Switches to windowed mode.");
        switchRow("streamproof", body(b, BODY_TOP, ROW_H), "Hide HUD, menu and alerts", active, () -> {
            dev.koth.hud.KothCapture.toggle();
            prefs.streamproof = dev.koth.hud.KothCapture.active();
            gui.settings.save();
        });
        switchRow("streamproof-world", body(b, BODY_TOP + ROW_H + 2 * GRID, ROW_H), "Also hide world visuals", prefs.streamproofVisuals, () -> {
            prefs.streamproofVisuals = !prefs.streamproofVisuals;
            gui.settings.save();
        });
    }

    private void backupCard(Box b) {
        themeCard(b, "backup", "upload", "GUI preferences", "Theme, layout and HUD. Not modules or configs.");
        Box row = body(b, BODY_TOP, CONTROL_H);
        int half = (row.w - GAP) / 2;
        pill("prefs-export", box(row.x, row.y, half, row.h), "Copy code", null, GHOST, true, gui::exportGuiPreferences);
        pill("prefs-import", box(row.x + half + GAP, row.y, half, row.h), "Paste code", null, GHOST, true, gui::importGuiPreferences);
    }

    private void resetCard(Box b) {
        themeCard(b, "reset", "trash", "Reset all modules", "Modules off, settings and keybinds to default.");
        pill("reset-all", body(b, BODY_TOP, CONTROL_H), gui.resetAllArmed() ? "Click again to confirm" : "Reset all", null, DANGER, true,
            gui::resetAllModulesClick);
    }

    /** Label on the left, switch on the right. */
    private void switchRow(String key, Box row, String label, boolean on, Runnable toggle) {
        int cy = row.y + row.h / 2;
        Box control = box(row.right() - SWITCH_W, cy - SWITCH_H / 2, SWITCH_W, SWITCH_H);
        gui.text(gui.fit(label, control.x - GAP - row.x, T_BODY, true), row.x, ty(cy, T_BODY, true), T_BODY, gui.ink, true);
        switchControl(key, control, on, toggle);
    }

    // =====================================================================
    // Controls
    // =====================================================================

    /** Segmented control: a well with an accent pill that slides to the selected option. */
    void segmented(String key, Box b, String[] labels, String[] icons, int index, IntConsumer choose) {
        int n = labels.length;
        int wellFill = well(0);
        gui.plate(b, R_PILL, wellFill, wellFill, fieldBorder());
        int segW = (b.w - GRID * 2) / n;
        if (segW <= 0) return;
        double pos = slide("seg." + key, index);
        Box[] parts = new Box[n];
        float[] hovered = new float[n];
        for (int i = 0; i < n; i++) {
            parts[i] = box(b.x + GRID + i * segW, b.y + GRID, segW, b.h - GRID * 2);
            hovered[i] = hover("seg." + key + "." + i, over(parts[i]) && i != index);
            if (hovered[i] > .01f) {
                int tint = DashboardBase.alpha(gui.ink, .06f * hovered[i]);
                gui.plate(parts[i], R_CHIP, tint, tint, 0);
            }
        }
        Box pill = box(b.x + GRID + (int) Math.round(pos * segW), b.y + GRID, segW, b.h - GRID * 2);
        gui.plate(pill, R_CHIP, gui.accent, gui.accent, 0);
        int cy = b.y + b.h / 2;
        for (int i = 0; i < n; i++) {
            Box part = parts[i];
            boolean selected = i == index;
            float sel = (float) Math.clamp(1 - Math.abs(pos - i), 0.0, 1.0);
            int color = blend(blend(gui.muted, gui.ink, hovered[i]), onAccent(), sel);
            String iconName = icons == null ? null : icons[i];
            int labelW = gui.textWidth(labels[i], T_BODY, selected);
            int groupW = labelW + (iconName == null ? 0 : ICON_SMALL + ICON_GAP);
            int x = part.x + (part.w - groupW) / 2;
            if (iconName != null) {
                icon(iconName, x, cy - ICON_SMALL / 2, ICON_SMALL, color);
                x += ICON_SMALL + ICON_GAP;
            }
            gui.text(labels[i], x, ty(cy, T_BODY, selected), T_BODY, color, selected);
            int value = i;
            gui.tap(part, () -> {
                if (value != index) choose.accept(value);
            }, null);
        }
    }

    /** "Speed  ━━━━●──  300ms": label left, slider in the middle, live value right. */
    private void sliderRow(String key, Box row, String label, double value, double min, double max,
                           double step, String unit, DoubleConsumer set) {
        int cy = row.y + row.h / 2;
        gui.text(label, row.x, ty(cy, T_BODY, true), T_BODY, gui.ink, true);
        // The widest value keeps the track the same length while the number changes.
        int valueW = Math.max(gui.textWidth(Math.round(max) + unit, T_LABEL, false), gui.textWidth(Math.round(min) + unit, T_LABEL, false));
        int trackX = row.x + gui.textWidth(label, T_BODY, true) + CARD_PAD;
        int trackRight = row.right() - valueW - GAP;
        boolean active = gui.drag != null && key.equals(dragKey);
        Box track = box(trackX, cy - GRID / 2, trackRight - trackX, GRID);
        Box hit = box(track.x - GRID * 2, row.y, track.w + GRID * 4, row.h);
        float h = hover("slider." + key, active || over(hit));
        String shown = Math.round(value) + unit;
        gui.text(shown, row.right() - gui.textWidth(shown, T_LABEL, false), ty(cy, T_LABEL, false), T_LABEL,
            blend(gui.muted, gui.ink, h), false);
        if (track.w < GRID * 5) return;

        double norm = Math.clamp((value - min) / (max - min), 0.0, 1.0);
        int trackColor = gui.light ? 0x1C000000 : 0x22FFFFFF;
        gui.plate(track, GRID / 2, trackColor, trackColor, 0);
        int knobX = track.x + (int) Math.round(track.w * norm);
        if (knobX - track.x >= 2) gui.plate(box(track.x, track.y, knobX - track.x, track.h), GRID / 2, gui.accent, gui.accent, 0);
        if (h > .01f) gui.softGlow(knobX, cy, KNOB * 3, gui.accent, Math.round(60 * h));
        int k = KNOB + Math.round(2 * h);
        gui.plate(box(knobX - k / 2, cy - k / 2, k, k), k / 2, gui.accent, gui.accent, 0xFFFFFFFF);
        gui.tap(hit, () -> {
            dragKey = key;
            detents.remove(key);
            gui.drag = new DashboardBase.Slider(track, min, max, step, next -> {
                double clamped = Math.clamp(next, min, max);
                int tenth = (int) Math.floor((clamped - min) / (max - min) * 10);
                Integer last = detents.put(key, tenth);
                if (last != null && last != tenth) KothUiSounds.sliderDetent((float) ((clamped - min) / (max - min)));
                set.accept(clamped);
            });
            gui.drag.start(gui.mouseX, norm);
        }, null);
    }

    /** Pill switch: accent track when on, a white knob that glides. */
    void switchControl(String key, Box b, boolean on, Runnable toggle) {
        double t = slide("switch." + key, on ? 1 : 0);
        float h = hover("switch." + key, over(b));
        int off = gui.light ? 0x26000000 : 0x2EFFFFFF;
        int fill = blend(blend(off, DashboardBase.alpha(gui.ink, .30f), h * .5f), gui.accent, (float) t);
        gui.plate(b, b.h / 2, fill, fill, 0);
        int k = b.h - GRID;
        int kx = b.x + GRID / 2 + (int) Math.round((b.w - GRID - k) * t);
        gui.plate(box(kx, b.y + GRID / 2, k, k), k / 2, 0xFFFFFFFF, 0xFFFFFFFF, gui.light ? 0x14000000 : 0);
        gui.tap(b, toggle, null);
    }

    int pillWidth(String label, boolean withIcon, int size) {
        return PILL_PAD_X * 2 + (withIcon ? ICON_SMALL + ICON_GAP : 0) + gui.textWidth(label, size, true);
    }

    /**
     * Pill button. PRIMARY: accent fill (faint when disabled); GHOST: outline that fills on hover; DANGER: outline
     * that turns red on hover. Text size follows the height (toolbar pills use body text, card pills labels).
     */
    void pill(String key, Box b, String label, String iconName, int style, boolean enabled, Runnable action) {
        float h = hover("pill." + key, over(b) && enabled);
        int size = b.h >= CONTROL_H ? T_BODY : T_LABEL;
        int fill, border, ink;
        if (style == PRIMARY && enabled) {
            fill = blend(gui.accent, gui.light ? 0xFF000000 : 0xFFFFFFFF, .12f * h);
            border = 0;
            ink = onAccent();
            if (h > .01f) gui.softGlow(b.x + b.w / 2, b.y + b.h / 2, b.w + GRID * 6, gui.accent, Math.round(50 * h));
        } else if (style == PRIMARY) {
            fill = DashboardBase.alpha(gui.ink, .06f);
            border = fieldBorder();
            ink = gui.faint;
        } else if (style == DANGER) {
            fill = DashboardBase.alpha(RED, .14f * h);
            border = blend(DashboardBase.alpha(gui.ink, .10f), DashboardBase.alpha(RED, .45f), h);
            ink = blend(gui.muted, RED, h);
        } else {
            fill = DashboardBase.alpha(gui.ink, .06f * h);
            border = DashboardBase.alpha(gui.ink, .10f + .06f * h);
            ink = blend(gui.muted, gui.ink, h);
        }
        gui.plate(b, R_PILL, fill, fill, border);
        int cy = b.y + b.h / 2;
        int labelW = gui.textWidth(label, size, true);
        int groupW = labelW + (iconName == null ? 0 : ICON_SMALL + ICON_GAP);
        int x = b.x + (b.w - groupW) / 2;
        if (iconName != null) {
            icon(iconName, x, cy - ICON_SMALL / 2, ICON_SMALL, ink);
            x += ICON_SMALL + ICON_GAP;
        }
        gui.text(gui.fit(label, b.right() - x, size, true), x, ty(cy, size, true), size, ink, true);
        gui.tap(b, enabled ? action : KothUiSounds::reject, null);
    }

    /**
     * Text input on the frame's edit model: a click focuses it (the frame routes typing, Backspace, Ctrl+V and Enter
     * to the focused {@code gui.edit}), Escape or a click elsewhere unfocuses it. Styled like the module search.
     */
    void input(String id, Box b, String value, String placeholder, int limit, boolean searchIcon,
                       Consumer<String> change, Runnable enter) {
        if (b.w < CONTROL_H) return;
        boolean focused = gui.focusedField(id, b);
        if (focused) {
            gui.edit.action = change;
            gui.edit.accept = enter;
        }
        boolean invalid = focused && gui.edit.invalid;
        float h = hover("input." + id, over(b));
        float f = (float) slide("input.focus." + id, focused ? 1 : 0);
        // Same look as the module search: card fill, a crisp border and a soft accent halo while focused.
        if (f > .01f) {
            int halo = GRID - 1;
            gui.plate(box(b.x - halo, b.y - halo, b.w + halo * 2, b.h + halo * 2), R_PILL + halo, 0, 0,
                DashboardBase.alpha(invalid ? RED : gui.accent, .28f * f));
        }
        int fill = blend(gui.cardFill, gui.cardHover, Math.max(h, f));
        int border = invalid ? DashboardBase.alpha(RED, .85f)
            : blend(blend(gui.cardBorder, DashboardBase.alpha(gui.ink, .14f), h), DashboardBase.alpha(gui.accent, .85f), f);
        gui.plate(b, R_PILL, fill, fill, border);
        int cy = b.y + b.h / 2;
        int textX = b.x + GAP;
        if (searchIcon) {
            icon("search", b.x + GAP, cy - ICON_SMALL / 2, ICON_SMALL, blend(DashboardBase.alpha(gui.muted, .9f), gui.ink, Math.max(h * .5f, f)));
            textX = b.x + 8 * GRID;
        }
        String typed = focused ? gui.edit.text : value;
        int room = b.right() - GAP - textX;
        if (typed.isEmpty()) {
            gui.text(gui.fit(placeholder, room, T_BODY, false), textX, ty(cy, T_BODY, false), T_BODY, blend(gui.muted, gui.ink, .35f * (1 - f)), false);
        } else {
            String shown = focused ? tail(typed, room - GRID, T_BODY) : gui.fit(typed, room, T_BODY, false);
            gui.text(shown, textX, ty(cy, T_BODY, false), T_BODY, gui.ink, false);
            if (focused) textX += gui.textWidth(shown, T_BODY, false);
        }
        if (focused && (gui.frameTime / 530_000_000L) % 2 == 0) gui.fill(textX + 1, cy - 7, 1, 14, gui.accent);
        String current = typed;
        gui.tap(b, () -> gui.edit = new DashboardBase.Edit(id, b, current, change, enter, limit), null);
    }

    /** The end of a text that fits {@code width} (the caret end stays visible while typing). */
    private String tail(String text, int width, int size) {
        if (width <= 0) return "";
        if (gui.textWidth(text, size, false) <= width) return text;
        String shown = text;
        while (!shown.isEmpty() && gui.textWidth("…" + shown, size, false) > width) shown = shown.substring(shown.offsetByCodePoints(0, 1));
        return "…" + shown;
    }

    int fieldBorder() {
        return gui.light ? 0x12000000 : 0x0CFFFFFF;
    }

    /** Recessed fill for controls inside a card (segmented tracks, hex fields). */
    int well(float t) {
        return gui.light ? blend(0xFFF1F1F4, 0xFFEAEAEF, t) : blend(0x59000000, 0x73000000, t);
    }

    /** Text colour on an accent fill. */
    int onAccent() {
        return DashboardBase.luminance(gui.accent) > .72f ? 0xFF141416 : 0xFFFFFFFF;
    }

    /** The accent as a text colour that stays readable on a card (very dark or very light accents are pulled to ink). */
    int accentText() {
        float l = DashboardBase.luminance(gui.accent);
        if (gui.light) return l > .60f ? blend(gui.accent, gui.ink, .55f) : gui.accent;
        return l < .25f ? blend(gui.accent, gui.ink, .60f) : gui.accent;
    }

    // =====================================================================
    // Page frame
    // =====================================================================

    private void beginPage() {
        tipText = null;
        tipAnchor = null;
        if (gui.drag == null) dragKey = null;
    }

    /**
     * Page title on the header row's centre line (exactly like the module pages), with an optional faint note on its
     * baseline; nothing passes {@code maxRight}, where the toolbar starts.
     */
    void header(Box content, String title, String note, int maxRight) {
        int x = content.x + PAD;
        int centre = content.y + PAD + TOOLBAR_H / 2;
        String shown = gui.fit(title, Math.max(0, maxRight - x), T_TITLE, true);
        gui.text(shown, x, ty(centre, T_TITLE, true), T_TITLE, gui.ink, true);
        if (note == null) return;
        int after = x + gui.textWidth(shown, T_TITLE, true) + GAP;
        if (after + gui.textWidth(note, T_LABEL, false) > maxRight) return;
        // Sit on the title's baseline: align the bottoms of the capitals.
        int capBottom = centre + Math.round(capHeight(T_TITLE, true) / 2f);
        int noteCentre = capBottom - Math.round(capHeight(T_LABEL, false) / 2f);
        gui.text(note, after, ty(noteCentre, T_LABEL, false), T_LABEL, gui.faint, false);
    }

    private static float capHeight(int size, boolean bold) {
        return size * (bold ? .73f : .72f);
    }

    /** The clipped list area below the title (items sit INSET inside it). */
    private static Box viewport(Box content) {
        int top = content.y + PAD + TOOLBAR_H + HEADER_GAP - INSET;
        return box(content.x + PAD - INSET, top, content.w - (PAD - INSET) * 2, content.bottom() - BOTTOM_PAD - top);
    }

    static int columns(int width, int min) {
        return Math.max(1, (width + GAP) / (min + GAP));
    }

    /** Registers wheel scrolling for a list and returns the eased offset to draw with. */
    int scroll(String key, Box view, int total) {
        int max = Math.max(0, total - view.h);
        int target = Math.clamp(scrolls.getOrDefault(key, 0), 0, max);
        scrolls.put(key, target);
        gui.scrollers.add(new DashboardBase.Scroll(view,
            delta -> scrolls.put(key, Math.clamp(scrolls.getOrDefault(key, 0) + delta, 0, max)),
            delta -> {
                int now = scrolls.getOrDefault(key, 0);
                return delta > 0 ? now < max : now > 0;
            }));
        double shown = gui.glide("pvpPages.scroll." + key, target, 18);
        return (int) Math.round(Math.clamp(shown, 0.0, max));
    }

    /** Runs {@code body} clipped to {@code view} (drawing and hits), restoring the outer clip afterwards. */
    void clipped(Box view, Runnable body) {
        if (view.w <= 0 || view.h <= 0) return;
        Box outer = gui.hitClip;
        gui.clip(view);
        try {
            body.run();
        } finally {
            gui.unclip();
            gui.hitClip = outer;
        }
    }

    /** Fades the clipped ends of a scrolled list into the window colour (like the module grid). */
    void edgeFades(Box view, int shown, int total) {
        int max = Math.max(0, total - view.h);
        if (max <= 0) return;
        float topFade = (float) Math.clamp(shown / (double) (FADE * 3 / 2), 0.0, 1.0);
        float bottomFade = (float) Math.clamp((max - shown) / (double) (FADE * 3 / 2), 0.0, 1.0);
        int window = gui.windowFill;
        float windowAlpha = (window >>> 24) / 255f;
        if (topFade > .01f) gui.gradient(view.x, view.y, view.w, FADE, DashboardBase.alpha(window, windowAlpha * topFade), window & 0xFFFFFF);
        if (bottomFade > .01f) {
            gui.gradient(view.x, view.bottom() - FADE, view.w, FADE, window & 0xFFFFFF, DashboardBase.alpha(window, windowAlpha * bottomFade));
        }
    }

    /** Thin scroll thumb in the right padding, beside the list. */
    void scrollBar(String key, Box view, int offset, int total) {
        int max = total - view.h;
        if (max <= 0 || view.h <= 0) return;
        int trackY = view.y + INSET, trackH = view.h - INSET * 2;
        int length = Math.max(GRID * 6, trackH * trackH / Math.max(1, total));
        int y = trackY + (int) Math.round((trackH - length) * Math.clamp(offset / (double) max, 0.0, 1.0));
        float h = hover("scrollbar." + key, over(view));
        int color = DashboardBase.alpha(gui.ink, .14f + .12f * h);
        gui.plate(box(view.right() + GRID, y, GRID - 1, length), 1, color, color, 0);
    }

    void emptyState(Box area, String title, String sub) {
        int cx = area.x + area.w / 2;
        int groupH = EMPTY_ICON + GAP + EMPTY_TITLE + GRID * 2 + T_BODY;
        int top = area.y + Math.max(0, (area.h - groupH) / 2 - GRID * 4);
        icon("inbox-x", cx - EMPTY_ICON / 2, top, EMPTY_ICON, DashboardBase.alpha(gui.ink, .62f));
        int titleCy = top + EMPTY_ICON + GAP + EMPTY_TITLE / 2;
        String headline = gui.fit(title, area.w - PAD * 2, EMPTY_TITLE, true);
        gui.text(headline, cx - gui.textWidth(headline, EMPTY_TITLE, true) / 2, ty(titleCy, EMPTY_TITLE, true), EMPTY_TITLE, gui.ink, true);
        int subCy = titleCy + EMPTY_TITLE / 2 + GRID * 2 + T_BODY / 2;
        String hint = gui.fit(sub, area.w - PAD * 2, T_BODY, false);
        gui.text(hint, cx - gui.textWidth(hint, T_BODY, false) / 2, ty(subCy, T_BODY, false), T_BODY, gui.muted, false);
    }

    void tip(String text, Box anchor) {
        tipText = text;
        tipAnchor = anchor;
    }

    private void drawTip() {
        if (tipText == null || tipAnchor == null || gui.popup != null || gui.colorPicker != null || gui.drag != null) return;
        int w = gui.textWidth(tipText, T_LABEL, false) + GAP * 2, h = 6 * GRID;
        int x = Math.clamp(tipAnchor.x + tipAnchor.w / 2 - w / 2, GRID, Math.max(GRID, gui.screenWidth - w - GRID));
        int y = tipAnchor.bottom() + GRID * 2;
        if (y + h > gui.screenHeight - GRID) y = tipAnchor.y - GRID * 2 - h;
        int fill = gui.light ? 0xFFFFFFFF : 0xFA1C1C20;
        gui.plate(box(x, y, w, h), R_CHIP, fill, fill, gui.light ? 0x1F000000 : 0x1AFFFFFF);
        gui.text(tipText, x + GAP, ty(y + h / 2, T_LABEL, false), T_LABEL, gui.ink, false);
    }

    /** Stylised night landscape tinted by the accent (no textures: painted once per accent and pixel size). */
    private void thumbnail(Box b) {
        int pw = pixels(b.w), ph = pixels(b.h);
        int tint = gui.accent | 0xFF000000;
        gui.bitmap("pvpPages/thumb/" + Integer.toHexString(tint) + "/" + pw + "x" + ph, b.x, b.y, b.w, b.h,
            0xFFFFFFFF, () -> paintThumbnail(pw, ph, tint));
        gui.fadingPanel(b.x, b.y, b.w, b.h, R_PILL, 0, gui.light ? 0x1A000000 : 0x1AFFFFFF, 255);
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    static Box box(int x, int y, int w, int h) {
        return new Box(x, y, Math.max(0, w), Math.max(0, h));
    }

    /** A 1 px ring inside {@code b}, {@code inset} px in. */
    private void ring(Box b, int inset, int radius, int color) {
        gui.plate(box(b.x + inset, b.y + inset, b.w - inset * 2, b.h - inset * 2), radius, 0, 0, color);
    }

    /** The mouse is over a box, inside the current clip, not under the sidebar or an overlay. */
    boolean over(Box b) {
        if (gui.popup != null || gui.colorPicker != null || gui.drag != null) return false;
        if (!b.has(gui.mouseX, gui.mouseY)) return false;
        if (gui.hitClip != null && !gui.hitClip.has(gui.mouseX, gui.mouseY)) return false;
        return gui.sidebarBox == null || !gui.sidebarBox.has(gui.mouseX, gui.mouseY);
    }

    float hover(String key, boolean on) {
        return (float) gui.ease(hovers, "pvpPages." + key, on ? 1 : 0, 16);
    }

    /** An eased value that starts at its first target (so a selected pill does not slide in from zero). */
    double slide(String key, double target) {
        String full = "pvpPages." + key;
        if (!slides.containsKey(full)) slides.put(full, target);
        double value = gui.ease(slides, full, target, 16);
        if (!slides.containsKey(full)) slides.put(full, value);
        return value;
    }

    /** Text top that puts the capitals of a label optically on {@code centre}. */
    int ty(int centre, int size, boolean bold) {
        String key = gui.typography.family() + "/" + size + (bold ? "b" : "r");
        Float middle = capCache.get(key);
        if (middle == null) {
            middle = gui.typography.capMiddle(size, bold);
            capCache.put(key, middle);
        }
        return Math.round(centre - middle);
    }

    /** Framebuffer pixels for a length in logical pixels (icons are painted at their real size). */
    private int pixels(int logical) {
        double density = 1;
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (client != null && client.getWindow() != null && gui.screenWidth > 0) {
            density = Math.clamp(client.getWindow().getFramebufferWidth() / (double) gui.screenWidth, .75, 4.0);
        }
        return Math.max(1, (int) Math.round(logical * density));
    }

    void icon(String name, int x, int y, int size, int color) {
        int px = pixels(size);
        gui.bitmap("pvpPages/icon/" + name + "/" + size + "/" + px, x, y, size, size, color, () -> paintIcon(name, size, px));
    }

    /** Linear mix of two ARGB colours, alpha included (DashboardBase.mix always returns an opaque colour). */
    static int blend(int a, int b, float t) {
        float u = Math.clamp(t, 0f, 1f);
        int alpha = Math.round((a >>> 24) * (1 - u) + (b >>> 24) * u);
        int red = Math.round((a >> 16 & 255) * (1 - u) + (b >> 16 & 255) * u);
        int green = Math.round((a >> 8 & 255) * (1 - u) + (b >> 8 & 255) * u);
        int blue = Math.round((a & 255) * (1 - u) + (b & 255) * u);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    /** A lighter, hue-shifted partner for an accent (the gradient's second colour). */
    private static int secondaryFor(int rgb) {
        float[] hsb = Color.RGBtoHSB(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, null);
        if (hsb[1] < .08f) return 0xFF000000 | Color.HSBtoRGB(0, 0, Math.min(1f, hsb[2] + .30f)) & 0xFFFFFF;
        float hue = (hsb[0] + 20f / 360f) % 1f;
        float saturation = Math.min(1f, hsb[1] * .95f + .10f);
        float brightness = Math.min(1f, Math.max(hsb[2], .80f) + .04f);
        return 0xFF000000 | Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
    }

    // =====================================================================
    // Pictures (Java2D, white, tinted when drawn)
    // =====================================================================

    private static BufferedImage paintIcon(String name, int logical, int px) {
        var image = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.scale(px / 24.0, px / 24.0);
            g.setColor(Color.WHITE);
            float stroke = logical >= 48 ? .8f : logical <= 11 ? 2.3f : logical <= 13 ? 2.1f : 1.9f;
            g.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (name) {
                case "search" -> {
                    g.draw(new Ellipse2D.Double(4, 4, 14, 14));
                    g.draw(new Line2D.Double(16.2, 16.2, 20.5, 20.5));
                }
                case "sliders" -> {
                    double[][] lines = {{14, 4, 21, 4}, {3, 4, 10, 4}, {12, 12, 21, 12}, {3, 12, 8, 12}, {16, 20, 21, 20}, {3, 20, 12, 20},
                        {14, 2, 14, 6}, {8, 10, 8, 14}, {16, 18, 16, 22}};
                    for (double[] line : lines) g.draw(new Line2D.Double(line[0], line[1], line[2], line[3]));
                }
                case "plus" -> {
                    g.draw(new Line2D.Double(12, 5, 12, 19));
                    g.draw(new Line2D.Double(5, 12, 19, 12));
                }
                case "save" -> {
                    g.draw(new Line2D.Double(12, 3, 12, 14));
                    g.draw(polyline(7.5, 9.5, 12, 14, 16.5, 9.5));
                    var p = new Path2D.Double();
                    p.moveTo(3, 14);
                    p.lineTo(3, 18);
                    p.quadTo(3, 21, 6, 21);
                    p.lineTo(18, 21);
                    p.quadTo(21, 21, 21, 18);
                    p.lineTo(21, 14);
                    g.draw(p);
                }
                case "layers" -> {
                    g.draw(polygon(12, 3, 21, 8, 12, 13, 3, 8));
                    g.draw(polyline(3, 12.5, 12, 17.5, 21, 12.5));
                    g.draw(polyline(3, 16.5, 12, 21.5, 21, 16.5));
                }
                case "more" -> {
                    for (int dot = 0; dot < 3; dot++) g.fill(new Ellipse2D.Double(4 + dot * 6.4, 10.4, 3.2, 3.2));
                }
                case "refresh" -> {
                    g.draw(new java.awt.geom.Arc2D.Double(4, 4, 16, 16, 40, 280, java.awt.geom.Arc2D.OPEN));
                    g.draw(polyline(19.5, 3.5, 19, 8.2, 14.2, 7.8));
                }
                case "upload" -> {
                    g.draw(new Line2D.Double(12, 15, 12, 4));
                    g.draw(polyline(7.5, 8.5, 12, 4, 16.5, 8.5));
                    g.draw(polyline(3.5, 14.5, 3.5, 20, 20.5, 20, 20.5, 14.5));
                }
                case "clock" -> {
                    g.draw(new Ellipse2D.Double(3, 3, 18, 18));
                    g.draw(polyline(12, 7, 12, 12, 15.5, 14));
                }
                case "trash" -> {
                    g.draw(new Line2D.Double(3.5, 6, 20.5, 6));
                    var body = new Path2D.Double();
                    body.moveTo(5.5, 6);
                    body.lineTo(6.5, 19.5);
                    body.quadTo(6.7, 21, 8.2, 21);
                    body.lineTo(15.8, 21);
                    body.quadTo(17.3, 21, 17.5, 19.5);
                    body.lineTo(18.5, 6);
                    g.draw(body);
                    var lid = new Path2D.Double();
                    lid.moveTo(9, 6);
                    lid.lineTo(9, 4);
                    lid.quadTo(9, 3, 10, 3);
                    lid.lineTo(14, 3);
                    lid.quadTo(15, 3, 15, 4);
                    lid.lineTo(15, 6);
                    g.draw(lid);
                    g.draw(new Line2D.Double(10, 10.5, 10, 16.5));
                    g.draw(new Line2D.Double(14, 10.5, 14, 16.5));
                }
                case "play" -> {
                    var p = new Path2D.Double();
                    p.moveTo(6.5, 4.5);
                    p.lineTo(19, 12);
                    p.lineTo(6.5, 19.5);
                    p.closePath();
                    g.draw(p);
                }
                case "user-plus" -> {
                    g.draw(new Ellipse2D.Double(5, 4, 8, 8));
                    var p = new Path2D.Double();
                    p.moveTo(2.5, 20.5);
                    p.lineTo(2.5, 19);
                    p.quadTo(2.5, 15, 6.5, 15);
                    p.lineTo(11.5, 15);
                    p.quadTo(15.5, 15, 15.5, 19);
                    p.lineTo(15.5, 20.5);
                    g.draw(p);
                    g.draw(new Line2D.Double(19, 8, 19, 14));
                    g.draw(new Line2D.Double(16, 11, 22, 11));
                }
                case "x" -> {
                    g.draw(new Line2D.Double(6.5, 6.5, 17.5, 17.5));
                    g.draw(new Line2D.Double(17.5, 6.5, 6.5, 17.5));
                }
                case "sun" -> {
                    g.draw(new Ellipse2D.Double(8, 8, 8, 8));
                    for (int ray = 0; ray < 8; ray++) {
                        double angle = ray * Math.PI / 4;
                        double cos = Math.cos(angle), sin = Math.sin(angle);
                        g.draw(new Line2D.Double(12 + cos * 7, 12 + sin * 7, 12 + cos * 9.5, 12 + sin * 9.5));
                    }
                }
                case "moon" -> {
                    g.fill(new Ellipse2D.Double(3.5, 3.5, 17, 17));
                    g.setComposite(AlphaComposite.Clear);
                    g.fill(new Ellipse2D.Double(9, 1, 15.5, 15.5));
                    g.setComposite(AlphaComposite.SrcOver);
                }
                case "cube" -> {
                    g.setColor(Color.WHITE);
                    g.fill(polygon(12, 2.5, 20.5, 7.2, 12, 11.9, 3.5, 7.2));
                    g.setColor(new Color(255, 255, 255, 178));
                    g.fill(polygon(3.5, 7.2, 12, 11.9, 12, 21.5, 3.5, 16.8));
                    g.setColor(new Color(255, 255, 255, 112));
                    g.fill(polygon(20.5, 7.2, 12, 11.9, 12, 21.5, 20.5, 16.8));
                    // Thin gaps between the faces keep the cube crisp at small sizes.
                    g.setComposite(AlphaComposite.Clear);
                    g.setStroke(new BasicStroke(.9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(polyline(3.5, 7.2, 12, 11.9, 20.5, 7.2));
                    g.draw(new Line2D.Double(12, 11.9, 12, 21.5));
                    g.setComposite(AlphaComposite.SrcOver);
                }
                case "inbox-x" -> {
                    var tray = new Path2D.Double();
                    tray.moveTo(2.5, 15.5);
                    tray.lineTo(5.6, 9.6);
                    tray.lineTo(18.4, 9.6);
                    tray.lineTo(21.5, 15.5);
                    tray.lineTo(21.5, 20);
                    tray.quadTo(21.5, 22, 19.5, 22);
                    tray.lineTo(4.5, 22);
                    tray.quadTo(2.5, 22, 2.5, 20);
                    tray.closePath();
                    g.draw(tray);
                    g.draw(polyline(2.5, 15.5, 8, 15.5, 9.6, 18, 14.4, 18, 16, 15.5, 21.5, 15.5));
                    // Badge: cut a gap into the tray, then a circle with an x.
                    g.setComposite(AlphaComposite.Clear);
                    g.fill(new Ellipse2D.Double(12 - 4.9, 6.6 - 4.9, 9.8, 9.8));
                    g.setComposite(AlphaComposite.SrcOver);
                    g.draw(new Ellipse2D.Double(12 - 3.6, 6.6 - 3.6, 7.2, 7.2));
                    g.draw(new Line2D.Double(10.7, 5.3, 13.3, 7.9));
                    g.draw(new Line2D.Double(13.3, 5.3, 10.7, 7.9));
                }
                default -> g.draw(new Ellipse2D.Double(5, 5, 14, 14));
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    private static Path2D polyline(double... points) {
        var p = new Path2D.Double();
        p.moveTo(points[0], points[1]);
        for (int i = 2; i + 1 < points.length; i += 2) p.lineTo(points[i], points[i + 1]);
        return p;
    }

    private static Path2D polygon(double... points) {
        Path2D p = polyline(points);
        p.closePath();
        return p;
    }

    /** A small colour wheel (the Accent color card's icon). */
    private static BufferedImage paintWheel(int px) {
        var image = new BufferedImage(px, px, BufferedImage.TYPE_INT_ARGB);
        double c = px / 2.0, r = px / 2.0 - .5;
        for (int y = 0; y < px; y++) {
            for (int x = 0; x < px; x++) {
                double dx = x + .5 - c, dy = y + .5 - c;
                double d = Math.sqrt(dx * dx + dy * dy);
                double cover = Math.clamp(r - d + .5, 0.0, 1.0);
                if (cover <= 0) continue;
                float hue = (float) ((Math.atan2(dy, dx) / (Math.PI * 2) + 1.25) % 1.0);
                float saturation = (float) Math.clamp(.35 + .55 * d / r, 0.0, 1.0);
                int rgb = Color.HSBtoRGB(hue, saturation, 1f) & 0xFFFFFF;
                image.setRGB(x, y, (int) Math.round(255 * cover) << 24 | rgb);
            }
        }
        return image;
    }

    private static Color awt(int argb) {
        return new Color(argb, true);
    }

    /** Night landscape in a 64 x 64 design space: sky, stars, moon, hills, blocky terrain and two trees. */
    private static BufferedImage paintThumbnail(int pw, int ph, int accent) {
        var image = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.scale(pw / 64.0, ph / 64.0);
            g.setClip(new RoundRectangle2D.Double(0, 0, 64, 64, 16, 16));

            int skyTop = blend(accent, 0xFF06060A, .74f);
            int skyLow = blend(accent, 0xFFD8D8E4, .22f);
            g.setPaint(new GradientPaint(0, 0, awt(skyTop), 0, 46, awt(skyLow)));
            g.fill(new Rectangle2D.Double(0, 0, 64, 64));

            g.setColor(new Color(255, 255, 255, 150));
            double[][] stars = {{8, 7}, {17, 4}, {27, 11}, {35, 5}, {22, 17}, {6, 19}, {58, 7}, {30, 22}};
            for (double[] star : stars) g.fill(new Ellipse2D.Double(star[0], star[1], 1, 1));

            int moon = blend(accent, 0xFFFFFFFF, .84f);
            g.setColor(awt(DashboardBase.alpha(blend(accent, 0xFFFFFFFF, .6f), .20f)));
            g.fill(new Ellipse2D.Double(46 - 9, 15 - 9, 18, 18));
            g.setColor(awt(DashboardBase.alpha(blend(accent, 0xFFFFFFFF, .6f), .25f)));
            g.fill(new Ellipse2D.Double(46 - 6.5, 15 - 6.5, 13, 13));
            g.setColor(awt(moon));
            g.fill(new Ellipse2D.Double(46 - 4.5, 15 - 4.5, 9, 9));

            var far = new Path2D.Double();
            far.moveTo(0, 39);
            far.quadTo(10, 30, 22, 35);
            far.quadTo(34, 41, 46, 32);
            far.quadTo(55, 26, 64, 33);
            far.lineTo(64, 64);
            far.lineTo(0, 64);
            far.closePath();
            g.setColor(awt(blend(accent, 0xFF0B0B12, .58f)));
            g.fill(far);

            int[] tops = {46, 44, 44, 42, 45, 47, 44, 45};
            Color ground = awt(blend(accent, 0xFF060609, .80f));
            Color grass = awt(blend(accent, 0xFF9C9CAA, .40f));
            for (int i = 0; i < tops.length; i++) {
                g.setColor(ground);
                g.fill(new Rectangle2D.Double(i * 8, tops[i], 8, 64 - tops[i]));
                g.setColor(grass);
                g.fill(new Rectangle2D.Double(i * 8, tops[i], 8, 1.4));
            }

            Color trunk = awt(blend(accent, 0xFF050507, .86f));
            Color leaves = awt(blend(accent, 0xFF050508, .72f));
            Color leafLight = awt(blend(accent, 0xFF6E6E80, .55f));
            tree(g, 12, tops[1], 1.0, trunk, leaves, leafLight);
            tree(g, 50, tops[6], .78, trunk, leaves, leafLight);

            g.setPaint(new GradientPaint(0, 36, new Color(255, 255, 255, 0), 0, 46, new Color(255, 255, 255, 22)));
            g.fill(new Rectangle2D.Double(0, 36, 64, 10));
            g.setPaint(new GradientPaint(0, 48, new Color(0, 0, 0, 0), 0, 64, new Color(0, 0, 0, 120)));
            g.fill(new Rectangle2D.Double(0, 48, 64, 16));
            g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 34), 0, 18, new Color(255, 255, 255, 0)));
            g.fill(new Rectangle2D.Double(0, 0, 64, 18));
        } finally {
            g.dispose();
        }
        return image;
    }

    private static void tree(Graphics2D g, double cx, double base, double s, Color trunk, Color leaves, Color light) {
        g.setColor(trunk);
        g.fill(new Rectangle2D.Double(cx - 1.3 * s, base - 9 * s, 2.6 * s, 9 * s));
        g.setColor(leaves);
        g.fill(new Rectangle2D.Double(cx - 6 * s, base - 17 * s, 12 * s, 9 * s));
        g.fill(new Rectangle2D.Double(cx - 3.5 * s, base - 20.5 * s, 7 * s, 3.5 * s));
        g.setColor(light);
        g.fill(new Rectangle2D.Double(cx - 3.5 * s, base - 20.5 * s, 7 * s, 1.1 * s));
        g.fill(new Rectangle2D.Double(cx - 6 * s, base - 17 * s, 2.5 * s, 1.1 * s));
        g.fill(new Rectangle2D.Double(cx + 3.5 * s, base - 17 * s, 2.5 * s, 1.1 * s));
    }
}
