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
import net.minecraft.client.gl.GpuSampler;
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
      .withSampler("TrailSampler")
      .withUniform("HandAuraConfig", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withColorWrite(true, false)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline FIELD_PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothfx", "pipeline/hand_aura_field"))
      .withVertexShader(Identifier.of("kothfx", "core/screenquad"))
      .withFragmentShader(Identifier.of("kothfx", "core/hand_aura_field"))
      .withSampler("CaptureSampler")
      .withSampler("HaloSampler")
      .withSampler("TrailSampler")
      .withUniform("HandAuraConfig", UniformType.UNIFORM_BUFFER)
      .withoutBlend()
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final Supplier<String> PASS_LABEL = () -> "KothVisuals hand aura";
   private static final Supplier<String> FIELD_LABEL = () -> "KothVisuals hand aura field";
   private static final Supplier<String> CONFIG_LABEL = () -> "KothVisuals hand aura config";
   private static final int CONFIG_SIZE = 80;
   /** The blur reaches further than the visible glow, whose last part is too faint to see. */
   private static final float BLUR_REACH = 2.2F;
   /** After this long without a frame the remembered flames belong to another moment. */
   private static final float FORGET_SECONDS = 0.25F;
   private static SimpleFramebuffer hand;
   /** The flames of the last frame and the ones being drawn; they swap places every frame. */
   private static SimpleFramebuffer field;
   private static SimpleFramebuffer nextField;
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

   /** One frame's values, in the order of the shaders' HandAuraConfig block. */
   record Look(int color, int pale, float intensity, float thickness, float velocityX, float velocityY, float energy, float clock,
               float trail, float speed, float frameTime, boolean copy, boolean glow, boolean smoke, boolean inner) {
      /** Just the hand, for the frame in which the module goes off. */
      static final Look PLAIN = new Look(0, 0, 0, 2, 0, 0, 0, 0, 0, 1, 1, false, false, false, false);
   }

   static void compose(Look look) {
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
         GpuTextureView halo = blur.spread(encoder, hand.getColorAttachmentView(), hand.textureWidth, hand.textureHeight, look.thickness() * BLUR_REACH);
         if (halo == null) {
            halo = hand.getColorAttachmentView();
         }
         prepareField(encoder, look.frameTime() > FORGET_SECONDS);
         configData.clear();
         putColor(look.color(), look.intensity());
         putColor(look.pale(), look.thickness());
         put(look.velocityX(), look.velocityY(), look.energy(), look.clock());
         put(look.trail(), look.speed(), look.frameTime(), look.copy() ? 1.0F : 0.0F);
         put(look.glow() ? 1.0F : 0.0F, look.smoke() ? 1.0F : 0.0F, look.inner() ? 1.0F : 0.0F, 0.0F);
         configData.flip();
         encoder.writeToBuffer(configSlice, configData);
         GpuSampler linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         try (RenderPass pass = encoder.createRenderPass(FIELD_LABEL, nextField.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(FIELD_PIPELINE);
            pass.setUniform("HandAuraConfig", configSlice);
            pass.bindTexture("CaptureSampler", hand.getColorAttachmentView(), linear);
            pass.bindTexture("HaloSampler", halo, linear);
            pass.bindTexture("TrailSampler", field.getColorAttachmentView(), linear);
            pass.draw(0, 3);
         }
         SimpleFramebuffer drawn = nextField;
         nextField = field;
         field = drawn;
         try (RenderPass pass = encoder.createRenderPass(PASS_LABEL, main.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("HandAuraConfig", configSlice);
            pass.bindTexture("CaptureSampler", hand.getColorAttachmentView(), linear);
            pass.bindTexture("HaloSampler", halo, linear);
            pass.bindTexture("TrailSampler", field.getColorAttachmentView(), linear);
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

   private static void prepareField(CommandEncoder encoder, boolean forget) {
      int width = (hand.textureWidth + 1) / 2, height = (hand.textureHeight + 1) / 2;
      if (field == null || nextField == null) {
         field = new SimpleFramebuffer("KothVisuals hand aura field", width, height, false);
         nextField = new SimpleFramebuffer("KothVisuals hand aura field", width, height, false);
         forget = true;
      } else if (field.textureWidth != width || field.textureHeight != height) {
         field.resize(width, height);
         nextField.resize(width, height);
         forget = true;
      }
      if (forget) {
         encoder.clearColorTexture(field.getColorAttachment(), 0);
      }
   }

   private static void putColor(int argb, float weight) {
      put((argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, weight);
   }

   private static void put(float x, float y, float z, float w) {
      configData.putFloat(x).putFloat(y).putFloat(z).putFloat(w);
   }

   private static boolean shaderReady(GpuDevice device) {
      try {
         if (device.precompilePipeline(PIPELINE).isValid() && device.precompilePipeline(FIELD_PIPELINE).isValid() && AuraBlur.compiled(device)) {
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

      for (SimpleFramebuffer buffer : new SimpleFramebuffer[]{field, nextField}) {
         if (buffer != null) {
            try { buffer.delete(); } catch (Throwable ignored) {}
         }
      }
      field = null;
      nextField = null;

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
