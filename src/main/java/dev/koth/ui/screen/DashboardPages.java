package dev.koth.ui.screen;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;

import dev.koth.client.KothClient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.glfw.GLFW;

/** Auxiliary pages: keybinds, themes, profiles and configs. */
public abstract class DashboardPages extends DashboardShowcase {
    protected DashboardPages(KothSettings settings, KothCatalog catalog, Screen parentScreen) {
        super(settings, catalog, parentScreen);
    }

    protected void drawAuxiliary(Box area) {
        boolean hud = view.equals("HUD editor");
        int width = hud || view.equals("Configs") || view.equals("Themes") || view.equals("Keybinds") ? area.w : Math.min(780, area.w);
        Box viewport = new Box(area.x, area.y, width, area.h);
        clip(viewport);
        if (!view.equals("Themes")) typography.heading(graphics, view, area.x, area.y, 27, INK);
        Box content = new Box(area.x, area.y + 49, width, Math.max(0, area.h - 49));
        switch (view) {
            case "Themes" -> drawThemes(viewport);
            case "Configs" -> drawConfigs(content);
            case "Friends" -> drawList(content, false);
            case "Keybinds" -> drawKeybinds(content);
            case "HUD editor" -> drawHudEditor(content);
            case "Settings" -> drawSettingsPage(content);
        }
        unclip();
    }

    private int settingsScroll;
    private static final int SETTINGS_PAGE_H = 411 + 76 + 10 + 252 + 10 + 56 + 8;

    /** The Settings page: interface, streamproof, sounds, setup, then comfort and accessibility; it scrolls. */
    private void drawSettingsPage(Box area) {
        int max = Math.max(0, SETTINGS_PAGE_H - area.h);
        settingsScroll = Math.clamp(settingsScroll, 0, max);
        if (max > 0) scrollers.add(new Scroll(area, delta -> settingsScroll = Math.clamp(settingsScroll + delta, 0, max)));
        Box outer = hitClip;
        clip(area);
        Box content = new Box(area.x, area.y - settingsScroll, area.w - (max > 0 ? 10 : 0), SETTINGS_PAGE_H);
        auxCard(new Box(content.x, content.y, content.w, 159));
        checkbox(new Box(content.x + 14, content.y + 15, 16, 16), settings.preferences.motion,
            () -> settings.preferences.motion = !settings.preferences.motion);
        text("Interface animations", content.x + 38, content.y + 13, 13, INK, false);
        fill(content.x + 14, content.y + 40, content.w - 28, 1, line);
        checkbox(new Box(content.x + 14, content.y + 53, 16, 16), settings.preferences.snow,
            () -> settings.preferences.snow = !settings.preferences.snow);
        text("Falling snow", content.x + 38, content.y + 51, 13, INK, false);
        fill(content.x + 14, content.y + 78, content.w - 28, 1, line);
        // World GUI and app panel: not in the PvP edition.
        if (!dev.koth.KothEdition.PVP) {
            checkbox(new Box(content.x + 14, content.y + 91, 16, 16), settings.preferences.worldGui, () -> {
                settings.preferences.worldGui = !settings.preferences.worldGui;
                settings.save();
            });
            text("World GUI", content.x + 38, content.y + 89, 13, INK, false);
            right("In game, opens in front of you; point and click with the crosshair", content.right() - 14, content.y + 91, 11, MUTED);
            fill(content.x + 14, content.y + 116, content.w - 28, 1, line);
            // App panel: another program's window (Spotify...) live in the world; the program must be open.
            text("App in the world", content.x + 14, content.y + 127, 13, INK, false);
            if (dev.koth.ui.world.AppWindowPanel.supported()) {
                Box appButton = new Box(content.right() - 14 - 132, content.y + 121, 132, 28);
                boolean appOpen = dev.koth.ui.world.AppWindowPanel.isOpen();
                button(appButton, appOpen ? "Close app" : "Show an app  ▾", false, () -> {
                    if (dev.koth.ui.world.AppWindowPanel.isOpen()) {
                        dev.koth.ui.world.AppWindowPanel.close();
                        return;
                    }
                    if (client.world == null) {
                        settings.notices.add("worldapp", "Join a world first: the app panel lives in the world", false);
                        return;
                    }
                    List<String> apps = dev.koth.ui.world.AppWindowPanel.choices();
                    if (apps.isEmpty()) {
                        settings.notices.add("worldapp", "No open programs found: open Spotify first", false);
                        return;
                    }
                    showPopup(appButton, apps, chosen -> {
                        if (dev.koth.ui.world.AppWindowPanel.openLabel(chosen) && client.currentScreen == this) client.setScreen(null);
                    });
                });
                right("Spotify or any open program, live; it must not be minimized", appButton.x - 12, content.y + 129, 11, MUTED);
            } else {
                right("Windows only", content.right() - 14, content.y + 129, 11, MUTED);
            }
        }
        Box obs = new Box(content.x, content.y + 169, content.w, 126);
        auxCard(obs);
        checkbox(new Box(obs.x + 14, obs.y + 15, 16, 16), KothCapture.active(), () -> {
            KothCapture.toggle();
            settings.preferences.streamproof = KothCapture.active();
        });
        text("Streamproof", obs.x + 38, obs.y + 13, 13, INK, true);
        text(KothCapture.status(), obs.x + 14, obs.y + 42, 11, MUTED, false);
        text("Fullscreen runs borderless while it is on", obs.x + 14, obs.y + 62, 11, MUTED, false);
        text("Hides KOTH HUD, ClickGUI, alerts and sounds", obs.x + 14, obs.y + 79, 11, INK, false);
        checkbox(new Box(obs.x + 14, obs.y + 101, 16, 16), settings.preferences.streamproofVisuals, () -> {
            settings.preferences.streamproofVisuals = !settings.preferences.streamproofVisuals;
            settings.save();
        });
        text("Also hide world visuals", obs.x + 38, obs.y + 99, 13, INK, false);
        right("ESP, tracers, highlights, waypoints", obs.right() - 14, obs.y + 101, 11, MUTED);
        Box ui = new Box(content.x, obs.bottom() + 10, content.w, 122);
        auxCard(ui);
        var prefs = settings.preferences;
        checkbox(new Box(ui.x + 14, ui.y + 15, 16, 16), prefs.compactDashboard, () -> {
            prefs.compactDashboard = !prefs.compactDashboard;
            restartCatalog();
        });
        text("Compact layout", ui.x + 38, ui.y + 13, 13, INK, false);
        text("Shorter module rows; descriptions show when you hover", ui.x + 38, ui.y + 30, 11, MUTED, false);
        fill(ui.x + 14, ui.y + 52, ui.w - 28, 1, line);
        text("Interface volume", ui.x + 14, ui.y + 64, 13, INK, false);
        text("Clicks, toggles and menu sounds. Raise it if they are hard to hear in recordings.", ui.x + 14, ui.y + 81, 11, MUTED, false);
        int sliderW = Math.min(220, ui.w - 180);
        numberSlider("ui-volume", new Box(ui.right() - 14 - sliderW, ui.y + 60, sliderW, 22), prefs.uiVolume, 0, 200, 5,
            next -> prefs.uiVolume = (int)Math.round(next));
        text("Ctrl + Z undoes the last change · Ctrl + " + prefs.quickKey + " searches everything", ui.x + 14, ui.y + 100, 10, MUTED, false);
        Box setup = new Box(content.x, ui.bottom() + 10, content.w, 50);
        auxCard(setup);
        text("First-launch setup", setup.x + 14, setup.y + 9, 13, INK, false);
        text("Look, layout, quality, keys and sound, in five steps", setup.x + 14, setup.y + 27, 11, MUTED, false);
        button(new Box(setup.right() - 14 - 124, setup.y + 11, 124, 28), "Run setup again", false,
            () -> client.setScreen(new dev.koth.ui.menu.KothSetupWizard(this)));
        drawComfortCard(new Box(content.x, setup.bottom() + 10, content.w, 252));
        Box wipe = new Box(content.x, setup.bottom() + 10 + 252 + 10, content.w, 56);
        auxCard(wipe);
        text("Reset all modules", wipe.x + 14, wipe.y + 10, 13, INK, true);
        text("Every module off, every setting and keybind back to default (your saved configs stay)",
            wipe.x + 14, wipe.y + 29, 11, MUTED, false);
        boolean armed = resetAllArmed();
        button(new Box(wipe.right() - 14 - 130, wipe.y + 14, 130, 28), armed ? "Click to confirm" : "Reset all", armed,
            this::resetAllModulesClick);
        unclip();
        hitClip = outer;
        if (max > 0) scrollBar(area, settingsScroll, max, SETTINGS_PAGE_H);
    }

    /** Settings card: colour-blind risk colours, FPS guard, cursor edge light, GUI preference export/import, shortcuts. */
    private void drawComfortCard(Box card) {
        var prefs = settings.preferences;
        auxCard(card);
        int x = card.x + 14, right = card.right() - 14;
        text("Comfort & accessibility", x, card.y + 13, 13, INK, true);
        text("Easier on the eyes, the hands and the frame rate", x, card.y + 31, 11, MUTED, false);
        fill(x, card.y + 52, card.w - 28, 1, line);

        int y = card.y + 64;
        checkbox(new Box(x, y + 2, 16, 16), prefs.colorblindRisk, this::toggleColorblindRisk);
        text("Colour-blind risk colours", x + 24, y, 13, INK, false);
        text("Blue, yellow and orange instead of green to red", x + 24, y + 17, 11, MUTED, false);
        for (int i = 0; i < 5; i++) {
            int level = 1 + i * 2;
            int swatch = dev.koth.module.KothBlatancy.color(level);
            plate(new Box(right - 5 * 22 + i * 22, y + 4, 18, 12), 4, swatch, swatch, 0);
        }

        y += 38;
        checkbox(new Box(x, y + 2, 16, 16), prefs.fpsGuard, () -> prefs.fpsGuard = !prefs.fpsGuard);
        text("FPS guard", x + 24, y, 13, INK, false);
        text("Under " + prefs.fpsGuardThreshold + " FPS for 2 s: blur, particles and glows pause", x + 24, y + 17, 11, MUTED, false);
        int sliderW = Math.min(170, card.w - 380);
        if (sliderW >= 90) numberSlider("fps-guard", new Box(right - sliderW, y + 2, sliderW, 20), prefs.fpsGuardThreshold, 20, 240, 5, 60.0,
            next -> prefs.fpsGuardThreshold = (int)Math.round(next));

        y += 38;
        checkbox(new Box(x, y + 2, 16, 16), prefs.cursorEdgeReveal, () -> prefs.cursorEdgeReveal = !prefs.cursorEdgeReveal);
        text("Cursor edge light", x + 24, y, 13, INK, false);
        text("A faint light runs along card and panel borders near the mouse", x + 24, y + 17, 11, MUTED, false);

        y += 36;
        fill(x, y, card.w - 28, 1, line);
        y += 10;
        text("GUI preferences", x, y, 13, INK, false);
        text("Theme, layouts, HUD and workspaces (not modules or configs)", x, y + 17, 11, MUTED, false);
        button(new Box(right - 160, y + 2, 76, 26), "Export", false, this::exportGuiPreferences);
        button(new Box(right - 78, y + 2, 78, 26), "Import", false, this::importGuiPreferences);

        y += 36;
        text("Keyboard shortcuts", x, y, 13, INK, false);
        text("Every shortcut on one sheet (or press ?)", x, y + 17, 11, MUTED, false);
        button(new Box(right - 78, y + 2, 78, 26), "Show", false, this::openShortcutSheet);
    }

    protected void auxCard(Box box) {
        int paletteAccent = settings.preferences.dashboardAccent;
        plate(box, 9, alpha(mix(surface, paletteAccent, .23f), glassOpacity()), alpha(base, glassOpacity()), line);
    }

    // Keybinds page: quick switch, a full keyboard showing what every key does, then the module list.
    private Map<Integer, List<String>> keyboardBinds = Map.of();
    private long keyboardBindsAt;
    private int selectedKey = -1;
    private final List<KeyHit> keyboardHits = new ArrayList<>();
    private long keyboardFrame = -1;
    private record KeyHit(Box box, int code) {}
    private Map<Integer, List<String>> gameBinds = Map.of();
    private long gameBindsAt;
    private boolean clashesOnly;
    private static final int CLASH = 0xFFF2C36B;

    /** Minecraft's own controls by key code (keyboard keys only), refreshed every two seconds. */
    private Map<Integer, List<String>> gameBinds() {
        if (gameBindsAt != 0 && frameTime - gameBindsAt < 2_000_000_000L) return gameBinds;
        gameBindsAt = frameTime;
        var map = new HashMap<Integer, List<String>>();
        if (client != null && client.options != null) {
            for (var binding : client.options.allKeys) {
                if (binding == null || binding.isUnbound()) continue;
                var key = net.minecraft.client.util.InputUtil.fromTranslationKey(binding.getBoundKeyTranslationKey());
                if (key.getCategory() != net.minecraft.client.util.InputUtil.Type.KEYSYM || key.getCode() <= 0) continue;
                map.computeIfAbsent(key.getCode(), code -> new ArrayList<>())
                    .add(net.minecraft.text.Text.translatable(binding.getId()).getString());
            }
        }
        gameBinds = map;
        return map;
    }

    /** Why a bound key clashes (another module or a Minecraft control on the same key), or null. */
    private String clashNote(String module, Map<Integer, List<String>> binds) {
        int code = KothRuntimeModules.moduleKeyCode(module);
        if (code <= 0) return null;
        var others = binds.getOrDefault(code, List.of()).stream().filter(name -> !name.equals(module))
            .map(KothCatalog::displayName).toList();
        var game = gameBinds().getOrDefault(code, List.of());
        if (others.isEmpty() && game.isEmpty()) return null;
        var parts = new ArrayList<String>(others);
        parts.addAll(game);
        return String.join(", ", parts);
    }

    /** Key under the cursor on the keyboard drawn last frame, or -1. */
    protected int keyboardCodeAt(double x, double y) {
        if (keyboardFrame != frameTime || !view.equals("Keybinds")) return -1;
        for (var hit : keyboardHits) if (hit.box().has(x, y)) return hit.code();
        return -1;
    }

    private Map<Integer, List<String>> keyboardBinds() {
        if (frameTime - keyboardBindsAt < 300_000_000L && !keyboardBinds.isEmpty()) return keyboardBinds;
        keyboardBindsAt = frameTime;
        var map = new HashMap<Integer, List<String>>();
        for (var entry : catalog.modules()) {
            String name = entry.name();
            if (!KothRuntimeModules.hasModuleKey(name)) continue;
            int code = KothRuntimeModules.moduleKeyCode(name);
            if (code > 0) map.computeIfAbsent(code, key -> new ArrayList<>()).add(name);
        }
        keyboardBinds = map;
        return map;
    }

    protected void bindCapturedKey(int code) {
        var capture = keyCapture;
        keyCapture = null;
        capture.update.accept(new JsonPrimitive(code));
        keyboardBindsAt = 0;
        settings.save();
        KothUiSounds.keyLatch();
    }

    protected void drawKeybinds(Box content) {
        Box shortcut = new Box(content.x, content.y, content.w, 52);
        auxCard(shortcut);
        text("Quick switch", shortcut.x + 15, shortcut.y + 17, 13, INK, true);
        Box input = new Box(shortcut.right() - 60, shortcut.y + 10, 46, 32);
        text("Ctrl +", input.x - 44, shortcut.y + 18, 13, INK, false);
        button(input, settings.preferences.quickKey + "  ⌄", false, () ->
            showPopup(input, List.of("K", "J", "G"), choice -> settings.preferences.quickKey = choice));
        var binds = keyboardBinds();
        int top = shortcut.bottom() + 10;
        top = drawKeyboard(new Box(content.x, top, content.w, content.bottom() - top), binds);

        int listTop = top + 39;
        if (listTop + 14 >= content.bottom()) return;
        Box filter = new Box(content.x, top, content.w, 31);
        String chip = selectedKey > 0 ? "Key " + KothModuleBackend.keyLabel(selectedKey) + "  ×" : null;
        int chipW = chip == null ? 0 : textWidth(chip, 11, true) + 22;
        long clashes = catalog.modules().stream().map(KothCatalog.Entry::name).filter(KothRuntimeModules::hasModuleKey)
            .filter(name -> clashNote(name, binds) != null).count();
        if (clashes == 0) clashesOnly = false;
        String clashChip = clashes == 0 ? null : (clashesOnly ? "✓ " : "⚠ ") + clashes + (clashes == 1 ? " clash" : " clashes");
        int clashW = clashChip == null ? 0 : textWidth(clashChip, 11, true) + 22;
        int reserved = (chipW > 0 ? chipW + 8 : 0) + (clashW > 0 ? clashW + 8 : 0);
        field(new Box(filter.x, filter.y, filter.w - reserved, filter.h), keyFilter, "Find a module",
            next -> { keyFilter = next; scroll = 0; }, () -> edit = null);
        if (clashChip != null) {
            Box toggle = new Box(filter.right() - (chipW > 0 ? chipW + 8 : 0) - clashW, filter.y, clashW, filter.h);
            boolean over = toggle.has(mouseX, mouseY);
            plate(toggle, 8, alpha(CLASH, clashesOnly ? .30f : over ? .22f : .14f), alpha(CLASH, .10f), alpha(CLASH, clashesOnly ? .95f : .6f));
            text(clashChip, toggle.x + 11, toggle.y + 9, 11, mix(CLASH, INK, .25f), true);
            tap(toggle, () -> { clashesOnly = !clashesOnly; scroll = 0; KothUiSounds.click(); }, null);
        }
        if (chip != null) {
            Box clear = new Box(filter.right() - chipW, filter.y, chipW, filter.h);
            plate(clear, 8, alpha(accent, .22f), alpha(accent, .14f), alpha(accent, .8f));
            text(chip, clear.x + 11, clear.y + 9, 11, mix(accent, INK, .5f), true);
            tap(clear, () -> { selectedKey = -1; scroll = 0; }, null);
        }
        Box list = new Box(content.x, listTop, content.w, content.bottom() - listTop);
        String query = keyFilter.toLowerCase(Locale.ROOT).strip();
        var names = catalog.modules().stream().map(KothCatalog.Entry::name).filter(KothRuntimeModules::hasModuleKey)
            .filter(name -> selectedKey <= 0 || binds.getOrDefault(selectedKey, List.of()).contains(name))
            .filter(name -> !clashesOnly || clashNote(name, binds) != null)
            .filter(name -> KothCatalog.displayName(name).toLowerCase(Locale.ROOT).contains(query))
            // Your keybinds first (by key), then everything without one.
            .sorted(java.util.Comparator.comparing((String name) -> KothRuntimeModules.moduleKeyCode(name) <= 0)
                .thenComparing(name -> KothRuntimeModules.moduleKeyCode(name) > 0 ? KothRuntimeModules.moduleKey(name) : "")
                .thenComparing(KothCatalog::displayName))
            .toList();
        if (names.isEmpty()) {
            text(selectedKey > 0 ? "Nothing is bound to this key yet. Click Bind on a module, then click the key."
                : query.isEmpty() ? "Runtime keybinds appear when the module engine is loaded." : "No matching modules",
                list.x + 8, list.y + 6, 11, MUTED, false);
            return;
        }
        int rowHeight = 35;
        int maximum = Math.max(0, names.size() * rowHeight - list.h);
        scroll = Math.clamp(scroll, 0, maximum);
        scrollers.add(new Scroll(list, delta -> scroll = Math.clamp(scroll + delta, 0, maximum)));
        int offset = animatedPageScroll(maximum);
        Box outer = hitClip;
        clip(list);
        for (int i = offset / rowHeight; i < names.size(); i++) {
            int y = list.y + i * rowHeight - offset;
            if (y >= list.bottom()) break;
            String module = names.get(i);
            boolean on = enabled(module);
            fill(list.x + 7, y + rowHeight - 1, list.w - 20, 1, line);
            if (on) paint.fadingPanel(graphics, list.x + 9, y + 14, 7, 7, 4, accent, 0, 255);
            int nameX = list.x + (on ? 23 : 9);
            text(fit(KothCatalog.displayName(module), list.w - 150, 12, true), nameX, y + 10, 12,
                on ? mix(accent, INK, .3f) : INK, true);
            Box key = new Box(list.right() - 116, y + 4, 105, 26);
            boolean listening = keyCapture != null && keyCapture.module.equals(module) && keyCapture.setting.isEmpty();
            int code = KothRuntimeModules.moduleKeyCode(module);
            Runnable listen = () -> keyCapture = new KeyCapture(module, "", value -> KothRuntimeModules.setModuleKey(module, value.getAsInt()));
            if (listening) button(key, "Press a key", true, listen);
            else keycap(key, code > 0 ? KothRuntimeModules.moduleKey(module) : "Bind", code > 0, on, listen,
                () -> { KothRuntimeModules.setModuleKey(module, -1); keyboardBindsAt = 0; settings.save(); });
            String clash = listening ? null : clashNote(module, binds);
            if (clash != null) {
                // Amber note: this key also runs another module or a Minecraft control.
                int room = key.x - 12 - (nameX + textWidth(fit(KothCatalog.displayName(module), list.w - 150, 12, true), 12, true) + 12);
                if (room > 40) right(fit("⇄ also " + clash, room, 10, false), key.x - 10, y + 12, 10, CLASH);
                else if (room > 12) text("⇄", key.x - 20, y + 11, 11, CLASH, true);
            }
        }
        unclip();
        hitClip = outer;
        scrollBar(list, offset, maximum, names.size() * rowHeight);
    }

    /** A key binding chip: accent outline when bound, filled accent when the module is on. */
    private void keycap(Box box, String label, boolean bound, boolean on, Runnable left, Runnable right) {
        boolean hover = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        int top, bottom, border, ink;
        if (on && bound) { top = mix(accent, INK, .14f); bottom = accent; border = mix(accent, INK, .35f); ink = base; }
        else if (bound) { top = mix(base, accent, hover ? .36f : .28f); bottom = mix(base, accent, .14f); border = alpha(accent, .8f); ink = mix(accent, INK, .55f); }
        else { top = mix(base, surface, hover ? .9f : .6f); bottom = mix(base, surface, .35f); border = line; ink = MUTED; }
        plate(box, 7, top, bottom, border);
        String shown = fit(label, box.w - 12, 11, true);
        text(shown, box.x + (box.w - textWidth(shown, 11, true)) / 2, box.y + (box.h - 11) / 2, 11, ink, true);
        tap(box, left, bound ? right : null);
    }

    /** Full keyboard card; returns the y below it. */
    private int drawKeyboard(Box area, Map<Integer, List<String>> binds) {
        keyboardHits.clear();
        keyboardFrame = frameTime;
        int inner = area.w - 28;
        boolean numpad = inner / KothKeyboardLayout.width(true, true) >= 25;
        boolean navigation = numpad || inner / KothKeyboardLayout.width(true, false) >= 24;
        float units = KothKeyboardLayout.width(navigation, numpad);
        float unit = Math.min(42, inner / units);
        float unitH = Math.min(unit, (area.h * .52f - 44) / KothKeyboardLayout.ROWS);
        if (unitH < 16) return area.y;
        int height = Math.round(44 + unitH * KothKeyboardLayout.ROWS + 12);
        Box card = new Box(area.x, area.y, area.w, height);
        auxCard(card);
        boolean capturing = keyCapture != null && keyCapture.setting.isEmpty();
        text("Keyboard", card.x + 15, card.y + 13, 13, INK, true);
        String hint = capturing ? "Click a key to bind " + KothCatalog.displayName(keyCapture.module)
            : "Click a key to see its modules · right-click a bind to clear it";
        text(fit(hint, card.w - 260, 10, false), card.x + 92, card.y + 15, 10, capturing ? mix(accent, INK, .4f) : MUTED, false);
        // Legend.
        int lx = card.right() - 15;
        String[] legend = {"On", "Bound", "Clash", "Minecraft"};
        boolean wideLegend = card.w >= 620;
        for (int i = 0; i < (wideLegend ? 4 : 2); i++) {
            String label = legend[i];
            lx -= textWidth(label, 10, false);
            text(label, lx, card.y + 15, 10, MUTED, false);
            lx -= 14;
            Box swatch = new Box(lx, card.y + 15, 10, 10);
            switch (i) {
                case 0 -> plate(swatch, 3, mix(accent, INK, .14f), accent, 0);
                case 1 -> plate(swatch, 3, mix(base, accent, .28f), mix(base, accent, .14f), alpha(accent, .8f));
                case 2 -> plate(swatch, 3, mix(base, CLASH, .2f), mix(base, CLASH, .1f), CLASH);
                default -> plate(new Box(swatch.x + 3, swatch.y + 3, 4, 4), 2, alpha(MUTED, .8f), alpha(MUTED, .8f), 0);
            }
            lx -= 14;
        }
        int ox = card.x + 14 + Math.round((inner - unit * units) / 2);
        int oy = card.y + 40;
        Box hoverBox = null;
        List<String> hoverMods = null;
        List<String> hoverGame = List.of();
        var game = gameBinds();
        for (var key : KothKeyboardLayout.keys(navigation, numpad)) {
            Box box = new Box(ox + Math.round(key.x() * unit), oy + Math.round(key.y() * unitH),
                Math.round(key.w() * unit) - 4, Math.round(key.h() * unitH) - 4);
            var mods = binds.getOrDefault(key.code(), List.of());
            boolean bound = !mods.isEmpty();
            boolean on = bound && mods.stream().anyMatch(this::enabled);
            boolean hover = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY)) && popup == null;
            boolean picked = selectedKey == key.code();
            int top, bottom, border, ink;
            if (on) {
                paint.fadingPanel(graphics, box.x - 3, box.y - 3, box.w + 6, box.h + 6, 7, accent, 0, 70);
                top = mix(accent, INK, .16f); bottom = accent; border = mix(accent, INK, .4f); ink = base;
            } else if (bound) {
                top = mix(base, accent, hover ? .38f : .28f); bottom = mix(base, accent, .13f); border = alpha(accent, .85f); ink = INK;
            } else {
                top = mix(base, surface, hover ? .95f : .62f); bottom = mix(base, surface, .32f); border = line; ink = alpha(MUTED, .9f);
            }
            var controls = game.getOrDefault(key.code(), List.of());
            boolean clash = mods.size() > 1 || bound && !controls.isEmpty();
            if (clash) border = CLASH;
            if (picked || capturing && hover) border = INK;
            plate(box, 5, top, bottom, border);
            if (clash) plate(new Box(box.right() - 7, box.bottom() - 7, 4, 4), 2, CLASH, CLASH, 0);
            else if (!controls.isEmpty() && box.w >= 18) plate(new Box(box.right() - 7, box.bottom() - 7, 3, 3), 2,
                alpha(on ? base : MUTED, .7f), alpha(on ? base : MUTED, .7f), 0);
            fill(box.x + 3, box.bottom() - 2, box.w - 6, 1, alpha(0xFF000000, on ? .18f : .3f));
            int size = box.h >= 30 && key.label().length() <= 3 ? 11 : box.h >= 24 ? 9 : 8;
            String label = fit(key.label(), box.w - 6, size, true);
            boolean tagged = bound && box.h >= 27 && box.w >= 26;
            int ly = tagged ? box.y + 4 : box.y + (box.h - size) / 2 - 1;
            int lxKey = tagged ? box.x + 5 : box.x + (box.w - textWidth(label, size, true)) / 2;
            text(label, lxKey, ly, size, ink, on || bound);
            if (tagged) {
                String tag = fit(KothCatalog.displayName(mods.getFirst()), box.w - 8, 8, false);
                text(tag, box.x + 4, box.bottom() - 11, 8, on ? alpha(base, .85f) : mix(accent, INK, .45f), false);
            }
            if (mods.size() > 1 && box.w >= 22) {
                String more = "+" + (mods.size() - 1);
                text(more, box.right() - textWidth(more, 8, true) - 3, box.y + 3, 8, on ? base : accent, true);
            }
            keyboardHits.add(new KeyHit(box, key.code()));
            int code = key.code();
            tap(box, () -> {
                if (keyCapture != null && keyCapture.setting.isEmpty()) bindCapturedKey(code);
                else { selectedKey = selectedKey == code ? -1 : code; scroll = 0; }
            }, null);
            if (hover && (bound || !controls.isEmpty())) { hoverBox = box; hoverMods = mods; hoverGame = controls; }
        }
        if (hoverBox != null) {
            int rows = Math.min(4, hoverMods.size());
            int gameRows = Math.min(3, hoverGame.size());
            boolean clash = hoverMods.size() > 1 || rows > 0 && gameRows > 0;
            int tipW = clash ? textWidth("⚠ Shared key", 10, true) + 24 : 40;
            for (int i = 0; i < rows; i++) tipW = Math.max(tipW, textWidth(KothCatalog.displayName(hoverMods.get(i)), 11, true) + 30);
            for (int i = 0; i < gameRows; i++) tipW = Math.max(tipW, textWidth("Minecraft · " + hoverGame.get(i), 10, false) + 24);
            int header = clash ? 16 : 0;
            int tipH = header + rows * 18 + gameRows * 16 + 10;
            int tx = Math.clamp(hoverBox.x + hoverBox.w / 2 - tipW / 2, card.x + 4, card.right() - tipW - 4);
            int ty = hoverBox.y - tipH - 6;
            if (ty < card.y + 4) ty = hoverBox.bottom() + 6;
            Box tip = new Box(tx, ty, tipW, tipH);
            plate(tip, 8, alpha(mix(base, 0xFF000000, .4f), .95f), alpha(mix(base, 0xFF000000, .55f), .95f), alpha(clash ? CLASH : accent, .6f));
            if (clash) text("⚠ Shared key", tip.x + 10, tip.y + 6, 10, CLASH, true);
            for (int i = 0; i < rows; i++) {
                String name = hoverMods.get(i);
                boolean on = enabled(name);
                int ry = tip.y + header + i * 18;
                paint.fadingPanel(graphics, tip.x + 10, ry + 10, 7, 7, 4, on ? accent : alpha(MUTED, .6f), 0, 255);
                text(KothCatalog.displayName(name), tip.x + 23, ry + 6, 11, on ? mix(accent, INK, .3f) : INK, true);
            }
            for (int i = 0; i < gameRows; i++) {
                text("Minecraft · " + hoverGame.get(i), tip.x + 10, tip.y + header + rows * 18 + 6 + i * 16, 10, MUTED, false);
            }
        }
        return card.bottom() + 10;
    }

    protected void checkbox(Box box, boolean checked, Runnable action) {
        plate(box, 3, checked ? accent : base, checked ? accent : base, line);
        if (checked) text("✓", box.x + 2, box.y - 1, 14, base, true);
        tap(box, action, null);
    }

    protected int animatedPageScroll(int maximum) {
        if (!view.equals(scrollView)) {
            pageMotion.reset(scroll, frameTime);
            scrollView = view;
        }
        return pageMotion.offset(scroll, maximum, frameTime, settings.preferences.motion);
    }

    protected void drawThemes(Box area) {
        int cols = Math.max(1, (area.w + 10) / 180);
        int width = (area.w - 8 - (cols - 1) * 10) / cols;
        if (themeDescriptionWidth != width) {
            themeDescriptions.clear();
            themeDescriptionWidth = width;
        }
        var themes = new ArrayList<>(catalog.themes().entrySet());
        var rowY = new ArrayList<Integer>();
        int gridHeight = 0;
        for (int offset = 0; offset < themes.size(); offset += cols) {
            rowY.add(gridHeight);
            int description = 1;
            for (int i = offset; i < Math.min(themes.size(), offset + cols); i++) {
                description = Math.max(description, themeDescription(themes.get(i).getValue()).size());
            }
            gridHeight += 160 + description * 16;
        }
        int headingHeight = 49;
        int height = headingHeight + gridHeight + 297 + THEME_EXTRAS_HEIGHT + 10;
        int max = Math.max(0, height - area.h);
        scroll = Math.clamp(scroll, 0, max);
        scrollers.add(new Scroll(area, amount -> scroll = Math.clamp(scroll + amount, 0, max)));
        int offset = animatedPageScroll(max);
        if (offset < headingHeight) typography.heading(graphics, view, area.x, area.y - offset, 27, INK);
        int gridY = area.y + headingHeight - offset;
        int index = 0;
        for (var entry : themes) {
            var palette = entry.getValue();
            int x = area.x + (index % cols) * (width + 10);
            int row = index / cols;
            int y = gridY + rowY.get(row);
            int nextRow = row + 1 < rowY.size() ? rowY.get(row + 1) : gridHeight;
            index++;
            Box tile = new Box(x, y, width, nextRow - rowY.get(row) - 10);
            if (!tile.overlaps(area)) continue;
            boolean selected = entry.getKey().equals(settings.preferences.dashboardTheme);
            boolean hoveredTile = tile.has(mouseX, mouseY) && area.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            if (hoveredTile) hoverThemePreview(entry.getKey());
            auxCard(tile);
            float lift = (float)ease(rowHover, "theme/" + entry.getKey(), hoveredTile ? 1 : 0, 16);
            if (lift > .01f) glow(tile, 9, palette(palette, 1, accent), .22f * lift);
            if (selected) {
                glow(tile, 9, accent, .38f);
                plate(tile, 9, 0, 0, accent);
            } else if (lift > .01f) {
                paint.fadingPanel(graphics, tile.x, tile.y, tile.w, tile.h, 9, 0, alpha(palette(palette, 1, accent), .7f), Math.round(255 * lift));
            }
            int c = palette(palette, 1, accent), glow = palette(palette, 2, ambient), bg = palette(palette, 3, base);
            int sampleSurface = palette(palette, 4, surface);
            plate(new Box(x + 8, y + 8, width - 16, 104), 6, glow, bg, 0);
            Box mock = new Box(x + 17, y + 17, width - 34, 71);
            panel(mock, mix(bg, c, .16f), mix(bg, c, .36f));
            int aside = mock.w / 4;
            plate(new Box(mock.x + 2, mock.y + 2, aside, mock.h - 4), 3, mix(sampleSurface, c, .27f), bg, 0);
            fill(mock.x + aside + 8, mock.y + 10, mock.w / 3, 3, c);
            int card = Math.max(10, (mock.w - aside - 20) / 2);
            plate(new Box(mock.x + aside + 8, mock.y + 20, card, 43), 3, sampleSurface, sampleSurface, alpha(c, .25f));
            int sampleActive = mix(sampleSurface, c, .29f);
            plate(new Box(mock.x + aside + 13 + card, mock.y + 20, card, 43), 3, sampleActive, sampleActive, alpha(c, .65f));
            List<JsonElement> swatches = palette.size() > 6 ? palette.get(6).getAsJsonArray().asList()
                : List.of(palette.get(3), palette.get(4), palette.get(2), palette.get(1));
            for (int i = 0; i < swatches.size(); i++) {
                int color = color(swatches.get(i).getAsString(), c);
                plate(new Box(x + 18 + i * 17, y + 93, 12, 12), 6, color, color, 0x46FFFFFF);
            }
            text(palette.getFirst().getAsString(), x + 9, y + 119, 11, INK, true);
            if (entry.getKey().startsWith("sig_")) {
                // KOTH Signature colourways carry a small crown badge on their preview.
                String badge = "♛ SIGNATURE";
                int bw = textWidth(badge, 8, true) + 10;
                Box chip = new Box(x + width - 14 - bw, y + 14, bw, 13);
                plate(chip, 6, alpha(c, .22f), alpha(c, .22f), alpha(c, .75f));
                text(badge, chip.x + 5, chip.y + 3, 8, mix(c, INK, .45f), true);
            }
            if (selected) right("✓", tile.right() - 9, y + 119, 11, accent);
            else if (entry.getKey().equals(previewedTheme())) right("◉ Preview", tile.right() - 9, y + 120, 9, mix(c, INK, .3f));
            int labelY = y + 136;
            for (String description : themeDescription(palette)) {
                text(description, x + 9, labelY, 11, MUTED, false);
                labelY += 16;
            }
            tap(tile, () -> chooseDashboardTheme(entry.getKey(), c), null);
        }
        Box editor = new Box(area.x, gridY + gridHeight + 2, area.w - 8, 290);
        if (editor.overlaps(area)) drawThemeEditor(editor);
        Box extras = new Box(area.x, editor.bottom() + 10, area.w - 8, THEME_EXTRAS_HEIGHT);
        if (extras.overlaps(area)) drawThemeExtras(extras);
        scrollBar(area, offset, max, height);
    }

    /** Switches the Dashboard to a theme (theme cards and ">theme" in Ctrl+K). */
    protected void chooseDashboardTheme(String key, int accentColor) {
        themeChanged = System.nanoTime();
        settings.preferences.dashboardTheme = key;
        settings.preferences.dashboardAccent = accentColor;
        settings.preferences.customAccent = 0;
        // Red themes come alive: they switch the accent animation on unless you already picked one.
        String animated = ANIMATED_THEMES.get(key);
        if (animated != null && dev.koth.config.KothAdaptiveAccent.animation(settings.preferences).equals("Off"))
            settings.preferences.accentAnimation = animated;
        settings.save();
    }

    protected static final int THEME_EXTRAS_HEIGHT = 354 + 344;
    /** Themes that turn on an accent animation when picked. */
    private static final Map<String, String> ANIMATED_THEMES = Map.of("koth_red", "Color Shift", "ruby_pulse", "Pulse",
        "red_ember", "Color Shift", "bloodmoon", "Color Shift", "crimson", "Color Shift");
    private static final List<String> GRADIENT_DIRECTIONS = List.of("Vertical", "Horizontal", "Diagonal", "Reverse diagonal");
    private static final List<String> NAV_SIDES = List.of("Left", "Right", "Top");

    /** Custom four-colour palette, gradient window background and where the navigation sits. */
    protected void drawThemeExtras(Box box) {
        auxCard(box);
        var prefs = settings.preferences;
        int x = box.x + 14, right = box.right() - 14, y = box.y + 14;
        boolean custom = CUSTOM_THEME.equals(prefs.dashboardTheme);
        text("Custom palette", x, y, 13, INK, true);
        text("Pick a colour for each area, like the preset themes, then use it.", x, y + 18, 11, MUTED, false);
        Box use = new Box(right - 132, y - 2, 132, 28);
        // One-click harmony: build a balanced background, surface and glow from just the accent colour.
        Box harmony = new Box(use.x - 128, y - 2, 120, 28);
        button(harmony, "✦ Harmonize", false, () -> {
            int[] colours = dev.koth.ui.theme.KothThemeEngine.harmony(customColor(0));
            var palette = new ArrayList<Integer>();
            for (int colour : colours) palette.add(colour | 0xFF000000);
            prefs.customPalette = palette;
            prefs.dashboardTheme = CUSTOM_THEME;
            prefs.dashboardAccent = customColor(0);
            prefs.customAccent = 0;
            themeChanged = System.nanoTime();
            settings.save();
            settings.notices.add("harmony", "Palette harmonized from your accent", true);
        });
        button(use, custom ? "✓ Using custom" : "Use custom palette", custom, () -> {
            prefs.dashboardTheme = CUSTOM_THEME;
            prefs.dashboardAccent = customColor(0);
            prefs.customAccent = 0;
            themeChanged = System.nanoTime();
            settings.save();
        });
        int gap = 8, cellW = (right - x - gap * 3) / 4;
        int fieldY = y + 58;
        for (int i = 0; i < 4; i++) {
            int role = i;
            int cx = x + i * (cellW + gap);
            text(PALETTE_ROLES.get(i), cx, fieldY - 16, 10, MUTED, false);
            colorField(new Box(cx, fieldY, cellW, 32), "Custom " + PALETTE_ROLES.get(i), customColor(i), value -> {
                setCustomColor(role, color(value.getAsString(), customColor(role)));
                if (CUSTOM_THEME.equals(prefs.dashboardTheme)) {
                    prefs.dashboardAccent = customColor(0);
                    themeChanged = System.nanoTime();
                }
                settings.save();
            });
        }
        y = fieldY + 46;
        fill(x, y, right - x, 1, line);
        y += 14;
        text("Gradient background", x, y + 3, 13, INK, false);
        text("Paints the window with two colours instead of flat black", x, y + 20, 11, MUTED, false);
        checkbox(new Box(right - 16, y + 3, 16, 16), prefs.gradientWindow, () -> {
            prefs.gradientWindow = !prefs.gradientWindow;
            themeChanged = System.nanoTime();
            settings.save();
        });
        y += 42;
        int startColor = prefs.gradientStart != 0 ? prefs.gradientStart : mix(ambient, accent, .35f);
        int endColor = prefs.gradientEnd != 0 ? prefs.gradientEnd : base;
        int third = (right - x - gap * 3 - 96) / 3;
        Box direction = new Box(x, y, third, 32);
        button(direction, prefs.gradientDirection + "  ⌄", false, () -> showPopup(direction, prefs.gradientDirection, GRADIENT_DIRECTIONS, next -> {
            prefs.gradientDirection = next;
            settings.save();
        }));
        colorField(new Box(x + third + gap, y, third, 32), "Gradient start", startColor | 0xFF000000, value -> {
            prefs.gradientStart = color(value.getAsString(), startColor) | 0xFF000000;
            settings.save();
        });
        colorField(new Box(x + (third + gap) * 2, y, third, 32), "Gradient end", endColor | 0xFF000000, value -> {
            prefs.gradientEnd = color(value.getAsString(), endColor) | 0xFF000000;
            settings.save();
        });
        button(new Box(right - 96, y, 96, 32), "Follow theme", prefs.gradientStart == 0 && prefs.gradientEnd == 0, () -> {
            prefs.gradientStart = 0;
            prefs.gradientEnd = 0;
            settings.save();
        });
        y += 46;
        fill(x, y, right - x, 1, line);
        y += 14;
        text("Navigation", x, y + 3, 13, INK, false);
        text("Sidebar on the left or right, or a bar across the top", x, y + 20, 11, MUTED, false);
        int sx = right;
        for (int i = NAV_SIDES.size() - 1; i >= 0; i--) {
            String side = NAV_SIDES.get(i);
            int bw = textWidth(side, 11, false) + 26;
            sx -= bw;
            button(new Box(sx, y, bw, 28), side, side.equals(prefs.sidebarSide), () -> {
                prefs.sidebarSide = side;
                themeChanged = System.nanoTime();
                settings.save();
            });
            sx -= 5;
        }
        y += 46;
        fill(x, y, right - x, 1, line);
        y += 14;
        // Accent animation: the accent keeps moving (Color Shift, Pulse, Rainbow) everywhere it is used.
        text("Accent animation", x, y + 3, 13, INK, false);
        text("Keeps the accent alive: red themes turn it on by themselves", x, y + 20, 11, MUTED, false);
        String animation = dev.koth.config.KothAdaptiveAccent.animation(prefs);
        int speedW = Math.min(150, (right - x) / 4);
        Box animationBox = new Box(right - speedW - 128, y, 120, 28);
        button(animationBox, animation + "  ⌄", !animation.equals("Off"), () ->
            showPopup(animationBox, dev.koth.config.KothAdaptiveAccent.ANIMATIONS, next -> {
                prefs.accentAnimation = next;
                themeChanged = System.nanoTime();
                settings.save();
            }));
        numberSlider("accent-animation-speed", new Box(right - speedW, y + 3, speedW, 22), prefs.accentAnimationSpeed, .2, 3, .1,
            next -> { prefs.accentAnimationSpeed = next.floatValue(); settings.save(); });
        y += 46;
        fill(x, y, right - x, 1, line);
        y += 14;
        // One click to a calm interface, or back to every effect.
        text("Look", x, y + 3, 13, INK, false);
        text("Clean turns off the busy effects; Fancy brings them back", x, y + 20, 11, MUTED, false);
        button(new Box(right - 170, y, 80, 28), "Clean", false, () -> { cleanLook(true); themeChanged = System.nanoTime(); settings.save(); });
        button(new Box(right - 84, y, 84, 28), "Fancy", false, () -> { cleanLook(false); themeChanged = System.nanoTime(); settings.save(); });
        y += 46;
        drawThemeEngineRows(x, right, y);
    }

    /** Theme engine settings: how themes change, the surface material, hover preview and morph speed. */
    private void drawThemeEngineRows(int x, int right, int y) {
        var prefs = settings.preferences;
        fill(x, y, right - x, 1, line);
        y += 14;
        text("Theme change", x, y + 3, 13, INK, false);
        text("How every colour moves to the new theme", x, y + 20, 11, MUTED, false);
        int bx = right;
        var transitions = dev.koth.ui.theme.KothThemeEngine.TRANSITIONS;
        String current = dev.koth.ui.theme.KothThemeEngine.transition(prefs);
        for (int i = transitions.size() - 1; i >= 0; i--) {
            String option = transitions.get(i);
            int bw = textWidth(option, 11, false) + 24;
            bx -= bw;
            button(new Box(bx, y, bw, 28), option, option.equals(current), () -> {
                prefs.themeTransition = option;
                themeChanged = System.nanoTime();
                settings.save();
            });
            bx -= 5;
        }
        y += 46;
        fill(x, y, right - x, 1, line);
        y += 14;
        String material = dev.koth.ui.theme.KothThemeEngine.material(prefs);
        text("Surface material", x, y + 3, 13, INK, false);
        text(dev.koth.ui.theme.KothThemeEngine.materialHint(material), x, y + 20, 11, MUTED, false);
        bx = right;
        var materials = dev.koth.ui.theme.KothThemeEngine.MATERIALS;
        for (int i = materials.size() - 1; i >= 0; i--) {
            String option = materials.get(i);
            String shortName = option.equals(dev.koth.ui.theme.KothThemeEngine.OLED) ? "OLED" : option.substring(0, option.indexOf(' '));
            int bw = textWidth(shortName, 11, false) + 22;
            bx -= bw;
            button(new Box(bx, y, bw, 28), shortName, option.equals(material), () -> {
                prefs.themeMaterial = option;
                themeChanged = System.nanoTime();
                settings.save();
            });
            bx -= 5;
        }
        y += 46;
        fill(x, y, right - x, 1, line);
        y += 14;
        text("Hover to preview", x, y + 3, 13, INK, false);
        text("Resting on a theme card shows it across the whole GUI", x, y + 20, 11, MUTED, false);
        checkbox(new Box(right - 16, y + 3, 16, 16), prefs.themeHoverPreview, () -> {
            prefs.themeHoverPreview = !prefs.themeHoverPreview;
            settings.save();
        });
        y += 46;
        fill(x, y, right - x, 1, line);
        y += 14;
        text("Morph length", x, y + 3, 13, INK, false);
        text(prefs.themeMorphMs + " ms  ·  shorter feels snappier, longer feels silkier", x, y + 20, 11, MUTED, false);
        int sliderW = Math.min(180, (right - x) / 3);
        numberSlider("theme-morph-ms", new Box(right - sliderW, y + 3, sliderW, 22), prefs.themeMorphMs, 160, 900, 20,
            next -> { prefs.themeMorphMs = next.intValue(); settings.save(); });
        y += 46;
        fill(x, y, right - x, 1, line);
        y += 14;
        text("Interface font", x, y + 3, 13, INK, false);
        text("Menus, HUD and notices · titles keep Inter", x, y + 20, 11, MUTED, false);
        int fx = right;
        var families = KothTypography.FAMILIES;
        for (int i = families.size() - 1; i >= 0; i--) {
            String family = families.get(i);
            int bw = textWidth(family, 11, false) + 26;
            fx -= bw;
            button(new Box(fx, y, bw, 28), family, family.equals(prefs.uiFont), () -> {
                prefs.uiFont = family;
                settings.save();
                KothUiSounds.click();
            });
            fx -= 5;
        }
    }

    /** Clean: no particles, waves, shimmer, tilt or breathing; quieter glow and compact rows. Fancy restores the defaults. */
    private void cleanLook(boolean clean) {
        var prefs = settings.preferences;
        prefs.dropdownParticles = !clean;
        prefs.dropdownAccentWave = !clean;
        prefs.dropdownDragTilt = !clean;
        prefs.breathingAccent = !clean;
        prefs.gradientShift = !clean;
        prefs.panelWaveStyle = clean ? "Off" : "Aurora";
        prefs.borderGlow = clean ? 18 : 42;
        prefs.dropdownCompact = clean;
        prefs.compactDashboard = clean;
        prefs.dropdownShowModes = true;
        settings.notices.add("look", clean ? "Clean look on" : "Fancy look on", true);
    }

    private void setCustomColor(int role, int argb) {
        var prefs = settings.preferences;
        var palette = new ArrayList<Integer>();
        for (int i = 0; i < 4; i++) palette.add(customColor(i));
        palette.set(role, argb | 0xFF000000);
        prefs.customPalette = palette;
    }

    protected List<String> themeDescription(List<JsonElement> palette) {
        return themeDescriptions.computeIfAbsent(palette.get(5).getAsString(), value -> wrap(value, themeDescriptionWidth - 20));
    }

    protected void drawThemeEditor(Box box) {
        auxCard(box);
        var prefs = settings.preferences;
        int x = box.x + 14;
        int right = box.right() - 14;
        int y = box.y + 14;
        text("Custom accent", x, y + 6, 13, INK, false);
        String hex = String.format(Locale.ROOT, "#%06X", accent & 0xFFFFFF);
        Box swatch = new Box(right - 95, y + 3, 22, 22);
        panel(swatch, accent, line);
        field(new Box(right - 68, y, 68, 27), hex, "#RRGGBB", value -> {
            if (value.matches("#[0-9a-fA-F]{6}")) prefs.customAccent = color(value, accent);
        }, () -> edit = null);
        text("Glass opacity", x, y + 41, 13, INK, false);
        text(prefs.glassOpacity + "%", x + 89, y + 41, 13, accent, false);
        int sliderWidth = Math.min(185, box.w - 161);
        numberSlider("theme-opacity", new Box(right - sliderWidth, y + 36, sliderWidth, 22), prefs.glassOpacity, 20, 90, 1,
            next -> prefs.glassOpacity = next.intValue());
        text("Translucent interface", x, y + 77, 13, INK, false);
        checkbox(new Box(right - 16, y + 77, 16, 16), prefs.translucent, () -> prefs.translucent = !prefs.translucent);
        text("Frosted blur", x, y + 111, 13, INK, false);
        checkbox(new Box(right - 16, y + 111, 16, 16), prefs.frosted, () -> prefs.frosted = !prefs.frosted);
        text("Ambient background", x, y + 145, 13, INK, false);
        checkbox(new Box(right - 16, y + 145, 16, 16), prefs.ambient, () -> prefs.ambient = !prefs.ambient);
        text("Switch style", x, y + 180, 13, INK, false);
        Box style = new Box(right - 87, y + 173, 87, 29);
        button(style, (prefs.classicSwitch ? "Classic" : "Modern") + "  ⌄", false, () ->
            showPopup(style, List.of("Modern", "Classic"), next -> prefs.classicSwitch = next.equals("Classic")));
        // Adaptive accent: the accent follows the album art of the song playing, or the menu wallpaper.
        text("Adaptive accent", x, y + 215, 13, INK, false);
        String adaptive = dev.koth.config.KothAdaptiveAccent.mode(prefs);
        Box adaptiveBox = new Box(right - 112, y + 208, 112, 29);
        button(adaptiveBox, adaptive + "  ⌄", false, () ->
            showPopup(adaptiveBox, dev.koth.config.KothAdaptiveAccent.MODES, next -> {
                prefs.adaptiveAccent = next;
                themeChanged = System.nanoTime();
                settings.save();
            }));
        y += 35;
        button(new Box(x, y + 211, 82, 26), "Reset theme", false, () -> {
            prefs.customAccent = 0;
            prefs.glassOpacity = 58;
            prefs.translucent = true;
            prefs.frosted = true;
            prefs.ambient = true;
            prefs.classicSwitch = false;
            prefs.adaptiveAccent = dev.koth.config.KothAdaptiveAccent.OFF;
            themeChanged = System.nanoTime();
        });
        // Theme codes: the whole look (theme, accent, glass and switches) through the clipboard.
        button(new Box(x + 90, y + 211, 124, 26), "Copy theme code", false, () -> {
            client.keyboard.setClipboard(dev.koth.config.KothShareCodes.theme(prefs));
            settings.notices.add("theme-code", "Theme code copied to the clipboard", true);
        });
        button(new Box(x + 222, y + 211, 124, 26), "Paste theme code", false, () -> {
            String code = client.keyboard.getClipboard();
            String before = dev.koth.config.KothShareCodes.theme(prefs);
            java.util.function.Predicate<String> known = id -> catalog.themes().containsKey(id);
            if (!dev.koth.config.KothShareCodes.applyTheme(prefs, code, known)) {
                settings.notices.add("theme-code", "No theme code on the clipboard", false);
                return;
            }
            themeChanged = System.nanoTime();
            settings.save();
            remember("Theme code", "", "theme-code", () -> { dev.koth.config.KothShareCodes.applyTheme(prefs, before, id -> true); themeChanged = System.nanoTime(); },
                () -> { dev.koth.config.KothShareCodes.applyTheme(prefs, code, known); themeChanged = System.nanoTime(); });
            settings.notices.add("theme-code", "Theme applied · Ctrl+Z undoes it", true);
        });
    }

    protected void drawList(Box content, boolean profiles) {
        List<String> names = profiles ? List.copyOf(settings.preferences.profiles.keySet()) : KothRuntimeModules.friends();
        int height = (names.isEmpty() ? 93 : 62 + names.size() * 41 + 14) + (profiles ? 69 : 0);
        int max = Math.max(0, height - content.h);
        scroll = Math.clamp(scroll, 0, max);
        scrollers.add(new Scroll(content, amount -> scroll = Math.clamp(scroll + amount, 0, max)));
        Box outer = hitClip;
        clip(content);
        int offset = animatedPageScroll(max);
        int top = content.y - offset;
        int width = content.w;
        int visibleTop = Math.max(top, content.y - 9);
        int visibleBottom = Math.min(top + height, content.bottom() + 9);
        auxCard(new Box(content.x, visibleTop, width, visibleBottom - visibleTop));
        int actionWidth = profiles ? 116 : 71;
        Box name = new Box(content.x + 14, top + 14, width - 36 - actionWidth, 33);
        field(name, formText, profiles ? "Config name" : "Player name", value -> {
            if (value.length() <= 32) formText = value;
        }, () -> addName(profiles));
        button(new Box(name.right() + 8, name.y, actionWidth, 33),
            profiles ? "Save current setup" : "Add friend", false, () -> addName(profiles));
        if (profiles) {
            button(new Box(content.x + 14, top + 55, 100, 28), "Import JSON", false, () -> configTransfer(null, false));
            button(new Box(content.x + 122, top + 55, 124, 28), "Export current", false, () -> configTransfer(null, true));
            text(fit(configFeedback, width - 28, 11, false), content.x + 14, top + 94, 11, MUTED, false);
        }
        int y = top + (profiles ? 124 : 55);
        for (String item : names) {
            if (y + 41 > content.y && y < content.bottom()) {
                text(fit(item, width - (profiles ? 224 : 152), 13, true), content.x + 14, y + 10, 13, INK, true);
                button(new Box(content.right() - 71, y + 5, 57, 26), profiles ? "Delete" : "Remove", false, () -> {
                    if (profiles) { settings.preferences.profiles.remove(item); settings.save(); configFeedback = "Deleted " + item; }
                    else KothRuntimeModules.setFriend(item, false);
                });
                if (profiles) {
                    button(new Box(content.right() - 198, y + 5, 59, 26), "Export", false, () -> configTransfer(item, true));
                    button(new Box(content.right() - 131, y + 5, 52, 26), "Apply", false, () -> {
                        try { configFeedback = settings.loadConfig(item) ? "Loaded " + item : "Could not load " + item + ", rolled back"; }
                        catch (java.io.IOException failure) { configFeedback = failure.getMessage(); }
                    });
                }
                fill(content.x + 14, y + 36, width - 28, 1, line);
            }
            y += 41;
        }
        if (names.isEmpty()) text(profiles ? "No saved configs yet." : "No friends added yet.", content.x + 14, y + 5, 13, MUTED, false);
        unclip();
        hitClip = outer;
        scrollBar(content, offset, max, height);
    }

    protected void addName(boolean profiles) {
        String name = formText.trim();
        if (name.isEmpty() || name.length() > 32) return;
        if (profiles) {
            var previous = settings.preferences.profiles.put(name, settings.snapshot());
            try { settings.saveChecked(); configFeedback = "Saved " + name; }
            catch (java.io.IOException failure) {
                if (previous == null) settings.preferences.profiles.remove(name);
                else settings.preferences.profiles.put(name, previous);
                configFeedback = "Could not save config: " + failure.getMessage();
                return;
            }
        }
        else KothRuntimeModules.setFriend(name, true);
        formText = "";
        edit = null;
    }

    protected void configTransfer(String name, boolean exporting) {
        try {
            var file = KothConfigDialogs.choose(exporting, name == null ? "Current setup" : name);
            if (file == null) return;
            if (exporting) {
                settings.exportConfig(name, file);
                configNotice("Config Exported", file.getFileName().toString(), true);
            } else {
                String imported = settings.importConfig(file);
                configNotice("Config Imported", imported + " · click Load to apply it", true);
            }
        } catch (java.io.IOException | RuntimeException | LinkageError error) {
            String message = error.getMessage() == null ? "Unknown error" : error.getMessage();
            configNotice(exporting ? "Export Failed" : "Import Failed", message.startsWith("Invalid config") ? "Config failed validation" : message, false);
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Config transfer failed", error);
        }
    }

    // ---- Configs: the engine's local config browser ---------------------------------------------------------

    protected String configSearch = "", configNewName = "", configRenameText = "";
    protected boolean configNaming;
    protected String configRenaming, configDeleteArmed, configUpdating;
    private static boolean minesChecked;
    protected long configDeleteArmedAt;

    /** engine-style toast: a title and a line, green for success and red for a failure. */
    protected void configNotice(String title, String message, boolean ok) {
        settings.notices.add("config:" + title, title + (message == null || message.isEmpty() ? "" : " · " + message), ok);
        configFeedback = title + (message == null || message.isEmpty() ? "" : ": " + message);
    }

    protected static String savedAgo(Long time) {
        if (time == null || time <= 0) return "saved earlier";
        long seconds = Math.max(0, (System.currentTimeMillis() - time) / 1000);
        if (seconds < 60) return "saved just now";
        if (seconds < 3600) return "saved " + seconds / 60 + "m ago";
        if (seconds < 86400) return "saved " + seconds / 3600 + "h ago";
        return "saved " + seconds / 86400 + "d ago";
    }

    protected void drawConfigs(Box content) {
        var prefs = settings.preferences;
        String query = configSearch.toLowerCase(Locale.ROOT).strip();
        List<String> all = List.copyOf(prefs.profiles.keySet());
        List<String> names = all.stream().filter(name -> name.toLowerCase(Locale.ROOT).contains(query)).toList();
        if (configDeleteArmed != null && System.currentTimeMillis() - configDeleteArmedAt > 3000) configDeleteArmed = null;
        String loaded = prefs.loadedConfig != null && prefs.profiles.containsKey(prefs.loadedConfig) ? prefs.loadedConfig : null;
        int width = content.w;

        // Subtitle beside the page title.
        text("Save, switch and share your whole setup", content.x + 128, content.y - 40, 11, MUTED, false);

        // Toolbar: search on the left, actions on the right (primary action in the accent).
        Box search = new Box(content.x, content.y, Math.max(150, width - 492), 34);
        field(search, configSearch, "Search configs...", value -> { if (value.length() <= 32) { configSearch = value; scroll = 0; } }, () -> edit = null);
        int x = content.right() - 396;
        // Rolling backups of the settings file: restoring one adds its configs next to yours.
        Box backups = new Box(x - 88, content.y, 80, 34);
        button(backups, "Backups", false, () -> {
            var list = dev.koth.config.KothSafeMode.backups();
            if (list.isEmpty()) { configNotice("No backups yet", "One is kept every 10 minutes while you change settings", false); return; }
            var labels = list.stream().map(dev.koth.config.KothSafeMode.Backup::label).toList();
            showPopup(backups, labels, chosen -> {
                var backup = list.get(labels.indexOf(chosen));
                try {
                    int count = dev.koth.config.KothSafeMode.restore(settings, backup);
                    configNotice("Backup restored", count + (count == 1 ? " config" : " configs") + " from " + backup.label() + " added", true);
                } catch (java.io.IOException failure) { configNotice("Restore failed", failure.getMessage(), false); }
            });
        });
        button(new Box(x, content.y, 118, 34), "Import from file", false, () -> configTransfer(null, false));
        button(new Box(x + 126, content.y, 146, 34), "Export loaded config", false, () -> {
            if (loaded == null) configNotice("Export Failed", "Load a local config first", false);
            else configTransfer(loaded, true);
        });
        button(new Box(x + 280, content.y, 116, 34), configNaming ? "Close" : "+  New config", true, () -> {
            configNaming = !configNaming;
            configNewName = "";
            configRenaming = null;
            edit = null;
        });

        // Status strip: the active config on the left, autosave on the right.
        Box strip = new Box(content.x, content.y + 44, width, 62);
        auxCard(strip);
        if (loaded != null) {
            hGradient(strip.x + 3, strip.y + 4, strip.w * 2 / 5, strip.h - 8, alpha(accent, .17f), alpha(accent, 0f));
            plate(new Box(strip.x + 1, strip.y + 12, 3, strip.h - 24), 1, mix(accent, 0xFFFFFFFF, .2f), accent, 0);
        }
        text("ACTIVE CONFIG", strip.x + 20, strip.y + 13, 9, loaded == null ? MUTED : mix(accent, INK, .3f), true);
        String activeName = fit(loaded == null ? "None loaded" : loaded, width / 3, 15, true);
        text(activeName, strip.x + 20, strip.y + 29, 15, loaded == null ? MUTED : INK, true);
        if (loaded != null) {
            int chipX = strip.x + 20 + textWidth(activeName, 15, true) + 12;
            int count = settings.enabledModules(loaded);
            chipX = statChip(count + (count == 1 ? " module" : " modules"), chipX, strip.y + 29, accent);
            statChip(savedAgo(prefs.configSaved.get(loaded)), chipX, strip.y + 29, MUTED);
        } else text("Load one below, or press New config to save your setup", strip.x + 20 + textWidth(activeName, 15, true) + 12, strip.y + 33, 10, MUTED, false);
        int autoX = strip.right() - 250;
        text("Autosave", autoX, strip.y + 15, 12, INK, true);
        text(prefs.configAutosave ? (loaded == null ? "Waiting for a loaded config" : "Changes save into " + fit(loaded, 110, 10, false))
            : "Off · use Save to keep changes", autoX, strip.y + 33, 10, MUTED, false);
        switchControl(new Box(strip.right() - 54, strip.y + 22, 38, 18), prefs.configAutosave, () -> {
            prefs.configAutosave = !prefs.configAutosave;
            settings.save();
            configNotice(prefs.configAutosave ? "Autosave is on" : "Autosave is off", "", true);
        });

        int listTop = strip.bottom() + 12;
        if (configNaming) {
            Box row = new Box(content.x, listTop, width, 50);
            auxCard(row);
            plate(new Box(row.x + 1, row.y + 10, 3, row.h - 20), 1, accent, accent, 0);
            Box name = new Box(row.x + 14, row.y + 9, width - 212, 32);
            field("Configs/new", name, configNewName, "Name this config...", value -> { if (value.length() <= 32) configNewName = value; },
                this::createConfigFromInput, true);
            button(new Box(name.right() + 8, row.y + 9, 88, 32), "Save setup", true, this::createConfigFromInput);
            button(new Box(name.right() + 102, row.y + 9, 82, 32), "Cancel", false, () -> { configNaming = false; edit = null; });
            listTop += 60;
        }
        // Tabs: your local configs, or the Community hub.
        // Once per session, list your uploads so shared configs show their Update button here.
        if (!minesChecked && KothCommunityConfigs.configured(settings)) {
            minesChecked = true;
            KothCommunityConfigs.refreshMine(settings);
        }
        int uploads = KothCommunityConfigs.myListings().size();
        String[] tabs = {"Your configs  " + all.size(), "Community", uploads > 0 ? "My uploads  " + uploads : "My uploads"};
        segmented(new Box(content.x, listTop - 6, 426, 32), "configs-tab", tabs, !communityTab ? 0 : communityMine ? 2 : 1, index -> {
            if (index == 0) { communityTab = false; scroll = 0; edit = null; }
            else if (index == 1 && (!communityTab || communityMine)) { communityTab = true; communityMine = false; scroll = 0; edit = null; communityRefresh(1); }
            else if (index == 2 && (!communityTab || !communityMine)) { communityTab = true; communityMine = true; scroll = 0; edit = null; KothCommunityConfigs.refreshMine(settings); }
        });
        if (communityTab) { drawCommunity(new Box(content.x, listTop + 36, width, Math.max(0, content.bottom() - listTop - 36))); return; }
        right(names.size() == all.size() ? all.size() + (all.size() == 1 ? " config" : " configs") : "Showing " + names.size() + " of " + all.size(),
            content.right() - 4, listTop + 4, 10, MUTED);
        listTop += 36;

        Box list = new Box(content.x, listTop, width, Math.max(0, content.bottom() - listTop));
        int rowHeight = 66, gap = 8;
        int height = names.isEmpty() ? 120 : names.size() * (rowHeight + gap);
        int max = Math.max(0, height - list.h);
        scroll = Math.clamp(scroll, 0, max);
        scrollers.add(new Scroll(list, amount -> scroll = Math.clamp(scroll + amount, 0, max)));
        Box outer = hitClip;
        clip(list);
        int offset = animatedPageScroll(max);
        int y = list.y - offset;
        if (names.isEmpty()) {
            Box empty = new Box(list.x, y, width, 110);
            auxCard(empty);
            boolean none = all.isEmpty();
            plate(new Box(empty.x + width / 2 - 18, empty.y + 16, 36, 36), 10, alpha(accent, .18f), alpha(accent, .18f), alpha(accent, .45f));
            text(none ? "+" : "?", empty.x + width / 2 - textWidth(none ? "+" : "?", 18, true) / 2, empty.y + 24, 18, accent, true);
            String title = none ? "No saved configs" : "No configs match";
            String hint = none ? "Use New config to snapshot your current setup." : "Try a different name.";
            text(title, empty.x + (width - textWidth(title, 13, true)) / 2, empty.y + 62, 13, INK, true);
            text(hint, empty.x + (width - textWidth(hint, 11, false)) / 2, empty.y + 84, 11, MUTED, false);
        }
        for (String item : names) {
            if (y + rowHeight > list.y && y < list.bottom()) drawConfigRow(new Box(list.x, y, width - 8, rowHeight), item, item.equals(loaded));
            y += rowHeight + gap;
        }
        unclip();
        hitClip = outer;
        scrollBar(list, offset, max, height);
    }

    protected void drawConfigRow(Box row, String item, boolean isLoaded) {
        boolean hover = row.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float)ease(rowHover, "config:" + item, hover ? 1 : 0, 16);
        auxCard(row);
        if (lift > .01f) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 9, 0x10FFFFFF, alpha(accent, .35f), Math.round(255 * lift));
        if (isLoaded) {
            paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 9, alpha(accent, .07f), alpha(accent, .55f), 255);
            plate(new Box(row.x + 1, row.y + 12, 3, row.h - 24), 1, accent, accent, 0);
        }

        boolean renaming = item.equals(configRenaming);
        var published = KothCommunityConfigs.publishedFrom(item);
        int actionsWidth = renaming ? 314 : (isLoaded ? 470 : 392) + (published.isEmpty() ? 0 : 78);
        int textX = row.x + 22;
        if (renaming) {
            Box field = new Box(textX, row.y + 17, row.w - actionsWidth - (textX - row.x) - 24, 32);
            field("Configs/rename", field, configRenameText, "New name...", value -> { if (value.length() <= 32) configRenameText = value; },
                () -> renameConfigFromInput(item), true);
        } else {
            int room = row.w - actionsWidth - (textX - row.x) - 90;
            String shown = fit(item, room, 14, true);
            text(shown, textX, row.y + 15, 14, INK, true);
            if (isLoaded) {
                Box badge = new Box(textX + textWidth(shown, 14, true) + 10, row.y + 14, textWidth("LOADED", 9, true) + 16, 18);
                plate(badge, 9, alpha(accent, .24f), alpha(accent, .24f), alpha(accent, .6f));
                text("LOADED", badge.x + 8, badge.y + 5, 9, accent, true);
            }
            int enabled = settings.enabledModules(item);
            var profile = settings.preferences.profiles.get(item);
            String theme = profile == null || profile.theme() == null || profile.theme().isEmpty() ? ""
                : "  ·  " + profile.theme().substring(0, 1).toUpperCase(Locale.ROOT) + profile.theme().substring(1) + " theme";
            var linked = dev.koth.config.KothAutoConfig.servers(settings, item);
            String auto = linked.isEmpty() ? "" : "  ·  Auto on " + dev.koth.config.KothAutoConfig.place(linked.getFirst())
                + (linked.size() > 1 ? " +" + (linked.size() - 1) : "");
            String shared = "";
            if (!published.isEmpty()) {
                var newest = published.stream().max(java.util.Comparator.comparingLong(entry -> Math.max(entry.updatedAt(), entry.createdAt()))).orElseThrow();
                shared = "  ·  Shared v" + newest.version() + ", " + (newest.updatedAt() > newest.createdAt() + 60_000 ? "updated " + ago(newest.updatedAt())
                    : "published " + ago(newest.createdAt())) + (published.size() > 1 ? " (" + published.size() + " uploads)" : "");
            }
            text(fit(enabled + (enabled == 1 ? " module" : " modules") + "  ·  " + savedAgo(settings.preferences.configSaved.get(item)) + shared + theme + auto,
                room + 80, 11, false), textX, row.y + 39, 11, MUTED, false);
        }

        int bx = row.right() - actionsWidth - 14, by = row.y + 18;
        if (renaming) {
            button(new Box(bx + 158, by, 74, 30), "Confirm", true, () -> renameConfigFromInput(item));
            button(new Box(bx + 238, by, 76, 30), "Cancel", false, () -> { configRenaming = null; edit = null; });
            return;
        }
        // Auto-Config: link the server you are on, so joining it loads this config.
        boolean linkedHere = dev.koth.config.KothAutoConfig.linkedHere(settings, item);
        button(new Box(bx, by, 72, 30), linkedHere ? "Unlink" : "Link", linkedHere, () ->
            configNotice("Auto-Config", dev.koth.config.KothAutoConfig.toggle(settings, item),
                !dev.koth.config.KothAutoConfig.current().isEmpty()));
        bx += 78;
        button(new Box(bx, by, 72, 30), "Share", false, () -> openPublish(item));
        bx += 78;
        if (!published.isEmpty()) {
            // Pushes this config to every upload that came from it, so everyone with the code gets the new setup.
            boolean busy = item.equals(configUpdating);
            button(new Box(bx, by, 72, 30), busy ? "..." : "Update", true, () -> updatePublished(item, isLoaded));
            bx += 78;
        }
        if (isLoaded) {
            button(new Box(bx, by, 72, 30), "Save", false, () -> {
                try { settings.overwriteConfig(item); configNotice("Config Saved", item + " saved", true); }
                catch (java.io.IOException failure) { configNotice("Save failed", failure.getMessage(), false); }
            });
            bx += 78;
        }
        // The loaded config can be loaded again: it puts back what was saved after you changed modules.
        button(new Box(bx, by, 72, 30), "Load", !isLoaded, () -> loadConfigRow(item));
        button(new Box(bx + 78, by, 72, 30), "Rename", false, () -> {
            configRenaming = item;
            configRenameText = item;
            configNaming = false;
            edit = null;
        });
        boolean armed = item.equals(configDeleteArmed);
        Box delete = new Box(bx + 156, by, 80, 30);
        if (armed) {
            plate(delete, 7, 0xFF5A1E28, 0xFF4A1820, 0xFFF88995);
            text("Confirm", delete.x + (delete.w - textWidth("Confirm", 11, true)) / 2, delete.y + 9, 11, 0xFFFFD6DC, true);
            tap(delete, () -> {
                try { settings.deleteConfig(item); configNotice("Config Deleted", item + " deleted", true); }
                catch (java.io.IOException failure) { configNotice("Delete Failed", failure.getMessage(), false); }
                configDeleteArmed = null;
            }, null);
            String hint = "Click again to delete";
            text(hint, delete.right() - textWidth(hint, 10, false), row.y + 51, 10, 0xFFF88995, false);
        } else {
            button(delete, "Delete", false, () -> { configDeleteArmed = item; configDeleteArmedAt = System.currentTimeMillis(); });
        }
    }

    private void loadConfigRow(String item) {
        try {
            if (!settings.loadConfig(item)) { configNotice("Apply Failed", "Rolled back safely", false); return; }
            var problems = settings.lastApplyProblems;
            if (problems.isEmpty()) configNotice("Config Applied", item, true);
            else configNotice("Applied with " + problems.size() + (problems.size() == 1 ? " issue" : " issues"),
                String.join(", ", problems.subList(0, Math.min(3, problems.size()))) + (problems.size() > 3 ? "…" : ""), false);
        } catch (java.io.IOException failure) { configNotice("Apply Failed", failure.getMessage(), false); }
    }

    protected void createConfigFromInput() {
        String problem = settings.configNameProblem(configNewName, null);
        if (problem != null) { configNotice("New config", problem, false); return; }
        try {
            settings.createConfig(configNewName);
            configNotice("Config Created", configNewName.strip() + " saved", true);
            configNaming = false;
            configNewName = "";
            edit = null;
        } catch (java.io.IOException failure) { configNotice("Couldn't save config", failure.getMessage(), false); }
    }

    protected void renameConfigFromInput(String from) {
        if (configRenameText.strip().equals(from)) { configRenaming = null; edit = null; return; }
        try {
            settings.renameConfig(from, configRenameText);
            KothCommunityConfigs.renameLinks(from, configRenameText.strip());
            configNotice("Config Renamed", from + " → " + configRenameText.strip(), true);
            configRenaming = null;
            edit = null;
        } catch (java.io.IOException failure) { configNotice("Rename failed", failure.getMessage(), false); }
    }

    // ---- Configs: Community hub (koth-configs-api) ---------------------------------------------------------------

    protected boolean communityTab, communityMine;
    protected String communitySearch = "", communityCategory = "", communitySort = "popular", communityCode = "", communityUrl = "";
    protected long communitySearchChangedAt;
    protected boolean communitySearchPending;
    protected int communityPage = 1;
    protected boolean keepBinds = true, keepHud = true, keepVisuals;
    protected String communityImporting;
    protected String publishConfig, publishName = "", publishDescription = "", publishCategory = "", publishVisibility = "public", publishTags = "";
    protected boolean publishing;
    protected String lastPublishedCode;
    /** Import preview waiting for Add / Add & load. */
    protected KothCommunityConfigs.ImportPlan communityPlan;
    protected boolean planAllowRisky;
    protected String communityReportOpen;
    private String communityDeleteArmed;
    private long communityDeleteAt;
    /** My uploads: the open panel (update, versions, share) under one config. */
    protected String mineOpen, mineMode, mineUpdateConfig, mineUpdateNote = "", mineBusy;
    protected KothCommunityConfigs.Downloaders mineDownloaders;
    static final int MAX_DOWNLOADERS = 25;
    protected List<KothCommunityConfigs.Version> mineVersions = List.of();
    protected List<KothCommunityConfigs.ShareCode> mineCodes = List.of();
    protected boolean minePanelLoading;
    protected int shareHours = 24, shareUses;

    private static final int PLAN_HEIGHT = 150, WARN = 0xFFF8C46B, DANGER = 0xFFF88995;

    protected void communityRefresh(int page) {
        communityPage = page;
        KothCommunityConfigs.refresh(settings, communityCategory, communitySort, communitySearch, page);
    }

    protected void openPublish(String config) {
        communityTab = true;
        communityMine = false;
        publishConfig = config;
        publishName = config.length() > 40 ? config.substring(0, 40) : config;
        publishDescription = "";
        publishCategory = "";
        publishVisibility = "public";
        publishTags = "";
        lastPublishedCode = null;
        scroll = 0;
        edit = null;
        if (KothCommunityConfigs.status() == KothCommunityConfigs.Status.IDLE) communityRefresh(1);
    }

    protected void drawCommunity(Box area) {
        int width = area.w;
        int y = area.y;
        if (!KothCommunityConfigs.configured(settings)) { drawCommunitySetup(new Box(area.x, y, width, 150)); return; }
        if (communityMine) { drawMine(area); return; }
        // Debounced live search: one request 350 ms after the last key.
        if (communitySearchPending && System.currentTimeMillis() - communitySearchChangedAt > 350) {
            communitySearchPending = false;
            communityRefresh(1);
        }

        // Row 1: search and sort.
        Box search = new Box(area.x, y, Math.max(160, width - 312 - 10 - 92), 32);
        field("Community/search", search, communitySearch, "Search names, authors, tags...", value -> {
            if (value.length() <= 40) { communitySearch = value; communitySearchPending = true; communitySearchChangedAt = System.currentTimeMillis(); }
        }, () -> { communitySearchPending = false; communityRefresh(1); edit = null; }, true);
        String[] sortKeys = {"popular", "downloads", "newest"};
        segmented(new Box(search.right() + 10, y, 312, 32), "community-sort", new String[]{"Popular", "Downloads", "Newest"},
            Math.max(0, java.util.Arrays.asList(sortKeys).indexOf(communitySort)), index -> {
                if (!communitySort.equals(sortKeys[index])) { communitySort = sortKeys[index]; communityRefresh(1); }
            });
        // Refresh: asks the server for a new list, skipping its short cache.
        boolean loadingList = KothCommunityConfigs.status() == KothCommunityConfigs.Status.LOADING;
        button(new Box(search.right() + 10 + 312 + 10, y, 82, 32), loadingList ? "..." : "Refresh", false, () -> {
            if (loadingList) return;
            communityPage = 1;
            scroll = 0;
            KothCommunityConfigs.refresh(settings, communityCategory, communitySort, communitySearch, 1, true);
            KothCommunityConfigs.refreshMine(settings);
        });
        y += 40;

        // Row 2: categories.
        int cx = area.x;
        List<String> categories = new java.util.ArrayList<>();
        categories.add("");
        categories.addAll(KothCommunityConfigs.CATEGORIES);
        for (String category : categories) {
            String label = category.isEmpty() ? "All" : category;
            boolean chosen = communityCategory.equals(category);
            int color = category.isEmpty() ? accent : categoryColor(category);
            int w = textWidth(label, 10, chosen) + (category.isEmpty() ? 22 : 32);
            if (cx + w > area.right()) break;
            Box chip = new Box(cx, y, w, 24);
            boolean over = chip.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            plate(chip, 12, chosen ? alpha(color, .85f) : alpha(color, over ? .16f : .07f), chosen ? alpha(mix(color, 0xFF120E18, .25f), .85f) : alpha(color, over ? .10f : .03f),
                chosen ? mix(color, 0xFFFFFFFF, .3f) : alpha(color, over ? .6f : .28f));
            int tx = chip.x + 11;
            if (!category.isEmpty()) {
                plate(new Box(tx, chip.y + 9, 6, 6), 3, chosen ? 0xFF1A1220 : color, chosen ? 0xFF1A1220 : color, 0);
                tx += 11;
            }
            text(label, tx, chip.y + 7, 10, chosen ? 0xFF1A1220 : over ? INK : mix(color, INK, .45f), chosen);
            tap(chip, () -> { if (!communityCategory.equals(category)) { communityCategory = category; communityRefresh(1); } }, null);
            cx += w + 6;
        }
        y += 34;

        // Row 3: Quick-Code or share code import and what to keep from your own setup.
        Box codeCard = new Box(area.x, y, width, 46);
        plate(codeCard, 10, alpha(accent, .07f), alpha(base, .35f), alpha(accent, .18f));
        text("HAVE A CODE?", codeCard.x + 14, codeCard.y + 18, 9, mix(accent, INK, .3f), true);
        Box code = new Box(codeCard.x + 14 + textWidth("HAVE A CODE?", 9, true) + 12, codeCard.y + 8, 170, 30);
        field("Community/code", code, communityCode, "KOTH-XXXXXXXX", value -> { if (value.length() <= 15) communityCode = value.toUpperCase(Locale.ROOT); },
            () -> importCommunity(communityCode), true);
        button(new Box(code.right() + 6, code.y, 90, 30), "Preview", true, () -> importCommunity(communityCode));
        int kx = code.right() + 112;
        graphics.fill(kx - 8, codeCard.y + 12, kx - 7, codeCard.bottom() - 12, alpha(INK, .10f));
        text("KEEP MINE", kx + 4, codeCard.y + 18, 9, MUTED, true);
        kx += textWidth("KEEP MINE", 9, true) + 14;
        kx = checkChip("Keybinds", keepBinds, kx, codeCard.y + 11, () -> { keepBinds = !keepBinds; keepChanged(); });
        kx = checkChip("HUD", keepHud, kx, codeCard.y + 11, () -> { keepHud = !keepHud; keepChanged(); });
        checkChip("Visuals", keepVisuals, kx, codeCard.y + 11, () -> { keepVisuals = !keepVisuals; keepChanged(); });
        y += 56;

        if (communityPlan != null) { drawImportPlan(new Box(area.x, y, width, PLAN_HEIGHT)); y += PLAN_HEIGHT + 10; }
        if (publishConfig != null) { drawPublishForm(new Box(area.x, y, width, 96)); y += 106; }

        // Status banner: errors never block the list; offline shows the saved copy.
        var status = KothCommunityConfigs.status();
        if (status == KothCommunityConfigs.Status.ERROR) {
            Box banner = new Box(area.x, y, width, 34);
            plate(banner, 8, 0x40401820, 0x30401820, 0x80F88995);
            String why = KothCommunityConfigs.error();
            text(fit((KothCommunityConfigs.fromCache() ? "Offline · showing saved list. " : "") + why, width - 110, 11, false), banner.x + 12, banner.y + 11, 11, 0xFFFFD6DC, false);
            button(new Box(banner.right() - 82, banner.y + 4, 74, 26), "Retry", false, () -> communityRefresh(1));
            y += 42;
        }

        Box list = new Box(area.x, y, width, Math.max(0, area.bottom() - y));
        var items = KothCommunityConfigs.listings();
        boolean loading = status == KothCommunityConfigs.Status.LOADING;
        int rowHeight = 108, gap = 10;
        int count = items.isEmpty() && loading ? 3 : items.size();
        int height = items.isEmpty() && !loading ? 120 : count * (rowHeight + gap) + (KothCommunityConfigs.hasMore() ? 44 : 0);
        int max = Math.max(0, height - list.h);
        scroll = Math.clamp(scroll, 0, max);
        scrollers.add(new Scroll(list, amount -> scroll = Math.clamp(scroll + amount, 0, max)));
        Box outer = hitClip;
        clip(list);
        int offset = animatedPageScroll(max);
        int ry = list.y - offset;
        if (items.isEmpty() && loading) {
            drawSkeletons(list, ry, rowHeight, gap);
            ry += 3 * (rowHeight + gap);
        } else if (items.isEmpty()) {
            Box empty = new Box(list.x, ry, width, 110);
            auxCard(empty);
            boolean filtered = !communitySearch.isBlank() || !communityCategory.isEmpty();
            String title = status == KothCommunityConfigs.Status.ERROR ? "Couldn't load community configs" : filtered ? "No configs match" : "No community configs yet";
            String hint = status == KothCommunityConfigs.Status.ERROR ? "Check your connection and press Retry."
                : filtered ? "Try another search or category." : "Be the first: press Share on one of your configs.";
            text(title, empty.x + (width - textWidth(title, 13, true)) / 2, empty.y + 36, 13, INK, true);
            text(hint, empty.x + (width - textWidth(hint, 11, false)) / 2, empty.y + 60, 11, MUTED, false);
        }
        for (var item : items) {
            if (ry + rowHeight > list.y && ry < list.bottom()) drawCommunityCard(new Box(list.x, ry, width - 8, rowHeight), item);
            ry += rowHeight + gap;
        }
        if (!items.isEmpty() && KothCommunityConfigs.hasMore()) {
            button(new Box(list.x + (width - 140) / 2, ry + 4, 140, 30), loading ? "Loading..." : "Load more", false, () -> {
                // A page that failed is asked for again instead of skipped.
                if (!loading) communityRefresh(status == KothCommunityConfigs.Status.ERROR ? communityPage : communityPage + 1);
            });
        }
        unclip();
        hitClip = outer;
        scrollBar(list, offset, max, height);
    }

    /** Skeleton cards with a soft shimmer while a list loads. */
    private void drawSkeletons(Box list, int ry, int rowHeight, int gap) {
        float pulse = .5f + .5f * (float)Math.sin(System.currentTimeMillis() / 260.0);
        for (int i = 0; i < 3; i++) {
            Box card = new Box(list.x, ry, list.w - 8, rowHeight);
            auxCard(card);
            plate(new Box(card.x + 14, card.y + 16, 180, 12), 6, alpha(INK, .06f + .05f * pulse), alpha(INK, .06f + .05f * pulse), 0);
            plate(new Box(card.x + 14, card.y + 38, 260, 10), 5, alpha(INK, .04f + .04f * pulse), alpha(INK, .04f + .04f * pulse), 0);
            plate(new Box(card.x + 14, card.y + 58, 200, 10), 5, alpha(INK, .04f + .04f * pulse), alpha(INK, .04f + .04f * pulse), 0);
            ry += rowHeight + gap;
        }
    }

    /** A small pill after a title; returns its right edge, or x unchanged when it does not fit before limit. */
    private int pill(String label, int x, int y, int color, int limit) {
        int w = textWidth(label, 9, true) + 14;
        if (x + w > limit) return x;
        Box badge = new Box(x, y, w, 17);
        plate(badge, 8, alpha(color, .20f), alpha(color, .20f), alpha(color, .5f));
        text(label, badge.x + 7, badge.y + 5, 9, color, true);
        return badge.right() + 6;
    }

    static String visibilityLabel(String visibility) {
        return switch (visibility) { case "unlisted" -> "Unlisted"; case "private" -> "Private"; default -> "Public"; };
    }

    private int visibilityColor(String visibility) {
        return switch (visibility) { case "unlisted" -> MUTED; case "private" -> 0xFFB79CFF; default -> accent; };
    }

    /** Uploads this saved config (saving your current setup first if it is the loaded one) to all its uploads. */
    private void updatePublished(String item, boolean loaded) {
        if (configUpdating != null) return;
        if (loaded) {
            try { settings.overwriteConfig(item); }
            catch (java.io.IOException failure) { configNotice("Update failed", failure.getMessage(), false); return; }
        }
        configUpdating = item;
        KothCommunityConfigs.updatePublished(settings, item).whenComplete((versions, failure) -> client.execute(() -> {
            configUpdating = null;
            if (failure != null) { configNotice("Update failed", KothCommunityConfigs.message(failure), false); return; }
            configNotice("Config updated", versions.size() == 1 ? item + " is now v" + versions.getFirst() + " for everyone with the code"
                : versions.size() + " uploads of " + item + " updated", true);
        }));
    }

    /** "created 3d ago" or "created 3d ago · updated 1h ago". */
    static String dates(KothCommunityConfigs.Listing item) {
        String created = "created " + ago(item.createdAt());
        return item.updatedAt() > item.createdAt() + 60_000 ? created + "  ·  updated " + ago(item.updatedAt()) : created;
    }

    static String ago(long time) {
        if (time <= 0) return "earlier";
        long seconds = Math.max(0, (System.currentTimeMillis() - time) / 1000);
        if (seconds < 60) return "just now";
        if (seconds < 3600) return seconds / 60 + "m ago";
        if (seconds < 86400) return seconds / 3600 + "h ago";
        return seconds / 86400 + "d ago";
    }

    static String until(long time) {
        long seconds = Math.max(0, (time - System.currentTimeMillis()) / 1000);
        if (seconds < 3600) return Math.max(1, seconds / 60) + " min";
        if (seconds < 86400) return seconds / 3600 + " h";
        return seconds / 86400 + " d";
    }

    /** OWNER badge colours: a warm sunset gradient no other badge uses. */
    private static final int OWNER_FROM = 0xFFFF5F6D, OWNER_TO = 0xFFFFC371;
    private static final int CO_FROM = 0xFF4FD8FF, CO_TO = 0xFFA98BFF;
    /** Second owner: emerald to lime. */
    private static final int SECOND_FROM = 0xFF2EE6A6, SECOND_TO = 0xFFC8F25A;

    private static int lerpArgb(int from, int to, float t) {
        float k = Math.clamp(t, 0f, 1f);
        int a = Math.round((from >>> 24) + ((to >>> 24) - (from >>> 24)) * k);
        int r = Math.round((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * k);
        int g = Math.round((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * k);
        int bl = Math.round((from & 255) + ((to & 255) - (from & 255)) * k);
        return a << 24 | r << 16 | g << 8 | bl;
    }

    /** Colour of a community category, used by its chip, tile and badge. */
    private static int categoryColor(String category) {
        return switch (category == null ? "" : category) {
            case "Crystal" -> 0xFFB58CFF; case "Cart" -> 0xFFFF7A85; case "Mace" -> 0xFFFFA15C;
            case "Spear-Mace" -> 0xFFFFD166; case "Visuals" -> 0xFFFF8BD1; case "Movement" -> 0xFF6FE3E1;
            case "SMP" -> 0xFF8EE6A8; case "Legit" -> 0xFF7FB2FF; default -> 0xFFB9B4C7;
        };
    }

    /** Segmented control: one rounded track, a sliding highlight under the chosen part. */
    private void segmented(Box box, String key, String[] labels, int selected, java.util.function.IntConsumer pick) {
        plate(box, 9, alpha(base, .55f), alpha(base, .75f), alpha(INK, .08f));
        int parts = labels.length, inner = box.w - 6, part = inner / parts;
        double at = ease(rowHover, "segment:" + key, selected, 14);
        int hx = box.x + 3 + (int)Math.round(at * part);
        plate(new Box(hx, box.y + 3, part, box.h - 6), 7, mix(accent, 0xFFFFFFFF, .12f), mix(accent, 0xFF120E18, .18f), alpha(mix(accent, INK, .4f), .9f));
        graphics.fill(hx + 5, box.y + 4, hx + part - 5, box.y + box.h / 2 - 1, 0x22FFFFFF);
        for (int i = 0; i < parts; i++) {
            Box cell = new Box(box.x + 3 + i * part, box.y + 3, part, box.h - 6);
            boolean chosen = i == selected;
            boolean over = !chosen && cell.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
            if (over) plate(cell, 7, alpha(INK, .06f), alpha(INK, .03f), 0);
            String label = labels[i];
            text(label, cell.x + (cell.w - textWidth(label, 11, chosen)) / 2, cell.y + (cell.h - 11) / 2, 11, chosen ? base : over ? INK : MUTED, chosen);
            int index = i;
            tap(cell, () -> pick.accept(index), null);
        }
    }

    /** Small rounded fact chip ("34 modules"); returns its right edge. */
    private int statChip(String label, int x, int y, int color) {
        int w = textWidth(label, 9, true) + 14;
        plate(new Box(x, y, w, 17), 8, alpha(color, .12f), alpha(color, .07f), alpha(color, .30f));
        text(label, x + 7, y + 5, 9, mix(color, INK, .35f), true);
        return x + w + 6;
    }

    /** Checkbox chip for the Keep mine options; returns its right edge. */
    private int checkChip(String label, boolean on, int x, int y, Runnable toggle) {
        int w = 22 + textWidth(label, 10, on) + 10;
        Box box = new Box(x, y, w, 24);
        boolean over = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(box, 7, on ? alpha(accent, .20f) : alpha(INK, over ? .08f : .04f), on ? alpha(accent, .12f) : alpha(INK, .02f),
            on ? alpha(accent, .7f) : alpha(INK, over ? .25f : .12f));
        Box tick = new Box(x + 7, y + 6, 12, 12);
        plate(tick, 3, on ? accent : 0, on ? mix(accent, 0xFF120E18, .2f) : 0, on ? accent : alpha(INK, .35f));
        if (on) text("✓", tick.x + 2, tick.y + 1, 10, base, true);
        text(label, x + 24, y + 7, 10, on ? INK : MUTED, on);
        tap(box, toggle, null);
        return box.right() + 6;
    }

    /** Left-to-right gradient drawn as thin strips. */
    private void hGradient(int x, int y, int w, int h, int from, int to) {
        if (w <= 0 || h <= 0) return;
        int steps = Math.min(w, 48);
        for (int i = 0; i < steps; i++) {
            int x0 = x + w * i / steps, x1 = x + w * (i + 1) / steps;
            if (x1 > x0) graphics.fill(x0, y, x1, y + h, lerpArgb(from, to, (i + .5f) / steps));
        }
    }

    /** OWNER badge: a sunset gradient pill with a crown and dark lettering. Returns the x after it. */
    private int ownerBadge(int x, int y) {
        String label = "OWNER";
        int h = 16, r = h / 2, w = 21 + textWidth(label, 9, true) + 9;
        plate(new Box(x - 1, y - 1, w + 2, h + 2), r + 1, alpha(OWNER_FROM, .22f), alpha(OWNER_TO, .22f), 0);
        plate(new Box(x, y, h, h), r, OWNER_FROM, OWNER_FROM, 0);
        plate(new Box(x + w - h, y, h, h), r, OWNER_TO, OWNER_TO, 0);
        hGradient(x + r, y, w - h, h, OWNER_FROM, OWNER_TO);
        graphics.fill(x + r, y + 1, x + w - r, y + h / 2, 0x24FFFFFF);
        dev.koth.ui.menu.KothMenuSprites.draw(graphics, dev.koth.ui.menu.KothMenuSprites.Sprite.CROWN, x + 12f, y + h / 2f, 11f, 0xFF2A0A10);
        text(label, x + 21, y + 4, 9, 0xFF2A0A10, true);
        return x + w + 6;
    }

    /**
     * Second OWNER badge, in its own style: an emerald-to-lime pill with a diagonal sheen, a sparkle and a
     * small "II" tag so it never reads as the main owner. Returns the x after it.
     */
    private int secondOwnerBadge(int x, int y) {
        String label = "OWNER";
        int ink = 0xFF06261A;
        int h = 16, r = h / 2, w = 20 + textWidth(label, 9, true) + 5 + textWidth("II", 8, true) + 9;
        plate(new Box(x - 1, y - 1, w + 2, h + 2), r + 1, alpha(SECOND_FROM, .24f), alpha(SECOND_TO, .24f), 0);
        plate(new Box(x, y, h, h), r, SECOND_FROM, SECOND_FROM, 0);
        plate(new Box(x + w - h, y, h, h), r, SECOND_TO, SECOND_TO, 0);
        hGradient(x + r, y, w - h, h, SECOND_FROM, SECOND_TO);
        // Diagonal sheen sweeping across the pill.
        int sweep = (int)((System.currentTimeMillis() / 12) % (w + 40)) - 20;
        for (int i = 0; i < 6; i++) {
            int sx = x + sweep + i - (h / 2);
            for (int row = 1; row < h - 1; row++) {
                int px = sx + (h - row) / 2;
                if (px > x + 3 && px < x + w - 3) graphics.fill(px, y + row, px + 1, y + row + 1, 0x30FFFFFF);
            }
        }
        graphics.fill(x + r, y + h / 2, x + w - r, y + h - 1, 0x14000000);
        dev.koth.ui.menu.KothMenuSprites.draw(graphics, dev.koth.ui.menu.KothMenuSprites.Sprite.SPARKLE, x + 11f, y + h / 2f, 11f, ink);
        text(label, x + 20, y + 4, 9, ink, true);
        int tx = x + 20 + textWidth(label, 9, true) + 5;
        text("II", tx, y + 4, 8, alpha(ink, .7f), true);
        return x + w + 6;
    }

    /**
     * CO-OWNER badge, in its own style: a dark glass pill inside a cyan-to-violet ring, with a cut gem and light
     * lettering. Returns the x after it.
     */
    private int coOwnerBadge(int x, int y) {
        String label = "CO-OWNER";
        int h = 16, r = h / 2, w = 20 + textWidth(label, 9, true) + 9;
        plate(new Box(x - 1, y - 1, w + 2, h + 2), r + 1, alpha(CO_FROM, .20f), alpha(CO_TO, .20f), 0);
        plate(new Box(x, y, h, h), r, CO_FROM, CO_FROM, 0);
        plate(new Box(x + w - h, y, h, h), r, CO_TO, CO_TO, 0);
        hGradient(x + r, y, w - h, h, CO_FROM, CO_TO);
        plate(new Box(x + 1, y + 1, w - 2, h - 2), r - 1, 0xF2172036, 0xF20F1426, 0);
        graphics.fill(x + r, y + 2, x + w - r, y + h / 2, 0x12FFFFFF);
        dev.koth.ui.menu.KothMenuSprites.draw(graphics, dev.koth.ui.menu.KothMenuSprites.Sprite.GEM, x + 11f, y + h / 2f, 10f, CO_FROM);
        text(label, x + 20, y + 4, 9, mix(lerpArgb(CO_FROM, CO_TO, .4f), 0xFFFFFFFF, .45f), true);
        return x + w + 6;
    }

    /** An owner's or co-owner's name in their gradient; returns the x after it. */
    private int gradientName(String name, int x, int y, int size, int from, int to) {
        int last = Math.max(1, name.length() - 1);
        for (int i = 0; i < name.length(); i++) {
            String letter = name.substring(i, i + 1);
            float t = i / (float) last;
            text(letter, x, y, size, lerpArgb(from, to, t), true);
            x += textWidth(letter, size, true);
        }
        return x;
    }

    /** PINNED tag in the role's colour; returns the x after it (or x when it does not fit before limit). */
    private int pinnedTag(int x, int y, int limit, int color) {
        return pill("PINNED", x, y, color, limit);
    }

    /** "by <Minecraft name>", the name in bold, with the OWNER badge for the KOTH owner; returns the x after it. */
    private int authorLine(String author, String role, int x, int y, int size) {
        text("by ", x, y, size, MUTED, false);
        x += textWidth("by ", size, false);
        if ("owner".equals(role)) return ownerBadge(gradientName(author, x, y, size, OWNER_FROM, OWNER_TO) + 7, y - 4);
        if ("owner2".equals(role)) return secondOwnerBadge(gradientName(author, x, y, size, SECOND_FROM, SECOND_TO) + 7, y - 4);
        if ("coowner".equals(role)) return coOwnerBadge(gradientName(author, x, y, size, CO_FROM, CO_TO) + 7, y - 4);
        text(author, x, y, size, INK, true);
        return x + textWidth(author, size, true) + 6;
    }

    static String tagLine(List<String> tags) {
        StringBuilder out = new StringBuilder();
        for (String tag : tags) out.append(out.isEmpty() ? "" : " ").append('#').append(tag);
        return out.toString();
    }

    protected void drawCommunityCard(Box row, KothCommunityConfigs.Listing item) {
        boolean hover = row.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float)ease(rowHover, "community:" + item.id(), hover ? 1 : 0, 16);
        int color = categoryColor(item.category());
        auxCard(row);
        if (item.byOwner()) {
            // Pinned: the owner's configs sit first in every sort; a warm glow rises from the left edge.
            hGradient(row.x + 3, row.y + 4, row.w * 2 / 5, row.h - 8, alpha(OWNER_FROM, .14f), alpha(OWNER_TO, 0f));
            paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 10, 0, alpha(OWNER_TO, .38f), 255);
            plate(new Box(row.x + 1, row.y + 12, 3, row.h - 24), 1, OWNER_TO, OWNER_FROM, 0);
        } else if (item.bySecondOwner()) {
            // Second owner: an emerald glow rising from the right edge, a lime hairline along the bottom and a twin bar.
            hGradient(row.right() - 3 - row.w * 2 / 5, row.y + 4, row.w * 2 / 5, row.h - 8, alpha(SECOND_TO, 0f), alpha(SECOND_FROM, .13f));
            hGradient(row.x + 14, row.bottom() - 2, row.w - 28, 1, alpha(SECOND_TO, 0f), alpha(SECOND_FROM, .8f));
            paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 10, 0, alpha(SECOND_FROM, .36f), 255);
            plate(new Box(row.x + 1, row.y + 12, 2, row.h - 24), 1, SECOND_FROM, SECOND_TO, 0);
            plate(new Box(row.x + 5, row.y + 20, 1, row.h - 40), 0, alpha(SECOND_TO, .7f), alpha(SECOND_FROM, .7f), 0);
        } else if (item.byCoOwner()) {
            // Pinned below the owner: a cool aurora from the left edge and a hairline of light along the top.
            hGradient(row.x + 3, row.y + 4, row.w * 2 / 5, row.h - 8, alpha(CO_FROM, .12f), alpha(CO_TO, 0f));
            hGradient(row.x + 14, row.y + 1, row.w - 28, 1, alpha(CO_FROM, .8f), alpha(CO_TO, 0f));
            paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 10, 0, alpha(CO_TO, .34f), 255);
            plate(new Box(row.x + 1, row.y + 12, 3, row.h - 24), 1, CO_FROM, CO_TO, 0);
        } else {
            hGradient(row.x + 3, row.y + 4, row.w / 4, row.h - 8, alpha(color, .06f + .05f * lift), alpha(color, 0f));
            int bar = item.featured() ? WARN : alpha(color, .55f + .45f * lift);
            plate(new Box(row.x + 1, row.y + 12, 3, row.h - 24), 1, bar, bar, 0);
        }
        if (lift > .01f) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 10, 0x0CFFFFFF, alpha(item.byOwner() ? OWNER_TO : item.bySecondOwner() ? SECOND_FROM : item.byCoOwner() ? CO_TO : color, .45f), Math.round(255 * lift));

        int textX = row.x + 22, actions = 204;
        int room = row.right() - actions - 24 - textX, limit = textX + room;
        String name = fit(item.name(), Math.max(60, room - 170), 15, true);
        text(name, textX, row.y + 15, 15, INK, true);
        int bx0 = textX + textWidth(name, 15, true) + 10;
        if (item.pinned()) bx0 = pinnedTag(bx0, row.y + 14, limit, item.byOwner() ? OWNER_TO : item.bySecondOwner() ? SECOND_FROM : CO_FROM);
        bx0 = pill(item.category().toUpperCase(Locale.ROOT), bx0, row.y + 14, color, limit);
        if (item.featured()) bx0 = pill("FEATURED", bx0, row.y + 14, WARN, limit);
        if (item.verified()) pill("VERIFIED", bx0, row.y + 14, 0xFF7FD4FF, limit);
        int metaX = authorLine(item.author(), item.authorRole(), textX, row.y + 38, 10);
        String meta = "·  " + dates(item) + "  ·  " + item.downloads() + (item.downloads() == 1 ? " download" : " downloads")
            + (item.version() > 1 ? "  ·  v" + item.version() : "")
            + (item.clientVersion().isEmpty() ? "" : "  ·  " + item.clientVersion())
            + (item.tags().isEmpty() ? "" : "  ·  " + tagLine(item.tags()));
        text(fit(meta, Math.max(0, limit - metaX), 10, false), metaX, row.y + 38, 10, MUTED, false);
        String description = item.description().isEmpty() ? "No description." : item.description();
        text(fit(description, room, 11, false), textX, row.y + 56, 11, item.description().isEmpty() ? alpha(MUTED, .6f) : mix(INK, MUTED, .3f), false);

        // Like / dislike: your vote is lit; a second click takes it back. Counts move at once and roll back if refused.
        int py = row.y + 78;
        boolean own = KothCommunityConfigs.mine(item.id());
        int myLike = KothCommunityConfigs.myLike(item.id());
        int lx = voteButton(item, "Like", item.likes(), 1, myLike == 1, 0xFF8EE6A8, textX, py, own);
        lx = voteButton(item, "Dislike", item.dislikes(), -1, myLike == -1, DANGER, lx + 6, py, own);
        int total = item.likes() + item.dislikes();
        if (total > 0) {
            // Like ratio bar.
            int barX = lx + 12, barW = 70, liked = Math.round(barW * item.likes() / (float) total);
            plate(new Box(barX, py + 8, barW, 5), 2, alpha(DANGER, .45f), alpha(DANGER, .35f), 0);
            if (liked > 0) plate(new Box(barX, py + 8, liked, 5), 2, 0xFF8EE6A8, mix(0xFF8EE6A8, 0xFF120E18, .2f), 0);
            text(Math.round(100f * item.likes() / total) + "%", barX + barW + 8, py + 6, 10, MUTED, true);
        } else text(own ? "Your config · no votes yet" : "No votes yet · be the first", lx + 12, py + 6, 10, alpha(MUTED, .8f), false);

        int bx = row.right() - actions - 16, by = row.y + 16;
        codeChip(new Box(bx, by, 116, 30), item.code());
        boolean busy = item.id().equals(communityImporting);
        button(new Box(bx + 122, by, 82, 30), busy ? "..." : "Import", true, () -> { if (!busy) importCommunity(item.code()); });
        if (own) deleteLink(row.right() - 16, py + 1, item);
        else reportLinks(new Box(row.x, row.y, row.w - 2, row.h), py + 3, item);
    }

    /** One Like or Dislike button with its count; returns its right edge. Your own configs show counts only. */
    private int voteButton(KothCommunityConfigs.Listing item, String label, int count, int value, boolean mine, int color, int x, int y, boolean own) {
        String shown = label + "  " + count;
        int w = textWidth(shown, 10, true) + 20;
        Box box = new Box(x, y, w, 22);
        boolean over = !own && box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(box, 11, mine ? alpha(color, .30f) : alpha(INK, over ? .12f : .05f), mine ? alpha(color, .16f) : alpha(INK, .02f),
            mine || over ? alpha(color, .85f) : alpha(INK, .12f));
        text(shown, box.x + 10, box.y + 7, 10, mine ? color : over ? INK : MUTED, true);
        if (!own) tap(box, () -> KothCommunityConfigs.like(settings, item.id(), mine ? 0 : value).whenComplete((updated, failure) -> {
            if (failure != null) client.execute(() -> configNotice("Vote failed", KothCommunityConfigs.message(failure), false));
        }), null);
        return box.right();
    }

    private void codeChip(Box chip, String code) {
        boolean over = chip.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        plate(chip, 8, alpha(INK, over ? .10f : .05f), alpha(INK, .02f), alpha(accent, over ? .7f : .25f));
        String shown = over ? "Copy code" : code;
        text(shown, chip.x + (chip.w - textWidth(shown, 10, true)) / 2, chip.y + (chip.h - 10) / 2, 10, over ? mix(accent, INK, .3f) : INK, true);
        tap(chip, () -> { client.keyboard.setClipboard(code); configNotice("Code copied", code, true); }, null);
    }

    /** A small text button whose right edge is rightX; returns its left edge. */
    private int linkButton(String label, int rightX, int y, int color, boolean strong, Runnable action) {
        int w = textWidth(label, 10, false) + 16;
        Box box = new Box(rightX - w, y, w, 18);
        boolean over = box.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        boolean lit = over || strong;
        plate(box, 5, lit ? alpha(color, .2f) : 0, lit ? alpha(color, .2f) : 0, lit ? color : line);
        text(label, box.x + 8, box.y + 4, 10, lit ? color : MUTED, false);
        tap(box, action, null);
        return box.x;
    }

    /** Delete for your own upload (second click within 3 s confirms); returns its left edge. */
    private int deleteLink(int rightX, int y, KothCommunityConfigs.Listing item) {
        boolean armed = item.id().equals(communityDeleteArmed) && System.nanoTime() - communityDeleteAt < 3_000_000_000L;
        return linkButton(armed ? "Click again to delete" : "Delete", rightX, y, DANGER, armed, () -> {
            if (!armed) { communityDeleteArmed = item.id(); communityDeleteAt = System.nanoTime(); return; }
            communityDeleteArmed = null;
            KothCommunityConfigs.unpublish(settings, item.id()).whenComplete((done, failure) -> client.execute(() -> {
                if (failure != null) configNotice("Delete failed", KothCommunityConfigs.message(failure), false);
                else {
                    configNotice("Config deleted", item.name() + " is no longer shared", true);
                    if (item.id().equals(mineOpen)) mineOpen = null;
                }
            }));
        });
    }

    /** Report: opens the reasons; one click sends it. */
    private void reportLinks(Box row, int y, KothCommunityConfigs.Listing item) {
        if (!item.id().equals(communityReportOpen)) {
            linkButton("Report", row.right() - 14, y - 2, DANGER, false, () -> communityReportOpen = item.id());
            return;
        }
        int x = linkButton("Cancel", row.right() - 14, y - 2, MUTED, false, () -> communityReportOpen = null) - 6;
        var reasons = KothCommunityConfigs.REPORT_REASONS;
        for (int i = reasons.size() - 1; i >= 0; i--) {
            String reason = reasons.get(i);
            x = linkButton(reason, x, y - 2, DANGER, false, () -> {
                communityReportOpen = null;
                KothCommunityConfigs.report(settings, item.id(), reason).whenComplete((done, failure) -> client.execute(() -> {
                    if (failure != null) configNotice("Report failed", KothCommunityConfigs.message(failure), false);
                    else configNotice("Report sent", item.name() + " · thanks, it will be reviewed", true);
                }));
            }) - 6;
        }
        text("Why?", x - textWidth("Why?", 10, false) - 4, y + 2, 10, MUTED, false);
    }

    protected void importCommunity(String code) { previewCommunity(code, 0); }

    /** Downloads and checks a config, then shows what it would change before anything is saved. */
    protected void previewCommunity(String code, int version) {
        String id = KothCommunityConfigs.normalizeCode(code), share = KothCommunityConfigs.normalizeShareCode(code);
        if (id == null && share == null) { configNotice("Import Failed", "Codes look like KOTH-ABCD2345", false); return; }
        communityImporting = id != null ? id : share;
        var asked = keepMine();
        KothCommunityConfigs.preview(settings, code, asked, version).whenComplete((plan, failure) ->
            client.execute(() -> {
                communityImporting = null;
                if (failure != null) { configNotice("Import Failed", KothCommunityConfigs.message(failure), false); return; }
                communityPlan = plan;
                planAllowRisky = false;
                scroll = 0;
                if (!asked.equals(keepMine())) keepChanged();
            }));
    }

    private KothCommunityConfigs.KeepMine keepMine() { return new KothCommunityConfigs.KeepMine(keepBinds, keepHud, keepVisuals); }

    /** Works the open preview out again, so it installs what "Keep mine" says now. */
    private void keepChanged() {
        if (communityPlan == null) return;
        var next = KothCommunityConfigs.replan(settings, communityPlan, keepMine());
        // Risky modules you have not seen in the list need a new yes.
        if (!communityPlan.risky().containsAll(next.risky())) planAllowRisky = false;
        communityPlan = next;
    }

    private void installPlan(boolean load) {
        var plan = communityPlan;
        if (plan == null) return;
        try {
            var imported = KothCommunityConfigs.install(settings, plan, planAllowRisky, load);
            communityPlan = null;
            String held = !planAllowRisky && !plan.risky().isEmpty() ? " · " + plan.risky().size() + " risky kept off" : "";
            if (load && !imported.loaded()) configNotice("Apply Failed", imported.configName() + " was added but rolled back safely", false);
            else if (imported.loaded()) configNotice("Config Loaded", imported.configName() + held, true);
            else configNotice("Config Imported", imported.configName() + " · open Your configs and press Load" + held, true);
            if (imported.versionMismatch())
                settings.notices.add("community:version", "Made for KOTH " + imported.publishedVersion() + "; some settings may differ", false);
            communityCode = "";
            if (!communityMine) communityRefresh(1);
        } catch (java.io.IOException failure) { configNotice("Import Failed", failure.getMessage(), false); }
    }

    /** What the previewed config changes compared with your setup; nothing is saved until Add. */
    protected void drawImportPlan(Box box) {
        var plan = communityPlan;
        auxCard(box);
        plate(new Box(box.x + 1, box.y + 12, 3, box.h - 24), 1, accent, accent, 0);
        text("IMPORT PREVIEW", box.x + 14, box.y + 10, 9, MUTED, true);
        String title = fit(plan.name() + "  ·  v" + plan.version(), box.w / 2, 13, true);
        text(title, box.x + 14, box.y + 24, 13, INK, true);
        int ax = authorLine(plan.author(), plan.authorRole(), box.x + 14 + textWidth(title, 13, true) + 12, box.y + 26, 11);
        if (plan.versionMismatch()) text(fit("·  made for KOTH " + plan.publishedVersion(), Math.max(0, box.right() - 14 - ax), 10, false), ax, box.y + 27, 10, MUTED, false);
        int column = (box.w - 40) / 2, left = box.x + 14, right = left + column + 12;
        planLine("Turns on", plan.turnOn(), left, box.y + 48, column, 0xFF8EE6A8, "Nothing new");
        planLine("Turns off", plan.turnOff(), right, box.y + 48, column, MUTED, "Nothing");
        planLine("Settings changed", plan.changed(), left, box.y + 80, column, INK, "Same settings as yours");
        planLine("Kept yours", plan.kept(), right, box.y + 80, column, INK, "Nothing · the config replaces your setup");

        int buttons = 64 + 100 + 70 + 12 + (plan.risky().isEmpty() ? 0 : 114);
        int by = box.bottom() - 38;
        String risk = plan.risky().isEmpty() ? "No risky modules turn on."
            : (planAllowRisky ? "Will turn on (risk " + KothCommunityConfigs.RISKY_LEVEL + "+): " : "Held off (risk " + KothCommunityConfigs.RISKY_LEVEL + "+): ")
                + String.join(", ", plan.risky());
        text(fit(risk, box.w - 28 - buttons - 12, 10, false), left, by + 9, 10, plan.risky().isEmpty() ? MUTED : planAllowRisky ? DANGER : WARN, false);
        int bx = box.right() - 14;
        button(new Box(bx - 100, by, 100, 28), "Add & load", true, () -> installPlan(true));
        button(new Box(bx - 168, by, 64, 28), "Add", false, () -> installPlan(false));
        button(new Box(bx - 242, by, 70, 28), "Cancel", false, () -> communityPlan = null);
        if (!plan.risky().isEmpty())
            button(new Box(bx - 356, by, 108, 28), (planAllowRisky ? "✓ " : "") + "Allow risky", planAllowRisky, () -> planAllowRisky = !planAllowRisky);
    }

    private void planLine(String label, List<String> names, int x, int y, int width, int color, String none) {
        text(label.toUpperCase(Locale.ROOT) + (names.isEmpty() ? "" : "  " + names.size()), x, y, 9, names.isEmpty() ? MUTED : color, true);
        text(fit(names.isEmpty() ? none : String.join(", ", names), width, 10, false), x, y + 14, 10, names.isEmpty() ? alpha(MUTED, .7f) : mix(INK, MUTED, .3f), false);
    }

    protected void drawPublishForm(Box box) {
        auxCard(box);
        plate(new Box(box.x + 1, box.y + 12, 3, box.h - 24), 1, accent, accent, 0);
        text("SHARE \"" + fit(publishConfig, 220, 9, true).toUpperCase(Locale.ROOT) + "\"", box.x + 14, box.y + 10, 9, MUTED, true);
        if (lastPublishedCode != null) {
            text("Published! Your code is " + lastPublishedCode + " (copied to clipboard).", box.x + 14, box.y + 34, 12, INK, true);
            String where = switch (publishVisibility) {
                case "unlisted" -> "Unlisted: only people with the code can open it.";
                case "private" -> "Private: only you see it. Make share codes under My uploads.";
                default -> "Private data like webhooks, servers and file paths was removed before upload.";
            };
            text(where, box.x + 14, box.y + 54, 10, MUTED, false);
            button(new Box(box.right() - 84, box.y + 58, 74, 28), "Done", true, () -> { publishConfig = null; lastPublishedCode = null; });
            return;
        }
        Box name = new Box(box.x + 14, box.y + 26, 200, 28);
        field("Community/pubName", name, publishName, "Config name", value -> { if (value.length() <= 40) publishName = value; }, () -> edit = null, true);
        Box description = new Box(name.right() + 8, box.y + 26, Math.max(120, box.w - 14 - 208 - 120 - 104 - 14), 28);
        field("Community/pubDesc", description, publishDescription, "Short description (optional)",
            value -> { if (value.length() <= 160) publishDescription = value; }, () -> edit = null, true);
        button(new Box(description.right() + 8, box.y + 26, 112, 28), publishCategory.isEmpty() ? "Category" : publishCategory, false, () -> {
            var all = KothCommunityConfigs.CATEGORIES;
            publishCategory = all.get((all.indexOf(publishCategory) + 1) % all.size());
        });
        button(new Box(description.right() + 126, box.y + 26, 96, 28), visibilityLabel(publishVisibility), false, () -> {
            var all = KothCommunityConfigs.VISIBILITIES;
            publishVisibility = all.get((all.indexOf(publishVisibility) + 1) % all.size());
        });
        Box tags = new Box(box.x + 14, box.y + 60, 200, 28);
        field("Community/pubTags", tags, publishTags, "Tags: crystal, fast", value -> { if (value.length() <= 80) publishTags = value; }, () -> edit = null, true);
        text(fit("Click category or visibility to change them. One upload every 5 minutes.", box.w - 222 - 186, 10, false),
            tags.right() + 10, box.y + 70, 10, MUTED, false);
        button(new Box(box.right() - 172, box.y + 60, 78, 28), "Cancel", false, () -> { publishConfig = null; edit = null; });
        button(new Box(box.right() - 88, box.y + 60, 78, 28), publishing ? "..." : "Publish", true, () -> {
            if (publishing) return;
            if (publishName.isBlank()) { configNotice("Share", "Give it a name first", false); return; }
            if (publishCategory.isEmpty()) { configNotice("Share", "Choose a category first", false); return; }
            publishing = true;
            List<String> tagList = java.util.Arrays.stream(publishTags.split(",")).map(String::strip).filter(tag -> !tag.isEmpty()).limit(5).toList();
            KothCommunityConfigs.publish(settings, publishConfig, publishName, publishCategory, publishDescription, publishVisibility, tagList).whenComplete((published, failure) ->
                client.execute(() -> {
                    publishing = false;
                    if (failure != null) { configNotice("Share Failed", KothCommunityConfigs.message(failure), false); return; }
                    lastPublishedCode = published.code();
                    client.keyboard.setClipboard(published.code());
                    configNotice("Config Shared", published.code() + " copied", true);
                    communityRefresh(1);
                }));
        });
    }

    // ---- Configs: My uploads -------------------------------------------------------------------------------------

    protected void drawMine(Box area) {
        int width = area.w, y = area.y;
        text(fit("Configs you shared with this account. Private ones only open for you and people you give a share code.", width - 110, 10, false),
            area.x, y + 8, 10, MUTED, false);
        var status = KothCommunityConfigs.mineStatus();
        boolean loading = status == KothCommunityConfigs.Status.LOADING;
        button(new Box(area.right() - 92, y, 92, 26), loading ? "..." : "Refresh", false, () -> { if (!loading) KothCommunityConfigs.refreshMine(settings); });
        y += 36;
        if (communityPlan != null) { drawImportPlan(new Box(area.x, y, width, PLAN_HEIGHT)); y += PLAN_HEIGHT + 10; }
        if (status == KothCommunityConfigs.Status.ERROR) {
            Box banner = new Box(area.x, y, width, 34);
            plate(banner, 8, 0x40401820, 0x30401820, 0x80F88995);
            text(fit(KothCommunityConfigs.mineError(), width - 110, 11, false), banner.x + 12, banner.y + 11, 11, 0xFFFFD6DC, false);
            button(new Box(banner.right() - 82, banner.y + 4, 74, 26), "Retry", false, () -> KothCommunityConfigs.refreshMine(settings));
            y += 42;
        }

        var items = KothCommunityConfigs.myListings();
        int rowHeight = 108, gap = 10;
        int height = 0;
        for (var item : items) height += rowHeight + gap + (item.id().equals(mineOpen) ? minePanelHeight() + 6 : 0);
        if (items.isEmpty()) height = loading ? 3 * (rowHeight + gap) : 120;
        Box list = new Box(area.x, y, width, Math.max(0, area.bottom() - y));
        int max = Math.max(0, height - list.h);
        scroll = Math.clamp(scroll, 0, max);
        scrollers.add(new Scroll(list, amount -> scroll = Math.clamp(scroll + amount, 0, max)));
        Box outer = hitClip;
        clip(list);
        int offset = animatedPageScroll(max);
        int ry = list.y - offset;
        if (items.isEmpty() && loading) drawSkeletons(list, ry, rowHeight, gap);
        else if (items.isEmpty()) {
            Box empty = new Box(list.x, ry, width, 110);
            auxCard(empty);
            String title = status == KothCommunityConfigs.Status.ERROR ? "Couldn't load your uploads" : "You haven't shared a config yet";
            String hint = status == KothCommunityConfigs.Status.ERROR ? "Check your connection and press Retry."
                : "Press Share on one of your configs. Uploads from this game folder show up here.";
            text(title, empty.x + (width - textWidth(title, 13, true)) / 2, empty.y + 36, 13, INK, true);
            text(hint, empty.x + (width - textWidth(hint, 11, false)) / 2, empty.y + 60, 11, MUTED, false);
        }
        for (var item : items) {
            boolean open = item.id().equals(mineOpen);
            int panel = open ? minePanelHeight() + 6 : 0;
            if (ry + rowHeight + panel > list.y && ry < list.bottom()) {
                drawMineCard(new Box(list.x, ry, width - 8, rowHeight), item);
                if (open) drawMinePanel(new Box(list.x + 12, ry + rowHeight + 6, width - 20, minePanelHeight()), item);
            }
            ry += rowHeight + gap + panel;
        }
        unclip();
        hitClip = outer;
        scrollBar(list, offset, max, height);
    }

    protected void drawMineCard(Box row, KothCommunityConfigs.Listing item) {
        boolean hover = row.has(mouseX, mouseY) && (hitClip == null || hitClip.has(mouseX, mouseY));
        float lift = (float)ease(rowHover, "mine:" + item.id(), hover ? 1 : 0, 16);
        auxCard(row);
        if (lift > .01f) paint.fadingPanel(graphics, row.x, row.y, row.w, row.h, 9, 0x10FFFFFF, alpha(accent, .35f), Math.round(255 * lift));
        int bar = item.id().equals(mineOpen) ? accent : alpha(categoryColor(item.category()), .55f + .45f * lift);
        plate(new Box(row.x + 1, row.y + 12, 3, row.h - 24), 1, bar, bar, 0);
        int textX = row.x + 22;

        int actions = 340;
        int room = row.right() - actions - 24 - textX, limit = textX + room;
        String name = fit(item.name(), Math.max(60, room - 160), 15, true);
        text(name, textX, row.y + 15, 15, INK, true);
        int bx0 = textX + textWidth(name, 15, true) + 10;
        bx0 = pill(visibilityLabel(item.visibility()).toUpperCase(Locale.ROOT), bx0, row.y + 14, visibilityColor(item.visibility()), limit);
        if (item.hidden()) bx0 = pill("HIDDEN", bx0, row.y + 14, DANGER, limit);
        if (item.featured()) bx0 = pill("FEATURED", bx0, row.y + 14, WARN, limit);
        if (item.verified()) pill("VERIFIED", bx0, row.y + 14, 0xFF7FD4FF, limit);
        String rating = item.likes() + (item.likes() == 1 ? " like" : " likes") + ", " + item.dislikes() + (item.dislikes() == 1 ? " dislike" : " dislikes");
        int metaX = authorLine(item.author(), item.authorRole(), textX, row.y + 38, 10);
        String meta = "·  v" + item.version() + "  ·  " + item.category() + "  ·  " + item.downloads() + (item.downloads() == 1 ? " download" : " downloads")
            + "  ·  " + rating + "  ·  " + dates(item)
            + (item.reports() > 0 ? "  ·  " + item.reports() + (item.reports() == 1 ? " report" : " reports") : "");
        text(fit(meta, Math.max(0, textX + room - metaX), 10, false), metaX, row.y + 38, 10, item.hidden() ? DANGER : MUTED, false);
        String second = !item.tags().isEmpty() ? tagLine(item.tags()) + (item.description().isEmpty() ? "" : "  ·  " + item.description())
            : item.description().isEmpty() ? "No description." : item.description();
        text(fit(second, room, 11, false), textX, row.y + 56, 11, mix(INK, MUTED, .35f), false);
        if (item.hidden()) text(fit("Hidden from the list after reports; share codes still work.", room, 10, false), textX, row.y + 80, 10, DANGER, false);

        // Top right: code and visibility.
        int bx = row.right() - actions - 16, by = row.y + 16;
        codeChip(new Box(bx, by, 112, 26), item.code());
        int vx = bx + 120;
        for (String visibility : KothCommunityConfigs.VISIBILITIES) {
            boolean current = visibility.equals(item.visibility());
            button(new Box(vx, by, 70, 26), visibilityLabel(visibility), current, () -> {
                if (current || item.id().equals(mineBusy)) return;
                mineBusy = item.id();
                KothCommunityConfigs.setVisibility(settings, item.id(), visibility).whenComplete((updated, failure) -> client.execute(() -> {
                    mineBusy = null;
                    if (failure != null) configNotice("Visibility", KothCommunityConfigs.message(failure), false);
                    else configNotice("Visibility", item.name() + " is now " + visibilityLabel(visibility).toLowerCase(Locale.ROOT), true);
                }));
            });
            vx += 74;
        }
        // Bottom right: panels and delete.
        int ly = row.y + 78;
        boolean open = item.id().equals(mineOpen);
        int lx = deleteLink(row.right() - 14, ly, item) - 6;
        lx = linkButton("Share code", lx, ly, accent, open && "share".equals(mineMode), () -> openMinePanel(item, "share")) - 6;
        lx = linkButton("Downloads", lx, ly, accent, open && "downloads".equals(mineMode), () -> openMinePanel(item, "downloads")) - 6;
        lx = linkButton("Versions", lx, ly, accent, open && "versions".equals(mineMode), () -> openMinePanel(item, "versions")) - 6;
        linkButton("Update", lx, ly, accent, open && "update".equals(mineMode), () -> openMinePanel(item, "update"));
    }

    private void openMinePanel(KothCommunityConfigs.Listing item, String mode) {
        if (item.id().equals(mineOpen) && mode.equals(mineMode)) { mineOpen = null; mineMode = null; edit = null; return; }
        mineOpen = item.id();
        mineMode = mode;
        edit = null;
        mineVersions = List.of();
        mineCodes = List.of();
        if (mode.equals("update")) {
            var names = List.copyOf(settings.preferences.profiles.keySet());
            String loaded = settings.preferences.loadedConfig;
            mineUpdateConfig = loaded != null && names.contains(loaded) ? loaded : names.isEmpty() ? null : names.getFirst();
            mineUpdateNote = "";
            return;
        }
        minePanelLoading = true;
        String id = item.id();
        if (mode.equals("downloads")) {
            mineDownloaders = null;
            KothCommunityConfigs.downloaders(settings, id).whenComplete((who, failure) -> client.execute(() -> {
                if (!id.equals(mineOpen)) return;
                minePanelLoading = false;
                if (failure != null) configNotice("Downloads", KothCommunityConfigs.message(failure), false);
                else mineDownloaders = who;
            }));
        } else if (mode.equals("versions")) {
            KothCommunityConfigs.versions(settings, id).whenComplete((list, failure) -> client.execute(() -> {
                if (!id.equals(mineOpen)) return;
                minePanelLoading = false;
                if (failure != null) configNotice("Versions", KothCommunityConfigs.message(failure), false);
                else mineVersions = list;
            }));
        } else reloadCodes(id);
    }

    private void reloadCodes(String id) {
        KothCommunityConfigs.shareCodes(settings, id).whenComplete((list, failure) -> client.execute(() -> {
            if (!id.equals(mineOpen)) return;
            minePanelLoading = false;
            if (failure != null) configNotice("Share codes", KothCommunityConfigs.message(failure), false);
            else mineCodes = list;
        }));
    }

    private int minePanelHeight() {
        if ("update".equals(mineMode)) return 48;
        if ("versions".equals(mineMode)) return 14 + 30 * Math.max(1, mineVersions.size());
        if ("downloads".equals(mineMode)) return 40 + 22 * (mineDownloaders == null ? 0 : Math.min(MAX_DOWNLOADERS, mineDownloaders.named().size()));
        return mineCodes.isEmpty() ? 66 : 50 + 28 * mineCodes.size();
    }

    protected void drawMinePanel(Box box, KothCommunityConfigs.Listing item) {
        plate(box, 8, alpha(INK, .035f), alpha(INK, .02f), alpha(accent, .22f));
        int x = box.x + 12, y = box.y + 10;
        boolean busy = item.id().equals(mineBusy);
        if ("update".equals(mineMode)) {
            String lead = "Upload as v" + (item.version() + 1) + " from";
            text(lead, x, y + 8, 10, MUTED, false);
            int fx = x + textWidth(lead, 10, false) + 8;
            var names = List.copyOf(settings.preferences.profiles.keySet());
            button(new Box(fx, y, 170, 28), mineUpdateConfig == null ? "No saved configs" : fit(mineUpdateConfig, 150, 11, true), false, () -> {
                if (names.isEmpty()) return;
                mineUpdateConfig = names.get((names.indexOf(mineUpdateConfig) + 1) % names.size());
            });
            Box note = new Box(fx + 178, y, Math.max(120, box.right() - 12 - 96 - fx - 186), 28);
            field("Community/versionNote", note, mineUpdateNote, "What changed? (optional)", value -> { if (value.length() <= 80) mineUpdateNote = value; },
                () -> edit = null, true);
            button(new Box(box.right() - 12 - 88, y, 88, 28), busy ? "..." : "Upload", true, () -> {
                if (busy || mineUpdateConfig == null) return;
                mineBusy = item.id();
                KothCommunityConfigs.uploadVersion(settings, item.id(), mineUpdateConfig, mineUpdateNote).whenComplete((version, failure) -> client.execute(() -> {
                    mineBusy = null;
                    if (failure != null) { configNotice("Update failed", KothCommunityConfigs.message(failure), false); return; }
                    configNotice("Config updated", item.name() + " is now v" + version + " · same code " + item.code(), true);
                    mineOpen = null;
                    edit = null;
                }));
            });
            return;
        }
        if ("downloads".equals(mineMode)) {
            var who = mineDownloaders;
            if (who == null) { text(minePanelLoading ? "Loading downloads..." : "Could not load downloads.", x, y + 6, 10, MUTED, false); return; }
            String head = who.players() == 0 ? "Nobody has downloaded it yet. Your own downloads don't count."
                : who.players() + (who.players() == 1 ? " player" : " players") + " downloaded it (each player counts once)"
                    + (who.unnamed() > 0 ? "  ·  " + who.unnamed() + " on an older KOTH without a name" : "");
            text(fit(head, box.w - 24, 10, true), x, y + 6, 10, INK, true);
            y += 28;
            int shown = 0;
            for (var player : who.named()) {
                if (shown++ >= MAX_DOWNLOADERS) break;
                plate(new Box(x, y + 4, 4, 4), 2, accent, accent, 0);
                text(player.name(), x + 12, y, 11, mix(INK, MUTED, .15f), true);
                text(ago(player.at()), x + 12 + textWidth(player.name(), 11, true) + 10, y + 1, 10, MUTED, false);
                y += 22;
            }
            if (who.named().size() > MAX_DOWNLOADERS) text("+" + (who.named().size() - MAX_DOWNLOADERS) + " more", box.right() - 80, box.y + 16, 10, MUTED, false);
            return;
        }
        if ("versions".equals(mineMode)) {
            if (minePanelLoading || mineVersions.isEmpty()) {
                text(minePanelLoading ? "Loading versions..." : "No versions kept.", x, y + 6, 10, MUTED, false);
                return;
            }
            for (var version : mineVersions) {
                boolean current = version.version() == item.version();
                String label = "v" + version.version() + (current ? "  (current)" : "") + "  ·  " + (version.note().isEmpty() ? "No note" : version.note())
                    + "  ·  " + ago(version.createdAt()) + (version.clientVersion().isEmpty() ? "" : "  ·  " + version.clientVersion());
                text(fit(label, box.w - 120, 10, current), x, y + 6, 10, current ? INK : mix(INK, MUTED, .35f), current);
                int number = version.version();
                button(new Box(box.right() - 12 - 84, y - 2, 84, 24), "Preview", false, () -> previewCommunity(item.code(), number));
                y += 30;
            }
            return;
        }
        // Share codes: open this config for a while or a number of uses, private ones too; revoke any time.
        text("Expires", x, y + 8, 10, MUTED, false);
        int cx = x + textWidth("Expires", 10, false) + 8;
        for (int hours : new int[]{1, 24, 168, 0}) {
            String label = hours == 0 ? "Never" : hours == 168 ? "7 d" : hours + " h";
            button(new Box(cx, y + 2, 54, 24), label, shareHours == hours, () -> shareHours = hours);
            cx += 58;
        }
        cx += 10;
        text("Uses", cx, y + 8, 10, MUTED, false);
        cx += textWidth("Uses", 10, false) + 8;
        for (int uses : new int[]{1, 5, 0}) {
            button(new Box(cx, y + 2, 44, 24), uses == 0 ? "Any" : Integer.toString(uses), shareUses == uses, () -> shareUses = uses);
            cx += 48;
        }
        button(new Box(box.right() - 12 - 108, y, 108, 28), busy ? "..." : "Create code", true, () -> {
            if (busy) return;
            mineBusy = item.id();
            KothCommunityConfigs.createShareCode(settings, item.id(), shareHours, shareUses).whenComplete((created, failure) -> client.execute(() -> {
                mineBusy = null;
                if (failure != null) { configNotice("Share code", KothCommunityConfigs.message(failure), false); return; }
                client.keyboard.setClipboard(created.code());
                configNotice("Share code copied", created.code(), true);
                if (item.id().equals(mineOpen)) reloadCodes(item.id());
            }));
        });
        y += 40;
        if (minePanelLoading && mineCodes.isEmpty()) { text("Loading codes...", x, y, 10, MUTED, false); return; }
        if (mineCodes.isEmpty()) {
            text(fit("No active share codes. Anyone with a code can import this config, even when it is private.", box.w - 24, 10, false),
                x, y, 10, alpha(MUTED, .8f), false);
            return;
        }
        for (var code : mineCodes) {
            codeChip(new Box(x, y - 4, 132, 22), code.code());
            String expires = code.expiresAt() == 0 ? "never expires" : "expires in " + until(code.expiresAt());
            String uses = code.usesLeft() < 0 ? "any number of uses" : code.usesLeft() + (code.usesLeft() == 1 ? " use left" : " uses left");
            text(expires + "  ·  " + uses, x + 142, y + 2, 10, MUTED, false);
            linkButton("Revoke", box.right() - 12, y - 2, DANGER, false, () ->
                KothCommunityConfigs.revokeShareCode(settings, code.code()).whenComplete((done, failure) -> client.execute(() -> {
                    if (failure != null) configNotice("Revoke failed", KothCommunityConfigs.message(failure), false);
                    else {
                        configNotice("Code revoked", code.code() + " no longer works", true);
                        mineCodes = mineCodes.stream().filter(other -> !other.code().equals(code.code())).toList();
                    }
                })));
            y += 28;
        }
    }

    /** Shown until a Worker URL is set: paste the workers.dev URL from koth-configs-api/README.md. */
    protected void drawCommunitySetup(Box box) {
        auxCard(box);
        text("Community server not set up", box.x + 16, box.y + 16, 14, INK, true);
        text("Deploy koth-configs-api (free Cloudflare Worker) and paste its URL here.", box.x + 16, box.y + 40, 11, MUTED, false);
        Box url = new Box(box.x + 16, box.y + 64, Math.max(200, box.w - 140), 30);
        field("Community/url", url, communityUrl, "https://koth-configs-api.your-name.workers.dev",
            value -> { if (value.length() <= 200) communityUrl = value.strip(); }, this::saveCommunityUrl, true);
        button(new Box(url.right() + 8, box.y + 64, 92, 30), "Save", true, this::saveCommunityUrl);
        text("Only the public URL is stored. No passwords or secrets are kept in the client.", box.x + 16, box.y + 106, 10, MUTED, false);
    }

    protected void saveCommunityUrl() {
        String url = communityUrl.strip().replaceAll("/+$", "");
        if (!url.startsWith("https://")) { configNotice("Community", "The URL must start with https://", false); return; }
        settings.preferences.communityApiUrl = url;
        settings.save();
        edit = null;
        configNotice("Community", "Server saved", true);
        communityRefresh(1);
    }

    // Implemented by a subclass layer.
    protected abstract void drawHudEditor(Box area);
}
