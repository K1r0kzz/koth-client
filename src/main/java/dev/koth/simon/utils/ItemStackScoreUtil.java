package dev.koth.simon.utils;

import dev.koth.combat.Inv;
import net.minecraft.component.ComponentMap;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;

/**
 * chat-v4 gg.simon.utils.ItemStackScoreUtil, 1.21.4+/1.21.6+ branches: values come from the item's DEFAULT
 * components (Item.components()), summing every attribute modifier of the attribute regardless of slot.
 */
public final class ItemStackScoreUtil {
   private ItemStackScoreUtil() {
   }

   /** chat-v4 loop over ItemAttributeModifiersComponent entries whose attribute equals the given one. */
   private static double attribute(Item item, RegistryEntry<EntityAttribute> attribute) {
      double total = 0.0;
      ComponentMap dataComponentMap = item.getComponents();
      AttributeModifiersComponent component = dataComponentMap.get(DataComponentTypes.ATTRIBUTE_MODIFIERS);
      if (component == null) {
         return 0.0;
      }

      for (AttributeModifiersComponent.Entry entry : component.modifiers()) {
         if (entry.attribute().equals(attribute)) {
            total += entry.modifier().value();
         }
      }

      return total;
   }

   /** chat-v4 h(Item): translation key contains "_sword". */
   public static boolean h(Item item) {
      String string = item.getTranslationKey();
      return string != null && !string.isEmpty() ? string.contains("_sword") : false;
   }

   /** chat-v4 I(Item): has a TOOL component. */
   public static boolean I(Item item) {
      return item.getComponents().get(DataComponentTypes.TOOL) != null;
   }

   /** chat-v4 R(Item), 1.21.6+: has an EQUIPPABLE component whose slot is an armor slot. */
   public static boolean R(Item item) {
      EquippableComponent equippable = item.getComponents().get(DataComponentTypes.EQUIPPABLE);
      return equippable == null ? false : equippable.slot().isArmorSlot();
   }

   /** chat-v4 a$src$F$2aw1mh: sum of ATTACK_DAMAGE modifiers of a sword or tool. */
   public static float attackDamage(ItemStack itemStack) {
      if (itemStack != null && !itemStack.isEmpty()) {
         Item item = itemStack.getItem();
         if (!h(item) && !I(item)) {
            return 0.0F;
         } else {
            return (float)attribute(item, EntityAttributes.ATTACK_DAMAGE);
         }
      } else {
         return 0.0F;
      }
   }

   /** chat-v4 I$src$F$dh3k81: sharpness * 1.25 + attack damage + fire aspect * 0.01. */
   public static float weaponScore(ItemStack itemStack) {
      if (itemStack != null && !itemStack.isEmpty()) {
         Item item = itemStack.getItem();
         if (!h(item) && !I(item)) {
            return 0.0F;
         } else {
            float f = attackDamage(itemStack);
            return Inv.level(itemStack, Enchantments.SHARPNESS) * 1.25F + f + Inv.level(itemStack, Enchantments.FIRE_ASPECT) * 0.01F;
         }
      } else {
         return 0.0F;
      }
   }

   /** chat-v4 t -> H(Item): 3 - EquipmentSlot index (0 helmet, 1 chestplate, 2 leggings, 3 boots), -1 if not armor. */
   public static int t(ItemStack itemStack) {
      if (itemStack.isEmpty()) {
         return -1;
      }

      Item item = itemStack.getItem();
      if (!R(item)) {
         return -1;
      }

      int n = -1;
      EquippableComponent equippable = item.getComponents().get(DataComponentTypes.EQUIPPABLE);
      if (equippable != null) {
         n = equippable.slot().getEntitySlotId();
      }

      return 3 - n;
   }

   /** chat-v4 P: sum of ARMOR modifiers. */
   public static double P(ItemStack itemStack) {
      if (itemStack.isEmpty()) {
         return 0.0;
      }

      Item item = itemStack.getItem();
      return !R(item) ? 0.0 : attribute(item, EntityAttributes.ARMOR);
   }

   /** chat-v4 d: armor + protection level. */
   public static double d(ItemStack itemStack) {
      if (itemStack.isEmpty()) {
         return 0.0;
      }

      Item item = itemStack.getItem();
      return !R(item) ? 0.0 : P(itemStack) + Inv.level(itemStack, Enchantments.PROTECTION);
   }

   /** chat-v4 e: sum of ARMOR_TOUGHNESS modifiers. */
   public static double e(ItemStack itemStack) {
      if (itemStack.isEmpty()) {
         return 0.0;
      }

      Item item = itemStack.getItem();
      return !R(item) ? 0.0 : attribute(item, EntityAttributes.ARMOR_TOUGHNESS);
   }

   /** chat-v4 I(ItemStack) = d + e. */
   public static double I(ItemStack itemStack) {
      if (itemStack.isEmpty()) {
         return 0.0;
      }

      Item item = itemStack.getItem();
      if (!R(item)) {
         return 0.0;
      } else {
         double d = d(itemStack);
         double d2 = e(itemStack);
         return d + d2;
      }
   }

   /** chat-v4 L: I + 0.1 per feather falling, fire protection and blast protection level. */
   public static double L(ItemStack itemStack) {
      if (itemStack.isEmpty()) {
         return 0.0;
      }

      Item item = itemStack.getItem();
      if (!R(item)) {
         return 0.0;
      }

      double d = I(itemStack);
      int n3 = Inv.level(itemStack, Enchantments.FEATHER_FALLING);
      if (n3 > 0) {
         d += n3 * 0.1;
      }

      int n2;
      if ((n2 = Inv.level(itemStack, Enchantments.FIRE_PROTECTION)) > 0) {
         d += n2 * 0.1;
      }

      int n;
      if ((n = Inv.level(itemStack, Enchantments.BLAST_PROTECTION)) > 0) {
         d += n * 0.1;
      }

      return d;
   }
}
