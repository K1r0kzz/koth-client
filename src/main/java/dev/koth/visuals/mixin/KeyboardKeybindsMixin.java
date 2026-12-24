package dev.koth.visuals.mixin;

import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.cosmetics.skins3d.SpiderMask;
import dev.koth.visuals.packages.client.sword.SwingController;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The keys of the visuals that act on their own key while they are on: zoom, freelook, mask and knife inspect. */
@Mixin({Keyboard.class})
public abstract class KeyboardKeybindsMixin {
   @Inject(
      method = {"onKey(JILnet/minecraft/client/input/KeyInput;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$moduleKeybinds(long window, int action, KeyInput keyInput, CallbackInfo info) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (window != client.getWindow().getHandle()) {
         return;
      }

      ModuleManager.ZOOM.onKey(keyInput.key(), action);
      ModuleManager.FREELOOK.onKey(keyInput.key(), action);
      if (action == 1 && client.currentScreen == null && client.getOverlay() == null) {
         if (SpiderMask.onKey(keyInput.key())) {
            info.cancel();
            return;
         }

         SwingController.onKey(keyInput.key());
      }
   }
}
