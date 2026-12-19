package dev.koth.mixin;

import dev.koth.hud.KothCapture;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Streamproof: an action-bar message KOTH set shows on the private frame only. */
@Mixin(InGameHud.class)
abstract class StreamproofOverlayMessageMixin {
    @Unique private boolean koth$clientMessage;

    @Inject(method = "setOverlayMessage", at = @At("HEAD"))
    private void kothStreamproof$tagMessage(Text message, boolean tinted, CallbackInfo callback) {
        koth$clientMessage = KothCapture.isClientChat();
    }

    @Inject(method = "renderOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void kothStreamproof$hideMessage(DrawContext context, RenderTickCounter tickCounter, CallbackInfo callback) {
        if (koth$clientMessage && KothCapture.publicPass()) callback.cancel();
    }
}
