package dev.koth.engine.utils;

import dev.koth.engine.categories.movement.Freecam;
import dev.koth.engine.categories.visuals.Freelook;
import dev.koth.engine.entity.ClientThreadUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

public final class FrameRotationApplier {
   private final RotationInterpolator interpolator;

   public void applyInterpolatedRotation(DeltaAngle deltaAngle, boolean pitchYawFlag) {
      if (deltaAngle != null && pitchYawFlag && this.interpolator != null && !deltaAngle.isFlag() && !Freecam.isInstanceFlag() && !Freelook.isFlag()) {
         ClientPlayerEntity player = MinecraftClient.getInstance().player;
         if (player != null && this.interpolator.isApplicableAt(ClientThreadUtils.getTime(), player.getYaw(), player.getPitch())) {
            float tickDelta = deltaAngle.getTickDelta();
            deltaAngle.setAngleDegrees(this.interpolator.getInterpolatedYaw(tickDelta));
            deltaAngle.setLerp(this.interpolator.getInterpolatedPitch(tickDelta));
            deltaAngle.updateFlag();
         }
      }
   }

   public FrameRotationApplier(RotationInterpolator pitchYaw) {
      this.interpolator = pitchYaw;
   }
}
