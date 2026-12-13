package dev.koth.mixin;

import dev.koth.combat.Port;
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pvp KeyboardMixin: IntEvent2. */
@Mixin(Keyboard.class)
public class KeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"))
    private void kothPort$key(long window, int action, KeyInput input, CallbackInfo ci) {
        int key = input.getKeycode();
        if (key != -1) Port.key(key, action);
        dev.koth.module.combat.HitCrystalBind.key(key, action);
    }
}
