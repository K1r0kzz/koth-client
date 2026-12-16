package dev.koth.engine.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.koth.engine.categories.visuals.CustomWorld;
import java.nio.ByteBuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.world.ClientWorld;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({FogRenderer.class})
public class MixinFogRendererCustomWorld {
   @Unique
   private static Vector4f kothe$color(int kothcolorValue) {
      return new Vector4f(
         (kothcolorValue >> 16 & 0xFF) / 255.0F,
         (kothcolorValue >> 8 & 0xFF) / 255.0F,
         (kothcolorValue & 0xFF) / 255.0F,
         (kothcolorValue >>> 24 & 0xFF) / 255.0F
      );
   }

   @Inject(
      method = {"method_62185(Lnet/minecraft/class_4184;FLnet/minecraft/class_638;IF)Lorg/joml/Vector4f;"},
      at = {@At("TAIL")},
      cancellable = true
   )
   private void kothe$fogColor(
      Camera camera,
      float kothfogColorValue,
      ClientWorld clientWorld,
      int kothfogColorValue2,
      float kothfogColorValue3,
      CallbackInfoReturnable<Vector4f> callbackInfoReturnable
   ) {
      CustomWorld cw = CustomWorld.getCustomWorld();
      if (cw != null && cw.isBase()) {
         callbackInfoReturnable.setReturnValue(kothe$color(cw.getFogColor()));
      }
   }

   @WrapOperation(
      method = {"method_3211(Lnet/minecraft/class_4184;ILnet/minecraft/class_9779;FLnet/minecraft/class_638;)Lorg/joml/Vector4f;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_758;method_71110(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"
      )},
      require = 0
   )
   private void kothe$worldFog(
      FogRenderer fogRenderer,
      ByteBuffer byteBuffer,
      int kothworldFogValue,
      Vector4f vector4f,
      float kothworldFogValue2,
      float kothworldFogValue3,
      float kothworldFogValue4,
      float kothworldFogValue5,
      float kothworldFogValue6,
      float kothworldFogValue7,
      Operation<Void> operation
   ) {
      CustomWorld cw = CustomWorld.getCustomWorld();
      if (cw != null && cw.isBase()) {
         float end = cw.getFogEnd();
         float start = Math.min(cw.getAmount(), end);
         operation.call(new Object[]{fogRenderer, byteBuffer, kothworldFogValue, kothe$color(cw.getFogColor()), start, end, start, end, end, end});
      } else {
         operation.call(
            new Object[]{
               fogRenderer,
               byteBuffer,
               kothworldFogValue,
               vector4f,
               kothworldFogValue2,
               kothworldFogValue3,
               kothworldFogValue4,
               kothworldFogValue5,
               kothworldFogValue6,
               kothworldFogValue7
            }
         );
      }
   }
}
