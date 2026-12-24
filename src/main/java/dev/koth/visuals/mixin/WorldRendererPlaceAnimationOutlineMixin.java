package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.state.OutlineRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WorldRenderer.class})
public abstract class WorldRendererPlaceAnimationOutlineMixin {
   @Unique
   private boolean kothv$placeFollows;

   @Inject(
      method = {"drawBlockOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;DDDLnet/minecraft/client/render/state/OutlineRenderState;IF)V"},
      at = {@At("HEAD")}
   )
   private void kothv$placeOutline(
      MatrixStack matrices, VertexConsumer vertexConsumer, double newState, double center, double piece, OutlineRenderState outlineRenderState, int color, float lineWidth, CallbackInfo info
   ) {
      matrices.push();
      this.kothv$placeFollows = true;
      PlaceAnimationRenderer.follow(outlineRenderState.pos(), matrices, newState, center, piece);
   }

   @Inject(
      method = {"drawBlockOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;DDDLnet/minecraft/client/render/state/OutlineRenderState;IF)V"},
      at = {@At("RETURN")}
   )
   private void kothv$placeOutlineEnd(
      MatrixStack matrices, VertexConsumer vertexConsumer, double x, double y, double z, OutlineRenderState outlineRenderState, int color, float lineWidth, CallbackInfo info
   ) {
      if (this.kothv$placeFollows) {
         this.kothv$placeFollows = false;
         matrices.pop();
      }
   }
}
