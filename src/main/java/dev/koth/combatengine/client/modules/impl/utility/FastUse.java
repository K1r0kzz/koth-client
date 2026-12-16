package dev.koth.combatengine.client.modules.impl.utility;

import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.interaction.ItemUseEvent;
import dev.koth.combatengine.client.init.CatalogText;
import dev.koth.combatengine.client.mixin.accessor.MinecraftClientAccessor;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.ModuleCategory;
import dev.koth.combatengine.client.modules.ModuleInfo;
import dev.koth.combatengine.client.settings.FloatRangeSetting;
import dev.koth.combatengine.client.settings.ItemListSetting;
import dev.koth.combatengine.client.settings.specialized.FastUseItemListSetting;
import net.minecraft.item.Item;

public class FastUse extends Module {
   public static final CharSequence BLOCKS_GROUP = CatalogText.literal("Blocks");
   public static final CharSequence FOOD_GROUP = CatalogText.literal("Food");
   public static final CharSequence POTIONS_GROUP = CatalogText.literal("Potions");
   public static final CharSequence ENDER_PEARLS_GROUP = CatalogText.literal("Ender Pearls");
   public static final CharSequence THROWABLES_GROUP = CatalogText.literal("Throwables");
   public static final CharSequence BUCKETS_GROUP = CatalogText.literal("Buckets");
   public static final CharSequence FIREWORKS_GROUP = CatalogText.literal("Fireworks");
   public static FloatRangeSetting delay;
   public static ItemListSetting items = new FastUseItemListSetting(CatalogText.literal("Items"));

   public FastUse() {
      super(new ModuleInfo(CatalogText.literal("Fast Use"), CatalogText.literal("Faster item use"), ModuleCategory.UTILITY));
   }

   @Override
   public void postInitialize() {
      delay.tooltip(CatalogText.literal("Timing"));
   }

   @Subscribe
   private void onItemUsePost(ItemUseEvent.Post event) {
      if (!this.isOutsideWorld()) {
         if (client.interactionManager != null && !client.interactionManager.isBreakingBlock()) {
            if (items.getSelectedCount() > 0) {
               Item mainHandItem = client.player.getMainHandStack().getItem();
               Item offHandItem = client.player.getOffHandStack().getItem();
               if (!items.isEntrySelected(mainHandItem) && !items.isEntrySelected(offHandItem)) {
                  return;
               }
            }

            ((MinecraftClientAccessor)client).setItemUseCooldown((int)delay.sampleUniform());
         }
      }
   }
}
