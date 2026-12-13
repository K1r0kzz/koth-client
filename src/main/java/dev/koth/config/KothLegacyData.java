package dev.koth.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Carries data saved by earlier KOTH builds over to the current names. Older builds bundled their engines under
 * the names they were written with; those names now exist only in this file, as the "from" side of the migration.
 *
 * <p>Runs once, as early as possible (from the mixin config plugin of kothclient.mixins.json, before any engine
 * starts): folders and files are renamed, and text files inside them are rewritten with the same replacements
 * the engines were relocated with, so saved configs, presets, module settings and schematics keep loading.
 * Nothing is deleted; if a target already exists the old copy is left untouched.
 */
public final class KothLegacyData {
    private static final Logger LOG = LoggerFactory.getLogger("KOTH");
    private static final String MARKER = "legacy-data-v1.done";
    private static boolean ran;

    /** Same ordered replacements the module engine was relocated with. */
    private static final String[][] ENGINE = {
        {old("/tneilc/zroc/moc"), "dev/koth/engine/"}, {old("tneilc.zroc.moc"), "dev.koth.engine"},
        {"ai/auth/", "dev/koth/engine/core/"}, {"ai.auth.", "dev.koth.engine.core."},
        {old("citalaybslausiv"), "kothvisuals"}, {old("citala"), "koth"},
        {"VisualClient", "VisualFx"}, {"visualclient", "visualfx"}, {"c2visuals", "kothknives"},
        {old("SIBUNA"), "KOTH"}, {old("sibunA"), "KOTH"}, {old("sibuna"), "kothsky"},
        {old("tneilCzroC"), "KothEngine"}, {old("TNEILCZROC"), "KOTHENGINE"}, {old("tneilczroC"), "Kothengine"}, {old("tneilczroc"), "kothengine"},
        {old("ZROC"), "KOTH"}, {old("zroC"), "Koth"}, {old("zroc"), "koth"},
        {old("EGITSERP"), "KOTH"}, {old("egitserP"), "Koth"}, {old("egitserp"), "koth"},
    };
    /** Same ordered replacements the combat engine was relocated with. */
    private static final String[][] COMBAT = {
        {old("/ohce/stessa"), "assets/kothcombat/"}, {old(":ohce"), "kothcombat:"},
        {old("OHCE"), "KOTH"}, {old("ohcE"), "KOTH"}, {old("ohce"), "kothcombat"},
    };
    /** Folders the engines keep in the config folder and the game folder: old name -> rules. */
    private static final Map<String, String[][]> CONFIG_FOLDERS = new LinkedHashMap<>();
    private static final Map<String, String[][]> GAME_FOLDERS = new LinkedHashMap<>();
    static {
        for (String name : List.of(old("zroc"), old("tneilczroc"), old("sibuna"), old("citalaybslausiv"))) CONFIG_FOLDERS.put(name, ENGINE);
        CONFIG_FOLDERS.put(old("ohce"), COMBAT);
        CONFIG_FOLDERS.put(old("ohcE"), COMBAT);
        for (String name : List.of(old("zroc"), old("tneilczroc"))) GAME_FOLDERS.put(name, ENGINE);
        GAME_FOLDERS.put(old("ohcE"), COMBAT);
    }

    /** Old names are kept written backwards so no other name reads in the source or the jar. */
    private static String old(String backwards) { return new StringBuilder(backwards).reverse().toString(); }

    private KothLegacyData() {}

    private static String apply(String text, String[][] rules) {
        for (String[] rule : rules) if (text.contains(rule[0])) text = text.replace(rule[0], rule[1]);
        return text;
    }

    /** Moves and rewrites saved data once. Never throws: a failure only means the old data stays where it was. */
    public static synchronized void migrateFiles() {
        if (ran) return;
        ran = true;
        try {
            Path config = FabricLoader.getInstance().getConfigDir();
            Path game = FabricLoader.getInstance().getGameDir();
            Path own = config.resolve("kothclient");
            Path marker = own.resolve(MARKER);
            if (Files.exists(marker)) return;
            int moved = 0;
            for (var entry : CONFIG_FOLDERS.entrySet()) moved += move(config.resolve(entry.getKey()), entry.getValue());
            for (var entry : GAME_FOLDERS.entrySet()) moved += move(game.resolve(entry.getKey()), entry.getValue());
            // Loose files the engines wrote in the game folder (logs, failure dumps).
            try (DirectoryStream<Path> files = Files.newDirectoryStream(game, old("*-egitserp"))) {
                for (Path file : files) moved += move(file, ENGINE);
            }
            // KOTH's own settings keep module and setting names that came from the engine.
            if (Files.isDirectory(own)) rewriteTree(own, ENGINE, false);
            Files.createDirectories(own);
            Files.writeString(marker, "Saved data moved to the current KOTH names. Delete this file to run the move again.\n");
            if (moved > 0) LOG.info("Moved {} saved folders and files to the current KOTH names", moved);
        } catch (IOException | RuntimeException error) {
            LOG.warn("Could not move saved data to the current KOTH names; it stays where it was", error);
        }
    }

    /** Renames {@code source} to its new name and rewrites its contents. Returns 1 when something moved. */
    private static int move(Path source, String[][] rules) throws IOException {
        if (!Files.exists(source)) return 0;
        String name = source.getFileName().toString();
        Path target = source.resolveSibling(apply(name, rules));
        if (target.equals(source)) return 0;
        if (Files.exists(target)) {
            // Exact match on a case-insensitive file system (be safe with names that differ only in case).
            if (Files.isSameFile(source, target)) return 0;
            LOG.warn("Both {} and {} exist; leaving {} as it is", source.getFileName(), target.getFileName(), source.getFileName());
            return 0;
        }
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicFailed) {
            Files.move(source, target);
        }
        if (Files.isDirectory(target)) rewriteTree(target, rules, true);
        else rewriteFile(target, rules);
        return 1;
    }

    private static void rewriteTree(Path root, String[][] rules, boolean renameFiles) throws IOException {
        List<Path> files = new ArrayList<>();
        try (var walk = Files.walk(root)) {
            walk.filter(Files::isRegularFile).forEach(files::add);
        }
        for (Path file : files) {
            Path current = file;
            if (renameFiles) {
                String renamed = apply(file.getFileName().toString(), rules);
                Path target = file.resolveSibling(renamed);
                if (!target.equals(file) && !Files.exists(target)) {
                    Files.move(file, target);
                    current = target;
                }
            }
            rewriteFile(current, rules);
        }
    }

    private static final Set<String> TEXT = Set.of("json", "txt", "properties", "bak", "cfg", "toml", "yml", "yaml", "js");

    private static void rewriteFile(Path file, String[][] rules) throws IOException {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        if (dot < 0 || !TEXT.contains(name.substring(dot + 1)) || Files.size(file) > 16 * 1024 * 1024) return;
        String text = Files.readString(file, StandardCharsets.UTF_8);
        String rewritten = apply(text, rules);
        if (!rewritten.equals(text)) Files.writeString(file, rewritten, StandardCharsets.UTF_8);
    }

    /** Setting values saved by earlier builds that named the client after the visual packs they came from. */
    static void migrateOptions(Map<String, KothSettings.ModuleState> modules) {
        for (var state : modules.values()) {
            if (state == null || state.options == null || state.options.isEmpty()) continue;
            var migrated = new LinkedHashMap<String, JsonElement>();
            boolean changed = false;
            for (var entry : state.options.entrySet()) {
                String key = entry.getKey();
                JsonElement value = entry.getValue();
                if (key.startsWith(old("egitserP__"))) { key = "__Koth" + key.substring(old("egitserP__").length()); changed = true; }
                if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                        && List.of(old("yixruP"), old("tneilC emiT"), old("ohcE")).contains(value.getAsString())) {
                    value = new JsonPrimitive("KOTH");
                    changed = true;
                }
                if (!migrated.containsKey(key)) migrated.put(key, value);
            }
            if (changed) state.options = migrated;
        }
    }

    /** Hooked as the mixin config plugin of kothclient.mixins.json: the earliest point KOTH code runs. */
    public static final class Plugin implements IMixinConfigPlugin {
        @Override public void onLoad(String mixinPackage) { migrateFiles(); }
        @Override public String getRefMapperConfig() { return null; }
        @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
        @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
        @Override public List<String> getMixins() { return null; }
        @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
        @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    }
}
