package dev.koth.mixin;

import dev.koth.ui.world.AppWindowPanel;
import dev.koth.ui.world.DashboardHologram;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** World GUI: clicks and scrolling while the crosshair is on the panel go to the dashboard, not the game. */
@Mixin(value = Mouse.class, priority = 500)
public class HologramMouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void koth$worldGuiClick(long window, MouseInput input, int action, CallbackInfo ci) {
        if (DashboardHologram.isOpen() && DashboardHologram.mouseButton(input, action)) ci.cancel();
        else if (AppWindowPanel.isOpen() && AppWindowPanel.mouseButton(input, action)) ci.cancel();
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void koth$worldGuiScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (DashboardHologram.isOpen() && DashboardHologram.scroll(horizontal, vertical)) ci.cancel();
        else if (AppWindowPanel.isOpen() && AppWindowPanel.scroll(horizontal, vertical)) ci.cancel();
    }
}
