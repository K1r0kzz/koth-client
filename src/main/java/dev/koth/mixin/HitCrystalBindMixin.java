package dev.koth.mixin;

import dev.koth.module.combat.HitCrystalBind;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The engine's module tick runs at the start of the client tick: read the Auto Hit Crystal V2 key right before it. */
@Pseudo
@Mixin(targets = "dev.koth.engine.core.ModuleRegistry", remap = false)
abstract class HitCrystalBindMixin {
    @Inject(method = "onGameTick()V", at = @At("HEAD"), require = 0)
    private static void koth$hitCrystalKey(CallbackInfo callback) {
        HitCrystalBind.tickHead();
    }
}
