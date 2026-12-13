package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import dev.koth.client.KothClient;
import dev.koth.config.KothSettings;
import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * First launch: three quick steps (look, performance, menu key), skippable at any time with Skip or Esc.
 * Shown once; Settings › Run setup again opens it later.
 */
public final class KothOnboardingScreen extends Screen {
    private static final String[] QUALITY = {"Performance", "Balanced", "Ultra"};
    private static final String[] QUALITY_TEXT = {
        "No blur, glass or ambient light. Best for lower-end PCs.",
        "Glass without blur. Smooth on most PCs.",
        "Blur, glass, ambient light and every animation."};

    private record Hit(String key, int x, int y, int w, int h, Runnable action) {
        boolean contains(double px, double py) { return px >= x && py >= y && px < x + w && py < y + h; }
    }

    private final Screen parent;
    private final List<Hit> hits = new ArrayList<>();
    private int step;
    private boolean capturing;
    private long openedAt, stepAt, closingAt;

    public KothOnboardingScreen(Screen parent) {
        super(Text.literal("Welcome to KOTH Client"));
        this.parent = parent;
    }

    @Override protected void init() { if (openedAt == 0) KothUiSounds.panelOpen(); }
    @Override public boolean shouldPause() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    private static KothSettings settings() { return KothClient.settings(); }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        beginFrame();
        background(g, width, height, mouseX, mouseY);
    }

    private float since(long at, double seconds) {
        return ease((System.nanoTime() - at) / 1e9 / seconds);
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        if (openedAt == 0) openedAt = stepAt = now;
        var settings = settings();
        if (settings == null) { client.setScreen(parent); return; }
        float closing = closingAt == 0 ? 0 : since(closingAt, .22);
        if (closing >= 1) { client.setScreen(parent); return; }
        float fade = since(openedAt, .35) * (1 - closing);
        float stepIn = since(stepAt, .3);
        hits.clear();
        var type = type();
        var paint = paint();
        int accent = accent();
        g.fill(0, 0, width, height, alpha(0xFF05030A, .5f * fade));

        int pw = Math.min(460, width - 40), ph = Math.min(276, height - 40);
        int px = width / 2 - pw / 2, py = height / 2 - ph / 2;
        int op = Math.round(255 * fade);
        paint.fadingPanel(g, px, py, pw, ph, 12, 0xD80E0A16, 0x30FFFFFF, op);

        // Header: title, step dots, Skip.
        type.draw(g, "Welcome to KOTH Client", px + 18, py + 16, 16, alpha(INK, fade), true);
        String subtitle = switch (step) {
            case 0 -> "Pick a look. You can change it any time in Themes.";
            case 1 -> "How much eye candy should the interface use?";
            default -> "Which key opens the KOTH menu?";
        };
        type.draw(g, subtitle, px + 18, py + 38, 9, alpha(MUTED, fade), false);
        for (int i = 0; i < 3; i++) {
            int color = i == step ? accent : i < step ? mix(accent, 0xFF140E1E, .45f) : 0x40FFFFFF;
            paint.fadingPanel(g, px + 18 + i * 14, py + 54, i == step ? 10 : 6, 6, 3, color, 0, op);
        }
        String skip = "Skip";
        int sw = type.width(skip, 9, true) + 16;
        Hit skipHit = new Hit("onboard.skip", px + pw - sw - 12, py + 14, sw, 20, this::finish);
        float skipHover = hover("onboard.skip", skipHit.contains(mouseX, mouseY));
        type.draw(g, skip, skipHit.x + 8, skipHit.y + 6, 9, alpha(mix(MUTED, INK, skipHover), fade), true);
        hits.add(skipHit);

        int bodyX = px + 18, bodyY = py + 72, bodyW = pw - 36, bodyH = ph - 72 - 48;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(14 * (1 - stepIn), 0);
        float bodyFade = fade * stepIn;
        switch (step) {
            case 0 -> themes(g, settings, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY, bodyFade);
            case 1 -> quality(g, settings, bodyX, bodyY, bodyW, mouseX, mouseY, bodyFade);
            default -> menuKey(g, bodyX, bodyY, bodyW, mouseX, mouseY, bodyFade);
        }
        g.getMatrices().popMatrix();

        // Footer: Back and Next / Finish.
        int by = py + ph - 38;
        if (step > 0) footerButton(g, "onboard.back", "Back", px + 18, by, 80, mouseX, mouseY, false, fade, () -> go(step - 1));
        footerButton(g, "onboard.next", step == 2 ? "Finish" : "Next", px + pw - 18 - 100, by, 100, mouseX, mouseY, true, fade,
            () -> { if (step == 2) finish(); else go(step + 1); });
    }

    private void themes(DrawContext g, KothSettings settings, int x, int y, int w, int h, int mx, int my, float fade) {
        var type = type();
        var paint = paint();
        var catalog = KothClient.catalog();
        if (catalog == null) return;
        var entries = new ArrayList<>(catalog.themes().entrySet());
        int cols = Math.max(2, Math.min(4, w / 100)), gap = 8;
        int cw = (w - gap * (cols - 1)) / cols, ch = 34;
        int maxRows = Math.max(1, (h + gap) / (ch + gap));
        for (int i = 0; i < entries.size() && i < cols * maxRows; i++) {
            var entry = entries.get(i);
            var palette = entry.getValue();
            int color = color(palette.get(1).getAsString());
            int cx = x + (i % cols) * (cw + gap), cy = y + (i / cols) * (ch + gap);
            boolean selected = entry.getKey().equals(settings.preferences.dashboardTheme);
            boolean hovered = mx >= cx && my >= cy && mx < cx + cw && my < cy + ch;
            float hv = hover("onboard.theme." + entry.getKey(), hovered);
            int op = Math.round(255 * fade);
            paint.fadingPanel(g, cx, cy, cw, ch, 7, mix(0xE0140E1E, color, .12f + .12f * hv), selected ? color : alpha(0xFFFFFFFF, .14f + .2f * hv), op);
            paint.fadingPanel(g, cx + 8, cy + 11, 12, 12, 6, color, 0x46FFFFFF, op);
            type.draw(g, type.fit(palette.getFirst().getAsString(), cw - 34, 9, true), cx + 26, cy + 13, 9, alpha(INK, fade), true);
            hits.add(new Hit("onboard.theme." + entry.getKey(), cx, cy, cw, ch, () -> {
                settings.preferences.dashboardTheme = entry.getKey();
                settings.preferences.dashboardAccent = color;
                settings.preferences.customAccent = 0;
                settings.save();
                hueShift();
            }));
        }
    }

    private void quality(DrawContext g, KothSettings settings, int x, int y, int w, int mx, int my, float fade) {
        var type = type();
        var paint = paint();
        int accent = accent();
        int current = currentQuality(settings.preferences);
        int gap = 8, cw = (w - gap * 2) / 3, ch = 116;
        for (int i = 0; i < 3; i++) {
            int cx = x + i * (cw + gap);
            boolean selected = i == current;
            boolean hovered = mx >= cx && my >= y && mx < cx + cw && my < y + ch;
            float hv = hover("onboard.quality." + i, hovered);
            int op = Math.round(255 * fade);
            paint.fadingPanel(g, cx, y, cw, ch, 8, mix(0xE0140E1E, accent, selected ? .2f : .06f * hv), selected ? accent : alpha(0xFFFFFFFF, .14f + .2f * hv), op);
            type.draw(g, QUALITY[i], cx + 10, y + 12, 11, alpha(INK, fade), true);
            int ty = y + 32;
            for (String line : wrap(QUALITY_TEXT[i], cw - 20)) {
                type.draw(g, line, cx + 10, ty, 8, alpha(MUTED, fade), false);
                ty += 11;
            }
            int index = i;
            hits.add(new Hit("onboard.quality." + i, cx, y, cw, ch, () -> {
                applyQuality(settings.preferences, index);
                settings.save();
            }));
        }
    }

    private void menuKey(DrawContext g, int x, int y, int w, int mx, int my, float fade) {
        var type = type();
        var paint = paint();
        int accent = accent();
        var binding = openBinding();
        String key = capturing ? "Press a key…" : binding == null ? "Right Shift" : binding.getBoundKeyLocalizedText().getString();
        int kw = 220, kh = 44, kx = x + w / 2 - kw / 2, ky = y + 22;
        boolean hovered = mx >= kx && my >= ky && mx < kx + kw && my < ky + kh;
        float hv = hover("onboard.key", hovered);
        int op = Math.round(255 * fade);
        paint.fadingPanel(g, kx, ky, kw, kh, 9, mix(0xE0140E1E, accent, capturing ? .25f : .08f * hv), capturing || hv > .5f ? accent : 0x30FFFFFF, op);
        type.draw(g, key, kx + kw / 2 - type.width(key, 13, true) / 2, ky + 15, 13, alpha(capturing ? accent : INK, fade), true);
        String hint = capturing ? "Esc keeps the current key" : "Click, then press the key you want. F7 always works too.";
        type.draw(g, hint, x + w / 2 - type.width(hint, 8, false) / 2, ky + kh + 12, 8, alpha(MUTED, fade), false);
        hits.add(new Hit("onboard.key", kx, ky, kw, kh, () -> capturing = true));
    }

    private void footerButton(DrawContext g, String key, String label, int x, int y, int w, int mx, int my, boolean primary,
                              float fade, Runnable action) {
        var type = type();
        var paint = paint();
        int accent = accent();
        int h = 24;
        boolean hovered = mx >= x && my >= y && mx < x + w && my < y + h;
        float hv = hover(key, hovered);
        int op = Math.round(255 * fade);
        if (primary) {
            paint.fadingPanel(g, x, y, w, h, 7, accent, 0x40FFFFFF, op);
            if (hv > .01f) paint.fadingPanel(g, x, y, w, h, 7, mix(accent, 0xFFFFFFFF, .16f), 0x66FFFFFF, Math.round(op * hv));
        } else {
            button(g, key, x, y, w, h, hovered, false, true, fade);
        }
        type.draw(g, label, x + w / 2 - type.width(label, 10, true) / 2, y + 7, 10, alpha(primary ? 0xFFFFFFFF : INK, fade), true);
        hits.add(new Hit(key, x, y, w, h, action));
    }

    private List<String> wrap(String text, int max) {
        var type = type();
        var lines = new ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (type.width(candidate, 8, false) > max && !line.isEmpty()) { lines.add(line.toString()); line = new StringBuilder(word); }
            else line = new StringBuilder(candidate);
        }
        if (!line.isEmpty()) lines.add(line.toString());
        return lines;
    }

    private static int color(String hex) {
        try { return 0xFF000000 | Integer.parseInt(hex.replace("#", "").substring(0, 6), 16); }
        catch (RuntimeException invalid) { return accent(); }
    }

    // ---- choices ------------------------------------------------------------------------------

    private static int currentQuality(KothSettings.Preferences prefs) {
        if (prefs.frosted && prefs.ambient) return 2;
        return prefs.translucent ? 1 : 0;
    }

    private static void applyQuality(KothSettings.Preferences prefs, int index) {
        switch (index) {
            case 0 -> { prefs.frosted = false; prefs.translucent = false; prefs.ambient = false; prefs.motion = false; }
            case 1 -> { prefs.frosted = false; prefs.translucent = true; prefs.ambient = false; prefs.motion = true; }
            default -> { prefs.frosted = true; prefs.translucent = true; prefs.ambient = true; prefs.motion = true; }
        }
    }

    private KeyBinding openBinding() {
        for (KeyBinding binding : client.options.allKeys) if (binding.getId().equals("key.kothclient.open")) return binding;
        return null;
    }

    private void go(int next) {
        capturing = false;
        step = Math.clamp(next, 0, 2);
        stepAt = System.nanoTime();
        KothUiSounds.click();
    }

    private void finish() {
        if (closingAt != 0) return;
        closingAt = System.nanoTime();
        capturing = false;
        var settings = settings();
        if (settings != null) {
            settings.preferences.onboarded = true;
            settings.save();
        }
        KothUiSounds.panelClose();
    }

    // ---- input --------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(click, doubled);
        for (Hit hit : List.copyOf(hits)) {
            if (!hit.contains(click.x(), click.y())) continue;
            if (!hit.key().startsWith("onboard.next") && !hit.key().startsWith("onboard.back")) KothUiSounds.click();
            hit.action().run();
            return true;
        }
        capturing = false;
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (capturing) {
            capturing = false;
            if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_UNKNOWN) {
                var binding = openBinding();
                if (binding != null) {
                    binding.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(key));
                    KeyBinding.updateKeysByCode();
                    client.options.write();
                }
                KothUiSounds.keyLatch();
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) { finish(); return true; }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_RIGHT) {
            if (step == 2) finish(); else go(step + 1);
            return true;
        }
        if ((key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_BACKSPACE) && step > 0) { go(step - 1); return true; }
        return super.keyPressed(input);
    }
}
