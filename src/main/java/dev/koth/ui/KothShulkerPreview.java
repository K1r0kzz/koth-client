package dev.koth.ui;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.screen.*;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.collection.DefaultedList;
import dev.koth.client.KothClient;
import org.lwjgl.glfw.GLFW;

/** Read-only tooltip preview of the container component already present on a stack. */
public final class KothShulkerPreview {
    private static final String MODULE = KothRuntimeModules.SHULKER;
    private static final int WIDTH = 174;
    private static final int SLOT = 18;
    private static final long GRACE_PERIOD = 400_000_000L;
    private final DefaultedList<ItemStack> contents = DefaultedList.ofSize(27, ItemStack.EMPTY);
    private Slot source;
    private Panel panel;
    private int anchorX, anchorY;
    private long lastHover;

    private record Panel(float x, float y, float scale, int height) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + WIDTH * scale && my >= y && my < y + height * scale;
        }

        public int slotAt(int mx, int my, int top) {
            float column = (mx - x) / scale - 6;
            float row = (my - y) / scale - top;
            if (column < 0 || column >= 9 * SLOT || row < 0 || row >= 3 * SLOT) return -1;
            return (int)(row / SLOT) * 9 + (int)(column / SLOT);
        }
    }

    public boolean render(DrawContext g, Slot focused, int mx, int my, boolean cursorEmpty) {
        if (!cursorEmpty || !allowed()) {
            clear();
            return false;
        }
        if (source != null && box(source.getStack()) == null) clear();
        long now = System.nanoTime();
        boolean overPanel = panel != null && panel.contains(mx, my);
        if (!overPanel && focused != null && focused != source && box(focused.getStack()) != null) {
            source = focused;
            anchorX = mx;
            anchorY = my;
            lastHover = now;
        }
        if (source == null) return false;
        if (overPanel || focused == source) lastHover = now;
        if (now - lastHover > GRACE_PERIOD) {
            clear();
            return false;
        }

        ItemStack stack = source.getStack();
        var data = stack.get(DataComponentTypes.CONTAINER);
        if (data == null) contents.clear();
        else data.copyTo(contents);
        boolean showName = flag("Show Shulker Name");
        int top = showName ? 30 : 8;
        int panelHeight = top + 62 + (data == null ? 12 : 0);
        panel = place(g.getScaledWindowWidth(), g.getScaledWindowHeight(), panelHeight);
        int hovered = panel.slotAt(mx, my, top);
        draw(g, stack, top, hovered, showName, data != null);
        return true;
    }

    private void draw(DrawContext g, ItemStack stack, int top, int hovered, boolean showName, boolean hasData) {
        var font = MinecraftClient.getInstance().textRenderer;
        int tint = 0xA78BC0;
        var color = box(stack).getColor();
        if (flag("Match Shulker Color") && color != null) tint = color.getEntityColor() & 0xFFFFFF;
        int opacity = (int)Math.round(255 * KothRuntimeModules.number(MODULE, "Background Opacity", .94, .20, 1));
        boolean showEmpty = flag("Show Empty Slots");
        boolean showCounts = flag("Show Item Counts");
        var pose = g.getMatrices();
        g.createNewRootLayer();
        pose.pushMatrix();
        try {
            pose.translate(panel.x, panel.y);
            pose.scale(panel.scale, panel.scale);
            g.fill(0, 0, WIDTH, panel.height, opacity << 24 | 0x191620);
            g.fill(0, 0, WIDTH, 1, opacity << 24 | tint);
            if (showName) {
                g.drawItem(stack, 7, 6);
                String title = font.trimToWidth(stack.getName().getString(), 137);
                g.drawText(font, title, 28, 6, 0xFFF5F2F8, false);
                long occupied = contents.stream().filter(item -> !item.isEmpty()).count();
                g.drawText(font, occupied + " / 27 slots", 28, 18, 0xFFBBB0C6, false);
            }
            for (int i = 0; i < contents.size(); i++) {
                ItemStack item = contents.get(i);
                int x = 6 + (i % 9) * SLOT;
                int y = top + (i / 9) * SLOT;
                if (showEmpty || !item.isEmpty()) g.fill(x, y, x + 17, y + 17, 0x20FFFFFF);
                if (i == hovered) g.fill(x, y, x + 17, y + 17, 0x55000000 | tint);
                if (!item.isEmpty()) {
                    g.drawItem(item, x + 1, y + 1);
                    g.drawStackOverlay(font, item, x + 1, y + 1, showCounts ? null : "");
                }
            }
            if (!hasData) g.drawText(font, "No contents supplied by server", 7, top + 58, 0xFFBBB0C6, false);
        } finally {
            pose.popMatrix();
        }
    }

    public void drawItemTooltip(DrawContext g, int mx, int my) {
        if (panel == null || !flag("Show Item Tooltips")) return;
        int slot = panel.slotAt(mx, my, flag("Show Shulker Name") ? 30 : 8);
        if (slot >= 0 && !contents.get(slot).isEmpty()) {
            g.drawItemTooltip(MinecraftClient.getInstance().textRenderer, contents.get(slot), mx, my);
        }
    }

    public boolean capturesClick(double x, double y) {
        return panel != null && panel.contains(x, y) && allowed();
    }

    private Panel place(int width, int height, int panelHeight) {
        double desired = KothRuntimeModules.number(MODULE, "Preview Scale", 1, .50, 2);
        float scale = (float)Math.min(desired, Math.min(Math.max(1, width - 8) / (double)WIDTH,
            Math.max(1, height - 8) / (double)panelHeight));
        float w = WIDTH * scale;
        float h = panelHeight * scale;
        float x = anchorX + 12;
        if (x + w > width - 4) x = anchorX - w - 12;
        return new Panel(Math.clamp(x, 0, Math.max(0, width - w)),
            Math.clamp(anchorY - 12, 0, Math.max(0, height - h)), scale, panelHeight);
    }

    private static ShulkerBoxBlock box(ItemStack stack) {
        if (!stack.isEmpty() && stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock box) {
            return box;
        }
        return null;
    }

    private static boolean allowed() {
        if (!KothRuntimeModules.nativeEnabled(MODULE)) return false;
        if (KothRuntimeModules.choice(MODULE, "Preview Mode", "Shift + Hover").equals("Hover")) return true;
        long window = MinecraftClient.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS
            || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
    }

    private static boolean flag(String key) { return KothRuntimeModules.flag(MODULE, key, true); }

    private void clear() {
        source = null;
        panel = null;
    }
}
