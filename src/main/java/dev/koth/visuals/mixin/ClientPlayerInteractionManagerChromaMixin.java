package dev.koth.visuals.mixin;

import dev.koth.visuals.render.chroma.ChromaEngine;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPlayerInteractionManager.class})
public abstract class ClientPlayerInteractionManagerChromaMixin {
   @Inject(
      method = {"attackEntity(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;)V"},
      at = {@At("HEAD")}
   )
   private void kothv$chromaAttack(PlayerEntity playerEntity, Entity entity, CallbackInfo info) {
      ChromaEngine.onAttack(playerEntity, entity);
   }
}
