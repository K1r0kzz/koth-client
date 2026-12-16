package dev.koth.combatengine.client.keyboard;

import dev.koth.combatengine.client.event.input.AttackKeyEvent;
import dev.koth.combatengine.client.event.input.KeybindingEvent;
import dev.koth.combatengine.client.event.input.UseKeyEvent;
import dev.koth.combatengine.client.mixin.accessor.KeyBindingAccessor;
import dev.koth.combatengine.client.mixin.accessor.MouseAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil.Key;
import net.minecraft.client.util.InputUtil.Type;

public final class InputState {
   private InputState() {
   }

   public static void applyExtraClicks(KeybindingEvent event) {
      if (!event.cancelled && event.getClickCountDelta() > 0 && MinecraftClient.getInstance().currentScreen == null) {
         MinecraftClient client = MinecraftClient.getInstance();
         if (event instanceof AttackKeyEvent) {
            replayMouseClicks(client, client.options.attackKey, event.getClickCountDelta());
         } else if (event instanceof UseKeyEvent) {
            replayMouseClicks(client, client.options.useKey, event.getClickCountDelta());
         }
      }
   }

   private static void replayMouseClicks(MinecraftClient client, KeyBinding binding, int count) {
      if (!KeybindingCache.isPressed(binding)) {
         KeyStateOverrides.setPressed(binding, true);
         Key key = ((KeyBindingAccessor)binding).getBoundKey();
         if (key.getCategory() == Type.MOUSE) {
            boolean wasPressed = binding.isPressed();
            long handle = client.getWindow().getHandle();
            MouseInput input = new MouseInput(key.getCode(), 0);

            for (int i = 0; i < count; i++) {
               ((MouseAccessor)client.mouse).invokeOnMouseButton(handle, input, 1);
               ((MouseAccessor)client.mouse).invokeOnMouseButton(handle, input, 0);
            }

            binding.setPressed(wasPressed);
         }
      }
   }
}
