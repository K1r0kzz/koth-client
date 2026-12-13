package dev.koth.mixin;

import dev.koth.client.*;
import dev.koth.config.*;
import dev.koth.hud.*;
import dev.koth.module.*;
import dev.koth.module.combat.*;
import dev.koth.module.visual.sky.*;
import dev.koth.module.visual.wings.*;
import dev.koth.module.visual.halo.*;
import dev.koth.render.*;
import dev.koth.ui.*;
import dev.koth.ui.screen.*;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * KOTH draws the Spotify card itself (KothReferenceHud, MEDIA widget) from the data the bundled
 * SpotifyHUD module collects, so the bundled card must not be drawn as well.
 * The original com.koth name is used on purpose: relocation rewrites it to dev.koth.integrated
 * in the release jar, while runClient loads the bundled engine under its original name.
 */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.visuals.SpotifyHUD", remap = false)
abstract class SpotifyHudRenderMixin {
    @Inject(method = "onRender2D", at = @At("HEAD"), cancellable = true, require = 1)
    private void koth$hideBundledCard(CallbackInfo callback) {
        callback.cancel();
    }
}
