package dev.koth.engine.mixins;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import dev.koth.engine.utils.visualfx.WindTerrainSupport;
import java.util.Optional;
import net.minecraft.client.gl.UniformType;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {Builder.class},
   remap = false
)
public abstract class WindPipelineMixin {
   @Shadow
   private Optional<Identifier> vertexShader;

   @Inject(
      method = {"build"},
      at = {@At("HEAD")}
   )
   private void visuals$wind(CallbackInfoReturnable<RenderPipeline> cir) {
      if (WindTerrainSupport.nativeTerrain() && this.vertexShader.filter(id -> id.equals(Identifier.ofVanilla("core/terrain"))).isPresent()) {
         ((Builder)(Object)this).withVertexShader(Identifier.of("kothvisuals", "core/wind_terrain")).withUniform("VisualWind", UniformType.UNIFORM_BUFFER);
      }
   }
}
