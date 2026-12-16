package dev.koth.engine.config;

import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.utils.DirExtractionUtils;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public class ModuleConfigAutosave {
   private static long lastSaveTimeMs = 0L;
   private static boolean savePending = false;

   private static boolean persistModuleConfig() {
      lastSaveTimeMs = System.currentTimeMillis();
      if (!DirExtractionUtils.isFlag()) {
         try {
            ModulesJsonStorage.saveModules(getConfigDir(), ModuleRegistry.getModules());
            return true;
         } catch (Exception var1) {
            System.err.println("[Koth] Failed to save module configuration: " + var1.getMessage());
         }
      }

      return false;
   }

   public static void saveModuleConfig() {
      persistModuleConfig();
   }

   private static Path getConfigDir() {
      try {
         return FabricLoader.getInstance().getConfigDir().resolve("kothengine");
      } catch (Throwable var1) {
         return Path.of(System.getProperty("user.dir"), "config", "kothengine");
      }
   }

   public static void updateFlag() {
      savePending = !persistModuleConfig();
   }

   public static void loadModuleConfig() {
      ModulesJsonStorage.loadModulesForEnvironment(getConfigDir(), ModuleRegistry.getModules(), ModuleConfigAutosave::updateFlag);
   }

   public static void updateFlag2() {
      savePending = true;
   }

   public static void saveIfPendingAndDue() {
      if (savePending && System.currentTimeMillis() - lastSaveTimeMs > 500L) {
         savePending = !persistModuleConfig();
      }
   }
}
