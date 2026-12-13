package dev.koth.mixin;

import dev.koth.module.movement.KothMovement;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.TridentItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Trident Boost "Out Of Water": riptide counts as in water for the local player. */
@Mixin(TridentItem.class)
abstract class TridentWaterMixin {
    @Redirect(method = {"use", "onStoppedUsing"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;isTouchingWaterOrRain()Z"), require = 0)
    private boolean koth$riptideAnywhere(PlayerEntity player) {
        return player.isTouchingWaterOrRain() || KothMovement.tridentOutOfWater(player);
    }
}
