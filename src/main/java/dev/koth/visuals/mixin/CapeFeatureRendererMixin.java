package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.impl.cosmetics.cape.CapeRuntime;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({CapeFeatureRenderer.class})
public abstract class CapeFeatureRendererMixin {
   @Shadow
   @Final
   private BipedEntityModel<PlayerEntityRenderState> model;

   @WrapOperation(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"
      )}
   )
   private void kothv$cape(
      OrderedRenderCommandQueue orderedRenderCommandQueue,
      Model<?> model,
      Object item,
      MatrixStack matrices,
      RenderLayer renderLayer,
      int light,
      int lightValue,
      int overlay,
      @Nullable CrumblingOverlayCommand crumblingOverlayCommand,
      Operation<Void> capeModel
   ) {
      if (!(item instanceof PlayerEntityRenderState state && false)) {
         if (!(item instanceof PlayerEntityRenderState playerEntityRenderState && CapeRuntime.wears(playerEntityRenderState.skinTextures))) {
            capeModel.call(new Object[]{orderedRenderCommandQueue, model, item, matrices, renderLayer, light, lightValue, overlay, crumblingOverlayCommand});
         } else if (ClientBridge.capeRendererActive()) {
            ClientBridge.capeRendererSubmit(this.model, playerEntityRenderState, matrices, orderedRenderCommandQueue, light, overlay);
         } else {
            capeModel.call(new Object[]{orderedRenderCommandQueue, model, item, matrices, renderLayer, light, lightValue, overlay, crumblingOverlayCommand});
            orderedRenderCommandQueue.submitModel(this.model, playerEntityRenderState, matrices, RenderLayers.eyes(CapeRuntime.GLOW), light, OverlayTexture.DEFAULT_UV, 0, null);
         }
      }
   }
}
