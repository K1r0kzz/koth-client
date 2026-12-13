package dev.koth.mixin;

import dev.koth.FxVisuals;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** KothVisuals ClientPlayerInteractionManagerMixin: AttackEntityEvent for the local player (ported visuals never cancel). */
@Mixin(ClientPlayerInteractionManager.class)
public class FxAttackMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void kothFx$attack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (player == MinecraftClient.getInstance().player) FxVisuals.attack(target);
    }
}
