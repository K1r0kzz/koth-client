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
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldEvents;
import dev.koth.client.KothClient;

import dev.koth.module.KothRuntimeModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientWorld.class)
abstract class ExplosionWorldEventMixin {
    @Inject(method = "syncWorldEvent(Lnet/minecraft/entity/Entity;ILnet/minecraft/util/math/BlockPos;I)V",
        at = @At("HEAD"), cancellable = true)
    private void koth$hideExplosionWorldEvent(Entity source, int event, BlockPos pos, int data, CallbackInfo callback) {
        if (event == WorldEvents.EYE_OF_ENDER_BREAKS && KothRuntimeModules.hideOtherExplosions()) callback.cancel();
    }
}
