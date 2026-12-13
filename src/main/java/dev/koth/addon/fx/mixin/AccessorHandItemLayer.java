package dev.koth.addon.fx.mixin;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.item.ItemRenderState.LayerRenderState;
import net.minecraft.client.render.model.json.Transformation;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(value = LayerRenderState.class)
public interface AccessorHandItemLayer {
   @Accessor(value = "transform")
   Transformation kothfx$handTransform();

   @Accessor(value = "vertices")
   Supplier<Vector3fc[]> kothfx$handExtents();
}
