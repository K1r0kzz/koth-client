package dev.koth.visuals.mixin;

import java.util.List;
import net.minecraft.client.render.fog.FogModifier;
import net.minecraft.client.render.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({FogRenderer.class})
public interface BackgroundRendererMixin {
   @Accessor("FOG_MODIFIERS")
   static List<FogModifier> kothv$streamEnvironments() {
      throw new AssertionError();
   }
}
