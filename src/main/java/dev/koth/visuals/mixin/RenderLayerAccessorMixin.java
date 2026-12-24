package dev.koth.visuals.mixin;

import net.minecraft.client.render.RenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({RenderLayer.class})
public interface RenderLayerAccessorMixin {
   @Accessor("name")
   String kothv$name();
}
