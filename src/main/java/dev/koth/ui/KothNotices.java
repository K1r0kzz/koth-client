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

import dev.koth.client.KothClient;

import java.util.ArrayDeque;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public final class KothNotices implements AutoCloseable {
    private static final long DURATION = 3_400_000_000L;
    private static final long ENTER = 250_000_000L;
    private static final long EXIT = 190_000_000L;
    private static final int HEIGHT = 30;
    private static final int ICON_WIDTH = 24;
    private final KothSettings settings;
    private final ArrayDeque<Notice> queue = new ArrayDeque<>();
    private final java.util.Map<String,Float> positions = new java.util.HashMap<>();
    private long previousFrame;
    private int canvasWidth,canvasHeight;
    private KothPaint paint;
    private KothTypography type;

    /** module is the module's display name for on/off notices (null otherwise); bind its key label or null. */
    private record Notice(String key, String message, boolean enabled, long started, String module, String bind, String time) {}

    public KothNotices(KothSettings settings) {
        this.settings = settings;
    }

    public void add(String name, boolean enabled) {
        if (KothRuntimeModules.moduleNotices(name)) {
            String bind = KothRuntimeModules.hasModuleKey(name) ? KothRuntimeModules.moduleKey(name) : null;
            if (bind != null && (bind.isBlank() || bind.equals("Unbound"))) bind = null;
            enqueue("module:" + name, KothCatalog.displayName(name) + (enabled ? " was enabled" : " was disabled"), enabled,
                KothCatalog.displayName(name), bind);
        }
    }

    public void add(String key, String message, boolean enabled) {
        if (KothRuntimeModules.popupNotices()) enqueue(key, message, enabled, null, null);
    }

    private void enqueue(String key, String message, boolean enabled, String module, String bind) {
        queue.removeIf(notice -> notice.key().equals(key));
        if (queue.size() == 4) queue.removeFirst();
        queue.addLast(new Notice(key, message, enabled, System.nanoTime(), module, bind,
            dev.koth.hud.pill.PillToast.now()));
    }

    private long lastCombat;

    /** Every client tick: remembers when you last hit something or were hit. */
    public void tick(MinecraftClient client) {
        var player = client.player;
        if (player == null) return;
        int attacked = player.getLastAttackTime();
        if (player.hurtTime > 0 || attacked > 0 && player.age - attacked <= 1) lastCombat = System.nanoTime();
    }

    /** Combat Do Not Disturb (Notifications): true while you hit or were hit within the timeout. */
    private boolean holdForCombat(long now) {
        if (!KothRuntimeModules.flag("Notifications", "Combat Do Not Disturb", true)) return false;
        if (MinecraftClient.getInstance().player == null) { lastCombat = 0; return false; }
        double timeout = KothRuntimeModules.number("Notifications", "Combat Timeout", 6, 2, 20);
        return lastCombat != 0 && now - lastCombat < (long)(timeout * 1_000_000_000L);
    }

    public boolean pending(){return !queue.isEmpty();}
    public void draw(DrawContext graphics){draw(graphics,Float.POSITIVE_INFINITY);}
    public void draw(DrawContext graphics,float bottomLimitPixels) {
        if (queue.isEmpty()) return;
        if (dev.koth.hud.pill.PillHud.enabled() && place().hidden) { queue.clear(); return; }
        long now = System.nanoTime();
        boolean holding = holdForCombat(now);
        if (holding) {
            // Pop-ups wait (their clock restarts) until the fight is over; module on/off toasts still show.
            var held = new ArrayDeque<Notice>();
            for (var notice : queue) held.addLast(notice.module() != null ? notice
                : new Notice(notice.key(), notice.message(), notice.enabled(), now, notice.module(), notice.bind(), notice.time()));
            queue.clear();
            queue.addAll(held);
        }
        queue.removeIf(notice -> now - notice.started() >= DURATION);
        if (queue.isEmpty() || !dev.koth.render.KothAwt.images()) return;
        if (paint == null) {
            var textures = MinecraftClient.getInstance().getTextureManager();
            paint = new KothPaint(textures, 3).atlased();
            type = new KothTypography(textures, 3).atlased();
        }
        paint.beginFrame();
        type.family(settings.preferences.uiFont);
        type.beginFrame();
        float factor=2f*graphics.getScaledWindowWidth()/MinecraftClient.getInstance().getWindow().getFramebufferWidth()*dev.koth.ui.KothUiScale.resolution();
        canvasWidth=Math.round(graphics.getScaledWindowWidth()/factor);canvasHeight=Math.round(graphics.getScaledWindowHeight()/factor);
        var pose=graphics.getMatrices();pose.pushMatrix();pose.scale(factor,factor);
        try {
        float seconds=previousFrame==0 ? 1 : Math.min(.1f,(now-previousFrame)/1_000_000_000f);
        previousFrame=now;
        float follow=settings.preferences.motion ? 1-(float)Math.exp(-18*seconds) : 1;
        positions.keySet().removeIf(key->queue.stream().noneMatch(n->n.key().equals(key)));
        if (dev.koth.hud.pill.PillHud.enabled()) {
            drawToasts(graphics, now, holding, follow);
            return;
        }
        int accent = settings.accent() | 0xFF000000;
        int y = canvasHeight - HEIGHT - 17;
        if(Float.isFinite(bottomLimitPixels))y=Math.min(y,Math.round(bottomLimitPixels/2)-HEIGHT);
        var notices = queue.descendingIterator();
        while (notices.hasNext() && y >= 3) {
            Notice notice=notices.next();
            if (holding && notice.module() == null) continue;
            float old=positions.getOrDefault(notice.key(),(float)y);
            float shown=old+(y-old)*follow;
            positions.put(notice.key(),shown);
            drawNotice(graphics, notice, accent, Math.round(shown), now);
            y -= HEIGHT + 5;
        }
        }finally{pose.popMatrix();}
    }

    /** Where the notices appear: the Notifications element of the HUD editor. */
    private dev.koth.hud.KothHud.Placement place() {
        return settings.preferences.hud.computeIfAbsent(dev.koth.hud.KothHud.Widget.NOTIFICATIONS, dev.koth.hud.KothHud.Widget::defaultPlacement);
    }

    /** Pill style: toasts stacked from their place in the HUD, the newest first; upwards in the lower half of the screen. */
    private void drawToasts(DrawContext graphics, long now, boolean holding, float follow) {
        // Same margin and fractions as the HUD widgets: a place on the right keeps the right edges aligned.
        var place = place();
        float size = Math.clamp(place.scale, .6f, 1.65f), margin = 4, height = dev.koth.hud.pill.PillToast.HEIGHT * size;
        float y = margin + Math.clamp(place.y, 0, 1) * Math.max(0, canvasHeight - height - margin * 2);
        boolean up = y + height / 2 > canvasHeight / 2f;
        var notices = queue.descendingIterator();
        while (notices.hasNext()) {
            Notice notice = notices.next();
            if (holding && notice.module() == null) continue;
            if (y < -height || y > canvasHeight) break;
            float old = positions.getOrDefault(notice.key(), y);
            float shown = old + (y - old) * follow;
            positions.put(notice.key(), shown);
            String title = notice.module() != null ? notice.module() : "Notification";
            String body = notice.module() != null ? notice.enabled() ? "Enabled" : "Disabled" : notice.message();
            int width = dev.koth.hud.pill.PillToast.width(type, title, body, notice.time());
            graphics.createNewRootLayer();
            var pose = graphics.getMatrices();
            pose.pushMatrix();
            float visible = settings.preferences.motion ? dev.koth.hud.pill.PillToast.progress(now - notice.started(), DURATION) : 1;
            pose.translate(margin + Math.clamp(place.x, 0, 1) * Math.max(0, canvasWidth - width * size - margin * 2), shown);
            pose.scale(size, size);
            if (up) pose.translate(0, dev.koth.hud.pill.PillToast.SLIDE * 2 * (1 - visible)); // comes in from below
            dev.koth.hud.pill.PillToast.draw(graphics, paint, type, dev.koth.hud.pill.PillHud.VIOLET, title, body, notice.time(),
                visible);
            pose.popMatrix();
            y += (height + 4 * size) * (up ? -1 : 1);
        }
    }

    private void drawNotice(DrawContext graphics, Notice notice, int accent, int y, long now) {
        if (notice.module() != null) { drawModuleNotice(graphics, notice, accent, y, now); return; }
        String message = notice.message();
        int available = Math.max(1, canvasWidth - 20);
        int width = Math.min(available, ICON_WIDTH + type.width(message, 10, false) + 18);
        if (width < ICON_WIDTH + 14) return;
        long age = now - notice.started();
        boolean motion = settings.preferences.motion;
        float enter = motion ? Math.clamp(age / (float) ENTER, 0, 1) : 1;
        float exit = motion ? Math.clamp(1 - (DURATION - age) / (float) EXIT, 0, 1) : 0;
        float settle = 1 - enter;
        int opacity = Math.round(255 * (1 - settle * settle) * (1 - exit * exit));
        if (opacity == 0) return;
        int shift = Math.round(24 * settle * settle * settle + 15 * exit * exit);
        int x = canvasWidth - width - 10 + shift;
        y += Math.round(4 * settle * settle);
        int panel = KothHudCards.surface(accent, 100);
        int highlight = KothHudCards.mix(0xFFD8DFE0, accent, .31f);
        int mark = notice.enabled() ? highlight : KothHudCards.mix(panel, highlight, .68f);
        int ink = notice.enabled() ? 0xFFE9ECED : 0xFFADB6B8;
        graphics.createNewRootLayer();
        paint.hudPlate(graphics, x, y, width, HEIGHT, HEIGHT/2, panel, 0x22FFFFFF, opacity);
        graphics.enableScissor(x, y, x + ICON_WIDTH, y + HEIGHT);
        try {
            paint.fadingPanel(graphics, x, y, ICON_WIDTH + 7, HEIGHT, HEIGHT/2, mark, 0, opacity);
        } finally {
            graphics.disableScissor();
        }
        drawBadge(graphics, notice.enabled(), x, y, panel, mark, opacity, enter);
        String visible = type.fit(message, width - ICON_WIDTH - 17, 10, false);
        type.draw(graphics, visible, x + ICON_WIDTH + 9, y + (HEIGHT - 12) / 2, 10, alpha(ink, opacity), false);
    }

    /**
     * Module switched on or off: a mini switch whose knob slides over in the accent colour, the module's
     * name, its new state and the key it is bound to as a keycap. A soft accent glow fades out behind an
     * enabled module.
     */
    private void drawModuleNotice(DrawContext graphics, Notice notice, int accent, int y, long now) {
        boolean on = notice.enabled();
        String state = on ? "Enabled" : "Disabled";
        String bind = notice.bind() == null ? null : KothHudCards.shortKey(notice.bind());
        int keyW = bind == null ? 0 : type.width(bind, 8, true) + 10;
        int textW = Math.max(type.width(notice.module(), 10, true), type.width(state, 9, false) + (keyW > 0 ? keyW + 8 : 0));
        int switchW = 22, padding = 10;
        int width = Math.min(Math.max(1, canvasWidth - 20), padding + switchW + 10 + textW + padding + 2);
        long age = now - notice.started();
        boolean motion = settings.preferences.motion;
        float enter = motion ? Math.clamp(age / (float) ENTER, 0, 1) : 1;
        float exit = motion ? Math.clamp(1 - (DURATION - age) / (float) EXIT, 0, 1) : 0;
        float settle = 1 - enter;
        int opacity = Math.round(255 * (1 - settle * settle) * (1 - exit * exit));
        if (opacity == 0) return;
        int x = canvasWidth - width - 10 + Math.round(26 * settle * settle * settle + 15 * exit * exit);
        y += Math.round(4 * settle * settle);
        int panel = KothHudCards.surface(KothHudCards.mix(0xFF101014, accent, .10f), 92);
        int border = on ? alpha(accent, Math.round(opacity * .55f)) : 0x26FFFFFF;
        graphics.createNewRootLayer();
        // Glow that fades out over the first second of an enabled notice.
        if (on && motion) {
            float glow = Math.clamp(1 - age / 1_100_000_000f, 0, 1);
            int a = Math.round(opacity * .35f * glow);
            if (a > 0) paint.fadingPanel(graphics, x - 4, y - 4, width + 8, HEIGHT + 8, HEIGHT / 2 + 4, accent, 0, a);
        }
        paint.hudPlate(graphics, x, y, width, HEIGHT, 9, panel, border, opacity);
        // Mini switch: the knob slides across after the card lands; the track fades to the accent.
        float slide = motion ? Math.clamp((age - ENTER * .6f) / 260_000_000f, 0, 1) : 1;
        slide = 1 - (1 - slide) * (1 - slide) * (1 - slide);
        float position = on ? slide : 1 - slide;
        int tx = x + padding, ty = y + (HEIGHT - 12) / 2;
        int off = 0xFF34323C;
        paint.fadingPanel(graphics, tx, ty, switchW, 12, 6, off, 0, opacity);
        int lit = Math.round(opacity * position);
        if (lit > 0) paint.fadingPanel(graphics, tx, ty, switchW, 12, 6, accent | 0xFF000000, 0, lit);
        int knobX = tx + 1 + Math.round((switchW - 12) * position);
        paint.fadingPanel(graphics, knobX, ty + 1, 10, 10, 5, 0xFFF4F2F8, 0, opacity);
        // Name, state and keycap.
        int textX = tx + switchW + 10;
        String name = type.fit(notice.module(), width - (textX - x) - padding, 10, true);
        type.draw(graphics, name, textX, y + 4, 10, alpha(0xFFF3F2F6, opacity), true);
        int stateColor = on ? KothHudCards.mix(accent | 0xFF000000, 0xFFFFFFFF, .25f) : 0xFF8E8A98;
        type.draw(graphics, state, textX, y + 17, 9, alpha(stateColor, opacity), false);
        if (bind != null) {
            int kx = textX + type.width(state, 9, false) + 8, ky = y + 16;
            paint.hudPlate(graphics, kx, ky, keyW, 11, 3, alpha(on ? accent : 0xFF2A2830, Math.round(opacity * (on ? .30f : .9f))),
                on ? alpha(accent, Math.round(opacity * .8f)) : 0x30FFFFFF, opacity);
            type.draw(graphics, bind, kx + 5, ky + 1, 8, alpha(on ? 0xFFFFFFFF : 0xFFB8B4C2, opacity), true);
        }
    }

    private void drawBadge(DrawContext graphics, boolean enabled, int x, int y,
                           int panel, int mark, int opacity, float enter) {
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            float growth = .8f + .2f * enter + .18f * enter * (1 - enter);
            pose.translate(x + ICON_WIDTH / 2f, y + HEIGHT / 2f);
            pose.scale(growth, growth);
            if (enabled) {
                paint.fadingPanel(graphics, -5, -5, 10, 10, 5, panel, 0, opacity);
            } else {
                paint.fadingHex(graphics, -5, -5, 10, panel, opacity);
            }
            String symbol = enabled ? "✓" : "×";
            type.draw(graphics, symbol, -type.width(symbol, 8, true) / 2, -6, 8, alpha(mark, opacity), true);
        } finally {
            pose.popMatrix();
        }
    }

    private static int alpha(int color, int opacity) {
        return (color & 0xFFFFFF) | opacity << 24;
    }

    @Override public void close() {
        if (paint != null) paint.close();
        if (type != null) type.close();
    }
}
