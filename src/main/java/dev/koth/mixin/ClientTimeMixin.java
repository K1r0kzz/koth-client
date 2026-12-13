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
import net.minecraft.client.world.ClientWorld;
import dev.koth.client.KothClient;

import dev.koth.module.KothRuntimeModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClientWorld.Properties.class)
abstract class ClientTimeMixin {
    @Inject(method = "getTimeOfDay()J", at = @At("RETURN"), cancellable = true)
    private void koth$visualTime(CallbackInfoReturnable<Long> callback) {
        long original = callback.getReturnValueJ();
        long time = KothRuntimeModules.visualTime(original);
        if (time != original) callback.setReturnValue(time);
    }
}
