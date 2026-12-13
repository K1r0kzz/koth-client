package dev.koth.addon.fx.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.addon.fx.module.impl.render.ShaderEspModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.entity.Entity;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Environment(EnvType.CLIENT)
@Mixin(value = WorldRenderer.class)
public abstract class MixinShaderEspLevelRenderer {
   @Inject(method = "getAndUpdateRenderState", at = @At("RETURN"))
   private void kothfx$glowEspKeepState(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> cir) {
      if (ShaderEspModule.active != null) {
         ShaderEspModule.extracted(entity, (EntityRenderState)cir.getReturnValue());
      }
   }

   @Inject(method = "render", at = @At("TAIL"))
   private void kothfx$glowEsp(
      CallbackInfo ci,
      @Local(argsOnly = true) Camera camera,
      @Local(argsOnly = true, ordinal = 0) Matrix4f viewRotation,
      @Local(argsOnly = true, ordinal = 1) Matrix4f projection
   ) {
      if (ShaderEspModule.active != null) {
         ShaderEspModule.afterLevel(camera, viewRotation, projection);
      }
   }
}
