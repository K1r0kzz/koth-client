package dev.koth.mixin;

import dev.koth.combat.Port;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pvp PlayerEntityMixin: TickEvent28. */
@Mixin(PlayerEntity.class)
public class PlayerEntityMixin {
    @Inject(method = "resetTicksSince", at = @At("HEAD"), cancellable = true)
    private void kothPort$reset(CallbackInfo ci) { if (Port.resetCooldown()) ci.cancel(); }
}
