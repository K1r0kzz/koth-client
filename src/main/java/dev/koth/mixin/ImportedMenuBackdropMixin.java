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

import dev.koth.client.KothClient;

import dev.koth.module.KothImportedModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.koth.combatengine.client.render.ui.UiRenderer", remap = false)
abstract class ImportedMenuBackdropMixin {
    @Inject(method = "updateBackdrop(Ldev/koth/combatengine/client/gfx/command/CommandEncoder;Ldev/koth/combatengine/client/render/BackdropMode;)V",
        at = @At("HEAD"), cancellable = true)
    private void koth$skipUnusedBlur(CallbackInfo callback) {
        if (!KothImportedModules.needsBackdrop()) callback.cancel();
    }
}
