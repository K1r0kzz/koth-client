package dev.koth.module;

import dev.koth.client.KothClient;
import dev.koth.combat.PortModule;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;

/**
 * Screenshot Manager: every screenshot (F2) is copied to the clipboard as an image, ready to paste into Discord,
 * and a notice says so. The copy runs in a short-lived Windows PowerShell (Windows Forms clipboard), so the game
 * never waits for it; Minecraft still saves the file as usual.
 */
public final class KothScreenshots {
    public static final String NAME = "Screenshot Manager";
    private static final Module MODULE = new Module();
    private static volatile File last;

    private KothScreenshots() {}

    public static void register(Consumer<PortModule> register) { register.accept(MODULE); }

    private static boolean active() {
        try { return MODULE.isEnabled(); } catch (RuntimeException notReady) { return false; }
    }

    private static boolean option(String key) {
        try { return MODULE.flag(key); } catch (RuntimeException missing) { return true; }
    }

    /** Minecraft finished writing a screenshot (IO worker thread). */
    public static void saved(File file) {
        last = file;
        if (!active()) return;
        if (option("Shutter Sound")) MinecraftClient.getInstance().execute(() -> dev.koth.ui.KothUiSounds.pop(1.35f));
        if (option("Sort By Server")) file = sort(file);
        last = file;
        if (option("Copy To Clipboard")) copy(file, option("Notification"));
        else if (option("Notification")) notice("Screenshot saved · " + file.getName(), true);
    }

    /** Dashboard actions; true when the key was one of ours. */
    public static boolean action(String key) {
        switch (key) {
            case "Copy Last" -> {
                File file = newest();
                if (file == null) notice("No screenshots yet", false);
                else copy(file, true);
            }
            case "Open Last" -> {
                File file = newest();
                if (file == null) notice("No screenshots yet", false);
                else Util.getOperatingSystem().open(file);
            }
            case "Open Folder" -> {
                File folder = folder();
                folder.mkdirs();
                Util.getOperatingSystem().open(folder);
            }
            default -> { return false; }
        }
        return true;
    }

    /** Moves a new screenshot into screenshots/<server or world>/ and returns where it is now. */
    private static File sort(File file) {
        var client = MinecraftClient.getInstance();
        String place;
        var server = client.getCurrentServerEntry();
        if (server != null) place = server.address;
        else if (client.getServer() != null) place = client.getServer().getSaveProperties().getLevelName();
        else place = "other";
        place = place.replaceAll("[^A-Za-z0-9._ -]", "_").strip();
        if (place.isEmpty()) place = "other";
        try {
            Path target = folder().toPath().resolve(place);
            Files.createDirectories(target);
            return Files.move(file.toPath(), target.resolve(file.getName())).toFile();
        } catch (Exception failed) {
            return file;
        }
    }

    private static File folder() {
        return new File(MinecraftClient.getInstance().runDirectory, "screenshots");
    }

    private static File newest() {
        File known = last;
        if (known != null && known.isFile()) return known;
        Path folder = folder().toPath();
        if (!Files.isDirectory(folder)) return null;
        try (Stream<Path> files = Files.walk(folder, 2)) {
            return files.filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                .max(Comparator.comparingLong(path -> path.toFile().lastModified()))
                .map(Path::toFile).orElse(null);
        } catch (java.io.IOException unreadable) {
            return null;
        }
    }

    private static void copy(File file, boolean announce) {
        if (!System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) {
            if (announce) notice("Screenshot saved · clipboard copy needs Windows", false);
            return;
        }
        Thread worker = new Thread(() -> {
            boolean copied = false;
            try {
                // The path goes in an environment variable, so no quoting of user folders is needed.
                ProcessBuilder builder = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-STA",
                    "-ExecutionPolicy", "Bypass", "-Command",
                    "Add-Type -AssemblyName System.Windows.Forms,System.Drawing;"
                        + "$image=[System.Drawing.Image]::FromFile($env:KOTH_SCREENSHOT);"
                        + "try{[System.Windows.Forms.Clipboard]::SetImage($image)}finally{$image.Dispose()}");
                builder.environment().put("KOTH_SCREENSHOT", file.getAbsolutePath());
                builder.redirectErrorStream(true);
                builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
                Process process = builder.start();
                copied = process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0;
                if (process.isAlive()) process.destroyForcibly();
            } catch (Exception failed) {
                copied = false;
            }
            if (announce) {
                notice(copied ? "Screenshot copied to clipboard · " + file.getName()
                    : "Screenshot saved · could not copy it to the clipboard", copied);
            }
        }, "KOTH screenshot clipboard");
        worker.setDaemon(true);
        worker.start();
    }

    private static void notice(String text, boolean ok) {
        var client = MinecraftClient.getInstance();
        client.execute(() -> {
            var settings = KothClient.settings();
            if (settings != null) settings.notices.add("screenshot", text, ok);
        });
    }

    static final class Module extends PortModule {
        Module() { super(NAME); }
        boolean flag(String key) { return bool(key); }
    }
}
