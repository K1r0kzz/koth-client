package dev.koth.simon.utils;

import java.util.Locale;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

/**
 * chat-v4 LimitValue / ItemLimitData: a comma-separated list of item IDs or groups ("swords", "axes", "pickaxes",
 * "shovels", "hoes", "maces"). An empty list allows nothing.
 */
public final class ItemLimit {
   private ItemLimit() {
   }

   public static boolean matches(ItemStack stack, String list) {
      if (stack == null || stack.isEmpty() || list == null || list.isBlank()) {
         return false;
      }

      String id = Registries.ITEM.getId(stack.getItem()).toString().toLowerCase(Locale.ROOT);
      String path = id.substring(id.indexOf(':') + 1);
      for (String token : list.split(",")) {
         String clean = token.trim().toLowerCase(Locale.ROOT);
         if (clean.isEmpty()) {
            continue;
         }

         if (id.equals(clean) || path.equals(clean)) {
            return true;
         }

         String group = switch (clean) {
            case "swords" -> "_sword";
            case "axes" -> "_axe";
            case "pickaxes" -> "_pickaxe";
            case "shovels" -> "_shovel";
            case "hoes" -> "_hoe";
            case "maces" -> "mace";
            default -> null;
         };
         if (group != null && path.endsWith(group)) {
            return true;
         }
      }

      return false;
   }
}
