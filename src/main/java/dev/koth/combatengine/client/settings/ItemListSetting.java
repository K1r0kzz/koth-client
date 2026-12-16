package dev.koth.combatengine.client.settings;

import dev.koth.combatengine.client.MinecraftAccess;
import dev.koth.combatengine.client.settings.list.RegistryEntryGroup;
import dev.koth.combatengine.client.utils.items.ItemGroups;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public class ItemListSetting extends RegistryListSetting<Item> implements MinecraftAccess {
   public ItemListSetting(CharSequence label) {
      super(label, (Supplier<Registry<Item>>)(() -> Registries.ITEM));
   }

   public ItemListSetting(CharSequence label, Predicate<Object> visibleWhen) {
      super(label, (Supplier<Registry<Item>>)(() -> Registries.ITEM), visibleWhen);
   }

   @Override
   public String getTypeId() {
      return "itm";
   }

   @Override
   public List<RegistryEntryGroup<Item>> getGroups() {
      return ItemGroups.copyGroups();
   }

   @Override
   public Function<Item, String> getEntryLabel() {
      return item -> new ItemStack(item).getName().getString();
   }

   public boolean acceptsHeldItem() {
      if (this.getSelectedCount() == 0) {
         return true;
      } else if (CLIENT.player == null) {
         return false;
      } else {
         ItemStack stack = CLIENT.player.getMainHandStack();
         return this.isEntrySelected(stack.isEmpty() ? Items.AIR : stack.getItem());
      }
   }
}
