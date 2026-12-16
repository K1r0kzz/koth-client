package dev.koth.combatengine.client.modules;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.EventBus;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class ModuleManager {
   private final CopyOnWriteArrayList<Module> features = new CopyOnWriteArrayList<>();
   private final Map<Class<? extends Module>, Module> featuresByClass = new ConcurrentHashMap<>();
   private final Map<ModuleCategory, List<Module>> featuresByCategory = new ConcurrentHashMap<>();
   private volatile boolean shuttingDown;

   public void addFeatures(CopyOnWriteArrayList<Module> additions) {
      this.features.addAll(additions);

      for (Module feature : additions) {
         this.featuresByClass.put((Class<? extends Module>)feature.getClass(), feature);
      }
   }

   public CopyOnWriteArrayList<Module> sort(CopyOnWriteArrayList<Module> input) {
      input.removeIf(Module::isFilteredFromDefaultList);
      input.sort((first, second) -> compareNamesIgnoreCase(first.getName(), second.getName()));
      return input;
   }

   public void addCategoryCache(Map<ModuleCategory, List<Module>> categories) {
      this.featuresByCategory.putAll(categories);
   }

   public void addFeatureToLists(Module feature) {
      this.features.add(feature);
      this.featuresByCategory.get(feature.getCategory()).add(feature);
   }

   public void removeFeatureFromLists(Module feature) {
      this.features.remove(feature);
      this.featuresByCategory.get(feature.getCategory()).remove(feature);
   }

   public Module findFeature(Class<?> type) {
      return this.shuttingDown ? null : this.featuresByClass.get(type);
   }

   public List<Module> featuresInCategory(ModuleCategory moduleCategory) {
      return this.shuttingDown ? Collections.emptyList() : this.featuresByCategory.getOrDefault(moduleCategory, Collections.emptyList());
   }

   public static List<Module> allFeatures() {
      ModuleManager manager = KothCombatClient.ModuleManager;
      return manager != null && !manager.shuttingDown ? Collections.unmodifiableList(manager.features) : Collections.emptyList();
   }

   public static Optional<Module> find(Class<?> type) {
      ModuleManager manager = KothCombatClient.ModuleManager;
      return manager != null && !manager.shuttingDown ? Optional.ofNullable(manager.findFeature(type)) : Optional.empty();
   }

   public void shutdownExcept(Module exempt) {
      this.shuttingDown = true;

      for (Module feature : this.features) {
         if (feature != null && feature != exempt) {
            try {
               feature.setEnabled(false);
            } catch (Exception var5) {
            }

            EventBus.unregister(feature);
            feature.settings.clear();
         }
      }

      this.features.clear();
      this.featuresByClass.clear();
      this.featuresByCategory.clear();
   }

   public CopyOnWriteArrayList<Module> getFeatures() {
      return this.features;
   }

   public Map<Class<? extends Module>, Module> getFeaturesByClass() {
      return this.featuresByClass;
   }

   public Map<ModuleCategory, List<Module>> getFeaturesByCategory() {
      return this.featuresByCategory;
   }

   public boolean isShuttingDown() {
      return this.shuttingDown;
   }

   private static int compareNamesIgnoreCase(CharSequence first, CharSequence second) {
      if (first == second) {
         return 0;
      } else if (first == null) {
         return -1;
      } else if (second == null) {
         return 1;
      } else {
         int firstLength = first.length();
         int secondLength = second.length();
         int sharedLength = Math.min(firstLength, secondLength);

         for (int index = 0; index < sharedLength; index++) {
            char left = Character.toLowerCase(first.charAt(index));
            char right = Character.toLowerCase(second.charAt(index));
            if (left != right) {
               return left - right;
            }
         }

         return firstLength - secondLength;
      }
   }
}
