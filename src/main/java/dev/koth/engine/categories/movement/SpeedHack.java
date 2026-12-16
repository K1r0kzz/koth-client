package dev.koth.engine.categories.movement;

import dev.koth.engine.config.BooleanSetting;
import dev.koth.engine.config.ConfigSetting;
import dev.koth.engine.config.DoubleSetting;
import dev.koth.engine.config.EnumSetting;
import dev.koth.engine.core.Module;
import dev.koth.engine.utils.HackBoatUtils;
import dev.koth.engine.utils.IconsPngType;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.PlayerInput;

public class SpeedHack extends Module {
   private final BooleanSetting booleanBase;
   private final BooleanSetting sprintOnly;
   private final EnumSetting enumHelper = new EnumSetting("Mode", "Strafe glides at a fixed speed; Bhop hops as it moves", "Strafe", "Strafe", "Bhop");
   private final DoubleSetting doubleHelper = new DoubleSetting("Speed", "Movement speed multiplier over vanilla sprint", 1.4, 1.0, 5.0, 0.1);

   private boolean isEquals() {
      return "Bhop".equals(this.enumHelper.getCurrentOption());
   }

   public SpeedHack() {
      super("SpeedHack", IconsPngType.MOVEMENT);
      this.sprintOnly = new BooleanSetting("Sprint Only", "Only boost while you are sprinting", false);
      this.booleanBase = new BooleanSetting("Auto Jump", "Bhop mode: hop automatically while moving", true);
      this.addSettings(new ConfigSetting[]{this.enumHelper, this.doubleHelper, this.sprintOnly, this.booleanBase});
   }

   public void handleVelocityInput(ClientPlayerEntity player) {
      if (!player.getAbilities().flying
         && !player.isGliding()
         && !player.hasVehicle()
         && !player.isTouchingWater()
         && !player.isInLava()
         && !player.isClimbing()
         && (!this.sprintOnly.isEnabled() || player.isSprinting())) {
         PlayerInput playerInput = player.input.playerInput;
         double velocityInputValue = (playerInput.forward() ? 1.0 : 0.0) - (playerInput.backward() ? 1.0 : 0.0);
         double hackBoatFactor = (playerInput.left() ? 1.0 : 0.0) - (playerInput.right() ? 1.0 : 0.0);
         if (velocityInputValue != 0.0 || hackBoatFactor != 0.0) {
            double hackBoatValue = 0.2873 * this.doubleHelper.getValue();
            double[] velocityInputValues = HackBoatUtils.getAmounts(hackBoatFactor, velocityInputValue, hackBoatValue, player.getYaw());
            double y = player.getVelocity().y;
            if (this.isEquals() && this.booleanBase.isEnabled() && player.isOnGround()) {
               y = 0.42;
            }

            player.setVelocity(velocityInputValues[0], y, velocityInputValues[1]);
         }
      }
   }
}
