package dev.koth.config;

import dev.koth.module.KothStreamer;
import dev.koth.module.KothWaypoints;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import org.slf4j.LoggerFactory;

/**
 * Auto-Config: a config can be linked to servers (Configs › Link while you are on one). Joining a linked server
 * loads its config, unless it is already the loaded one. Singleplayer worlds link by world name.
 */
public final class KothAutoConfig {
    private KothAutoConfig() {}

    public static void register(KothSettings settings) {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> joined(settings)));
    }

    private static void joined(KothSettings settings) {
        var links = settings.preferences.autoConfigs;
        if (links == null || links.isEmpty()) return;
        String server = KothWaypoints.server();
        String config = links.get(server);
        if (config == null || !settings.preferences.profiles.containsKey(config) || config.equals(settings.preferences.loadedConfig)) return;
        String where = place(server);
        settings.keepBeforeAutoLoad();
        try {
            if (settings.loadConfig(config)) {
                int issues = settings.lastApplyProblems.size();
                settings.notices.add("autoconfig", "Loaded " + config + " for " + where
                    + (issues == 0 ? "" : " · " + issues + (issues == 1 ? " issue" : " issues")), issues == 0);
            } else {
                settings.notices.add("autoconfig", "Could not load " + config + " for " + where + ", rolled back", false);
            }
        } catch (java.io.IOException failure) {
            LoggerFactory.getLogger("KOTH").warn("Auto-Config could not load {}", config, failure);
            settings.notices.add("autoconfig", "Could not load " + config + ": " + failure.getMessage(), false);
        }
    }

    /** The server you are on, or "" outside a world. */
    public static String current() {
        return MinecraftClient.getInstance().world == null ? "" : KothWaypoints.server();
    }

    /** How a server is shown (masked by Streamer Mode). */
    public static String place(String server) {
        if (server.startsWith("world:")) return server.substring(6);
        return KothStreamer.address(server);
    }

    /** Servers linked to a config. */
    public static List<String> servers(KothSettings settings, String config) {
        var list = new ArrayList<String>();
        if (settings.preferences.autoConfigs == null) return list;
        settings.preferences.autoConfigs.forEach((server, linked) -> { if (linked.equals(config)) list.add(server); });
        return list;
    }

    public static boolean linkedHere(KothSettings settings, String config) {
        String server = current();
        return !server.isEmpty() && config.equals(settings.preferences.autoConfigs.get(server));
    }

    /** Links the current server to a config, or unlinks it. Returns the notice to show. */
    public static String toggle(KothSettings settings, String config) {
        String server = current();
        if (server.isEmpty()) return "Join a server first, then link it here";
        var links = settings.preferences.autoConfigs;
        if (config.equals(links.get(server))) {
            links.remove(server);
            settings.save();
            return config + " no longer loads on " + place(server);
        }
        String previous = links.put(server, config);
        settings.save();
        return config + " now loads on " + place(server) + (previous == null ? "" : " (was " + previous + ")");
    }
}
