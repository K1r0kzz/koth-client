package dev.koth.mixin;

import dev.koth.bots.BotSuite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The Builder's hologram in KOTH colours and its restock chests drawn by KOTH. The build itself runs unchanged. */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.bots.AutoBuilder", remap = false)
abstract class BotBuilderViewMixin {
    @Inject(method = "buildPreviewRenderSettings", at = @At("RETURN"), cancellable = true, require = 0)
    private void koth$hologramColours(CallbackInfoReturnable<Object> callback) {
        Object styled = BotSuite.restyleBuild(callback.getReturnValue());
        if (styled != callback.getReturnValue()) callback.setReturnValue(styled);
    }

    @Inject(method = "handleWriteCamera", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$restockChests(CallbackInfo callback) {
        if (BotSuite.coversWorld("AutoBuilder")) callback.cancel();
    }
}
