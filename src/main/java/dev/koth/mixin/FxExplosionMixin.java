package dev.koth.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.koth.FxVisuals;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals ServerWorldMixin: ExplosionEvent (singleplayer), for Explosion Visualizer. */
@Mixin(ServerWorld.class)
public class FxExplosionMixin {
    @Inject(method = "createExplosion", at = @At("HEAD"))
    private void kothFx$explosion(CallbackInfo ci, @Local(argsOnly = true, ordinal = 0) double x, @Local(argsOnly = true, ordinal = 1) double y,
                                  @Local(argsOnly = true, ordinal = 2) double z, @Local(argsOnly = true) float power) {
        FxVisuals.explosion(power, x, y, z);
    }
}
