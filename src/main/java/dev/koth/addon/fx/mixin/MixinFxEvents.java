package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.KothFxVisuals;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client tick for the ported KothVisuals visuals (KothVisuals MixinMinecraft: TickEvent pre/post). */
@Mixin(value = MinecraftClient.class)
abstract class MixinFxEvents {
   @Inject(method = "tick", at = @At("HEAD"))
   private void kothFx$tickHead(CallbackInfo ci) { KothFxVisuals.tickHead(); dev.koth.addon.fx.KothPortedVisuals.tick(); }

   @Inject(method = "tick", at = @At("RETURN"))
   private void kothFx$tickPost(CallbackInfo ci) { KothFxVisuals.tickPost(); }
}
