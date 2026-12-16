package dev.koth.combatengine.client.mixin;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.input.KeyboardEvent;
import dev.koth.combatengine.client.keyboard.InputKey;
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Keyboard.class})
public class KeyboardMixin {
   @Inject(
      method = {"onKey"},
      at = {@At("HEAD")}
   )
   public void postKeyEvent(long window, int action, KeyInput input, CallbackInfo callback) {
      if (!KothCombatClient.eventsDisabled) {
         if (!InputKey.ESCAPE.matches(input.key())) {
            new KeyboardEvent(input.key(), action).post();
         }
      }
   }
}
