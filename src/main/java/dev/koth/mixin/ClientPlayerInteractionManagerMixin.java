package dev.koth.mixin;

import dev.koth.combat.Hotbar;
import dev.koth.combat.Port;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pvp ClientPlayerInteractionManagerMixin: EntityEvent, plus the hotbar guard (a module that lost the hotbar cannot act). */
@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
    private void kothPort$attack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (Hotbar.blocked()) { ci.cancel(); return; }
        var self = MinecraftClient.getInstance().player;
        if (self != null && player.equals(self) && Port.attackEntity(target)) ci.cancel();
    }

    @Inject(method = "attackEntity", at = @At("TAIL"))
    private void kothPort$postAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        var self = MinecraftClient.getInstance().player;
        if (self != null && player.equals(self)) Port.postAttackEntity(target);
    }

    @Inject(method = "interactItem", at = @At("HEAD"), cancellable = true)
    private void kothPort$useGuard(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (Hotbar.blocked()) cir.setReturnValue(ActionResult.FAIL);
    }

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void kothPort$placeGuard(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
        if (Hotbar.blocked()) cir.setReturnValue(ActionResult.FAIL);
    }
}
