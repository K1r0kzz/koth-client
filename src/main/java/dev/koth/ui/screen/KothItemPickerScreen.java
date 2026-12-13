package dev.koth.ui.screen;

import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Item picker for "items" settings: every item and block in the game as an icon grid with a name/ID search.
 * Click toggles an item; "Selected" shows only the chosen ones. Done or Esc saves the selection as comma-separated
 * item IDs (the format "items" settings already store) and returns to the settings screen.
 */
public final class KothItemPickerScreen extends Screen {
    private static final int CELL = 22, PAD = 12, HEADER = 58, FOOTER = 38;
    private static final int PANEL = 0xF0101216, CARD = 0xFF181B21, LINE = 0x22FFFFFF, INK = 0xFFEDEFF3, MUTED = 0xFF8A909C;

    private record Entry(Item item, ItemStack stack, Identifier id, String search) {}

    private final Screen parent;
    private final String setting;
    private final int accent;
    private final Consumer<String> onDone;
    private final Set<Identifier> selected = new LinkedHashSet<>();
    private final List<Entry> all = new ArrayList<>();
    private List<Entry> shown = List.of();
    private TextFieldWidget search;
    private boolean onlySelected;
    private float scroll, scrollTarget;
    private boolean saved;

    public KothItemPickerScreen(Screen parent, String setting, String value, int accent, Consumer<String> onDone) {
        super(Text.literal(setting));
        this.parent = parent;
        this.setting = setting;
        this.accent = accent | 0xFF000000;
        this.onDone = onDone;
        for (String token : value == null ? new String[0] : value.split(",")) {
            Identifier id = Identifier.tryParse(token.trim());
            if (id != null && !token.isBlank() && Registries.ITEM.containsId(id)) selected.add(id);
        }
    }

    // ---- layout ------------------------------------------------------------------------------
    private int panelX() { return Math.max(10, width / 2 - panelW() / 2); }
    private int panelW() { return Math.min(width - 20, 560); }
    private int panelY() { return 14; }
    private int panelH() { return height - 28; }
    private int gridX() { return panelX() + PAD; }
    private int gridY() { return panelY() + HEADER + 26; }
    private int gridW() { return panelW() - PAD * 2 - 6; }
    private int gridH() { return panelY() + panelH() - FOOTER - gridY() - 4; }
    private int columns() { return Math.max(1, gridW() / CELL); }
    private int contentHeight() { return (shown.size() + columns() - 1) / columns() * CELL; }
    private int maxScroll() { return Math.max(0, contentHeight() - gridH()); }

    @Override
    protected void init() {
        if (all.isEmpty()) {
            for (Item item : Registries.ITEM) {
                if (item == Items.AIR) continue;
                ItemStack stack = item.getDefaultStack();
                Identifier id = Registries.ITEM.getId(item);
                all.add(new Entry(item, stack, id, (stack.getName().getString() + " " + id).toLowerCase(Locale.ROOT)));
            }
        }
        String query = search == null ? "" : search.getText();
        search = new TextFieldWidget(textRenderer, gridX() + 8, panelY() + HEADER + 2, gridW() - 140, 16, Text.literal("Search"));
        search.setDrawsBackground(false);
        search.setMaxLength(64);
        search.setPlaceholder(Text.literal("Search items and blocks by name or ID…"));
        search.setText(query);
        search.setChangedListener(text -> { refilter(); scrollTarget = scroll = 0; });
        addDrawableChild(search);
        setInitialFocus(search);
        refilter();
    }

    private void refilter() {
        String query = search == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
        List<Entry> next = new ArrayList<>();
        for (Entry entry : all) {
            if (onlySelected && !selected.contains(entry.id())) continue;
            if (!query.isEmpty() && !entry.search().contains(query)) continue;
            next.add(entry);
        }
        shown = next;
        scrollTarget = Math.min(scrollTarget, maxScroll());
    }

    // ---- drawing -----------------------------------------------------------------------------
    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0xA0000000);
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        scroll += (scrollTarget - scroll) * Math.min(1, delta * .5f + .25f);
        int px = panelX(), py = panelY(), pw = panelW(), ph = panelH();
        renderBackground(g, mouseX, mouseY, delta);
        g.fill(px, py, px + pw, py + ph, PANEL);
        outline(g, px, py, pw, ph, LINE);
        g.fill(px, py, px + pw, py + 2, accent);

        g.drawText(textRenderer, Text.literal(setting), px + PAD, py + 12, INK, true);
        g.drawText(textRenderer, Text.literal("Choose items · click to add or remove"), px + PAD, py + 26, MUTED, false);
        String count = selected.isEmpty() ? "None selected (any item)" : selected.size() + " selected";
        g.drawText(textRenderer, Text.literal(count), px + pw - PAD - textRenderer.getWidth(count), py + 12, selected.isEmpty() ? MUTED : accent, false);

        // Search box and the "Selected" filter.
        int sx = gridX(), sy = py + HEADER - 3, sw = gridW() - 128;
        g.fill(sx, sy, sx + sw, sy + 20, CARD);
        outline(g, sx, sy, sw, 20, search.isFocused() ? accent : LINE);
        Box filter = new Box(sx + sw + 8, sy, 120, 20);
        g.fill(filter.x, filter.y, filter.x + filter.w, filter.y + 20, onlySelected ? (accent & 0x40FFFFFF) : CARD);
        outline(g, filter.x, filter.y, filter.w, 20, onlySelected ? accent : LINE);
        String filterText = onlySelected ? "✔ Selected only" : "Selected only";
        g.drawText(textRenderer, Text.literal(filterText), filter.x + (filter.w - textRenderer.getWidth(filterText)) / 2, filter.y + 6, onlySelected ? INK : MUTED, false);

        super.render(g, mouseX, mouseY, delta);

        // Grid.
        int gx = gridX(), gy = gridY(), gw = gridW(), gh = gridH(), cols = columns();
        g.enableScissor(gx, gy, gx + gw + 6, gy + gh);
        Entry hovered = null;
        int first = Math.max(0, (int) (scroll / CELL) * cols);
        for (int index = first; index < shown.size(); index++) {
            int x = gx + index % cols * CELL, y = gy + index / cols * CELL - Math.round(scroll);
            if (y > gy + gh) break;
            Entry entry = shown.get(index);
            boolean chosen = selected.contains(entry.id());
            boolean over = mouseX >= x && mouseX < x + CELL - 2 && mouseY >= y && mouseY < y + CELL - 2
                && mouseY >= gy && mouseY < gy + gh;
            if (chosen) g.fill(x, y, x + CELL - 2, y + CELL - 2, (accent & 0x00FFFFFF) | 0x55000000);
            else if (over) g.fill(x, y, x + CELL - 2, y + CELL - 2, 0x22FFFFFF);
            if (chosen) outline(g, x, y, CELL - 2, CELL - 2, accent);
            g.drawItem(entry.stack(), x + 2, y + 2);
            if (over) hovered = entry;
        }
        g.disableScissor();
        if (shown.isEmpty()) {
            String empty = onlySelected ? "Nothing selected yet" : "No items match your search";
            g.drawText(textRenderer, Text.literal(empty), gx + gw / 2 - textRenderer.getWidth(empty) / 2, gy + 20, MUTED, false);
        }
        // Scroll bar.
        int max = maxScroll();
        if (max > 0) {
            int bar = Math.max(20, gh * gh / Math.max(1, contentHeight()));
            int barY = gy + Math.round((gh - bar) * (scroll / max));
            g.fill(gx + gw + 2, gy, gx + gw + 4, gy + gh, 0x18FFFFFF);
            g.fill(gx + gw + 2, barY, gx + gw + 4, barY + bar, accent);
        }

        // Footer.
        int fy = py + ph - FOOTER + 8;
        String shownText = shown.size() + " shown";
        g.drawText(textRenderer, Text.literal(shownText), px + PAD, fy + 6, MUTED, false);
        button(g, clearBox(), "Clear all", false, mouseX, mouseY);
        button(g, doneBox(), "Done", true, mouseX, mouseY);

        if (hovered != null) {
            g.drawTooltip(textRenderer, List.of(hovered.stack().getName(), Text.literal(hovered.id().toString()).withColor(MUTED)), mouseX, mouseY);
        }
    }

    private Box doneBox() { return new Box(panelX() + panelW() - PAD - 90, panelY() + panelH() - FOOTER + 8, 90, 20); }
    private Box clearBox() { return new Box(doneBox().x - 98, doneBox().y, 90, 20); }
    private Box filterBox() { int sw = gridW() - 128; return new Box(gridX() + sw + 8, panelY() + HEADER - 3, 120, 20); }

    private void button(DrawContext g, Box box, String label, boolean primary, int mouseX, int mouseY) {
        boolean over = box.has(mouseX, mouseY);
        int fill = primary ? (over ? accent : (accent & 0x00FFFFFF) | 0xCC000000) : (over ? 0xFF262A33 : CARD);
        g.fill(box.x, box.y, box.x + box.w, box.y + box.h, fill);
        if (!primary) outline(g, box.x, box.y, box.w, box.h, LINE);
        g.drawText(textRenderer, Text.literal(label), box.x + (box.w - textRenderer.getWidth(label)) / 2, box.y + 6, primary ? 0xFF0B0C0F : INK, false);
    }

    private static void outline(DrawContext g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private record Box(int x, int y, int w, int h) {
        boolean has(double px, double py) { return px >= x && px < x + w && py >= y && py < y + h; }
    }

    // ---- input -------------------------------------------------------------------------------
    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            double mx = click.x(), my = click.y();
            if (doneBox().has(mx, my)) { KothUiSounds.click(); close(); return true; }
            if (clearBox().has(mx, my)) { KothUiSounds.click(); selected.clear(); refilter(); return true; }
            if (filterBox().has(mx, my)) { KothUiSounds.click(); onlySelected = !onlySelected; scrollTarget = scroll = 0; refilter(); return true; }
            int gx = gridX(), gy = gridY();
            if (mx >= gx && mx < gx + columns() * CELL && my >= gy && my < gy + gridH()) {
                int column = (int) ((mx - gx) / CELL), row = (int) ((my - gy + scroll) / CELL);
                int index = row * columns() + column;
                if (index >= 0 && index < shown.size()) {
                    Identifier id = shown.get(index).id();
                    if (!selected.remove(id)) selected.add(id);
                    KothUiSounds.click();
                    if (onlySelected) refilter();
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scrollTarget = Math.clamp(scrollTarget - (float) vertical * CELL * 2, 0, maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(input);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean shouldPause() { return false; }

    /** Saves the selection (registry order) and returns to the settings screen. */
    @Override
    public void close() {
        if (!saved) {
            saved = true;
            List<String> ids = new ArrayList<>();
            for (Entry entry : all) if (selected.contains(entry.id())) ids.add(entry.id().toString());
            onDone.accept(String.join(",", ids));
        }
        if (client != null) client.setScreen(parent);
    }
}
