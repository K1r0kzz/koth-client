package dev.koth.mixin;

import dev.koth.module.emote.EmotePose;
import dev.koth.module.emote.KothEmotes;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies whole-body 3D emote flips, spins, jumps, tilts and floor offsets (Backflip, Frontflip,
 * Headspin, Cartwheel, Levitate, Pushups, Sit, etc.) to both the in-world player and the live 3D
 * Emote Wheel preview avatar.
 */
@Mixin(PlayerEntityRenderer.class)
abstract class EmoteTransformMixin {
    @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V", at = @At("TAIL"))
    private void koth$applyEmoteBodyTransform(PlayerEntityRenderState state, MatrixStack matrices, float bodyYaw, float baseScale, CallbackInfo ci) {
        EmotePose pose = KothEmotes.resolvePose(state);
        if (pose == null || pose.blend <= 0.001f) return;

        if (pose.offsetX != 0f || pose.offsetY != 0f || pose.offsetZ != 0f) {
            matrices.translate(pose.offsetX, pose.offsetY, pose.offsetZ);
        }
        if (pose.bodyPitch != 0f || pose.bodyYaw != 0f || pose.bodyRoll != 0f) {
            matrices.translate(0f, pose.pivotY, 0f);
            if (pose.bodyYaw != 0f) matrices.multiply(RotationAxis.POSITIVE_Y.rotation(pose.bodyYaw));
            if (pose.bodyPitch != 0f) matrices.multiply(RotationAxis.POSITIVE_X.rotation(pose.bodyPitch));
            if (pose.bodyRoll != 0f) matrices.multiply(RotationAxis.POSITIVE_Z.rotation(pose.bodyRoll));
            matrices.translate(0f, -pose.pivotY, 0f);
        }
    }
}
