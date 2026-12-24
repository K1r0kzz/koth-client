package dev.koth.visuals.packages.client.outline;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuQuery;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.koth.visuals.hud.animation.Easing;
import dev.koth.visuals.hud.animation.Spring;
import dev.koth.visuals.KothBase;
import dev.koth.visuals.mixin.ClientPlayerInteractionManagerAccessorMixin;
import dev.koth.visuals.module.ModuleManager;
import dev.koth.visuals.render.placeanim.PlaceAnimationRenderer;
import dev.koth.visuals.module.impl.render.BlockOutline;
import dev.koth.visuals.render.RenderPipelines;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.render.state.OutlineRenderState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import dev.koth.visuals.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class BlockOutlineRenderer {
   private static final int MAX_SEGMENTS = 192;
   private static final int MAX_INSTANCES = 8;
   private static final int MAX_BOXES = 16;
   private static final int HEADER_VECTORS = 18;
   private static final int UBO_SIZE = 13472;
   private static final int SEGMENT_FLOATS = 16;
   private static final int INSTANCE_FLOATS = 12;
   private static final int MAX_GHOSTS = 5;
   private static final double GLIDE_REACH = 2.75;
   private static final float GLIDE_STIFFNESS = 620.0F;
   private static final float GLIDE_DAMPING = 2.0F * (float)Math.sqrt(620.0) * 0.85F;
   private static final float CROSSFADE_SECONDS = 0.2F;
   private static final float CORNER_ARM = 0.25F;
   private static final float DASH = 0.125F;
   private static final float SHRINK = 0.9947917F;
   private static final float SHEEN_PERIOD = 4.2F;
   private static final float SHEEN_SWEEP = 1.3F;
   private static final float SHEEN_WIDTH = 0.16F;
   private static final Matrix4f projection = new Matrix4f();
   private static final Matrix4f viewProj = new Matrix4f();
   private static final Matrix4f inverse = new Matrix4f();
   private static long lastNanos;
   @Nullable
   private static ClientWorld lastLevel;
   @Nullable
   private static BlockShape shape;
   @Nullable
   private static BlockShape fromShape;
   @Nullable
   private static BlockPos targetPos;
   private static boolean translucent;
   private static float crossfade = 1.0F;
   private static final double[] glide = new double[6];
   private static final double[] glideVelocity = new double[6];
   private static final double[] glideTarget = new double[6];
   private static final Spring presence = new Spring(0.0F, 420.0F, 41.0F);
   private static final Spring pop = new Spring(1.0F, 380.0F, 23.0F);
   private static float progress;
   private static float flash;
   private static final double[] aim = new double[3];
   private static final int[] aimNormal = new int[3];
   private static float sheenClock;
   private static final List<BlockOutlineRenderer.RippleShape> ghosts = new ArrayList<>();
   @Nullable
   private static BlockPos breakingPos;
   @Nullable
   private static BlockShape breakingShape;
   @Nullable
   private static BlockPos usePos;
   @Nullable
   private static BlockState useState;
   @Nullable
   private static BlockState useNextState;
   private static final float[] segments = new float[3072];
   private static final float[] instances = new float[96];
   private static final float[] boxes = new float[128];
   private static int segmentCount;
   private static int instanceCount;
   private static int boxCount;
   private static float rectMinX;
   private static float rectMinY;
   private static float rectMaxX;
   private static float rectMaxY;
   private static int width;
   private static int height;
   private static final Vector4f clipA = new Vector4f();
   private static final Vector4f clipB = new Vector4f();
   private static final Vector4f clipBiased = new Vector4f();
   private static GpuBuffer uniforms;
   private static ByteBuffer staging;
   private static String lastError;
   private static boolean timing;
   private static GpuQuery pendingQuery;
   private static double timingMillis;
   private static int timingFrames;

   private BlockOutlineRenderer() {
   }

   public static void beginFrame(Matrix4fc matrix4fc) {
      projection.set(matrix4fc);
   }

   public static void extract(@Nullable OutlineRenderState outlineRenderState) {
      long nowNanos = System.nanoTime();
      float deltaSeconds = lastNanos != 0L && nowNanos - lastNanos < 500000000L ? Math.min((float)(nowNanos - lastNanos) / 1.0E9F, 0.1F) : 0.0F;
      lastNanos = nowNanos;
      BlockOutline blockOutline = ModuleManager.BLOCK_OUTLINE;
      MinecraftClient client = MinecraftClient.getInstance();
      if (!blockOutline.enabled() || client.world != lastLevel) {
         lastLevel = client.world;
         reset();
         if (!blockOutline.enabled()) {
            return;
         }
      }

      float deltaTime = deltaSeconds * blockOutline.speed.floatValue();
      BlockShape breakingShape = outlineRenderState == null ? null : BlockShape.of(outlineRenderState.shape());
      boolean appeared = false;
      if (outlineRenderState != null && breakingShape != null) {
         BlockPos pos = outlineRenderState.pos();
         bounds(glideTarget, pos, breakingShape);
         PlaceAnimationRenderer.follow(pos, glideTarget);
         boolean targetChanged = !pos.equals(targetPos);
         if (shape == null) {
            appear();
            appeared = true;
         } else if (targetChanged || !breakingShape.sameAs(shape)) {
            boolean glideEnabled = blockOutline.glide.enabled();
            if (glideEnabled && distance(glide, glideTarget) <= 2.75) {
               if (!breakingShape.sameAs(shape)) {
                  fromShape = shape;
                  crossfade = 0.0F;
               }
            } else {
               if (glideEnabled) {
                  addGhost(BlockOutlineRenderer.RippleShape.fade(shape, glide, presence.value() * pop.value()));
                  presence.snap(0.0F);
                  pop.snap(0.92F).target(1.0F);
               }

               snapGlide();
               fromShape = null;
               crossfade = 1.0F;
            }
         }

         if (targetChanged) {
            progress = 0.0F;
         }

         targetPos = pos.toImmutable();
         shape = breakingShape;
         translucent = outlineRenderState.isTranslucent();
         presence.target(1.0F);
      } else {
         presence.target(0.0F);
         if (presence.value() < 0.004F) {
            shape = null;
            fromShape = null;
            targetPos = null;
         }
      }

      if (client.crosshairTarget instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK && shape != null && outlineRenderState != null) {
         Vec3d position = blockHitResult.getPos();
         float aimLerp = appeared ? 1.0F : 1.0F - (float)Math.exp(-deltaSeconds * 30.0);
         aim[0] = aim[0] + (position.x - aim[0]) * aimLerp;
         aim[1] = aim[1] + (position.y - aim[1]) * aimLerp;
         aim[2] = aim[2] + (position.z - aim[2]) * aimLerp;
         Direction side = blockHitResult.getSide();
         aimNormal[0] = side.getOffsetX();
         aimNormal[1] = side.getOffsetY();
         aimNormal[2] = side.getOffsetZ();
      }

      float breakProgress = 0.0F;
      ClientPlayerInteractionManager interactionManager = client.interactionManager;
      if (blockOutline.mining.enabled() && interactionManager != null && targetPos != null && outlineRenderState != null) {
         ClientPlayerInteractionManagerAccessorMixin extractInteractionManager = (ClientPlayerInteractionManagerAccessorMixin)interactionManager;
         if (targetPos.equals(extractInteractionManager.kothv$destroyBlockPos())) {
            breakProgress = Math.clamp(extractInteractionManager.kothv$destroyProgress(), 0.0F, 1.0F);
         }
      }

      progress = progress + (breakProgress - progress) * (1.0F - (float)Math.exp(-deltaSeconds * (breakProgress > progress ? 14.0 : 9.0)));
      stepGlide(deltaTime);
      presence.update(deltaTime);
      pop.update(deltaTime);
      crossfade = Math.min(1.0F, crossfade + deltaTime / 0.2F);
      if (crossfade >= 1.0F) {
         fromShape = null;
      }

      flash = flash * (float)Math.exp(-deltaTime * 5.0);
      sheenClock += deltaTime;
      if (sheenClock > 4.2F) {
         sheenClock -= 4.2F;
      }

      ghosts.removeIf(ghost -> (ghost.age += deltaTime) >= ghost.duration);
   }

   public static boolean render(boolean translucentPass, Vec3d position) {
      BlockOutline blockOutline = ModuleManager.BLOCK_OUTLINE;
      if (!blockOutline.enabled() || !RenderSystem.getDevice().precompilePipeline(RenderPipelines.OUTLINE).isValid()) {
         return false;
      } else if (translucentPass != translucent) {
         return true;
      } else {
         try {
            draw(blockOutline, position);
            return true;
         } catch (Throwable error) {
            String errorText = error.toString();
            if (!errorText.equals(lastError)) {
               lastError = errorText;
               KothBase.LOGGER.error("KOTH block outline failed, showing vanilla's", error);
            }

            return false;
         }
      }
   }

   public static void beforeBreak(BlockPos pos) {
      breakingPos = null;
      breakingShape = null;
      BlockOutline blockOutline = ModuleManager.BLOCK_OUTLINE;
      MinecraftClient client = MinecraftClient.getInstance();
      if (blockOutline.enabled() && blockOutline.feedback.enabled() && client.world != null && client.player != null) {
         BlockState blockState = client.world.getBlockState(pos);
         if (!blockState.isAir()) {
            breakingShape = BlockShape.of(blockState.getOutlineShape(client.world, pos, ShapeContext.of(client.player)));
            breakingPos = pos.toImmutable();
         }
      }
   }

   public static void afterBreak(BlockPos pos, boolean success) {
      if (success && breakingShape != null && pos.equals(breakingPos)) {
         double[] boxBounds = new double[6];
         bounds(boxBounds, pos, breakingShape);
         addGhost(BlockOutlineRenderer.RippleShape.ripple(breakingShape, boxBounds));
      }

      breakingPos = null;
      breakingShape = null;
   }

   public static void beforeUse(BlockHitResult blockHitResult) {
      MinecraftClient client = MinecraftClient.getInstance();
      usePos = null;
      if (client.world != null && ModuleManager.BLOCK_OUTLINE.enabled() && ModuleManager.BLOCK_OUTLINE.feedback.enabled()) {
         usePos = blockHitResult.getBlockPos().toImmutable();
         useState = client.world.getBlockState(usePos);
         useNextState = client.world.getBlockState(usePos.offset(blockHitResult.getSide()));
      }
   }

   public static void afterUse(BlockHitResult blockHitResult, ActionResult actionResult) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (usePos != null
         && client.world != null
         && actionResult.isAccepted()
         && (client.world.getBlockState(usePos) != useState || client.world.getBlockState(usePos.offset(blockHitResult.getSide())) != useNextState)) {
         flash = 1.0F;
      }

      usePos = null;
      useState = null;
      useNextState = null;
   }

   private static void appear() {
      snapGlide();
      presence.snap(0.0F).target(1.0F);
      pop.snap(0.9F).target(1.0F);
      fromShape = null;
      crossfade = 1.0F;
      progress = 0.0F;
      sheenClock = -0.12F;
   }

   private static void reset() {
      shape = null;
      fromShape = null;
      targetPos = null;
      ghosts.clear();
      presence.snap(0.0F);
      pop.snap(1.0F);
      progress = 0.0F;
      flash = 0.0F;
      crossfade = 1.0F;
   }

   private static void bounds(double[] out, BlockPos pos, BlockShape breakingShape) {
      out[0] = pos.getX() + (breakingShape.minX + breakingShape.maxX) * 0.5;
      out[1] = pos.getY() + (breakingShape.minY + breakingShape.maxY) * 0.5;
      out[2] = pos.getZ() + (breakingShape.minZ + breakingShape.maxZ) * 0.5;
      out[3] = breakingShape.sizeX() * 0.5;
      out[4] = breakingShape.sizeY() * 0.5;
      out[5] = breakingShape.sizeZ() * 0.5;
   }

   private static void snapGlide() {
      System.arraycopy(glideTarget, 0, glide, 0, 6);
      Arrays.fill(glideVelocity, 0.0);
   }

   private static void stepGlide(float dt) {
      while (dt > 0.0F) {
         float step = Math.min(dt, 0.004166667F);

         for (int i = 0; i < 6; i++) {
            double acceleration = -620.0 * (glide[i] - glideTarget[i]) - GLIDE_DAMPING * glideVelocity[i];
            glideVelocity[i] = glideVelocity[i] + acceleration * step;
            glide[i] = glide[i] + glideVelocity[i] * step;
         }

         dt -= step;
      }
   }

   private static double distance(double[] from, double[] to) {
      double dx = from[0] - to[0];
      double dy = from[1] - to[1];
      double dz = from[2] - to[2];
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }

   private static void addGhost(BlockOutlineRenderer.RippleShape ghost) {
      if (ghosts.size() >= 5) {
         ghosts.removeFirst();
      }

      ghosts.add(ghost);
   }

   private static float sheenBand() {
      return !(sheenClock < 0.0F) && !(sheenClock > 1.3F) ? -0.35F + 1.7F * Easing.SINE_IN_OUT.apply(sheenClock / 1.3F) : -10.0F;
   }

   private static void draw(BlockOutline blockOutline, Vec3d position) {
      Framebuffer framebuffer = MinecraftClient.getInstance().getFramebuffer();
      GpuTextureView colorView = framebuffer.getColorAttachmentView();
      GpuTextureView depthView = framebuffer.getDepthAttachmentView();
      if (colorView != null && depthView != null) {
         width = framebuffer.textureWidth;
         height = framebuffer.textureHeight;
         viewProj.set(projection).mul(RenderSystem.getModelViewMatrix());
         viewProj.invert(inverse);
         segmentCount = 0;
         instanceCount = 0;
         boxCount = 0;
         rectMinY = Float.POSITIVE_INFINITY;
         rectMinX = Float.POSITIVE_INFINITY;
         rectMaxY = Float.NEGATIVE_INFINITY;
         rectMaxX = Float.NEGATIVE_INFINITY;
         float presenceValue = presence.value();
         boolean drawBoxes = blockOutline.fill.get() > 0.0 || blockOutline.aimLight.get() > 0.0 || progress > 0.001F;
         if (shape != null && presenceValue > 0.004F) {
            float fadeIn = fromShape == null ? 1.0F : Easing.SMOOTHSTEP.apply(Math.min(1.0F, crossfade * 2.0F));
            float fadeOut = Easing.SMOOTHSTEP.apply(Math.min(1.0F, 2.0F - crossfade * 2.0F));
            float scale = pop.value() * (1.0F - 0.02F * progress);
            addInstance(shape, glide, scale, presenceValue * fadeIn, 0.0F, progress > 0.001F ? 1.0F : 0.0F, flash, position, drawBoxes);
            if (fromShape != null) {
               addInstance(fromShape, glide, scale, presenceValue * fadeOut, 0.0F, 0.0F, flash, position, false);
            }
         }

         for (int ghostIndex = ghosts.size() - 1; ghostIndex >= 0; ghostIndex--) {
            BlockOutlineRenderer.RippleShape ghost = ghosts.get(ghostIndex);
            float life = ghost.age / ghost.duration;
            addInstance(ghost.shape, ghost.bounds, ghost.scale(life), ghost.alpha(life), ghost.heat(life), 0.0F, 0.0F, position, false);
         }

         if (segmentCount != 0) {
            float pixelScale = Math.max(0.75F, height / 1080.0F);
            float halfWidth = blockOutline.width.floatValue() * 0.5F * pixelScale;
            float glowSpread = (7.0F + 2.0F * blockOutline.width.floatValue()) * pixelScale;
            float margin = halfWidth + glowSpread + 2.0F;
            float minX = Math.max(0.0F, rectMinX - margin);
            float minY = Math.max(0.0F, rectMinY - margin);
            float maxX = Math.min((float)width, rectMaxX + margin);
            float maxY = Math.min((float)height, rectMaxY + margin);
            if (!(minX >= maxX) && !(minY >= maxY)) {
               if (uniforms == null) {
                  uniforms = RenderSystem.getDevice().createBuffer(() -> "KOTH block outline", 136, 13472L);
                  staging = MemoryUtil.memAlloc(13472);
               }

               int colorA = blockOutline.color.argb();
               int colorB = blockOutline.gradient.enabled() ? blockOutline.secondColor.argb() : colorA;
               Std140Builder putVec = Std140Builder.intoBuffer(staging.clear())
                  .putMat4f(viewProj)
                  .putMat4f(inverse)
                  .putVec4(minX / width * 2.0F - 1.0F, minY / height * 2.0F - 1.0F, maxX / width * 2.0F - 1.0F, maxY / height * 2.0F - 1.0F)
                  .putVec4(width, height, pixelScale, 0.0F)
                  .putVec4(channel(colorA, 16), channel(colorA, 8), channel(colorA, 0), channel(colorA, 24))
                  .putVec4(channel(colorB, 16), channel(colorB, 8), channel(colorB, 0), channel(colorB, 24))
                  .putVec4(halfWidth, glowSpread, blockOutline.glow.floatValue(), blockOutline.corners() ? 0.25F : 0.0F)
                  .putVec4(blockOutline.fill.floatValue(), blockOutline.aimLight.floatValue(), blockOutline.hiddenEdges.enabled() ? 0.4F : 0.0F, blockOutline.shimmer.floatValue())
                  .putVec4((float)(aim[0] - position.x), (float)(aim[1] - position.y), (float)(aim[2] - position.z), shape != null ? 1.0F : 0.0F)
                  .putVec4(aimNormal[0], aimNormal[1], aimNormal[2], progress)
                  .putVec4(sheenBand(), 0.16F, 0.125F, 0.0F)
                  .putVec4(segmentCount, boxCount, 0.0F, 0.0F);

               for (int i = 0; i < 24; i++) {
                  putVec.putVec4(instances[i * 4], instances[i * 4 + 1], instances[i * 4 + 2], instances[i * 4 + 3]);
               }

               for (int j = 0; j < 32; j++) {
                  putVec.putVec4(boxes[j * 4], boxes[j * 4 + 1], boxes[j * 4 + 2], boxes[j * 4 + 3]);
               }

               for (int k = 0; k < segmentCount * 4; k++) {
                  putVec.putVec4(segments[k * 4], segments[k * 4 + 1], segments[k * 4 + 2], segments[k * 4 + 3]);
               }

               CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
               commandEncoder.writeToBuffer(uniforms.slice(), putVec.get());
               GpuQuery gpuQuery = timing ? beginTiming(commandEncoder) : null;

               try {
                  RenderPass renderPass = commandEncoder.createRenderPass(() -> "KOTH block outline", colorView, OptionalInt.empty());

                  try {
                     renderPass.setPipeline(RenderPipelines.OUTLINE);
                     RenderSystem.bindDefaultUniforms(renderPass);
                     renderPass.setUniform("KothOutline", uniforms);
                     renderPass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                     renderPass.draw(0, 6);
                  } catch (Throwable error) {
                     if (renderPass != null) {
                        try {
                           renderPass.close();
                        } catch (Throwable closeFailure) {
                           error.addSuppressed(closeFailure);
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
            }
         }
      }
   }

   public static void setTiming(boolean enabled) {
      timing = enabled;
      timingMillis = 0.0;
      timingFrames = 0;
   }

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
                  "KOTH block outline: {} ms GPU per frame ({} edges, {}x{})",
                  new Object[]{String.format(Locale.ROOT, "%.3f", timingMillis / timingFrames), segmentCount, width, height}
               );
            timingMillis = 0.0;
            timingFrames = 0;
         }
      }

      return commandEncoder.timerQueryBegin();
   }

   private static void addInstance(BlockShape shape, double[] center, float scale, float alpha, float heat, float mining, float flash, Vec3d position, boolean writeBoxes) {
      if (instanceCount < 8 && !(alpha <= 0.004F)) {
         int instanceIndex = instanceCount;
         float scaleX = stretch(center[3], shape.sizeX()) * scale;
         float scaleY = stretch(center[4], shape.sizeY()) * scale;
         float scaleZ = stretch(center[5], shape.sizeZ()) * scale;
         double offsetX = center[0] - (shape.minX + shape.maxX) * 0.5 * scaleX - position.x;
         double offsetY = center[1] - (shape.minY + shape.maxY) * 0.5 * scaleY - position.y;
         double offsetZ = center[2] - (shape.minZ + shape.maxZ) * 0.5 * scaleZ - position.z;
         int startSegment = segmentCount;
         float[] edges = shape.edges;

         for (int edgeOffset = 0; edgeOffset < edges.length && segmentCount < 192; edgeOffset += 6) {
            segment(
               (float)(edges[edgeOffset] * scaleX + offsetX),
               (float)(edges[edgeOffset + 1] * scaleY + offsetY),
               (float)(edges[edgeOffset + 2] * scaleZ + offsetZ),
               (float)(edges[edgeOffset + 3] * scaleX + offsetX),
               (float)(edges[edgeOffset + 4] * scaleY + offsetY),
               (float)(edges[edgeOffset + 5] * scaleZ + offsetZ),
               instanceIndex
            );
         }

         if (segmentCount != startSegment || writeBoxes) {
            instanceCount++;
            int base = instanceIndex * 12;
            instances[base] = (float)(shape.minX * scaleX + offsetX);
            instances[base + 1] = (float)(shape.minY * scaleY + offsetY);
            instances[base + 2] = (float)(shape.minZ * scaleZ + offsetZ);
            instances[base + 3] = alpha;
            instances[base + 4] = (float)(shape.maxX * scaleX + offsetX);
            instances[base + 5] = (float)(shape.maxY * scaleY + offsetY);
            instances[base + 6] = (float)(shape.maxZ * scaleZ + offsetZ);
            instances[base + 7] = heat;
            instances[base + 8] = mining;
            instances[base + 9] = flash;
            instances[base + 10] = 0.0F;
            instances[base + 11] = 0.0F;
            if (writeBoxes && instanceIndex == 0) {
               float[] boxOffsets = shape.boxes;

               for (int boxOffset = 0; boxOffset < boxOffsets.length && boxCount < 16; boxOffset += 6) {
                  int boxBase = boxCount++ * 8;
                  boxes[boxBase] = (float)(boxOffsets[boxOffset] * scaleX + offsetX);
                  boxes[boxBase + 1] = (float)(boxOffsets[boxOffset + 1] * scaleY + offsetY);
                  boxes[boxBase + 2] = (float)(boxOffsets[boxOffset + 2] * scaleZ + offsetZ);
                  boxes[boxBase + 4] = (float)(boxOffsets[boxOffset + 3] * scaleX + offsetX);
                  boxes[boxBase + 5] = (float)(boxOffsets[boxOffset + 4] * scaleY + offsetY);
                  boxes[boxBase + 6] = (float)(boxOffsets[boxOffset + 5] * scaleZ + offsetZ);
               }
            }
         }
      }
   }

   private static float stretch(double halfExtent, float size) {
      return size > 1.0E-5F ? (float)(halfExtent / (size * 0.5F)) : 1.0F;
   }

   private static void segment(float startX, float startY, float startZ, float endX, float endY, float endZ, int instanceIndex) {
      viewProj.transform(clipA.set(startX, startY, startZ, 1.0F));
      viewProj.transform(clipB.set(endX, endY, endZ, 1.0F));
      float near = 1.0E-4F;
      float depthStart = clipA.z + clipA.w;
      float depthEnd = clipB.z + clipB.w;
      if (!(depthStart < 1.0E-4F) || !(depthEnd < 1.0E-4F)) {
         if (depthStart < 1.0E-4F) {
            float tStart = (1.0E-4F - depthStart) / (depthEnd - depthStart);
            startX += (endX - startX) * tStart;
            startY += (endY - startY) * tStart;
            startZ += (endZ - startZ) * tStart;
            clipA.lerp(clipB, tStart);
         } else if (depthEnd < 1.0E-4F) {
            float tEnd = (1.0E-4F - depthEnd) / (depthStart - depthEnd);
            endX += (startX - endX) * tEnd;
            endY += (startY - endY) * tEnd;
            endZ += (startZ - endZ) * tEnd;
            clipB.lerp(clipA, tEnd);
         }

         float screenStartX = (clipA.x / clipA.w * 0.5F + 0.5F) * width;
         float screenStartY = (clipA.y / clipA.w * 0.5F + 0.5F) * height;
         float screenEndX = (clipB.x / clipB.w * 0.5F + 0.5F) * width;
         float screenEndY = (clipB.y / clipB.w * 0.5F + 0.5F) * height;
         rectMinX = Math.min(rectMinX, Math.min(screenStartX, screenEndX));
         rectMinY = Math.min(rectMinY, Math.min(screenStartY, screenEndY));
         rectMaxX = Math.max(rectMaxX, Math.max(screenStartX, screenEndX));
         rectMaxY = Math.max(rectMaxY, Math.max(screenStartY, screenEndY));
         int base = segmentCount++ * 16;
         segments[base] = screenStartX;
         segments[base + 1] = screenStartY;
         segments[base + 2] = biasedDepth(startX, startY, startZ);
         segments[base + 3] = clipA.w;
         segments[base + 4] = screenEndX;
         segments[base + 5] = screenEndY;
         segments[base + 6] = biasedDepth(endX, endY, endZ);
         segments[base + 7] = clipB.w;
         segments[base + 8] = startX;
         segments[base + 9] = startY;
         segments[base + 10] = startZ;
         segments[base + 11] = instanceIndex;
         segments[base + 12] = endX;
         segments[base + 13] = endY;
         segments[base + 14] = endZ;
         float dx = endX - startX;
         float dy = endY - startY;
         float dz = endZ - startZ;
         segments[base + 15] = (float)Math.sqrt(dx * dx + dy * dy + dz * dz);
      }
   }

   private static float biasedDepth(float x, float y, float z) {
      viewProj.transform(clipBiased.set(x * 0.9947917F, y * 0.9947917F, z * 0.9947917F, 1.0F));
      return clipBiased.z / clipBiased.w * 0.5F + 0.5F;
   }

   private static float channel(int color, int shift) {
      return (color >>> shift & 0xFF) / 255.0F;
   }

   private static final class RippleShape {
      final BlockShape shape;
      final double[] bounds;
      final float duration;
      final float startAlpha;
      final boolean ripple;
      float age;

      private RippleShape(BlockShape shape, double[] bounds, float duration, float startAlpha, boolean ripple) {
         this.shape = shape;
         this.bounds = bounds;
         this.duration = duration;
         this.startAlpha = startAlpha;
         this.ripple = ripple;
      }

      static BlockOutlineRenderer.RippleShape fade(BlockShape shape, double[] bounds, float alpha) {
         return new BlockOutlineRenderer.RippleShape(shape, bounds.clone(), 0.2F, alpha, false);
      }

      static BlockOutlineRenderer.RippleShape ripple(BlockShape shape, double[] bounds) {
         return new BlockOutlineRenderer.RippleShape(shape, bounds, 0.55F, 1.0F, true);
      }

      float alpha(float progress) {
         return this.ripple ? this.startAlpha * (1.0F - progress) * (1.0F - progress) : this.startAlpha * (1.0F - Easing.SMOOTHSTEP.apply(progress));
      }

      float scale(float progress) {
         return this.ripple ? 1.0F + 0.16F * Easing.EXPO_OUT.apply(progress) : 1.0F - 0.05F * Easing.CUBIC_OUT.apply(progress);
      }

      float heat(float progress) {
         return this.ripple ? 1.0F - 0.5F * progress : 0.0F;
      }
   }
}
