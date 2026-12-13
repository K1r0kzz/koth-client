package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.koth.client.KothClient;
import dev.koth.ui.KothUiSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.lwjgl.glfw.GLFW;

/**
 * The full changelog, opened from the "What's new" card or the dock: every version as a glass card with its
 * sections and items, sliding in one after another over the menu sky. Smooth scrolling; "Back to menu" or Esc closes.
 */
public final class KothChangelogScreen extends Screen {
    private static final Matrix3x2f ITALIC = new Matrix3x2f(1, 0, -.21f, 1, 0, 0);

    /** One laid-out line of the changelog. */
    private record Line(Kind kind, String text, String extra, int height, int block) {}
    private enum Kind { VERSION, SECTION, ITEM, GAP }

    private final Screen parent;
    private final List<JsonObject> versions = new ArrayList<>();
    private List<Line> lines = List.of();
    private int laidOutWidth = -1;
    private float scroll, scrollTarget;
    private int contentHeight;
    private long openedAt, lastFrame, closingAt;
    private float buttonHover;

    public KothChangelogScreen(Screen parent) {
        super(Text.literal("What's new"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        versions.clear();
        try (var reader = client.getResourceManager().getResource(Identifier.of("kothclient", "whats-new.json")).orElseThrow().getReader()) {
            var json = JsonParser.parseReader(reader).getAsJsonObject();
            if (json.has("versions")) json.getAsJsonArray("versions").forEach(v -> versions.add(v.getAsJsonObject()));
        } catch (Exception missing) {
            versions.clear();
        }
        laidOutWidth = -1;
        if (openedAt == 0) KothUiSounds.panelOpen();
    }

    @Override public boolean shouldPause() { return false; }

    // ------------------------------------------------------------------ layout

    private int panelWidth() { return Math.min(440, width - 40); }

    private void layout(int textWidth) {
        if (textWidth == laidOutWidth) return;
        laidOutWidth = textWidth;
        var type = type();
        var out = new ArrayList<Line>();
        int block = 0;
        for (var version : versions) {
            String name = version.has("version") ? version.get("version").getAsString() : "";
            String date = version.has("date") ? version.get("date").getAsString() : "";
            String headline = version.has("headline") ? version.get("headline").getAsString() : "";
            out.add(new Line(Kind.VERSION, name + "\u0000" + headline, date, 40, block));
            if (version.has("sections")) {
                for (var sectionElement : version.getAsJsonArray("sections")) {
                    var section = sectionElement.getAsJsonObject();
                    block++;
                    out.add(new Line(Kind.SECTION, section.get("name").getAsString().toUpperCase(java.util.Locale.ROOT), "", 18, block));
                    for (var item : section.getAsJsonArray("items")) {
                        List<String> wrapped = wrap(item.getAsString(), textWidth - 16, 9);
                        for (int i = 0; i < wrapped.size(); i++) {
                            out.add(new Line(Kind.ITEM, wrapped.get(i), i == 0 ? "bullet" : "", 12, block));
                        }
                        out.add(new Line(Kind.GAP, "", "", 3, block));
                    }
                }
            }
            block++;
            out.add(new Line(Kind.GAP, "", "", 22, block));
        }
        lines = out;
        contentHeight = out.stream().mapToInt(Line::height).sum();
    }

    private List<String> wrap(String text, int max, int size) {
        var type = type();
        var result = new ArrayList<String>();
        var line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (type.width(candidate, size, false) > max && !line.isEmpty()) {
                result.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) result.add(line.toString());
        return result;
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        beginFrame();
        background(g, width, height, mouseX, mouseY);
    }

    private float intro(double delay) {
        double t = (System.nanoTime() - openedAt) / 1e9;
        return (float)(1 - Math.pow(1 - Math.clamp((t - delay) / .45, 0, 1), 4));
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        if (openedAt == 0) openedAt = now;
        float dt = lastFrame == 0 ? 0 : Math.min(.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        var type = type();
        var paint = paint();
        int accent = accent();
        float closing = closingAt == 0 ? 0 : ease((now - closingAt) / 1e9 / .22);
        if (closing >= 1) { client.setScreen(parent); return; }
        float fade = 1 - closing;

        g.fill(0, 0, width, height, alpha(0xFF05030A, .45f * intro(0) * fade));

        int pw = panelWidth();
        int px = width / 2 - pw / 2;
        int headerY = 18;

        // ---- header
        float ha = intro(0) * fade;
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(0, 8 * (1 - intro(0)));
        KothMenuSprites.draw(g, KothMenuSprites.Sprite.SPARKLE, px + 7, headerY + 9, 12, alpha(accent, ha));
        KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, px + 7, headerY + 9, 5, alpha(0xFFFFFFFF, ha));
        type.draw(g, "What's new", px + 18, headerY, 20, alpha(INK, ha), true);
        italic(g, "Everything that changed in KOTH Client", px + 19, headerY + 23, 9, alpha(mix(MUTED, accent, .3f), ha));
        g.getMatrices().popMatrix();

        // ---- scrolling glass panel
        int top = headerY + 42, bottom = height - 46;
        int viewH = Math.max(40, bottom - top);
        float pa = intro(.08) * fade;
        paint.fadingPanel(g, px, top, pw, viewH, 10, 0xCC0E0A16, 0x26FFFFFF, Math.round(255 * pa));
        int innerX = px + 16, innerW = pw - 32;
        layout(innerW);
        int maxScroll = Math.max(0, contentHeight + 24 - viewH);
        scrollTarget = Math.clamp(scrollTarget, 0, maxScroll);
        scroll += (scrollTarget - scroll) * (1 - (float)Math.exp(-dt * 14));

        g.enableScissor(px + 1, top + 1, px + pw - 1, top + viewH - 1);
        float y = top + 14 - scroll;
        for (var line : lines) {
            float la = intro(.14 + Math.min(line.block, 14) * .045) * fade;
            if (y + line.height > top - 20 && y < top + viewH + 20 && la > .01f) {
                g.getMatrices().pushMatrix();
                g.getMatrices().translate(14 * (1 - la), y);
                drawLine(g, line, innerX, innerW, la, accent);
                g.getMatrices().popMatrix();
            }
            y += line.height;
        }
        g.disableScissor();
        // Soft fades at the top and bottom of the scrolling area.
        g.fillGradient(px + 1, top + 1, px + pw - 1, top + 14, alpha(0xFF0E0A16, .9f * pa), 0x000E0A16);
        g.fillGradient(px + 1, top + viewH - 16, px + pw - 1, top + viewH - 1, 0x000E0A16, alpha(0xFF0E0A16, .9f * pa));

        // Scrollbar.
        if (maxScroll > 0) {
            int trackH = viewH - 20;
            int thumbH = Math.max(18, Math.round(trackH * viewH / (float)(contentHeight + 24)));
            float pos = scroll / maxScroll;
            paint.fadingPanel(g, px + pw - 7, top + 10, 3, trackH, 1, 0x22FFFFFF, 0, Math.round(255 * pa));
            g.getMatrices().pushMatrix();
            g.getMatrices().translate(0, (trackH - thumbH) * pos);
            paint.fadingPanel(g, px + pw - 7, top + 10, 3, thumbH, 1, alpha(accent, .9f), 0, Math.round(255 * pa));
            g.getMatrices().popMatrix();
        }

        // ---- back button
        int bw = 150, bh = 26, bx = width / 2 - bw / 2, by = height - 36;
        boolean hovered = mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + bh;
        buttonHover = hover("changelog.back", hovered);
        float ba = intro(.3) * fade;
        int op = Math.round(255 * ba);
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(0, 10 * (1 - intro(.3)) - 1.5f * buttonHover);
        if (buttonHover > .01f) paint.fadingPanel(g, bx - 4, by - 2, bw + 8, bh + 8, 10, alpha(accent, .18f), 0, Math.round(op * buttonHover));
        paint.fadingPanel(g, bx, by, bw, bh, 7, accent, 0x40FFFFFF, op);
        if (buttonHover > .01f) paint.fadingPanel(g, bx, by, bw, bh, 7, mix(accent, 0xFFFFFFFF, .16f), 0x66FFFFFF, Math.round(op * buttonHover));
        String label = "Back to menu";
        type.draw(g, label, bx + bw / 2 - type.width(label, 10, true) / 2, by + 8, 10, alpha(0xFFFFFFFF, ba), true);
        g.getMatrices().popMatrix();
    }

    private void drawLine(DrawContext g, Line line, int x, int w, float a, int accent) {
        var type = type();
        var paint = paint();
        switch (line.kind) {
            case VERSION -> {
                String[] parts = line.text.split("\u0000", 2);
                String name = parts[0], headline = parts.length > 1 ? parts[1] : "";
                int pillW = type.width(name, 9, true) + 14;
                paint.fadingPanel(g, x, 2, pillW, 15, 7, accent, 0x40FFFFFF, Math.round(255 * a));
                type.draw(g, name, x + 7, 5, 9, alpha(0xFFFFFFFF, a), true);
                type.draw(g, line.extra, x + w - type.width(line.extra, 8, false), 6, 8, alpha(MUTED, a), false);
                type.draw(g, headline, x, 21, 14, alpha(INK, a), true);
            }
            case SECTION -> {
                type.draw(g, line.text, x, 6, 8, alpha(mix(accent, INK, .25f), a), true);
                int tw = type.width(line.text, 8, true);
                for (int i = 0; i < 40; i++) {
                    float f = 1 - i / 40f;
                    g.fill(x + tw + 8 + i, 10, x + tw + 9 + i, 11, alpha(accent, .45f * a * f * f));
                }
            }
            case ITEM -> {
                if ("bullet".equals(line.extra)) KothMenuSprites.draw(g, KothMenuSprites.Sprite.DOT, x + 4, 5.5f, 3.2f, alpha(accent, a));
                type.draw(g, line.text, x + 14, 0, 9, alpha(mix(MUTED, INK, .6f), a), false);
            }
            case GAP -> {}
        }
    }

    private void italic(DrawContext g, String text, float x, float y, int size, int color) {
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(x, y + size);
        m.mul(ITALIC);
        type().draw(g, text, 0, -size, size, color, false);
        m.popMatrix();
    }

    // ------------------------------------------------------------------ input

    private void back() {
        if (closingAt != 0) return;
        closingAt = System.nanoTime();
        KothUiSounds.panelClose();
        var settings = KothClient.settings();
        if (settings != null) {
            String version = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("kothclient")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
            settings.preferences.seenChangelog = version;
            settings.save();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        scrollTarget -= (float)vertical * 28;
        return true;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int bw = 150, bh = 26, bx = width / 2 - bw / 2, by = height - 36;
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && click.x() >= bx && click.x() < bx + bw && click.y() >= by && click.y() < by + bh) {
            KothUiSounds.click();
            back();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE) { back(); return true; }
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_PAGE_DOWN) { scrollTarget += key == GLFW.GLFW_KEY_DOWN ? 28 : 160; return true; }
        if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_PAGE_UP) { scrollTarget -= key == GLFW.GLFW_KEY_UP ? 28 : 160; return true; }
        return super.keyPressed(input);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
}
