package dev.koth.visuals.render.fullbright;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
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
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.render.freelook.FreelookCut;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.NativeImage.Format;
import org.joml.FrustumIntersection;
import org.joml.Vector3f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import dev.koth.visuals.module.impl.render.FullbrightModule;
final class FullbrightRenderer {
   private static final int FRAME_BYTES = 256;
   private static final int PER_DRAW = 128;
   private static final int CHUNK_BYTES = 8192;
   private static final int MAX_CHUNKS = 48;
   private static final int MAX_GLOWS = 256;
   private static final int GLOW_BYTES = 8192;
   private static final int MAX_BEAMS = 64;
   private static final int BEAM_BYTES = 2048;
   private static final double BEAM_RANGE = 72.0;
   private static final float BEAM = 0.34F;
   private static final float BEAM_SPREAD = 0.78F;
   static float strength = 1.15F;
   private static final RenderPipeline LIGHT = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/fullbright_light"))
      .withVertexShader(KothBase.id("core/fullbright_light"))
      .withFragmentShader(KothBase.id("core/fullbright_light"))
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("KothFullbright", UniformType.UNIFORM_BUFFER)
      .withSampler("SceneSampler")
      .withSampler("DepthSampler")
      .withSampler("FieldA")
      .withSampler("FieldB")
      .withSampler("LightSampler")
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline LAMP = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/fullbright_lamp"))
      .withVertexShader(KothBase.id("core/fullbright_lamp"))
      .withFragmentShader(KothBase.id("core/fullbright_lamp"))
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("KothFullbright", UniformType.UNIFORM_BUFFER)
      .withUniform("FullbrightLamps", UniformType.UNIFORM_BUFFER)
      .withSampler("AtlasSampler")
      .withSampler("FieldA")
      .withSampler("FieldB")
      .withSampler("LightSampler")
      .withDepthWrite(true)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline GLOW = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/fullbright_glow"))
      .withVertexShader(KothBase.id("core/fullbright_glow"))
      .withFragmentShader(KothBase.id("core/fullbright_glow"))
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("KothFullbright", UniformType.UNIFORM_BUFFER)
      .withUniform("FullbrightGlows", UniformType.UNIFORM_BUFFER)
      .withSampler("DepthSampler")
      .withBlend(BlendFunction.ADDITIVE)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   private static final RenderPipeline BEAM_PIPELINE = RenderPipeline.builder(new Snippet[0])
      .withLocation(KothBase.id("pipeline/fullbright_beam"))
      .withVertexShader(KothBase.id("core/fullbright_beam"))
      .withFragmentShader(KothBase.id("core/fullbright_beam"))
      .withUniform("Fog", UniformType.UNIFORM_BUFFER)
      .withUniform("KothFullbright", UniformType.UNIFORM_BUFFER)
      .withUniform("FullbrightBeams", UniformType.UNIFORM_BUFFER)
      .withSampler("DepthSampler")
      .withBlend(BlendFunction.ADDITIVE)
      .withDepthWrite(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withCull(false)
      .withVertexFormat(VertexFormats.EMPTY, DrawMode.TRIANGLES)
      .build();
   @Nullable
   private static GpuBuffer frame;
   @Nullable
   private static GpuBuffer lampData;
   @Nullable
   private static GpuBuffer glowData;
   @Nullable
   private static GpuBuffer beamData;
   @Nullable
   private static GpuBuffer vertices;
   @Nullable
   private static GpuBuffer indices;
   @Nullable
   private static ByteBuffer frameStaging;
   @Nullable
   private static ByteBuffer lampStaging;
   @Nullable
   private static ByteBuffer glowStaging;
   @Nullable
   private static ByteBuffer beamStaging;
   private static int meshVersion = Integer.MIN_VALUE;
   private static final GpuTexture[] FIELDS = new GpuTexture[2];
   private static final GpuTextureView[] FIELD_VIEWS = new GpuTextureView[2];
   private static final int[][] ORIGINS = new int[2][3];
   private static final boolean[] PRESENT = new boolean[2];
   private static int newest = -1;
   private static long blendStart;
   private static long fieldGeneration = Long.MIN_VALUE;
   @Nullable
   private static GpuTexture scene;
   @Nullable
   private static GpuTextureView sceneView;
   private static final FrustumIntersection FRUSTUM = new FrustumIntersection();
   @Nullable
   private static String lastError;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private FullbrightRenderer() {
   }

   static void render(long timeNanos) {
      GpuDevice device = RenderSystem.getDevice();
      if (device.precompilePipeline(LIGHT).isValid()
         && device.precompilePipeline(LAMP).isValid()
         && device.precompilePipeline(GLOW).isValid()
         && device.precompilePipeline(BEAM_PIPELINE).isValid()) {
         try {
            draw(device, timeNanos);
         } catch (Throwable error) {
            String errorText = error.toString();
            if (!errorText.equals(lastError)) {
               lastError = errorText;
               KothBase.LOGGER.error("KOTH fullbright failed", error);
            }
         }
      }
   }

   private static void draw(GpuDevice device, long timeNanos) {
      MinecraftClient client = MinecraftClient.getInstance();
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorView = framebuffer.getColorAttachmentView();
      GpuTextureView depthView = framebuffer.getDepthAttachmentView();
      GpuTexture colorAttachment = framebuffer.getColorAttachment();
      GpuBufferSlice fog = FullbrightEngine.fog;
      if (colorView != null && depthView != null && colorAttachment != null && fog != null) {
         ensure(device);
         CommandEncoder commandEncoder = device.createCommandEncoder();
         takeField(commandEncoder, timeNanos);
         GpuQuery gpuQuery = FullbrightEngine.timing ? beginTiming(commandEncoder) : null;

         try {
            FullbrightModule fullbrightModule = ModuleManager.FULLBRIGHT;
            float glow = fullbrightModule.glow.floatValue();
            writeFrame(commandEncoder, framebuffer, fullbrightModule, glow, timeNanos);
            FRUSTUM.set(FullbrightEngine.VIEW_PROJ);
            GpuSampler nearestSampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            GpuTextureView lightmapView = client.gameRenderer.getLightmapTextureManager().getGlTextureView();
            int otherIndex = newest < 0 ? 0 : 1 - newest;
            int currentIndex = newest < 0 ? 0 : newest;
            GpuTextureView blendFieldView = FIELD_VIEWS[PRESENT[otherIndex] ? otherIndex : currentIndex];
            GpuTextureView currentFieldView = FIELD_VIEWS[currentIndex];
            if (PRESENT[0] || PRESENT[1]) {
               ensureScene(device, colorAttachment, framebuffer.textureWidth, framebuffer.textureHeight);
               commandEncoder.copyTextureToTexture(colorAttachment, scene, 0, 0, 0, 0, 0, framebuffer.textureWidth, framebuffer.textureHeight);
               RenderPass lightPass = commandEncoder.createRenderPass(() -> "KOTH fullbright light", colorView, OptionalInt.empty());

               try {
                  lightPass.setPipeline(LIGHT);
                  RenderSystem.bindDefaultUniforms(lightPass);
                  lightPass.setUniform("Fog", fog);
                  lightPass.setUniform("KothFullbright", frame);
                  lightPass.bindTexture("SceneSampler", sceneView, nearestSampler);
                  lightPass.bindTexture("DepthSampler", depthView, nearestSampler);
                  lightPass.bindTexture("FieldA", blendFieldView, linearSampler);
                  lightPass.bindTexture("FieldB", currentFieldView, linearSampler);
                  lightPass.bindTexture("LightSampler", lightmapView, linearSampler);
                  lightPass.draw(0, 3);
               } catch (Throwable lightFailure) {
                  if (lightPass != null) {
                     try {
                        lightPass.close();
                     } catch (Throwable suppressed) {
                        lightFailure.addSuppressed(suppressed);
                     }
                  }

                  throw lightFailure;
               }

               if (lightPass != null) {
                  lightPass.close();
               }
            }

            LampAssets.MeshData lampMesh = LampAssets.mesh();
            if (lampMesh != null) {
               if (lampMesh.version() != meshVersion || vertices == null || indices == null) {
                  if (vertices != null) {
                     vertices.close();
                  }

                  if (indices != null) {
                     indices.close();
                  }

                  vertices = device.createBuffer(() -> "KOTH fullbright lamps", 32, lampMesh.vertices().duplicate());
                  indices = device.createBuffer(() -> "KOTH fullbright lamp indices", 64, lampMesh.indices().duplicate());
                  meshVersion = lampMesh.version();
               }

               List<FullbrightRenderer.LampDraw> lampDraws = lamps(timeNanos);
               if (!lampDraws.isEmpty()) {
                  AbstractTexture texture = client.getTextureManager().getTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
                  RenderPass lampPass = commandEncoder.createRenderPass(() -> "KOTH fullbright lamps", colorView, OptionalInt.empty(), depthView, OptionalDouble.empty());

                  try {
                     lampPass.setPipeline(LAMP);
                     RenderSystem.bindDefaultUniforms(lampPass);
                     lampPass.setUniform("Fog", fog);
                     lampPass.setUniform("KothFullbright", frame);
                     lampPass.bindTexture("AtlasSampler", texture.getGlTextureView(), texture.getSampler());
                     lampPass.bindTexture("FieldA", blendFieldView, linearSampler);
                     lampPass.bindTexture("FieldB", currentFieldView, linearSampler);
                     lampPass.bindTexture("LightSampler", lightmapView, linearSampler);
                     lampPass.setVertexBuffer(0, vertices);
                     lampPass.setIndexBuffer(indices, IndexType.INT);

                     for (FullbrightRenderer.LampDraw lampDraw : lampDraws) {
                        lampPass.setUniform("FullbrightLamps", lampData.slice(lampDraw.chunk * 8192L, 8192L));
                        lampPass.drawIndexed(lampDraw.model.baseVertex, lampDraw.model.firstIndex, lampDraw.model.indexCount, lampDraw.count);
                     }
                  } catch (Throwable lampFailure) {
                     if (lampPass != null) {
                        try {
                           lampPass.close();
                        } catch (Throwable suppressed) {
                           lampFailure.addSuppressed(suppressed);
                        }
                     }

                     throw lampFailure;
                  }

                  if (lampPass != null) {
                     lampPass.close();
                  }
               }
            }

            int beamCount = glow > 0.0F && fullbrightModule.beams.get() ? beams(commandEncoder, timeNanos, glow) : 0;
            if (beamCount > 0) {
               RenderPass beamPass = commandEncoder.createRenderPass(() -> "KOTH fullbright beams", colorView, OptionalInt.empty());

               try {
                  beamPass.setPipeline(BEAM_PIPELINE);
                  RenderSystem.bindDefaultUniforms(beamPass);
                  beamPass.setUniform("Fog", fog);
                  beamPass.setUniform("KothFullbright", frame);
                  beamPass.setUniform("FullbrightBeams", beamData);
                  beamPass.bindTexture("DepthSampler", depthView, nearestSampler);
                  beamPass.draw(0, beamCount * 6);
               } catch (Throwable beamFailure) {
                  if (beamPass != null) {
                     try {
                        beamPass.close();
                     } catch (Throwable suppressed) {
                        beamFailure.addSuppressed(suppressed);
                     }
                  }

                  throw beamFailure;
               }

               if (beamPass != null) {
                  beamPass.close();
               }
            }

            int glowCount = glow > 0.0F ? glows(commandEncoder, timeNanos, glow) : 0;
            if (glowCount > 0) {
               RenderPass glowPass = commandEncoder.createRenderPass(() -> "KOTH fullbright glow", colorView, OptionalInt.empty());

               try {
                  glowPass.setPipeline(GLOW);
                  RenderSystem.bindDefaultUniforms(glowPass);
                  glowPass.setUniform("Fog", fog);
                  glowPass.setUniform("KothFullbright", frame);
                  glowPass.setUniform("FullbrightGlows", glowData);
                  glowPass.bindTexture("DepthSampler", depthView, nearestSampler);
                  glowPass.draw(0, glowCount * 6);
               } catch (Throwable glowFailure) {
                  if (glowPass != null) {
                     try {
                        glowPass.close();
                     } catch (Throwable suppressed) {
                        glowFailure.addSuppressed(suppressed);
                     }
                  }

                  throw glowFailure;
               }

               if (glowPass != null) {
                  glowPass.close();
               }
            }
         } finally {
            if (gpuQuery != null) {
               commandEncoder.timerQueryEnd(gpuQuery);
               pendingQuery = gpuQuery;
            }
         }
      }
   }

   private static void ensure(GpuDevice device) {
      if (frame == null) {
         frame = device.createBuffer(() -> "KOTH fullbright", 136, 256L);
         lampData = device.createBuffer(() -> "KOTH fullbright lamps", 136, 393216L);
         glowData = device.createBuffer(() -> "KOTH fullbright glow", 136, 8192L);
         beamData = device.createBuffer(() -> "KOTH fullbright beams", 136, 2048L);
         frameStaging = MemoryUtil.memAlloc(256);
         lampStaging = MemoryUtil.memAlloc(393216);
         glowStaging = MemoryUtil.memAlloc(8192);
         beamStaging = MemoryUtil.memAlloc(2048);

         for (int i = 0; i < 2; i++) {
            int index = i;
            FIELDS[i] = device.createTexture(() -> "KOTH fullbright light " + index, 5, TextureFormat.RGBA8, 1024, 1024, 1, 1);
            FIELD_VIEWS[i] = device.createTextureView(FIELDS[i]);
         }
      }
   }

   private static void ensureScene(GpuDevice device, GpuTexture colorAttachment, int width, int height) {
      if (scene == null || scene.getWidth(0) != width || scene.getHeight(0) != height || scene.getFormat() != colorAttachment.getFormat()) {
         if (sceneView != null) {
            sceneView.close();
         }

         if (scene != null) {
            scene.close();
         }

         scene = device.createTexture(() -> "KOTH fullbright scene", 5, colorAttachment.getFormat(), width, height, 1, 1);
         sceneView = device.createTextureView(scene);
      }
   }

   private static void takeField(CommandEncoder commandEncoder, long timeNanos) {
      if (LightField.generation() != fieldGeneration) {
         fieldGeneration = LightField.generation();
         PRESENT[0] = PRESENT[1] = false;
         newest = -1;
      }

      LightField.LightTexture lightTexture = LightField.take();
      if (lightTexture != null) {
         try {
            if (lightTexture.generation() == fieldGeneration) {
               int index = newest < 0 ? 0 : 1 - newest;
               commandEncoder.writeToTexture(FIELDS[index], lightTexture.texels(), Format.RGBA, 0, 0, 0, 0, 1024, 1024);
               ORIGINS[index][0] = lightTexture.x();
               ORIGINS[index][1] = lightTexture.y();
               ORIGINS[index][2] = lightTexture.z();
               PRESENT[index] = true;
               newest = index;
               blendStart = timeNanos;
               return;
            }
         } finally {
            LightField.giveBack(lightTexture.texels());
         }
      }
   }

   private static void writeFrame(CommandEncoder commandEncoder, Framebuffer framebuffer, FullbrightModule fullbrightModule, float glow, long timeNanos) {
      int otherIndex = newest < 0 ? 0 : 1 - newest;
      int currentIndex = newest < 0 ? 0 : newest;
      float blend = newest < 0 ? 0.0F : Math.clamp((float)(timeNanos - blendStart) / 1.25E8F, 0.0F, 1.0F);
      boolean blending = newest >= 0 && PRESENT[otherIndex] && otherIndex != currentIndex;
      if (!blending) {
         otherIndex = currentIndex;
      }

      Vector3f primaryColor = new Vector3f();
      Vector3f secondaryColor = new Vector3f();
      colours(fullbrightModule, primaryColor, secondaryColor);
      Vector3f right = FullbrightEngine.VIEW.positiveX(new Vector3f());
      Vector3f up = FullbrightEngine.VIEW.positiveY(new Vector3f());
      Std140Builder putVec = Std140Builder.intoBuffer(frameStaging.clear())
         .putMat4f(FullbrightEngine.VIEW_PROJ)
         .putMat4f(FullbrightEngine.INVERSE)
         .putVec4(framebuffer.textureWidth, framebuffer.textureHeight, blending ? blend : 1.0F, (float)(timeNanos % 3600000000000L) / 1.0E9F)
         .putVec4(
            (float)(ORIGINS[otherIndex][0] - FullbrightEngine.camX),
            (float)(ORIGINS[otherIndex][1] - FullbrightEngine.camY),
            (float)(ORIGINS[otherIndex][2] - FullbrightEngine.camZ),
            blending ? 1.0F : 0.0F
         )
         .putVec4(
            (float)(ORIGINS[currentIndex][0] - FullbrightEngine.camX),
            (float)(ORIGINS[currentIndex][1] - FullbrightEngine.camY),
            (float)(ORIGINS[currentIndex][2] - FullbrightEngine.camZ),
            newest >= 0 && PRESENT[currentIndex] ? 1.0F : 0.0F
         )
         .putVec4(primaryColor.x, primaryColor.y, primaryColor.z, strength)
         .putVec4(secondaryColor.x, secondaryColor.y, secondaryColor.z, glow)
         .putVec4(right.x, right.y, right.z, fullbrightModule.between.floatValue())
         .putVec4(up.x, up.y, up.z, 0.0F)
         .putVec4(0.0F, 0.0F, 0.0F, 0.0F);
      commandEncoder.writeToBuffer(frame.slice(), putVec.get());
   }

   private static void colours(FullbrightModule fullbrightModule, Vector3f primary, Vector3f secondary) {
      String text = fullbrightModule.light.get();
      switch (text) {
         case "Accent":
            int accent = ClientBridge.themeAccent();
            primary.set((accent >> 16 & 0xFF) / 255.0F, (accent >> 8 & 0xFF) / 255.0F, (accent & 0xFF) / 255.0F);
            float maxComponent = Math.max(primary.x, Math.max(primary.y, primary.z));
            primary.div(Math.max(maxComponent, 0.05F));
            secondary.set(primary).mul(1.0F, 0.94F, 0.88F);
            break;
         case "White":
            primary.set(0.93F, 0.96F, 1.0F);
            secondary.set(1.0F, 0.95F, 0.88F);
            break;
         default:
            primary.set(1.0F, 0.8F, 0.56F);
            secondary.set(1.0F, 0.68F, 0.38F);
      }
   }

   private static List<FullbrightRenderer.LampDraw> lamps(long timeNanos) {
      ArrayList<FullbrightRenderer.LampDraw> batches = new ArrayList<>();
      List<Lamp> lamps = LampPlanner.LAMPS;
      if (lamps.isEmpty()) {
         return batches;
      } else {
         LampAssets.LampModel chainAsset = LampAssets.chain();
         double viewDistance = (MinecraftClient.getInstance().options.getClampedViewDistance() + 1) * 16.0;
         ArrayList<Lamp> sortedLamps = new ArrayList<>(lamps);
         sortedLamps.sort(Comparator.comparingInt(lamp -> lamp.model.index));
         ByteBuffer buffer = lampStaging;
         int chunkIndex = -1;
         int vertexCount = 0;
         LampAssets.LampModel currentModel = null;

         for (Lamp sortedLamp : sortedLamps) {
            double dx = sortedLamp.x - FullbrightEngine.camX;
            double dy = sortedLamp.y - FullbrightEngine.camY;
            double dz = sortedLamp.z - FullbrightEngine.camZ;
            if (!(dx * dx + dy * dy + dz * dz > viewDistance * viewDistance)) {
               float lampSize = size(sortedLamp, timeNanos);
               if (!(lampSize <= 0.002F) && seen(sortedLamp, dx, dy, dz, lampSize)) {
                  if (sortedLamp.model != currentModel || vertexCount == 128) {
                     if (currentModel != null && vertexCount > 0) {
                        batches.add(new FullbrightRenderer.LampDraw(currentModel, chunkIndex, vertexCount));
                     }

                     if (chunkIndex + 1 >= 48) {
                        currentModel = null;
                        break;
                     }

                     chunkIndex++;
                     vertexCount = 0;
                     currentModel = sortedLamp.model;
                  }

                  float glow = FullbrightEngine.glowOf(sortedLamp, timeNanos);
                  float alpha = sortedLamp.kind == 0 ? 0.55F + 0.45F * Math.min(lampSize, 1.0F) : lampSize;
                  float verticalOffset = sortedLamp.kind == 2 ? sortedLamp.chain * lampSize * sortedLamp.scale : 0.0F;
                  put(
                     buffer,
                     chunkIndex,
                     vertexCount++,
                     (float)dx,
                     (float)(dy - verticalOffset),
                     (float)dz,
                     sortedLamp.yaw,
                     alpha * sortedLamp.scale,
                     lampSize * sortedLamp.scale,
                     glow,
                     sortedLamp.street() ? 0.0F : 1.0F,
                     sortedLamp.blockLight / 15.0F,
                     sortedLamp.skyLight / 15.0F,
                     sortedLamp.seed
                  );
               }
            }
         }

         if (currentModel != null && vertexCount > 0) {
            batches.add(new FullbrightRenderer.LampDraw(currentModel, chunkIndex, vertexCount));
         }

         if (chainAsset != null && chunkIndex + 1 < 48) {
            int nextChunk = chunkIndex + 1;
            chunkIndex = nextChunk;
            vertexCount = 0;

            for (Lamp chainLamp : sortedLamps) {
               if (chainLamp.kind == 2 && chainLamp.chain != 0) {
                  double dx = chainLamp.x - FullbrightEngine.camX;
                  double dy = chainLamp.y - FullbrightEngine.camY;
                  double dz = chainLamp.z - FullbrightEngine.camZ;
                  if (!(dx * dx + dy * dy + dz * dz > viewDistance * viewDistance)) {
                     float lampSize = size(chainLamp, timeNanos);
                     if (!(lampSize <= 0.002F) && seen(chainLamp, dx, dy, dz, lampSize)) {
                        for (int i = 0; i < chainLamp.chain; i++) {
                           if (vertexCount == 128) {
                              batches.add(new FullbrightRenderer.LampDraw(chainAsset, chunkIndex, vertexCount));
                              if (chunkIndex + 1 >= 48) {
                                 vertexCount = 0;
                                 break;
                              }

                              chunkIndex++;
                              vertexCount = 0;
                           }

                           put(
                              buffer,
                              chunkIndex,
                              vertexCount++,
                              (float)dx,
                              (float)(dy - i * lampSize * chainLamp.scale),
                              (float)dz,
                              chainLamp.yaw,
                              lampSize * chainLamp.scale,
                              lampSize * chainLamp.scale,
                              FullbrightEngine.glowOf(chainLamp, timeNanos),
                              1.0F,
                              chainLamp.blockLight / 15.0F,
                              chainLamp.skyLight / 15.0F,
                              chainLamp.seed
                           );
                        }
                     }
                  }
               }
            }

            if (vertexCount > 0) {
               batches.add(new FullbrightRenderer.LampDraw(chainAsset, chunkIndex, vertexCount));
            } else {
               chunkIndex--;
            }
         }

         if (!batches.isEmpty()) {
            int byteCount = (chunkIndex + 1) * 8192;
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            commandEncoder.writeToBuffer(lampData.slice(0L, byteCount), buffer.duplicate().position(0).limit(byteCount));
         }

         return batches;
      }
   }

   private static boolean seen(Lamp sortedLamp, double dx, double dy, double dz, float lampSize) {
      LampAssets.LampModel model = sortedLamp.model;
      float scaled = sortedLamp.scale * Math.max(lampSize, 1.0F);
      float width = model.maxX - model.minX;
      float height = model.maxY - model.minY;
      float depth = model.maxZ - model.minZ;
      float radius = 0.5F * (float)Math.sqrt(width * width + height * height + depth * depth) * scaled + 0.25F;
      float centerY = (model.minY + model.maxY) * 0.5F * scaled;
      float chainHeight = sortedLamp.kind == 2 ? sortedLamp.chain * sortedLamp.scale * lampSize : 0.0F;
      return FRUSTUM.testSphere((float)dx, (float)dy + centerY - chainHeight * 0.5F, (float)dz, radius + chainHeight * 0.5F)
         && !FreelookCut.hides(dx, dy + centerY - chainHeight * 0.5F, dz, radius + chainHeight * 0.5F);
   }

   private static void put(
      ByteBuffer buffer,
      int chunk,
      int vertex,
      float x,
      float y,
      float z,
      float amount,
      float scaleX,
      float scaleY,
      float glow,
      float tint,
      float blockLight,
      float skyLight,
      float seed
   ) {
      int base = chunk * 8192 + vertex * 64;
      buffer.putFloat(base, x).putFloat(base + 4, y).putFloat(base + 8, z).putFloat(base + 12, amount);
      buffer.putFloat(base + 16, scaleX).putFloat(base + 20, scaleY).putFloat(base + 24, glow).putFloat(base + 28, tint);
      buffer.putFloat(base + 32, blockLight).putFloat(base + 36, skyLight).putFloat(base + 40, seed).putFloat(base + 44, 0.0F);
      buffer.putFloat(base + 48, 0.0F).putFloat(base + 52, 0.0F).putFloat(base + 56, 0.0F).putFloat(base + 60, 0.0F);
   }

   private static float size(Lamp chainLamp, long timeNanos) {
      float grown = FullbrightEngine.grown(chainLamp, timeNanos);
      float gone = FullbrightEngine.goneFor(chainLamp, timeNanos);
      float progress = grown - 1.0F;
      float pulse = 1.0F + 2.4F * progress * progress * progress + 1.4F * progress * progress;
      float fade = 1.0F - gone * gone;
      return Math.max(0.0F, pulse) * fade;
   }

   private static int glows(CommandEncoder commandEncoder, long timeNanos, float glow) {
      ArrayList<float[]> results = new ArrayList();
      double viewDistance = (MinecraftClient.getInstance().options.getClampedViewDistance() + 1) * 16.0;

      for (Lamp chainLamp : LampPlanner.LAMPS) {
         float lampGlow = FullbrightEngine.glowOf(chainLamp, timeNanos);
         if (!(lampGlow <= 0.01F)) {
            float lampSize = size(chainLamp, timeNanos);

            for (int i = 0; i < chainLamp.headCount(); i++) {
               double dx = chainLamp.heads[i * 3] - FullbrightEngine.camX;
               double dy = chainLamp.heads[i * 3 + 1] - FullbrightEngine.camY;
               double dz = chainLamp.heads[i * 3 + 2] - FullbrightEngine.camZ;
               double distanceSq = dx * dx + dy * dy + dz * dz;
               if (!(distanceSq > viewDistance * viewDistance)) {
                  float radius = chainLamp.model.heads.get(i).radius() * chainLamp.scale * Math.min(lampSize, 1.0F);
                  if (FRUSTUM.testSphere((float)dx, (float)dy, (float)dz, radius * 6.0F + 0.5F) && !FreelookCut.hides(dx, dy, dz, radius)) {
                     results.add(new float[]{(float)dx, (float)dy, (float)dz, radius, lampGlow, chainLamp.street() ? 0.0F : 1.0F, (float)distanceSq});
                  }
               }
            }
         }
      }

      if (results.isEmpty()) {
         return 0;
      } else {
         results.sort(Comparator.comparingDouble(entry -> entry[6]));
         int count = Math.min(256, results.size());
         Vector3f primary = new Vector3f();
         Vector3f secondary = new Vector3f();
         colours(ModuleManager.FULLBRIGHT, primary, secondary);
         Std140Builder intoBuffer = Std140Builder.intoBuffer(glowStaging.clear());

         for (int j = 0; j < 256; j++) {
            if (j >= count) {
               intoBuffer.putVec4(0.0F, 0.0F, 0.0F, 0.0F).putVec4(0.0F, 0.0F, 0.0F, 0.0F);
            } else {
               float[] entryData = results.get(j);
               Vector3f color = entryData[5] > 0.5F ? secondary : primary;
               float scaledRadius = entryData[3] * (2.2F + 3.6F * glow);
               float brightness = entryData[4] * glow * 0.55F;
               float intensity = Math.clamp(entryData[3] / Math.max(scaledRadius, 0.001F) * 0.9F, 0.08F, 0.6F);
               intoBuffer.putVec4(entryData[0], entryData[1], entryData[2], scaledRadius).putVec4(color.x * brightness, color.y * brightness, color.z * brightness, intensity);
            }
         }

         commandEncoder.writeToBuffer(glowData.slice(), intoBuffer.get());
         return count;
      }
   }

   private static int beams(CommandEncoder commandEncoder, long timeNanos, float glow) {
      ArrayList<float[]> results = new ArrayList();

      for (Lamp chainLamp : LampPlanner.LAMPS) {
         if (chainLamp.street()) {
            float beamGlow = FullbrightEngine.glowOf(chainLamp, timeNanos);
            if (!(beamGlow <= 0.01F)) {
               float lampSize = Math.min(size(chainLamp, timeNanos), 1.0F);
               float headGlow = beamGlow / (float)Math.sqrt(chainLamp.headCount());

               for (int i = 0; i < chainLamp.headCount(); i++) {
                  float radius = chainLamp.model.heads.get(i).radius() * chainLamp.scale * lampSize;
                  double dx = chainLamp.heads[i * 3] - FullbrightEngine.camX;
                  double dz = chainLamp.heads[i * 3 + 2] - FullbrightEngine.camZ;
                  double dy = chainLamp.heads[i * 3 + 1] - radius * 0.35 - FullbrightEngine.camY;
                  double distanceSq = dx * dx + dy * dy + dz * dz;
                  if (!(distanceSq > 5184.0)) {
                     float height = (float)(chainLamp.heads[i * 3 + 1] - radius * 0.35 - chainLamp.y + 0.2) * lampSize;
                     if (!(height < 0.8F)) {
                        float spread = height * 0.78F;
                        if (FRUSTUM.testSphere(
                           (float)dx, (float)dy - height * 0.5F, (float)dz, (float)Math.sqrt(height * height * 0.25F + spread * spread * 2.0F)
                        )) {
                           results.add(new float[]{(float)dx, (float)dy, (float)dz, height, headGlow, (float)distanceSq});
                        }
                     }
                  }
               }
            }
         }
      }

      if (results.isEmpty()) {
         return 0;
      } else {
         results.sort(Comparator.comparingDouble(entry -> entry[5]));
         int count = Math.min(64, results.size());
         Vector3f primary = new Vector3f();
         Vector3f secondary = new Vector3f();
         colours(ModuleManager.FULLBRIGHT, primary, secondary);
         Std140Builder intoBuffer = Std140Builder.intoBuffer(beamStaging.clear());

         for (int j = 0; j < 64; j++) {
            if (j >= count) {
               intoBuffer.putVec4(0.0F, 0.0F, 0.0F, 0.0F).putVec4(0.0F, 0.0F, 0.0F, 0.0F);
            } else {
               float[] entryData = results.get(j);
               float brightness = entryData[4] * glow * 0.34F;
               intoBuffer.putVec4(entryData[0], entryData[1], entryData[2], entryData[3]).putVec4(primary.x * brightness, primary.y * brightness, primary.z * brightness, 0.78F);
            }
         }

         commandEncoder.writeToBuffer(beamData.slice(), intoBuffer.get());
         return count;
      }
   }

   static String describe() {
      return "fields "
         + (PRESENT[0] ? "at " + ORIGINS[0][0] + " " + ORIGINS[0][1] + " " + ORIGINS[0][2] : "none")
         + " / "
         + (PRESENT[1] ? "at " + ORIGINS[1][0] + " " + ORIGINS[1][1] + " " + ORIGINS[1][2] : "none")
         + ", newest "
         + newest
         + ", strength "
         + strength;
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
            KothBase.LOGGER
               .info(
                  "KOTH fullbright: {} ms GPU per frame ({} lamps)",
                  String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames),
                  LampPlanner.LAMPS.size()
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private record LampDraw(LampAssets.LampModel model, int chunk, int count) {
   }
}
