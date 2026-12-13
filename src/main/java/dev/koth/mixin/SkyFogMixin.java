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
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.AtmosphericFogModifier;
import net.minecraft.client.world.ClientWorld;
import dev.koth.client.KothClient;

import dev.koth.module.visual.sky.SkyEffectController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = AtmosphericFogModifier.class)
abstract class SkyFogMixin {
    @Inject(method = "getFogColor", at = @At("RETURN"), cancellable = true)
    private void koth$matchSkyFog(ClientWorld world, Camera camera, int distance, float tick,
                                  CallbackInfoReturnable<Integer> callback) {
        int vanilla = callback.getReturnValueI();
        int color = SkyEffectController.fogColor(world, vanilla);
        if (color != vanilla) callback.setReturnValue(color);
    }
}
