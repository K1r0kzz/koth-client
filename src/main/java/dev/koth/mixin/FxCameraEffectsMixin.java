package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.FloatingItemTickEvent;
import dev.koth.event.HurtCamEvent;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals GameRendererMixin: HurtCamEvent (Render Optimizer) and extra floating-item ticks (Totem Animation). */
@Mixin(GameRenderer.class)
public class FxCameraEffectsMixin {
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void kothFx$hurtCam(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (KothVisuals.eventBus.hasListeners(HurtCamEvent.class) && new HurtCamEvent().post()) ci.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void kothFx$floatingItem(CallbackInfo ci) {
        if (!KothVisuals.eventBus.hasListeners(FloatingItemTickEvent.class)) return;
        FloatingItemTickEvent event = new FloatingItemTickEvent(0);
        event.post();
        var overlay = ((FxOverlayAccessor)this).kothFx$overlay();
        for (int i = 0; i < event.getExtraTicks(); i++) ((FxFloatingItemInvoker)overlay).kothFx$tickFloatingItem();
    }
}
