package dev.koth.engine.mixins;

import dev.koth.engine.categories.combat.SilentAim;
import dev.koth.engine.core.Module;
import dev.koth.engine.world.SilentRotationPose;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LivingEntityRenderer.class})
public class MixinLivingEntityRenderer {
   @Inject(
      method = {"method_62355(Lnet/minecraft/class_1309;Lnet/minecraft/class_10042;F)V"},
      at = {@At("TAIL")}
   )
   private void koth_silentAimPose(LivingEntity renderedEntity, LivingEntityRenderState livingEntityRenderState, float tickDelta, CallbackInfo callbackInfo) {
      if (renderedEntity == Module.mc.player) {
         if (SilentAim.isRevealPoseActive()) {
            livingEntityRenderState.bodyYaw = SilentAim.getLockedYaw();
            livingEntityRenderState.relativeHeadYaw = 0.0F;
            livingEntityRenderState.pitch = SilentAim.getLockedPitch();
         } else if (SilentRotationPose.active()) {
            livingEntityRenderState.bodyYaw = SilentRotationPose.yaw(tickDelta);
            livingEntityRenderState.relativeHeadYaw = 0.0F;
            livingEntityRenderState.pitch = SilentRotationPose.pitch(tickDelta);
         }
      }
   }
}
