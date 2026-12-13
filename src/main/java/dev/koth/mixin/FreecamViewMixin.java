package dev.koth.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.koth.module.misc.KothFreecam;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Freecam keeps the first-person hands on screen when Show Hands is on. */
@Mixin(GameRenderer.class)
abstract class FreecamViewMixin {
    @ModifyExpressionValue(method = "renderHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/Perspective;isFirstPerson()Z"))
    private boolean koth$freecamHands(boolean firstPerson) {
        KothFreecam freecam = KothFreecam.get();
        return freecam != null && freecam.isActive() && freecam.showHands() || firstPerson;
    }
}
