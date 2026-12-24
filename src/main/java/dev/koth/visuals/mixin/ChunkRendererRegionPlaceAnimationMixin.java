package dev.koth.visuals.mixin;

import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;
import net.minecraft.world.LightType;
import dev.koth.visuals.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ChunkRendererRegion.class})
public abstract class ChunkRendererRegionPlaceAnimationMixin implements BlockRenderView {
   @Shadow
   @Final
   private int baseX;
   @Shadow
   @Final
   private int baseY;
   @Shadow
   @Final
   private int baseZ;
   @Unique
   @Nullable
   private PlaceAnimationRenderer.LightSample kothv$hiddenLight;

   @Inject(
      method = {"<init>"},
      at = {@At("RETURN")}
   )
   private void kothv$placeLight(CallbackInfo info) {
      this.kothv$hiddenLight = PlaceAnimationRenderer.lightIn(this.baseX, this.baseY, this.baseZ);
   }

   public int getLightLevel(LightType type, BlockPos pos) {
      PlaceAnimationRenderer.LightSample hiddenLight = this.kothv$hiddenLight;
      if (hiddenLight != null) {
         int hiddenLevel = hiddenLight.at(type, pos);
         if (hiddenLevel >= 0) {
            return hiddenLevel;
         }
      }


      return this.getLightingProvider().get(type).getLightLevel(pos);
   }
}
