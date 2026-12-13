package dev.koth.mixin;

import dev.koth.module.emote.EmotePose;
import dev.koth.module.emote.KothEmotes;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies procedural 3D limb choreography for all 90 KOTH emotes on top of {@link PlayerEntityModel}.
 * Outer skin layers (hat, jacket, sleeves, pants) are children of the inner parts in MC 1.21.11,
 * so animating the 6 core parts automatically transforms every outer skin layer cleanly.
 */
@Mixin(PlayerEntityModel.class)
abstract class EmoteModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void koth$applyEmoteLimbs(PlayerEntityRenderState state, CallbackInfo ci) {
        EmotePose pose = KothEmotes.resolvePose(state);
        if (pose == null || pose.blend <= 0.001f) return;

        PlayerEntityModel model = (PlayerEntityModel) (Object) this;
        float b = pose.blend;

        model.head.pitch = lerp(model.head.pitch, pose.headPitch, b);
        model.head.yaw = lerp(model.head.yaw, pose.headYaw, b);
        model.head.roll = lerp(model.head.roll, pose.headRoll, b);

        model.body.pitch = lerp(model.body.pitch, pose.torsoPitch, b);
        model.body.yaw = lerp(model.body.yaw, pose.torsoYaw, b);
        model.body.roll = lerp(model.body.roll, pose.torsoRoll, b);

        model.rightArm.pitch = lerp(model.rightArm.pitch, pose.rightArmPitch, b);
        model.rightArm.yaw = lerp(model.rightArm.yaw, pose.rightArmYaw, b);
        model.rightArm.roll = lerp(model.rightArm.roll, pose.rightArmRoll, b);

        model.leftArm.pitch = lerp(model.leftArm.pitch, pose.leftArmPitch, b);
        model.leftArm.yaw = lerp(model.leftArm.yaw, pose.leftArmYaw, b);
        model.leftArm.roll = lerp(model.leftArm.roll, pose.leftArmRoll, b);

        // Traversal emotes blend natural walking legs when moving while keeping procedural pose when still
        float legBlend = pose.keepWalkingLegs && state.limbSwingAmplitude > 0.08f ? b * 0.25f : b;
        model.rightLeg.pitch = lerp(model.rightLeg.pitch, pose.rightLegPitch, legBlend);
        model.rightLeg.yaw = lerp(model.rightLeg.yaw, pose.rightLegYaw, legBlend);
        model.rightLeg.roll = lerp(model.rightLeg.roll, pose.rightLegRoll, legBlend);

        model.leftLeg.pitch = lerp(model.leftLeg.pitch, pose.leftLegPitch, legBlend);
        model.leftLeg.yaw = lerp(model.leftLeg.yaw, pose.leftLegYaw, legBlend);
        model.leftLeg.roll = lerp(model.leftLeg.roll, pose.leftLegRoll, legBlend);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * Math.clamp(t, 0f, 1f);
    }
}
