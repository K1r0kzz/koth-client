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
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public abstract class PvpCrystalKeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"))
    private void koth$pvpKey(long window, int action, KeyInput input, CallbackInfo ci) {
        if (input.key() != -1) KothPvpCrystalEvents.input(input.key(), action, false);
    }
}
