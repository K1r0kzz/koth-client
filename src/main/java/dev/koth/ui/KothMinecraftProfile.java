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

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.SkinTextures;

/**
 * The Minecraft identity for the profile card. A signed-in account is used as is. When you type a name
 * (useful offline or in development, where Minecraft makes up "Player123"), its UUID is looked up with
 * Mojang's public profile API and Minecraft's skin service loads that player's real skin.
 */
public final class KothMinecraftProfile {
    private static volatile String lookedUp = "";
    private static volatile GameProfile resolved;
    private static volatile boolean looking;

    private KothMinecraftProfile() {}

    /** True when the session is not a real Mojang account (offline UUIDs are name-based, version 3). */
    public static boolean offline() {
        var profile = MinecraftClient.getInstance().getGameProfile();
        return profile == null || profile.id() == null || profile.id().version() == 3;
    }

    /** The name to show: the one you set, otherwise the session's. */
    public static String name(String override) {
        if (override != null && !override.isBlank()) {
            var profile = resolved;
            return profile != null && profile.name().equalsIgnoreCase(override.strip()) ? profile.name() : override.strip();
        }
        return MinecraftClient.getInstance().getSession().getUsername();
    }

    /** The skin for the card; while a looked-up skin downloads this returns the default skin. */
    public static SkinTextures skin(String override) {
        var client = MinecraftClient.getInstance();
        GameProfile profile = client.getGameProfile();
        if (override != null && !override.isBlank()) {
            resolve(override.strip());
            if (resolved != null) profile = resolved;
        }
        return client.getSkinProvider().supplySkinTextures(profile, false).get();
    }

    /** "Signed in", "Offline session" or the state of a typed-name lookup. */
    public static String detail(String override) {
        if (override != null && !override.isBlank()) {
            if (resolved != null && resolved.name().equalsIgnoreCase(override.strip())) return "Minecraft";
            return looking ? "Finding your skin…" : "Name not found";
        }
        return offline() ? "Offline · click to set name" : "Minecraft";
    }

    private static void resolve(String name) {
        if (name.equalsIgnoreCase(lookedUp) || looking) return;
        lookedUp = name;
        looking = true;
        resolved = null;
        Thread lookup = new Thread(() -> {
            try {
                HttpResponse<String> response = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).build().send(
                    HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/"
                        + java.net.URLEncoder.encode(name, java.nio.charset.StandardCharsets.UTF_8)))
                        .timeout(Duration.ofSeconds(8)).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 200) {
                    var body = JsonParser.parseString(response.body()).getAsJsonObject();
                    String hex = body.get("id").getAsString();
                    UUID id = UUID.fromString(hex.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));
                    resolved = new GameProfile(id, body.get("name").getAsString());
                }
            } catch (Exception unavailable) {
                // Keep the default skin; detail() reports the name as not found.
            } finally {
                looking = false;
            }
        }, "KOTH Minecraft profile");
        lookup.setDaemon(true);
        lookup.start();
    }
}
