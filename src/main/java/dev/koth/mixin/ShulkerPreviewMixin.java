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
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import dev.koth.client.KothClient;

import dev.koth.ui.KothShulkerPreview;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = HandledScreen.class)
abstract class ShulkerPreviewMixin {
    @Shadow protected Slot focusedSlot;
    @Unique private final KothShulkerPreview koth$shulker = new KothShulkerPreview();
    @Unique private int koth$capturedButton = -1;

    @Inject(method = "drawMouseoverTooltip(Lnet/minecraft/client/gui/DrawContext;II)V", at = @At("HEAD"), cancellable = true)
    private void koth$previewTooltip(DrawContext graphics, int x, int y, CallbackInfo callback) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        var handler = ((HandledScreen<?>)(Object)this).getScreenHandler();
        if (koth$shulker.render(graphics, focusedSlot, x, y, handler.getCursorStack().isEmpty())) {
            koth$shulker.drawItemTooltip(graphics, x, y);
            callback.cancel();
        }
    }

    @Inject(method = "mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z", at = @At("HEAD"), cancellable = true)
    private void koth$previewClick(Click click, boolean doubleClick, CallbackInfoReturnable<Boolean> callback) {
        if (!koth$shulker.capturesClick(click.x(), click.y())) return;
        var handler = ((HandledScreen<?>)(Object)this).getScreenHandler();
        if (!handler.getCursorStack().isEmpty()) return;
        koth$capturedButton = click.button();
        callback.setReturnValue(true);
    }

    @Inject(method = "mouseDragged(Lnet/minecraft/client/gui/Click;DD)Z", at = @At("HEAD"), cancellable = true)
    private void koth$previewDrag(Click click, double dx, double dy, CallbackInfoReturnable<Boolean> callback) {
        if (koth$capturedButton == click.button()) callback.setReturnValue(true);
    }

    @Inject(method = "mouseReleased(Lnet/minecraft/client/gui/Click;)Z", at = @At("HEAD"), cancellable = true)
    private void koth$previewRelease(Click click, CallbackInfoReturnable<Boolean> callback) {
        if (koth$capturedButton != click.button()) return;
        koth$capturedButton = -1;
        callback.setReturnValue(true);
    }
}
