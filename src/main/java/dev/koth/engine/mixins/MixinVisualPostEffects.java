package dev.koth.engine.mixins;

import dev.koth.engine.utils.visualfx.DepthOfField;
import dev.koth.engine.utils.visualfx.DynamicReflections;
import dev.koth.engine.utils.visualfx.VisualProjection;
import dev.koth.engine.utils.visualfx.VolumetricLight;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.Pool;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin({GameRenderer.class})
public abstract class MixinVisualPostEffects {
   @Shadow
   @Final
   private Pool field_53066;

   @Inject(
      method = {"render"},
      at = {@At("HEAD")}
   )
   private void koth$begin(RenderTickCounter ticks, boolean tick, CallbackInfo ci) {
      VisualProjection.beginFrame();
      VolumetricLight.beginFrame();
   }

   @ModifyArgs(
      method = {"renderWorld"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"
      )}
   )
   private void koth$capture(Args args) {
      VisualProjection.capture((Matrix4f)args.get(4), (Matrix4f)args.get(5));
   }

   @Inject(
      method = {"renderWorld"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V",
         shift = Shift.AFTER
      )}
   )
   private void koth$depthOfField(RenderTickCounter ticks, CallbackInfo ci) {
      DynamicReflections.render(this.field_53066);
      VolumetricLight.render(this.field_53066);
      DepthOfField.render(this.field_53066);
   }
}
