package dev.koth.visuals.module.impl.cosmetics.knives;

import dev.koth.visuals.KothBase;
import dev.koth.visuals.module.ModuleManager;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;

import dev.koth.visuals.module.impl.cosmetics.KnivesModule;
public final class KnifeRegistry {
   public static final List<KnifeKind> KINDS = List.of(new ButterflyKnife(), new KarambitKnife(), new HuntingKnife());

   private KnifeRegistry() {
   }

   public static KnivesModule module() {
      return ModuleManager.KNIVES;
   }

   public static void warmUp() {
      for (KnifeKind knifeKind : KINDS) {
         try {
            knifeKind.warmUp();
         } catch (Throwable error) {
            KothBase.LOGGER.error("Could not load the knife {}", knifeKind.id(), error);
         }
      }
   }

   public static KnifeKind selected() {
      String text = module().knife.get();

      for (KnifeKind knifeKind : KINDS) {
         if (knifeKind.name().equals(text)) {
            return knifeKind;
         }
      }

      return KINDS.getFirst();
   }

   public static KnifeKind byId(String text) {
      for (KnifeKind knifeKind : KINDS) {
         if (knifeKind.id().equals(text)) {
            return knifeKind;
         }
      }

      return null;
   }

   public static String camo(KnifeKind selectedKind) {
      String text = module().camoSetting(selectedKind).get();
      return selectedKind.camos().contains(text) ? text : selectedKind.camos().getFirst();
   }

   public static boolean sword(ItemStack mainHandStack) {
      return !mainHandStack.isEmpty()
         && (
            mainHandStack.isIn(ItemTags.SWORDS)
               || mainHandStack.isOf(Items.WOODEN_SWORD)
               || mainHandStack.isOf(Items.COPPER_SWORD)
               || mainHandStack.isOf(Items.STONE_SWORD)
               || mainHandStack.isOf(Items.IRON_SWORD)
               || mainHandStack.isOf(Items.GOLDEN_SWORD)
               || mainHandStack.isOf(Items.DIAMOND_SWORD)
               || mainHandStack.isOf(Items.NETHERITE_SWORD)
         );
   }

   public static boolean shows(ItemStack mainHandStack, Hand hand) {
      KnivesModule knivesModule = module();
      return knivesModule.enabled() && sword(mainHandStack) && (hand == Hand.MAIN_HAND || knivesModule.offhand.enabled());
   }
}
