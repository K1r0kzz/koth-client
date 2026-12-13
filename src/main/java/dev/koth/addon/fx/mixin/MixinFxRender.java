package dev.koth.addon.fx.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.addon.fx.event.impl.Render3DEvent;
import dev.koth.addon.fx.util.ShaderOverlay;
import dev.koth.addon.fx.util.TracerEngine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** World render pass for the ported visuals (KothVisuals MixinLevelRenderer: camera matrices, then Render3DEvent). */
@Mixin(value = WorldRenderer.class)
abstract class MixinFxRender {
   @ModifyArg(
      method = "render",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/debug/DebugRenderer;render(Lnet/minecraft/client/render/Frustum;DDDF)V"),
      index = 0
   )
   private Frustum kothFx$renderLevel(Frustum frustum,
         @Local(argsOnly = true, ordinal = 0) Matrix4f viewRotation, @Local(argsOnly = true, ordinal = 1) Matrix4f projection) {
      if (!Render3DEvent.TYPE.hasListeners()) return frustum;
      float partialTick = MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
      TracerEngine.beginFrame(viewRotation, projection);
      try (var capture = ShaderOverlay.capture()) {
         Render3DEvent.dispatch(partialTick, frustum);
      }
      return frustum;
   }
}
