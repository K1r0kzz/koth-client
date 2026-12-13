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
import java.util.*;

/** Original manifest settings, exposed in KOTH's existing control/profile format. */
public final class KothPvpCrystalSettings {
    private static final String FORMAT = "__Koth AutoCrystal v1";
    private static final Gson JSON = new Gson();
    private final KothSettings settings;
    private float rolled = 30;

    public KothPvpCrystalSettings(KothSettings settings) { this.settings = settings; }

    public void initialize() {
        var states = settings.preferences.modules;
        var old = states.get(KothPvpCrystalModule.NAME);
        if (old != null && old.options != null && old.options.containsKey(FORMAT)) return;
        if (old != null) {
            String backup = KothConfigFiles.uniqueName("Auto Crystal legacy", states);
            states.put(backup, JSON.fromJson(JSON.toJson(old), KothSettings.ModuleState.class));
        }
        var state = new KothSettings.ModuleState();
        state.enabled = false;
        state.favorite = old != null && old.favorite;
        state.explicitlySet = true;
        state.options.put(FORMAT, new JsonPrimitive(true));
        for (var row : entry().settings()) state.options.put(row.getFirst().getAsString(), row.get(2).deepCopy());
        states.put(KothPvpCrystalModule.NAME, state);
        settings.save();
    }

    public KothPvpCrystalEngine.Options options() {
        return new KothPvpCrystalEngine.Options(flag("In Air", false), flag("Damage Tick", false),
            flag("Pause On Kill", false), flag("Switch", false), flag("Head Bob", false), flag("Render", true),
            color(value("Color", new JsonPrimitive("#8376FC")).getAsString()),
            flag("Always Break Last", true));
    }
    public static int color(String value) {
        if (value != null && value.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) {
            int parsed = (int)Long.parseLong(value.substring(1), 16);
            return value.length() == 7 ? 0xFF000000 | parsed : parsed;
        }
        return 0xFF8376FC;
    }
    // RangeSetting inherits Setting.value=30. Source UI edits low/high only;
    // it does not update that inherited value used by AutoCrystal's first gate.
    public float currentDelay() { return 30f; }
    public float rolledDelay() { return rolled; }
    public void reroll(java.util.Random random) {
        var range = range(); float low = range.get(0).getAsFloat(), high = range.get(1).getAsFloat();
        rolled = Math.max(low, Math.min(high, low + random.nextFloat() * (high - low)));
    }
    private JsonArray range() { return value("Delay", pair(30, 130)).getAsJsonArray(); }
    private boolean flag(String name, boolean fallback) { return value(name, new JsonPrimitive(fallback)).getAsBoolean(); }
    private JsonElement value(String key, JsonElement fallback) {
        var state = settings.preferences.modules.get(KothPvpCrystalModule.NAME);
        return state == null || state.options == null ? fallback : state.options.getOrDefault(key, fallback);
    }
    public static KothCatalog.Entry entry() {
        var rows = new ArrayList<List<JsonElement>>();
        rows.add(check("In Air", false, "Keeps placing while airborne instead of timing out."));
        rows.add(check("Damage Tick", false, "Breaks crystals only when they deal damage."));
        rows.add(check("Pause On Kill", false, "Pauses while a dead body is nearby."));
        rows.add(List.of(new JsonPrimitive("Delay"), new JsonPrimitive("range"), pair(30, 130),
            new JsonPrimitive("Waits a random time in this range between actions (ms)."), new JsonPrimitive(0), new JsonPrimitive(200), new JsonPrimitive(1)));
        rows.add(check("Switch", false, "Switches to crystals when the module enables."));
        rows.add(check("Head Bob", false, "Updates your pitch server-side (aimed at the hitbox's nearest point) to break crystals above or below."));
        rows.add(check("Render", true, "Outlines the crystal being targeted."));
        rows.add(List.of(new JsonPrimitive("Color"), new JsonPrimitive("color"), new JsonPrimitive("#8376FC"), new JsonPrimitive("Sets the crystal outline color.")));
        rows.add(check("Always Break Last", true, "When disabled, finishes breaking the crystal under your crosshair before turning off."));
        return new KothCatalog.Entry(KothPvpCrystalModule.NAME, "Combat", "◈", List.copyOf(rows), List.of("crystal"));
    }
    private static List<JsonElement> check(String name, boolean value, String description) {
        return List.of(new JsonPrimitive(name), new JsonPrimitive("check"), new JsonPrimitive(value), new JsonPrimitive(description));
    }
    private static JsonArray pair(float low, float high) { var pair = new JsonArray(); pair.add(low); pair.add(high); return pair; }
}
