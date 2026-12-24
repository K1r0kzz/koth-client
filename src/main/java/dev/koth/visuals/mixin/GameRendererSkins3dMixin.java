package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public abstract class GameRendererSkins3dMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/render/RenderTickCounter;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothv$skins3dFrame(RenderTickCounter renderTickCounter, boolean tick, CallbackInfo info) {
      Skins3DRenderer.frame();
   }
}
