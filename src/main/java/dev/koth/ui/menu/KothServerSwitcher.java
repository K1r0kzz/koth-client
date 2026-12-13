package dev.koth.ui.menu;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;

/**
 * Server Switcher: a "Switch Server" button in the pause menu opens your saved server list; picking one leaves the
 * current world the vanilla way (like Disconnect) and joins the new server right away.
 */
public final class KothServerSwitcher {
    private KothServerSwitcher() {}

    public static void init() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof GameMenuScreen pause) || !pause.shouldShowMenu() || client.world == null) return;
            Screens.getButtons(screen).add(ButtonWidget.builder(Text.literal("⇄ Switch Server"),
                button -> client.setScreen(new SwitcherScreen(screen))).dimensions(6, 6, 110, 20).build());
        });
    }

    /** Joins a saved server, leaving the current world first. */
    static void join(ServerInfo info) {
        var client = MinecraftClient.getInstance();
        if (client.world != null) client.disconnect(ClientWorld.QUITTING_MULTIPLAYER_TEXT);
        ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), client, ServerAddress.parse(info.address), info, false, null);
    }

    static final class SwitcherScreen extends Screen {
        private static final int ROW = 24;
        private final Screen parent;
        private final List<ServerInfo> servers = new ArrayList<>();
        private int page;

        SwitcherScreen(Screen parent) {
            super(Text.literal("Switch Server"));
            this.parent = parent;
        }

        @Override protected void init() {
            if (servers.isEmpty()) {
                var list = new ServerList(client);
                list.loadFile();
                for (int i = 0; i < list.size(); i++) servers.add(list.get(i));
            }
            int perPage = Math.max(1, (height - 110) / ROW);
            int pages = Math.max(1, (servers.size() + perPage - 1) / perPage);
            page = Math.clamp(page, 0, pages - 1);
            var current = client.getCurrentServerEntry();
            int top = 44, x = width / 2 - 130;
            for (int i = page * perPage; i < Math.min(servers.size(), (page + 1) * perPage); i++) {
                ServerInfo info = servers.get(i);
                boolean here = current != null && current.address.equalsIgnoreCase(info.address);
                String label = info.name + "  ·  " + dev.koth.module.KothStreamer.address(info.address) + (here ? "  (you're here)" : "");
                var button = ButtonWidget.builder(Text.literal(label), b -> join(info)).dimensions(x, top + (i - page * perPage) * ROW, 260, 20).build();
                button.active = !here;
                addDrawableChild(button);
            }
            int bottom = height - 32;
            if (pages > 1) {
                addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> { page--; clearAndInit(); }).dimensions(x, bottom - 26, 40, 20).build()).active = page > 0;
                addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> { page++; clearAndInit(); }).dimensions(x + 220, bottom - 26, 40, 20).build()).active = page < pages - 1;
            }
            addDrawableChild(ButtonWidget.builder(Text.literal("Server list"), b -> client.setScreen(new MultiplayerScreen(this))).dimensions(x, bottom, 127, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> close()).dimensions(x + 133, bottom, 127, 20).build());
        }

        @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            super.render(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(textRenderer, title, width / 2, 18, 0xFFFFFFFF);
            if (servers.isEmpty()) context.drawCenteredTextWithShadow(textRenderer, Text.literal("No saved servers yet. Add some in the server list."), width / 2, 60, 0xFFAAAAAA);
        }

        @Override public void close() { client.setScreen(parent); }
    }
}
