package dev.koth.addon.fx.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.item.ItemRenderState.LayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(value = ItemRenderState.class)
public interface AccessorHandItemRenderState {
   @Accessor(value = "layers")
   LayerRenderState[] kothfx$handLayers();

   @Accessor(value = "layerCount")
   int kothfx$handLayerCount();
}
