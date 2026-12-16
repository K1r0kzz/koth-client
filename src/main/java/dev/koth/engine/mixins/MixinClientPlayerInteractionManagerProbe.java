package dev.koth.engine.mixins;

import dev.koth.engine.categories.donutsmp.Bloodhound;
import dev.koth.engine.categories.misc.Fastbreak;
import dev.koth.engine.core.ModuleRegistry;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.item.BlockItem;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientPlayerInteractionManager.class})
public abstract class MixinClientPlayerInteractionManagerProbe {
   @Inject(
      method = {"method_2896(Lnet/minecraft/class_746;Lnet/minecraft/class_1268;Lnet/minecraft/class_3965;)Lnet/minecraft/class_1269;"},
      at = {@At("RETURN")}
   )
   private void kothTrackOwnBlockInteraction(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> result) {
      if (player != null && hit != null && result.getReturnValue() != null && ((ActionResult)result.getReturnValue()).isAccepted()) {
         Bloodhound.onOwnBlockInteraction(hit.getBlockPos());
         if (player.getStackInHand(hand).getItem() instanceof BlockItem) {
            Bloodhound.onOwnBlockInteraction(hit.getBlockPos().offset(hit.getSide()));
         }
      }
   }

   @Inject(
      method = {"method_2899(Lnet/minecraft/class_2338;)Z"},
      at = {@At("HEAD")}
   )
   private void kothOnBreakBlock(BlockPos pos2, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      Fastbreak fb = (Fastbreak)ModuleRegistry.getModule(Fastbreak.class);
      if (fb != null && fb.isEnabled() && fb.isBase()) {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc.world != null) {
            BlockState original = mc.world.getBlockState(pos2);
            if (!original.isAir()) {
               fb.handlePaceToggle(pos2.toImmutable(), original);
            }
         }
      }
   }
}
