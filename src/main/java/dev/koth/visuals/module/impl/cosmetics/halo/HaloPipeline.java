package dev.koth.visuals.module.impl.cosmetics.halo;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class HaloPipeline {
   private static final RenderPipeline WORLD = pipeline("halo", false);
   private static final RenderPipeline PREVIEW = pipeline("halo_preview", true);
   @Nullable
   private static GpuBuffer worldUniforms;
   @Nullable
   private static GpuBuffer previewUniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static String lastError;
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;
   private final Projector screen = new Projector();

   private static RenderPipeline pipeline(String text, boolean shouldWithShaderDefine) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + text))
         .withVertexShader(KothBase.id("core/halo"))
         .withFragmentShader(KothBase.id("core/halo"))
         .withUniform("KothHalo", UniformType.UNIFORM_BUFFER)
         .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);
      if (shouldWithShaderDefine) {
         withVertexFormat.withShaderDefine("HALO_PREVIEW");
      } else {
         withVertexFormat.withUniform("Fog", UniformType.UNIFORM_BUFFER).withSampler("DepthSampler");
      }

      return withVertexFormat.build();
   }

   private static boolean ready(boolean preview) {
      return RenderSystem.getDevice().precompilePipeline(preview ? PREVIEW : WORLD).isValid();
   }

   private static ByteBuffer staging() {
      if (staging == null) {
         staging = MemoryUtil.memAlloc(15984);
      }

      return staging.clear();
   }

   void drawWorld(StrokeMesh mesh, Projector.View view, GpuBufferSlice fog) {
      MinecraftClient client = MinecraftClient.getInstance();
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
      GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
      if (colorAttachmentView != null && depthAttachmentView != null && ready(false)) {
         view.width = framebuffer.textureWidth;
         view.height = framebuffer.textureHeight;
         view.depth = true;
         if (this.screen.project(mesh, view)) {
            try {
               if (worldUniforms == null) {
                  worldUniforms = RenderSystem.getDevice().createBuffer(() -> "KOTH halo", 136, 15984L);
               }

               ByteBuffer pack = this.screen.pack(view, staging());
               CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
               commandEncoder.writeToBuffer(worldUniforms.slice(0L, pack.remaining()), pack);
               GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

               try {
                  RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH halo", colorAttachmentView, OptionalInt.empty());

                  try {
                     renderPass.setPipeline(WORLD);
                     RenderSystem.bindDefaultUniforms(renderPass);
                     renderPass.setUniform("Fog", fog);
                     renderPass.setUniform("KothHalo", worldUniforms);
                     renderPass.bindTexture("DepthSampler", depthAttachmentView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                     renderPass.draw(0, 6);
                  } catch (Throwable error) {
                     if (renderPass != null) {
                        try {
                           renderPass.close();
                        } catch (Throwable drawWorldError) {
                           error.addSuppressed(drawWorldError);
                        }
                     }

                     throw error;
                  }

                  if (renderPass != null) {
                     renderPass.close();
                  }
               } finally {
                  if (gpuQuery != null) {
                     commandEncoder.timerQueryEnd(gpuQuery);
                     pendingQuery = gpuQuery;
                  }
               }

               lastError = null;
            } catch (RuntimeException exception) {
               report(exception);
            }
         }
      }
   }

   void drawPreview(StrokeMesh mesh, Projector.View view, SimpleFramebuffer simpleFramebuffer) {
      GpuTextureView colorAttachmentView = simpleFramebuffer.getColorAttachmentView();
      if (colorAttachmentView != null && ready(true)) {
         view.width = simpleFramebuffer.textureWidth;
         view.height = simpleFramebuffer.textureHeight;
         view.depth = false;

         try {
            if (previewUniforms == null) {
               previewUniforms = RenderSystem.getDevice().createBuffer(() -> "KOTH halo preview", 136, 15984L);
            }

            boolean project = this.screen.project(mesh, view);
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            if (project) {
               ByteBuffer pack = this.screen.pack(view, staging());
               commandEncoder.writeToBuffer(previewUniforms.slice(0L, pack.remaining()), pack);
            }

            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH halo preview", colorAttachmentView, OptionalInt.of(0));

            try {
               if (project) {
                  renderPass.setPipeline(PREVIEW);
                  renderPass.setUniform("KothHalo", previewUniforms);
                  renderPass.draw(0, 6);
               }
            } catch (Throwable error) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable drawPreviewError) {
                     error.addSuppressed(drawPreviewError);
                  }
               }

               throw error;
            }

            if (renderPass != null) {
               renderPass.close();
            }

            lastError = null;
         } catch (RuntimeException exception) {
            report(exception);
         }
      }
   }

   String stats() {
      return this.screen.stats();
   }

   private static void report(RuntimeException exception) {
      String exceptionText = exception.toString();
      if (!exceptionText.equals(lastError)) {
         lastError = exceptionText;
         KothBase.LOGGER.error("KOTH halo could not render", exception);
      }
   }

   static void timing(boolean belowLength) {
      timing = belowLength;
      timingMillis = 0.0;
      timingFrames = 0;
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder commandEncoder) {
      if (pendingQuery != null) {
         OptionalLong optionalLong = pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingMillis = timingMillis + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 240) {
            KothBase.LOGGER.info("KOTH halo: {} ms GPU per frame", String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames));
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }
}
