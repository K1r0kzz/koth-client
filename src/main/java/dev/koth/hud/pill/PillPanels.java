package dev.koth.hud.pill;

import dev.koth.config.KothCatalog;
import dev.koth.hud.KothHudCards;
import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.BasicStroke;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

/**
 * The inventory panel (header pill plus one pill per main-inventory row) and the keybinds panel (header pill plus
 * one [toggle + key] / [module name] pill pair per bound module). Measurements are in GUI units, taken from the
 * reference screenshot at GUI scale 2.
 */
public final class PillPanels {
    private PillPanels() {}

    /** Panel fill measured over the sky and over the water: ~82% opaque, near-black with a faint violet tint. */
    private static final int FILL = 0xD10F0E13;
    /** Toggle colour of an enabled bind (screenshot), and a dimmer one for a disabled bind. */
    private static final int TOGGLE_ON = 0xFF97999B;
    private static final int TOGGLE_OFF = 0xFF4E5055;
    private static final int TEXT_SIZE = 7;

    private static final int HEADER_HEIGHT = 20;
    private static final int HEADER_RADIUS = 8;
    private static final int GAP = 2;
    private static final int TEXT_X = 7;

    // ---- inventory ------------------------------------------------------------------------------------------------
    private static final int INVENTORY_WIDTH = 142;
    private static final int INVENTORY_ROW_HEIGHT = 16;
    private static final int INVENTORY_ICON = 9;
    private static final int SLOT_PITCH = 14;
    private static final float ITEM_SCALE = .75f;
    private static final ItemStack[] PREVIEW_SLOTS = new ItemStack[27];

    public static int inventoryWidth(KothTypography type) {
        return INVENTORY_WIDTH;
    }

    public static int inventoryHeight() {
        return HEADER_HEIGHT + 3 * (GAP + INVENTORY_ROW_HEIGHT);
    }

    /** Main inventory slots 9..35 (three rows of nine), or empty slots when there is no player (HUD editor). */
    public static ItemStack[] inventory(MinecraftClient mc, ItemStack[] into) {
        ItemStack[] slots = into != null && into.length == 27 ? into : new ItemStack[27];
        var player = mc == null ? null : mc.player;
        for (int i = 0; i < 27; i++) slots[i] = player == null ? ItemStack.EMPTY : player.getInventory().getStack(9 + i);
        return slots;
    }

    public static ItemStack[] inventoryPreview() {
        if (PREVIEW_SLOTS[0] == null) java.util.Arrays.fill(PREVIEW_SLOTS, ItemStack.EMPTY);
        return PREVIEW_SLOTS;
    }

    /** {@code slots}: 27 stacks, row-major (see {@link #inventory}). */
    public static void drawInventory(DrawContext g, KothPaint paint, KothTypography type, int accent, MinecraftClient mc, ItemStack[] slots) {
        int w = INVENTORY_WIDTH;
        PillKit.card(g, paint, 0, 0, w, HEADER_HEIGHT, HEADER_RADIUS, FILL);
        type.draw(g, "Inventory", TEXT_X, textY(type, HEADER_HEIGHT), TEXT_SIZE, PillKit.INK, true);
        PillKit.icon(g, paint, PillKit.Icons.LAYERS, w - 15, 6, INVENTORY_ICON, PillKit.INK);

        int left = (w - 9 * SLOT_PITCH) / 2;
        int itemSize = Math.round(16 * ITEM_SCALE);
        for (int row = 0; row < 3; row++) {
            int y = HEADER_HEIGHT + GAP + row * (INVENTORY_ROW_HEIGHT + GAP);
            PillKit.pill(g, paint, 0, y, w, INVENTORY_ROW_HEIGHT, FILL);
            if (slots == null) continue;
            for (int column = 0; column < 9; column++) {
                ItemStack stack = slots[row * 9 + column];
                if (stack == null || stack.isEmpty()) continue;
                float x = left + column * SLOT_PITCH + (SLOT_PITCH - itemSize) / 2f;
                float itemY = y + (INVENTORY_ROW_HEIGHT - itemSize) / 2f;
                var pose = g.getMatrices();
                pose.pushMatrix();
                pose.translate(x, itemY);
                pose.scale(ITEM_SCALE, ITEM_SCALE);
                g.drawItem(stack, 0, 0);
                if (mc != null) g.drawStackOverlay(mc.textRenderer, stack, 0, 0);
                pose.popMatrix();
            }
        }
    }

    // ---- keybinds -------------------------------------------------------------------------------------------------
    public record Bind(String name, String key, boolean enabled) {}

    private static final int KEYBINDS_MIN_WIDTH = 71;
    private static final int BIND_HEIGHT = 13;
    private static final int BIND_GAP = 3;
    private static final int TOGGLE_X = 5;
    private static final int KEY_X = 16;
    private static final int KEY_RIGHT = 6;
    private static final List<Bind> PREVIEW_BINDS = List.of(new Bind("Kill Aura", "R", true));
    private static List<Map.Entry<String, String>> sampledFrom;
    private static List<Bind> sampled = List.of();

    /**
     * The same list the card HUD shows (KothHud.updateCards): KothRuntimeModules only lists enabled, bound modules,
     * so every entry is enabled. Rebuilt only when that list changes.
     */
    public static List<Bind> keybinds() {
        var bindings = KothRuntimeModules.hudBindings();
        if (bindings != sampledFrom) {
            var list = new ArrayList<Bind>();
            for (var binding : bindings) {
                if (list.size() == 3) break;
                list.add(new Bind(KothCatalog.displayName(binding.getKey()), KothHudCards.shortKey(binding.getValue()), true));
            }
            sampled = List.copyOf(list);
            sampledFrom = bindings;
        }
        return sampled;
    }

    public static List<Bind> keybindsPreview() {
        return PREVIEW_BINDS;
    }

    private static int keyWidth(KothTypography type, List<Bind> binds) {
        int width = 0;
        for (Bind bind : binds) width = Math.max(width, KEY_X + type.width(bind.key(), TEXT_SIZE, true) + KEY_RIGHT);
        return width;
    }

    public static int keybindsWidth(KothTypography type, List<Bind> binds) {
        int width = Math.max(KEYBINDS_MIN_WIDTH, TEXT_X + type.width("Keybinds", TEXT_SIZE, true) + 12 + 16);
        int key = keyWidth(type, binds);
        for (Bind bind : binds) width = Math.max(width, key + BIND_GAP + TEXT_X + type.width(bind.name(), TEXT_SIZE, true) + TEXT_X - 2);
        return width;
    }

    public static int keybindsHeight(List<Bind> binds) {
        return HEADER_HEIGHT + binds.size() * (GAP + BIND_HEIGHT);
    }

    public static void drawKeybinds(DrawContext g, KothPaint paint, KothTypography type, int accent, List<Bind> binds) {
        int w = keybindsWidth(type, binds);
        PillKit.card(g, paint, 0, 0, w, HEADER_HEIGHT, HEADER_RADIUS, FILL);
        type.draw(g, "Keybinds", TEXT_X, textY(type, HEADER_HEIGHT), TEXT_SIZE, PillKit.INK, true);
        hazeIcon(g, paint, w - 16, 7, PillKit.INK);

        int key = keyWidth(type, binds);
        int textOffset = textY(type, BIND_HEIGHT);
        for (int i = 0; i < binds.size(); i++) {
            Bind bind = binds.get(i);
            int y = HEADER_HEIGHT + GAP + i * (BIND_HEIGHT + GAP);
            PillKit.pill(g, paint, 0, y, key, BIND_HEIGHT, FILL);
            toggle(g, paint, TOGGLE_X, y + 4, bind.enabled());
            type.draw(g, bind.key(), KEY_X, y + textOffset, TEXT_SIZE, PillKit.INK, true);

            int nameX = key + BIND_GAP;
            PillKit.pill(g, paint, nameX, y, w - nameX, BIND_HEIGHT, FILL);
            type.draw(g, bind.name(), nameX + TEXT_X, y + textOffset, TEXT_SIZE, PillKit.INK, true);
        }
    }

    private static int textY(KothTypography type, int height) {
        return Math.round(height / 2f - type.capMiddle(TEXT_SIZE, true));
    }

    /** Filled switch with the knob cut out: 7.2 x 4 units, knob right when enabled. Box 8 x 5. */
    private static void toggle(DrawContext g, KothPaint paint, int x, int y, boolean enabled) {
        PillKit.shape(g, paint, "pill/panels/toggle/" + enabled, x, y, 8, 5, enabled ? TOGGLE_ON : TOGGLE_OFF, (g2, s) -> {
            var body = new Area(new RoundRectangle2D.Double(0, .6 * s, 7.2 * s, 4 * s, 4 * s, 4 * s));
            double cx = enabled ? 5.2 : 2.0, r = .95;
            body.subtract(new Area(new Ellipse2D.Double((cx - r) * s, (2.6 - r) * s, 2 * r * s, 2 * r * s)));
            g2.fill(body);
        });
    }

    /**
     * The keybinds header icon: three rays over a dashed horizon (short, long, short). Not a Lucide glyph (sunrise,
     * sunset and haze all add a sun arc), so it is traced from the screenshot. Box 11 x 7.
     */
    private static void hazeIcon(DrawContext g, KothPaint paint, int x, int y, int color) {
        PillKit.shape(g, paint, "pill/panels/haze", x, y, 11, 7, color, (g2, s) -> {
            g2.setStroke(new BasicStroke((float)s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            double base = 5.75;
            g2.draw(new Line2D.Double(.4 * s, base * s, 1.9 * s, base * s));
            g2.draw(new Line2D.Double(3.4 * s, base * s, 6.9 * s, base * s));
            g2.draw(new Line2D.Double(8.4 * s, base * s, 9.9 * s, base * s));
            g2.draw(new Line2D.Double(5.15 * s, .8 * s, 5.15 * s, 2.3 * s));
            g2.draw(new Line2D.Double(1.7 * s, 2.0 * s, 3.0 * s, 3.3 * s));
            g2.draw(new Line2D.Double(8.6 * s, 2.0 * s, 7.3 * s, 3.3 * s));
        });
    }
}
