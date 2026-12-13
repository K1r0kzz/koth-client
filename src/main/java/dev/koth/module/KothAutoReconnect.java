package dev.koth.module;

import dev.koth.mixin.DisconnectedScreenAccessor;

import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;

/**
 * Auto Reconnect: on the disconnect screen, counts down and joins the last server again. The button under the
 * message shows the countdown; clicking it cancels, clicking again reconnects now.
 */
public final class KothAutoReconnect {
    public static final String NAME = "Auto Reconnect";
    private static ServerInfo lastServer;
    private static int attempts;
    private static long deadline;
    private static boolean cancelled;
    private static boolean skipped;
    private static ButtonWidget button;
    private static DisconnectedScreen screen;

    private KothAutoReconnect() {}

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            ServerInfo current = client.getCurrentServerEntry();
            if (current != null && !client.isInSingleplayer()) {
                ServerInfo copy = new ServerInfo(current.name, current.address, current.getServerType());
                copy.copyWithSettingsFrom(current);
                lastServer = copy;
            }
            attempts = 0;
        });
        ScreenEvents.AFTER_INIT.register((client, opened, width, height) -> {
            if (!(opened instanceof DisconnectedScreen disconnected)) return;
            boolean fresh = screen != disconnected;
            screen = disconnected;
            if (fresh) { deadline = 0; cancelled = false; skipped = kicked(disconnected); }
            if (!KothRuntimeModules.nativeEnabled(NAME) || lastServer == null) { button = null; return; }
            button = ButtonWidget.builder(Text.literal(label()), ignored -> pressed(client))
                .dimensions(width / 2 - 100, height - 30, 200, 20).build();
            Screens.getButtons(disconnected).add(button);
            String address = lastServer.address;
            Screens.getButtons(disconnected).add(ButtonWidget.builder(Text.literal("Copy IP"), ignored -> {
                client.keyboard.setClipboard(address);
                ignored.setMessage(Text.literal("Copied"));
            }).dimensions(width / 2 + 104, height - 30, 60, 20).build());
        });
    }

    public static void tick(MinecraftClient client) {
        if (!(client.currentScreen instanceof DisconnectedScreen current) || current != screen || button == null) return;
        if (!KothRuntimeModules.nativeEnabled(NAME) || lastServer == null) return;
        int max = (int)KothRuntimeModules.number(NAME, "Max Attempts", 5, 1, 20);
        if (!cancelled && !skipped && attempts < max) {
            long now = System.currentTimeMillis();
            if (deadline == 0) deadline = now + (long)(KothRuntimeModules.number(NAME, "Delay", 5, 1, 60) * 1000);
            if (now >= deadline) { reconnect(client); return; }
        }
        button.setMessage(Text.literal(label()));
    }

    private static void pressed(MinecraftClient client) {
        if (!cancelled && !skipped && attempts < (int)KothRuntimeModules.number(NAME, "Max Attempts", 5, 1, 20)) {
            cancelled = true;
            button.setMessage(Text.literal(label()));
        } else {
            attempts = 0;
            reconnect(client);
        }
    }

    private static String label() {
        int max = (int)KothRuntimeModules.number(NAME, "Max Attempts", 5, 1, 20);
        if (skipped) return "Kicked · Reconnect";
        if (cancelled) return "Reconnect";
        if (attempts >= max) return "Gave up after " + max + " tries · Reconnect";
        long left = deadline == 0 ? (long)KothRuntimeModules.number(NAME, "Delay", 5, 1, 60)
            : Math.max(0, (deadline - System.currentTimeMillis() + 999) / 1000);
        return "Reconnecting in " + left + "s" + (attempts > 0 ? " (try " + (attempts + 1) + ")" : "") + " · Cancel";
    }

    private static void reconnect(MinecraftClient client) {
        ServerInfo server = lastServer;
        if (server == null) return;
        attempts++;
        deadline = 0;
        screen = null;
        button = null;
        var parent = new MultiplayerScreen(new TitleScreen());
        ConnectScreen.connect(parent, client, ServerAddress.parse(server.address), server, false, null);
    }

    /** A kick or ban the server meant (Skip Kicks), not a lost connection. */
    private static boolean kicked(DisconnectedScreen screen) {
        if (!KothRuntimeModules.flag(NAME, "Skip Kicks", true)) return false;
        try {
            Text reason = ((DisconnectedScreenAccessor)screen).koth$info().reason();
            if (reason.getContent() instanceof TranslatableTextContent translated) {
                String key = translated.getKey();
                if (key.startsWith("multiplayer.disconnect.kicked") || key.startsWith("multiplayer.disconnect.banned")
                    || key.equals("multiplayer.disconnect.duplicate_login")) return true;
            }
            String text = reason.getString().toLowerCase(Locale.ROOT);
            return text.contains("kicked") || text.contains("banned") || text.contains("logged in from another location");
        } catch (RuntimeException unreadable) {
            return false;
        }
    }
}
