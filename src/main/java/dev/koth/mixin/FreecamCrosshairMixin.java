package dev.koth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.module.misc.KothFreecam;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Freecam keeps the crosshair while the view is switched to third person to show your body. */
@Mixin(InGameHud.class)
abstract class FreecamCrosshairMixin {
    @ModifyExpressionValue(method = "renderCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/Perspective;isFirstPerson()Z"))
    private boolean koth$freecamCrosshair(boolean firstPerson) {
      if (dev.koth.hud.KothCapture.publicPass()) return firstPerson;
        KothFreecam freecam = KothFreecam.get();
        return freecam != null && freecam.isActive() && freecam.showOwnBody() || firstPerson;
    }
}
