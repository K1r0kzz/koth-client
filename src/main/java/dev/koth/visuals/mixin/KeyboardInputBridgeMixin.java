package dev.koth.visuals.mixin;

import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyboardInput.class})
public abstract class KeyboardInputBridgeMixin extends Input {
   @Inject(
      method = {"tick()V"},
      at = {@At("TAIL")}
   )
   private void kothv$bridgeInput(CallbackInfo info) {
      PlayerInput velocityMovementShapeInput = ClientBridge.velocityMovementShapeInput(this.playerInput);
      if (velocityMovementShapeInput != this.playerInput) {
         this.playerInput = velocityMovementShapeInput;
         this.movementVector = ClientBridge.inputCorrectorMoveVector(velocityMovementShapeInput);
      }
   }
}
