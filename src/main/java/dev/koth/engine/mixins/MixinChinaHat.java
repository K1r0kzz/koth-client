package dev.koth.engine.mixins;

import dev.koth.engine.utils.visualfx.AngelWings;
import dev.koth.engine.utils.visualfx.ChinaHat;
import dev.koth.engine.utils.visualfx.Halo;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({CapeFeatureRenderer.class})
public abstract class MixinChinaHat extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
   protected MixinChinaHat(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
      super(context);
   }

   @Inject(
      method = {"render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V"},
      at = {@At("HEAD")}
   )
   private void koth$chinaHat(
      MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float yaw, float pitch, CallbackInfo ci
   ) {
      ChinaHat.render(matrices, queue, light, state, ((PlayerEntityModel)(Object)this.getContextModel()).head);
      Halo.render(matrices, queue, state, ((PlayerEntityModel)(Object)this.getContextModel()).head);
      AngelWings.render(matrices, queue, light, state);
   }
}
