package dev.koth.visuals.player.hand;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.loader.api.winter.ClientBridge;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.Renderer;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import dev.koth.visuals.module.impl.player.HandMovementModule;
public final class HandTrailRenderer {
   static final int MAX_GHOSTS = 160;
   private static final float SWEEP_SECONDS = 0.3F;
   private static final int UBO_SIZE = 13024;
   private static final float SPACING = 3.5F;
   private static final float PADDING = 14.0F;
   private static final int PROBES = 96;
   private static final float[] PATH = new float[97];
   private static final HandGeometry GEOMETRY = new HandGeometry();
   private static boolean handsDrawn;
   private static boolean shaders;
   private static boolean capturing;
   private static long maskedFrame = -1L;
   private static boolean masking;
   private static boolean measuring;
   @Nullable
   private static Hand trailHand;
   private static boolean swung;
   private static boolean swungArm;
   private static boolean swept;
   private static int swungSide;
   private static final Matrix4f before = new Matrix4f();
   private static final Matrix4f modelView = new Matrix4f();
   private static final Matrix4f projection = new Matrix4f();
   private static int light;
   private static float fovDegrees = 70.0F;
   @Nullable
   private static GpuTexture color;
   @Nullable
   private static GpuTexture depth;
   @Nullable
   private static GpuTextureView colorView;
   @Nullable
   private static GpuTextureView depthView;
   private static int width;
   private static int height;
   @Nullable
   private static GpuTexture mask;
   @Nullable
   private static GpuTextureView maskView;
   private static int maskWidth;
   private static int maskHeight;
   @Nullable
   private static GpuBuffer vertices;
   @Nullable
   private static GpuBuffer uniforms;
   @Nullable
   private static ByteBuffer staging;
   private static final BufferAllocator bytes = new BufferAllocator(65536);
   @Nullable
   private static String lastError;
   private static final HandTrailRenderer.SweepPose[] sweeps = new HandTrailRenderer.SweepPose[2];
   private static final long[] sweptFrame = new long[]{Long.MIN_VALUE, Long.MIN_VALUE};
   private static final Matrix4f[] ghosts = new Matrix4f[160];
   private static final float[] ages = new float[320];
   private static final SwingStyle.SwingTransform pose = new SwingStyle.SwingTransform();
   private static final Matrix4f sweepNow = new Matrix4f();
   private static final Matrix4f sweepThen = new Matrix4f();
   private static final MatrixStack scratch = new MatrixStack();
   private static final float[] box = new float[6];
   private static final float[] rect = new float[4];
   private static final Vector4f point = new Vector4f();
   private static boolean timing;
   @Nullable
   private static GpuQuery pendingQuery;
   private static double timingGpu;
   private static double timingCpu;
   private static int timingFrames;
   private static int timingGhosts;

   private HandTrailRenderer() {
   }

   public static void hudProjection(int viewWidth, int viewHeight, float fov) {
      fovDegrees = fov;
      projection.setPerspective(fov * (float) (Math.PI / 180.0), (float)viewWidth / viewHeight, 0.05F, 100.0F);
   }

   public static float fov() {
      return fovDegrees;
   }

   static Matrix4f projection() {
      return projection;
   }

   static Matrix4f modelView() {
      return modelView;
   }

   static boolean masked() {
      return maskedFrame == Renderer.get().frame();
   }

   static HandGeometry geometry() {
      return GEOMETRY;
   }

   public static void beginHands(int lightLevel, boolean measure) {
      GEOMETRY.reset();
      handsDrawn = true;
      swung = false;
      light = lightLevel;
      modelView.set(RenderSystem.getModelViewMatrix());
      measuring = measure;
      trailHand = null;
      swept = false;
      HandMovementModule handMovementModule = ModuleManager.HAND_MOVEMENT;
      shaders = ClientBridge.irisCompatInUse();
      masking = shaders && HandMaskRenderer.takeWanted();
      long frame = Renderer.get().frame();
      maskedFrame = masking ? frame : -1L;
      if (handMovementModule.enabled() && handMovementModule.blur.enabled()) {
         Hand handMovementLastSwung = ClientBridge.handMovementLastSwung();
         if (ClientBridge.handMovementSwingingWithin(handMovementLastSwung, reach(handMovementLastSwung))) {
            trailHand = handMovementLastSwung;
         } else {
            for (Hand hand : Hand.values()) {
               if (sweptFrame[hand.ordinal()] >= frame - 1L) {
                  trailHand = hand;
                  swept = true;
                  break;
               }
            }
         }
      }

      capturing = trailHand != null || measuring || masking;
   }

   public static OrderedRenderCommandQueue collector(Hand hand, OrderedRenderCommandQueue root) {
      if (capturing && (hand == trailHand || measuring || masking)) {
         GEOMETRY.hand(hand);
         return new HandGeometryCollector(root, root, GEOMETRY);
      } else {
         GEOMETRY.hand(null);
         return root;
      }
   }

   public static void endHand() {
      GEOMETRY.hand(null);
   }

   public static void sweeps(boolean enabled) {
      GEOMETRY.sweeps(enabled);
   }

   public static void swingFrom(MatrixStack matrices, Hand hand, int side, boolean arm) {
      if (hand == trailHand) {
         before.set(matrices.peek().getPositionMatrix());
         swung = true;
         swungArm = arm;
         swungSide = side;
      }
   }

   public static void sweep(Hand hand, HandTrailRenderer.SweepPose sweepState) {
      sweeps[hand.ordinal()] = sweepState;
      sweptFrame[hand.ordinal()] = Renderer.get().frame();
   }

   @Nullable
   private static HandTrailRenderer.SweepPose sweepOf(Hand hand) {
      return swept && sweptFrame[hand.ordinal()] == Renderer.get().frame() ? sweeps[hand.ordinal()] : null;
   }

   private static float reach(Hand handMovementLastSwung) {
      float blurLength = ModuleManager.HAND_MOVEMENT.blurLength.floatValue();
      return blurLength * (swept ? 0.3F : ClientBridge.handMovementSwingSeconds(handMovementLastSwung));
   }

   public static void composite() {
      boolean drawn = handsDrawn;
      handsDrawn = false;
      Hand hand = trailHand;
      if (drawn && hand != null && swung && GEOMETRY.has(hand)) {
         long start = System.nanoTime();

         try {
            int ghostCount = ghosts(hand);
            if (ghostCount > 0) {
               draw(hand, ghostCount);
               if (timing) {
                  timingCpu = timingCpu + (System.nanoTime() - start) / 1000000.0;
                  timingGhosts += ghostCount;
               }
            }
         } catch (Throwable error) {
            fail(error);
         }
      }
   }

   private static int ghosts(Hand hand) {
      double progress = ClientBridge.handMovementClock();
      float reachDistance = reach(hand);
      if (!GEOMETRY.bounds(hand, box)) {
         return 0;
      } else {
         Matrix4f inverseBefore = new Matrix4f(before).invert();
         HandTrailRenderer.SweepPose sweepPose = sweepOf(hand);
         ClientBridge.handMovementSwingAt(hand, swungArm, progress, pose);
         Matrix4f swing = swingMatrix(new Matrix4f());
         if (sweepPose != null && sweepPose.absolute()) {
            sweepPose.apply(0.0F, sweepNow);
            swing.set(sweepNow).invert();
         } else {
            if (sweepPose != null) {
               sweepPose.apply(0.0F, sweepNow);
               swing.mul(sweepNow);
            }

            swing.invert().mul(inverseBefore);
         }

         Matrix4f viewProjection = new Matrix4f(projection).mul(modelView);
         Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
         float[] previousCorners = new float[16];
         float[] currentCorners = new float[16];
         float[] distances = new float[8];
         corners(viewProjection, new Matrix4f(), framebuffer.textureWidth, framebuffer.textureHeight, previousCorners);
         bounds(previousCorners, true);
         Matrix4f momentMatrix = new Matrix4f();
         PATH[0] = 0.0F;

         for (int probe = 1; probe <= 96; probe++) {
            moment(hand, sweepPose, progress, reachDistance * probe / 96.0F, swing, momentMatrix);
            corners(viewProjection, momentMatrix, framebuffer.textureWidth, framebuffer.textureHeight, currentCorners);
            bounds(currentCorners, false);
            float farthest = 0.0F;

            for (int i = 0; i < 8; i++) {
               distances[i] += (float)Math.hypot(currentCorners[i * 2] - previousCorners[i * 2], currentCorners[i * 2 + 1] - previousCorners[i * 2 + 1]);
               farthest = Math.max(farthest, distances[i]);
            }

            PATH[probe] = farthest;
            float[] swap = previousCorners;
            previousCorners = currentCorners;
            currentCorners = swap;
         }

         float pathLength = PATH[96];
         if (pathLength < 2.0F) {
            return 0;
         } else {
            int ghostCount = Math.clamp((long)((int)Math.ceil(pathLength / 3.5F)), 6, 160);
            int segment = 1;

            for (int j = 0; j < ghostCount; j++) {
               float target = pathLength * (j + 1.0F) / ghostCount;

               while (segment < 96 && PATH[segment] < target) {
                  segment++;
               }

               float span = PATH[segment] - PATH[segment - 1];
               float fraction = span > 1.0E-4F ? (target - PATH[segment - 1]) / span : 1.0F;
               float distance = reachDistance * (segment - 1 + fraction) / 96.0F;
               moment(hand, sweepPose, progress, distance, swing, ghosts[j]);
               ages[j * 2] = (j + 1.0F) / ghostCount;
               ages[j * 2 + 1] = 1.0F;
            }

            return ghostCount;
         }
      }
   }

   private static void moment(Hand hand, @Nullable HandTrailRenderer.SweepPose sweepPose, double progress, float fraction, Matrix4f transform, Matrix4f matrix4f) {
      if (sweepPose != null && sweepPose.absolute()) {
         sweepPose.apply(fraction, sweepThen);
         matrix4f.set(sweepThen).mul(transform);
      } else {
         ClientBridge.handMovementSwingAt(hand, swungArm, progress - fraction, pose);
         matrix4f.set(before).mul(swingMatrix(new Matrix4f()));
         if (sweepPose != null) {
            sweepPose.apply(fraction, sweepThen);
            matrix4f.mul(sweepThen);
         }

         matrix4f.mul(transform);
      }
   }

   private static Matrix4f swingMatrix(Matrix4f matrix4f) {
      scratch.push();
      scratch.peek().getPositionMatrix().identity();
      if (swungArm) {
         pose.applyArm(scratch, swungSide);
      } else {
         pose.applyItem(scratch, swungSide);
      }

      matrix4f.set(scratch.peek().getPositionMatrix());
      scratch.pop();
      return matrix4f;
   }

   private static void corners(Matrix4f projectionMatrix, Matrix4f modelMatrix, int textureWidth, int textureHeight, float[] outCorners) {
      for (int i = 0; i < 8; i++) {
         point.set((i & 1) == 0 ? box[0] : box[3], (i & 2) == 0 ? box[1] : box[4], (i & 4) == 0 ? box[2] : box[5], 1.0F);
         modelMatrix.transform(point);
         projectionMatrix.transform(point);
         float inverseW = point.w > 1.0E-4F ? 1.0F / point.w : Float.NaN;
         outCorners[i * 2] = (point.x * inverseW * 0.5F + 0.5F) * textureWidth;
         outCorners[i * 2 + 1] = (point.y * inverseW * 0.5F + 0.5F) * textureHeight;
      }
   }

   private static void bounds(float[] points, boolean reset) {
      if (reset) {
         rect[0] = rect[1] = Float.POSITIVE_INFINITY;
         rect[2] = rect[3] = Float.NEGATIVE_INFINITY;
      }

      for (int i = 0; i < 8; i++) {
         float x = points[i * 2];
         float y = points[i * 2 + 1];
         if (Float.isNaN(x) || Float.isNaN(y)) {
            rect[0] = rect[1] = -1000000.0F;
            rect[2] = rect[3] = 1000000.0F;
            return;
         }

         rect[0] = Math.min(rect[0], x);
         rect[1] = Math.min(rect[1], y);
         rect[2] = Math.max(rect[2], x);
         rect[3] = Math.max(rect[3], y);
      }
   }

   private static void draw(Hand hand, int ghostCount) {
      MinecraftClient client = MinecraftClient.getInstance();
      Framebuffer framebuffer = client.getFramebuffer();
      GpuTextureView colorAttachment = framebuffer.getColorAttachmentView();
      GpuTextureView depthAttachment = framebuffer.getDepthAttachmentView();
      if (colorAttachment != null && depthAttachment != null && ready()) {
         GpuDevice device = RenderSystem.getDevice();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         ensureTargets(device, framebuffer.textureWidth, framebuffer.textureHeight);
         ensureUniforms(device);
         BufferBuilder bufferBuilder = new BufferBuilder(bytes, DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR_NORMAL);
         List<HandGeometry.DrawRun> runs = GEOMETRY.runs();
         float[] vertexData = GEOMETRY.data();
         int[] vertexColors = GEOMETRY.colors();
         int vertexCount = 0;

         for (HandGeometry.DrawRun run : runs) {
            if (run.hand() == hand) {
               for (int vertex = run.first(); vertex < run.first() + run.count(); vertex++) {
                  int base = vertex * 8;
                  bufferBuilder.vertex(vertexData[base], vertexData[base + 1], vertexData[base + 2])
                     .texture(vertexData[base + 3], vertexData[base + 4])
                     .color(vertexColors[vertex])
                     .normal(vertexData[base + 5], vertexData[base + 6], vertexData[base + 7]);
               }

               vertexCount += run.count();
            }
         }

         if (vertexCount != 0) {
            BuiltBuffer end = bufferBuilder.end();

            try {
               int vertexSize = VertexFormats.POSITION_TEXTURE_COLOR_NORMAL.getVertexSize();
               ensureVertices(device, (long)vertexCount * vertexSize);
               commandEncoder.writeToBuffer(vertices.slice(0L, (long)vertexCount * vertexSize), end.getBuffer());
            } catch (Throwable error) {
               if (end != null) {
                  try {
                     end.close();
                  } catch (Throwable suppressed) {
                     error.addSuppressed(suppressed);
                  }
               }

               throw error;
            }

            if (end != null) {
               end.close();
            }

            writeUniforms(commandEncoder, ghostCount);
            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            int maxQuads = 0;

            for (HandGeometry.DrawRun run : runs) {
               if (run.hand() == hand) {
                  maxQuads = Math.max(maxQuads, run.count() / 4);
               }
            }

            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(maxQuads * 6);
            GpuTextureView lightmapView = client.gameRenderer.getLightmapTextureManager().getGlTextureView();
            GpuSampler linearSampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            GpuQuery gpuQuery = timing ? beginTiming(commandEncoder, ghostCount) : null;
            RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH hand trail", colorView, OptionalInt.of(0), depthView, OptionalDouble.of(1.0));

            try {
               renderPass.setPipeline(HandTrailPipelines.GHOSTS);
               renderPass.setUniform("KothHandTrail", uniforms);
               renderPass.bindTexture("Sampler2", lightmapView, linearSampler);
               renderPass.setVertexBuffer(0, vertices);
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               int firstIndex = 0;

               for (HandGeometry.DrawRun run : runs) {
                  if (run.hand() == hand) {
                     if (run.sweeps()) {
                        renderPass.bindTexture("Sampler0", run.texture().textureView(), run.texture().sampler());
                        renderPass.drawIndexed(firstIndex, 0, run.count() / 4 * 6, ghostCount);
                     }

                     firstIndex += run.count();
                  }
               }
            } catch (Throwable error) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable suppressed) {
                     error.addSuppressed(suppressed);
                  }
               }

               throw error;
            }

            if (renderPass != null) {
               renderPass.close();
            }

            if (shaders) {
               ensureMask(device, framebuffer.textureWidth, framebuffer.textureHeight);
               renderPass = commandEncoder.createRenderPass(() -> "KOTH hand trail mask", maskView, OptionalInt.of(0));

               try {
                  renderPass.setPipeline(HandTrailPipelines.MASK);
                  renderPass.setUniform("KothHandTrail", uniforms);
                  renderPass.bindTexture("Sampler2", lightmapView, linearSampler);
                  renderPass.setVertexBuffer(0, vertices);
                  renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
                  int firstIndex = 0;

                  for (HandGeometry.DrawRun run : runs) {
                     if (run.hand() == hand) {
                        renderPass.bindTexture("Sampler0", run.texture().textureView(), run.texture().sampler());
                        renderPass.drawIndexed(firstIndex, 0, run.count() / 4 * 6, 1);
                        firstIndex += run.count();
                     }
                  }
               } catch (Throwable error) {
                  if (renderPass != null) {
                     try {
                        renderPass.close();
                     } catch (Throwable suppressed) {
                        error.addSuppressed(suppressed);
                     }
                  }

                  throw error;
               }

               if (renderPass != null) {
                  renderPass.close();
               }
            }

            GpuSampler nearestSampler = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            RenderPass compositePass = shaders
               ? commandEncoder.createRenderPass(() -> "KOTH hand trail composite", colorAttachment, OptionalInt.empty())
               : commandEncoder.createRenderPass(() -> "KOTH hand trail composite", colorAttachment, OptionalInt.empty(), depthAttachment, OptionalDouble.empty());

            try {
               compositePass.setPipeline(shaders ? HandTrailPipelines.COMPOSITE_MASKED : HandTrailPipelines.COMPOSITE);
               compositePass.setUniform("KothHandTrail", uniforms);
               compositePass.bindTexture("TrailSampler", colorView, linearSampler);
               if (shaders) {
                  compositePass.bindTexture("MaskSampler", maskView, nearestSampler);
               }

               compositePass.draw(0, 6);
            } catch (Throwable error) {
               if (compositePass != null) {
                  try {
                     compositePass.close();
                  } catch (Throwable suppressed) {
                     error.addSuppressed(suppressed);
                  }
               }

               throw error;
            }

            if (compositePass != null) {
               compositePass.close();
            }

            if (gpuQuery != null) {
               commandEncoder.timerQueryEnd(gpuQuery);
               pendingQuery = gpuQuery;
            }
         }
      }
   }

   private static void writeUniforms(CommandEncoder commandEncoder, int ghostCount) {
      HandMovementModule handMovementModule = ModuleManager.HAND_MOVEMENT;
      float[] radiance = new float[9];
      float intensity = handMovementModule.blurRadiance.enabled() ? ClientBridge.radianceRendererHandLight(radiance) : 0.0F;
      Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
         .putMat4f(projection)
         .putMat4f(modelView)
         .putVec4(radiance[0], radiance[1], radiance[2], intensity)
         .putVec4(radiance[3], radiance[4], radiance[5], handMovementModule.blurStrength.floatValue())
         .putVec4(radiance[6], radiance[7], radiance[8], (float)(ClientBridge.handMovementClock() % 3600.0))
         .putVec4(width, height, ghostCount, 0.0F)
         .putVec4(light & 65535, light >>> 16 & 65535, 0.0F, 0.0F)
         .putVec4(ndc(rect[0] - 14.0F, width), ndc(rect[1] - 14.0F, height), ndc(rect[2] + 14.0F, width), ndc(rect[3] + 14.0F, height));

      for (int i = 0; i < 160; i++) {
         putVec.putMat4f(ghosts[i]);
      }

      for (int j = 0; j < 160; j++) {
         putVec.putVec4(ages[j * 2], ages[j * 2 + 1], 0.0F, 0.0F);
      }

      commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
   }

   private static float ndc(float coordinate, int dimension) {
      return Math.clamp(coordinate / dimension * 2.0F - 1.0F, -1.0F, 1.0F);
   }

   private static boolean ready() {
      GpuDevice device = RenderSystem.getDevice();
      return device.precompilePipeline(HandTrailPipelines.GHOSTS).isValid()
         && device.precompilePipeline(HandTrailPipelines.COMPOSITE).isValid()
         && (!shaders || device.precompilePipeline(HandTrailPipelines.MASK).isValid() && device.precompilePipeline(HandTrailPipelines.COMPOSITE_MASKED).isValid());
   }

   private static void ensureTargets(GpuDevice device, int targetWidth, int targetHeight) {
      if (color == null || width != targetWidth || height != targetHeight) {
         closeTargets();
         int usage = 12;
         int halfWidth = (targetWidth + 1) / 2;
         int halfHeight = (targetHeight + 1) / 2;
         color = device.createTexture(() -> "KOTH hand trail", usage, TextureFormat.RGBA8, halfWidth, halfHeight, 1, 1);
         depth = device.createTexture(() -> "KOTH hand trail depth", usage, TextureFormat.DEPTH32, halfWidth, halfHeight, 1, 1);
         colorView = device.createTextureView(color);
         depthView = device.createTextureView(depth);
         width = targetWidth;
         height = targetHeight;
      }
   }

   private static void ensureMask(GpuDevice device, int targetWidth, int targetHeight) {
      if (mask == null || maskWidth != targetWidth || maskHeight != targetHeight) {
         if (mask != null) {
            maskView.close();
            mask.close();
         }

         mask = device.createTexture(() -> "KOTH hand trail mask", 12, TextureFormat.RED8, targetWidth, targetHeight, 1, 1);
         maskView = device.createTextureView(mask);
         maskWidth = targetWidth;
         maskHeight = targetHeight;
      }
   }

   private static void closeTargets() {
      if (color != null) {
         colorView.close();
         depthView.close();
         color.close();
         depth.close();
         depth = null;
         color = null;
         depthView = null;
         colorView = null;
      }
   }

   private static void ensureUniforms(GpuDevice device) {
      if (uniforms == null) {
         uniforms = device.createBuffer(() -> "KOTH hand trail uniforms", 136, 13024L);
         staging = MemoryUtil.memAlloc(13024);
      }
   }

   private static void ensureVertices(GpuDevice device, long required) {
      if (vertices == null || vertices.size() < required) {
         long capacity = 65536L;

         while (capacity < required) {
            capacity <<= 1;
         }

         if (vertices != null) {
            vertices.close();
         }

         vertices = device.createBuffer(() -> "KOTH hand trail vertices", 40, capacity);
      }
   }

   public static void setTiming(boolean enabled) {
      timing = enabled;
      timingCpu = 0.0;
      timingGpu = 0.0;
      timingGhosts = 0;
      timingFrames = 0;
   }

   @Nullable
   private static GpuQuery beginTiming(CommandEncoder commandEncoder, int ghostCount) {
      if (pendingQuery != null) {
         OptionalLong optionalLong = pendingQuery.getValue();
         if (optionalLong.isEmpty()) {
            return null;
         }

         pendingQuery.close();
         pendingQuery = null;
         timingGpu = timingGpu + optionalLong.getAsLong() / 1000000.0;
         if (++timingFrames == 120) {
            KothBase.LOGGER
               .info(
                  "KOTH hand trail: {} ms CPU, {} ms GPU per frame ({} moments on average, {}x{})",
                  new Object[]{
                     String.format(Locale.ROOT, "%.3f", timingCpu / timingFrames),
                     String.format(Locale.ROOT, "%.3f", timingGpu / timingFrames),
                     timingGhosts / timingFrames,
                     width,
                     height
                  }
               );
            timingCpu = 0.0;
            timingGpu = 0.0;
            timingGhosts = 0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private static void fail(Throwable error) {
      String errorText = error.toString();
      if (!errorText.equals(lastError)) {
         lastError = errorText;
         KothBase.LOGGER.error("KOTH hand trail failed", error);
      }
   }

   static {
      for (int index = 0; index < 160; index++) {
         ghosts[index] = new Matrix4f();
      }
   }

   public interface SweepPose {
      void apply(float fraction, Matrix4f matrix);

      default boolean absolute() {
         return false;
      }
   }
}
