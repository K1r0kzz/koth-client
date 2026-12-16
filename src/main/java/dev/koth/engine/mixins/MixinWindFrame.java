package dev.koth.engine.mixins;

import dev.koth.engine.utils.visualfx.WindFX;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
public abstract class MixinWindFrame {
   @Inject(
      method = {"render"},
      at = {@At("HEAD")}
   )
   private void koth$windFrame(RenderTickCounter ticks, boolean tick, CallbackInfo ci) {
      WindFX.beginFrame();
   }
}
