package dev.koth.mixin;

import dev.koth.bots.BotSuite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Area Miner's area and path are drawn by KOTH. The bot itself runs unchanged; the engine draws again if KOTH cannot read the bot. */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.bots.AutoAreaMiner", remap = false)
abstract class BotMinerViewMixin {
    @Inject(method = "onRender3D", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$worldView(CallbackInfo callback) {
        if (BotSuite.coversWorld("AutoAreaMiner")) callback.cancel();
    }
}
