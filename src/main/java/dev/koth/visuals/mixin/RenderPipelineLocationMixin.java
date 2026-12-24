package dev.koth.visuals.mixin;

import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(
   targets = {"net/minecraft/client/render/RenderSetup$TextureSpec"}
)
public interface RenderPipelineLocationMixin {
   @Accessor("location")
   Identifier kothv$location();
}
