package dev.koth.addon.fx.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.VertexSorter;
import dev.koth.addon.fx.module.impl.render.XrayModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.chunk.BlockBufferAllocatorStorage;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.client.render.chunk.SectionBuilder;
import net.minecraft.client.render.chunk.SectionBuilder.RenderData;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(value = SectionBuilder.class)
public abstract class MixinSectionCompiler {
   @WrapOperation(method = "build",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/chunk/ChunkRendererRegion;method_8320(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockState;")
   )
   private BlockState kothfx$xrayBlockState(ChunkRendererRegion region, BlockPos pos, Operation<BlockState> original) {
      BlockState state = (BlockState)original.call(new Object[]{region, pos});
      XrayModule.Snapshot snapshot = XrayModule.active;
      if (snapshot != null && !state.isAir()) {
         float[] alphaSlot = XrayModule.CURRENT_ALPHA.get();
         float alpha = snapshot.alphaFor(region, state, pos);
         alphaSlot[0] = alpha;
         return alpha <= 0.0F ? Blocks.AIR.getDefaultState() : state;
      } else {
         return state;
      }
   }

   @WrapOperation(method = "build",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BlockRenderLayers;getBlockLayer(Lnet/minecraft/block/BlockState;)Lnet/minecraft/client/render/BlockRenderLayer;")
   )
   private BlockRenderLayer kothfx$xrayBlockLayer(BlockState state, Operation<BlockRenderLayer> original) {
      if (XrayModule.active == null) {
         return (BlockRenderLayer)original.call(new Object[]{state});
      }

      float alpha = XrayModule.CURRENT_ALPHA.get()[0];
      return alpha > 0.0F && alpha < 1.0F ? BlockRenderLayer.TRANSLUCENT : (BlockRenderLayer)original.call(new Object[]{state});
   }

   @WrapOperation(method = "build",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/BlockRenderLayers;getFluidLayer(Lnet/minecraft/fluid/FluidState;)Lnet/minecraft/client/render/BlockRenderLayer;")
   )
   private BlockRenderLayer kothfx$xrayFluidLayer(FluidState fluidState, Operation<BlockRenderLayer> original) {
      if (XrayModule.active == null) {
         return (BlockRenderLayer)original.call(new Object[]{fluidState});
      }

      float alpha = XrayModule.CURRENT_ALPHA.get()[0];
      return alpha > 0.0F && alpha < 1.0F ? BlockRenderLayer.TRANSLUCENT : (BlockRenderLayer)original.call(new Object[]{fluidState});
   }

   @Inject(method = "build", at = @At("RETURN"))
   private void kothfx$xrayResetAlpha(
      ChunkSectionPos sectionPos, ChunkRendererRegion region, VertexSorter vertexSorting, BlockBufferAllocatorStorage bufferPack, CallbackInfoReturnable<RenderData> cir
   ) {
      XrayModule.CURRENT_ALPHA.get()[0] = 1.0F;
   }
}
