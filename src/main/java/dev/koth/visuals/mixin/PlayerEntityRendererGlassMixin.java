package dev.koth.visuals.mixin;

import dev.koth.visuals.render.glass.GlassRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory.Context;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerEntityRenderer.class})
public abstract class PlayerEntityRendererGlassMixin {
   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")}
   )
   private void kothv$glassBody(Context context, boolean slim, CallbackInfo info) {
      GlassRenderer.playerModel((PlayerEntityModel)((PlayerEntityRenderer)(Object)this).getModel());
   }
}
