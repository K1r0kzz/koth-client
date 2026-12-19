package dev.koth.mixin;

import dev.koth.ui.menu.KothMenus;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Menus outside a world draw the KOTH nebula instead of the panorama; the nebula is already soft, so the blur pass is skipped. */
@Mixin(Screen.class)
abstract class MenuBackgroundMixin {
    @Shadow public int width;
    @Shadow public int height;

    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
    private void koth$nebula(DrawContext context, float delta, CallbackInfo callback) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        if (KothMenus.styled()) {
            KothMenus.background(context, width, height);
            callback.cancel();
        }
    }

    @Inject(method = "renderWithTooltip", at = @At("TAIL"))
    private void koth$afterScreen(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo callback) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        KothMenus.afterScreen((Screen)(Object)this, context, mouseX, mouseY);
    }

    @Inject(method = "applyBlur", at = @At("HEAD"), cancellable = true)
    private void koth$skipBlur(DrawContext context, CallbackInfo callback) {
      if (dev.koth.hud.KothCapture.publicPass()) return;
        if (KothMenus.styled() && KothMenus.outsideWorld()) callback.cancel();
    }
}
