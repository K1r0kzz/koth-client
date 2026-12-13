package dev.koth.compat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Mixin plugin for the combat engine's render mixins. Some of them redirect a call that has to be redirected (they
 * demand it in the mixin itself), so if another mod already redirects the same call the game would stop at launch.
 * When another mod ships a mixin with the same name, KOTH leaves its own out and lets the other one do the job.
 */
public final class SharedMixinGuard implements IMixinConfigPlugin {
  private static final Logger LOG = LoggerFactory.getLogger("koth-mixin-guard");
  /** KOTH's own parts: their mixin files do not count as another mod's. */
  private static final Set<String> OWN = Set.of("kothclient", "kothengine", "kothcombat", "minecraft", "java", "fabricloader");
  /** Only these mixins are ever left out (the ones that demand their redirect). */
  private static final Set<String> GUARDED = Set.of("MinecraftLegacyDialogMixin", "NarratorLegacyDialogMixin", "WindowLegacyDialogMixin");

  private Set<String> taken = Set.of();

  @Override
  public void onLoad(String mixinPackage) {
    Set<String> found = new HashSet<>();
    try {
      for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
        if (OWN.contains(mod.getMetadata().getId())) continue;
        for (Path root : mod.getRootPaths()) scan(root, found);
      }
    } catch (Throwable error) {
      LOG.warn("Could not look for mixins shared with other mods", error);
    }
    taken = found;
    for (String name : found) LOG.warn("Another mod already brings {}; KOTH leaves its own out", name);
  }

  /** Reads the mixin configs at the root of a mod and notes which guarded names they list. */
  private static void scan(Path root, Set<String> found) {
    try (Stream<Path> files = Files.list(root)) {
      for (Path file : (Iterable<Path>) files::iterator) {
        String name = String.valueOf(file.getFileName());
        if (!name.endsWith(".json") || Files.isDirectory(file)) continue;
        String text;
        try {
          if (Files.size(file) > 1_000_000) continue;
          text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException unreadable) {
          continue;
        }
        if (!text.contains("\"package\"")) continue;
        for (String guarded : GUARDED) if (text.contains("\"" + guarded + "\"")) found.add(guarded);
      }
    } catch (IOException | RuntimeException ignored) {
      // A root that cannot be listed has no configs to compare.
    }
  }

  @Override
  public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
    String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
    return !taken.contains(simple);
  }

  @Override
  public String getRefMapperConfig() {
    return null;
  }

  @Override
  public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

  @Override
  public List<String> getMixins() {
    return null;
  }

  @Override
  public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

  @Override
  public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
