package dev.koth.hud.pill;

import dev.koth.engine.categories.donutsmp.StaffList;
import dev.koth.engine.utils.StaffRoster;
import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothPaint;
import dev.koth.render.KothTypography;
import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

/**
 * The Armor, Effects, Staff List and Cooldowns cards: a 20-unit header (title left, line icon right) and, when there
 * is data, separate pills under it. With no data only the header is drawn, as in the reference.
 */
public final class PillCards {
    static final int FILL = 0xD10F0E13;
    private static final int TRACK = 0x24FFFFFF;
    static final int WARNING = 0xFFFF6B7A;
    private static final float LOW = .2f;

    private static final int TEXT = 7;
    static final int HEADER = 20, GAP = 2;
    private static final int RADIUS = 8, TITLE_X = 7;
    private static final int GLYPH = 8, GLYPH_Y = 6;
    static final int ROW = 16;
    private static final int ARMOR_ROW = 20;
    private static final int ARMOR_WIDTH = 57, LIST_WIDTH = 93, LIST_MAX = 132;
    private static final int ITEM = 12, ITEM_PITCH = 13;
    static final int LABEL_X = 20, RIGHT = 7;
    private static final int VALUE_GAP = 5;
    private static final int MAX_ROWS = 8;
    private static final long EFFECT_NANOS = 100_000_000L, STAFF_NANOS = 250_000_000L;

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] ROMAN = {"", "", " II", " III", " IV", " V", " VI", " VII", " VIII", " IX", " X"};

    /** Four stacks, helmet to boots; {@link ItemStack#EMPTY} for a free slot. */
    public record Armor(List<ItemStack> stacks) {
        public boolean empty() { return stacks.stream().allMatch(ItemStack::isEmpty); }
    }

    public record Effect(Identifier sprite, String name, String time) {}

    public record Staff(String name, SkinTextures skin) {}

    /** {@code progress} is the part of the cooldown still left, 1 to 0. */
    public record Cooldown(ItemStack stack, String name, String time, float progress) {}

    private static List<Effect> effects = List.of();
    private static List<Staff> staff = List.of();
    private static long effectsAt = System.nanoTime() - EFFECT_NANOS, staffAt = System.nanoTime() - STAFF_NANOS;
    private static final Map<Identifier, ItemStack> cooldownStacks = new HashMap<>();
    private static Field cooldownEntries, cooldownTick;
    private static Field[] entryTicks;

    private PillCards() {}

    // ---- armor ----------------------------------------------------------------------------------------------------
    public static Armor armor(MinecraftClient mc) {
        if (mc.player == null) return new Armor(List.of());
        List<ItemStack> stacks = new ArrayList<>(SLOTS.length);
        for (EquipmentSlot slot : SLOTS) stacks.add(mc.player.getEquippedStack(slot));
        return new Armor(stacks);
    }

    public static Armor armorPreview() {
        return new Armor(List.of(worn(Items.NETHERITE_HELMET, .92f), worn(Items.NETHERITE_CHESTPLATE, .64f),
            worn(Items.NETHERITE_LEGGINGS, .81f), worn(Items.NETHERITE_BOOTS, .15f)));
    }

    private static ItemStack worn(Item item, float left) {
        ItemStack stack = new ItemStack(item);
        stack.setDamage(Math.round(stack.getMaxDamage() * (1 - left)));
        return stack;
    }

    public static int armorWidth(KothTypography type, Armor data) { return ARMOR_WIDTH; }

    public static int armorHeight(Armor data) { return data.empty() ? HEADER : HEADER + GAP + ARMOR_ROW; }

    public static void drawArmor(DrawContext g, KothPaint paint, KothTypography type, int accent, Armor data) {
        header(g, paint, type, "Armor", Glyph.SHIELD, ARMOR_WIDTH);
        if (data.empty()) return;
        int y = HEADER + GAP;
        PillKit.card(g, paint, 0, y, ARMOR_WIDTH, ARMOR_ROW, RADIUS, FILL);
        int left = (ARMOR_WIDTH - ITEM - ITEM_PITCH * (SLOTS.length - 1)) / 2;
        for (int i = 0; i < data.stacks.size(); i++) {
            ItemStack stack = data.stacks.get(i);
            if (stack.isEmpty()) continue;
            int x = left + i * ITEM_PITCH;
            item(g, stack, x, y + 2);
            if (!stack.isDamageable()) continue;
            float durability = 1 - stack.getDamage() / (float)stack.getMaxDamage();
            bar(g, x + 1, y + 16, ITEM - 2, durability, durability < LOW ? WARNING : accent);
        }
    }

    // ---- effects --------------------------------------------------------------------------------------------------
    public static List<Effect> effects(MinecraftClient mc) {
        if (mc.player == null) return List.of();
        long now = System.nanoTime();
        if (now - effectsAt < EFFECT_NANOS) return effects;
        effectsAt = now;
        return effects = mc.player.getStatusEffects().stream().sorted(Comparator.reverseOrder()).limit(MAX_ROWS)
            .map(PillCards::effect).toList();
    }

    public static List<Effect> effectsPreview() {
        return List.of(effect(new StatusEffectInstance(StatusEffects.STRENGTH, 1680, 1)),
            effect(new StatusEffectInstance(StatusEffects.SPEED, 900, 1)));
    }

    private static Effect effect(StatusEffectInstance effect) {
        int level = effect.getAmplifier() + 1;
        String suffix = level >= 0 && level < ROMAN.length ? ROMAN[level] : " " + level;
        int seconds = effect.getDuration() / 20;
        String time = effect.isInfinite() ? "∞" : seconds >= 3600
            ? String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            : String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
        return new Effect(InGameHud.getEffectTexture(effect.getEffectType()),
            effect.getEffectType().value().getName().getString() + suffix, time);
    }

    public static int effectsWidth(KothTypography type, List<Effect> data) {
        int w = LIST_WIDTH;
        for (Effect effect : data) w = Math.max(w, rowWidth(type, effect.name, effect.time));
        return Math.min(LIST_MAX, w);
    }

    public static int effectsHeight(List<Effect> data) { return listHeight(data.size()); }

    public static void drawEffects(DrawContext g, KothPaint paint, KothTypography type, int accent, List<Effect> data) {
        int w = effectsWidth(type, data);
        header(g, paint, type, "Effects", Glyph.FLASK, w);
        for (int i = 0; i < data.size(); i++) {
            Effect effect = data.get(i);
            int y = rowY(i);
            PillKit.pill(g, paint, 0, y, w, ROW, FILL);
            // 9 units is half the 18 px sprite (one texel per pixel at GUI scale 2); the half unit centres it.
            var pose = g.getMatrices();
            pose.pushMatrix();
            pose.translate(6.5f, y + 3.5f);
            g.drawGuiTexture(RenderPipelines.GUI_TEXTURED, effect.sprite, 0, 0, 9, 9);
            pose.popMatrix();
            line(g, type, effect.name, effect.time, w, y + ROW / 2f);
        }
    }

    // ---- staff ----------------------------------------------------------------------------------------------------
    public static List<Staff> staff(MinecraftClient mc) {
        long now = System.nanoTime();
        if (now - staffAt < STAFF_NANOS) return staff;
        staffAt = now;
        if (!(KothRuntimeModules.runtimeSource("Staff List") instanceof StaffList list)) return staff = List.of();
        List<Staff> rows = new ArrayList<>();
        var network = mc.getNetworkHandler();
        for (StaffRoster.Member member : list.getStaffMembers()) {
            var entry = network == null || member.uUID == null ? null : network.getPlayerListEntry(member.uUID);
            SkinTextures skin = entry != null ? entry.getSkinTextures()
                : member.uUID != null ? DefaultSkinHelper.getSkinTextures(member.uUID) : DefaultSkinHelper.getSteve();
            rows.add(new Staff(member.memberText.replaceAll("§.", "").trim(), skin));
            if (rows.size() == MAX_ROWS) break;
        }
        return staff = rows;
    }

    public static List<Staff> staffPreview() {
        return List.of(new Staff("Moderator", DefaultSkinHelper.getSteve()), new Staff("Helper", DefaultSkinHelper.getSteve()));
    }

    public static int staffWidth(KothTypography type, List<Staff> data) {
        int w = LIST_WIDTH;
        for (Staff member : data) w = Math.max(w, rowWidth(type, member.name, ""));
        return Math.min(LIST_MAX, w);
    }

    public static int staffHeight(List<Staff> data) { return listHeight(data.size()); }

    public static void drawStaff(DrawContext g, KothPaint paint, KothTypography type, int accent, List<Staff> data) {
        int w = staffWidth(type, data);
        header(g, paint, type, "Staff List", Glyph.SHIELD_CHECK, w);
        for (int i = 0; i < data.size(); i++) {
            int y = rowY(i);
            PillKit.pill(g, paint, 0, y, w, ROW, FILL);
            PlayerSkinDrawer.draw(g, data.get(i).skin, 7, y + 4, 8);
            line(g, type, data.get(i).name, "", w, y + ROW / 2f);
        }
    }

    // ---- cooldowns ------------------------------------------------------------------------------------------------
    public static List<Cooldown> cooldowns(MinecraftClient mc) {
        if (mc.player == null) return List.of();
        List<Cooldown> rows = new ArrayList<>();
        try {
            ItemCooldownManager manager = mc.player.getItemCooldownManager();
            Map<?, ?> entries = cooldownEntries(manager);
            if (entries.isEmpty()) return List.of();
            float now = cooldownTick.getInt(manager) + mc.getRenderTickCounter().getTickProgress(true);
            for (var entry : entries.entrySet()) {
                int a = entryTicks(entry.getValue())[0].getInt(entry.getValue()), b = entryTicks[1].getInt(entry.getValue());
                int start = Math.min(a, b), end = Math.max(a, b);
                ItemStack stack = cooldownStack(mc, manager, (Identifier)entry.getKey());
                float left = end - now;
                if (left <= 0 || stack.isEmpty()) continue;
                rows.add(new Cooldown(stack, stack.getItem().getName().getString(), seconds(left / 20f),
                    Math.clamp(left / Math.max(1, end - start), 0f, 1f)));
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            return List.of();
        }
        // The map has no order: sort by name so rows do not jump while they count down.
        rows.sort(Comparator.comparing(Cooldown::name));
        return rows.size() > MAX_ROWS ? rows.subList(0, MAX_ROWS) : rows;
    }

    public static List<Cooldown> cooldownsPreview() {
        return List.of(new Cooldown(new ItemStack(Items.ENDER_PEARL), "Ender Pearl", "9.4s", .63f),
            new Cooldown(new ItemStack(Items.WIND_CHARGE), "Wind Charge", "0.3s", .6f));
    }

    private static String seconds(float left) { return String.format(Locale.ROOT, "%.1fs", left); }

    /** The fields are private and renamed outside dev, so they are found by type: the only Map and the only int. */
    private static Map<?, ?> cooldownEntries(ItemCooldownManager manager) throws ReflectiveOperationException {
        if (cooldownEntries == null || cooldownTick == null) {
            for (Field field : ItemCooldownManager.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) continue;
                if (Map.class.isAssignableFrom(field.getType())) cooldownEntries = field;
                else if (field.getType() == int.class) cooldownTick = field;
            }
            if (cooldownEntries == null || cooldownTick == null) throw new NoSuchFieldException("item cooldowns");
            cooldownEntries.setAccessible(true);
            cooldownTick.setAccessible(true);
        }
        return (Map<?, ?>)cooldownEntries.get(manager);
    }

    /** The entry's two ints: start and end tick, in either order. */
    private static Field[] entryTicks(Object entry) throws NoSuchFieldException {
        if (entryTicks == null) {
            List<Field> found = new ArrayList<>();
            for (Field field : entry.getClass().getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType() != int.class) continue;
                field.setAccessible(true);
                found.add(field);
            }
            if (found.size() != 2) throw new NoSuchFieldException("cooldown ticks");
            entryTicks = found.toArray(Field[]::new);
        }
        return entryTicks;
    }

    /** A cooldown group is the item id unless the server gave the item its own group: then look in the inventory. */
    private static ItemStack cooldownStack(MinecraftClient mc, ItemCooldownManager manager, Identifier group) {
        ItemStack known = cooldownStacks.get(group);
        if (known != null) return known;
        ItemStack stack = ItemStack.EMPTY;
        if (Registries.ITEM.containsId(group)) {
            stack = new ItemStack(Registries.ITEM.get(group));
        } else {
            var inventory = mc.player.getInventory();
            for (int i = 0; i < inventory.size() && stack.isEmpty(); i++) {
                ItemStack held = inventory.getStack(i);
                if (!held.isEmpty() && group.equals(manager.getGroup(held))) stack = held.copy();
            }
        }
        if (!stack.isEmpty()) cooldownStacks.put(group, stack);
        return stack;
    }

    public static int cooldownsWidth(KothTypography type, List<Cooldown> data) {
        int w = LIST_WIDTH;
        for (Cooldown row : data) w = Math.max(w, rowWidth(type, row.name, "00.0s"));
        return Math.min(LIST_MAX, w);
    }

    public static int cooldownsHeight(List<Cooldown> data) { return listHeight(data.size()); }

    public static void drawCooldowns(DrawContext g, KothPaint paint, KothTypography type, int accent, List<Cooldown> data) {
        int w = cooldownsWidth(type, data);
        header(g, paint, type, "Cooldowns", Glyph.TIMER, w);
        for (int i = 0; i < data.size(); i++) {
            Cooldown row = data.get(i);
            int y = rowY(i);
            PillKit.pill(g, paint, 0, y, w, ROW, FILL);
            item(g, row.stack, 5, y + 2);
            line(g, type, row.name, row.time, w, y + 6.5f);
            bar(g, LABEL_X, y + 12, w - LABEL_X - RIGHT, row.progress, accent);
        }
    }

    // ---- shared pieces --------------------------------------------------------------------------------------------
    private static int rowY(int row) { return HEADER + GAP + row * (ROW + GAP); }

    private static int listHeight(int rows) { return HEADER + rows * (ROW + GAP); }

    static int rowWidth(KothTypography type, String name, String value) {
        int valueWidth = value.isEmpty() ? 0 : type.width(value, TEXT, false) + VALUE_GAP;
        return LABEL_X + type.width(name, TEXT, true) + valueWidth + RIGHT;
    }

    static void header(DrawContext g, KothPaint paint, KothTypography type, String title, Glyph glyph, int w) {
        PillKit.card(g, paint, 0, 0, w, HEADER, RADIUS, FILL);
        text(g, type, title, TITLE_X, HEADER / 2f, PillKit.INK, true);
        glyph.draw(g, paint, w - glyph.inset - GLYPH, GLYPH_Y);
    }

    /** Name at the left, value right-aligned, both with their capitals centred on {@code cy}. */
    static void line(DrawContext g, KothTypography type, String name, String value, int w, float cy) {
        int right = w - RIGHT;
        if (!value.isEmpty()) {
            right -= type.width(value, TEXT, false);
            text(g, type, value, right, cy, PillKit.MUTED, false);
            right -= VALUE_GAP;
        }
        text(g, type, type.fit(name, right - LABEL_X, TEXT, true), LABEL_X, cy, PillKit.INK, true);
    }

    private static void text(DrawContext g, KothTypography type, String value, int x, float cy, int color, boolean bold) {
        type.draw(g, value, x, Math.round(cy - type.capMiddle(TEXT, bold)), TEXT, color, bold);
    }

    private static void item(DrawContext g, ItemStack stack, int x, int y) {
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(ITEM / 16f, ITEM / 16f);
        g.drawItem(stack, 0, 0);
        pose.popMatrix();
    }

    /** A 1-unit bar whose end moves in quarter units, so it does not step visibly. */
    static void bar(DrawContext g, int x, int y, int w, float part, int color) {
        g.fill(x, y, x + w, y + 1, TRACK);
        int filled = Math.round(Math.clamp(part, 0f, 1f) * w * 4);
        if (filled == 0) return;
        var pose = g.getMatrices();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(.25f, 1f);
        g.fill(0, 0, filled, 1, 0xFF000000 | color);
        pose.popMatrix();
    }

    /**
     * Header icons. The reference stretches its glyphs to 8 x 8 units (the staff one is 5.75 x 7.5), so the Lucide
     * outlines are fitted to the measured box instead of keeping their own proportions.
     */
    enum Glyph {
        SHIELD('\0', 8, 8f, 8f),
        FLASK(PillKit.Icons.FLASK_CONICAL, 7, 8f, 8f),
        SHIELD_CHECK(PillKit.Icons.SHIELD_CHECK, 8, 5.75f, 7.5f),
        TIMER(PillKit.Icons.TIMER, 8, 8f, 8f),
        RADAR(PillKit.Icons.RADAR, 8, 8f, 8f),
        EYE_OFF(PillKit.Icons.EYE_OFF, 8, 8f, 7.5f),
        BOT(PillKit.Icons.BOT, 8, 8f, 7.5f),
        ACTIVITY(PillKit.Icons.ACTIVITY, 8, 8f, 7f),
        CHECKLIST(PillKit.Icons.LIST_CHECKS, 8, 8f, 6.5f),
        SEARCH(PillKit.Icons.SEARCH, 8, 8f, 8f);

        private static Font lucide;
        private final char code;
        private final int inset;
        private final float w, h;

        Glyph(char code, int inset, float w, float h) {
            this.code = code;
            this.inset = inset;
            this.w = w;
            this.h = h;
        }

        private void draw(DrawContext g, KothPaint paint, int x, int y) {
            PillKit.shape(g, paint, "pill/cards/" + name(), x, y, GLYPH, GLYPH, PillKit.INK, (g2, s) -> {
                Shape outline = this == SHIELD ? shield() : font().deriveFont(64f)
                    .createGlyphVector(g2.getFontRenderContext(), String.valueOf(code)).getOutline();
                var box = outline.getBounds2D();
                AffineTransform fit = new AffineTransform();
                fit.translate((GLYPH - w) * s, (GLYPH - h) / 2 * s);
                fit.scale(w * s / box.getWidth(), h * s / box.getHeight());
                fit.translate(-box.getX(), -box.getY());
                g2.fill(fit.createTransformedShape(outline));
            });
        }

        /** The reference shield has no straight sides, unlike Lucide's: traced in screenshot pixels. */
        private static Shape shield() {
            Path2D path = new Path2D.Double();
            path.moveTo(8, 1);
            path.curveTo(6, 2.7, 3.5, 3.4, 1, 3.6);
            path.curveTo(1, 9.5, 4, 13.6, 8, 15);
            path.curveTo(12, 13.6, 15, 9.5, 15, 3.6);
            path.curveTo(12.5, 3.4, 10, 2.7, 8, 1);
            path.closePath();
            return new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(path);
        }

        private static Font font() {
            if (lucide == null) {
                try (var input = PillCards.class.getResourceAsStream("/assets/kothcombat/fonts/lucide.ttf")) {
                    lucide = Font.createFont(Font.TRUETYPE_FONT, input);
                } catch (Exception error) {
                    lucide = new Font(Font.DIALOG, Font.PLAIN, 12);
                }
            }
            return lucide;
        }
    }
}
