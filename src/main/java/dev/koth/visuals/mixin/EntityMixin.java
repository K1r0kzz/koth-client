package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Entity.class})
public abstract class EntityMixin {
   @ModifyExpressionValue(
      method = {"updateVelocity(FLnet/minecraft/util/math/Vec3d;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/Entity;getYaw()F"
      )}
   )
   private float kothv$movementYaw(float yaw) {
      return ((Object)this) instanceof ClientPlayerEntity ? ClientBridge.rotationManagerSentYaw(yaw) : yaw;
   }
}
