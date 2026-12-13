package dev.koth.mixin;

import dev.koth.client.KothVisuals;
import dev.koth.event.RainGradientEvent;
import dev.koth.event.TimeOfDayEvent;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** KothVisuals WorldMixin: TimeOfDayEvent (Ambience custom time) and RainGradientEvent (Render Optimizer). */
@Mixin(World.class)
public class FxWorldHooksMixin {
    @Inject(method = "getRainGradient(F)F", at = @At("RETURN"), cancellable = true)
    private void kothFx$rain(float delta, CallbackInfoReturnable<Float> cir) {
        if (KothVisuals.eventBus.hasListeners(RainGradientEvent.class) && new RainGradientEvent().post()) cir.setReturnValue(0.0F);
    }

    @Inject(method = "getTimeOfDay", at = @At("RETURN"), cancellable = true)
    private void kothFx$time(CallbackInfoReturnable<Long> cir) {
        if (!KothVisuals.eventBus.hasListeners(TimeOfDayEvent.class)) return;
        TimeOfDayEvent event = new TimeOfDayEvent(cir.getReturnValue());
        if (event.post()) cir.setReturnValue(event.getTime());
    }
}
