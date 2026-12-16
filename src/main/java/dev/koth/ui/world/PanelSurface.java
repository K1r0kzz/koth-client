package dev.koth.ui.world;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.GlTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * The picture on a world panel. It keeps a full mipmap chain and is sampled trilinearly with anisotropic filtering,
 * so text stays sharp when you look at the panel from the side and does not shimmer from a few blocks away.
 */
final class PanelSurface {
    /** Premultiplied alpha (a GUI drawn into a clear target is premultiplied), always drawn over the world. */
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
        .withLocation("kothclient/pipeline/world_panel")
        .withCull(false)
        .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
        .withDepthWrite(false)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .build();
    private static GpuSampler sampler;
    /** Plain colour shapes on panels (the grab bar), also always over the world. */
    private static final RenderPipeline SHAPE_PIPELINE = RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
        .withLocation("kothclient/pipeline/world_panel_shape")
        .withCull(false)
        .withDepthWrite(false)
        .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
        .build();
    static final RenderLayer SHAPES = RenderLayer.of("kothclient:world_panel_shape", RenderSetup.builder(SHAPE_PIPELINE).translucent().build());

    final Identifier id;
    private final Holder holder = new Holder();
    private RenderLayer layer;
    private boolean registered;
    /** A texture this surface made for uploads (null while it shows someone else's, such as a framebuffer's). */
    private GpuTexture owned;
    private GpuTextureView ownedView;

    PanelSurface(String path) {
        id = Identifier.of("kothclient", path);
    }

    /** Levels for a full chain down to 1 x 1. */
    static int mipLevels(int width, int height) {
        return 32 - Integer.numberOfLeadingZeros(Math.max(1, Math.max(width, height)));
    }

    /** Trilinear, up to 16x anisotropic, clamped at the edges. */
    static GpuSampler sampler() {
        if (sampler == null) {
            var device = RenderSystem.getDevice();
            int anisotropy = Math.clamp(device.getMaxSupportedAnisotropy(), 1, 16);
            sampler = device.createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR,
                anisotropy, OptionalDouble.empty());
        }
        return sampler;
    }

    /** Rebuilds the smaller levels from level 0 (after the picture changed). */
    static void generateMips(GpuTexture texture) {
        if (texture instanceof GlTexture gl && texture.getMipLevels() > 1 && !texture.isClosed()) {
            GlStateManager._bindTexture(gl.getGlId());
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        }
    }

    /** Shows a texture owned elsewhere (the dashboard's framebuffer). */
    void show(GpuTexture texture, GpuTextureView view) {
        releaseOwned();
        holder.set(texture, view);
        register();
    }

    /** Copies a top-down RGBA picture into level 0 and rebuilds the mipmaps. */
    void upload(ByteBuffer rgba, int width, int height) {
        if (owned == null || owned.isClosed() || owned.getWidth(0) != width || owned.getHeight(0) != height) {
            releaseOwned();
            var device = RenderSystem.getDevice();
            owned = device.createTexture(() -> "KOTH world panel " + id.getPath(),
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                TextureFormat.RGBA8, width, height, 1, mipLevels(width, height));
            ownedView = device.createTextureView(owned);
            holder.set(owned, ownedView);
            register();
        }
        RenderSystem.getDevice().createCommandEncoder()
            .writeToTexture(owned, rgba, NativeImage.Format.RGBA, 0, 0, 0, 0, width, height);
        generateMips(owned);
    }

    boolean ready() {
        return registered && holder.view() != null;
    }

    private void register() {
        if (!registered) {
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, holder);
            registered = true;
        }
    }

    RenderLayer layer() {
        if (layer == null) {
            layer = RenderLayer.of(id.toString(), RenderSetup.builder(PIPELINE)
                .texture("Sampler0", id, PanelSurface::sampler)
                .translucent()
                .build());
        }
        return layer;
    }

    /** One quad: centre, half extents along right and up (already scaled), the v of the picture's top row. */
    static void quad(VertexConsumer buffer, MatrixStack.Entry entry, Vec3d center, Vec3d halfRight, Vec3d halfUp,
                     float topV, int alpha) {
        float bottomV = 1 - topV;
        corner(buffer, entry, center.subtract(halfRight).add(halfUp), 0, topV, alpha);
        corner(buffer, entry, center.subtract(halfRight).subtract(halfUp), 0, bottomV, alpha);
        corner(buffer, entry, center.add(halfRight).subtract(halfUp), 1, bottomV, alpha);
        corner(buffer, entry, center.add(halfRight).add(halfUp), 1, topV, alpha);
    }

    private static void corner(VertexConsumer buffer, MatrixStack.Entry entry, Vec3d at, float u, float v, int alpha) {
        // Premultiplied blending: fading multiplies every channel.
        buffer.vertex(entry, (float)at.x, (float)at.y, (float)at.z).texture(u, v).color(alpha, alpha, alpha, alpha);
    }

    private void releaseOwned() {
        if (ownedView != null) ownedView.close();
        if (owned != null) owned.close();
        ownedView = null;
        owned = null;
    }

    /** The registered texture: points at the current colour texture, never closes it (its owner does). */
    private static final class Holder extends AbstractTexture {
        void set(GpuTexture texture, GpuTextureView view) {
            glTexture = texture;
            glTextureView = view;
            sampler = PanelSurface.sampler();
        }

        GpuTextureView view() {
            return glTextureView;
        }

        @Override
        public void close() {
            glTexture = null;
            glTextureView = null;
        }
    }
}
