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
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import dev.koth.client.KothClient;

import dev.koth.module.KothRuntimeModules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LivingEntity.class)
abstract class LivingSwingMixin {
    @Inject(method = "getHandSwingDuration()I", at = @At("HEAD"), cancellable = true)
    private void koth$slowSwing(CallbackInfoReturnable<Integer> callback) {
        if (KothRuntimeModules.slowSwing() && (Object)this == MinecraftClient.getInstance().player) callback.setReturnValue(12);
    }
}
