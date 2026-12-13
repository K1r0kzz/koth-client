package dev.koth.addon.fx.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(value = PlayerEntityModel.class)
public interface AccessorHandPlayerModel {
   @Accessor(value = "thinArms")
   boolean kothfx$handSlim();
}
