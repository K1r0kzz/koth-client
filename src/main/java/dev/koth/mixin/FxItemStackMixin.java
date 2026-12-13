package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.ItemBobbingEvent;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** KothVisuals ItemStackMixin: ItemBobbingEvent (No Bounce). */
@Mixin(ItemStack.class)
public class FxItemStackMixin {
    @Inject(method = "getBobbingAnimationTime", at = @At("HEAD"), cancellable = true)
    private void kothFx$getBobbing(CallbackInfoReturnable<Integer> cir) {
        if (KothVisuals.eventBus.hasListeners(ItemBobbingEvent.class) && new ItemBobbingEvent().post()) cir.setReturnValue(0);
    }

    @Inject(method = "setBobbingAnimationTime", at = @At("HEAD"), cancellable = true)
    private void kothFx$setBobbing(int time, CallbackInfo ci) {
        if (KothVisuals.eventBus.hasListeners(ItemBobbingEvent.class) && new ItemBobbingEvent().post()) ci.cancel();
    }
}
