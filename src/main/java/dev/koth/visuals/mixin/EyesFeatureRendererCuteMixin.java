package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.EyesFeatureRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({EyesFeatureRenderer.class})
public abstract class EyesFeatureRendererCuteMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/EntityRenderState;FF)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$cuteEyes(MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, int light, EntityRenderState entityRenderState, float limbAngle, float limbDistance, CallbackInfo info) {
      if (entityRenderState instanceof LivingEntityRenderState livingEntityRenderState && ClientBridge.cuteSkinCacheApplies(livingEntityRenderState)) {
         info.cancel();
      }
   }
}
