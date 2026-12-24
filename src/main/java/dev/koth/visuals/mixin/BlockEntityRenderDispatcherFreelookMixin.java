package dev.koth.visuals.mixin;

import dev.koth.visuals.render.freelook.FreelookCut;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({BlockEntityRenderManager.class})
public abstract class BlockEntityRenderDispatcherFreelookMixin {
   @Inject(
      method = {"getRenderState(Lnet/minecraft/block/entity/BlockEntity;FLnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)Lnet/minecraft/client/render/block/entity/state/BlockEntityRenderState;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$freelookInFront(
      BlockEntity blockEntity, float tickProgress, @Nullable CrumblingOverlayCommand crumblingOverlayCommand, CallbackInfoReturnable<BlockEntityRenderState> blockEntityRenderStateCallbackInfoReturnable
   ) {
      if (FreelookCut.hides(blockEntity.getPos())) {
         blockEntityRenderStateCallbackInfoReturnable.setReturnValue(null);
      }
   }
}
