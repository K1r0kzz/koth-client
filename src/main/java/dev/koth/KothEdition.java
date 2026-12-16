package dev.koth;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Which KOTH build is running. The PvP edition is the same source built by {@code gradlew buildPvp}: its jar has the
 * mod id {@code kothpvp}, its own config folder (config/koth-pvp, filled once from the normal KOTH config), the PvP GUI by
 * default and no World GUI or app panel. It has every module of the normal KOTH. The normal jar never sees this flag set.
 */
public final class KothEdition {
    /** True when the running jar is the PvP edition (mod id kothpvp). */
    public static final boolean PVP = FabricLoader.getInstance().isModLoaded("kothpvp");

    /** Categories the PvP edition leaves out of every GUI: none, it has every category of the normal KOTH. */
    public static final Set<String> HIDDEN_CATEGORIES = Set.of();

    /** Modules the PvP edition hides and keeps off: none. A name added here is hidden again and cannot run. */
    public static final Set<String> HIDDEN_MODULES = Set.of();

    /**
     * Engine modules hidden in the PvP edition, blocked while it runs: they cannot be switched on and run nothing. The
     * value is the state they had when blocked; the engines save that one, so config/kothengine (shared with the normal
     * KOTH) keeps what the player chose there.
     */
    private static final java.util.Map<Object, Boolean> BLOCKED = java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());

    public static void block(Object module, boolean savedEnabled) { if (PVP && module != null) BLOCKED.putIfAbsent(module, savedEnabled); }

    public static boolean blocked(Object module) { return PVP && BLOCKED.containsKey(module); }

    /** The enabled state an engine save should write: the saved one for a blocked module, else the live one. */
    public static boolean savedEnabled(Object module, boolean live) {
        if (!PVP) return live;
        Boolean saved = BLOCKED.get(module);
        return saved == null ? live : saved;
    }

    private KothEdition() {}

    /** The running version as players see it: "0.3.0-beta.2" reads "Beta v2"; any other version stays as it is. */
    public static String versionName() {
        String version = FabricLoader.getInstance().getModContainer("kothclient")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("");
        int beta = version.indexOf("-beta.");
        return beta < 0 ? version : "Beta v" + version.substring(beta + 6);
    }

    /** Whether a module is shown in this edition. */
    public static boolean shows(String name, String category) {
        if (!PVP) return true;
        return !HIDDEN_CATEGORIES.contains(category) && !HIDDEN_MODULES.contains(name);
    }

    /** Fabric's config folder, or its koth-pvp subfolder in the PvP edition (created on first use). */
    public static Path configDir() {
        Path base = FabricLoader.getInstance().getConfigDir();
        if (!PVP) return base;
        Path own = base.resolve("koth-pvp");
        try {
            Files.createDirectories(own);
        } catch (IOException ignored) {
            // Writes report their own errors later.
        }
        importNormalConfig(base, own);
        return own;
    }

    private static final String IMPORTED = ".imported-from-koth-v1";
    private static boolean importChecked;

    /**
     * First start of the PvP edition: copies the normal KOTH config (modules, binds, profiles, waypoints) into
     * config/koth-pvp, once. Nothing is ever overwritten: it only runs while koth-pvp has no koth-client-ui.json and no
     * marker. In the copy the GUI is the PvP one and the modules this edition hides are off. The engines keep their own
     * folders (config/kothengine, config/kothcombat), shared by both editions, so their modules and binds are the same.
     */
    private static synchronized void importNormalConfig(Path base, Path own) {
        if (importChecked) return;
        importChecked = true;
        Path marker = own.resolve(IMPORTED);
        Path settings = own.resolve("koth-client-ui.json");
        if (Files.exists(marker) || Files.exists(settings) || !Files.isRegularFile(base.resolve("koth-client-ui.json"))) return;
        try {
            for (String name : new String[] {"koth", "koth-waypoints.json", "koth-waypoint-icons"}) copyTree(base.resolve(name), own.resolve(name));
            com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(
                Files.readString(base.resolve("koth-client-ui.json"), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            root.addProperty("guiStyle", "PvP");
            Set<String> hidden = hiddenNames();
            if (root.get("modules") instanceof com.google.gson.JsonObject modules) {
                for (var entry : modules.entrySet()) {
                    if (hidden.contains(entry.getKey()) && entry.getValue() instanceof com.google.gson.JsonObject state) state.addProperty("enabled", false);
                }
            }
            Files.writeString(settings, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(root), java.nio.charset.StandardCharsets.UTF_8);
            Files.writeString(marker, "The normal KOTH config was copied here once. Delete this file and koth-client-ui.json to copy it again.\n");
        } catch (IOException | RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger("KOTH").warn("Could not copy the KOTH config into the PvP edition's folder", error);
        }
    }

    /** HIDDEN_MODULES plus every module of a hidden category, read from the catalog. */
    public static Set<String> hiddenNames() {
        Set<String> names = new java.util.HashSet<>(HIDDEN_MODULES);
        try (var stream = KothEdition.class.getResourceAsStream("/assets/kothclient/catalog.json")) {
            if (stream == null) return names;
            var catalog = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            for (var module : catalog.getAsJsonArray("modules")) {
                var object = module.getAsJsonObject();
                if (HIDDEN_CATEGORIES.contains(object.get("category").getAsString())) names.add(object.get("name").getAsString());
            }
        } catch (IOException | RuntimeException ignored) {
            // HIDDEN_MODULES alone.
        }
        return names;
    }

    private static void copyTree(Path from, Path to) throws IOException {
        if (!Files.exists(from) || Files.exists(to)) return;
        try (var paths = Files.walk(from)) {
            for (Path path : (Iterable<Path>) paths::iterator) {
                Path target = to.resolve(from.relativize(path).toString());
                if (Files.isDirectory(path)) Files.createDirectories(target);
                else if (!Files.exists(target)) Files.copy(path, target);
            }
        }
    }
}
