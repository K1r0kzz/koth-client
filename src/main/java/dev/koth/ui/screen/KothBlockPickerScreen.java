package dev.koth.ui.screen;

import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.block.Block;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Block picker for "blocks" settings (Block Scanner › Target Blocks): every block as a card with its icon and the
 * colour its box is drawn in, tabs (Popular, Ores, Storage, Base Signs, All), a search, and the chosen blocks as chips
 * on top. Done or Esc saves the selection as comma-separated block IDs.
 */
public final class KothBlockPickerScreen extends Screen {
    private static final int CELL = 38, GAP = 4, PAD = 16;
    private static final int INK = 0xFFEDEFF3, MUTED = 0xFF8A909C, FAINT = 0xFF5C626E;

    private record Entry(Block block, ItemStack stack, Identifier id, String name, String search, int color) {}
    private record Tab(String label, Predicate<Entry> filter) {}
    private record Box(int x, int y, int w, int h) {
        boolean has(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
        int right() { return x + w; }
        int bottom() { return y + h; }
    }

    private static final Set<String> POPULAR = Set.of(
        "diamond_ore", "deepslate_diamond_ore", "ancient_debris", "emerald_ore", "deepslate_emerald_ore", "gold_ore",
        "deepslate_gold_ore", "nether_gold_ore", "iron_ore", "deepslate_iron_ore", "redstone_ore", "lapis_ore",
        "spawner", "trial_spawner", "chest", "trapped_chest", "ender_chest", "barrel", "shulker_box", "end_portal_frame",
        "beacon", "enchanting_table", "anvil", "respawn_anchor", "budding_amethyst", "amethyst_cluster", "hopper");
    private static final Set<String> STORAGE = Set.of(
        "chest", "trapped_chest", "ender_chest", "barrel", "hopper", "dispenser", "dropper", "furnace", "blast_furnace",
        "smoker", "crafter", "decorated_pot", "chiseled_bookshelf", "vault");
    private static final Set<String> BASE = Set.of(
        "crafting_table", "furnace", "enchanting_table", "anvil", "chipped_anvil", "damaged_anvil", "brewing_stand",
        "beacon", "respawn_anchor", "lodestone", "conduit", "ender_chest", "bookshelf", "lectern", "loom", "cartographer_table",
        "smithing_table", "grindstone", "stonecutter", "composter", "cauldron", "jukebox", "note_block", "piston",
        "sticky_piston", "observer", "redstone_lamp", "target", "end_rod", "glass", "torch", "lantern", "sea_lantern",
        "glowstone", "obsidian", "crying_obsidian", "netherite_block", "diamond_block", "emerald_block", "gold_block",
        "iron_block", "tnt", "nether_portal", "scaffolding", "hay_block");

    private final Screen parent;
    private final String title, subtitle;
    private final int accent;
    private final KothPaint paint;
    private final KothTypography type;
    private final ToIntFunction<Block> colorOf;
    private final Consumer<String> onDone;
    private final Set<Identifier> selected = new LinkedHashSet<>();
    private final List<Entry> all = new ArrayList<>();
    private final List<Tab> tabs = new ArrayList<>();
    private final Map<Identifier, Float> pick = new HashMap<>();
    private final Map<Identifier, Float> hover = new HashMap<>();
    private List<Entry> shown = List.of();
    private TextFieldWidget search;
    private int tab;
    private float scroll, scrollTarget, opened;
    private boolean saved;
    private long last = System.nanoTime();

    public KothBlockPickerScreen(Screen parent, String title, String subtitle, String value, int accent, KothPaint paint,
                                 KothTypography type, ToIntFunction<Block> colorOf, Consumer<String> onDone) {
        super(Text.literal(title));
        this.parent = parent;
        this.title = title;
        this.subtitle = subtitle;
        this.accent = accent | 0xFF000000;
        this.paint = paint;
        this.type = type;
        this.colorOf = colorOf;
        this.onDone = onDone;
        for (String token : value == null ? new String[0] : value.split(",")) {
            Identifier id = Identifier.tryParse(token.trim());
            if (id != null && !token.isBlank() && Registries.BLOCK.containsId(id)) selected.add(id);
        }
        tabs.add(new Tab("Popular", e -> POPULAR.contains(e.id().getPath())));
        tabs.add(new Tab("Ores", e -> e.id().getPath().endsWith("_ore") || e.id().getPath().equals("ancient_debris")));
        tabs.add(new Tab("Storage", e -> STORAGE.contains(e.id().getPath()) || e.id().getPath().endsWith("shulker_box")));
        tabs.add(new Tab("Base Signs", e -> BASE.contains(e.id().getPath()) || e.id().getPath().endsWith("_bed")));
        tabs.add(new Tab("All Blocks", e -> true));
    }

    // ---- layout ------------------------------------------------------------------------------
    private Box panel() {
        int w = Math.min(width - 24, 620), h = height - 24;
        return new Box(width / 2 - w / 2, 12, w, h);
    }
    private Box tabRow() { Box p = panel(); return new Box(p.x + PAD, p.y + 54, p.w - PAD * 2, 22); }
    private Box searchBox() { Box p = panel(); return new Box(p.x + PAD, p.y + 84, p.w - PAD * 2, 24); }
    private Box tray() { Box p = panel(); return new Box(p.x + PAD, p.y + 116, p.w - PAD * 2, 26); }
    private Box grid() {
        Box p = panel();
        int top = p.y + 152;
        return new Box(p.x + PAD, top, p.w - PAD * 2 - 8, p.bottom() - 46 - top);
    }
    private Box doneBox() { Box p = panel(); return new Box(p.right() - PAD - 92, p.bottom() - 34, 92, 22); }
    private Box clearBox() { Box d = doneBox(); return new Box(d.x - 100, d.y, 92, 22); }
    private int columns() { return Math.max(1, (grid().w + GAP) / (CELL + GAP)); }
    private int contentHeight() { return (shown.size() + columns() - 1) / columns() * (CELL + GAP); }
    private int maxScroll() { return Math.max(0, contentHeight() - grid().h); }

    private List<Box> tabBoxes() {
        List<Box> boxes = new ArrayList<>();
        Box row = tabRow();
        int x = row.x;
        for (Tab t : tabs) {
            int w = type.width(t.label(), 11, true) + 22;
            boxes.add(new Box(x, row.y, w, row.h));
            x += w + 6;
        }
        return boxes;
    }

    @Override
    protected void init() {
        if (all.isEmpty()) {
            for (Item item : Registries.ITEM) {
                if (item == Items.AIR || !(item instanceof BlockItem blockItem)) continue;
                Block block = blockItem.getBlock();
                Identifier id = Registries.BLOCK.getId(block);
                if (all.stream().anyMatch(e -> e.id().equals(id))) continue;
                ItemStack stack = item.getDefaultStack();
                String name = stack.getName().getString();
                all.add(new Entry(block, stack, id, name, (name + " " + id).toLowerCase(Locale.ROOT), colorOf.applyAsInt(block) | 0xFF000000));
            }
        }
        String query = search == null ? "" : search.getText();
        Box s = searchBox();
        search = new TextFieldWidget(textRenderer, s.x + 26, s.y + 8, s.w - 34, 12, Text.literal("Search"));
        search.setDrawsBackground(false);
        search.setMaxLength(64);
        search.setPlaceholder(Text.literal("Search blocks by name or ID…").withColor(FAINT));
        search.setText(query);
        search.setChangedListener(text -> { refilter(); scrollTarget = scroll = 0; });
        addDrawableChild(search);
        setInitialFocus(search);
        refilter();
    }

    private void refilter() {
        String query = search == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        Predicate<Entry> filter = query.isEmpty() ? tabs.get(tab).filter() : e -> true;
        List<Entry> next = new ArrayList<>();
        for (Entry entry : all) {
            if (!filter.test(entry)) continue;
            if (!query.isEmpty() && !entry.search().contains(query)) continue;
            next.add(entry);
        }
        shown = next;
        scrollTarget = Math.min(scrollTarget, maxScroll());
    }

    private Entry entry(Identifier id) {
        for (Entry entry : all) if (entry.id().equals(id)) return entry;
        return null;
    }

    // ---- drawing helpers ---------------------------------------------------------------------
    private static int alpha(int color, float opacity) {
        return (color & 0xFFFFFF) | Math.round(255 * Math.clamp(opacity, 0, 1)) << 24;
    }
    private static int mix(int a, int b, float t) { return KothPaint.mix(a, b, Math.clamp(t, 0, 1)); }
    private void round(DrawContext g, Box b, int radius, int fill, int border) {
        paint.fadingPanel(g, b.x, b.y, b.w, b.h, radius, fill, border, 255);
    }
    private void text(DrawContext g, String value, int x, int y, int size, int color, boolean bold) {
        type.draw(g, value, x, y, size, color, bold);
    }
    private static float approach(Map<Identifier, Float> map, Identifier id, float target, float step) {
        float now = map.getOrDefault(id, target);
        now += (target - now) * step;
        map.put(id, now);
        return now;
    }

    // ---- drawing -----------------------------------------------------------------------------
    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, alpha(0xFF050608, .72f * opened));
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(.1f, (now - last) / 1.0E9f);
        last = now;
        float step = 1 - (float) Math.exp(-dt * 16);
        opened += (1 - opened) * (1 - (float) Math.exp(-dt * 12));
        scroll += (scrollTarget - scroll) * step;
        paint.beginFrame();
        renderBackground(g, mouseX, mouseY, delta);

        Box p = panel();
        int lift = Math.round((1 - opened) * 14);
        p = new Box(p.x, p.y + lift, p.w, p.h);
        paint.softGlow(g, p.x + p.w / 2, p.y + 40, Math.min(p.w, 520), accent, Math.round(46 * opened));
        paint.dialogShadow(g, p.x, p.y, p.w, p.h);
        paint.panel(g, p.x, p.y, p.w, p.h, 14, 0xF4141720, 0xF40B0D12, 0x26FFFFFF);
        g.fillGradient(p.x + 14, p.y, p.x + p.w / 2, p.y + 1, alpha(accent, 0), accent);
        g.fillGradient(p.x + p.w / 2, p.y, p.right() - 14, p.y + 1, accent, alpha(accent, 0));

        // Header: icon tile, title, subtitle and the selection count.
        Box icon = new Box(p.x + PAD, p.y + 14, 30, 30);
        round(g, icon, 9, alpha(accent, .20f), alpha(accent, .55f));
        g.drawItem(new ItemStack(Items.DIAMOND_ORE), icon.x + 7, icon.y + 7);
        text(g, title, icon.right() + 10, p.y + 15, 15, INK, true);
        text(g, subtitle, icon.right() + 10, p.y + 33, 11, MUTED, false);
        String count = selected.isEmpty() ? "None chosen" : selected.size() == 1 ? "1 block" : selected.size() + " blocks";
        int countW = type.width(count, 11, true) + 20;
        Box pill = new Box(p.right() - PAD - countW, p.y + 18, countW, 22);
        round(g, pill, 11, selected.isEmpty() ? 0x14FFFFFF : alpha(accent, .22f), selected.isEmpty() ? 0x1EFFFFFF : alpha(accent, .6f));
        text(g, count, pill.x + 10, pill.y + 6, 11, selected.isEmpty() ? MUTED : INK, true);

        // Tabs (a search looks through every block, so no tab is lit while searching).
        boolean searching = !search.getText().isBlank();
        List<Box> tabBoxes = tabBoxes();
        for (int i = 0; i < tabs.size(); i++) {
            Box b = tabBoxes.get(i);
            boolean active = i == tab && !searching, over = b.has(mouseX, mouseY - lift);
            b = new Box(b.x, b.y + lift, b.w, b.h);
            if (active) paint.softGlow(g, b.x + b.w / 2, b.y + b.h / 2, b.w + 26, accent, 70);
            round(g, b, 11, active ? accent : over ? 0x22FFFFFF : 0x12FFFFFF, active ? 0 : 0x1AFFFFFF);
            text(g, tabs.get(i).label(), b.x + 11, b.y + 6, 11, active ? 0xFF0B0C10 : over ? INK : MUTED, true);
        }

        // Search field.
        Box s = searchBox();
        s = new Box(s.x, s.y + lift, s.w, s.h);
        round(g, s, 8, 0x16FFFFFF, search.isFocused() ? alpha(accent, .7f) : 0x1EFFFFFF);
        text(g, "⌕", s.x + 9, s.y + 5, 13, search.isFocused() ? accent : MUTED, false);
        search.setY(s.y + 8);

        // Chosen blocks as chips (click one to remove it).
        Box t = tray();
        t = new Box(t.x, t.y + lift, t.w, t.h);
        if (selected.isEmpty()) {
            text(g, "Nothing chosen yet · click blocks below to add them", t.x + 2, t.y + 8, 11, FAINT, false);
        } else {
            int x = t.x;
            int hidden = 0;
            for (Identifier id : selected) {
                Entry e = entry(id);
                if (e == null) continue;
                String label = type.fit(e.name(), 110, 10, false);
                int w = 16 + 18 + type.width(label, 10, false) + 18;
                if (x + w > t.right() - 40) { hidden++; continue; }
                Box chip = new Box(x, t.y + 2, w, 22);
                boolean over = chip.has(mouseX, mouseY);
                round(g, chip, 11, over ? alpha(0xFFFF5A5A, .18f) : 0x18FFFFFF, over ? alpha(0xFFFF5A5A, .6f) : alpha(e.color(), .55f));
                paint.fadingPanel(g, chip.x + 7, chip.y + 8, 6, 6, 3, e.color(), 0, 255);
                g.drawItem(e.stack(), chip.x + 16, chip.y + 3);
                text(g, label, chip.x + 35, chip.y + 7, 10, INK, false);
                text(g, "✕", chip.right() - 13, chip.y + 6, 10, over ? 0xFFFF7A7A : FAINT, false);
                x += w + 5;
            }
            if (hidden > 0) text(g, "+" + hidden, x + 2, t.y + 8, 11, MUTED, true);
        }

        super.render(g, mouseX, mouseY, delta);

        // Grid of block cards.
        Box gr = grid();
        gr = new Box(gr.x, gr.y + lift, gr.w, gr.h);
        g.fill(gr.x, gr.y - 5, gr.right() + 8, gr.y - 4, 0x10FFFFFF);
        int cols = columns();
        int rowH = CELL + GAP;
        g.enableScissor(gr.x - 6, gr.y, gr.right() + 6, gr.bottom());
        Entry hovered = null;
        int first = Math.max(0, (int) (scroll / rowH) * cols);
        for (int index = first; index < shown.size(); index++) {
            int x = gr.x + index % cols * (CELL + GAP), y = gr.y + index / cols * rowH - Math.round(scroll);
            if (y > gr.bottom()) break;
            Entry e = shown.get(index);
            boolean chosen = selected.contains(e.id());
            boolean over = mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL && mouseY >= gr.y && mouseY < gr.bottom();
            float c = approach(pick, e.id(), chosen ? 1 : 0, step);
            float h = approach(hover, e.id(), over ? 1 : 0, step);
            Box cell = new Box(x, y - Math.round(h * 2), CELL, CELL);
            if (c > .02f) paint.softGlow(g, cell.x + CELL / 2, cell.y + CELL / 2, CELL + 22, accent, Math.round(80 * c));
            int fill = mix(mix(0x12FFFFFF, 0x24FFFFFF, h), alpha(accent, .26f), c);
            int border = mix(mix(0x14FFFFFF, 0x30FFFFFF, h), alpha(accent, .9f), c);
            round(g, cell, 8, fill, border);
            g.drawItem(e.stack(), cell.x + (CELL - 16) / 2, cell.y + 8);
            // The colour its box is drawn in.
            paint.fadingPanel(g, cell.x + 9, cell.bottom() - 7, CELL - 18, 3, 1, alpha(e.color(), .55f + .45f * Math.max(c, h)), 0, 255);
            if (c > .05f) {
                Box badge = new Box(cell.right() - 11, cell.y - 3, 14, 14);
                paint.fadingPanel(g, badge.x, badge.y, badge.w, badge.h, 7, accent, 0, Math.round(255 * c));
                text(g, "✓", badge.x + 3, badge.y + 2, 10, alpha(0xFF0B0C10, c), true);
            }
            if (over) hovered = e;
        }
        g.disableScissor();
        // Soft fades at the top and bottom of the grid.
        g.fillGradient(gr.x - 6, gr.y, gr.right() + 6, gr.y + 8, 0x60101318, 0x00101318);
        g.fillGradient(gr.x - 6, gr.bottom() - 10, gr.right() + 6, gr.bottom(), 0x000B0D12, 0x900B0D12);
        if (shown.isEmpty()) {
            String empty = "No blocks match your search";
            text(g, empty, gr.x + gr.w / 2 - type.width(empty, 12, false) / 2, gr.y + 24, 12, MUTED, false);
        }
        int max = maxScroll();
        if (max > 0) {
            int bar = Math.max(24, gr.h * gr.h / Math.max(1, contentHeight()));
            int barY = gr.y + Math.round((gr.h - bar) * (scroll / max));
            paint.fadingPanel(g, gr.right() + 4, gr.y, 3, gr.h, 1, 0x14FFFFFF, 0, 255);
            paint.fadingPanel(g, gr.right() + 4, barY, 3, bar, 1, accent, 0, 255);
        }

        // Footer.
        Box d = doneBox(), cl = clearBox();
        d = new Box(d.x, d.y + lift, d.w, d.h);
        cl = new Box(cl.x, cl.y + lift, cl.w, cl.h);
        String shownText = searching ? shown.size() + " found" : shown.size() + " in " + tabs.get(tab).label();
        text(g, shownText, p.x + PAD, d.y + 6, 11, FAINT, false);
        boolean overClear = cl.has(mouseX, mouseY), overDone = d.has(mouseX, mouseY);
        round(g, cl, 11, overClear ? 0x26FFFFFF : 0x14FFFFFF, 0x22FFFFFF);
        text(g, "Clear all", cl.x + (cl.w - type.width("Clear all", 11, true)) / 2, cl.y + 6, 11, overClear ? INK : MUTED, true);
        if (overDone) paint.softGlow(g, d.x + d.w / 2, d.y + d.h / 2, d.w + 30, accent, 90);
        round(g, d, 11, overDone ? accent : mix(accent, 0xFF000000, .15f), 0);
        text(g, "Done", d.x + (d.w - type.width("Done", 11, true)) / 2, d.y + 6, 11, 0xFF0B0C10, true);

        if (hovered != null) {
            List<Text> lines = new ArrayList<>();
            lines.add(hovered.stack().getName());
            lines.add(Text.literal(hovered.id().toString()).withColor(MUTED));
            lines.add(Text.literal("■ box colour").withColor(hovered.color() & 0xFFFFFF));
            lines.add(Text.literal(selected.contains(hovered.id()) ? "Click to remove" : "Click to add").withColor(FAINT));
            g.drawTooltip(textRenderer, lines, mouseX, mouseY);
        }
    }

    // ---- input -------------------------------------------------------------------------------
    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && opened > .9f) {
            double mx = click.x(), my = click.y();
            if (doneBox().has(mx, my)) { KothUiSounds.click(); close(); return true; }
            if (clearBox().has(mx, my)) { KothUiSounds.click(); selected.clear(); return true; }
            List<Box> tabBoxes = tabBoxes();
            for (int i = 0; i < tabBoxes.size(); i++) {
                if (!tabBoxes.get(i).has(mx, my)) continue;
                KothUiSounds.click();
                tab = i;
                search.setText("");
                scrollTarget = scroll = 0;
                refilter();
                return true;
            }
            // Chips: same layout as drawn.
            Box t = tray();
            if (t.has(mx, my)) {
                int x = t.x;
                for (Identifier id : selected) {
                    Entry e = entry(id);
                    if (e == null) continue;
                    String label = type.fit(e.name(), 110, 10, false);
                    int w = 16 + 18 + type.width(label, 10, false) + 18;
                    if (x + w > t.right() - 40) continue;
                    if (new Box(x, t.y + 2, w, 22).has(mx, my)) { KothUiSounds.click(); selected.remove(id); return true; }
                    x += w + 5;
                }
            }
            Box gr = grid();
            if (gr.has(mx, my)) {
                int column = (int) ((mx - gr.x) / (CELL + GAP)), row = (int) ((my - gr.y + scroll) / (CELL + GAP));
                int index = row * columns() + column;
                if (column < columns() && index >= 0 && index < shown.size()) {
                    Identifier id = shown.get(index).id();
                    if (!selected.remove(id)) selected.add(id);
                    KothUiSounds.click();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scrollTarget = Math.clamp(scrollTarget - (float) vertical * (CELL + GAP) * 2, 0, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(input);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean shouldPause() { return false; }

    /** Saves the selection (in the order it was chosen) and returns to the settings screen. */
    @Override
    public void close() {
        if (!saved) {
            saved = true;
            List<String> ids = new ArrayList<>();
            for (Identifier id : selected) ids.add(id.toString());
            onDone.accept(String.join(",", ids));
        }
        if (client != null) client.setScreen(parent);
    }
}
