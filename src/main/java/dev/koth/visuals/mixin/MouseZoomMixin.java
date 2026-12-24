package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.gui.ClickGuiScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Mouse.class})
public abstract class MouseZoomMixin {
   @Inject(
      method = {"onMouseButton(JLnet/minecraft/client/input/MouseInput;I)V"},
      at = {@At("HEAD")}
   )
   private void kothv$countClicks(long time, MouseInput mouseInput, int action, CallbackInfo info) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (time == client.getWindow().getHandle()) {
         boolean overMenu = false;
         if (action != 1 || !overMenu) {
         }
      }

      if (action == 1 && time == client.getWindow().getHandle() && client.currentScreen == null) {
         ClientBridge.perfStatsOnClick(mouseInput.button());
      }
   }

   @Inject(
      method = {"onMouseScroll(JDD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void kothv$scrollSound(long time, double value, double scrollSoundValue, CallbackInfo info) {
      if (time == MinecraftClient.getInstance().getWindow().getHandle()) {
         if (MinecraftClient.getInstance().currentScreen != null) {
            return;
         }

         if (ModuleManager.ZOOM.onScroll(value, scrollSoundValue) || ModuleManager.FREELOOK.onScroll(value, scrollSoundValue)) {
            info.cancel();
         }
      }
   }

   @ModifyExpressionValue(
      method = {"updateMouse(D)V"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/client/Mouse;cursorDeltaX:D"
      ), @At(
         value = "FIELD",
         target = "Lnet/minecraft/client/Mouse;cursorDeltaY:D"
      )}
   )
   private double kothv$zoomSensitivity(double sensitivity) {
      return sensitivity * ModuleManager.ZOOM.mouseScale();
   }
}
