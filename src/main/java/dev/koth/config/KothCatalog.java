package dev.koth.config;

import dev.koth.client.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import dev.koth.client.KothClient;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.Comparator;
import com.google.gson.reflect.TypeToken;

public record KothCatalog(List<String> categories, List<Entry> modules, Map<String,List<JsonElement>> themes) {
    public KothCatalog {
        categories = categories.stream().toList();
        modules = modules.stream().filter(entry -> visible(entry.name(), entry.category())).toList();
    }

    public static boolean visible(String name, String category) {
        String normalized = name.replace(" ", "").toLowerCase(java.util.Locale.ROOT);
        // DonutSMP shows only the modules that were redone for KOTH.
        if (category.equals("DonutSMP")) return java.util.Set.of("suschunkfinder", "suschunkscanner", "blockscanner", "deepscanchunkfinder", "antiespesp",
            "bloodhound", "netheritefinder", "traderfinder", "seedanalyzer", "autosell", "autosellchest", "specialitembuyer",
            "bonedropper", "automine", "gamblingrigger", "antivanish", "stafflist", "silenthome", "relogmethod", "fakepay", "fakestats",
            "amethystbypass", "antiespbypass", "playerbypass", "meimei").contains(normalized);
        return !normalized.equals("selfdestruct");
    }

    public record Entry(String name, String category, String icon, List<List<JsonElement>> settings, List<String> modes) {}

    public KothCatalog withCombatEngine() {
        if (!KothImportedModules.has(KothImportedModules.PREDICT) && !KothImportedModules.has(KothImportedModules.TARGET)) return this;
        try (var source = KothCatalog.class.getResourceAsStream("/assets/kothclient/combat-modules.json")) {
            if (source == null) throw new IOException("Missing combat engine module settings");
            var type = new TypeToken<List<Entry>>() {};
            List<Entry> engineModules = new Gson().fromJson(new InputStreamReader(source, StandardCharsets.UTF_8), type);
            var result = new ArrayList<>(modules);
            for (Entry module : engineModules) {
                if (!KothImportedModules.has(module.name())) continue;
                result.removeIf(entry -> entry.name().equals(module.name()));
                result.add(module);
            }
            result.sort(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
            return new KothCatalog(categories, List.copyOf(result), themes);
        } catch (IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Cannot read the combat engine module catalog", error);
            return this;
        }
    }

    public static String displayName(String name) {
        if ("Bloodhound".equals(name)) return "Stalker";
        return "Koth Radio".equals(name) ? "Radio" : name;
    }

    public static String displayDescription(String description) {
        if (description == null) return "";
        return description.replace("Synth = Koth knife sounds", "Synth = synthesized knife sounds");
    }

    public static KothCatalog read() {
        try (var source = KothCatalog.class.getResourceAsStream("/assets/kothclient/catalog.json")) {
            if (source == null) throw new IOException("Missing catalog.json");
            return new Gson().fromJson(new InputStreamReader(source, StandardCharsets.UTF_8), KothCatalog.class);
        } catch (IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").error("Cannot load the module catalog", error);
            return new KothCatalog(List.of(), List.of(), Map.of());
        }
    }
}
