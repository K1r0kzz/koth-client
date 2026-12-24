package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.wings.WingsRuntime;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ElytraFeatureRenderer.class})
public abstract class ElytraFeatureRendererMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$wingsInstead(
      MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, BipedEntityRenderState bipedEntityRenderState, float limbAngle, float limbDistance, CallbackInfo info
   ) {
      if (bipedEntityRenderState instanceof PlayerEntityRenderState state && WingsRuntime.hidesElytra(state)) {
         info.cancel();
      }
   }
}
