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

import dev.koth.client.KothClient;

import dev.koth.module.combat.KothPvpCrystalEvents;
import net.minecraft.*;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class PvpCrystalMouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void koth$pvpMouse(long window, MouseInput input, int action, CallbackInfo ci) {
        if (input.button() != -1) KothPvpCrystalEvents.input(1000 + input.button(), action, true);
    }
}
