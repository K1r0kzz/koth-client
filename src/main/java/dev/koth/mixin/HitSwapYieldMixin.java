package dev.koth.mixin;

import dev.koth.module.mace.AutoMace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hit Swap (module engine) passes on the hits Auto Mace takes, so the two never swap the hotbar on the same attack
 * (Vape V4: AutoMace and HitSwap stay out of each other's attacks). Hit Swap still handles every other hit.
 */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.combat.HitSwap", remap = false)
abstract class HitSwapYieldMixin {
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object koth$pass;

    @Inject(method = "resolveAttackIntercept", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$yieldToAutoMace(CallbackInfoReturnable<Object> callback) {
        if (!AutoMace.handlesHit()) return;
        Object pass = koth$pass();
        if (pass != null) callback.setReturnValue(pass);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static Object koth$pass() {
        if (koth$pass == null) {
            try {
                Class type = Class.forName("dev.koth.engine.entity.ThreadClientHandlerConst$Result");
                koth$pass = Enum.valueOf(type, "PASS");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError missing) {
                return null;
            }
        }
        return koth$pass;
    }
}
