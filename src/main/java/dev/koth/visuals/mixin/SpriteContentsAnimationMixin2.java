package dev.koth.visuals.mixin;

import com.mojang.blaze3d.textures.GpuTextureView;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.texture.SpriteContents.Animator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({Animator.class})
public interface SpriteContentsAnimationMixin2 {
   @Accessor("textureViewsByFrame")
   Int2ObjectMap<GpuTextureView> kothv$frames();
}
