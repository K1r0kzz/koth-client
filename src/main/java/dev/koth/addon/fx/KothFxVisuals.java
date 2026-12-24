package dev.koth.addon.fx;

import com.google.gson.JsonElement;
import dev.koth.module.combat.KothPvpCombat;
import dev.koth.config.KothCatalog;
import dev.koth.module.KothRuntimeModules;
import dev.koth.addon.fx.event.EventBus;
import dev.koth.addon.fx.event.impl.TickEvent;
import dev.koth.addon.fx.module.ClientModule;
import dev.koth.addon.fx.module.ModuleRegistry;
import dev.koth.addon.fx.module.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import org.slf4j.LoggerFactory;

/**
 * Bridge for the visual modules ported from KothVisuals (dev.koth.time.*). Each one is listed in the KOTH
 * Visuals category with its KothVisuals settings; KOTH owns the switch, bind and values, and every tick this
 * class copies them onto the KothVisuals module, then runs KothVisuals's tick and async (packet) queue.
 */
public final class KothFxVisuals {
    private static List<ClientModule> modules;
    private static boolean syncing;
    private static final List<String> refused = new ArrayList<>();
    private KothFxVisuals() {}

    private static List<ClientModule> modules() {
        if (modules == null) {
            modules = new ArrayList<>();
            // KothVisuals's startup services that the ported visuals rely on.
            dev.koth.addon.fx.esp.ChunkScanner.init();
            dev.koth.addon.fx.util.combat.CombatTarget.install();
            dev.koth.addon.fx.event.impl.PacketReceiveNettyEvent.TYPE.listen(KothFxVisuals.class,
                event -> dev.koth.addon.fx.util.BlockEntityLeakTracker.ingest(event.packet));
            for (var factory : List.<java.util.function.Supplier<ClientModule>>of(
                dev.koth.addon.fx.module.impl.render.PharaohHeaddressModule::new,
                dev.koth.addon.fx.module.impl.render.FloatingRelicsModule::new,
                dev.koth.addon.fx.module.impl.render.RelicParticlesModule::new,
                dev.koth.addon.fx.module.impl.render.TotemSpiritModule::new,
                dev.koth.addon.fx.module.impl.render.HandAuraModule::new,
                dev.koth.addon.fx.module.impl.render.character.CharacterModule::new,
                dev.koth.addon.fx.module.impl.render.AtmosphereModule::new,
                dev.koth.addon.fx.module.impl.render.ColorGradingModule::new,
                dev.koth.addon.fx.module.impl.render.CustomGlintModule::new,
                dev.koth.addon.fx.module.impl.render.HitParticlesModule::new,
                dev.koth.addon.fx.module.impl.render.WorldLyricsModule::new,
                dev.koth.addon.fx.module.impl.render.HandModelModule::new,
                dev.koth.addon.fx.module.impl.render.HandsModule::new,
                dev.koth.addon.fx.module.impl.render.TracersModule::new,
                dev.koth.addon.fx.module.impl.render.ShaderEspModule::new,
                dev.koth.addon.fx.module.impl.render.XrayModule::new,
                dev.koth.addon.fx.module.impl.render.ItemEspModule::new,
                dev.koth.addon.fx.module.impl.render.SpawnerNotifierModule::new,
                dev.koth.addon.fx.module.impl.render.LightEspModule::new,
                // Chunk finders live only in DonutSMP: the old Visuals "Sus Chunk Finder" and "Prime Chunk Finder" are not registered.
                dev.koth.addon.fx.module.impl.render.BlockEntityDebugModule::new)) {
                try {
                    ClientModule module = factory.get();
                    modules.add(module);
                    ModuleRegistry.add(module);
                } catch (RuntimeException | LinkageError error) {
                    LoggerFactory.getLogger("KOTH/Time").error("Could not create a KothVisuals visual", error);
                }
            }
        }
        return modules;
    }

    /** Catalog rows, Visuals category, built from each module's own settings. */
    public static List<KothCatalog.Entry> entries() {
        var entries = new ArrayList<KothCatalog.Entry>();
        for (ClientModule module : modules()) {
            var rows = new ArrayList<List<JsonElement>>();
            for (Setting setting : module.settings()) {
                var row = setting.kothRow();
                if (row != null) rows.add(row);
            }
            entries.add(new KothCatalog.Entry(module.name(), "Visuals", "✦", rows, List.of()));
        }
        return entries;
    }

    /** The KothVisuals module with this name, or null. */
    public static ClientModule module(String name) {
        for (ClientModule module : modules()) if (module.name().equals(name)) return module;
        return null;
    }

    public static boolean owns(String name) {
        for (ClientModule module : modules()) if (module.name().equals(name)) return true;
        return false;
    }

    public static void tickHead() {
        var client = MinecraftClient.getInstance();
        if (modules == null) return;
        syncing = true;
        try {
            for (ClientModule module : modules) {
                boolean wanted = client.player != null && client.world != null
                    && KothPvpCombat.owns(module.name()) && KothPvpCombat.enabled(module.name());
                if (wanted || module.isEnabled()) {
                    for (Setting setting : module.settings()) {
                        JsonElement value = KothPvpCombat.value(module.name(), setting.name());
                        if (value != null) setting.accept(value);
                    }
                }
                if (wanted != module.isEnabled()) {
                    module.setEnabled(wanted);
                    // It switched itself straight off (e.g. Xray with Sodium): switch it off in KOTH too, or
                    // the next tick turns it on again and it reloads the world every tick.
                    if (wanted && !module.isEnabled()) refused.add(module.name());
                }
            }
        } finally {
            syncing = false;
        }
        for (String name : refused) KothRuntimeModules.setEnabled(name, false);
        refused.clear();
        EventBus.INSTANCE.drainAsync();
        if (client.player != null) TickEvent.dispatch();
    }

    public static void tickPost() {
        if (modules != null && MinecraftClient.getInstance().player != null) TickEvent.dispatchPost();
    }

    /** A module that switched itself off (e.g. missing model) also switches off in KOTH. */
    public static void switched(ClientModule module, boolean enabled) {
        if (syncing || enabled || !KothPvpCombat.owns(module.name())) return;
        if (KothPvpCombat.enabled(module.name())) KothRuntimeModules.setEnabled(module.name(), false);
    }
}
