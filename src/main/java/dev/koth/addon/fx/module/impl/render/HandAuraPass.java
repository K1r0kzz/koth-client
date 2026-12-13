package dev.koth.addon.fx.module.impl.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import java.nio.ByteBuffer;
import java.util.OptionalInt;
import java.util.function.Supplier;
import dev.koth.addon.fx.util.ShaderOverlay;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Environment(EnvType.CLIENT)
final class HandAuraPass {
   private static final Logger LOGGER = LoggerFactory.getLogger("KothVisuals");
   private static final RenderPipeline PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothfx", "pipeline/hand_aura"))
      .withVertexShader(Identifier.of("kothfx", "core/screenquad"))
      .withFragmentShader(Identifier.of("kothfx", "core/hand_aura"))
      .withSampler("CaptureSampler")
      .withSampler("HaloSampler")
      .withUniform("HandAuraConfig", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withColorWrite(true, false)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final Supplier<String> PASS_LABEL = () -> "KothVisuals hand aura";
   private static final Supplier<String> CONFIG_LABEL = () -> "KothVisuals hand aura config";
   private static final int CONFIG_SIZE = 64;
   private static SimpleFramebuffer hand;
   private static AuraBlur blur;
   private static GpuBuffer config;
   private static GpuBufferSlice configSlice;
   private static ByteBuffer configData;
   private static boolean capturing;
   private static boolean invalidShaderLogged;
   private static boolean runtimeFailed;

   private HandAuraPass() {
   }

   static boolean begin() {
      if (runtimeFailed || !dev.koth.addon.fx.util.RenderBackend.isOpenGl()) {
         return false;
      }
      if (!capturing && RenderSystem.outputColorTextureOverride == null && RenderSystem.outputDepthTextureOverride == null) {
         try {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null) {
               return false;
            }
            Framebuffer main = mc.getFramebuffer();
            if (main == null
               || mc.world == null
               || mc.gameRenderer == null
               || mc.gameRenderer.isRenderingPanorama()
               || main.getColorAttachment() == null
               || main.getColorAttachmentView() == null
               || main.textureWidth <= 0
               || main.textureHeight <= 0
               || ShaderOverlay.shaderPackInUse()) {
               return false;
            }

            GpuDevice device = RenderSystem.getDevice();
            if (device == null || !shaderReady(device)) {
               return false;
            }

            if (hand == null || blur == null || config == null || config.isClosed() || configSlice == null || configData == null) {
               release();
               allocate(main.textureWidth, main.textureHeight);
            } else if (hand.textureWidth != main.textureWidth || hand.textureHeight != main.textureHeight) {
               hand.resize(main.textureWidth, main.textureHeight);
            }

            if (hand == null || hand.getColorAttachment() == null || hand.getDepthAttachment() == null || hand.getColorAttachmentView() == null || hand.getDepthAttachmentView() == null) {
               return false;
            }

            device.createCommandEncoder().clearColorAndDepthTextures(hand.getColorAttachment(), 0, hand.getDepthAttachment(), 1.0);
            RenderSystem.outputColorTextureOverride = hand.getColorAttachmentView();
            RenderSystem.outputDepthTextureOverride = hand.getDepthAttachmentView();
            capturing = true;
            return true;
         } catch (Throwable t) {
            RenderSystem.outputColorTextureOverride = null;
            RenderSystem.outputDepthTextureOverride = null;
            capturing = false;
            if (!invalidShaderLogged) {
               invalidShaderLogged = true;
               LOGGER.warn("Hand Aura begin pass failed safely; drawing normal hand: {}", t.toString());
            }
            return false;
         }
      } else {
         return false;
      }
   }

   static boolean end() {
      if (!capturing) {
         return false;
      }

      capturing = false;
      RenderSystem.outputColorTextureOverride = null;
      RenderSystem.outputDepthTextureOverride = null;
      return true;
   }

   static void compose(int tintArgb, float aura, float reachPx, float rim, float rimPx, int sheenArgb, float sheen, float phase,
                       float galaxy, float stars, float seconds, float bloom) {
      if (runtimeFailed || !dev.koth.addon.fx.util.RenderBackend.isOpenGl()) {
         return;
      }
      if (hand == null || blur == null || config == null || config.isClosed() || configSlice == null || configData == null) {
         return;
      }
      try {
         MinecraftClient mc = MinecraftClient.getInstance();
         if (mc == null) {
            return;
         }
         Framebuffer main = mc.getFramebuffer();
         if (main == null || main.getColorAttachmentView() == null || hand.getColorAttachmentView() == null) {
            return;
         }
         CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
         GpuTextureView halo = aura > 0.0F ? blur.spread(encoder, hand.getColorAttachmentView(), hand.textureWidth, hand.textureHeight, reachPx) : hand.getColorAttachmentView();
         if (halo == null) {
            halo = hand.getColorAttachmentView();
         }
         configData.clear();
         putColor(0, tintArgb, aura);
         putColor(16, sheenArgb, sheen);
         configData.putFloat(32, rim);
         configData.putFloat(36, rimPx);
         configData.putFloat(40, phase);
         configData.putFloat(44, 0.0F);
         configData.putFloat(48, galaxy);
         configData.putFloat(52, stars);
         configData.putFloat(56, seconds);
         configData.putFloat(60, bloom);
         configData.position(0);
         configData.limit(CONFIG_SIZE);
         encoder.writeToBuffer(configSlice, configData);
         try (RenderPass pass = encoder.createRenderPass(PASS_LABEL, main.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("HandAuraConfig", configSlice);
            pass.bindTexture("CaptureSampler", hand.getColorAttachmentView(), RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.bindTexture("HaloSampler", halo, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.draw(0, 3);
         }
      } catch (Throwable t) {
         runtimeFailed = true;
         LOGGER.warn("Hand Aura compose failed safely; falling back to vanilla hand rendering: {}", t.toString());
         try {
            release();
         } catch (Throwable ignored) {
         }
      }
   }

   private static void putColor(int offset, int argb, float weight) {
      configData.putFloat(offset, (argb >> 16 & 0xFF) / 255.0F);
      configData.putFloat(offset + 4, (argb >> 8 & 0xFF) / 255.0F);
      configData.putFloat(offset + 8, (argb & 0xFF) / 255.0F);
      configData.putFloat(offset + 12, weight);
   }

   private static boolean shaderReady(GpuDevice device) {
      try {
         if (device.precompilePipeline(PIPELINE).isValid() && AuraBlur.compiled(device)) {
            invalidShaderLogged = false;
            return true;
         }
      } catch (Throwable t) {
         if (!invalidShaderLogged) {
            invalidShaderLogged = true;
            LOGGER.warn("Hand Aura shader precompile failed safely: {}", t.toString());
         }
         return false;
      }

      if (!invalidShaderLogged) {
         invalidShaderLogged = true;
         LOGGER.warn("Hand Aura shaders did not compile; the hand is drawn as usual");
      }

      return false;
   }

   private static void allocate(int width, int height) {
      hand = new SimpleFramebuffer("KothVisuals hand aura", width, height, true);
      blur = new AuraBlur("KothVisuals hand aura");
      config = RenderSystem.getDevice().createBuffer(CONFIG_LABEL, 136, CONFIG_SIZE);
      configSlice = config.slice();
      configData = BufferUtils.createByteBuffer(CONFIG_SIZE);
   }

   static void resetFailure() {
      runtimeFailed = false;
      invalidShaderLogged = false;
   }

   static void release() {
      if (capturing) {
         end();
      }

      if (hand != null) {
         try { hand.delete(); } catch (Throwable ignored) {}
         hand = null;
      }

      if (blur != null) {
         try { blur.release(); } catch (Throwable ignored) {}
         blur = null;
      }

      if (config != null) {
         try { config.close(); } catch (Throwable ignored) {}
         config = null;
      }

      configSlice = null;
      configData = null;
   }
}
