package dev.koth.visuals.mixin;

import dev.koth.visuals.module.impl.cosmetics.skins3d.Skins3DRenderer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({AbstractClientPlayerEntity.class})
public abstract class AbstractClientPlayerEntityMixin {
   @Inject(
      method = {"getSkin()Lnet/minecraft/entity/player/SkinTextures;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void kothv$wear(CallbackInfoReturnable<SkinTextures> cir) {
      SkinTextures returnValue = cir.getReturnValue();
      SkinTextures wear = Skins3DRenderer.wear((AbstractClientPlayerEntity)(Object)this, returnValue);
      if (wear != returnValue) {
         cir.setReturnValue(wear);
      }
   }
}
