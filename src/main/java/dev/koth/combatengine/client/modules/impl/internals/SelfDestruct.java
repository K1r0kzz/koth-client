package dev.koth.combatengine.client.modules.impl.internals;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.config.ModuleConfig;
import dev.koth.combatengine.client.config.NameRegistry;
import dev.koth.combatengine.client.event.EventBus;
import dev.koth.combatengine.client.gfx.FullscreenEffects;
import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.gui.dashboard.DashboardController;
import dev.koth.combatengine.client.hud.HudRenderer;
import dev.koth.combatengine.client.init.CatalogSettings;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.BooleanSetting;
import dev.koth.combatengine.client.settings.TextSetting;
import dev.koth.combatengine.client.utils.audio.AudioUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;

public class SelfDestruct extends Module {
   private boolean destructionStarted;
   private static BooleanSetting replaceMods;
   private static TextSetting url;

   public SelfDestruct() {
      super(
         new ModuleInfo(
            CatalogText.literal("Self Destruct"), CatalogText.literal("Self destructs the client to hide any traces of itself"), ModuleCategory.INTERNALS
         )
      );
   }

   @Override
   public void postInitialize() {
      url.setVisibilityPredicate(ignored -> replaceMods.getValue());
   }

   @Override
   public boolean isPersistent() {
      return false;
   }

   @Override
   public void onEnable() {
      if (!this.destructionStarted && !KothCombatClient.eventsDisabled) {
         initializeClass(ModuleConfig.class);
         if (KothCombatClient.ModuleConfig != null) {
            try {
               initializeClass(ModuleConfig.class);
               KothCombatClient.ModuleConfig.save("_autosave");
            } catch (RuntimeException var2) {
            }
         }

         this.destructionStarted = true;
         KothCombatClient.eventsDisabled = true;
         initializeClass(ScreenManager.class);
         if (KothCombatClient.screenManager != null) {
            initializeClass(ScreenManager.class);
            KothCombatClient.screenManager.close();
         }

         initializeClass(MinecraftClient.class);
         client.send(this::finishSelfDestruct);
      }
   }

   private void finishSelfDestruct() {
      List<ClientCleanupAction> actions = new ClientStringCleanup(KothCombatClient.class)
         .collectActions(NameRegistry.class, () -> DashboardController.INSTANCE, () -> HudRenderer.INSTANCE);
      if (replaceMods.getValue()) {
         this.replaceModFiles();
      }

      if (KothCombatClient.screenManager != null) {
         KothCombatClient.screenManager.close();
         KothCombatClient.screenManager.destroy();
      }

      if (KothCombatClient.handlerManager != null) {
         KothCombatClient.handlerManager.shutdown();
      }

      if (KothCombatClient.ModuleManager != null) {
         KothCombatClient.ModuleManager.shutdownExcept(this);
      }

      AudioUtils.shutdown();
      FullscreenEffects.releaseResources();
      EventBus.clear();
      KothCombatClient.externalRendererActive = false;
      if (KothCombatClient.externalRenderer != null) {
         try {
            KothCombatClient.externalRenderer.close();
         } catch (RuntimeException var3) {
         }

         KothCombatClient.externalRenderer = null;
      }

      KothCombatClient.screenManager = null;
      KothCombatClient.handlerManager = null;
      KothCombatClient.ModuleManager = null;
      this.setEnabled(false);
      if (KothCombatClient.ModuleConfig != null) {
         KothCombatClient.ModuleConfig.close();
      }

      KothCombatClient.ModuleConfig = null;
      Set<String> strings = Collections.newSetFromMap(new IdentityHashMap<>());
      NameRegistry.collectAssignedNames(strings);
      HudRenderer.INSTANCE.collectKeybindIds(strings);
      HudRenderer.INSTANCE.resetTransientState();
      NameRegistry.clearAssignments();
      actions.forEach(ClientCleanupAction::clear);
      actions.clear();
      ClientStringCleanup.clearStrings(strings);
      strings.clear();
      System.gc();
   }

   private void replaceModFiles() {
   }

   private Path resolveModPath(String expectedProtocol, String modId) {
      try {
         CodeSource source = KothCombatClient.class.getProtectionDomain().getCodeSource();
         if (source != null && source.getLocation() != null && expectedProtocol.equalsIgnoreCase(source.getLocation().getProtocol())) {
            Path path = Path.of(source.getLocation().toURI());
            if (Files.isRegularFile(path)) {
               return path;
            }
         }
      } catch (Exception var5) {
      }

      return FabricLoader.getInstance()
         .getModContainer(modId)
         .map(container -> container.getOrigin().getPaths())
         .filter(paths -> !paths.isEmpty())
         .map(paths -> (Path)paths.get(0))
         .filter(x$0 -> Files.isRegularFile(x$0))
         .orElse(null);
   }

   private static void initializeClass(Class<?> type) {
      try {
         Class.forName(type.getName(), true, type.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }
   }

   public static void appendBootstrapSettings(SelfDestruct Module) {
      CatalogSettings.append(Module, replaceMods);
      CatalogSettings.append(Module, url);
   }

   public static void assignBootstrapSettings(SelfDestruct Module, BooleanSetting preparedReplaceMods, TextSetting preparedUrl) {
      replaceMods = preparedReplaceMods;
      url = preparedUrl;
   }
}
