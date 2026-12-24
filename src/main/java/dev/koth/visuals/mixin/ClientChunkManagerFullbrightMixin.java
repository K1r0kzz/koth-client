package dev.koth.visuals.mixin;

import dev.koth.visuals.render.fullbright.FullbrightEngine;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientChunkManager.class})
public abstract class ClientChunkManagerFullbrightMixin {
   @Inject(
      method = {"onLightUpdate(Lnet/minecraft/world/LightType;Lnet/minecraft/util/math/ChunkSectionPos;)V"},
      at = {@At("HEAD")}
   )
   private void kothv$fullbrightLight(LightType lightType, ChunkSectionPos chunkSectionPos, CallbackInfo info) {
      FullbrightEngine.lightChanged(chunkSectionPos);
   }
}
