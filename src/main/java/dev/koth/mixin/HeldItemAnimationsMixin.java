package dev.koth.mixin;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;
import net.minecraft.util.math.RotationAxis;
import dev.koth.client.KothClient;

import dev.koth.module.KothRuntimeModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = HeldItemRenderer.class)
abstract class HeldItemAnimationsMixin {
    @Inject(method = "swingArm(FLnet/minecraft/client/util/math/MatrixStack;ILnet/minecraft/util/Arm;)V",
        at = @At("HEAD"), cancellable = true)
    private void koth$swing(float progress, MatrixStack pose, int handSide, Arm arm, CallbackInfo callback) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        int mode = KothRuntimeModules.animationMode();
        if (mode == 0) return;
        int side = arm == Arm.RIGHT ? 1 : -1;
        pose.translate(side * .56, -.52, -.72);
        var player = MinecraftClient.getInstance().player;
        float first = (float)Math.sin(progress * progress * Math.PI);
        float second = (float)Math.sin(Math.sqrt(Math.max(0, progress)) * Math.PI);
        if (mode == 3 && side == 1 && player != null && player.getMainHandStack().isIn(ItemTags.SWORDS)) {
            pose.translate(0, .1, -.2);
            pose.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(65));
            pose.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-100));
            pose.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(20));
            pose.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-220));
            pose.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-40 * second));
        } else {
            pose.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * (mode == 2 ? 45 : 45 - first * 20)));
            pose.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * second * (mode == 3 ? -20 : -10)));
            pose.multiply(RotationAxis.POSITIVE_X.rotationDegrees(second * (mode == 2 ? -40 : -80)));
        }
        pose.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -45));
        pose.scale(2, 2, 2);
        callback.cancel();
    }
}
