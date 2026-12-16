package dev.koth.mixin;

import dev.koth.module.mace.AutoMace;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Auto Shield Disabler (the combat engine's Shield Breaker) sees no shield target and starts no axe swap while Auto Mace
 * owns shield hits (mid-swap, or falling for a smash with Stun Slam on). On the ground it works as before.
 */
@Pseudo
@Mixin(targets = "dev.koth.combatengine.client.modules.impl.combat.ShieldBreaker", remap = false)
abstract class ShieldBreakerYieldMixin {
    @Inject(method = "findShieldTarget", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$noTargetForAutoMace(CallbackInfoReturnable<PlayerEntity> callback) {
        if (AutoMace.ownsShieldHits()) callback.setReturnValue(null);
    }

    @Inject(method = "prepareAxeSwap", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$noSwapForAutoMace(CallbackInfo callback) {
        if (AutoMace.ownsShieldHits()) callback.cancel();
    }
}
