package dev.koth.mixin;

import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Slot Lock: cancels dropping the selected hotbar item before anything is sent or removed. */
@Mixin(ClientPlayerEntity.class)
public class KothDropLockMixin {
    @Inject(method = "dropSelectedItem", at = @At("HEAD"), cancellable = true)
    private void koth$slotLock(boolean entireStack, CallbackInfoReturnable<Boolean> cir) {
        if (dev.koth.module.misc.UtilityPlus.blockDrop()) cir.setReturnValue(false);
    }
}
