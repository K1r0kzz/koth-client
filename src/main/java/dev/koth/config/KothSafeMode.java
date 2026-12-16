package dev.koth.config;

import dev.koth.module.KothRuntimeModules;
import dev.koth.module.combat.KothPvpCombat;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Rolling backups of the KOTH settings file and Safe Mode.
 *
 * <p>Backups: before the settings file is replaced, the old file is copied to {@code config/koth-client-backups}
 * at most every 10 minutes (and once per launch); the newest 12 are kept.
 *
 * <p>Safe Mode: a lock file marks a running session and is removed on a normal exit. If it is still there at the
 * next launch and a crash report newer than it names KOTH or its module runtime, the modules are switched off once
 * the client has started. The setup from before is first saved as a config, so one Load brings it back.
 */
public final class KothSafeMode {
    private static final Logger LOG = LoggerFactory.getLogger("KOTH");
    private static final int KEEP = 12;
    private static final long INTERVAL = 10 * 60 * 1000L;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.ROOT);
    private static final DateTimeFormatter LABEL = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.ROOT);

    private static long lastBackup;
    private static boolean pending;
    private static String crashFile = "";

    private KothSafeMode() {}

    public record Backup(Path file, String label) {}

    public static Path backupDir() { return dev.koth.KothEdition.configDir().resolve("koth-client-backups"); }
    private static Path lock() { return FabricLoader.getInstance().getGameDir().resolve("koth").resolve("session.lock"); }

    /** Called when the client initializes: checks how the last session ended and marks this one as running. */
    public static void begin() {
        Path lock = lock();
        try {
            if (Files.isRegularFile(lock)) {
                long since = Files.getLastModifiedTime(lock).toMillis();
                Path report = newestCrashReport(since);
                if (report != null && mentionsKoth(report)) {
                    pending = true;
                    crashFile = report.getFileName().toString();
                    LOG.warn("The last session crashed in KOTH or its module runtime ({}); starting in Safe Mode", crashFile);
                }
            }
            Files.createDirectories(lock.getParent());
            Files.writeString(lock, Long.toString(ProcessHandle.current().pid()), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException error) {
            LOG.warn("Could not check the previous session", error);
        }
    }

    /** Called on a normal exit. */
    public static void end() {
        try { Files.deleteIfExists(lock()); } catch (IOException ignored) {}
    }

    public static boolean pending() { return pending; }

    /** After the module runtime is ready: keeps the current setup as a config, then switches every module off. */
    public static void applyIfPending(KothSettings settings) {
        if (!pending) return;
        pending = false;
        String name = KothConfigFiles.uniqueName("Before crash " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH.mm", Locale.ROOT)),
            settings.preferences.profiles);
        if (name.length() > 32) name = name.substring(0, 32);
        try {
            settings.preferences.profiles.put(name, settings.snapshot());
            settings.preferences.configSaved.put(name, System.currentTimeMillis());
            settings.saveChecked();
        } catch (IOException | RuntimeException error) {
            LOG.warn("Safe Mode could not keep the current setup; modules are left as they were", error);
            settings.preferences.profiles.remove(name);
            return;
        }
        int switched = 0;
        var names = new ArrayList<String>();
        for (var entry : KothPvpCombat.entries()) names.add(entry.name());
        names.addAll(settings.preferences.modules.keySet());
        names.addAll(KothRuntimeModules.snapshotRuntime().keySet());
        for (String module : names.stream().distinct().toList()) {
            if (module.equals(KothRuntimeModules.SHOW_HUD) || module.equals("Notifications")) continue;
            try { if (KothRuntimeModules.enabled(module) && KothRuntimeModules.setEnabled(module, false)) switched++; }
            catch (RuntimeException error) { LOG.warn("Safe Mode could not switch off {}", module, error); }
        }
        settings.save();
        settings.notices.add("safe-mode", "Safe Mode: " + switched + " modules switched off after a crash. Load \"" + name
            + "\" in Configs to restore them", false);
    }

    // ---- backups ------------------------------------------------------------------------------------------------

    /** Copies the settings file aside before it is replaced (rate limited). */
    static void backup(Path settingsFile) {
        long now = System.currentTimeMillis();
        if (now - lastBackup < INTERVAL || !Files.isRegularFile(settingsFile)) return;
        lastBackup = now;
        try {
            Path dir = backupDir();
            Files.createDirectories(dir);
            Path target = dir.resolve("koth-client-ui_" + LocalDateTime.now().format(STAMP) + ".json");
            Files.copy(settingsFile, target, StandardCopyOption.REPLACE_EXISTING);
            var all = backups();
            for (int i = KEEP; i < all.size(); i++) Files.deleteIfExists(all.get(i).file());
        } catch (IOException | RuntimeException error) {
            LOG.warn("Could not write a settings backup", error);
        }
    }

    /** Backups, newest first. */
    public static List<Backup> backups() {
        Path dir = backupDir();
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(file -> file.getFileName().toString().matches("koth-client-ui_\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}\\.json"))
                .sorted(Comparator.comparing((Path file) -> file.getFileName().toString()).reversed())
                .map(file -> {
                    String stamp = file.getFileName().toString().substring("koth-client-ui_".length(), "koth-client-ui_".length() + 19);
                    return new Backup(file, LocalDateTime.parse(stamp, STAMP).format(LABEL));
                }).toList();
        } catch (IOException | RuntimeException error) {
            return List.of();
        }
    }

    /**
     * Restores the configs of a backup next to yours (nothing is overwritten): each comes back as
     * "name (Mon d, HH:mm)", plus the setup that was active then as "Backup Mon d, HH:mm". Returns how many.
     */
    public static int restore(KothSettings settings, Backup backup) throws IOException {
        var gson = new Gson();
        JsonObject root;
        try (var reader = Files.newBufferedReader(backup.file(), StandardCharsets.UTF_8)) {
            root = gson.fromJson(reader, JsonObject.class);
        } catch (RuntimeException broken) {
            throw new IOException("This backup can't be read");
        }
        if (root == null) throw new IOException("This backup is empty");
        var saved = gson.fromJson(root, KothSettings.Preferences.class);
        int restored = 0;
        var added = new ArrayList<String>();
        try {
            if (saved.profiles != null) for (var entry : saved.profiles.entrySet()) {
                if (entry.getValue() == null) continue;
                String name = fit(entry.getKey(), " (" + backup.label() + ")");
                name = KothConfigFiles.uniqueName(name, settings.preferences.profiles);
                settings.preferences.profiles.put(name, entry.getValue());
                settings.preferences.configSaved.put(name, System.currentTimeMillis());
                added.add(name);
                restored++;
            }
            if (saved.modules != null && !saved.modules.isEmpty()) {
                var setup = new KothSettings.Profile(saved.modules, saved.dashboardTheme, saved.dashboardAccent, saved.customAccent,
                    saved.glassOpacity, saved.translucent, saved.frosted, saved.ambient, saved.classicSwitch, saved.hud,
                    saved.hudOpacity, saved.compactHud, null, saved.showHud, KothSettings.PvpLook.of(saved));
                String name = KothConfigFiles.uniqueName(fit("Backup", " " + backup.label()), settings.preferences.profiles);
                settings.preferences.profiles.put(name, setup);
                settings.preferences.configSaved.put(name, System.currentTimeMillis());
                added.add(name);
                restored++;
            }
            settings.saveChecked();
        } catch (IOException | RuntimeException failure) {
            for (String name : added) { settings.preferences.profiles.remove(name); settings.preferences.configSaved.remove(name); }
            throw failure instanceof IOException io ? io : new IOException("Could not restore this backup");
        }
        return restored;
    }

    /** Keeps config names within the 32-character limit. */
    private static String fit(String base, String suffix) {
        int room = 32 - suffix.length();
        return (base.length() > room ? base.substring(0, Math.max(1, room)) : base) + suffix;
    }

    // ---- crash detection ----------------------------------------------------------------------------------------

    private static Path newestCrashReport(long since) throws IOException {
        Path dir = FabricLoader.getInstance().getGameDir().resolve("crash-reports");
        if (!Files.isDirectory(dir)) return null;
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".txt")).filter(file -> {
                try { return Files.getLastModifiedTime(file).toMillis() >= since; } catch (IOException e) { return false; }
            }).max(Comparator.comparingLong(file -> {
                try { return Files.getLastModifiedTime(file).toMillis(); } catch (IOException e) { return 0L; }
            })).orElse(null);
        }
    }

    private static boolean mentionsKoth(Path report) {
        try {
            if (Files.size(report) > 4L * 1024 * 1024) return false;
            String text = Files.readString(report, StandardCharsets.UTF_8);
            // Only the stack trace above the system details: every report lists all mods further down.
            int details = text.indexOf("-- System Details --");
            String trace = details > 0 ? text.substring(0, details) : text;
            // Mixin handlers show up as "...$kothclient$koth$name" inside vanilla classes.
            return trace.contains("dev.koth.") || trace.contains("$kothclient$") || trace.contains("dev.koth.engine") || trace.contains("dev.koth.engine.core.");
        } catch (IOException | RuntimeException error) {
            return false;
        }
    }
}
