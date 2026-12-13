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
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource.Font;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import dev.koth.client.KothClient;

public final class KothScreen extends Screen {
    private static final int WIDTH = 488;
    private static final int HEIGHT = 224;
    private static final int PANEL = 152;
    private static final int HEADER = 33;
    private static final int ROW = 28;
    private static final int INK = 0xFFF4F4EB;
    private static final int MUTED = 0xFFB5BDB2;
    private static final int LINE = 0xFF46574C;
    private static final Font REGULAR = new Font(id("regular"));
    private static final Font SEMIBOLD = new Font(id("semibold"));
    private static final Identifier SUMMIT = iconId("summit");

    private enum Section {
        OVERVIEW("Inicio", "overview", 1),
        APPEARANCE("Apariencia", "appearance", 4),
        CONTROLS("Controles", "controls", 3);

        public final String label;
        public final Identifier icon;
        public final int rows;

        Section(String label, String icon, int rows) {
            this.label = label;
            this.icon = iconId(icon);
            this.rows = rows;
        }
    }

    private static final class Panel {
        public final Section section;
        public float x;
        public float y = 50;
        public boolean expanded = true;
        public float from = 1;
        public long changed;

        public Panel(Section section) {
            this.section = section;
            x = 4 + section.ordinal() * 164;
        }
    }

    private final KothSettings settings;
    private final java.util.List<Panel> panels = new java.util.ArrayList<>();
    private final long opened = System.nanoTime();
    private long closing;
    private Panel grabbed;
    private double grabX;
    private double grabY;
    private boolean moved;

    public KothScreen(KothSettings settings) {
        super(Text.literal("KOTH Client"));
        this.settings = settings;
        for (Section section : Section.values()) {
            panels.add(new Panel(section));
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext graphics, int mouseX, int mouseY, float delta) {
        if (settings.preferences.dim) {
            graphics.fill(0, 0, width, height, 0x31090D0B);
        }
    }

    @Override
    public void render(DrawContext graphics, int mouseX, int mouseY, float delta) {
        if (closing != 0 && progress(closing, 130) >= 1) {
            super.close();
            return;
        }
        float scale = scale();
        double x = (mouseX - left()) / scale;
        double y = (mouseY - top()) / scale;
        Panel hovered = panelAt(x, y);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(left(), top());
            pose.scale(scale, scale);
            icon(graphics, SUMMIT, 4, 6, 25);
            text(graphics, "KOTH CLIENT", 34, 9, INK, true);
            text(graphics, "Fabric 1.21.11", 34, 22, MUTED, false);
            for (Panel panel : panels) {
                graphics.createNewRootLayer();
                drawPanel(graphics, panel, panel == hovered ? x - panel.x : -1, y - panel.y);
            }
        } finally {
            pose.popMatrix();
        }
    }

    private void drawPanel(DrawContext graphics, Panel panel, double mouseX, double mouseY) {
        int body = bodyHeight(panel);
        var pose = graphics.getMatrices();
        pose.pushMatrix();
        try {
            pose.translate(panel.x, panel.y);
            graphics.fill(2, 3, PANEL + 2, HEADER + body + 3, 0x3A080B09);
            graphics.fillGradient(0, 0, PANEL, HEADER, 0xF33A4B40, 0xF2223028);
            graphics.fill(0, 0, PANEL, 1, accent());
            icon(graphics, panel.section.icon, 9, 7, 19);
            text(graphics, panel.section.label, 34, 12, INK, true);
            graphics.fill(133, 16, 142, 17, accent());
            if (!panel.expanded) {
                graphics.fill(137, 12, 138, 21, accent());
            }
            if (body > 0) {
                graphics.enableScissor(0, HEADER, PANEL, HEADER + body);
                try {
                    drawRows(graphics, panel, mouseX, mouseY);
                } finally {
                    graphics.disableScissor();
                }
            }
        } finally {
            pose.popMatrix();
        }
    }

    private void drawRows(DrawContext graphics, Panel panel, double mouseX, double mouseY) {
        for (int row = 0; row < panel.section.rows; row++) {
            int y = HEADER + row * ROW;
            boolean hover = panel.section == Section.APPEARANCE && inside(mouseX, mouseY, 0, y, PANEL, ROW);
            graphics.fill(0, y, PANEL, y + ROW, hover ? 0xF13A4D41 : 0xEB26352D);
            graphics.fill(8, y, PANEL - 8, y + 1, LINE);
            switch (panel.section) {
                case OVERVIEW -> {
                    text(graphics, "Rendimiento", 10, y + 10, INK, false);
                    text(graphics, client.getCurrentFps() + " FPS", 106, y + 10, accent(), true);
                }
                case APPEARANCE -> {
                    if (row == 0) {
                        text(graphics, "Tema", 10, y + 10, INK, false);
                        text(graphics, settings.themeName(), 57, y + 10, accent(), true);
                        break;
                    }
                    String label = switch (row) {
                        case 1 -> "Atenuar fondo";
                        case 2 -> "Animaciones";
                        default -> "Mostrar HUD";
                    };
                    boolean enabled = switch (row) {
                        case 1 -> settings.preferences.dim;
                        case 2 -> settings.preferences.motion;
                        default -> settings.preferences.showHud;
                    };
                    text(graphics, label, 10, y + 10, INK, false);
                    graphics.fill(121, y + 9, 143, y + 20, enabled ? accent() : LINE);
                    int thumb = enabled ? 134 : 123;
                    graphics.fill(thumb, y + 11, thumb + 7, y + 18, enabled ? 0xFF20372A : INK);
                }
                case CONTROLS -> {
                    text(graphics, row == 0 ? "Open" : row == 1 ? "Close" : "Edit HUD", 10, y + 10, INK, false);
                    text(graphics, row == 0 ? "Right Shift" : row == 1 ? "Esc" : "Chat + wheel", 76, y + 10, accent(), true);
                }
            }
        }
    }

    private Panel panelAt(double x, double y) {
        for (int index = panels.size() - 1; index >= 0; index--) {
            Panel panel = panels.get(index);
            if (inside(x, y, panel.x, panel.y, PANEL, HEADER + bodyHeight(panel))) {
                return panel;
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing != 0) {
            return true;
        }
        double x = (click.x() - left()) / scale();
        double y = (click.y() - top()) / scale();
        Panel panel = panelAt(x, y);
        if (panel == null) {
            return super.mouseClicked(click, doubled);
        }
        double rowY = y - panel.y - HEADER;
        if (rowY < 0 && click.modifiers() == 1) {
            toggle(panel);
            return true;
        }
        if (panel.expanded && panel.section == Section.APPEARANCE && rowY >= 0 && rowY < ROW
                && (click.modifiers() == 0 || click.modifiers() == 1)) {
            settings.cycleTheme(click.modifiers() == 0 ? 1 : -1);
            return true;
        }
        if (click.modifiers() != 0) {
            return super.mouseClicked(click, doubled);
        }
        if (rowY < 0) {
            panels.remove(panel);
            panels.add(panel);
            grabbed = panel;
            grabX = x - panel.x;
            grabY = y - panel.y;
            moved = false;
        } else if (panel.expanded && panel.section == Section.APPEARANCE) {
            switch ((int) (rowY / ROW)) {
                case 1 -> settings.preferences.dim = !settings.preferences.dim;
                case 2 -> settings.preferences.motion = !settings.preferences.motion;
                case 3 -> settings.preferences.showHud = !settings.preferences.showHud;
                default -> { return true; }
            }
            settings.save();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (grabbed == null || click.modifiers() != 0) {
            return super.mouseDragged(click, offsetX, offsetY);
        }
        float x = (float) ((click.x() - left()) / scale() - grabX);
        float y = (float) ((click.y() - top()) / scale() - grabY);
        moved |= Math.abs(x - grabbed.x) + Math.abs(y - grabbed.y) > 2;
        if (moved) {
            grabbed.x = Math.clamp(x, 0, WIDTH - PANEL);
            grabbed.y = Math.clamp(y, 40, HEIGHT - HEADER - grabbed.section.rows * ROW - 4);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (grabbed == null || click.modifiers() != 0) {
            return super.mouseReleased(click);
        }
        if (!moved) {
            toggle(grabbed);
        }
        grabbed = null;
        return true;
    }

    private void toggle(Panel panel) {
        panel.from = expansion(panel);
        panel.expanded = !panel.expanded;
        panel.changed = System.nanoTime();
    }

    private float expansion(Panel panel) {
        float target = panel.expanded ? 1 : 0;
        return panel.from + (target - panel.from) * progress(panel.changed, 180);
    }

    private int bodyHeight(Panel panel) {
        return Math.round(panel.section.rows * ROW * expansion(panel));
    }

    @Override
    public void close() {
        if (!settings.preferences.motion) {
            super.close();
        } else if (closing == 0) {
            closing = System.nanoTime();
        }
    }

    private float progress(long start, int durationMs) {
        if (!settings.preferences.motion || start == 0) {
            return 1;
        }
        float elapsed = Math.min(1, (System.nanoTime() - start) / (durationMs * 1_000_000F));
        float remaining = 1 - elapsed;
        return 1 - remaining * remaining * remaining;
    }

    private float scale() {
        return Math.max(0.01F, Math.min(1.15F, Math.min((width - 16F) / WIDTH, (height - 20F) / HEIGHT)));
    }

    private float left() {
        return (width - WIDTH * scale()) / 2;
    }

    private float top() {
        float offset = closing == 0 ? -8 * (1 - progress(opened, 240)) : -14 * progress(closing, 130);
        return (height - HEIGHT * scale()) / 2 + offset;
    }

    private int accent() {
        return settings.accent();
    }

    private void text(DrawContext graphics, String text, int x, int y, int color, boolean strong) {
        var value = Text.literal(text)
            .setStyle(Style.EMPTY.withFont(strong ? SEMIBOLD : REGULAR));
        graphics.drawText(textRenderer, value, x, y, color, false);
    }

    private static void icon(DrawContext graphics, Identifier texture, int x, int y, int size) {
        graphics.drawTexture(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, size, size, size, size);
    }

    private static boolean inside(double x, double y, float left, float top, float width, float height) {
        return x >= left && y >= top && x < left + width && y < top + height;
    }

    private static Identifier iconId(String name) {
        return id("textures/gui/" + name + ".png");
    }

    private static Identifier id(String path) {
        return Identifier.of("kothclient", path);
    }
}
