package dev.koth.mixin;

import dev.koth.bots.BotTripScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The Elytra Pilot's trip summary opens as KOTH's own screen instead of the engine's (same numbers, same buttons). */
@Mixin(MinecraftClient.class)
public abstract class BotTripScreenMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, require = 0)
    private Screen koth$tripScreen(Screen screen) {
        try {
            return BotTripScreen.replace(screen);
        } catch (RuntimeException error) {
            return screen;
        }
    }
}
