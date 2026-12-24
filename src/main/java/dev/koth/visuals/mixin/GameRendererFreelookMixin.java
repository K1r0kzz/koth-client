package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.visuals.module.ModuleManager;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public abstract class GameRendererFreelookMixin {
   @Unique
   private static final float kothv$handDrop = 0.85F;

   @Inject(
      method = {"render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothv$freelookFrame(RenderTickCounter renderTickCounter, boolean tick, CallbackInfo info) {
      ModuleManager.FREELOOK.frame();
   }

   @ModifyExpressionValue(
      method = {"renderHand(FZLorg/joml/Matrix4f;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/option/Perspective;isFirstPerson()Z"
      )}
   )
   private boolean kothv$freelookHands(boolean renderHand) {
      return renderHand || ModuleManager.FREELOOK.inHead();
   }

   @WrapOperation(
      method = {"renderHand(FZLorg/joml/Matrix4f;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/network/ClientPlayerEntity;I)V"
      )}
   )
   private void kothv$sinkHands(
      HeldItemRenderer heldItemRenderer, float tickProgress, MatrixStack matrices, OrderedRenderCommandQueue orderedRenderCommandQueue, ClientPlayerEntity player, int light, Operation<Void> voidOperation
   ) {
      float handsDown = ModuleManager.FREELOOK.handsDown();
      if (!ModuleManager.FREELOOK.active() || handsDown <= 0.0F) {
         voidOperation.call(new Object[]{heldItemRenderer, tickProgress, matrices, orderedRenderCommandQueue, player, light});
      } else if (!(handsDown >= 1.0F)) {
         matrices.push();
         matrices.translate(0.0F, -0.85F * handsDown * handsDown, 0.0F);
         voidOperation.call(new Object[]{heldItemRenderer, tickProgress, matrices, orderedRenderCommandQueue, player, light});
         matrices.pop();
      }
   }
}
