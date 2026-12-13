package dev.koth.ui.screen;

import dev.koth.config.KothCatalog;
import dev.koth.config.KothSettings;
import dev.koth.config.KothShareCodes;
import dev.koth.module.KothPresets;
import dev.koth.module.KothRuntimeModules;
import dev.koth.render.KothPaint;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

/**
 * Ambient cursor-reactive glass constellation particles, exact-click-origin ripple waves,
 * and the interactive KOTH mini command terminal (":") for {@link KothDropdownGui}.
 */
final class DropdownEffects {
    private static final int PARTICLE_COUNT = 44;

    private static final class Mote {
        double x, y;       // normalized 0..1
        double vx, vy;     // normalized units/sec
        double phase;
        float size;
        boolean accentTinted;
    }

    static final class Ripple {
        final String key;
        final int originX, originY;
        final long started;
        final boolean enabling;

        Ripple(String key, int originX, int originY, long started, boolean enabling) {
            this.key = key;
            this.originX = originX;
            this.originY = originY;
            this.started = started;
            this.enabling = enabling;
        }
    }

    private final Mote[] motes = new Mote[PARTICLE_COUNT];
    private final List<Ripple> ripples = new ArrayList<>();
    private final List<String> commandHistory = new ArrayList<>();
    private int historyCursor = -1;

    DropdownEffects() {
        var rng = new SplittableRandom(7731L);
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            var m = new Mote();
            m.x = rng.nextDouble();
            m.y = rng.nextDouble();
            double angle = rng.nextDouble(0, Math.PI * 2.0);
            double speed = rng.nextDouble(0.004, 0.014);
            m.vx = Math.cos(angle) * speed;
            m.vy = Math.sin(angle) * speed;
            m.phase = rng.nextDouble(0, Math.PI * 2.0);
            m.size = rng.nextDouble() < 0.35 ? 2.6f : 1.7f;
            m.accentTinted = rng.nextDouble() < 0.65;
            motes[i] = m;
        }
    }

    void spawnRipple(String key, int x, int y, boolean enabling) {
        ripples.removeIf(r -> r.key.equals(key));
        ripples.add(new Ripple(key, x, y, System.nanoTime(), enabling));
        while (ripples.size() > 10) ripples.removeFirst();
    }

    void pruneRipples(long now) {
        ripples.removeIf(r -> now - r.started > 420_000_000L);
    }

    Ripple rippleFor(String key) {
        for (var r : ripples) if (r.key.equals(key)) return r;
        return null;
    }

    /** Draws subtle drifting ambient glass motes + cursor constellation threads with zero texture churn. */
    void drawConstellation(DrawContext g, KothPaint paint, int w, int h, int mx, int my,
                           int accent, double dt, double t, float visibility) {
        if (w < 64 || h < 64 || visibility <= .02f) return;
        float[] px = new float[PARTICLE_COUNT];
        float[] py = new float[PARTICLE_COUNT];

        for (int i = 0; i < PARTICLE_COUNT; i++) {
            Mote m = motes[i];
            m.x += m.vx * dt;
            m.y += m.vy * dt;
            if (m.x < -0.02) m.x += 1.04;
            else if (m.x > 1.02) m.x -= 1.04;
            if (m.y < -0.02) m.y += 1.04;
            else if (m.y > 1.02) m.y -= 1.04;

            float x = (float) (m.x * w);
            float y = (float) (m.y * h);

            // Gentle organic parallax nudge away from cursor
            float dx = x - mx, dy = y - my;
            float distSq = dx * dx + dy * dy;
            if (distSq > 1f && distSq < 130f * 130f) {
                float d = (float) Math.sqrt(distSq);
                float push = (1f - d / 130f) * 14f;
                x += (dx / d) * push;
                y += (dy / d) * push;
            }
            px[i] = x;
            py[i] = y;

            float twinkle = (float) (.45 + .55 * (.5 + .5 * Math.sin(t * 1.4 + m.phase)));
            int color = m.accentTinted ? accent : 0xFFEAEAF4;
            float a = (m.accentTinted ? .36f : .24f) * twinkle * visibility;
            int gx = Math.round(x), gy = Math.round(y);
            int s = Math.max(1, Math.round(m.size));
            paint.softGlow(g, gx, gy, s * 6, color, Math.round(255 * a * .55f));
            g.fill(gx - s / 2, gy - s / 2, gx - s / 2 + s, gy - s / 2 + s, withAlpha(color, a));
        }

        // Subtle constellation links near the cursor (draws rotated 1px hairlines only within 115px of mouse)
        var pose = g.getMatrices();
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            float dmx = px[i] - mx, dmy = py[i] - my;
            float dm = dmx * dmx + dmy * dmy;
            if (dm > 125f * 125f) continue;
            float cursorFactor = 1f - (float) Math.sqrt(dm) / 125f;

            // Link particle to cursor gently
            drawHairline(g, pose, px[i], py[i], mx, my, withAlpha(accent, .16f * cursorFactor * visibility));

            // Link nearby neighbor particles around cursor
            for (int j = i + 1; j < PARTICLE_COUNT; j++) {
                float dx = px[j] - px[i], dy = py[j] - py[i];
                float d2 = dx * dx + dy * dy;
                if (d2 > 96f * 96f || d2 < 4f) continue;
                float edgeFactor = (1f - (float) Math.sqrt(d2) / 96f) * cursorFactor;
                drawHairline(g, pose, px[i], py[i], px[j], py[j], withAlpha(accent, .22f * edgeFactor * visibility));
            }
        }
    }

    private static void drawHairline(DrawContext g, org.joml.Matrix3x2fStack pose,
                                     float x1, float y1, float x2, float y2, int color) {
        if ((color >>> 24) < 3) return;
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1f) return;
        pose.pushMatrix();
        pose.translate(x1, y1);
        pose.rotate((float) Math.atan2(dy, dx));
        g.fill(0, 0, Math.round(len), 1, color);
        pose.popMatrix();
    }

    private static int withAlpha(int color, float opacity) {
        return (color & 0xFFFFFF) | Math.round(255 * Math.clamp(opacity, 0f, 1f)) << 24;
    }

    // -------------------------------------------------------------------------
    // Interactive Mini Command Terminal (":" Bar)
    // -------------------------------------------------------------------------

    interface CommandHost {
        void toggleModuleCmd(String name);
        void setModuleCmd(String name, boolean on);
        void resetModuleCmd(KothCatalog.Entry entry);
        void applyPresetCmd(KothCatalog.Entry entry, KothPresets.Preset preset);
        void cloakLegitCmd();
        void disableRiskyCmd();
        void applyLayoutCmd(String preset);
        void loadConfigCmd(String name);
        void applyThemeCmd(String themeKey, int themeAccent);
        void focusModuleCmd(String name);
    }

    void recordHistory(String cmd) {
        String clean = cmd.strip();
        if (clean.isEmpty()) return;
        commandHistory.remove(clean);
        commandHistory.addFirst(clean);
        while (commandHistory.size() > 30) commandHistory.removeLast();
        historyCursor = -1;
    }

    String historyStep(int dir, String current) {
        if (commandHistory.isEmpty()) return current;
        if (dir < 0) historyCursor = Math.min(commandHistory.size() - 1, historyCursor + 1);
        else historyCursor = Math.max(-1, historyCursor - 1);
        return historyCursor < 0 ? "" : commandHistory.get(historyCursor);
    }

    /** Returns live autocomplete suggestion suffix for what the user has typed so far. */
    String autocomplete(String raw, KothCatalog catalog, KothSettings settings) {
        String s = raw == null ? "" : raw.stripLeading();
        if (s.isEmpty()) return "t <module> · emote <dance> · wave <style> · theme <name> · layout wing · bind <mod> <key> · help";
        String lower = s.toLowerCase(Locale.ROOT);
        String[] parts = s.split("\\s+", -1);
        if (parts.length == 1) {
            String[] verbs = {"toggle", "emote", "wave", "harmony", "discord", "rpc", "on", "off", "bind", "preset", "theme", "layout", "config", "save", "friend", "panic", "safe", "reset", "scale", "share", "help"};
            for (String v : verbs) {
                if (v.startsWith(lower) && !v.equals(lower)) return v;
            }
            return "";
        }
        String verb = parts[0].toLowerCase(Locale.ROOT);
        String arg = parts[1].toLowerCase(Locale.ROOT);
        if (arg.isEmpty()) return "";
        if (verb.equals("emote") || verb.equals("dance")) {
            if ("stop".startsWith(arg)) return verb + " stop";
            for (var em : dev.koth.module.emote.EmoteCatalog.all()) {
                if (em.name().toLowerCase(Locale.ROOT).startsWith(arg) || em.id().startsWith(arg)) {
                    return verb + " " + em.name();
                }
            }
        } else if (verb.equals("wave")) {
            for (String st : KothPanelWaves.WAVE_STYLES) {
                if (st.toLowerCase(Locale.ROOT).startsWith(arg)) return "wave " + st;
            }
        } else if (verb.equals("harmony")) {
            for (String hm : KothPanelWaves.HARMONIES) {
                if (hm.toLowerCase(Locale.ROOT).startsWith(arg)) return "harmony " + hm;
            }
        } else if (verb.equals("t") || verb.equals("toggle") || verb.equals("on") || verb.equals("off")
                || verb.equals("bind") || verb.equals("reset") || verb.equals("preset")) {
            var match = bestModule(arg, catalog);
            if (match != null) return parts[0] + " " + KothCatalog.displayName(match.name());
        } else if (verb.equals("theme")) {
            for (var e : catalog.themes().entrySet()) {
                String label = e.getValue().getFirst().getAsString();
                if (label.toLowerCase(Locale.ROOT).startsWith(arg) || e.getKey().toLowerCase(Locale.ROOT).startsWith(arg)) {
                    return "theme " + label;
                }
            }
        } else if (verb.equals("layout")) {
            for (String l : DropdownLayout.LAYOUT_PRESETS) {
                if (l.toLowerCase(Locale.ROOT).startsWith(arg)) return "layout " + l;
            }
        } else if (verb.equals("config") || verb.equals("load")) {
            for (String cfg : settings.preferences.profiles.keySet()) {
                if (cfg.toLowerCase(Locale.ROOT).startsWith(arg)) return parts[0] + " " + cfg;
            }
        }
        return "";
    }

    /** Executes a typed command and returns a user-facing status line. */
    String execute(String raw, KothCatalog catalog, KothSettings settings, CommandHost host) {
        String clean = raw == null ? "" : raw.strip();
        if (clean.isEmpty()) return "";
        recordHistory(clean);
        String[] parts = clean.split("\\s+");
        String verb = parts[0].toLowerCase(Locale.ROOT);
        String rest = parts.length > 1 ? clean.substring(parts[0].length()).strip() : "";

        return switch (verb) {
            case "help", "?" -> "Commands: emote [name|stop] · wave <style> · discord · rpc on|off|id <appId> · t/on/off <mod> · bind <mod> <key> · theme <name> · layout grid|wing|dock|focus";
            case "discord" -> {
                dev.koth.ui.KothDiscordProfile.openDiscordInvite();
                yield "Opened KOTH Discord (" + dev.koth.ui.KothDiscordProfile.DISCORD_INVITE_SHORT + ")";
            }
            case "rpc" -> {
                if (rest.equalsIgnoreCase("on")) {
                    settings.preferences.discordPresence = true;
                    KothRuntimeModules.setEnabled(dev.koth.ui.KothDiscordProfile.MODULE, true);
                    settings.save();
                    yield "Discord Rich Presence → ON";
                }
                if (rest.equalsIgnoreCase("off")) {
                    settings.preferences.discordPresence = false;
                    KothRuntimeModules.setEnabled(dev.koth.ui.KothDiscordProfile.MODULE, false);
                    settings.save();
                    yield "Discord Rich Presence → OFF";
                }
                if (rest.toLowerCase(Locale.ROOT).startsWith("id ")) {
                    String id = rest.substring(3).replaceAll("[^0-9]", "");
                    settings.preferences.discordAppId = id;
                    dev.koth.ui.KothDiscordProfile.request(id);
                    dev.koth.ui.KothDiscordProfile.reset();
                    settings.save();
                    yield id.isEmpty() ? "Cleared Discord App ID" : "Discord App ID set & connecting…";
                }
                yield "Usage: rpc on | rpc off | rpc id <19-digit-app-id>";
            }
            case "emote", "dance" -> {
                if (rest.isEmpty() || rest.equalsIgnoreCase("wheel")) {
                    dev.koth.module.emote.KothEmotes.openWheel(null);
                    yield "Opened Fortnite Emote Wheel (90 dances)";
                }
                if (rest.equalsIgnoreCase("stop") || rest.equalsIgnoreCase("off")) {
                    dev.koth.module.emote.KothEmotes.stop(false);
                    yield "Stopped current emote";
                }
                var em = dev.koth.module.emote.EmoteCatalog.byNameOrId(rest);
                if (em == null) yield "No dance matching '" + rest + "'";
                dev.koth.module.emote.KothEmotes.play(em);
                yield "Playing dance: " + em.name();
            }
            case "wave" -> {
                for (String st : KothPanelWaves.WAVE_STYLES) {
                    if (st.equalsIgnoreCase(rest)) {
                        settings.preferences.panelWaveStyle = st;
                        settings.save();
                        yield "Panel Waves → " + st;
                    }
                }
                yield "Wave styles: Aurora, Silk, Prism, Tide, Sheen, Off";
            }
            case "harmony" -> {
                for (String hm : KothPanelWaves.HARMONIES) {
                    if (hm.equalsIgnoreCase(rest)) {
                        settings.preferences.colorHarmony = hm;
                        settings.save();
                        yield "Color Harmony → " + hm;
                    }
                }
                yield "Harmonies: Analogous, Duotone, Prism, Aurora, Sunset, Monochrome, Custom";
            }
            case "panic", "safe" -> {
                host.disableRiskyCmd();
                yield "Risk Shield: disabled risky modules (≥6/10)";
            }
            case "cloak" -> {
                host.cloakLegitCmd();
                yield "Cloaked active modules to Legit presets";
            }
            case "share" -> {
                MinecraftClient.getInstance().keyboard.setClipboard(KothShareCodes.theme(settings.preferences));
                yield "Theme share code copied to clipboard";
            }
            case "t", "toggle" -> {
                var m = bestModule(rest, catalog);
                if (m == null) yield "No module matching '" + rest + "'";
                host.toggleModuleCmd(m.name());
                yield "Toggled " + KothCatalog.displayName(m.name());
            }
            case "on", "enable" -> {
                var m = bestModule(rest, catalog);
                if (m == null) yield "No module matching '" + rest + "'";
                host.setModuleCmd(m.name(), true);
                yield "Enabled " + KothCatalog.displayName(m.name());
            }
            case "off", "disable" -> {
                var m = bestModule(rest, catalog);
                if (m == null) yield "No module matching '" + rest + "'";
                host.setModuleCmd(m.name(), false);
                yield "Disabled " + KothCatalog.displayName(m.name());
            }
            case "open", "focus" -> {
                var m = bestModule(rest, catalog);
                if (m == null) yield "No module matching '" + rest + "'";
                host.focusModuleCmd(m.name());
                yield "Opened " + KothCatalog.displayName(m.name());
            }
            case "reset" -> {
                var m = bestModule(rest, catalog);
                if (m == null) yield "No module matching '" + rest + "'";
                host.resetModuleCmd(m);
                yield "Reset " + KothCatalog.displayName(m.name());
            }
            case "bind" -> {
                if (parts.length < 3) yield "Usage: bind <module> <key|none>";
                String keyToken = parts[parts.length - 1];
                String modQuery = clean.substring(parts[0].length(), clean.length() - keyToken.length()).strip();
                var m = bestModule(modQuery, catalog);
                if (m == null) yield "No module matching '" + modQuery + "'";
                if (!KothRuntimeModules.hasModuleKey(m.name())) yield KothCatalog.displayName(m.name()) + " cannot be bound";
                int code = parseKeyCode(keyToken);
                if (code == Integer.MIN_VALUE) yield "Unknown key '" + keyToken + "'";
                KothRuntimeModules.setModuleKey(m.name(), code);
                settings.save();
                yield code < 0 ? "Cleared bind for " + KothCatalog.displayName(m.name())
                    : "Bound " + KothCatalog.displayName(m.name()) + " → " + keyToken.toUpperCase(Locale.ROOT);
            }
            case "preset" -> {
                if (parts.length < 3) yield "Usage: preset <module|all> <legit|balanced|blatant>";
                String levelToken = parts[parts.length - 1].toLowerCase(Locale.ROOT);
                KothPresets.Preset preset = levelToken.startsWith("leg") ? KothPresets.Preset.LEGIT
                    : levelToken.startsWith("bal") ? KothPresets.Preset.BALANCED
                    : levelToken.startsWith("bla") ? KothPresets.Preset.BLATANT : null;
                if (preset == null) yield "Unknown preset '" + levelToken + "' (use legit, balanced, blatant)";
                String modQuery = clean.substring(parts[0].length(), clean.length() - levelToken.length()).strip();
                if (modQuery.equalsIgnoreCase("all") && preset == KothPresets.Preset.LEGIT) {
                    host.cloakLegitCmd();
                    yield "Applied Legit preset to active modules";
                }
                var m = bestModule(modQuery, catalog);
                if (m == null) yield "No module matching '" + modQuery + "'";
                if (!KothPresets.available(m.name(), m.settings())) yield KothCatalog.displayName(m.name()) + " has no blatancy presets";
                host.applyPresetCmd(m, preset);
                yield KothCatalog.displayName(m.name()) + " → " + preset.label;
            }
            case "layout" -> {
                for (String p : DropdownLayout.LAYOUT_PRESETS) {
                    if (p.equalsIgnoreCase(rest)) {
                        host.applyLayoutCmd(p);
                        yield "Layout → " + p;
                    }
                }
                yield "Layouts: Grid, Wing, Dock, Focus";
            }
            case "theme" -> {
                String q = rest.toLowerCase(Locale.ROOT);
                for (var entry : catalog.themes().entrySet()) {
                    String name = entry.getValue().getFirst().getAsString();
                    if (entry.getKey().equalsIgnoreCase(q) || name.equalsIgnoreCase(q) || name.toLowerCase(Locale.ROOT).contains(q)) {
                        int c = DashboardBase.color(entry.getValue().get(1).getAsString(), settings.accent());
                        host.applyThemeCmd(entry.getKey(), c);
                        yield "Theme → " + name;
                    }
                }
                yield "No theme matching '" + rest + "'";
            }
            case "config", "load" -> {
                for (String cfg : settings.preferences.profiles.keySet()) {
                    if (cfg.equalsIgnoreCase(rest) || cfg.toLowerCase(Locale.ROOT).contains(rest.toLowerCase(Locale.ROOT))) {
                        host.loadConfigCmd(cfg);
                        yield "Loaded config: " + cfg;
                    }
                }
                yield "No config matching '" + rest + "'";
            }
            case "save" -> {
                if (rest.isEmpty()) yield "Usage: save <config name>";
                try {
                    if (settings.preferences.profiles.containsKey(rest)) settings.overwriteConfig(rest);
                    else settings.createConfig(rest);
                    yield "Saved config: " + rest;
                } catch (java.io.IOException err) {
                    yield "Save failed: " + err.getMessage();
                }
            }
            case "friend" -> {
                if (parts.length < 3) yield "Usage: friend add|remove <player>";
                boolean add = parts[1].equalsIgnoreCase("add") || parts[1].equals("+");
                String player = parts[2];
                KothRuntimeModules.setFriend(player, add);
                yield (add ? "Added friend: " : "Removed friend: ") + player;
            }
            case "scale" -> {
                try {
                    double pct = Double.parseDouble(rest.replace("%", ""));
                    float sc = (float) Math.clamp(pct > 2 ? pct / 100.0 : pct, .75, 1.25);
                    settings.preferences.dropdownScale = sc;
                    settings.save();
                    yield "Dropdown scale → " + Math.round(sc * 100) + "%";
                } catch (NumberFormatException ignored) {
                    yield "Usage: scale <75-125>";
                }
            }
            default -> {
                // Shorthand: typing just a module name toggles it!
                var m = bestModule(clean, catalog);
                if (m != null) {
                    host.toggleModuleCmd(m.name());
                    yield "Toggled " + KothCatalog.displayName(m.name());
                }
                yield "Unknown command '" + verb + "' · type 'help'";
            }
        };
    }

    private static KothCatalog.Entry bestModule(String query, KothCatalog catalog) {
        if (query == null || query.isBlank()) return null;
        String q = query.trim().toLowerCase(Locale.ROOT);
        KothCatalog.Entry best = null;
        int bestScore = -1;
        for (var entry : catalog.modules()) {
            int s = KothDashboard.fuzzyScore(q, KothCatalog.displayName(entry.name()));
            if (s > bestScore) {
                bestScore = s;
                best = entry;
            }
        }
        return best;
    }

    private static int parseKeyCode(String token) {
        String k = token.trim().toUpperCase(Locale.ROOT);
        if (k.equals("NONE") || k.equals("CLEAR") || k.equals("UNBIND") || k.equals("OFF")) return -1;
        if (k.length() == 1) {
            char c = k.charAt(0);
            if (c >= 'A' && c <= 'Z') return GLFW.GLFW_KEY_A + (c - 'A');
            if (c >= '0' && c <= '9') return GLFW.GLFW_KEY_0 + (c - '0');
        }
        if (k.startsWith("F") && k.length() <= 3) {
            try {
                int fn = Integer.parseInt(k.substring(1));
                if (fn >= 1 && fn <= 12) return GLFW.GLFW_KEY_F1 + (fn - 1);
            } catch (NumberFormatException ignored) {}
        }
        return switch (k) {
            case "RSHIFT" -> GLFW.GLFW_KEY_RIGHT_SHIFT;
            case "LSHIFT", "SHIFT" -> GLFW.GLFW_KEY_LEFT_SHIFT;
            case "RCTRL" -> GLFW.GLFW_KEY_RIGHT_CONTROL;
            case "LCTRL", "CTRL" -> GLFW.GLFW_KEY_LEFT_CONTROL;
            case "RALT" -> GLFW.GLFW_KEY_RIGHT_ALT;
            case "LALT", "ALT" -> GLFW.GLFW_KEY_LEFT_ALT;
            case "TAB" -> GLFW.GLFW_KEY_TAB;
            case "SPACE" -> GLFW.GLFW_KEY_SPACE;
            case "CAPS" -> GLFW.GLFW_KEY_CAPS_LOCK;
            case "MB4", "MOUSE4" -> 1003;
            case "MB5", "MOUSE5" -> 1004;
            case "MMB", "MOUSE3" -> 1002;
            default -> Integer.MIN_VALUE;
        };
    }
}
