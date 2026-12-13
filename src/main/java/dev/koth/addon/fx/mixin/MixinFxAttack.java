package dev.koth.addon.fx.mixin;

import dev.koth.addon.fx.event.impl.PlayerAttackEntityEvent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The local player attacking an entity (KothVisuals MixinPlayer), for Hit Particles. */
@Mixin(value = PlayerEntity.class)
abstract class MixinFxAttack {
   @Inject(method = "attack", at = @At("HEAD"))
   private void kothFx$attack(Entity target, CallbackInfo ci) {
      if ((Object)this == MinecraftClient.getInstance().player) PlayerAttackEntityEvent.dispatch(target);
   }
}
