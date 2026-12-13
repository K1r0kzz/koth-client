package dev.koth.mixin;

import dev.koth.ui.menu.KothMenus;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every route to the vanilla title screen (startup, disconnect, back buttons) lands on the KOTH menu instead. */
@Mixin(MinecraftClient.class)
abstract class MenuScreenSwapMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen koth$customTitle(Screen screen) {
        return KothMenus.replace(screen);
    }
}
