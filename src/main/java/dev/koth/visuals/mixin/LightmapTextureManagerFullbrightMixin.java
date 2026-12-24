package dev.koth.visuals.mixin;

import dev.koth.visuals.render.fullbright.FullbrightEngine;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin({LightmapTextureManager.class})
public abstract class LightmapTextureManagerFullbrightMixin {
   private static final String PUT_FLOAT = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;";

   @ModifyArg(
      method = {"update(F)V"},
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
         ordinal = 1
      )
   )
   private float kothv$fullbrightSky(float kothv$fullbrightSky) {
      FullbrightEngine.skyFactor(kothv$fullbrightSky);
      return kothv$fullbrightSky;
   }

   @ModifyArg(
      method = {"update(F)V"},
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;",
         ordinal = 3
      )
   )
   private float kothv$fullbright(float kothv$fullbright) {
      return Math.max(kothv$fullbright, FullbrightEngine.nightVision());
   }
}
