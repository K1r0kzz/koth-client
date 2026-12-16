package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.input.PlayerInputEvent;
import dev.koth.combatengine.client.keyboard.KeybindingCache;
import dev.koth.combatengine.client.mixin.accessor.KeyBindingAccessor;
import dev.koth.combatengine.client.modules.impl.render.Freecam;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyboardInput.class})
public abstract class KeyboardInputMixin extends Input {
   @Shadow
   @Final
   private GameOptions settings;

   @Inject(
      method = {"tick"},
      at = {@At("HEAD")}
   )
   public void onTickHead(CallbackInfo callback) {
      if (KothCombatClient.eventsDisabled) {
         this.clearInputOverrides();
      } else {
         PlayerInputEvent.inputProcessed = false;
         PlayerInputEvent event = new PlayerInputEvent(
            this.settings.forwardKey.isPressed(),
            this.settings.backKey.isPressed(),
            this.settings.leftKey.isPressed(),
            this.settings.rightKey.isPressed(),
            this.settings.jumpKey.isPressed(),
            this.settings.sneakKey.isPressed(),
            this.settings.sprintKey.isPressed()
         );
         event.post();
         PlayerInputEvent.lastInput = event;
         PlayerInputEvent.inputProcessed = true;
         this.updateKeyOverride(this.settings.forwardKey, event.forward, event.originalInput.forward());
         this.updateKeyOverride(this.settings.backKey, event.backward, event.originalInput.backward());
         this.updateKeyOverride(this.settings.leftKey, event.left, event.originalInput.left());
         this.updateKeyOverride(this.settings.rightKey, event.right, event.originalInput.right());
         this.updateKeyOverride(this.settings.jumpKey, event.jump, event.originalInput.jump());
         this.updateKeyOverride(this.settings.sneakKey, event.sneak, event.originalInput.sneak());
         this.updateKeyOverride(this.settings.sprintKey, event.sprint, event.originalInput.sprint());
      }
   }

   @Inject(
      method = {"tick"},
      at = {@At("RETURN")}
   )
   public void onTickReturn(CallbackInfo callback) {
      PlayerInputEvent event = PlayerInputEvent.lastInput;
      if (!KothCombatClient.eventsDisabled && event != null) {
         Freecam freecam = KothCombatClient.ModuleManager == null ? null : (Freecam)KothCombatClient.ModuleManager.findFeature(Freecam.class);
         if (freecam != null && freecam.isEnabled() && !event.allowMovementInFreecam) {
            this.playerInput = new PlayerInput(false, false, false, false, false, false, false);
            this.movementVector = Vec2f.ZERO;
         }
      }
   }

   @Unique
   private void updateKeyOverride(KeyBinding binding, boolean overridden, boolean original) {
      Key key = ((KeyBindingAccessor)binding).getBoundKey();
      if (key != null && key.getCategory() == Type.KEYSYM) {
         KeybindingCache.updateOverride(key.getCode(), overridden, original);
      }
   }

   @Unique
   private void clearInputOverrides() {
      PlayerInputEvent.lastInput = null;
      PlayerInputEvent.inputProcessed = false;
      KeybindingCache.clearOverrides();
   }
}
