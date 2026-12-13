package dev.koth.addon.fx.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Environment(EnvType.CLIENT)
@Mixin(value = GameRenderer.class)
public interface AccessorGameRenderer {
   @Invoker(value = "getFov")
   float kothfx$getFov(Camera var1, float var2, boolean var3);

   @Accessor(value = "fogRenderer")
   FogRenderer kothfx$getFogRenderer();

   @Invoker(value = "shouldRenderBlockOutline")
   boolean kothfx$shouldRenderBlockOutline();
}
