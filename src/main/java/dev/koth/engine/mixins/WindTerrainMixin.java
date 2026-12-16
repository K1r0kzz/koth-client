package dev.koth.engine.mixins;

import dev.koth.engine.utils.visualfx.WindVertices;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.TerrainRenderContext;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.model.BlockStateModel;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {TerrainRenderContext.class},
   remap = false
)
public abstract class WindTerrainMixin {
   @Unique
   private BlockState visuals$windState;
   @Unique
   private BlockPos visuals$windPos;

   @Inject(
      method = {"bufferModel"},
      at = {@At("HEAD")}
   )
   private void visuals$plant(BlockStateModel model, BlockState state, BlockPos pos, CallbackInfo ci) {
      this.visuals$windState = state;
      this.visuals$windPos = pos;
   }

   @Inject(
      method = {"getVertexConsumer"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void visuals$tag(BlockRenderLayer layer, CallbackInfoReturnable<VertexConsumer> cir) {
      cir.setReturnValue(WindVertices.wrap((VertexConsumer)cir.getReturnValue(), this.visuals$windState, this.visuals$windPos));
   }
}
