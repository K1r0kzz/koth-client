package dev.koth.visuals.mixin;

import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({LightmapTextureManager.class})
public interface LightmapTextureManagerMixin {
   @Accessor("dirty")
   void kothv$streamRefresh(boolean refresh);
}
