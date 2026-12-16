package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.settings.list.RegistryEntryGroup;
import dev.koth.combatengine.client.utils.strings.SegmentedText;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public class EntityTypeListSetting extends RegistryListSetting<EntityType<?>> {
   private static final List<RegistryEntryGroup<EntityType<?>>> GROUPS = List.of(
      new RegistryEntryGroup<>(SegmentedText.literal("Players"), type -> type == EntityType.PLAYER),
      new RegistryEntryGroup<>(SegmentedText.literal("Hostile"), type -> type.getSpawnGroup() == SpawnGroup.MONSTER),
      new RegistryEntryGroup<>(
         SegmentedText.literal("Passive"),
         type -> type != EntityType.PLAYER && type.getSpawnGroup() != SpawnGroup.MONSTER && type.getSpawnGroup() != SpawnGroup.MISC
      ),
      new RegistryEntryGroup<>(SegmentedText.literal("Misc"), type -> type != EntityType.PLAYER && type.getSpawnGroup() == SpawnGroup.MISC)
   );

   public EntityTypeListSetting(CharSequence label) {
      super(label, (Supplier<Registry<EntityType<?>>>)(() -> Registries.ENTITY_TYPE));
   }

   public EntityTypeListSetting(CharSequence label, Predicate<Object> visibleWhen) {
      super(label, (Supplier<Registry<EntityType<?>>>)(() -> Registries.ENTITY_TYPE), visibleWhen);
   }

   public boolean accepts(Entity entity) {
      if (entity == null) {
         return false;
      } else {
         return this.getSelectedCount() == 0 ? true : this.isEntrySelected(entity.getType());
      }
   }

   @Override
   public List<RegistryEntryGroup<EntityType<?>>> getGroups() {
      return GROUPS;
   }

   @Override
   public Function<EntityType<?>, String> getEntryLabel() {
      return type -> type.getName().getString();
   }

   @Override
   public String getTypeId() {
      return "ent";
   }
}
