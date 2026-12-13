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

import dev.koth.module.KothRuntimeModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.koth.engine.config.KeybindSetting", remap = false)
abstract class SettingKeybindMixin {
    @Inject(method = "getKeyCode()I", at = @At("RETURN"), cancellable = true)
    private void koth$requireModifiersForPolling(CallbackInfoReturnable<Integer> callback) {
        int key = callback.getReturnValueI();
        if (key >= 0 && !KothRuntimeModules.settingModifiersHeld(this, key)) callback.setReturnValue(-1);
    }

    @Inject(method = "isBoundTo(I)Z", at = @At("RETURN"), cancellable = true)
    private void koth$requireModifiersForMatch(int key, CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ() && !KothRuntimeModules.settingModifiersHeld(this, key)) callback.setReturnValue(false);
    }
}
