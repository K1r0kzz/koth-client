package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.cape.CapeRuntime;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public abstract class GameRendererCapeMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothv$capeFrame(RenderTickCounter renderTickCounter, boolean tick, CallbackInfo info) {
      CapeRuntime.frame();
   }
}
