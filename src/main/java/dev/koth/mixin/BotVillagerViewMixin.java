package dev.koth.mixin;

import dev.koth.bots.BotSuite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Villager Trade's halos and card are KOTH's. The bot itself runs unchanged; the engine draws again if KOTH cannot read the bot. */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.bots.VillagerTradeBot", remap = false)
abstract class BotVillagerViewMixin {
    @Inject(method = "onRender3D", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$worldView(CallbackInfo callback) {
        if (BotSuite.coversWorld("VillagerTradeBot")) callback.cancel();
    }
    @Inject(method = "renderVillagerLabels", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$labels(CallbackInfo callback) {
        if (BotSuite.coversWorld("VillagerTradeBot")) callback.cancel();
    }
    @Inject(method = "renderStatusOverlay", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$statusCard(CallbackInfo callback) {
        if (BotSuite.coversHud("VillagerTradeBot")) callback.cancel();
    }
}
