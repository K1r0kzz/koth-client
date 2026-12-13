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

import dev.koth.ui.KothShowcaseForce;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The showcase previews a switched-off module: see KothShowcaseForce. */
@Pseudo
@Mixin(targets = "dev.koth.engine.core.Module", remap = false)
abstract class ShowcaseModuleMixin {
    @Inject(method = "isEnabled()Z", at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void koth$showcasePreview(CallbackInfoReturnable<Boolean> callback) {
        if (KothShowcaseForce.forced(this)) callback.setReturnValue(true);
    }
}
