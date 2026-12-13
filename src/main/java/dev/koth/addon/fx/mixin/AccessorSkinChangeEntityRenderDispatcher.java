package dev.koth.addon.fx.mixin;

import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.entity.player.PlayerSkinType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(value = EntityRenderManager.class)
public interface AccessorSkinChangeEntityRenderDispatcher {
   @Accessor(value = "playerRenderers")
   Map<PlayerSkinType, PlayerEntityRenderer<AbstractClientPlayerEntity>> kothfx$skinChangePlayerRenderers();
}
