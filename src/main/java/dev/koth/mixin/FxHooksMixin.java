package dev.koth.mixin;

import dev.koth.FxVisuals;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals MinecraftClientMixin: ClientTickEvent after the HUD tick (plus the KOTH state sync). */
@Mixin(MinecraftClient.class)
public class FxHooksMixin {
    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;tick(Z)V", shift = At.Shift.AFTER))
    private void kothFx$tick(CallbackInfo ci) { FxVisuals.tick(); }
}
