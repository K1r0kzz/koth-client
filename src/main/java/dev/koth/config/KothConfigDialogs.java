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

import java.nio.file.*;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** Native JSON picker provided by Minecraft's existing LWJGL dependency. */
public final class KothConfigDialogs {
    public static Path choose(boolean exporting, String name) throws java.io.IOException {
        Path folder = FabricLoader.getInstance().getConfigDir().resolve("koth/profiles").toAbsolutePath();
        Files.createDirectories(folder);
        try (var stack = MemoryStack.stackPush()) {
            var filter = stack.mallocPointer(1).put(stack.UTF8("*.json")).flip();
            String selected = exporting
                ? TinyFileDialogs.tinyfd_saveFileDialog("Export KOTH config", folder.resolve(KothConfigFiles.cleanName(name) + ".json").toString(), filter, "JSON config")
                : TinyFileDialogs.tinyfd_openFileDialog("Import KOTH config", folder.toString() + java.io.File.separator, filter, "JSON config", false);
            if (selected == null) return null;
            if (exporting && !selected.toLowerCase(java.util.Locale.ROOT).endsWith(".json")) selected += ".json";
            return Path.of(selected);
        }
    }
}
