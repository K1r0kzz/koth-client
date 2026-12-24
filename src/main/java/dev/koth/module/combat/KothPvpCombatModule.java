package dev.koth.module.combat;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.google.gson.*;
import java.util.Random;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.packet.Packet;

/** Shared KOTH lifecycle/config plumbing; module decisions stay in their own source ports. */
public abstract class KothPvpCombatModule {
    public final MinecraftClient client = MinecraftClient.getInstance();
    public final KothSettings settings;
    public final String name;
    public final KothCatalog.Entry entry;
    private final Random random = new Random();
    private final String marker;
    public volatile boolean enabled;
    public long lastAction = System.currentTimeMillis();
    public float rolledDelay = 30;

    /** The default of every setting by name: values without a saved one are read many times a tick. */
    private final java.util.Map<String, JsonElement> defaults = new java.util.HashMap<>();

    public KothPvpCombatModule(KothSettings settings, KothCatalog.Entry entry) {
        this.settings = settings; this.entry = entry;
        for (var row : entry.settings()) defaults.putIfAbsent(row.getFirst().getAsString(), row.get(2));
        name = entry.name(); marker = "__Koth " + name + " v1";
        refresh();
    }
    /** The state last checked for the marker: refresh runs for every module every frame and every packet. */
    private KothSettings.ModuleState checked;
    private Object checkedIn;

    /**
     * Off at the last check and the settings are still the same object: nothing to do this frame. The tick checks
     * every module in full, so a state that was swapped is seen within 50 ms.
     */
    public final boolean idle() { return checked != null && !checked.enabled && checkedIn == settings.preferences.modules; }

    public final void refresh() {
        var previous = settings.preferences.modules.get(name);
        checkedIn = settings.preferences.modules;
        if (previous != null && previous == checked) {
            enabled = previous.enabled;
            return;
        }
        if (previous == null || previous.options == null || !previous.options.containsKey(marker)) {
            if (previous != null) {
                var json = new Gson();
                settings.preferences.modules.put(KothConfigFiles.uniqueName(name + " legacy", settings.preferences.modules),
                    json.fromJson(json.toJson(previous), KothSettings.ModuleState.class));
            }
            var state = new KothSettings.ModuleState();
            state.explicitlySet = true; state.favorite = previous != null && previous.favorite;
            state.options.put(marker, new JsonPrimitive(true));
            for (var row : entry.settings()) state.options.put(row.getFirst().getAsString(), row.get(2).deepCopy());
            settings.preferences.modules.put(name, state); settings.save();
        }
        checked = settings.preferences.modules.get(name);
        enabled = checked.enabled;
    }
    public final KothSettings.ModuleState state() { return settings.preferences.modules.get(name); }
    public final boolean setEnabled(boolean value) {
        refresh(); enabled = value; state().enabled = value; state().explicitlySet = true; settings.save(); return enabled;
    }
    public final int key() { return state().options.getOrDefault("__Koth Bind", new JsonPrimitive(-1)).getAsInt(); }
    public final void key(int value) { state().options.put("__Koth Bind", new JsonPrimitive(value)); settings.save(); }
    public final boolean hold() { return state().options.getOrDefault("__Koth Hold", new JsonPrimitive(false)).getAsBoolean(); }
    public final void hold(boolean value) { state().options.put("__Koth Hold", new JsonPrimitive(value)); settings.save(); }
    public final void input(int key, int action, boolean mouse) {
        refresh();
        if (KothPvpCrystalInput.toggle(hold(), enabled, client.currentScreen != null, key(), key, action, mouse))
            KothRuntimeModules.setEnabled(name, !enabled);
    }
    public final JsonElement value(String key) {
        var value = state().options.get(key);
        if (value != null) return value;
        value = defaults.get(key);
        if (value == null) throw new java.util.NoSuchElementException(name + ": " + key);
        return value;
    }
    /** Like {@link #value} but null for a key the catalog does not list (e.g. a KothVisuals-only setting). */
    public final JsonElement valueOrNull(String key) {
        var value = state().options.get(key);
        if (value != null) return value;
        return defaults.get(key);
    }
    public final boolean flag(String key) { return value(key).getAsBoolean(); }
    public final String choice(String key) { return value(key).getAsString(); }
    public final float number(String key) { return value(key).getAsFloat(); }
    public final boolean selected(String key, String option) { return value(key).getAsJsonArray().contains(new JsonPrimitive(option)); }
    public final boolean ready() { return client.player != null && client.world != null; }
    public final boolean interactive() { return ready() && client.currentScreen == null && client.isWindowFocused() && !client.player.isUsingItem(); }
    public final boolean delayReady() { return (float)(System.currentTimeMillis() - lastAction) > rolledDelay; }
    public final void reroll(String key) {
        roll(key);
        lastAction = System.currentTimeMillis();
    }
    public final void restartAndReroll(String key) {
        lastAction = System.currentTimeMillis();
        roll(key);
    }
    private void roll(String key) {
        var pair = value(key).getAsJsonArray(); float low = pair.get(0).getAsFloat(), high = pair.get(1).getAsFloat();
        rolledDelay = Math.max(low, Math.min(high, low + random.nextFloat() * (high - low)));
    }
    public void tick19() {}
    public void frame() {}
    public void outbound(Packet<?> packet) {}
    public void inbound(Packet<?> packet) {}
    public void worldChanged() {}
}
