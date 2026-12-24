package dev.koth.ui.menu;

import static dev.koth.ui.menu.KothMenuStyle.*;

import dev.koth.ui.preview.PreviewAvatar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.util.Identifier;

/**
 * KOTH pause menu: next to the vanilla buttons, a glass card with the session (where you are, ping, time played,
 * position, biome, FPS) and your own player in 3D on the other side. Purely drawn on top; the buttons are untouched.
 */
public final class KothPauseOverlay {
    private static final Identifier LOGO = Identifier.of("kothclient", "textures/gui/summit.png");
    /** When the current world or server was joined (set on join). */
    public static long joinedAt;
    private static GameMenuScreen shownFor;
    private static long openedAt;

    private KothPauseOverlay() {}

    public static void render(GameMenuScreen screen, DrawContext g, int mouseX, int mouseY) {
        var client = MinecraftClient.getInstance();
        if (!screen.shouldShowMenu() || client.player == null || client.world == null || !KothMenus.styled()) return;
        int width = screen.width, height = screen.height;
        // Next to the vanilla buttons, so it follows the GUI scale like them; only skipped when there is no room at all.
        if (width < 470 || height < 240) return;
        long now = System.nanoTime();
        if (shownFor != screen) { shownFor = screen; openedAt = now; }
        float in = ease((now - openedAt) / 1e9 / .35);
        var type = type();
        var paint = paint();
        int accent = accent();

        // ---- session card, left
        List<String[]> rows = new ArrayList<>();
        var server = client.getCurrentServerEntry();
        rows.add(new String[]{"Playing", client.isInSingleplayer() ? "Singleplayer" : server == null ? "Server" : dev.koth.module.KothStreamer.address(server.address)});
        var entry = client.getNetworkHandler() == null ? null : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        if (!client.isInSingleplayer() && entry != null) rows.add(new String[]{"Ping", entry.getLatency() + " ms"});
        if (joinedAt > 0) {
            long seconds = (System.currentTimeMillis() - joinedAt) / 1000;
            rows.add(new String[]{"Session", seconds >= 3600 ? String.format(Locale.ROOT, "%dh %02dm", seconds / 3600, seconds / 60 % 60)
                : String.format(Locale.ROOT, "%dm %02ds", seconds / 60, seconds % 60)});
        }
        var pos = client.player.getBlockPos();
        rows.add(new String[]{"Position", pos.getX() + "  " + pos.getY() + "  " + pos.getZ()});
        String biome = client.world.getBiome(pos).getKey().map(key -> pretty(key.getValue().getPath())).orElse("Unknown");
        rows.add(new String[]{"Biome", biome});
        rows.add(new String[]{"FPS", String.valueOf(client.getCurrentFps())});

        int cw = Math.min(150, width / 2 - 120), ch = 44 + rows.size() * 15 + 8;
        int cx = Math.max(10, width / 2 - 102 - 24 - cw), cy = height / 2 - ch / 2;
        var m = g.getMatrices();
        m.pushMatrix();
        m.translate(-16 * (1 - in), 0);
        paint.fadingPanel(g, cx, cy, cw, ch, 10, 0xCC0E0A16, 0x26FFFFFF, Math.round(255 * in));
        g.drawTexture(RenderPipelines.GUI_TEXTURED, LOGO, cx + 10, cy + 10, 0, 0, 18, 18, 128, 128, 128, 128, alpha(0xFFFFFFFF, in));
        dev.koth.ui.KothFestiveLogo.hat(g, cx + 10, cy + 10, 18, in);
        type.draw(g, "Paused", cx + 34, cy + 10, 12, alpha(INK, in), true);
        type.draw(g, "KOTH Client", cx + 34, cy + 23, 7, alpha(mix(accent, INK, .3f), in), false);
        for (int i = 0; i < rows.size(); i++) {
            float ri = ease(((now - openedAt) / 1e9 - .08 - i * .04) / .3) * in;
            int ry = cy + 42 + i * 15;
            m.pushMatrix();
            m.translate(8 * (1 - ri), 0);
            type.draw(g, rows.get(i)[0], cx + 12, ry, 8, alpha(MUTED, ri), false);
            String value = type.fit(rows.get(i)[1], cw - 70, 8, true);
            type.draw(g, value, cx + cw - 12 - type.width(value, 8, true), ry, 8, alpha(INK, ri), true);
            m.popMatrix();
        }
        m.popMatrix();

        // ---- your player, right
        int ax = Math.min(width - 60, width / 2 + 102 + 70);
        float size = Math.min(height * .16f, 60);
        float feet = height / 2f + size * 1.1f;
        paint.fadingPanel(g, Math.round(ax - size * .45f), Math.round(feet - 2), Math.round(size * .9f), 5, 2, 0x70000000, 0, Math.round(255 * in));
        try {
            var state = PreviewAvatar.state(PreviewAvatar.YOU, true);
            float headYaw = (float)Math.clamp(Math.atan((ax - mouseX) / 40.0) * 22, -45, 45);
            float headPitch = (float)Math.clamp(-Math.atan(((feet - size * 1.6f) - mouseY) / 40.0) * 20, -30, 30);
            float centre = feet - size * .9625f + 10 * (1 - in);
            m.pushMatrix();
            m.identity();
            int halfW = Math.round(size * 1.6f), halfH = Math.round(size * 1.45f);
            PreviewAvatar.draw(g, state, Math.round(ax) - halfW, Math.round(centre) - halfH, Math.round(ax) + halfW, Math.round(centre) + halfH,
                size, -20 + (float)Math.sin(now / 1e9 * .6) * 8, headYaw, headPitch, 6);
            m.popMatrix();
        } catch (RuntimeException ignored) {}
        String name = client.player.getName().getString();
        type.draw(g, name, ax - type.width(name, 9, true) / 2, Math.round(feet + 8), 9, alpha(INK, in), true);
    }

    private static String pretty(String path) {
        var out = new StringBuilder();
        for (String word : path.split("_")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
