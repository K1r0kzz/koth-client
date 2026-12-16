package dev.koth.mixin;

import dev.koth.module.mace.AutoMace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mace Swap (the combat engine's) leaves the hit to Auto Mace whenever Auto Mace takes it. Without this, Mace Swap put
 * the mace back in hand between Auto Mace's swap to the axe and the attack, so the Stun Slam axe hit went out as a
 * mace hit into the raised shield.
 */
@Pseudo
@Mixin(targets = "dev.koth.combatengine.client.modules.impl.combat.MaceSwap", remap = false)
abstract class MaceSwapYieldMixin {
    @Inject(method = "onAttackKey", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$attackKey(CallbackInfo callback) {
        if (AutoMace.handlesHit()) callback.cancel();
    }

    @Inject(method = "beforeInput", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$beforeInput(CallbackInfo callback) {
        if (AutoMace.handlesHit()) callback.cancel();
    }

    @Inject(method = "afterShieldAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$afterShieldAttack(CallbackInfo callback) {
        if (AutoMace.handlesHit()) callback.cancel();
    }

    @Inject(method = "requestMaceSwap", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$requestMaceSwap(CallbackInfoReturnable<Boolean> callback) {
        if (AutoMace.handlesHit()) callback.setReturnValue(false);
    }
}
