package dev.koth.mixin;

import dev.koth.ui.world.AppWindowPanel;
import dev.koth.ui.world.DashboardHologram;
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** World GUI: Escape, and typing while the dashboard waits for text or a key, go to the dashboard. */
@Mixin(value = Keyboard.class, priority = 500)
public class HologramKeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void koth$worldGuiKey(long window, int action, KeyInput input, CallbackInfo ci) {
        // Escape while pointing at the app panel closes that panel, not the World GUI.
        if (AppWindowPanel.isOpen() && AppWindowPanel.key(action, input)) ci.cancel();
        else if (DashboardHologram.isOpen() && DashboardHologram.key(action, input)) ci.cancel();
    }

    @Inject(method = "onChar", at = @At("HEAD"), cancellable = true)
    private void koth$worldGuiChar(long window, CharInput input, CallbackInfo ci) {
        if (DashboardHologram.isOpen() && DashboardHologram.character(input)) ci.cancel();
    }
}
