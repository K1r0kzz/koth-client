package dev.koth.visuals.mixin;

import dev.koth.visuals.pose.LimbBender;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerEntityModel.class})
public abstract class PlayerEntityModelForearmMixin {
   @Inject(
      method = {"setArmAngle(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/util/Arm;Lnet/minecraft/client/util/math/MatrixStack;)V"},
      at = {@At("TAIL")}
   )
   private void kothv$forearm(PlayerEntityRenderState playerEntityRenderState, Arm arm, MatrixStack matrices, CallbackInfo info) {
      ModelPart armPart = ((PlayerEntityModel)(Object)this).getArm(arm);
      LimbBender.hand(armPart, ((ModelPartAccessorMixin)(Object)armPart).kothv$cubes(), matrices);
   }
}
