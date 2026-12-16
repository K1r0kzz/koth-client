package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.settings.list.RegistryEntryGroup;
import dev.koth.combatengine.client.settings.list.SelectionState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;

public class RegistryListSetting<T> extends Setting {
   private final Supplier<Registry<T>> registry;
   private final Set<Identifier> selectedIds = new HashSet<>();

   public RegistryListSetting(CharSequence label, Registry<T> registry) {
      this(label, (Supplier<Registry<T>>)(() -> registry));
   }

   public RegistryListSetting(CharSequence label, Supplier<Registry<T>> registry) {
      super(label);
      this.registry = registry;
   }

   public RegistryListSetting(CharSequence label, Registry<T> registry, Predicate<Object> visibleWhen) {
      this(label, (Supplier<Registry<T>>)(() -> registry), visibleWhen);
   }

   public RegistryListSetting(CharSequence label, Supplier<Registry<T>> registry, Predicate<Object> visibleWhen) {
      this(label, registry);
      this.setVisibilityPredicate(visibleWhen);
   }

   public Registry<T> getRegistry() {
      return this.registry.get();
   }

   public boolean isEntrySelected(T entry) {
      if (entry == null) {
         return false;
      } else {
         RegistryKey<T> key = (RegistryKey<T>)this.getRegistry().getKey(entry).orElse(null);
         return key == null ? false : this.selectedIds.contains(key.getValue());
      }
   }

   public boolean isIdSelected(Identifier id) {
      return id != null && this.selectedIds.contains(id);
   }

   public void setEntrySelected(T entry, boolean selected) {
      if (entry != null) {
         RegistryKey<T> key = (RegistryKey<T>)this.getRegistry().getKey(entry).orElse(null);
         if (key != null) {
            this.setIdSelected(key.getValue(), selected);
         }
      }
   }

   public void setIdSelected(Identifier id, boolean selected) {
      if (id != null) {
         boolean changed = selected ? this.selectedIds.add(id) : this.selectedIds.remove(id);
         if (changed) {
            this.notifyChanged();
         }
      }
   }

   public Set<Identifier> getSelectedIds() {
      return Collections.unmodifiableSet(this.selectedIds);
   }

   public void replaceSelectedIds(Collection<Identifier> ids) {
      this.selectedIds.clear();
      if (ids != null) {
         this.selectedIds.addAll(ids);
      }

      this.notifyChanged();
   }

   public void setGroupSelected(RegistryEntryGroup<T> group, boolean selected) {
      if (group != null) {
         Registry<T> currentRegistry = this.getRegistry();
         boolean changed = false;

         for (T entry : currentRegistry) {
            if (group.matches(entry)) {
               RegistryKey<T> key = (RegistryKey<T>)currentRegistry.getKey(entry).orElse(null);
               if (key != null) {
                  Identifier id = key.getValue();
                  if (selected ? this.selectedIds.add(id) : this.selectedIds.remove(id)) {
                     changed = true;
                  }
               }
            }
         }

         if (changed) {
            this.notifyChanged();
         }
      }
   }

   public SelectionState getGroupState(RegistryEntryGroup<T> group) {
      if (group == null) {
         return SelectionState.NONE;
      } else {
         Registry<T> currentRegistry = this.getRegistry();
         List<T> matching = new ArrayList<>();

         for (T entry : currentRegistry) {
            if (group.matches(entry)) {
               matching.add(entry);
            }
         }

         if (matching.isEmpty()) {
            return SelectionState.NONE;
         } else {
            int selected = 0;

            for (T entryx : matching) {
               RegistryKey<T> key = (RegistryKey<T>)currentRegistry.getKey(entryx).orElse(null);
               if (key != null && this.selectedIds.contains(key.getValue())) {
                  selected++;
               }
            }

            if (selected == 0) {
               return SelectionState.NONE;
            } else {
               return selected == matching.size() ? SelectionState.ALL : SelectionState.PARTIAL;
            }
         }
      }
   }

   public int getSelectedCount() {
      return this.selectedIds.size();
   }

   public List<RegistryEntryGroup<T>> getGroups() {
      return List.of();
   }

   public Predicate<T> getEntryFilter() {
      return entry -> true;
   }

   public Function<T, String> getEntryLabel() {
      return Object::toString;
   }

   public Supplier<Registry<T>> getRegistrySupplier() {
      return this.registry;
   }

   @Override
   public String getTypeId() {
      return "reg";
   }
}
