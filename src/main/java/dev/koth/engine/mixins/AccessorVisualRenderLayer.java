package dev.koth.engine.mixins;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({RenderLayer.class})
public interface AccessorVisualRenderLayer {
   @Invoker("of")
   static RenderLayer create(String name, RenderSetup setup) {
      throw new AssertionError();
   }
}
