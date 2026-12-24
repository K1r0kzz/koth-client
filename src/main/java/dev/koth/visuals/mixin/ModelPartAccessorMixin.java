package dev.koth.visuals.mixin;

import java.util.List;
import java.util.Map;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPart.Cuboid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ModelPart.class})
public interface ModelPartAccessorMixin {
   @Accessor("cuboids")
   List<Cuboid> kothv$cubes();

   @Accessor("children")
   Map<String, ModelPart> kothv$children();
}
