package dev.koth.combatengine.client.runtime.api;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

public class ItemStackView {
   private final ItemStack stack;

   public ItemStackView(ItemStack stack) {
      this.stack = stack;
   }

   public boolean isEmpty() {
      return this.stack.isEmpty();
   }

   public int getCount() {
      return this.stack.getCount();
   }

   public int getMaxCount() {
      return this.stack.getMaxCount();
   }

   public String getName() {
      return this.stack.getName().getString();
   }

   public String getId() {
      return Registries.ITEM.getId(this.stack.getItem()).toString();
   }

   public String getLore() {
      LoreComponent lore = (LoreComponent)this.stack.get(DataComponentTypes.LORE);
      if (lore == null) {
         return "";
      } else {
         StringBuilder text = new StringBuilder();

         for (Text line : lore.lines()) {
            if (!text.isEmpty()) {
               text.append('\n');
            }

            text.append(line.getString());
         }

         return text.toString();
      }
   }
}
