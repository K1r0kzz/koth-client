package dev.koth.visuals.packages.client.bokeh;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.player.hand.HandMaskRenderer;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Locale;
import java.util.OptionalInt;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

final class BokehRenderer {
   private static final int UBO_SIZE = 176;
   private static final RenderPipeline PREP = fullScreen(
      "bokeh_prep",
      "core/bokeh_prep",
      null,
      false,
      "SceneSampler",
      "DepthSampler"
   );
   private static final RenderPipeline PREP_MASKED = fullScreen(
      "bokeh_prep_masked",
      "core/bokeh_prep",
      null,
      true,
      "SceneSampler",
      "DepthSampler"
   );
   private static final RenderPipeline HALF = fullScreen(
      "bokeh_half",
      "core/bokeh_tiles",
      "HALF",
      false,
      "PrepSampler"
   );
   private static final RenderPipeline TILES = fullScreen(
      "bokeh_tiles",
      "core/bokeh_tiles",
      null,
      false,
      "PrepSampler"
   );
   private static final RenderPipeline DILATE = fullScreen(
      "bokeh_dilate",
      "core/bokeh_tiles",
      "DILATE",
      false,
      "TileSampler"
   );
   private static final RenderPipeline GATHER = fullScreen(
      "bokeh_gather",
      "core/bokeh_gather",
      null,
      false,
      "PrepSampler",
      "HalfSampler",
      "TileSampler"
   );
   private static final RenderPipeline SPOTS = fullScreen(
      "bokeh_spots",
      "core/bokeh_spots",
      null,
      false,
      "SceneSampler",
      "PrepSampler",
      "DepthSampler"
   );
   private static final RenderPipeline SPOTS_MASKED = fullScreen(
      "bokeh_spots_masked",
      "core/bokeh_spots",
      null,
      true,
      "SceneSampler",
      "PrepSampler",
      "DepthSampler"
   );
   private static final RenderPipeline COMPOSITE = fullScreen(
      "bokeh",
      "core/bokeh",
      null,
      false,
      "SceneSampler",
      "DepthSampler",
      "PrepSampler",
      "GatherSampler",
      "SpriteSampler"
   );
   private static final RenderPipeline COMPOSITE_MASKED = fullScreen(
      "bokeh_masked",
      "core/bokeh",
      null,
      true,
      "SceneSampler",
      "DepthSampler",
      "PrepSampler",
      "GatherSampler",
      "SpriteSampler"
   );
   private static final RenderPipeline SPRITES = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/bokeh_sprites"))
      .withVertexShader(KothBase.id("core/bokeh_sprites"))
      .withFragmentShader(KothBase.id("core/bokeh_sprites"))
      .withUniform("KothBokeh", UniformType.UNIFORM_BUFFER)
      .withSampler("SpotSampler")
      .withSampler("SceneSampler")
      .withSampler("PrepSampler")
      .withSampler("GatherSampler")
      .withBlend(BlendFunction.ADDITIVE)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static BokehRenderer.BlurTarget scene;
   @Nullable
   private static BokehRenderer.BlurTarget prep;
   @Nullable
   private static BokehRenderer.BlurTarget half;
   @Nullable
   private static BokehRenderer.BlurTarget tiles;
   @Nullable
   private static BokehRenderer.BlurTarget dilated;
   @Nullable
   private static BokehRenderer.BlurTarget gather;
   @Nullable
   private static BokehRenderer.BlurTarget spots;
   @Nullable
   private static BokehRenderer.BlurTarget sprites;
   private static int width;
   private static int height;
   private static int factor;
   private static final String[] PARTS = new String[]{
      "grid",
      "blur",
      "lights",
      "composite"
   };
   private static boolean timing;
   private static final GpuQuery[] pendingQueries = new GpuQuery[PARTS.length];
   private static final double[] timingMillis = new double[PARTS.length];
   private static int timingFrames;
   private static boolean timingFrame;

   private BokehRenderer() {
   }

   private static RenderPipeline fullScreen(String name, String text, @Nullable String define, boolean shouldWithShaderDefine, String... samplers) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/" + name))
         .withVertexShader(KothBase.id("core/bokeh"))
         .withFragmentShader(KothBase.id(text))
         .withUniform("KothBokeh", UniformType.UNIFORM_BUFFER)
         .withoutBlend()
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES);

      for (String sampler : samplers) {
         withVertexFormat.withSampler(sampler);
      }

      if (define != null) {
         withVertexFormat.withShaderDefine(define);
      }

      if (shouldWithShaderDefine) {
         withVertexFormat.withShaderDefine("MASKED").withSampler("HandMaskSampler");
      }

      return withVertexFormat.build();
   }

   static void setTiming(boolean belowLength) {
      timing = belowLength;
      Arrays.fill(timingMillis, 0.0);
      timingFrames = 0;
   }

   static void draw(MinecraftClient client) {
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTexture colorAttachment = framebuffer.getColorAttachment();
      GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
      GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
      if (colorAttachment != null && colorAttachmentView != null && depthAttachmentView != null) {
         GpuDevice device = RenderSystem.getDevice();
         GpuTextureView draw = Bokeh.shaders ? HandMaskRenderer.draw() : null;
         RenderPipeline pipeline = draw != null ? PREP_MASKED : PREP;
         RenderPipeline renderPipeline = draw != null ? SPOTS_MASKED : SPOTS;
         RenderPipeline drawPipeline = draw != null ? COMPOSITE_MASKED : COMPOSITE;

         for (RenderPipeline otherPipeline : new RenderPipeline[]{pipeline, HALF, TILES, DILATE, GATHER, renderPipeline, SPRITES, drawPipeline}) {
            if (!device.precompilePipeline(otherPipeline).isValid()) {
               return;
            }
         }

         int textureWidth = framebuffer.textureWidth;
         int textureHeight = framebuffer.textureHeight;
         ensure(device, textureWidth, textureHeight);
         CommandEncoder commandEncoder = device.createCommandEncoder();
         timingFrame = timing && collectTiming();
         GpuQuery gpuQuery = startPart(commandEncoder, 0);
         commandEncoder.copyTextureToTexture(colorAttachment, scene.texture, 0, 0, 0, 0, 0, textureWidth, textureHeight);
         commandEncoder.writeToBuffer(uniforms.slice(), uniforms(textureWidth, textureHeight));
         GpuSampler sampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
         GpuSampler gpuSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
         RenderPass renderPass = begin(commandEncoder, "prep", prep, pipeline, false);

         try {
            renderPass.bindTexture("SceneSampler", scene.view, sampler);
            renderPass.bindTexture("DepthSampler", depthAttachmentView, sampler);
            if (draw != null) {
               renderPass.bindTexture("HandMaskSampler", draw, sampler);
            }

            renderPass.draw(0, 3);
         } catch (Throwable error) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable drawError) {
                  error.addSuppressed(drawError);
               }
            }

            throw error;
         }

         if (renderPass != null) {
            renderPass.close();
         }

         renderPass = begin(commandEncoder, "half grid", half, HALF, false);

         try {
            renderPass.bindTexture("PrepSampler", prep.view, sampler);
            renderPass.draw(0, 3);
         } catch (Throwable error) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable drawError) {
                  error.addSuppressed(drawError);
               }
            }

            throw error;
         }

         if (renderPass != null) {
            renderPass.close();
         }

         renderPass = begin(commandEncoder, "tiles", tiles, TILES, false);

         try {
            renderPass.bindTexture("PrepSampler", prep.view, sampler);
            renderPass.draw(0, 3);
         } catch (Throwable error) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable drawError) {
                  error.addSuppressed(drawError);
               }
            }

            throw error;
         }

         if (renderPass != null) {
            renderPass.close();
         }

         renderPass = begin(commandEncoder, "reach", dilated, DILATE, false);

         try {
            renderPass.bindTexture("TileSampler", tiles.view, sampler);
            renderPass.draw(0, 3);
         } catch (Throwable error) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable drawError) {
                  error.addSuppressed(drawError);
               }
            }

            throw error;
         }

         if (renderPass != null) {
            renderPass.close();
         }

         gpuQuery = nextPart(commandEncoder, gpuQuery, 1);
         renderPass = begin(commandEncoder, "gather", gather, GATHER, false);

         try {
            renderPass.bindTexture("PrepSampler", prep.view, gpuSampler);
            renderPass.bindTexture("HalfSampler", half.view, gpuSampler);
            renderPass.bindTexture("TileSampler", dilated.view, sampler);
            renderPass.draw(0, 3);
         } catch (Throwable error) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable drawError) {
                  error.addSuppressed(drawError);
               }
            }

            throw error;
         }

         if (renderPass != null) {
            renderPass.close();
         }

         gpuQuery = nextPart(commandEncoder, gpuQuery, 2);
         boolean aboveHighlights = Bokeh.highlights > 0.005F;
         if (aboveHighlights) {
            RenderPass begin = begin(commandEncoder, "lights", spots, renderPipeline, false);

            try {
               begin.bindTexture("SceneSampler", scene.view, sampler);
               begin.bindTexture("PrepSampler", prep.view, gpuSampler);
               begin.bindTexture("DepthSampler", depthAttachmentView, sampler);
               if (draw != null) {
                  begin.bindTexture("HandMaskSampler", draw, sampler);
               }

               begin.draw(0, 3);
            } catch (Throwable error) {
               if (begin != null) {
                  try {
                     begin.close();
                  } catch (Throwable drawError) {
                     error.addSuppressed(drawError);
                  }
               }

               throw error;
            }

            if (begin != null) {
               begin.close();
            }
         }

         RenderPass pass = begin(commandEncoder, "discs", sprites, SPRITES, true);

         try {
            if (aboveHighlights) {
               pass.bindTexture("SpotSampler", spots.view, sampler);
               pass.bindTexture("SceneSampler", scene.view, sampler);
               pass.bindTexture("PrepSampler", prep.view, sampler);
               pass.bindTexture("GatherSampler", gather.view, sampler);
               pass.draw(0, spots.width * spots.height * 6);
            }
         } catch (Throwable error) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable drawError) {
                  error.addSuppressed(drawError);
               }
            }

            throw error;
         }

         if (pass != null) {
            pass.close();
         }

         gpuQuery = nextPart(commandEncoder, gpuQuery, 3);
         pass = commandEncoder.createRenderPass(() -> "KOTH bokeh", colorAttachmentView, OptionalInt.empty());

         try {
            pass.setPipeline(drawPipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("KothBokeh", uniforms);
            pass.bindTexture("SceneSampler", scene.view, sampler);
            pass.bindTexture("DepthSampler", depthAttachmentView, sampler);
            pass.bindTexture("PrepSampler", prep.view, sampler);
            pass.bindTexture("GatherSampler", gather.view, sampler);
            pass.bindTexture("SpriteSampler", sprites.view, gpuSampler);
            if (draw != null) {
               pass.bindTexture("HandMaskSampler", draw, sampler);
            }

            pass.draw(0, 3);
         } catch (Throwable error) {
            if (pass != null) {
               try {
                  pass.close();
               } catch (Throwable drawError) {
                  error.addSuppressed(drawError);
               }
            }

            throw error;
         }

         if (pass != null) {
            pass.close();
         }

         nextPart(commandEncoder, gpuQuery, -1);
      }
   }

   @Nullable
   private static GpuQuery startPart(CommandEncoder commandEncoder, int pendingQueryIndex) {
      if (!timingFrame) {
         return null;
      } else {
         GpuQuery timerQueryBegin = commandEncoder.timerQueryBegin();
         pendingQueries[pendingQueryIndex] = timerQueryBegin;
         return timerQueryBegin;
      }
   }

   @Nullable
   private static GpuQuery nextPart(CommandEncoder commandEncoder, @Nullable GpuQuery gpuQuery, int pendingQueryIndex) {
      if (gpuQuery != null) {
         commandEncoder.timerQueryEnd(gpuQuery);
      }

      return pendingQueryIndex < 0 ? null : startPart(commandEncoder, pendingQueryIndex);
   }

   private static RenderPass begin(CommandEncoder commandEncoder, String name, BokehRenderer.BlurTarget blurTarget, RenderPipeline pipeline, boolean enabled) {
      RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH bokeh " + name, blurTarget.view, enabled ? OptionalInt.of(0) : OptionalInt.empty());
      renderPass.setPipeline(pipeline);
      RenderSystem.bindDefaultUniforms(renderPass);
      renderPass.setUniform("KothBokeh", uniforms);
      return renderPass;
   }

   private static ByteBuffer uniforms(int textureWidth, int textureHeight) {
      float presenceCurve = Bokeh.presenceCurve();
      float maxBlur = BokehMath.maxBlur(textureHeight);
      float dioptre = Bokeh.dioptre;
      float autoScale = BokehMath.autoScale(Bokeh.blur, textureHeight, Bokeh.focal);
      float distanceBlur = BokehMath.distanceBlur(Bokeh.blur, textureHeight) / Math.max(dioptre, 0.001953125F);
      float x = autoScale + (distanceBlur - autoScale) * Bokeh.distanceMode;
      float band = Bokeh.band * 0.5F;
      Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
         .putMat4f(Bokeh.inverse)
         .putVec4(textureWidth, textureHeight, factor, (float)(Bokeh.clock % 3600.0))
         .putVec4(prep.width, prep.height, spots.width, spots.height)
         .putVec4(Bokeh.forward.x, Bokeh.forward.y, Bokeh.forward.z, dioptre)
         .putVec4(x, maxBlur, Bokeh.nearBlur, Bokeh.tilt)
         .putVec4(0.5F, band, 0.1F + band * 0.6F, BokehMath.tiltBlur(Bokeh.blur, textureHeight))
         .putVec4(Bokeh.shapeFrom, Bokeh.shapeTo, Bokeh.shapeFrom == Bokeh.shapeTo ? 0.0F : smooth(Bokeh.shapeMix), Bokeh.swirl)
         .putVec4(Bokeh.highlights, Bokeh.fringe, presenceCurve, Bokeh.debugView);
      return putVec.get();
   }

   private static float smooth(float shapeMix) {
      shapeMix = Math.clamp(shapeMix, 0.0F, 1.0F);
      return shapeMix * shapeMix * (3.0F - 2.0F * shapeMix);
   }

   private static void ensure(GpuDevice device, int textureWidth, int textureHeight) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH bokeh", 136, 176L);
         staging = MemoryUtil.memAlloc(176);
      }

      if (scene == null || width != textureWidth || height != textureHeight) {
         release();
         factor = BokehMath.gridFactor(textureHeight);
         int ensureTextureWidth = (textureWidth + factor - 1) / factor;
         int ensureTextureHeight = (textureHeight + factor - 1) / factor;
         int otherTextureWidth = (ensureTextureWidth + 7) / 8;
         int otherTextureHeight = (ensureTextureHeight + 7) / 8;
         int nextTextureWidth = (ensureTextureWidth + 1) / 2;
         int nextTextureHeight = (ensureTextureHeight + 1) / 2;
         scene = new BokehRenderer.BlurTarget(device, "scene", textureWidth, textureHeight, false);
         prep = new BokehRenderer.BlurTarget(device, "grid", ensureTextureWidth, ensureTextureHeight, true);
         half = new BokehRenderer.BlurTarget(device, "half grid", nextTextureWidth, nextTextureHeight, true);
         tiles = new BokehRenderer.BlurTarget(device, "tiles", otherTextureWidth, otherTextureHeight, true);
         dilated = new BokehRenderer.BlurTarget(device, "reach", otherTextureWidth, otherTextureHeight, true);
         gather = new BokehRenderer.BlurTarget(device, "blur", ensureTextureWidth, ensureTextureHeight, true);
         spots = new BokehRenderer.BlurTarget(device, "lights", nextTextureWidth, nextTextureHeight, true);
         sprites = new BokehRenderer.BlurTarget(device, "discs", ensureTextureWidth, ensureTextureHeight, true);
         width = textureWidth;
         height = textureHeight;
      }
   }

   private static void release() {
      for (BokehRenderer.BlurTarget blurTarget : new BokehRenderer.BlurTarget[]{scene, prep, half, tiles, dilated, gather, spots, sprites}) {
         if (blurTarget != null) {
            blurTarget.close();
         }
      }

      sprites = null;
      spots = null;
      gather = null;
      dilated = null;
      tiles = null;
      half = null;
      prep = null;
      scene = null;
   }

   private static boolean collectTiming() {
      for (GpuQuery pendingQuery : pendingQueries) {
         if (pendingQuery != null && pendingQuery.getValue().isEmpty()) {
            return false;
         }
      }

      boolean shouldAppend = false;

      for (int i = 0; i < PARTS.length; i++) {
         GpuQuery gpuQuery = pendingQueries[i];
         if (gpuQuery != null) {
            timingMillis[i] = timingMillis[i] + gpuQuery.getValue().getAsLong() / 1000000.0;
            gpuQuery.close();
            pendingQueries[i] = null;
            shouldAppend = true;
         }
      }

      if (shouldAppend && ++timingFrames == 240) {
         StringBuilder builder = new StringBuilder();
         double totalTimingMilli = 0.0;

         for (int j = 0; j < PARTS.length; j++) {
            totalTimingMilli += timingMillis[j];
            builder.append(j == 0 ? "" : ", ").append(PARTS[j]).append(' ').append(String.format(Locale.ROOT, "%.3f", timingMillis[j] / timingFrames));
         }

         KothBase.LOGGER
            .info(
               "KOTH bokeh: {} ms GPU per frame at {}x{} (grid 1/{}): {}",
               new Object[]{String.format(Locale.ROOT, "%.3f", totalTimingMilli / timingFrames), width, height, factor, builder}
            );
         Arrays.fill(timingMillis, 0.0);
         timingFrames = 0;
      }

      return true;
   }

   private static final class BlurTarget {
      final GpuTexture texture;
      final GpuTextureView view;
      final int width;
      final int height;

      BlurTarget(GpuDevice device, String name, int width, int height, boolean filtered) {
         int usage = 4 | (filtered ? 8 : 1);
         this.texture = device.createTexture(() -> "KOTH bokeh " + name, usage, TextureFormat.RGBA8, width, height, 1, 1);
         this.view = device.createTextureView(this.texture);
         this.width = width;
         this.height = height;
      }

      void close() {
         this.view.close();
         this.texture.close();
      }
   }
}
