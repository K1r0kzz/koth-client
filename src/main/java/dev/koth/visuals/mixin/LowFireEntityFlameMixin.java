package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.FireCommandRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.texture.AtlasManager;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({FireCommandRenderer.class})
public abstract class LowFireEntityFlameMixin {
   @Inject(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack$Entry;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/client/render/entity/state/EntityRenderState;Lorg/joml/Quaternionf;Lnet/minecraft/client/texture/AtlasManager;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$paletteFlame(Entry entry, VertexConsumerProvider vertexConsumerProvider, EntityRenderState entityRenderState, Quaternionf quaternionf, AtlasManager atlasManager, CallbackInfo info) {
      if (ClientBridge.lowFireRendererRenderEntityFlame(entry, vertexConsumerProvider, entityRenderState, quaternionf)) {
         info.cancel();
      }
   }
}
