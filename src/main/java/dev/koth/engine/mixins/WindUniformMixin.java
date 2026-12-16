package dev.koth.engine.mixins;

import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.koth.engine.utils.visualfx.WindTerrainSupport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {RenderSystem.class},
   remap = false
)
public abstract class WindUniformMixin {
   @Inject(
      method = {"bindDefaultUniforms"},
      at = {@At("TAIL")}
   )
   private static void visuals$wind(RenderPass pass, CallbackInfo ci) {
      WindTerrainSupport.bind(pass);
   }
}
