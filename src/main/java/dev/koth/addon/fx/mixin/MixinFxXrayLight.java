package dev.koth.addon.fx.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import dev.koth.addon.fx.module.impl.render.XrayModule;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Xray lights everything fully (Xray part of KothVisuals MixinLightTexture). */
@Mixin(value = LightmapTextureManager.class)
abstract class MixinFxXrayLight {
   @Shadow() @Final private GpuTexture glTexture;

   @Inject(method = "update",
      at = @At(value = "FIELD", target = "Lnet/minecraft/client/render/LightmapTextureManager;dirty:Z", opcode = 181, shift = Shift.AFTER), cancellable = true)
   private void kothFx$xrayFullbright(float partialTick, CallbackInfo ci) {
      if (XrayModule.active != null) {
         RenderSystem.getDevice().createCommandEncoder().clearColorTexture(this.glTexture, -1);
         ci.cancel();
      }
   }
}
