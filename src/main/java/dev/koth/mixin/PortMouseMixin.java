package dev.koth.mixin;

import dev.koth.combat.Port;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pvp PortMouseMixin: IntEvent4. */
@Mixin(Mouse.class)
public class PortMouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void kothPort$mouse(long window, MouseInput input, int action, CallbackInfo ci) {
        int button = input.button();
        if (button != -1) {
            Port.mouse(button, action);
            dev.koth.module.combat.HitCrystalBind.mouse(button, action);
        }
    }
}
