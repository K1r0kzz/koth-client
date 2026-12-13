package dev.koth.mixin;

import dev.koth.hud.KothCapture;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Displays "KOTH Client — Minecraft 1.21.11" as the game window title (automatically reverts
 * to vanilla while Streamproof is enabled).
 */
@Mixin(MinecraftClient.class)
abstract class WindowTitleMixin {
    @Inject(method = "getWindowTitle()Ljava/lang/String;", at = @At("RETURN"), cancellable = true)
    private void koth$brandWindowTitle(CallbackInfoReturnable<String> cir) {
        if (KothCapture.active()) return;
        String base = cir.getReturnValue();
        if (base == null || base.isBlank()) {
            cir.setReturnValue("KOTH Client — Minecraft 1.21.11");
        } else if (!base.startsWith("KOTH Client")) {
            cir.setReturnValue("KOTH Client — " + base);
        }
    }
}
