package dev.koth.visuals.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.koth.visuals.render.SpriteContentsAccess;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.texture.SpriteContents.Animator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({SpriteContents.class})
public abstract class SpriteContentsAnimationMixin implements SpriteContentsAccess {
   @Shadow
   NativeImage[] mipmapLevelsImages;
   @Unique
   private Animator kothv$animation;

   @Inject(
      method = {"createAnimator(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;I)Lnet/minecraft/client/texture/SpriteContents$Animator;"},
      at = {@At("RETURN")}
   )
   private void kothv$rememberAnimation(GpuBufferSlice gpuBufferSlice, int mipLevelSize, CallbackInfoReturnable<Animator> cir) {
      this.kothv$animation = cir.getReturnValue();
   }

   @Override
   public NativeImage[] kothv$images() {
      return this.mipmapLevelsImages;
   }

   @Override
   public Animator kothv$animation() {
      return this.kothv$animation;
   }
}
