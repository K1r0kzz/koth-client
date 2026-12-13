package dev.koth.mixin;

import dev.koth.bots.BotSuite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Elytra Finder card is KOTH's. The bot itself runs unchanged; the engine draws again if KOTH cannot read the bot. */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.bots.AutoElytraFinder", remap = false)
abstract class BotFinderViewMixin {
    @Inject(method = "onRender2D", at = @At("HEAD"), cancellable = true, require = 0)
    private void koth$hudCard(CallbackInfo callback) {
        if (BotSuite.coversHud("AutoElytraFinder")) callback.cancel();
    }
}
