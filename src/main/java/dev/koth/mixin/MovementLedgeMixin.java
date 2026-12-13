package dev.koth.mixin;

import dev.koth.module.movement.KothMovement;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Safe Walk: vanilla's sneak edge clipping, used while the module is on. */
@Mixin(PlayerEntity.class)
abstract class MovementLedgeMixin {
    @Inject(method = "clipAtLedge()Z", at = @At("HEAD"), cancellable = true)
    private void koth$safeWalk(CallbackInfoReturnable<Boolean> cir) {
        if (KothMovement.safeWalk(this)) cir.setReturnValue(true);
    }
}
