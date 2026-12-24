package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.visuals.render.afterglow.AfterglowManager;
import java.util.List;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.EntityRenderState.ShadowPiece;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({EntityRenderManager.class})
public abstract class EntityRenderDispatcherAfterglowMixin {
   private static final String RENDERER_SUBMIT = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V";
   private static final String SUBMIT_SHADOW = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitShadow(Lcom/mojang/blaze3d/vertex/PoseStack;FLjava/util/List;)V";

   @Inject(
      method = {"getAndUpdateRenderState(Lnet/minecraft/entity/Entity;F)Lnet/minecraft/client/render/entity/state/EntityRenderState;"},
      at = {@At("RETURN")}
   )
   private void kothv$extract(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
      AfterglowManager.extract(entity, cir.getReturnValue());
   }

   @Inject(
      method = {"render(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/client/render/state/CameraRenderState;DDDLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$beginSubmit(
      EntityRenderState state,
      CameraRenderState cameraState,
      double x,
      double y,
      double z,
      MatrixStack matrices,
      OrderedRenderCommandQueue queue,
      CallbackInfo info
   ) {
      if (AfterglowManager.beginSubmit(state, x, y, z)) {
         info.cancel();
      }
   }

   @WrapOperation(
      method = {"render(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/client/render/state/CameraRenderState;DDDLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/entity/EntityRenderer;render(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V"
      )}
   )
   private void kothv$dissolve(
      EntityRenderer<?, ?> entityRenderer, EntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState cameraState, Operation<Void> operation
   ) {
      operation.call(new Object[]{entityRenderer, state, matrices, AfterglowManager.collector(state, queue), cameraState});
   }

   @WrapOperation(
      method = {"render(Lnet/minecraft/client/render/entity/state/EntityRenderState;Lnet/minecraft/client/render/state/CameraRenderState;DDDLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitShadowPieces(Lnet/minecraft/client/util/math/MatrixStack;FLjava/util/List;)V"
      )}
   )
   private void kothv$shadow(
      OrderedRenderCommandQueue queue,
      MatrixStack matrices,
      float shadowRadius,
      List<ShadowPiece> shadowPieces,
      Operation<Void> operation,
      @Local(argsOnly = true) EntityRenderState state
   ) {
      operation.call(new Object[]{queue, matrices, shadowRadius, AfterglowManager.shadow(state, shadowPieces)});
   }
}
