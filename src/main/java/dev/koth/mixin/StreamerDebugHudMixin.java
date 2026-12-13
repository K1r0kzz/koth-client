package dev.koth.mixin;

import net.minecraft.client.gui.hud.debug.LookingAtBlockDebugHudEntry;
import net.minecraft.client.gui.hud.debug.LookingAtEntityDebugHudEntry;
import net.minecraft.client.gui.hud.debug.LookingAtFluidDebugHudEntry;
import net.minecraft.client.gui.hud.debug.PlayerPositionDebugHudEntry;
import net.minecraft.client.gui.hud.debug.PlayerSectionPositionDebugHudEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Streamer Mode › Hide Coordinates: the F3 lines that give away where you are stay empty. */
@Mixin({PlayerPositionDebugHudEntry.class, PlayerSectionPositionDebugHudEntry.class, LookingAtBlockDebugHudEntry.class,
    LookingAtFluidDebugHudEntry.class, LookingAtEntityDebugHudEntry.class})
abstract class StreamerDebugHudMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void koth$hideCoordinates(CallbackInfo ci) {
        if (dev.koth.module.KothStreamer.hideCoordinates()) ci.cancel();
    }
}
