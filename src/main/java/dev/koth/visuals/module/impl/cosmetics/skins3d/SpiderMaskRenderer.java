package dev.koth.visuals.module.impl.cosmetics.skins3d;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderPipeline.Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline.Snippet;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import net.minecraft.world.attribute.EnvironmentAttributes;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class SpiderMaskRenderer {
   private static final int STRIDE = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL.getVertexSize();
   private static final RenderPipeline SOLID = pipeline(false);
   private static final RenderPipeline SHADOW = pipeline(true);
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static GpuBuffer strand;
   @Nullable
   private static GpuBuffer webUniforms;
   @Nullable
   private static ByteBuffer staging;
   @Nullable
   private static ByteBuffer strandData;
   @Nullable
   private static ByteBuffer webStaging;
   private static final int SEGMENTS = 12;
   private static final float STRAND = 0.022F;
   @Nullable
   private static SpiderMaskRenderer.MaskBuffers shell;
   @Nullable
   private static SpiderMaskRenderer.MaskBuffers folded;
   @Nullable
   private static int[] palette;
   @Nullable
   private static String lastError;

   private SpiderMaskRenderer() {
   }

   private static RenderPipeline pipeline(boolean writeDepth) {
      Builder withVertexFormat = RenderPipeline.builder(new Snippet[0])
         .withLocation(KothBase.id("pipeline/spider_mask" + (writeDepth ? "_shadow" : "")))
         .withVertexShader(KothBase.id("core/mount"))
         .withFragmentShader(KothBase.id("core/mount"))
         .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
         .withUniform("Projection", UniformType.UNIFORM_BUFFER)
         .withUniform("Fog", UniformType.UNIFORM_BUFFER)
         .withUniform("KothMount", UniformType.UNIFORM_BUFFER)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(!writeDepth)
         .withCull(false)
         .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR_NORMAL, DrawMode.TRIANGLES);
      if (writeDepth) {
         withVertexFormat.withShaderDefine("CONTACT_SHADOW").withBlend(BlendFunction.TRANSLUCENT);
      } else {
         withVertexFormat.withoutBlend();
      }

      return withVertexFormat.build();
   }

   public static void render(WorldRenderContext worldRenderContext) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world != null && client.player != null) {
         float tickProgress = client.getRenderTickCounter().getTickProgress(false);
         SpiderMask.MaskState visual = SpiderMask.visual(tickProgress);
         if (visual != null) {
            Vec3d pos = worldRenderContext.worldState().cameraRenderState.pos;
            SpiderMask.WebStrand web = SpiderMask.web(tickProgress);
            if (!(visual.position().squaredDistanceTo(pos) > 4096.0) && client.world.isChunkLoaded(BlockPos.ofFloored(visual.position()))) {
               try {
                  GpuDevice device = RenderSystem.getDevice();
                  if (!device.precompilePipeline(SOLID).isValid()) {
                     return;
                  }

                  SpiderMaskRenderer.MaskBuffers maskBuffers = mesh(visual.shell());
                  if (maskBuffers == null) {
                     return;
                  }

                  if (uniforms == null) {
                     uniforms = device.createBuffer(() -> "Spider mask world material", 136, 112L);
                     staging = MemoryUtil.memAlloc(112);
                  }

                  Vec3d subtract = visual.position().subtract(pos);
                  float height = SkinPreset.SPIDERMAN.height * 0.9375F;
                  Matrix4f scale = new Matrix4f()
                     .translation((float)subtract.x, (float)subtract.y + 0.004F, (float)subtract.z)
                     .rotateY(visual.yaw())
                     .rotateX(visual.pitch())
                     .rotateZ(visual.roll())
                     .scale(height, height * visual.squash(), height);
                  BlockPos ofFloored = BlockPos.ofFloored(visual.position().add(0.0, 0.15, 0.0));
                  float lightLevel = client.world.getLightLevel(LightType.SKY, ofFloored) / 15.0F;
                  float y = client.world.getLightLevel(LightType.BLOCK, ofFloored) / 15.0F;
                  float sunAngle = client.gameRenderer.getCamera().getEnvironmentAttributeInterpolator().get(EnvironmentAttributes.SUN_ANGLE_VISUAL, tickProgress)
                     * (float) (Math.PI / 180.0);
                  float cos = client.world.getDimension().hasSkyLight() ? Math.clamp(MathHelper.cos(sunAngle) * 3.0F + 0.25F, 0.0F, 1.0F) : 0.0F;
                  Vector3f normalize = new Vector3f(-MathHelper.sin(sunAngle), Math.max(0.28F, Math.abs(MathHelper.cos(sunAngle))), 0.35F).normalize();
                  CommandEncoder commandEncoder = device.createCommandEncoder();
                  commandEncoder.writeToBuffer(
                     uniforms.slice(),
                     Std140Builder.intoBuffer(staging.clear())
                        .putMat4f(scale)
                        .putVec4(normalize.x, normalize.y, normalize.z, cos)
                        .putVec4(lightLevel, y, client.world.getRainGradient(tickProgress), 0.0F)
                        .putVec4(0.0F, 0.0F, 0.0F, 0.0F)
                        .get()
                  );
                  GpuBufferSlice write = RenderSystem.getDynamicUniforms()
                     .write(RenderSystem.getModelViewMatrix(), new Vector4f(1.0F), new Vector3f(), new Matrix4f());
                  Framebuffer framebuffer = client.getFramebuffer();
                  if (framebuffer.getColorAttachmentView() == null || framebuffer.getDepthAttachmentView() == null) {
                     return;
                  }

                  RenderPass renderPass = commandEncoder.createRenderPass(
                     () -> "Spider-Man cloth mask", framebuffer.getColorAttachmentView(), OptionalInt.empty(), framebuffer.getDepthAttachmentView(), OptionalDouble.empty()
                  );

                  try {
                     renderPass.setVertexBuffer(0, maskBuffers.vertices);
                     if (maskBuffers.shadow > 0 && SpiderMask.resting()) {
                        renderPass.setPipeline(SHADOW);
                        RenderSystem.bindDefaultUniforms(renderPass);
                        renderPass.setUniform("DynamicTransforms", write);
                        renderPass.setUniform("KothMount", uniforms);
                        renderPass.draw(0, maskBuffers.shadow);
                     }

                     renderPass.setPipeline(SOLID);
                     RenderSystem.bindDefaultUniforms(renderPass);
                     renderPass.setUniform("DynamicTransforms", write);
                     renderPass.setUniform("KothMount", uniforms);
                     renderPass.draw(maskBuffers.shadow, maskBuffers.count - maskBuffers.shadow);
                  } catch (Throwable error) {
                     if (renderPass != null) {
                        try {
                           renderPass.close();
                        } catch (Throwable renderError) {
                           error.addSuppressed(renderError);
                        }
                     }

                     throw error;
                  }

                  if (renderPass != null) {
                     renderPass.close();
                  }

                  if (web != null && web.strength() > 0.0F) {
                     strand(commandEncoder, device, web, pos, normalize, cos, lightLevel, y, client, tickProgress, framebuffer);
                  }

                  Framebuffer translucentFramebuffer = worldRenderContext.worldRenderer().getTranslucentFramebuffer();
                  if (translucentFramebuffer != null) {
                     translucentFramebuffer.copyDepthFrom(framebuffer);
                  }

                  lastError = null;
               } catch (RuntimeException exception) {
                  if (!exception.toString().equals(lastError)) {
                     lastError = exception.toString();
                     KothBase.LOGGER.error("Could not draw Spider-Man's cloth mask", exception);
                  }
               }
            }
         }
      }
   }

   @Nullable
   private static SpiderMaskRenderer.MaskBuffers mesh(boolean meshShell) {
      SpiderMaskRenderer.MaskBuffers maskBuffers = meshShell ? shell : folded;
      if (maskBuffers != null) {
         return maskBuffers;
      } else {
         VoxelModel.ModelLayers model = SkinModelCache.model(meshShell ? SkinPreset.SPIDER_SHELL_MODEL : SkinPreset.SPIDER_DROP_MODEL);
         if (model == null) {
            return null;
         } else {
            if (palette == null) {
               try (InputStream inputStream = MinecraftClient.getInstance()
                     .getResourceManager()
                     .getResourceOrThrow(KothBase.id("textures/skins3d/spiderman.png"))
                     .getInputStream()) {
                  NativeImage nativeImage = NativeImage.read(inputStream);

                  try {
                     palette = nativeImage.copyPixelsArgb();
                  } catch (Throwable error) {
                     if (nativeImage != null) {
                        try {
                           nativeImage.close();
                        } catch (Throwable meshError) {
                           error.addSuppressed(meshError);
                        }
                     }

                     throw error;
                  }

                  if (nativeImage != null) {
                     nativeImage.close();
                  }
               } catch (IOException exception) {
                  throw new UncheckedIOException(exception);
               }
            }

            VoxelModel.PartQuads layer = model.layers[0];
            int extraVertices = meshShell ? 0 : 6;
            int quads = layer.quads * 6 + extraVertices;
            ByteBuffer memAlloc = MemoryUtil.memAlloc(quads * STRIDE);

            SpiderMaskRenderer.MaskBuffers meshMaskBuffers;
            try {
               if (extraVertices > 0) {
                  for (int cornerValue : new int[]{0, 1, 2, 0, 2, 3}) {
                     float coordinate = cornerValue != 0 && cornerValue != 3 ? 0.24F : -0.24F;
                     float meshCoordinate = cornerValue < 2 ? -0.32F : 0.32F;
                     vertex(memAlloc, coordinate, 0.001F, meshCoordinate, coordinate / 0.24F, meshCoordinate / 0.32F, 1694498816, 0, 1, 0);
                  }
               }

               for (int i = 0; i < layer.quads; i++) {
                  int color = palette[layer.texelV(i) * 64 + layer.texelU(i)];
                  int[] normal = VoxelModel.NORMALS[layer.normal(i)];

                  for (int corner : new int[]{0, 1, 2, 0, 2, 3}) {
                     float coordinate = layer.coordinate(i, corner, 0, 0.0F) / 16.0F;
                     float meshCoordinate = -(layer.coordinate(i, corner, 1, 0.0F) + (meshShell ? 3.8F : 0.0F)) / 16.0F;
                     float otherCoordinate = layer.coordinate(i, corner, 2, 0.0F) / 16.0F;
                     vertex(memAlloc, coordinate, meshCoordinate, otherCoordinate, 0.0F, 0.015F, color, normal[0], -normal[1], normal[2]);
                  }
               }

               memAlloc.flip();
               GpuBuffer buffer = RenderSystem.getDevice().createBuffer(() -> "Empty voxel mask " + meshShell, 32, memAlloc);
               maskBuffers = new SpiderMaskRenderer.MaskBuffers(buffer, quads, extraVertices);
               if (meshShell) {
                  shell = maskBuffers;
               } else {
                  folded = maskBuffers;
               }

               meshMaskBuffers = maskBuffers;
            } finally {
               MemoryUtil.memFree(memAlloc);
            }

            return meshMaskBuffers;
         }
      }
   }

   private static void vertex(ByteBuffer memAlloc, float vertexCoordinate, float coordinate, float otherCoordinate, float nextCoordinate, float localCoordinate, int color, int normalX, int normalY, int normalZ) {
      memAlloc.putFloat(vertexCoordinate).putFloat(coordinate).putFloat(otherCoordinate).putFloat(nextCoordinate).putFloat(localCoordinate);
      memAlloc.put((byte)(color >> 16)).put((byte)(color >> 8)).put((byte)color).put((byte)(color >>> 24));
      memAlloc.put((byte)(normalX * 127)).put((byte)(normalY * 127)).put((byte)(normalZ * 127)).put((byte)0);
   }

   private static void strand(
      CommandEncoder commandEncoder,
      GpuDevice device,
      SpiderMask.WebStrand web,
      Vec3d pos,
      Vector3f normalize,
      float cos,
      float lightLevel,
      float y,
      MinecraftClient client,
      float tickProgress,
      Framebuffer framebuffer
   ) {
      int count = 72;
      if (strand == null) {
         strand = device.createBuffer(() -> "Spider-Man web strand", 40, count * STRIDE);
         strandData = MemoryUtil.memAlloc(count * STRIDE);
         webUniforms = device.createBuffer(() -> "Spider-Man web material", 136, 112L);
         webStaging = MemoryUtil.memAlloc(112);
      }

      Vec3d subtract = web.from().subtract(pos);
      Vec3d position = web.to().subtract(pos);
      Vec3d strandSubtract = position.subtract(subtract);
      double subtractLength = strandSubtract.length();
      if (!(subtractLength < 0.001)) {
         ByteBuffer clear = strandData.clear();
         float strength = 0.022F * (0.5F + 0.5F * web.strength());

         for (int i = 0; i < 12; i++) {
            Vec3d vec = point(subtract, strandSubtract, subtractLength, i / 12.0F);
            Vec3d point = point(subtract, strandSubtract, subtractLength, (i + 1) / 12.0F);
            Vec3d multiply = point.subtract(vec).crossProduct(vec).normalize().multiply(strength);
            if (!Double.isFinite(multiply.x) || multiply.lengthSquared() < 1.0E-12) {
               multiply = new Vec3d(strength, 0.0, 0.0);
            }

            Vec3d[] positions = new Vec3d[]{vec.subtract(multiply), vec.add(multiply), point.add(multiply), point.subtract(multiply)};

            for (int positionIndex : new int[]{0, 1, 2, 0, 2, 3}) {
               clear.putFloat((float)positions[positionIndex].x).putFloat((float)positions[positionIndex].y).putFloat((float)positions[positionIndex].z).putFloat(0.0F).putFloat(0.015F);
               clear.put((byte)-12).put((byte)-10).put((byte)-6).put((byte)-1);
               clear.put((byte)0).put((byte)127).put((byte)0).put((byte)0);
            }
         }

         clear.flip();
         commandEncoder.writeToBuffer(strand.slice(), clear);
         commandEncoder.writeToBuffer(
            webUniforms.slice(),
            Std140Builder.intoBuffer(webStaging.clear())
               .putMat4f(new Matrix4f())
               .putVec4(normalize.x, normalize.y, normalize.z, cos)
               .putVec4(lightLevel, y, client.world.getRainGradient(tickProgress), 0.0F)
               .putVec4(0.0F, 0.0F, 0.0F, 0.0F)
               .get()
         );
         RenderPass renderPass = commandEncoder.createRenderPass(
            () -> "Spider-Man web", framebuffer.getColorAttachmentView(), OptionalInt.empty(), framebuffer.getDepthAttachmentView(), OptionalDouble.empty()
         );

         try {
            renderPass.setVertexBuffer(0, strand);
            renderPass.setPipeline(SOLID);
            RenderSystem.bindDefaultUniforms(renderPass);
            renderPass.setUniform(
               "DynamicTransforms",
               RenderSystem.getDynamicUniforms().write(RenderSystem.getModelViewMatrix(), new Vector4f(1.0F), new Vector3f(), new Matrix4f())
            );
            renderPass.setUniform("KothMount", webUniforms);
            renderPass.draw(0, count);
         } catch (Throwable error) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable strandError) {
                  error.addSuppressed(strandError);
               }
            }

            throw error;
         }

         if (renderPass != null) {
            renderPass.close();
         }
      }
   }

   private static Vec3d point(Vec3d subtract, Vec3d position, double subtractLength, float progress) {
      double angle = Math.sin(Math.PI * progress) * Math.min(0.18, subtractLength * 0.04);
      return subtract.add(position.multiply(progress)).add(0.0, -angle, 0.0);
   }

   public static void close() {
      if (strand != null) {
         strand.close();
      }

      if (webUniforms != null) {
         webUniforms.close();
      }

      if (strandData != null) {
         MemoryUtil.memFree(strandData);
      }

      if (webStaging != null) {
         MemoryUtil.memFree(webStaging);
      }

      webUniforms = null;
      strand = null;
      webStaging = null;
      strandData = null;
      if (shell != null) {
         shell.vertices.close();
      }

      if (folded != null) {
         folded.vertices.close();
      }

      if (uniforms != null) {
         uniforms.close();
      }

      if (staging != null) {
         MemoryUtil.memFree(staging);
      }

      folded = null;
      shell = null;
      uniforms = null;
      staging = null;
      palette = null;
      lastError = null;
   }

   private record MaskBuffers(GpuBuffer vertices, int count, int shadow) {
   }
}
