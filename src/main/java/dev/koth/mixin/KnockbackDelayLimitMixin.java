package dev.koth.mixin;

import java.lang.reflect.Field;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Knockback Delay caps the delay it rolls, and how long it holds knockback, at a fixed 500 ms, and it lets knockback
 * through as soon as the hurt animation ends (also about 500 ms). With a custom value above 500 ms
 * (dev.koth.module.KothLatencyLimits) both caps follow the highest delay set, and only the delay ends the hold.
 */
@Pseudo
@Mixin(targets = "dev.koth.engine.categories.network.KnockbackDelay", remap = false)
abstract class KnockbackDelayLimitMixin {
    @Unique private static final long KOTH$ENGINE_LIMIT = 500L;
    @Unique private static Field koth$air, koth$ground;

    @ModifyConstant(method = {"getKnockbackWater", "handleKnockbackWater"}, constant = @Constant(longValue = 500L), require = 0)
    private long koth$customLimit(long limit) {
        return Math.max(limit, Math.max(koth$highest(this, "airDelay"), koth$highest(this, "groundDelay")));
    }

    @Redirect(method = "handleKnockbackWater",
            at = @At(value = "INVOKE", target = "Ldev/koth/engine/utils/KnockbackMath;isKnockbackDelayExpired(ZIJJ)Z"),
            require = 0)
    private boolean koth$customExpiry(boolean hurt, int hurtTime, long held, long limit) {
        // Past 500 ms the hurt animation is over before the delay is: wait for the delay itself.
        if (limit > KOTH$ENGINE_LIMIT) return held >= limit;
        return hurt && hurtTime <= 0 || held >= limit;
    }

    @Unique
    private static long koth$highest(Object module, String name) {
        try {
            Field field = name.equals("airDelay") ? koth$air : koth$ground;
            if (field == null) {
                field = module.getClass().getDeclaredField(name);
                field.setAccessible(true);
                if (name.equals("airDelay")) koth$air = field; else koth$ground = field;
            }
            Object setting = field.get(module);
            return Math.round((double) setting.getClass().getMethod("getMax").invoke(setting));
        } catch (ReflectiveOperationException | RuntimeException failure) {
            return 0;
        }
    }
}
