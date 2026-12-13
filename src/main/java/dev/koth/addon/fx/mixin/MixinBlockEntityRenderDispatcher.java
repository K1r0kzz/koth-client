package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.module.impl.render.XrayModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer.CrumblingOverlayCommand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(value = BlockEntityRenderManager.class)
public abstract class MixinBlockEntityRenderDispatcher {
   @Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true)
   private void kothfx$xraySkipHiddenBlockEntity(BlockEntity blockEntity, float partialTick, CrumblingOverlayCommand overlay, CallbackInfoReturnable<BlockEntityRenderState> cir) {
      XrayModule.Snapshot snapshot = XrayModule.active;
      if (snapshot != null) {
         World level = blockEntity.getWorld();
         if (level != null) {
            BlockPos pos = blockEntity.getPos();
            BlockState state = blockEntity.getCachedState();
            if (snapshot.alphaFor(level, state, pos) <= 0.0F) {
               cir.setReturnValue(null);
            }
         }
      }
   }
}
