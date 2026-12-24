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
import com.google.gson.reflect.TypeToken;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;

/** Native registrations for the source PredictDoubleHand and AnchorMacro ports. */
public final class KothPvpCombat {
    public static final String PREDICT = "Predict Double Hand", ANCHOR = "Anchor Macro";
    private static final Map<String, KothPvpCombatModule> modules = new LinkedHashMap<>();
    private static final List<KothCatalog.Entry> entries = readEntries();
    private static ClientWorld world;
    private static KothPvpCrystalCoordination coordination;
    private KothPvpCombat() {}
    private static List<KothCatalog.Entry> readEntries() {
        var all = new ArrayList<KothCatalog.Entry>(read("/assets/kothclient/pvp-combat-settings.json"));
        all.addAll(read(PORT_SETTINGS));
        all.addAll(dev.koth.addon.fx.KothFxVisuals.entries());
        all.addAll(new Gson().fromJson(dev.koth.FxVisuals.catalogJson(), new TypeToken<List<KothCatalog.Entry>>(){}.getType()));
        var taken = new java.util.HashSet<String>();
        for (var entry : all) taken.add(entry.name());
        all.addAll(dev.koth.addon.fx.KothPortedVisuals.entries(taken));
        return all;
    }
    /** Catalog rows of the modules ported in 06-pvp-port (generated from Pvp's manifest). */
    private static final String PORT_SETTINGS = "/assets/kothclient/pvp-port-settings.json";
    private static List<KothCatalog.Entry> read(String path) {
        try (var stream = KothPvpCombat.class.getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing Pvp module settings " + path);
            return new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), new TypeToken<List<KothCatalog.Entry>>(){}.getType());
        } catch (IOException error) { throw new IllegalStateException("Cannot load Pvp module settings", error); }
    }
    public static void initialize(KothSettings settings) {
        if (!modules.isEmpty()) return;
        coordination = new KothPvpCrystalCoordination();
        KothPvpPort.install();
        dev.koth.addon.fx.KothPortedVisuals.migrate(settings);
        for (var entry : entries) {
            if (entry.name().equals(PREDICT)) modules.put(entry.name(), new KothPvpPredict(settings, entry));
            else if (entry.name().equals(ANCHOR)) modules.put(entry.name(), new KothPvpAnchor(settings, entry));
            else if (KothPvpPort.ported(entry.name()) || dev.koth.addon.fx.KothFxVisuals.owns(entry.name())
                || dev.koth.addon.fx.KothPortedVisuals.owns(entry.name())) modules.put(entry.name(), new KothPvpPort.Module(settings, entry));
        }
    }
    public static JsonElement value(String name, String key) { var module = modules.get(name); return module == null ? null : module.valueOrNull(key); }
    public static void notice(String name, String message) {
        var module = modules.get(name); if (module != null) module.settings.notices.add("port:" + name, message, true);
    }
    public static boolean claims(String name) { return name.equals(PREDICT) || name.equals(ANCHOR); }
    public static boolean legacyState(String name,KothSettings.ModuleState state) {
        return claims(name) && state != null && (state.options == null || !state.options.containsKey("__Koth " + name + " v1"));
    }
    public static boolean crystalSequenceActive() { return coordination != null && coordination.otherCrystalActive(); }
    public static boolean owns(String name) { return modules.containsKey(name); }
    public static Collection<KothCatalog.Entry> entries() { return entries; }
    public static boolean enabled(String name) { var module = modules.get(name); module.refresh(); return module.enabled; }
    public static boolean setEnabled(String name, boolean value) { return modules.get(name).setEnabled(value); }
    public static int key(String name) { return modules.get(name).key(); }
    public static void key(String name, int value) { modules.get(name).key(value); }
    public static boolean hold(String name) { return modules.get(name).hold(); }
    public static void hold(String name, boolean value) { modules.get(name).hold(value); }
    public static boolean legacy(Object source) {
        String type = source.getClass().getName();
        if (type.equals("dev.koth.engine.categories.combat.AnchorMacro")) return true;
        for (String tail : REPLACED) if (type.endsWith(tail)) return true;
        return false;
    }
    /** engine modules replaced by their Pvp port of the same name (matched by package tail, safe after relocation). */
    private static final String[] REPLACED = {
        "categories.combat.MaceBomber", "modules.impl.combat.AutoMace",
        "categories.combat.AutoShieldBreaker", "modules.impl.combat.ShieldBreaker",
        "categories.combat.AutoTotem", "modules.impl.utility.AutoTotem",
        "categories.combat.AutoCart", "modules.impl.combat.AutoCart",
        // "categories.combat.SafeAnchor": engine Safe Anchor is used as is.
        "categories.combat.SilentAim",
        // Waypoints: KothWaypoints (per server and dimension, 8:1, share).
        "categories.visuals.Waypoints",
        // Freecam / Freelook: KothFreecam and KothFreelook.
        "categories.movement.Freecam", "categories.visuals.Freelook",
        "categories.combat.TriggerBot", "modules.impl.combat.TriggerBot"};
    public static void input(int key, int action, boolean mouse) { for (var module : modules.values()) guard(module, () -> module.input(key, action, mouse)); }
    public static void profileApplied() {
        for (var module : modules.values()) {
            boolean previous = module.enabled; module.refresh();
            if (previous != module.enabled) module.settings.notices.add(module.name, module.enabled);
        }
    }
    public static void tick19() {
        var current = MinecraftClient.getInstance().world;
        if (world != current) { world = current; for (var module : modules.values()) module.worldChanged(); }
        for (var module : modules.values()) guard(module, () -> { module.refresh(); if (module.enabled && module.ready()) module.tick19(); });
    }
    public static void frame() { for (var module : modules.values()) if (!module.idle()) guard(module, () -> { module.refresh(); if (module.enabled && module.ready()) module.frame(); }); }
    public static void outbound(Packet<?> packet) {
        if (!(packet instanceof PlayerInteractBlockC2SPacket) && !(packet instanceof PlayerInteractItemC2SPacket)) return;
        var client = MinecraftClient.getInstance(); if (client == null || !client.isOnThread()) return;
        for (var module : modules.values()) guard(module, () -> { module.refresh(); if (module.enabled && module.ready()) module.outbound(packet); });
    }
    public static void inbound(Packet<?> packet) {
        if (!(packet instanceof BlockUpdateS2CPacket)) return;
        var anchor = modules.get(ANCHOR); if (anchor == null || !anchor.enabled) return;
        var client = MinecraftClient.getInstance(); if (client == null) return;
        var receivedWorld = client.world;
        Runnable deliver = () -> { if (client.world != receivedWorld) return; for (var module : modules.values()) guard(module, () -> { module.refresh(); if (module.enabled && module.ready()) module.inbound(packet); }); };
        if (client.isOnThread()) deliver.run(); else client.execute(deliver);
    }

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("KOTH");
    /**
     * Runs one module step. If the module throws, it is switched off with a notice instead of crashing the game;
     * the stack trace goes to the log once.
     */
    private static void guard(KothPvpCombatModule module, Runnable step) {
        try { step.run(); }
        catch (StackOverflowError | RuntimeException | LinkageError error) {
            LOG.error("Module {} failed and was switched off", module.name, error);
            try {
                if (module.enabled) module.setEnabled(false);
                module.settings.notices.add("error:" + module.name, KothCatalog.displayName(module.name) + " hit an error and was turned off", false);
            } catch (RuntimeException ignored) {}
        }
    }
}
