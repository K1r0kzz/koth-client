package dev.koth.visuals.mixin;

import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.module.impl.cosmetics.cape.CapeRuntime;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerEntityRenderer.class})
public abstract class PlayerEntityRendererCapeMixin {
   @Inject(
      method = {"updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void kothv$cape(PlayerLikeEntity playerLikeEntity, PlayerEntityRenderState playerEntityRenderState, float tickDelta, CallbackInfo info) {
      if (playerLikeEntity == MinecraftClient.getInstance().player && ModuleManager.CAPE.enabled()) {
         SkinTextures dress = CapeRuntime.dress(playerEntityRenderState.skinTextures);
         if (dress != playerEntityRenderState.skinTextures) {
            playerEntityRenderState.skinTextures = dress;
            playerEntityRenderState.capeVisible = true;
            CapeRuntime.chest(playerEntityRenderState.equippedChestStack);
         }
      }
   }
}
