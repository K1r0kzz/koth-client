package dev.koth.visuals.mixin;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({RenderLayer.class})
public interface RenderLayerAccessorMixin2 {
   @Accessor("renderSetup")
   RenderSetup kothv$setup();
}
