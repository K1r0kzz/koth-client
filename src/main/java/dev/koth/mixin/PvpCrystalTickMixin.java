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
import dev.koth.client.KothClient;

import dev.koth.module.combat.KothPvpCrystalEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class PvpCrystalTickMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void koth$pvpInitialTick19(CallbackInfo ci) { KothPvpCrystalEvents.tickHead(); }
    @Inject(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/hud/InGameHud;tick(Z)V", shift = At.Shift.AFTER))
    private void koth$pvpTick19(CallbackInfo ci) { KothPvpCrystalEvents.tick19(); }
    @Inject(method = "render", at = @At("HEAD"))
    private void koth$hitCrystalFrame(CallbackInfo ci) { dev.koth.module.combat.HitCrystalBind.frame(); }
    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void koth$pvpUse(CallbackInfo ci) {
        if (KothPvpCrystalEvents.cancelVanillaUse()) ci.cancel();
    }
}
