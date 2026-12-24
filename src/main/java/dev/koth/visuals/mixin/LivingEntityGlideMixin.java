package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({LivingEntity.class})
public abstract class LivingEntityGlideMixin {
   @ModifyExpressionValue(
      method = {"jump()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;getYaw()F"
      )}
   )
   private float kothv$jumpYaw(float yaw) {
      return (Object)this instanceof ClientPlayerEntity ? ClientBridge.rotationManagerSentYaw(yaw) : yaw;
   }

   @ModifyExpressionValue(
      method = {"calcGlidingVelocity(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;getPitch()F"
      )}
   )
   private float kothv$glidePitch(float pitch) {
      return (Object)this instanceof ClientPlayerEntity ? ClientBridge.rotationManagerSentPitch(pitch) : pitch;
   }

   @ModifyExpressionValue(
      method = {"calcGlidingVelocity(Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/Vec3d;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/LivingEntity;getRotationVector()Lnet/minecraft/util/math/Vec3d;"
      )}
   )
   private Vec3d kothv$glideLook(Vec3d position) {
      return (Object)this instanceof ClientPlayerEntity player && ClientBridge.rotationManagerActive() ? ClientBridge.rotationManagerLook(player) : position;
   }
}