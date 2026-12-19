package dev.koth.mixin;

import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.gl.Framebuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Streamproof points the main framebuffer at the public frame while that frame is drawn. */
@Mixin(Framebuffer.class)
public interface StreamproofFramebufferAccessor {
    @Accessor("colorAttachment")
    void koth$setColorAttachment(GpuTexture texture);

    @Accessor("colorAttachmentView")
    void koth$setColorAttachmentView(GpuTextureView view);
}
