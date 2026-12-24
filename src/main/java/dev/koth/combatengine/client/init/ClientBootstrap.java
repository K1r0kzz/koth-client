package dev.koth.combatengine.client.init;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.chunk.ChunkController;
import dev.koth.combatengine.client.chunk.ChunkScanManager;
import dev.koth.combatengine.client.config.ModuleConfig;
import dev.koth.combatengine.client.friends.FriendManager;
import dev.koth.combatengine.client.gui.ScreenManager;
import dev.koth.combatengine.client.handlers.HandlerManager;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleManager;
import dev.koth.combatengine.client.particle.ParticleManager;
import dev.koth.combatengine.client.utils.audio.AudioUtils;
import dev.koth.combatnative.natives.OfflineSession;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

public final class ClientBootstrap {
   private static ClientBootstrap.State state = ClientBootstrap.State.NEW;
   private static ClientBootstrap.Result result;
   private static Throwable failure;

   private ClientBootstrap() {
   }

   public static synchronized void prepare() {
      if (state != ClientBootstrap.State.PREPARED && state != ClientBootstrap.State.INITIALIZED) {
         if (state != ClientBootstrap.State.NEW) {
            throw new IllegalStateException("Cannot preLaunch from " + state, failure);
         } else {
            OfflineSession.shared().markInitialized();
            state = ClientBootstrap.State.PREPARED;
         }
      }
   }

   public static synchronized ClientBootstrap.Result initializeCatalog() {
      if (state == ClientBootstrap.State.INITIALIZED) {
         return result;
      } else {
         requirePrepared();
         return initializeGraph(FeatureCatalog::definitions);
      }
   }

   public static synchronized ClientBootstrap.Result initialize(List<FeatureDefinition> definitions) {
      if (state == ClientBootstrap.State.INITIALIZED) {
         return result;
      } else {
         requirePrepared();
         checkDefinitions(definitions);
         return initializeGraph(() -> definitions);
      }
   }

   /** The catalog must have modules, each with its own name. There is no fixed count: a new module must not stop the game. */
   private static void checkDefinitions(List<FeatureDefinition> definitions) {
      if (definitions.isEmpty()) {
         throw new IllegalArgumentException("The Module catalog is empty");
      }

      java.util.Set<String> names = new java.util.HashSet<>();
      for (FeatureDefinition definition : definitions) {
         if (!names.add(definition.name())) {
            throw new IllegalArgumentException("Module defined twice: " + definition.name());
         }
      }
   }

   private static void requirePrepared() {
      if (state != ClientBootstrap.State.PREPARED) {
         throw new IllegalStateException("Expected preLaunch, state=" + state, failure);
      }
   }

   private static ClientBootstrap.Result initializeGraph(Supplier<List<FeatureDefinition>> definitionSource) {
      state = ClientBootstrap.State.INITIALIZING;

      try {
         KothCombatClient.friendManager = new FriendManager();
         KothCombatClient.particleManager = new ParticleManager();
         KothCombatClient.handlerManager = new HandlerManager();
         KothCombatClient.ChunkController = new ChunkController();
         AudioUtils.preload();
         KothCombatClient.ModuleManager = new ModuleManager();
         KothCombatClient.ModuleConfig = new ModuleConfig();
         KothCombatClient.ModuleConfig.loading = true;
         List<FeatureDefinition> definitions = definitionSource.get();
         checkDefinitions(definitions);
         {
            List<Module> allocated = new ArrayList<>();
            List<FeatureDefinition> allocatedDefinitions = new ArrayList<>();
            List<ClientBootstrap.SkippedFeature> skipped = new ArrayList<>();

            for (FeatureDefinition definition : definitions) {
               Module Module;
               try {
                  Module = definition.constructor().get();
                  if (Module == null) {
                     throw new IllegalStateException("Module constructor returned null: " + definition.name());
                  }
               } catch (Throwable var15) {
                  skipped.add(new ClientBootstrap.SkippedFeature(definition.name(), var15));
                  KothCombatClient.LOGGER.error("Skipped Module allocation " + definition.name(), var15);
                  continue;
               }

               allocated.add(Module);
               allocatedDefinitions.add(definition);
            }

            CopyOnWriteArrayList<Module> featureList = new CopyOnWriteArrayList<>();
            Map<Module, ModuleCategory> featureCategories = new IdentityHashMap<>();

            for (int index = 0; index < allocated.size(); index++) {
               Module Module = allocated.get(index);
               FeatureDefinition definition = allocatedDefinitions.get(index);
               definition.initializeSettings().accept(Module);
               featureList.add(Module);
               featureCategories.put(Module, definition.moduleCategory());
            }

            CopyOnWriteArrayList<Module> sorted;
            try {
               sorted = KothCombatClient.ModuleManager.sort(featureList);
            } catch (Throwable var14) {
               KothCombatClient.LOGGER.error("ModuleManager.sort threw; native fallback preserves the input list", var14);
               sorted = featureList;
            }

            if (sorted == null) {
               throw new IllegalStateException("ModuleManager.sort returned no list");
            } else {
               KothCombatClient.ModuleManager.addFeatures(sorted);
               Map<ModuleCategory, List<Module>> categories = new ConcurrentHashMap<>();
               ModuleCategory[] categoryValues = ModuleCategory.values();

               for (ModuleCategory moduleCategory : categoryValues) {
                  categories.put(moduleCategory, new ArrayList<>());
               }

               for (Module Module : sorted) {
                  ModuleCategory moduleCategory = featureCategories.getOrDefault(Module, ModuleCategory.INTERNALS);
                  categories.get(moduleCategory).add(Module);
               }

               for (ModuleCategory moduleCategory : categoryValues) {
                  categories.put(moduleCategory, Collections.unmodifiableList(categories.get(moduleCategory)));
               }

               KothCombatClient.ModuleManager.addCategoryCache(categories);
               KothCombatClient.screenManager = new ScreenManager();
               KothCombatClient.screenManager.initialize();
               KothCombatClient.ChunkScanManager = new ChunkScanManager();
               KothCombatClient.handlerManager.initialize();
               KothCombatClient client = new KothCombatClient();
               client.onInitialize();
               result = new ClientBootstrap.Result(
                  client, List.copyOf(allocated), List.copyOf(sorted), Collections.unmodifiableMap(categories), List.copyOf(skipped)
               );
               state = ClientBootstrap.State.INITIALIZED;
               return result;
            }
         }
      } catch (Error | RuntimeException var16) {
         state = ClientBootstrap.State.FAILED;
         failure = var16;
         throw var16;
      }
   }

   public static synchronized ClientBootstrap.State state() {
      return state;
   }

   public record Result(
      KothCombatClient client,
      List<Module> allocated,
      List<Module> registered,
      Map<ModuleCategory, List<Module>> categories,
      List<ClientBootstrap.SkippedFeature> skipped
   ) {
   }

   public record SkippedFeature(String name, Throwable cause) {
   }

   public static enum State {
      NEW,
      PREPARED,
      INITIALIZING,
      INITIALIZED,
      FAILED;
   }
}
