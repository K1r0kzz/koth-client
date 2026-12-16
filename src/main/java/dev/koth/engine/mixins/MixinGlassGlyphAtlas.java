package dev.koth.engine.mixins;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import java.util.function.Supplier;
import net.minecraft.client.font.GlyphAtlasTexture;
import net.minecraft.client.font.TextRenderLayerSet;
import net.minecraft.client.texture.AbstractTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GlyphAtlasTexture.class})
public abstract class MixinGlassGlyphAtlas extends AbstractTexture {
   @Inject(
      method = {"<init>"},
      at = {@At("RETURN")}
   )
   private void koth$filterInter(Supplier<String> textureName, TextRenderLayerSet layers, boolean hasColor, CallbackInfo ci) {
      if (!hasColor) {
         String id = textureName.get();
         if (id.startsWith("kothengine:glass/")
            || id.startsWith("kothengine:glass_medium/")
            || id.startsWith("kothengine:glass_heading/")
            || id.startsWith("kothengine:glass_title/")) {
            this.sampler = RenderSystem.getSamplerCache().getRepeated(FilterMode.LINEAR);
         }
      }
   }
}
