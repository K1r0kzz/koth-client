package dev.koth.mixin;

import dev.koth.hud.KothCapture;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ClickableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Streamproof: buttons KOTH adds to vanilla screens (title, pause, disconnect, multiplayer) show on the private
 * frame only. A widget is KOTH's when KOTH code built it.
 */
@Mixin(ClickableWidget.class)
abstract class StreamproofWidgetMixin {
    @Unique private boolean koth$clientWidget;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void kothStreamproof$tagWidget(CallbackInfo callback) {
        koth$clientWidget = KothCapture.active() && KothCapture.isClientWidget();
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void kothStreamproof$hideWidget(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
        if (koth$clientWidget && KothCapture.publicPass()) callback.cancel();
    }
}
