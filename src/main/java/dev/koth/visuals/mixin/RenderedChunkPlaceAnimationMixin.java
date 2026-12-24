package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   targets = {"net/minecraft/client/render/chunk/RenderedChunk"}
)
public abstract class RenderedChunkPlaceAnimationMixin {
   @Shadow
   @Final
   private PalettedContainer<BlockState> blockPalette;

   @Inject(
      method = {"<init>"},
      at = {@At("RETURN")}
   )
   private void kothv$placeHide(WorldChunk worldChunk, int sectionIndex, CallbackInfo info) {
      PlaceAnimationRenderer.hideIn(this.blockPalette, worldChunk.getPos().x, worldChunk.sectionIndexToCoord(sectionIndex), worldChunk.getPos().z);
   }
}
