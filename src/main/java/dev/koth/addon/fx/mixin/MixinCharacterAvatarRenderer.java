package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.module.impl.render.character.CharacterLayer;
import dev.koth.addon.fx.module.impl.render.character.CharacterModule;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerLikeEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRendererFactory.Context;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(value = PlayerEntityRenderer.class)
public abstract class MixinCharacterAvatarRenderer<T extends PlayerLikeEntity & ClientPlayerLikeEntity> extends LivingEntityRenderer<T, PlayerEntityRenderState, PlayerEntityModel> {
   protected MixinCharacterAvatarRenderer(Context context, PlayerEntityModel model, float shadowRadius) {
      super(context, model, shadowRadius);
   }

   @Inject(method = "<init>", at = @At("TAIL"))
   private void kothfx$addCharacterLayer(Context context, boolean slim, CallbackInfo ci) {
      this.addFeature(new CharacterLayer(this));
   }

   @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
   private void kothfx$extractCharacter(PlayerLikeEntity entity, PlayerEntityRenderState state, float partialTick, CallbackInfo ci) {
      CharacterModule.extract(entity, state);
   }

   @Inject(method = "renderArm", at = @At("HEAD"), cancellable = true)
   private void kothfx$characterFirstPersonHand(
      MatrixStack poseStack, OrderedRenderCommandQueue collector, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci
   ) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
      if (CharacterLayer.firstPersonHand((PlayerEntityModel)(Object)this.getModel(), poseStack, collector, light, arm)) {
         ci.cancel();
      }
   }
}
