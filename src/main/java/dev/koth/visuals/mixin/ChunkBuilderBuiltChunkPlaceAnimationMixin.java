package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import net.minecraft.client.render.chunk.AbstractChunkRenderData;
import net.minecraft.client.render.chunk.ChunkRenderData;
import net.minecraft.client.render.chunk.ChunkRendererRegionBuilder;
import net.minecraft.client.render.chunk.ChunkBuilder.BuiltChunk;
import net.minecraft.client.render.chunk.ChunkBuilder.BuiltChunk.Task;
import net.minecraft.util.math.ChunkSectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({BuiltChunk.class})
public abstract class ChunkBuilderBuiltChunkPlaceAnimationMixin {
   @Shadow
   public abstract long getSectionPos();

   @Inject(
      method = {"createRebuildTask(Lnet/minecraft/client/render/chunk/ChunkRendererRegionBuilder;)Lnet/minecraft/client/render/chunk/ChunkBuilder$BuiltChunk$Task;"},
      at = {@At("HEAD")}
   )
   private void kothv$placeCopied(ChunkRendererRegionBuilder chunkRendererRegionBuilder, CallbackInfoReturnable<Task> cir) {
      long sectionPos = this.getSectionPos();
      PlaceAnimationRenderer.sectionCopied(ChunkSectionPos.unpackX(sectionPos), ChunkSectionPos.unpackY(sectionPos), ChunkSectionPos.unpackZ(sectionPos));
   }

   @Inject(
      method = {"setCurrentRenderData(Lnet/minecraft/client/render/chunk/AbstractChunkRenderData;)V"},
      at = {@At("RETURN")}
   )
   private void kothv$placeMeshed(AbstractChunkRenderData abstractChunkRenderData, CallbackInfo info) {
      if (abstractChunkRenderData != ChunkRenderData.HIDDEN) {
         long sectionPos = this.getSectionPos();
         PlaceAnimationRenderer.sectionMeshed(ChunkSectionPos.unpackX(sectionPos), ChunkSectionPos.unpackY(sectionPos), ChunkSectionPos.unpackZ(sectionPos));
      }
   }
}
