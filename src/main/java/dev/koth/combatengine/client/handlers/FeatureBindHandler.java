package dev.koth.combatengine.client.handlers;

import dev.koth.combatengine.client.KothCombatClient;
import dev.koth.combatengine.client.event.Subscribe;
import dev.koth.combatengine.client.event.input.KeyboardEvent;
import dev.koth.combatengine.client.event.lifecycle.ClientTickEvent;
import dev.koth.combatengine.client.keyboard.InputKey;
import dev.koth.combatengine.client.modules.Module;
import dev.koth.combatengine.client.modules.internals.ClickGui;
import java.util.HashMap;
import java.util.Map;

public class FeatureBindHandler extends ClientHandler {
   private final Map<Integer, Boolean> previousMouseStates = new HashMap<>();

   @Subscribe
   public void onKeyboard(KeyboardEvent event) {
      if (KothCombatClient.ModuleManager != null) {
         boolean pressed = event.getAction() == 1;
         if (pressed || event.getAction() == 0) {
            if (pressed && CLIENT.currentScreen != null) {
               boolean dashboardOpen = KothCombatClient.screenManager != null && KothCombatClient.screenManager.isOpen();
               if (!dashboardOpen) {
                  return;
               }
            }

            boolean screenOpen = CLIENT.currentScreen != null;

            for (Module Module : KothCombatClient.ModuleManager.getFeatures()) {
               if (Module.isKeybindable() && (!pressed || !screenOpen || Module instanceof ClickGui)) {
                  InputKey key = Module.getKey();
                  if (key != InputKey.NONE && key == InputKey.fromCode(event.getKey())) {
                     if (Module.isHoldMode()) {
                        Module.setEnabled(pressed);
                     } else if (pressed) {
                        Module.toggle();
                     }
                  }
               }
            }
         }
      }
   }

   @Subscribe
   public void onTick(ClientTickEvent event) {
      if (CLIENT.currentScreen == null && KothCombatClient.ModuleManager != null) {
         Map<Integer, Boolean> currentMouseStates = new HashMap<>();

         for (Module Module : KothCombatClient.ModuleManager.getFeatures()) {
            if (Module.isKeybindable()) {
               InputKey key = Module.getKey();
               if (key != InputKey.NONE && key.isMouse()) {
                  int inputCode = key.code();
                  boolean pressed = currentMouseStates.computeIfAbsent(inputCode, ignored -> key.isPressed());
                  if (Module.isHoldMode()) {
                     Module.setEnabled(pressed);
                  } else if (pressed && !this.previousMouseStates.getOrDefault(inputCode, false)) {
                     Module.toggle();
                  }
               }
            }
         }

         this.previousMouseStates.putAll(currentMouseStates);
      }
   }
}
