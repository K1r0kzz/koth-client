package dev.koth.mixin;

import dev.koth.combat.Port;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pvp MinecraftClientMixin3: TickEvent4 / TickEvent19 / TickEvent5 / TickEvent7 / TickEvent10. */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void kothPort$tickHead(CallbackInfo ci) { Port.tickHead(); }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;tick(Z)V", shift = At.Shift.AFTER))
    private void kothPort$tick(CallbackInfo ci) { Port.tick(); }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void kothPort$use(CallbackInfo ci) { if (Port.useKey()) ci.cancel(); }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void kothPort$attack(CallbackInfoReturnable<Boolean> cir) { if (Port.attackKey()) cir.setReturnValue(false); }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void kothPort$breaking(boolean breaking, CallbackInfo ci) { if (Port.blockBreaking()) ci.cancel(); }
}
