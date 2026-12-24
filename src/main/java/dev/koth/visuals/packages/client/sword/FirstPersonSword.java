package dev.koth.visuals.packages.client.sword;

import dev.koth.visuals.player.hand.HandTrailRenderer;
import dev.koth.visuals.module.impl.cosmetics.knives.FirstPersonKnifeContext;
import dev.koth.visuals.module.impl.cosmetics.knives.KnifeKind;
import dev.koth.visuals.module.impl.cosmetics.knives.KnifeRegistry;
import dev.koth.visuals.module.impl.cosmetics.KnivesModule;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;

public final class FirstPersonSword {
   private FirstPersonSword() {
   }

   public static boolean render(
      AbstractClientPlayerEntity player,
      Hand hand,
      ItemStack stack,
      float attack,
      float equip,
      float partialTick,
      MatrixStack poses,
      OrderedRenderCommandQueue collector,
      int light,
      EntityRenderManager dispatcher
   ) {
      if (KnifeRegistry.shows(stack, hand) && !player.isSpectator()) {
         if (player.isUsingItem() && player.getActiveHand() == hand) {
            return false;
         } else {
            KnifeKind selected = KnifeRegistry.selected();
            Arm mainArm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
            int side = mainArm == Arm.RIGHT ? 1 : -1;
            float frame = SwingController.frame(hand, stack, selected, attack);
            KnivesModule module = KnifeRegistry.module();
            poses.push();

            boolean drawFirstPerson;
            try {
               if (side < 0) {
                  poses.scale(-1.0F, 1.0F, 1.0F);
               }

               FirstPersonKnifeContext firstPersonKnifeContext = new FirstPersonKnifeContext(
                  player,
                  hand,
                  side,
                  attack,
                  equip,
                  frame,
                  partialTick,
                  poses,
                  collector,
                  light,
                  KnifeRegistry.camo(selected),
                  module.size.get().floatValue(),
                  SwingController.otherHandFree(hand),
                  stack.hasGlint(),
                  dispatcher
               );
               drawFirstPerson = selected.drawFirstPerson(firstPersonKnifeContext);
            } finally {
               poses.pop();
               HandTrailRenderer.sweeps(true);
            }

            return drawFirstPerson;
         }
      } else {
         return false;
      }
   }
}
