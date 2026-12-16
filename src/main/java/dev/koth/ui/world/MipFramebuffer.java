package dev.koth.ui.world;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.gl.Framebuffer;

/**
 * A render target whose colour texture has a full mipmap chain: the GUI draws into level 0 (through
 * {@link #getColorAttachmentView()}), the world samples every level (through {@link #sampledView()}).
 */
final class MipFramebuffer extends Framebuffer {
    private static final int USAGE = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC
        | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
    private GpuTextureView sampledView;

    MipFramebuffer(String name, int width, int height) {
        super(name, true);
        resize(width, height);
    }

    @Override
    public void initFbo(int width, int height) {
        RenderSystem.assertOnRenderThread();
        var device = RenderSystem.getDevice();
        textureWidth = width;
        textureHeight = height;
        depthAttachment = device.createTexture(() -> name + " / Depth", USAGE, TextureFormat.DEPTH32, width, height, 1, 1);
        depthAttachmentView = device.createTextureView(depthAttachment);
        colorAttachment = device.createTexture(() -> name + " / Color", USAGE, TextureFormat.RGBA8, width, height, 1,
            PanelSurface.mipLevels(width, height));
        colorAttachmentView = device.createTextureView(colorAttachment, 0, 1);
        sampledView = device.createTextureView(colorAttachment);
    }

    GpuTextureView sampledView() {
        return sampledView;
    }

    @Override
    public void delete() {
        if (sampledView != null) sampledView.close();
        sampledView = null;
        super.delete();
    }
}
