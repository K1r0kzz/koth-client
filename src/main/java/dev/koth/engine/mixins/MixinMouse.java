package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.gui.Button;
import dev.koth.engine.gui.ZoomHud;
import dev.koth.engine.render.ClampMatrixUtils;
import dev.koth.engine.utils.PlayerScaffold;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Mouse.class})
public class MixinMouse {
   @Shadow
   private double field_1795;
   @Shadow
   private double field_1794;
   @Shadow
   private double field_1789;
   @Shadow
   private double field_1787;
   @Unique
   private double kothe$cursorDeltaXBefore;
   @Unique
   private double kothe$cursorDeltaYBefore;

   @Inject(
      method = {"method_1600(JDD)V"},
      at = {@At("HEAD")}
   )
   private void onCursorPos(long cursorPosValue, double cursorPosValue2, double cursorPosValue3, CallbackInfo callbackInfo) {
      this.kothe$cursorDeltaXBefore = this.field_1789;
      this.kothe$cursorDeltaYBefore = this.field_1787;
   }

   @Inject(
      method = {"method_1600(JDD)V"},
      at = {@At("RETURN")}
   )
   private void kothAfterCursorPos(long kothAfterValue, double kothAfterValue2, double kothAfterValue3, CallbackInfo callbackInfo) {
      double deltaX = this.field_1789 - this.kothe$cursorDeltaXBefore;
      double deltaY = this.field_1787 - this.kothe$cursorDeltaYBefore;
      if (deltaX != 0.0 || deltaY != 0.0) {
         PlayerScaffold event = new PlayerScaffold(deltaX, deltaY);
         ModuleRegistry.dispatchPlayerScaffold(event);
      }
   }

   @Inject(
      method = {"method_1598(JDD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onMouseScroll(long mouseScrollValue, double mouseScrollValue2, double mouseScrollValue3, CallbackInfo callbackInfo) {
      ZoomHud event = new ZoomHud(mouseScrollValue3);
      ModuleRegistry.dispatchZoomHud(event);
      if (event.isFlag()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      method = {"method_1601(JLnet/minecraft/class_11910;I)V"},
      at = {@At("HEAD")}
   )
   private void onMouseButton(long mouseButtonValue, MouseInput mouseInput, int mouseButtonValue2, CallbackInfo callbackInfo) {
      Button event = new Button(mouseInput.button(), mouseButtonValue2);
      ModuleRegistry.dispatchButtonClick(event);
   }

   @ModifyReturnValue(
      method = {"method_68879(Lnet/minecraft/class_1041;)D"},
      at = {@At("RETURN")}
   )
   private double kothe$gui3dScaledX(double kothgui3dScaledValue, Window window) {
      return ClampMatrixUtils.getAmountFlag(kothgui3dScaledValue, this.field_1794, window);
   }

   @ModifyReturnValue(
      method = {"method_68883(Lnet/minecraft/class_1041;)D"},
      at = {@At("RETURN")}
   )
   private double kothe$gui3dScaledY(double kothgui3dScaledValue, Window window) {
      return ClampMatrixUtils.getAmountFlagForDoubleWindow(this.field_1795, kothgui3dScaledValue, window);
   }
}
