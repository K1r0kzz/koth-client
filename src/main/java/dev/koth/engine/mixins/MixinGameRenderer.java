package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.engine.categories.misc.FOVSlider;
import dev.koth.engine.categories.misc.Zoom;
import dev.koth.engine.categories.movement.Freecam;
import dev.koth.engine.categories.visuals.NameTags;
import dev.koth.engine.core.Module;
import dev.koth.engine.core.ModuleRegistry;
import dev.koth.engine.render.ClampMatrixUtils;
import dev.koth.engine.render.FramebufferSimpleUtils;
import dev.koth.engine.utils.FovOptionsUtils;
import dev.koth.engine.utils.FpsHistory;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RawProjectionMatrix;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.render.fog.FogRenderer.FogType;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({GameRenderer.class})
public abstract class MixinGameRenderer {
   @Shadow
   @Final
   private Camera field_18765;
   @Shadow
   @Final
   private GuiRenderer field_59965;
   @Shadow
   @Final
   private FogRenderer field_60793;

   @ModifyExpressionValue(
      method = {"method_3172(FZLorg/joml/Matrix4f;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_5498;method_31034()Z"
      )}
   )
   private boolean kothFreecamHands(boolean kothFreecamFlag) {
      if (Freecam.isInstanceFlag()) {
         return Freecam.isBaseInstanceBooleanBase();
      } else {
         return ClampMatrixUtils.isFrameCamera() ? false : kothFreecamFlag;
      }
   }

   @Inject(
      method = {"method_3192(Lnet/minecraft/class_9779;Z)V"},
      at = {@At("HEAD")}
   )
   private void kothe$gui3dFrame(RenderTickCounter renderTickCounter, boolean kothgui3dFrameFlag, CallbackInfo callbackInfo) {
      FpsHistory.updateTimeAmount();
      ClampMatrixUtils.updateFrameFlag();
   }

   @Inject(
      method = {"method_3192(Lnet/minecraft/class_9779;Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_437;method_47413(Lnet/minecraft/class_332;IIF)V"
      )}
   )
   private void kothe$gui3dBegin(RenderTickCounter renderTickCounter, boolean kothgui3dBeginFlag, CallbackInfo callbackInfo) {
      if (ClampMatrixUtils.isFlagFrame()) {
         try {
            this.field_59965.render(this.field_60793.getFogBuffer(FogType.NONE));
         } catch (Throwable var5) {
            ClampMatrixUtils.handleFlag(var5);
         }
      }

      FramebufferSimpleUtils.updateFramebufferSimple();
   }

   @Inject(
      method = {"method_3192(Lnet/minecraft/class_9779;Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11228;method_70890(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V",
         shift = Shift.AFTER
      )}
   )
   private void kothe$gui3dEnd(RenderTickCounter renderTickCounter, boolean kothgui3dEndFlag, CallbackInfo callbackInfo) {
      FramebufferSimpleUtils.updateCompositeFramebuffer();
   }

   @Inject(
      method = {"method_3192(Lnet/minecraft/class_9779;Z)V"},
      at = {@At("RETURN")}
   )
   private void kothe$gui3dLeave(RenderTickCounter renderTickCounter, boolean kothgui3dLeaveFlag, CallbackInfo callbackInfo) {
      FramebufferSimpleUtils.updateCompositeBegin();
   }

   @Redirect(
      method = {"method_3188(Lnet/minecraft/class_9779;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11286;method_71123(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"
      )}
   )
   private GpuBufferSlice koth_captureProjection(RawProjectionMatrix rawProjectionMatrix, Matrix4f matrix) {
      NameTags.MATRIX4F.set(matrix);
      return rawProjectionMatrix.set(matrix);
   }

   @Inject(
      method = {"method_3188(Lnet/minecraft/class_9779;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_3695;method_15405(Ljava/lang/String;)V",
         ordinal = 1
      )}
   )
   private void onWorldRender(RenderTickCounter renderTickCounter, CallbackInfo callbackInfo) {
      Camera cam = Module.mc.gameRenderer.getCamera();
      NameTags.MATRIX4_FMATRIX4F.identity();
      NameTags.MATRIX4F3.set(new Matrix4f().rotation(cam.getRotation().conjugate(new Quaternionf())));
   }

   @ModifyReturnValue(
      method = {"method_3196(Lnet/minecraft/class_4184;FZ)F"},
      at = {@At("RETURN")}
   )
   private float koth_customFovAndZoom(float kothCustomValue, @Local(argsOnly = true) boolean kothCustomFlag) {
      float result = kothCustomValue;
      FOVSlider customFov = (FOVSlider)ModuleRegistry.getModule(FOVSlider.class);
      if (customFov != null && customFov.isEnabled()) {
         result = customFov.getFovTime(kothCustomValue);
      }

      Zoom zoom = (Zoom)ModuleRegistry.getModule(Zoom.class);
      if (zoom != null) {
         double factor = zoom.getToggleHold();
         if (factor > 1.0001) {
            result = (float)(result / factor);
         }
      }

      if (kothCustomFlag && ClampMatrixUtils.isFrameCamera()) {
         result = ClampMatrixUtils.getPanelsFrame(result);
      }

      if (kothCustomFlag) {
         FovOptionsUtils.handleAmount(result);
      }

      return result;
   }

   @Inject(
      method = {"method_3202()Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onShouldRenderBlockOutline(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      if (Freecam.isInstanceFlag() || ClampMatrixUtils.isFrameCamera()) {
         callbackInfoReturnable.setReturnValue(false);
      }
   }
}
