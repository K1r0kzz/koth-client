package dev.koth.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bloodhound's own status card is replaced by KOTH's glass card (dev.koth.hud.DonutHud). */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.donutsmp.Bloodhound", remap = false)
abstract class DonutBloodhoundCardMixin {
    @Inject(method = "renderStatusCard", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$glassCard(CallbackInfo ci) {
        ci.cancel();
    }
}
