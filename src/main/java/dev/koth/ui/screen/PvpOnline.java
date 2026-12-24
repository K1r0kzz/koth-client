package dev.koth.ui.screen;

import static dev.koth.ui.screen.PvpPages.*;

import dev.koth.config.KothCommunityConfigs;
import dev.koth.config.KothCommunityConfigs.Listing;
import dev.koth.config.KothCommunityConfigs.Status;
import dev.koth.ui.screen.DashboardBase.Box;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * The online half of the PvP GUI's Configs page: the public list (search, sort, categories, votes, reports), codes,
 * the preview shown before anything is installed, sharing, and your own uploads. Requests and the cleaning of
 * downloaded configs are in {@link KothCommunityConfigs}.
 */
final class PvpOnline {
    private static final int CARD_H = 33 * GRID, CARD_MIN_W = 108 * GRID;
    private static final int PLAN_H = 43 * GRID, PUBLISH_H = 31 * GRID, CODE_H = 12 * GRID, CATEGORY_H = 6 * GRID;
    private static final int GREEN = 0xFF4ADE80, WARN = 0xFFF8B84B;
    private static final String[] SORT_KEYS = {"popular", "downloads", "newest"}, SORT_LABELS = {"Popular", "Downloads", "Newest"};
    private static final String SEARCH_ID = "pvpOnline.search", CODE_ID = "pvpOnline.code", NAME_ID = "pvpOnline.name",
        TEXT_ID = "pvpOnline.description", TAGS_ID = "pvpOnline.tags", NOTE_ID = "pvpOnline.note";

    private final KothPvpGui gui;
    private final PvpPages ui;
    private String deleteArmed;
    private long deleteArmedAt, loadArmedAt;

    // ---- state: which tab, what is being searched, previewed, shared or managed ----
    boolean communityTab, communityMine;
    private String communitySearch = "", communityCategory = "", communitySort = "popular", communityCode = "";
    private boolean communitySearchPending;
    private long communitySearchChangedAt;
    private int communityPage = 1;
    private String communityImporting;
    private KothCommunityConfigs.ImportPlan communityPlan;
    private boolean planAllowRisky, keepBinds = true, keepHud = true, keepVisuals;
    private String publishConfig, publishName = "", publishDescription = "", publishCategory = "", publishVisibility = "public", publishTags = "";
    private boolean publishing;
    private String lastPublishedCode;
    private String mineOpen, mineMode, mineUpdateConfig, mineUpdateNote = "", mineBusy, updating;
    private KothCommunityConfigs.Downloaders mineDownloaders;
    private List<KothCommunityConfigs.Version> mineVersions = List.of();
    private List<KothCommunityConfigs.ShareCode> mineCodes = List.of();
    private boolean minePanelLoading;
    private int shareHours = 24, shareUses;

    PvpOnline(KothPvpGui gui, PvpPages ui) {
        this.gui = gui;
        this.ui = ui;
    }

    void draw(Box content) {
        if (deleteArmed != null && System.currentTimeMillis() - deleteArmedAt > CONFIRM_MS) deleteArmed = null;
        if (communityMine) drawUploads(content);
        else drawBrowse(content);
    }

    // =====================================================================
    // Online
    // =====================================================================

    private void drawBrowse(Box content) {
        // Live search: one request 350 ms after the last key.
        if (communitySearchPending && System.currentTimeMillis() - communitySearchChangedAt > 350) {
            communitySearchPending = false;
            communityRefresh(1);
        }
        var status = KothCommunityConfigs.status();
        boolean loading = status == Status.LOADING;
        int left = content.x + PAD, width = content.w - PAD * 2, top = content.y + PAD;

        int refreshW = ui.pillWidth("Refresh", true, T_BODY);
        Box refresh = box(content.right() - PAD - refreshW, top, refreshW, TOOLBAR_H);
        int titleW = gui.textWidth("Configs", T_TITLE, true);
        int searchW = Math.min(SEARCH_W, width - titleW - GAP * 2 - refreshW - GRID * 2);
        Box search = box(refresh.x - GRID * 2 - searchW, top, searchW, TOOLBAR_H);
        ui.input(SEARCH_ID, search, communitySearch, "Name, author, tag...", 40, true, value -> {
            communitySearch = value;
            communitySearchPending = true;
            communitySearchChangedAt = System.currentTimeMillis();
        }, () -> {
            communitySearchPending = false;
            communityRefresh(1);
            gui.edit = null;
        });
        ui.pill("online.refresh", refresh, "Refresh", "refresh", GHOST, !loading, () -> {
            communityPage = 1;
            KothCommunityConfigs.refresh(gui.settings, communityCategory, communitySort, communitySearch, 1, true);
        });
        ui.header(content, "Configs", loading ? "Loading..." : null, search.x - CARD_PAD);

        Box row = ui.configTabs(content);
        int sort = Math.max(0, Arrays.asList(SORT_KEYS).indexOf(communitySort));
        int sortW = 66 * GRID;
        if (row.w >= sortW) {
            ui.segmented("online.sort", box(row.right() - sortW, row.y, sortW, row.h), SORT_LABELS, null, sort, this::sortBy);
        } else if (row.w >= 16 * GRID) {
            Box pick = box(row.right() - Math.min(row.w, 26 * GRID), row.y, Math.min(row.w, 26 * GRID), row.h);
            ui.pill("online.sort", pick, SORT_LABELS[sort], null, GHOST, true, () -> gui.showPopup(pick, SORT_LABELS[sort], List.of(SORT_LABELS),
                chosen -> sortBy(Arrays.asList(SORT_LABELS).indexOf(chosen))));
        }
        int y = row.bottom() + GAP;

        drawCodeRow(box(left, y, width, CODE_H));
        y += CODE_H + GAP;
        drawCategories(left, y, left + width);
        y += CATEGORY_H + GAP;
        if (communityPlan != null) {
            drawPlan(box(left, y, width, PLAN_H));
            y += PLAN_H + GAP;
        }
        if (publishConfig != null) {
            drawPublish(box(left, y, width, PUBLISH_H));
            y += PUBLISH_H + GAP;
        }

        var items = KothCommunityConfigs.listings();
        if (status == Status.ERROR) {
            y = errorBar(box(left, y, width, 10 * GRID), (KothCommunityConfigs.fromCache() ? "Offline, showing the saved list. " : "")
                + KothCommunityConfigs.error(), () -> communityRefresh(1));
        }
        Box view = viewportFrom(content, y);
        if (items.isEmpty()) {
            boolean filtered = !communitySearch.isBlank() || !communityCategory.isEmpty();
            if (loading) ui.emptyState(view, "Loading configs...", "Asking the KOTH server for the list.");
            else if (status == Status.ERROR) ui.emptyState(view, "Couldn't load the list", "Check your connection and press Retry.");
            else if (filtered) ui.emptyState(view, "No configs match", "Try another search or category.");
            else ui.emptyState(view, "Nobody has shared a config yet", "Open the menu of one of your configs and press Share online.");
            return;
        }

        int innerW = view.w - INSET * 2, columns = columns(innerW, CARD_MIN_W);
        int cardW = (innerW - GAP * (columns - 1)) / columns;
        int rows = (items.size() + columns - 1) / columns;
        boolean more = KothCommunityConfigs.hasMore();
        int total = rows * CARD_H + (rows - 1) * GAP + INSET * 2 + (more ? GAP + CONTROL_H : 0);
        int shown = ui.scroll("online", view, total);
        ui.clipped(view, () -> {
            for (int i = 0; i < items.size(); i++) {
                Box card = box(view.x + INSET + i % columns * (cardW + GAP), view.y + INSET - shown + i / columns * (CARD_H + GAP), cardW, CARD_H);
                if (card.bottom() < view.y || card.y > view.bottom()) continue;
                listingCard(card, items.get(i));
            }
            if (more) {
                int w = ui.pillWidth("Load more", false, T_BODY);
                Box next = box(view.x + (view.w - w) / 2, view.y + INSET - shown + rows * (CARD_H + GAP), w, CONTROL_H);
                ui.pill("online.more", next, "Load more", null, GHOST, !loading, () ->
                    // A page that failed is asked for again instead of skipped.
                    communityRefresh(status == Status.ERROR ? communityPage : communityPage + 1));
            }
        });
        ui.edgeFades(view, shown, total);
        ui.scrollBar("online", view, shown, total);
    }

    private void sortBy(int index) {
        if (index < 0 || SORT_KEYS[index].equals(communitySort)) return;
        communitySort = SORT_KEYS[index];
        communityRefresh(1);
    }

    /** "Have a code?" and what to keep from your own setup when a config is installed. */
    private void drawCodeRow(Box card) {
        gui.plate(card, R_CARD, gui.cardFill, gui.cardFill, gui.cardBorder);
        int cy = card.y + card.h / 2, x = card.x + GAP;
        Box code = box(x, card.y + (card.h - CONTROL_H) / 2, 34 * GRID, CONTROL_H);
        ui.input(CODE_ID, code, communityCode, "KOTH-XXXXXXXX", 15, false, value -> communityCode = value.toUpperCase(Locale.ROOT),
            () -> importCommunity(communityCode));
        int openW = ui.pillWidth("Open code", false, T_BODY);
        Box open = box(code.right() + GRID * 2, code.y, openW, CONTROL_H);
        ui.pill("online.code", open, "Open code", null, PRIMARY, !communityCode.isBlank(), () -> importCommunity(communityCode));
        x = open.right() + GRID * 5;
        int limit = card.right() - GAP;
        if (x + gui.textWidth("Keep my", T_LABEL, false) + 56 * GRID > limit) return;
        gui.text("Keep my", x, ui.ty(cy, T_LABEL, false), T_LABEL, gui.muted, false);
        x += gui.textWidth("Keep my", T_LABEL, false) + GRID * 2;
        x = toggleChip("Keybinds", keepBinds, x, cy, limit, () -> { keepBinds = !keepBinds; keepChanged(); });
        x = toggleChip("HUD", keepHud, x, cy, limit, () -> { keepHud = !keepHud; keepChanged(); });
        toggleChip("Visuals", keepVisuals, x, cy, limit, () -> { keepVisuals = !keepVisuals; keepChanged(); });
    }

    private int toggleChip(String label, boolean on, int x, int cy, int limit, Runnable toggle) {
        int w = gui.textWidth(label, T_LABEL, true) + GRID * 5;
        if (x + w > limit) return limit;
        Box b = box(x, cy - BUTTON_H / 2, w, BUTTON_H);
        float h = ui.hover("online.chip." + label, ui.over(b)), t = (float) ui.slide("online.chip." + label, on ? 1 : 0);
        int fill = blend(DashboardBase.alpha(gui.ink, .05f + .05f * h), DashboardBase.alpha(gui.accent, .20f), t);
        gui.plate(b, R_CHIP, fill, fill, blend(DashboardBase.alpha(gui.ink, .12f), DashboardBase.alpha(gui.accent, .60f), t));
        gui.text(label, b.x + (w - gui.textWidth(label, T_LABEL, true)) / 2, ui.ty(cy, T_LABEL, true), T_LABEL,
            blend(blend(gui.muted, gui.ink, h), ui.accentText(), t), true);
        gui.tap(b, toggle, null);
        return b.right() + GRID * 2;
    }

    private void drawCategories(int x, int y, int limit) {
        List<String> all = new ArrayList<>();
        all.add("");
        all.addAll(KothCommunityConfigs.CATEGORIES);
        for (String category : all) {
            String label = category.isEmpty() ? "All" : category;
            if (x >= limit) return;
            x = toggleChip(label, category.equals(communityCategory), x, y + CATEGORY_H / 2, limit, () -> {
                if (category.equals(communityCategory)) return;
                communityCategory = category;
                communityRefresh(1);
            });
        }
    }

    private void listingCard(Box card, Listing item) {
        float h = ui.hover("online.card." + item.id(), ui.over(card));
        int fill = blend(gui.cardFill, gui.cardHover, h);
        gui.plate(card, R_CARD, fill, fill, blend(gui.cardBorder, DashboardBase.alpha(item.pinned() ? WARN : gui.accent, .35f), item.pinned() ? 1 : h));
        boolean own = KothCommunityConfigs.mine(item.id());
        int x = card.x + CARD_PAD, right = card.right() - CARD_PAD;
        int nameCy = card.y + CARD_PAD + BUTTON_H / 2, metaCy = nameCy + 6 * GRID, textCy = metaCy + 5 * GRID;

        Box menu = box(right - BUTTON_H, card.y + CARD_PAD, BUTTON_H, BUTTON_H);
        if (!own) {
            ui.iconButton("online.menu." + item.id(), menu, "more", () -> {
                List<String> options = new ArrayList<>();
                for (String reason : KothCommunityConfigs.REPORT_REASONS) options.add("Report: " + reason);
                gui.showPopup(box(menu.right() - 40 * GRID, menu.y, 40 * GRID, menu.h), null, options, chosen -> report(item, chosen.substring(8)));
            });
            if (ui.over(menu)) ui.tip("Report this config", menu);
        }
        names(item, x, nameCy, (own ? right : menu.x - GRID * 2), false);
        String meta = " · " + DashboardPages.dates(item) + " · " + item.downloads() + (item.downloads() == 1 ? " download" : " downloads")
            + (item.version() > 1 ? " · v" + item.version() : "");
        author(item, x, metaCy, right, meta);
        String text = (item.tags().isEmpty() ? "" : DashboardPages.tagLine(item.tags()) + "  ")
            + (item.description().isEmpty() ? item.tags().isEmpty() ? "No description" : "" : item.description());
        gui.text(gui.fit(text, right - x, T_LABEL, false), x, ui.ty(textCy, T_LABEL, false), T_LABEL,
            item.description().isEmpty() ? gui.faint : blend(gui.ink, gui.muted, .4f), false);

        int by = card.bottom() - CARD_PAD - BUTTON_H;
        boolean busy = item.id().equals(communityImporting);
        int getW = ui.pillWidth("Get", true, T_LABEL);
        Box get = box(right - getW, by, getW, BUTTON_H);
        ui.pill("online.get." + item.id(), get, busy ? "..." : "Get", "save", PRIMARY, !busy, () -> importCommunity(item.code()));
        if (ui.over(get)) ui.tip("See what it changes before it is installed", get);
        codePill("online.copy." + item.id(), get.x - GRID * 2, by, item.code());

        int vx = vote(item, "Like", item.likes(), 1, x, by, own);
        vote(item, "Dislike", item.dislikes(), -1, vx + GRID * 2, by, own);
    }

    /** Copies a code on click; its right edge is {@code right}. */
    private void codePill(String key, int right, int y, String code) {
        int w = gui.textWidth(code, T_LABEL, true) + PILL_PAD_X * 2;
        Box b = box(right - w, y, w, BUTTON_H);
        ui.pill(key, b, code, null, GHOST, true, () -> {
            net.minecraft.client.MinecraftClient.getInstance().keyboard.setClipboard(code);
            configNotice("Code copied", code, true);
        });
        if (ui.over(b)) ui.tip("Click to copy the code", b);
    }

    /** A vote with its count; yours is lit, and a second click takes it back. You cannot vote on your own configs. */
    private int vote(Listing item, String label, int count, int value, int x, int y, boolean own) {
        boolean mine = KothCommunityConfigs.myLike(item.id()) == value;
        int color = tone(value > 0 ? GREEN : RED);
        String shown = label + " " + count;
        int w = gui.textWidth(shown, T_LABEL, true) + GRID * 5;
        Box b = box(x, y, w, BUTTON_H);
        float h = ui.hover("online.vote." + label + item.id(), !own && ui.over(b));
        int fill = mine ? DashboardBase.alpha(color, .18f) : DashboardBase.alpha(gui.ink, .07f * h);
        gui.plate(b, R_PILL, fill, fill, mine ? DashboardBase.alpha(color, .55f) : DashboardBase.alpha(gui.ink, .10f + .06f * h));
        gui.text(shown, b.x + (w - gui.textWidth(shown, T_LABEL, true)) / 2, ui.ty(y + BUTTON_H / 2, T_LABEL, true), T_LABEL,
            mine ? color : blend(gui.muted, gui.ink, h), true);
        if (!own) gui.tap(b, () -> KothCommunityConfigs.like(gui.settings, item.id(), mine ? 0 : value).whenComplete((updated, failure) -> {
            if (failure != null) later(() -> configNotice("Vote failed", KothCommunityConfigs.message(failure), false));
        }), null);
        return b.right();
    }

    private void report(Listing item, String reason) {
        KothCommunityConfigs.report(gui.settings, item.id(), reason).whenComplete((done, failure) -> later(() -> {
            if (failure != null) configNotice("Report failed", KothCommunityConfigs.message(failure), false);
            else configNotice("Report sent", item.name(), true);
        }));
    }

    // =====================================================================
    // Preview before installing
    // =====================================================================

    private void drawPlan(Box card) {
        var plan = communityPlan;
        gui.plate(card, R_CARD, gui.cardFill, gui.cardFill, DashboardBase.alpha(gui.accent, .55f));
        int x = card.x + CARD_PAD, right = card.right() - CARD_PAD, nameCy = card.y + CARD_PAD + BUTTON_H / 2;
        String title = gui.fit(plan.name(), (right - x) / 2, T_HEADING, true);
        gui.text(title, x, ui.ty(nameCy, T_HEADING, true), T_HEADING, gui.ink, true);
        int after = x + gui.textWidth(title, T_HEADING, true) + GRID * 2;
        String by = "v" + plan.version() + " by " + plan.author() + (plan.versionMismatch() ? " · made for KOTH " + plan.publishedVersion() : "");
        gui.text(gui.fit(by, right - after, T_LABEL, false), after, ui.ty(nameCy, T_LABEL, false), T_LABEL, gui.muted, false);

        int half = (right - x - GAP * 2) / 2, second = x + half + GAP * 2, line = card.y + CARD_PAD + BUTTON_H + GRID * 2;
        planLine("Turns on", plan.turnOn(), "Nothing new", x, line, half, tone(GREEN));
        planLine("Turns off", plan.turnOff(), "Nothing", second, line, half, gui.ink);
        planLine("Changes settings of", plan.changed(), "Same settings as yours", x, line + 9 * GRID, half, gui.ink);
        planLine("Keeps from your setup", plan.kept(), "Nothing", second, line + 9 * GRID, half, gui.ink);

        int y = card.bottom() - CARD_PAD - BUTTON_H, bx = right;
        boolean unsaved = System.currentTimeMillis() - loadArmedAt < 5000;
        String load = unsaved ? "Lose unsaved changes & load" : "Add & load";
        int w = ui.pillWidth(load, false, T_LABEL);
        Box button = box(bx - w, y, w, BUTTON_H);
        ui.pill("plan.load", button, load, null, unsaved ? DANGER : PRIMARY, true, () -> {
            if (!unsaved && gui.settings.unsavedChanges()) {
                loadArmedAt = System.currentTimeMillis();
                configNotice("Unsaved changes", "Save your setup in Your configs, or click again", false);
                return;
            }
            loadArmedAt = 0;
            installPlan(true);
        });
        bx = button.x - GRID * 2;
        w = ui.pillWidth("Add", false, T_LABEL);
        button = box(bx - w, y, w, BUTTON_H);
        ui.pill("plan.add", button, "Add", null, GHOST, true, () -> installPlan(false));
        if (ui.over(button)) ui.tip("Save it in Your configs without loading it", button);
        bx = button.x - GRID * 2;
        w = ui.pillWidth("Cancel", false, T_LABEL);
        button = box(bx - w, y, w, BUTTON_H);
        ui.pill("plan.cancel", button, "Cancel", null, GHOST, true, () -> communityPlan = null);
        bx = button.x - GRID * 2;
        int cy = y + BUTTON_H / 2;
        if (plan.risky().isEmpty()) return;
        // Risky modules stay off unless you allow them here.
        Box allow = box(x, cy - SWITCH_H / 2, SWITCH_W, SWITCH_H);
        ui.switchControl("plan.risky", allow, planAllowRisky, () -> planAllowRisky = !planAllowRisky);
        String risk = (planAllowRisky ? "Turns on risky: " : "Keeps off risky: ") + String.join(", ", plan.risky());
        gui.text(gui.fit(risk, bx - allow.right() - GRID * 4, T_LABEL, false), allow.right() + GRID * 2, ui.ty(cy, T_LABEL, false), T_LABEL,
            tone(planAllowRisky ? RED : WARN), false);
    }

    private void planLine(String label, List<String> names, String none, int x, int y, int width, int color) {
        String head = names.isEmpty() ? label : label + " (" + names.size() + ")";
        gui.text(gui.fit(head, width, T_LABEL, true), x, ui.ty(y + 2 * GRID, T_LABEL, true), T_LABEL, names.isEmpty() ? gui.muted : color, true);
        gui.text(gui.fit(names.isEmpty() ? none : String.join(", ", names), width, T_LABEL, false), x, ui.ty(y + 6 * GRID, T_LABEL, false), T_LABEL,
            names.isEmpty() ? gui.faint : gui.muted, false);
    }

    // =====================================================================
    // Sharing
    // =====================================================================

    private void drawPublish(Box card) {
        gui.plate(card, R_CARD, gui.cardFill, gui.cardFill, DashboardBase.alpha(gui.accent, .55f));
        int x = card.x + CARD_PAD, right = card.right() - CARD_PAD, titleCy = card.y + CARD_PAD + T_HEADING / 2;
        if (lastPublishedCode != null) {
            gui.text("Shared. Your code is " + lastPublishedCode, x, ui.ty(titleCy, T_HEADING, true), T_HEADING, gui.ink, true);
            String who = switch (publishVisibility) {
                case "unlisted" -> "It is copied. Only people with the code can open it.";
                case "private" -> "Only you can open it. Make share codes in My uploads.";
                default -> "It is copied. Everyone can see this config in Online.";
            };
            gui.text(gui.fit(who, right - x, T_BODY, false), x, ui.ty(titleCy + 7 * GRID, T_BODY, false), T_BODY, gui.muted, false);
            int w = ui.pillWidth("Done", false, T_BODY);
            ui.pill("publish.done", box(right - w, card.bottom() - CARD_PAD - CONTROL_H, w, CONTROL_H), "Done", null, PRIMARY, true, () -> {
                publishConfig = null;
                lastPublishedCode = null;
            });
            return;
        }
        gui.text(gui.fit("Share “" + publishConfig + "”", right - x, T_HEADING, true), x, ui.ty(titleCy, T_HEADING, true), T_HEADING, gui.ink, true);
        int y = card.y + CARD_PAD + 5 * GRID + GRID, w = right - x;
        int nameW = w * 3 / 10;
        ui.input(NAME_ID, box(x, y, nameW, CONTROL_H), publishName, "Name", 40, false, value -> publishName = value, () -> gui.edit = null);
        ui.input(TEXT_ID, box(x + nameW + GRID * 2, y, w - nameW - GRID * 2, CONTROL_H), publishDescription, "Short description (optional)", 160, false,
            value -> publishDescription = value, () -> gui.edit = null);
        y += CONTROL_H + GRID * 2;

        int shareW = ui.pillWidth("Share", true, T_BODY), cancelW = ui.pillWidth("Cancel", false, T_BODY), pickW = 24 * GRID;
        Box share = box(right - shareW, y, shareW, CONTROL_H), cancel = box(share.x - GRID * 2 - cancelW, y, cancelW, CONTROL_H);
        Box seen = box(cancel.x - GRID * 2 - pickW, y, pickW, CONTROL_H), kind = box(seen.x - GRID * 2 - pickW, y, pickW, CONTROL_H);
        ui.input(TAGS_ID, box(x, y, kind.x - GRID * 2 - x, CONTROL_H), publishTags, "Tags: crystal, fast", 80, false,
            value -> publishTags = value, () -> gui.edit = null);
        ui.pill("publish.kind", kind, publishCategory.isEmpty() ? "Category" : publishCategory, null, GHOST, true, () ->
            gui.showPopup(kind, publishCategory, KothCommunityConfigs.CATEGORIES, chosen -> publishCategory = chosen));
        if (ui.over(kind)) ui.tip("Category", kind);
        ui.pill("publish.seen", seen, DashboardPages.visibilityLabel(publishVisibility), null, GHOST, true, () -> chooseVisibility(seen, publishVisibility,
            chosen -> publishVisibility = chosen));
        if (ui.over(seen)) ui.tip("Public: in the list. Unlisted: only with the code. Private: only you.", seen);
        ui.pill("publish.cancel", cancel, "Cancel", null, GHOST, true, () -> publishConfig = null);
        ui.pill("publish.share", share, publishing ? "..." : "Share", "upload", PRIMARY, !publishing && !publishName.isBlank() && !publishCategory.isEmpty(), this::publish);
        if (ui.over(share)) ui.tip(publishCategory.isEmpty() ? "Choose a category first." : "Uploads it with your Minecraft name. Servers, webhooks and paths are removed first.", share);
    }

    private void publish() {
        publishing = true;
        List<String> tags = Arrays.stream(publishTags.split(",")).map(String::strip).filter(tag -> !tag.isEmpty()).limit(5).toList();
        KothCommunityConfigs.publish(gui.settings, publishConfig, publishName, publishCategory, publishDescription,
            publishVisibility, tags).whenComplete((published, failure) -> later(() -> {
                publishing = false;
                if (failure != null) { configNotice("Share failed", KothCommunityConfigs.message(failure), false); return; }
                lastPublishedCode = published.code();
                net.minecraft.client.MinecraftClient.getInstance().keyboard.setClipboard(published.code());
                communityRefresh(1);
            }));
    }

    private void chooseVisibility(Box anchor, String current, java.util.function.Consumer<String> choose) {
        var labels = KothCommunityConfigs.VISIBILITIES.stream().map(DashboardPages::visibilityLabel).toList();
        gui.showPopup(anchor, DashboardPages.visibilityLabel(current), labels, chosen -> choose.accept(KothCommunityConfigs.VISIBILITIES.get(labels.indexOf(chosen))));
    }

    // =====================================================================
    // My uploads
    // =====================================================================

    private void drawUploads(Box content) {
        var status = KothCommunityConfigs.mineStatus();
        boolean loading = status == Status.LOADING;
        int left = content.x + PAD, width = content.w - PAD * 2;
        int refreshW = ui.pillWidth("Refresh", true, T_BODY);
        Box refresh = box(content.right() - PAD - refreshW, content.y + PAD, refreshW, TOOLBAR_H);
        ui.pill("uploads.refresh", refresh, "Refresh", "refresh", GHOST, !loading, () -> KothCommunityConfigs.refreshMine(gui.settings));
        ui.header(content, "Configs", loading ? "Loading..." : null, refresh.x - CARD_PAD);
        int y = ui.configTabs(content).bottom() + GAP;
        if (communityPlan != null) {
            drawPlan(box(left, y, width, PLAN_H));
            y += PLAN_H + GAP;
        }
        if (status == Status.ERROR) y = errorBar(box(left, y, width, 10 * GRID), KothCommunityConfigs.mineError(), () -> KothCommunityConfigs.refreshMine(gui.settings));

        var items = KothCommunityConfigs.myListings();
        Box view = viewportFrom(content, y);
        if (items.isEmpty()) {
            if (loading) ui.emptyState(view, "Loading your uploads...", "Asking the KOTH server.");
            else if (status == Status.ERROR) ui.emptyState(view, "Couldn't load your uploads", "Check your connection and press Retry.");
            else ui.emptyState(view, "You haven't shared a config yet", "Open the menu of one of your configs and press Share online.");
            return;
        }
        int total = INSET * 2 - GAP;
        for (var item : items) total += CARD_H + GAP + (item.id().equals(mineOpen) ? panelHeight() + GRID * 2 : 0);
        int all = total, shown = ui.scroll("uploads", view, total);
        ui.clipped(view, () -> {
            int cy = view.y + INSET - shown;
            for (var item : items) {
                Box card = box(view.x + INSET, cy, view.w - INSET * 2, CARD_H);
                boolean open = item.id().equals(mineOpen);
                int panel = open ? panelHeight() : 0;
                if (card.bottom() + panel + GRID * 2 >= view.y && card.y <= view.bottom()) {
                    uploadCard(card, item, open);
                    if (open) drawPanel(box(card.x, card.bottom() + GRID * 2, card.w, panel), item);
                }
                cy += CARD_H + GAP + (open ? panel + GRID * 2 : 0);
            }
        });
        ui.edgeFades(view, shown, all);
        ui.scrollBar("uploads", view, shown, all);
    }

    private void uploadCard(Box card, Listing item, boolean open) {
        float h = ui.hover("uploads.card." + item.id(), ui.over(card));
        int fill = blend(gui.cardFill, gui.cardHover, h);
        gui.plate(card, R_CARD, fill, fill, blend(gui.cardBorder, DashboardBase.alpha(gui.accent, .55f), open ? 1 : h * .6f));
        int x = card.x + CARD_PAD, right = card.right() - CARD_PAD;
        int nameCy = card.y + CARD_PAD + BUTTON_H / 2, metaCy = nameCy + 6 * GRID, textCy = metaCy + 5 * GRID;
        int seenW = 22 * GRID;
        Box seen = box(right - seenW, card.y + CARD_PAD, seenW, BUTTON_H);
        boolean busy = item.id().equals(mineBusy);
        ui.pill("uploads.seen." + item.id(), seen, busy ? "..." : DashboardPages.visibilityLabel(item.visibility()), null, GHOST, !busy, () ->
            chooseVisibility(seen, item.visibility(), chosen -> {
                if (chosen.equals(item.visibility())) return;
                mineBusy = item.id();
                KothCommunityConfigs.setVisibility(gui.settings, item.id(), chosen).whenComplete((updated, failure) -> later(() -> {
                    mineBusy = null;
                    if (failure != null) configNotice("Visibility", KothCommunityConfigs.message(failure), false);
                }));
            }));
        if (ui.over(seen)) ui.tip("Who can open it", seen);
        codePill("uploads.copy." + item.id(), seen.x - GRID * 2, seen.y, item.code());
        names(item, x, nameCy, seen.x - 40 * GRID, true);
        String meta = " · v" + item.version() + " · " + item.downloads() + (item.downloads() == 1 ? " download" : " downloads")
            + " · " + item.likes() + (item.likes() == 1 ? " like" : " likes") + ", " + item.dislikes() + (item.dislikes() == 1 ? " dislike" : " dislikes")
            + " · " + DashboardPages.dates(item) + (item.reports() > 0 ? " · " + item.reports() + (item.reports() == 1 ? " report" : " reports") : "");
        author(item, x, metaCy, right, meta);
        String text = item.hidden() ? "Hidden from the list after reports. Share codes still work."
            : item.description().isEmpty() ? "No description" : item.description();
        gui.text(gui.fit(text, right - x, T_LABEL, false), x, ui.ty(textCy, T_LABEL, false), T_LABEL,
            item.hidden() ? RED : item.description().isEmpty() ? gui.faint : blend(gui.ink, gui.muted, .4f), false);

        int by = card.bottom() - CARD_PAD - BUTTON_H;
        String[][] panels = {{"Update", "update"}, {"Versions", "versions"}, {"Downloads", "downloads"}, {"Share codes", "share"}};
        for (String[] panel : panels) {
            int w = ui.pillWidth(panel[0], false, T_LABEL);
            boolean current = open && panel[1].equals(mineMode);
            ui.pill("uploads." + panel[1] + item.id(), box(x, by, w, BUTTON_H), panel[0], null, current ? PRIMARY : GHOST, true, () -> openMinePanel(item, panel[1]));
            x += w + GRID * 2;
        }
        boolean armed = item.id().equals(deleteArmed);
        String label = armed ? "Click again to delete" : "Delete";
        int w = ui.pillWidth(label, true, T_LABEL);
        if (right - w < x) { label = armed ? "Sure?" : "Delete"; w = ui.pillWidth(label, false, T_LABEL); }
        ui.pill("uploads.delete." + item.id(), box(right - w, by, w, BUTTON_H), label, right - w - ICON >= x ? "trash" : null, DANGER, true, () -> {
            if (!armed) {
                deleteArmed = item.id();
                deleteArmedAt = System.currentTimeMillis();
                return;
            }
            deleteArmed = null;
            KothCommunityConfigs.unpublish(gui.settings, item.id()).whenComplete((done, failure) -> later(() -> {
                if (failure != null) configNotice("Delete failed", KothCommunityConfigs.message(failure), false);
                else {
                    configNotice("No longer shared", item.name(), true);
                    if (item.id().equals(mineOpen)) mineOpen = null;
                }
            }));
        });
    }

    private static final int PANEL_ROW = 7 * GRID;

    private int panelHeight() {
        int rows = switch (mineMode == null ? "" : mineMode) {
            case "versions" -> Math.max(1, mineVersions.size());
            case "downloads" -> 1 + (mineDownloaders == null ? 0 : Math.min(DashboardPages.MAX_DOWNLOADERS, mineDownloaders.named().size()));
            case "share" -> 1 + Math.max(1, mineCodes.size());
            default -> 1;
        };
        return rows * PANEL_ROW + GAP * 2;
    }

    private void drawPanel(Box panel, Listing item) {
        int wellFill = ui.well(0);
        gui.plate(panel, R_CARD, wellFill, wellFill, ui.fieldBorder());
        int x = panel.x + CARD_PAD, right = panel.right() - CARD_PAD, cy = panel.y + GAP + PANEL_ROW / 2;
        boolean busy = item.id().equals(mineBusy);
        switch (mineMode == null ? "" : mineMode) {
            case "update" -> {
                var names = List.copyOf(gui.settings.preferences.profiles.keySet());
                String lead = "New version from";
                gui.text(lead, x, ui.ty(cy, T_LABEL, false), T_LABEL, gui.muted, false);
                x += gui.textWidth(lead, T_LABEL, false) + GRID * 2;
                Box pick = box(x, cy - BUTTON_H / 2, 40 * GRID, BUTTON_H);
                ui.pill("panel.pick", pick, mineUpdateConfig == null ? "No saved configs" : gui.fit(mineUpdateConfig, pick.w - PILL_PAD_X * 2, T_LABEL, true),
                    null, GHOST, !names.isEmpty(), () -> gui.showPopup(pick, mineUpdateConfig, names, chosen -> mineUpdateConfig = chosen));
                int upW = ui.pillWidth("Upload", true, T_LABEL);
                Box up = box(right - upW, pick.y, upW, BUTTON_H);
                ui.input(NOTE_ID, box(pick.right() + GRID * 2, pick.y, up.x - pick.right() - GRID * 4, BUTTON_H), mineUpdateNote, "What changed? (optional)", 80, false,
                    value -> mineUpdateNote = value, () -> gui.edit = null);
                ui.pill("panel.upload", up, busy ? "..." : "Upload", "upload", PRIMARY, !busy && mineUpdateConfig != null, () -> {
                    mineBusy = item.id();
                    KothCommunityConfigs.uploadVersion(gui.settings, item.id(), mineUpdateConfig, mineUpdateNote).whenComplete((version, failure) -> later(() -> {
                        mineBusy = null;
                        if (failure != null) { configNotice("Update failed", KothCommunityConfigs.message(failure), false); return; }
                        configNotice("Config updated", item.name() + " is now v" + version + ", same code", true);
                        mineOpen = null;
                        gui.edit = null;
                    }));
                });
            }
            case "versions" -> {
                if (mineVersions.isEmpty()) { note(minePanelLoading ? "Loading..." : "No versions kept", x, cy, right); return; }
                for (var version : mineVersions) {
                    boolean current = version.version() == item.version();
                    int w = ui.pillWidth("Preview", false, T_LABEL);
                    Box preview = box(right - w, cy - BUTTON_H / 2, w, BUTTON_H);
                    ui.pill("panel.version." + version.version(), preview, "Preview", null, GHOST, true, () -> previewCommunity(item.code(), version.version()));
                    String line = "v" + version.version() + (current ? " (current)" : "") + " · " + (version.note().isEmpty() ? "No note" : version.note())
                        + " · " + DashboardPages.ago(version.createdAt());
                    gui.text(gui.fit(line, preview.x - GAP - x, T_LABEL, current), x, ui.ty(cy, T_LABEL, current), T_LABEL, current ? gui.ink : gui.muted, current);
                    cy += PANEL_ROW;
                }
            }
            case "downloads" -> {
                var who = mineDownloaders;
                if (who == null) { note(minePanelLoading ? "Loading..." : "Could not load the downloads", x, cy, right); return; }
                note(who.players() == 0 ? "Nobody has downloaded it yet. Your own downloads don't count."
                    : who.players() + (who.players() == 1 ? " player" : " players") + (who.unnamed() > 0 ? ", " + who.unnamed() + " without a name" : ""), x, cy, right);
                int listed = 0;
                for (var player : who.named()) {
                    if (listed++ >= DashboardPages.MAX_DOWNLOADERS) break;
                    cy += PANEL_ROW;
                    gui.text(player.name(), x, ui.ty(cy, T_LABEL, true), T_LABEL, gui.ink, true);
                    gui.text(DashboardPages.ago(player.at()), x + gui.textWidth(player.name(), T_LABEL, true) + GRID * 2, ui.ty(cy, T_LABEL, false), T_LABEL, gui.muted, false);
                }
            }
            case "share" -> {
                List<String> spans = List.of("1 hour", "24 hours", "7 days", "Never expires");
                int[] hours = {1, 24, 168, 0};
                List<String> limits = List.of("1 use", "5 uses", "Any uses");
                int[] uses = {1, 5, 0};
                String span = spans.getLast(), limit = limits.getLast();
                for (int i = 0; i < hours.length; i++) if (hours[i] == shareHours) span = spans.get(i);
                for (int i = 0; i < uses.length; i++) if (uses[i] == shareUses) limit = limits.get(i);
                String spanNow = span, limitNow = limit;
                Box time = box(x, cy - BUTTON_H / 2, 28 * GRID, BUTTON_H), count = box(time.right() + GRID * 2, time.y, 22 * GRID, BUTTON_H);
                ui.pill("panel.time", time, span, null, GHOST, true, () -> gui.showPopup(time, spanNow, spans, chosen -> shareHours = hours[spans.indexOf(chosen)]));
                ui.pill("panel.uses", count, limit, null, GHOST, true, () -> gui.showPopup(count, limitNow, limits, chosen -> shareUses = uses[limits.indexOf(chosen)]));
                int w = ui.pillWidth("Create code", true, T_LABEL);
                ui.pill("panel.create", box(right - w, time.y, w, BUTTON_H), busy ? "..." : "Create code", "plus", PRIMARY, !busy, () -> {
                    mineBusy = item.id();
                    KothCommunityConfigs.createShareCode(gui.settings, item.id(), shareHours, shareUses).whenComplete((created, failure) -> later(() -> {
                        mineBusy = null;
                        if (failure != null) { configNotice("Share code", KothCommunityConfigs.message(failure), false); return; }
                        net.minecraft.client.MinecraftClient.getInstance().keyboard.setClipboard(created.code());
                        configNotice("Share code copied", created.code(), true);
                        if (item.id().equals(mineOpen)) reloadCodes(item.id());
                    }));
                });
                cy += PANEL_ROW;
                if (mineCodes.isEmpty()) { note(minePanelLoading ? "Loading..." : "No active codes. A code opens this config even when it is private.", x, cy, right); return; }
                for (var code : mineCodes) {
                    int codeW = gui.textWidth(code.code(), T_LABEL, true) + PILL_PAD_X * 2, revokeW = ui.pillWidth("Revoke", false, T_LABEL);
                    codePill("panel.code." + code.code(), x + codeW, cy - BUTTON_H / 2, code.code());
                    ui.pill("panel.revoke." + code.code(), box(right - revokeW, cy - BUTTON_H / 2, revokeW, BUTTON_H), "Revoke", null, DANGER, true, () ->
                        KothCommunityConfigs.revokeShareCode(gui.settings, code.code()).whenComplete((done, failure) -> later(() -> {
                            if (failure != null) configNotice("Revoke failed", KothCommunityConfigs.message(failure), false);
                            else mineCodes = mineCodes.stream().filter(other -> !other.code().equals(code.code())).toList();
                        })));
                    note((code.expiresAt() == 0 ? "never expires" : "expires in " + DashboardPages.until(code.expiresAt())) + " · "
                        + (code.usesLeft() < 0 ? "any uses" : code.usesLeft() + (code.usesLeft() == 1 ? " use left" : " uses left")),
                        x + codeW + GAP, cy, right - revokeW - GAP);
                    cy += PANEL_ROW;
                }
            }
            default -> {}
        }
    }

    // =====================================================================
    // Shared pieces
    // =====================================================================

    private void note(String text, int x, int cy, int right) {
        gui.text(gui.fit(text, Math.max(0, right - x), T_LABEL, false), x, ui.ty(cy, T_LABEL, false), T_LABEL, gui.muted, false);
    }

    /** Title and its chips on one line, ending before {@code right}. */
    private void names(Listing item, int x, int cy, int right, boolean mine) {
        String title = gui.fit(item.name(), Math.max(0, right - x - 22 * GRID), T_HEADING, true);
        gui.text(title, x, ui.ty(cy, T_HEADING, true), T_HEADING, gui.ink, true);
        x += gui.textWidth(title, T_HEADING, true) + GRID * 2;
        x = chip(item.category(), x, cy, right, ui.accentText());
        if (item.pinned() && !mine) x = chip("Pinned", x, cy, right, tone(WARN));
        if (item.featured()) x = chip("Featured", x, cy, right, tone(WARN));
        if (item.verified()) x = chip("Verified", x, cy, right, tone(0xFF60C8FF));
        if (item.hidden()) chip("Hidden", x, cy, right, RED);
    }

    private int chip(String label, int x, int cy, int right, int color) {
        int w = gui.textWidth(label, T_MICRO, true) + GRID * 3;
        if (x + w > right) return x;
        Box b = box(x, cy - CHIP_H / 2, w, CHIP_H);
        int fill = DashboardBase.alpha(color, .14f);
        gui.plate(b, R_CHIP, fill, fill, DashboardBase.alpha(color, .35f));
        gui.text(label, x + (w - gui.textWidth(label, T_MICRO, true)) / 2, ui.ty(cy, T_MICRO, true), T_MICRO, color, true);
        return b.right() + GRID + GRID / 2;
    }

    /** "by name", a chip for the KOTH owners (set by the server, so a name cannot fake it) and the rest of the line. */
    private void author(Listing item, int x, int cy, int right, String rest) {
        String name = gui.fit("by " + item.author(), Math.max(0, (right - x) / 2), T_LABEL, true);
        gui.text(name, x, ui.ty(cy, T_LABEL, true), T_LABEL, blend(gui.ink, gui.muted, .25f), true);
        x += gui.textWidth(name, T_LABEL, true);
        if (item.pinned()) x = chip(item.byCoOwner() ? "Co-owner" : "Owner", x + GRID * 2, cy, right, tone(item.byCoOwner() ? 0xFFA98BFF : WARN));
        note(item.pinned() && rest.startsWith(" · ") ? rest.substring(3) : rest, x, cy, right);
    }

    private int errorBar(Box bar, String text, Runnable retry) {
        gui.plate(bar, R_CARD, DashboardBase.alpha(RED, .10f), DashboardBase.alpha(RED, .10f), DashboardBase.alpha(RED, .40f));
        int w = ui.pillWidth("Retry", false, T_LABEL), cy = bar.y + bar.h / 2;
        Box button = box(bar.right() - GAP - w, cy - BUTTON_H / 2, w, BUTTON_H);
        gui.text(gui.fit(text, button.x - GAP - bar.x - CARD_PAD, T_LABEL, false), bar.x + CARD_PAD, ui.ty(cy, T_LABEL, false), T_LABEL, gui.ink, false);
        ui.pill("online.retry", button, "Retry", null, GHOST, true, retry);
        return bar.bottom() + GAP;
    }

    /** Signal colours are light pastels for the dark look; on white cards they need more ink. */
    private int tone(int color) {
        return gui.light ? blend(color, 0xFF000000, .40f) : color;
    }

    // =====================================================================
    // Actions
    // =====================================================================

    void configNotice(String title, String message, boolean ok) {
        gui.settings.notices.add("config:" + title, title + (message == null || message.isEmpty() ? "" : " · " + message), ok);
        if (!ok) dev.koth.ui.KothUiSounds.reject();
    }

    /** Asks for a file, then exports a config (null: the current setup) or adds the chosen one to your configs. */
    void configTransfer(String name, boolean exporting) {
        try {
            var file = dev.koth.config.KothConfigDialogs.choose(exporting, name == null ? "Current setup" : name);
            if (file == null) return;
            if (exporting) {
                gui.settings.exportConfig(name, file);
                configNotice("Config exported", file.getFileName().toString(), true);
            } else configNotice("Config imported", gui.settings.importConfig(file) + ", press Load to use it", true);
        } catch (java.io.IOException | RuntimeException | LinkageError error) {
            configNotice(exporting ? "Export failed" : "Import failed", error.getMessage() == null ? "Unknown error" : error.getMessage(), false);
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Config transfer failed", error);
        }
    }

    void communityRefresh(int page) {
        communityPage = page;
        KothCommunityConfigs.refresh(gui.settings, communityCategory, communitySort, communitySearch, page);
    }

    /** Opens the share form for one of your configs. */
    void openPublish(String config) {
        communityTab = true;
        communityMine = false;
        publishConfig = config;
        publishName = config;
        publishDescription = "";
        publishCategory = "";
        publishVisibility = "public";
        publishTags = "";
        lastPublishedCode = null;
        gui.edit = null;
        if (KothCommunityConfigs.status() == Status.IDLE) communityRefresh(1);
    }

    /** Uploads a config to every upload that came from it; the loaded one is saved first. */
    void updatePublished(String config, boolean loaded) {
        if (updating != null) return;
        if (loaded) {
            try { gui.settings.overwriteConfig(config); }
            catch (java.io.IOException failure) { configNotice("Update failed", failure.getMessage(), false); return; }
        }
        updating = config;
        KothCommunityConfigs.updatePublished(gui.settings, config).whenComplete((versions, failure) -> later(() -> {
            updating = null;
            if (failure != null) configNotice("Update failed", KothCommunityConfigs.message(failure), false);
            else configNotice("Online copy updated", versions.size() == 1 ? config + " is now v" + versions.getFirst() : versions.size() + " uploads", true);
        }));
    }

    private void importCommunity(String code) { previewCommunity(code, 0); }

    /** Downloads and checks a config, then shows what it would change; nothing is saved yet. */
    private void previewCommunity(String code, int version) {
        String id = KothCommunityConfigs.normalizeCode(code), share = KothCommunityConfigs.normalizeShareCode(code);
        if (id == null && share == null) { configNotice("Not a KOTH code", "Codes look like KOTH-ABCD2345", false); return; }
        communityImporting = id != null ? id : share;
        var asked = keepMine();
        KothCommunityConfigs.preview(gui.settings, code, asked, version)
            .whenComplete((plan, failure) -> later(() -> {
                communityImporting = null;
                if (failure != null) { configNotice("Could not open it", KothCommunityConfigs.message(failure), false); return; }
                communityPlan = plan;
                planAllowRisky = false;
                loadArmedAt = 0;
                if (!asked.equals(keepMine())) keepChanged();
            }));
    }

    private KothCommunityConfigs.KeepMine keepMine() { return new KothCommunityConfigs.KeepMine(keepBinds, keepHud, keepVisuals); }

    /** Works the open preview out again, so it installs what "Keep my" says now. */
    private void keepChanged() {
        if (communityPlan == null) return;
        var next = KothCommunityConfigs.replan(gui.settings, communityPlan, keepMine());
        // Risky modules you have not seen in the list need a new yes.
        if (!communityPlan.risky().containsAll(next.risky())) planAllowRisky = false;
        communityPlan = next;
    }

    private void installPlan(boolean load) {
        var plan = communityPlan;
        if (plan == null) return;
        try {
            var imported = KothCommunityConfigs.install(gui.settings, plan, planAllowRisky, load);
            communityPlan = null;
            if (load && !imported.loaded()) configNotice("Could not load it", imported.configName() + " was added, your setup is as it was", false);
            else configNotice(load ? "Config loaded" : "Config added", imported.configName(), true);
            communityCode = "";
            if (!communityMine) communityRefresh(1);
        } catch (java.io.IOException failure) { configNotice("Import failed", failure.getMessage(), false); }
    }

    private void openMinePanel(Listing item, String mode) {
        gui.edit = null;
        if (item.id().equals(mineOpen) && mode.equals(mineMode)) { mineOpen = null; mineMode = null; return; }
        String id = item.id();
        mineOpen = id;
        mineMode = mode;
        mineVersions = List.of();
        mineCodes = List.of();
        mineDownloaders = null;
        if (mode.equals("update")) {
            var names = List.copyOf(gui.settings.preferences.profiles.keySet());
            String source = names.stream().filter(name -> KothCommunityConfigs.publishedFrom(name).stream().anyMatch(up -> up.id().equals(id))).findFirst()
                .orElse(gui.settings.preferences.loadedConfig);
            mineUpdateConfig = names.contains(source) ? source : names.isEmpty() ? null : names.getFirst();
            mineUpdateNote = "";
            return;
        }
        minePanelLoading = true;
        if (mode.equals("share")) { reloadCodes(id); return; }
        boolean versions = mode.equals("versions");
        (versions ? KothCommunityConfigs.versions(gui.settings, id) : KothCommunityConfigs.downloaders(gui.settings, id)).whenComplete((answer, failure) -> later(() -> {
            if (!id.equals(mineOpen) || !mode.equals(mineMode)) return;
            minePanelLoading = false;
            if (failure != null) configNotice(versions ? "Versions" : "Downloads", KothCommunityConfigs.message(failure), false);
            else if (answer instanceof KothCommunityConfigs.Downloaders who) mineDownloaders = who;
            else if (answer instanceof List<?> list) mineVersions = list.stream().map(KothCommunityConfigs.Version.class::cast).toList();
        }));
    }

    private void reloadCodes(String id) {
        KothCommunityConfigs.shareCodes(gui.settings, id).whenComplete((list, failure) -> later(() -> {
            if (!id.equals(mineOpen) || !"share".equals(mineMode)) return;
            minePanelLoading = false;
            if (failure != null) configNotice("Share codes", KothCommunityConfigs.message(failure), false);
            else mineCodes = list;
        }));
    }

    private static void later(Runnable task) {
        net.minecraft.client.MinecraftClient.getInstance().execute(task);
    }
}
