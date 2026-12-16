package dev.koth.hud.pill;

import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;

/**
 * The pill hotbar: a dark rounded bar (180×22, radius 6) whose lower edge runs one unit past the bottom of the screen,
 * slot numbers 1-9 in Inter SemiBold, the selected number lifted, brighter and one size larger with a small dot under
 * it. The dot glides to the new slot and the numbers cross-fade when the selection changes. Items are drawn centred
 * in their slot through the caller's {@link ItemPainter} (vanilla renderHotbarItem keeps the pick-up bob, count and
 * durability bar); a slot holding an item shows its number small in the top-left corner instead. The offhand slot is a
 * 22×22 rounded square beside the bar, on the side vanilla uses.
 *
 * Measured on the 1920×1080 reference at GUI scale 2 (1 unit = 2 px): bar top 518 of 539, x centred, 180 wide;
 * slot pitch 20; idle number size 9, cap middle 11 below the bar top, #686868; selected number size 10, cap middle 7,
 * #C4C4C4; dot 2 across centred 17 below the bar top; fill a near-opaque neutral black.
 */
public final class PillHotbar {
    private PillHotbar() {}

    /** Wired to a setting by the HUD owner; when false the vanilla hotbar is drawn. */
    public static boolean enabled = true;

    public static boolean enabled() { return enabled; }

    public static final int BAR_W = 180, BAR_H = 22, RADIUS = 6, PITCH = 20;
    public static final int OFFHAND = 22, GAP = 4;
    /** Neutral near-black: over the reference sky (15,21,26) it gives the measured (10,10,10)-(9,11,12). */
    public static final int FILL = 0xF00A0A0A;
    public static final int NUMBER = 0xFF686868;
    public static final int NUMBER_SELECTED = 0xFFC4C4C4;
    private static final int SIZE = 9, SIZE_SELECTED = 10, SIZE_CORNER = 6;
    private static final float IDLE_MIDDLE = 11, LIFTED_MIDDLE = 7, DOT_Y = 17, DOT_Y_ITEM = 19.5f, DOT = 2;
    private static final String[] DIGITS = {"1", "2", "3", "4", "5", "6", "7", "8", "9"};

    /** Draws one hotbar item with its top-left at (x, y) in the current pose; {@code seed} is vanilla's bob seed. */
    @FunctionalInterface
    public interface ItemPainter {
        void item(DrawContext g, int x, int y, ItemStack stack, int seed);
    }

    /** One frame of hotbar state. Reused; never keep a reference across frames. */
    public static final class Data {
        public int selected;
        public final ItemStack[] slots = new ItemStack[9];
        public ItemStack offhand = ItemStack.EMPTY;
        /** True when the offhand pill sits left of the bar (main arm right, like vanilla). */
        public boolean offhandLeft = true;

        Data() {
            java.util.Arrays.fill(slots, ItemStack.EMPTY);
        }

        public boolean hasOffhand() { return !offhand.isEmpty(); }
    }

    private static final Data LIVE = new Data();
    private static final Data PREVIEW = new Data();

    public static Data sample(PlayerEntity player) {
        Data d = LIVE;
        var inventory = player.getInventory();
        d.selected = Math.clamp(dev.koth.module.combat.HitCrystalBind.shownSlot(inventory.getSelectedSlot()), 0, 8);
        for (int i = 0; i < 9; i++) d.slots[i] = inventory.getStack(i);
        d.offhand = player.getOffHandStack();
        d.offhandLeft = player.getMainArm().getOpposite() == Arm.LEFT;
        return d;
    }

    /** Empty slots with slot 1 selected, as in the reference. */
    public static Data preview() {
        return PREVIEW;
    }

    public static int width(KothTypography type, Data d) {
        return BAR_W + (d.hasOffhand() ? OFFHAND + GAP : 0);
    }

    public static int height(Data d) {
        return BAR_H;
    }

    /** Left edge of the bar inside the local box of {@link #draw}. */
    public static int barX(Data d) {
        return d.hasOffhand() && d.offhandLeft ? OFFHAND + GAP : 0;
    }

    // ---- animation ------------------------------------------------------------------------------------------------
    private static final float[] lift = new float[9];
    private static float dotSlot = -1, dotY = DOT_Y;
    private static long lastFrame;

    private static void animate(Data d) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1 : Math.clamp((now - lastFrame) / 1e9f, 0, .25f);
        lastFrame = now;
        // Critically damped-looking glide: ~90% of the way in 130 ms, independent of frame rate.
        float k = 1 - (float)Math.exp(-dt * 18);
        if (dotSlot < 0) dotSlot = d.selected;
        dotSlot += (d.selected - dotSlot) * k;
        if (Math.abs(d.selected - dotSlot) < .002f) dotSlot = d.selected;
        float targetY = d.slots[d.selected].isEmpty() ? DOT_Y : DOT_Y_ITEM;
        dotY += (targetY - dotY) * k;
        for (int i = 0; i < 9; i++) {
            float target = i == d.selected ? 1 : 0;
            lift[i] += (target - lift[i]) * k;
            if (Math.abs(target - lift[i]) < .002f) lift[i] = target;
        }
    }

    // ---- drawing --------------------------------------------------------------------------------------------------
    /**
     * Draws the hotbar with its top-left at (0, 0): offhand pill (if any) and bar. {@code items} may be null (numbers
     * only). {@code accent} is unused: the reference hotbar has no accent colour.
     */
    public static void draw(DrawContext g, KothPaint paint, KothTypography type, int accent, Data d, ItemPainter items) {
        animate(d);
        int bx = barX(d);

        if (d.hasOffhand()) {
            int ox = d.offhandLeft ? 0 : BAR_W + GAP;
            PillKit.card(g, paint, ox, 0, OFFHAND, OFFHAND, RADIUS, FILL);
            if (items != null) items.item(g, ox + 3, 2, d.offhand, 10);
        }

        PillKit.card(g, paint, bx, 0, BAR_W, BAR_H, RADIUS, FILL);

        for (int i = 0; i < 9; i++) {
            int cx = bx + 10 + i * PITCH;
            float t = ease(lift[i]);
            ItemStack stack = d.slots[i];
            if (stack.isEmpty() || items == null) {
                float middle = lerp(IDLE_MIDDLE, LIFTED_MIDDLE, t);
                if (t < 1) number(g, type, DIGITS[i], cx, middle, SIZE, fade(NUMBER, 1 - t));
                if (t > 0) number(g, type, DIGITS[i], cx, middle, SIZE_SELECTED, fade(NUMBER_SELECTED, t));
            } else {
                items.item(g, cx - 8, 2, stack, i + 1);
                // Small corner number: vanilla puts the count bottom-right and durability at the bottom.
                int color = KothPaint.mix(NUMBER, NUMBER_SELECTED, t);
                type.draw(g, DIGITS[i], cx - 8, 1, SIZE_CORNER, color, true);
            }
        }

        float dx = bx + 10 + dotSlot * PITCH;
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(dx - (float)Math.floor(dx), dotY - (float)Math.floor(dotY));
        PillKit.dot(g, paint, (float)Math.floor(dx), (float)Math.floor(dotY), DOT, NUMBER_SELECTED);
        pose.popMatrix();
    }

    private static KothPaint ownPaint;
    private static KothTypography ownType;

    /**
     * Mixin entry: draws the live hotbar at its screen position (bar centred, top 21 units above the bottom edge)
     * with its own paint and typography.
     */
    public static void render(DrawContext g, PlayerEntity player, ItemPainter items) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (ownPaint == null) {
            ownPaint = new KothPaint(client.getTextureManager(), 3).atlased();
            ownType = new KothTypography(client.getTextureManager(), 3).atlased();
        }
        ownPaint.beginFrame();
        ownType.beginFrame();
        Data d = sample(player);
        int x = g.getScaledWindowWidth() / 2 - BAR_W / 2 - barX(d);
        int y = g.getScaledWindowHeight() - (BAR_H - 1);
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(x, y);
        draw(g, ownPaint, ownType, 0xFFA855F7, d, items);
        pose.popMatrix();
    }

    /** A number centred on cx with its capital letters centred on {@code middle} (fractional, via the pose). */
    private static void number(DrawContext g, KothTypography type, String digit, int cx, float middle, int size, int color) {
        if ((color >>> 24) == 0) return;
        float top = middle - type.capMiddle(size, true);
        int x = Math.round(cx - type.width(digit, size, true) / 2f);
        int y = (int)Math.floor(top);
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(0, top - y);
        type.draw(g, digit, x, y, size, color, true);
        pose.popMatrix();
    }

    private static int fade(int color, float amount) {
        int alpha = Math.round((color >>> 24) * Math.clamp(amount, 0, 1));
        return alpha << 24 | color & 0xFFFFFF;
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float ease(float t) { return t * t * (3 - 2 * t); }
}
