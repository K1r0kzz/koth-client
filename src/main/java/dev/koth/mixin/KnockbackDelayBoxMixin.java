package dev.koth.mixin;

import dev.koth.module.combat.KnockbackDelayBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Knockback Delay gets "Render Box" and "Box Color": see dev.koth.module.combat.KnockbackDelayBox. */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.network.KnockbackDelay", remap = false)
abstract class KnockbackDelayBoxMixin {
    @Inject(method = "<init>", at = @At("RETURN"), require = 0)
    private void koth$addBoxSettings(CallbackInfo callback) {
        KnockbackDelayBox.attach(this);
    }
}
