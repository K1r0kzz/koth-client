package dev.koth.visuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({PlayerEntity.class})
public abstract class PlayerEntityMixin {
   @ModifyExpressionValue(
      method = {"travel(Lnet/minecraft/util/math/Vec3d;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/entity/player/PlayerEntity;getRotationVector()Lnet/minecraft/util/math/Vec3d;"
      )}
   )
   private Vec3d kothv$swimLook(Vec3d position) {
      return ((Object)this) instanceof ClientPlayerEntity player && ClientBridge.rotationManagerActive() ? ClientBridge.rotationManagerLook(player) : position;
   }
}
