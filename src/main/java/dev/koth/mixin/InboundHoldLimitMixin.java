package dev.koth.mixin;

import dev.koth.module.KothLatencyLimits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * The inbound packet queue (used by Knockback Delay) holds packets for at most 1000 ms. A custom Knockback Delay value
 * can be up to {@link KothLatencyLimits#CUSTOM_MAX} ms, so the hold limit follows it; the module still ends each hold.
 */
@Pseudo
@Mixin(targets = "dev.koth.engine.utils.ConnectionTimeUtils$Inbound", remap = false)
abstract class InboundHoldLimitMixin {
    @ModifyConstant(method = "canConnectionClient", constant = @Constant(longValue = 1000L), require = 0)
    private static long koth$customHold(long limit) {
        return Math.max(limit, KothLatencyLimits.inboundHold());
    }
}
