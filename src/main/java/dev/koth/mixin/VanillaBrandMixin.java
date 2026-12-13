package dev.koth.mixin;

import net.minecraft.client.ClientBrandRetriever;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reports the client brand as "vanilla" instead of "fabric". Fabric Loader's branding patch appends to the value at
 * the method's return, so returning from HEAD skips it. The same value is sent in the minecraft:brand payload.
 */
@Mixin(ClientBrandRetriever.class)
public abstract class VanillaBrandMixin {
    @Inject(method = "getClientModName", at = @At("HEAD"), cancellable = true)
    private static void koth$vanillaBrand(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue(ClientBrandRetriever.VANILLA);
    }
}
