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
import net.minecraft.client.input.KeyboardInput;
import dev.koth.client.KothClient;

import dev.koth.module.KothRuntimeModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(value = KeyboardInput.class)
abstract class KeyboardMovementMixin {
    @ModifyArgs(method = "method_3129()V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/class_10185;<init>(ZZZZZZZ)V"))
    private void koth$movementInput(Args input) {
        if (KothRuntimeModules.movementInput("Auto Walk")) input.set(0, true);
        if ((boolean) input.get(0) && !(boolean) input.get(1) && KothRuntimeModules.movementInput("Sprint")) {
            input.set(6, true);
        }
    }
}
