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
import net.minecraft.world.World;
import dev.koth.client.KothClient;

import dev.koth.module.KothRuntimeModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = World.class)
abstract class WorldWeatherMixin {
    @Inject(method = "getRainGradient(F)F", at = @At("RETURN"), cancellable = true)
    private void koth$rain(float tickDelta, CallbackInfoReturnable<Float> callback) {
        applyGradient(callback, false);
    }

    @Inject(method = "getThunderGradient(F)F", at = @At("RETURN"), cancellable = true)
    private void koth$thunder(float tickDelta, CallbackInfoReturnable<Float> callback) {
        applyGradient(callback, true);
    }

    @org.spongepowered.asm.mixin.Unique
    private void applyGradient(CallbackInfoReturnable<Float> callback, boolean thunder) {
        if (!((Object) this instanceof ClientWorld)) return;
        float original = callback.getReturnValueF();
        float value = KothRuntimeModules.weatherGradient(original, thunder);
        if (value != original) callback.setReturnValue(value);
    }
}
