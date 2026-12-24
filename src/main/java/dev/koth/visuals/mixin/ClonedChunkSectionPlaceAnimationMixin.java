package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkNibbleArray;
import net.minecraft.world.chunk.ReadableContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
   targets = {"net/caffeinemc/mods/sodium/client/world/cloned/ClonedChunkSection"},
   remap = false
)
public abstract class ClonedChunkSectionPlaceAnimationMixin {
   @Shadow
   @Final
   private ChunkSectionPos pos;
   @Shadow
   @Final
   private ReadableContainer<BlockState> blockData;
   @Shadow
   @Final
   private ChunkNibbleArray[] lightDataArrays;

   @Inject(
      method = {"<init>"},
      at = {@At("RETURN")},
      require = 0
   )
   private void kothv$placeHide(CallbackInfo ci) {
      PlaceAnimationRenderer.hideIn(this.blockData, this.pos.getSectionX(), this.pos.getSectionY(), this.pos.getSectionZ());
      PlaceAnimationRenderer.lightIn(this.lightDataArrays, this.pos.getSectionX(), this.pos.getSectionY(), this.pos.getSectionZ());
      PlaceAnimationRenderer.sectionCopied(this.pos.getSectionX(), this.pos.getSectionY(), this.pos.getSectionZ());
   }
}
