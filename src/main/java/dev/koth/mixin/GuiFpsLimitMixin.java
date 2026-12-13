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

import dev.koth.ui.screen.KothDashboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While the KOTH GUI is open the world behind it is only a dimmed backdrop, so rendering it at 300+ FPS
 * just burns GPU. The frame rate is capped at 120 there (still above most monitors' smoothness needs);
 * the cap never raises a lower limit the player or vanilla already set.
 */
@Mixin(value = InactivityFpsLimiter.class)
abstract class GuiFpsLimitMixin {
    private static final int KOTH_GUI_FPS = 120;

    @Inject(method = "update()I", at = @At("RETURN"), cancellable = true)
    private void koth$capGuiFps(CallbackInfoReturnable<Integer> result) {
        var client = MinecraftClient.getInstance();
        int unfocused = dev.koth.module.KothPerformance.unfocusedLimit();
        if (unfocused > 0 && result.getReturnValueI() > unfocused) { result.setReturnValue(unfocused); return; }
        if ((client.currentScreen instanceof DashboardBase || client.currentScreen instanceof KothEmoteWheelScreen) && result.getReturnValueI() > KOTH_GUI_FPS) {
            result.setReturnValue(KOTH_GUI_FPS);
        }
        // Vanilla holds menus outside a world at 60 FPS; the KOTH menu animates, so let it run up to 144 (never above max FPS).
        if (client.world == null && client.currentScreen != null && result.getReturnValueI() == 60 && dev.koth.ui.menu.KothMenus.styled()) {
            result.setReturnValue(Math.max(60, Math.min(KOTH_GUI_FPS + 24, client.options.getMaxFps().getValue())));
        }
    }
}
