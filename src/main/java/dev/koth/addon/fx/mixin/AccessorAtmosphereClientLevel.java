package dev.koth.addon.fx.mixin;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Environment(EnvType.CLIENT)
@Mixin(value = ClientWorld.class)
public interface AccessorAtmosphereClientLevel {
   @Accessor(value = "lightningTicksLeft")
   int kothfx$atmosphereSkyFlash();
}
