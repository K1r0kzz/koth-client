package dev.koth.ui.menu;

import dev.koth.client.KothClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;

/** Entry points the menu mixins call; everything follows the "KOTH menu" preference. */
public final class KothMenus {
    private KothMenus() {}

    /** KOTH menu look on (default). Off restores every vanilla menu as it was. */
    public static boolean styled() {
        var settings = KothClient.settings();
        return (settings == null || settings.preferences.customMenu) && dev.koth.render.KothAwt.images();
    }

    private static boolean welcomed;

    /** The welcome chime, once per game session, when the first title menu appears (KOTH or classic). */
    public static void welcomeOnce() {
        if (welcomed) return;
        welcomed = true;
        dev.koth.ui.KothUiSounds.welcome();
    }

    public static boolean outsideWorld() { return MinecraftClient.getInstance().world == null; }

    /** The vanilla title screen (exactly that class, not a mod's subclass) is replaced by the KOTH menu. */
    public static Screen replace(Screen screen) {
        if (screen != null && screen.getClass() == TitleScreen.class && KothClient.settings() != null && styled()) return new KothTitleScreen();
        return screen;
    }

    private static Screen lastScreen;
    private static long screenAt;
    private static boolean fadeIn;

    /**
     * Drawn after every screen (Screen.renderWithTooltip): the KOTH pause card, the KOTH mark on loading screens,
     * and a short fade from the menu base colour whenever one menu replaces another outside a world.
     */
    public static void afterScreen(Screen screen, DrawContext g, int mouseX, int mouseY) {
        if (!styled()) return;
        var client = MinecraftClient.getInstance();
        long now = System.nanoTime();
        if (screen != lastScreen) {
            fadeIn = lastScreen != null && client.world == null && !(screen instanceof KothTitleScreen)
                && !(screen instanceof dev.koth.ui.screen.DashboardBase);
            lastScreen = screen;
            screenAt = now;
        }
        if (screen instanceof net.minecraft.client.gui.screen.GameMenuScreen pause) KothPauseOverlay.render(pause, g, mouseX, mouseY);
        if (screen instanceof net.minecraft.client.gui.screen.world.LevelLoadingScreen
                || screen instanceof net.minecraft.client.gui.screen.multiplayer.ConnectScreen
                || screen instanceof net.minecraft.client.gui.screen.ProgressScreen
                || screen instanceof net.minecraft.client.gui.screen.MessageScreen) {
            loadingMark(g, screen.width, screen.height, now);
        }
        if (fadeIn) {
            float t = (now - screenAt) / 1e9f / .22f;
            if (t >= 1) fadeIn = false;
            else g.fill(0, 0, screen.width, screen.height, KothMenuStyle.alpha(KothMenuStyle.BASE, .75f * (1 - KothMenuStyle.ease(t))));
        }
    }

    private static final net.minecraft.util.Identifier LOGO = net.minecraft.util.Identifier.of("kothclient", "textures/gui/summit.png");

    /** Loading screens: the KOTH logo with a breathing halo and a comet spinner around it, above the vanilla text. */
    private static void loadingMark(DrawContext g, int width, int height, long now) {
        double t = now / 1e9;
        int accent = KothMenuStyle.accent();
        float cx = width / 2f, cy = Math.max(48, height * .24f);
        float breathe = .5f + .5f * (float)Math.sin(t * 1.4);
        KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, cx, cy, 74, KothMenuStyle.alpha(accent, .18f + .12f * breathe));
        int logo = 32;
        g.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, LOGO, Math.round(cx - logo / 2f), Math.round(cy - logo / 2f),
            0, 0, logo, logo, 128, 128, 128, 128, 0xFFFFFFFF);
        dev.koth.ui.KothFestiveLogo.hat(g, Math.round(cx - logo / 2f), Math.round(cy - logo / 2f), logo, 1);
        int dots = 14;
        double head = t * 4.2;
        for (int i = 0; i < dots; i++) {
            double angle = head - i * .2;
            float strength = 1 - i / (float)dots;
            KothMenuSprites.draw(g, KothMenuSprites.Sprite.GLOW, cx + (float)Math.cos(angle) * 28, cy + (float)Math.sin(angle) * 28,
                i == 0 ? 4.5f : 3.2f * strength + 1, KothMenuStyle.alpha(KothMenuStyle.mix(accent, 0xFFFFFFFF, .35f * strength), strength * .9f));
        }
        var type = KothMenuStyle.type();
        String label = "KOTH Client";
        type.draw(g, label, Math.round(cx - type.width(label, 8, true) / 2f), Math.round(cy + 38), 8,
            KothMenuStyle.alpha(KothMenuStyle.mix(accent, KothMenuStyle.INK, .4f), .85f), true);
    }

    public static void background(DrawContext context, int width, int height) {
        var client = MinecraftClient.getInstance();
        var window = client.getWindow();
        KothMenuStyle.beginFrame();
        KothMenuStyle.background(context, width, height, (int)client.mouse.getScaledX(window), (int)client.mouse.getScaledY(window));
    }
}
