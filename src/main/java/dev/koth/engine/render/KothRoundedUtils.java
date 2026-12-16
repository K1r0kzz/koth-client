package dev.koth.engine.render;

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
import com.mojang.blaze3d.systems.RenderPass.RenderObject;
import com.mojang.blaze3d.systems.RenderSystem.ShapeIndexBuffer;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat.DrawMode;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import dev.koth.engine.core.Module;
import dev.koth.engine.mixins.AccessorGlCommandEncoder;
import java.nio.ByteBuffer;
import java.util.Collection;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.BuiltBuffer.DrawParameters;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

public final class KothRoundedUtils {
   private static boolean kothRoundedActive;
   private static GpuSampler sampler;
   public static final RenderPipeline buildValid = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothengine", "pipeline/ambient"))
      .withVertexShader(Identifier.of("kothengine", "core/koth_ambient"))
      .withFragmentShader(Identifier.of("kothengine", "core/koth_ambient"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withUniform("KothAmbient", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   public static final RenderPipeline buildCrosshairFramebuffer = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothengine", "pipeline/crosshair"))
      .withVertexShader(Identifier.of("kothengine", "core/koth_crosshair"))
      .withFragmentShader(Identifier.of("kothengine", "core/koth_crosshair"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withUniform("KothCrosshair", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static float kothRoundedBoundRectRounded;
   private static GpuTextureView attachmentView;
   private static float boundScale;
   public static final RenderPipeline buildRectRounded = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothengine", "pipeline/rounded_rect"))
      .withVertexShader(Identifier.of("kothengine", "core/rounded_rect"))
      .withFragmentShader(Identifier.of("kothengine", "core/rounded_rect"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withUniform("KothRoundedRect", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static int indexCount;
   private static float kothRoundedBound2RectRounded;
   public static final RenderPipeline rectRoundedRenderPipeline = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothengine", "pipeline/rounded_rect_glow"))
      .withVertexShader(Identifier.of("kothengine", "core/rounded_rect_glow"))
      .withFragmentShader(Identifier.of("kothengine", "core/rounded_rect_glow"))
      .withVertexFormat(VertexFormats.POSITION, DrawMode.QUADS)
      .withUniform("KothRoundedRectGlow", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   public static final RenderPipeline build = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothengine", "pipeline/textured"))
      .withVertexShader(Identifier.of("kothengine", "core/koth_textured"))
      .withFragmentShader(Identifier.of("kothengine", "core/koth_textured"))
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
      .withUniform("KothTextured", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   public static final RenderPipeline buildTextureColor = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothengine", "pipeline/textured_rounded"))
      .withVertexShader(Identifier.of("kothengine", "core/koth_textured_rounded"))
      .withFragmentShader(Identifier.of("kothengine", "core/koth_textured_rounded"))
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
      .withUniform("KothRoundedTex", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static int pendingScissorCount;
   private static GpuTextureView attachmentView4SamplerView;
   private static GpuSampler samplerSamplerLinear;
   public static final RenderPipeline buildMsdfKoth = RenderPipeline.builder(new Snippet[0])
      .withLocation(Identifier.of("kothengine", "pipeline/msdf_text"))
      .withVertexShader(Identifier.of("kothengine", "core/koth_msdf_text"))
      .withFragmentShader(Identifier.of("kothengine", "core/koth_msdf_text"))
      .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, DrawMode.QUADS)
      .withUniform("KothMsdf", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static int bufferCloseCount;
   private static float boundOffset;
   public static float scaledWidth = 0.0F;
   private static float rectRoundedAmount;
   public static float scaledHeight = 0.0F;
   public static float panelOverlayAmount = 1.0F;
   private static boolean samplerViewActive;
   private static final KothRoundedUtils.Pending[] msdfGpuTextureHelpers = new KothRoundedUtils.Pending[512];
   private static final KothRoundedUtils.ScissorProbe SCISSOR_PROBE = new KothRoundedUtils.ScissorProbe();
   private static final Supplier<String> SUPPLIER = () -> "koth_batch";

   public static boolean canFlag(Matrix4f matrix) {
      float kothRoundedValue = 1.0E-5F;
      return Math.abs(matrix.m01()) <= 1.0E-5F
         && Math.abs(matrix.m10()) <= 1.0E-5F
         && Math.abs(matrix.m03()) <= 1.0E-5F
         && Math.abs(matrix.m13()) <= 1.0E-5F
         && Math.abs(matrix.m33() - 1.0F) <= 1.0E-5F
         && matrix.m00() > 1.0E-5F
         && matrix.m11() > 1.0E-5F;
   }

   public static int getPanelOverlay(int panelOverlayValue) {
      int panelOverlayFactor = panelOverlayValue >>> 24 & 0xFF;
      int panelOverlayBound = Math.round(panelOverlayFactor * panelOverlayAmount);
      return Math.max(0, Math.min(255, panelOverlayBound)) << 24 | panelOverlayValue & 16777215;
   }

   public static void handleTextureColor(
      Matrix4f matrix4f,
      float textureColorValue,
      float randomValue,
      float textureColorValue3,
      float textureColorValue4,
      float textureColorValue5,
      float textureColorValue6,
      float textureColorValue7,
      float textureColorValue8,
      GpuTextureView gpuTextureView,
      float kothLicenseLimit,
      float textureColorLimit
   ) {
      if (gpuTextureView != null) {
         ByteBuffer framebufferWindow = getFramebufferWindow(matrix4f, textureColorValue, randomValue, textureColorValue3, textureColorValue4, kothLicenseLimit);
         float textureColorValue10 = panelOverlayAmount * (textureColorLimit < 0.0F ? 0.0F : (textureColorLimit > 1.0F ? 1.0F : textureColorLimit));
         BufferBuilder begin = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
         begin.vertex(matrix4f, textureColorValue, textureColorValue4, 0.0F)
            .texture(textureColorValue5, textureColorValue8)
            .color(1.0F, 1.0F, 1.0F, textureColorValue10);
         begin.vertex(matrix4f, textureColorValue3, textureColorValue4, 0.0F)
            .texture(textureColorValue7, textureColorValue8)
            .color(1.0F, 1.0F, 1.0F, textureColorValue10);
         begin.vertex(matrix4f, textureColorValue3, randomValue, 0.0F)
            .texture(textureColorValue7, textureColorValue6)
            .color(1.0F, 1.0F, 1.0F, textureColorValue10);
         begin.vertex(matrix4f, textureColorValue, randomValue, 0.0F)
            .texture(textureColorValue5, textureColorValue6)
            .color(1.0F, 1.0F, 1.0F, textureColorValue10);
         handleBufferClose(begin.end(), buildTextureColor, "koth_frost", "KothRoundedTex", framebufferWindow, gpuTextureView, getSamplerLinear());
      }
   }

   public static void updateRenderThread() {
      if (pendingScissorCount != 0
         && !samplerViewActive
         && RenderSystem.isOnRenderThread()
         && !(
            RenderSystem.getDevice().createCommandEncoder() instanceof AccessorGlCommandEncoder accessorGlCommandEncoder
               && accessorGlCommandEncoder.kothRenderPassOpen()
         )) {
         updateSamplerView();
      }
   }

   public static void handleCrosshairFramebuffer(
      Matrix4f matrix4f,
      float crosshairFramebufferValue,
      float matrixStackValue,
      float peekPositionLimit,
      float crosshairFramebufferValue4,
      int crosshairFramebufferValue5,
      int halfBboxValue,
      float crosshairFramebufferValue7,
      float crosshairFramebufferValue8,
      float crosshairFramebufferValue9,
      float crosshairFramebufferValue10,
      float crosshairFramebufferValue11,
      float crosshairFramebufferValue12,
      float crosshairFramebufferValue13,
      float crosshairFramebufferValue14,
      float crosshairFramebufferValue15,
      float crosshairFramebufferValue16,
      float crosshairFramebufferValue17,
      float crosshairFramebufferValue18,
      float panelSamplerValue,
      float crosshairFramebufferValue20,
      float crosshairFramebufferValue21,
      float crosshairFramebufferValue22,
      float crosshairFramebufferValue23,
      float crosshairFramebufferValue24
   ) {
      ByteBuffer order = DynMappableUtils.getOrder(96);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      order.putFloat(8, Module.mc.getWindow().getFramebufferWidth());
      order.putFloat(12, Module.mc.getWindow().getFramebufferHeight());
      order.putFloat(16, crosshairFramebufferValue7);
      order.putFloat(20, crosshairFramebufferValue8);
      order.putFloat(24, crosshairFramebufferValue9);
      order.putFloat(28, crosshairFramebufferValue10);
      order.putFloat(32, crosshairFramebufferValue17);
      order.putFloat(36, crosshairFramebufferValue18);
      order.putFloat(40, panelSamplerValue);
      order.putFloat(44, crosshairFramebufferValue20);
      order.putFloat(48, crosshairFramebufferValue21);
      order.putFloat(52, crosshairFramebufferValue22);
      order.putFloat(56, crosshairFramebufferValue23);
      order.putFloat(60, crosshairFramebufferValue24);
      order.putFloat(64, crosshairFramebufferValue11);
      order.putFloat(68, crosshairFramebufferValue12);
      order.putFloat(72, crosshairFramebufferValue15);
      order.putFloat(76, crosshairFramebufferValue13);
      order.putFloat(80, crosshairFramebufferValue14);
      order.putFloat(84, crosshairFramebufferValue16);
      order.putInt(88, crosshairFramebufferValue5);
      order.putInt(92, halfBboxValue);
      handleVertexShader(
         buildCrosshairFramebuffer,
         "KothCrosshair",
         order,
         matrix4f,
         crosshairFramebufferValue,
         matrixStackValue,
         peekPositionLimit,
         crosshairFramebufferValue4
      );
   }

   public static void handle(
      Matrix4f matrix4f,
      float kothRoundedValue,
      float matrixStackValue,
      float peekPositionLimit,
      float kothRoundedValue4,
      float rectRoundedFactor,
      float kothRoundedValue6,
      float kothRoundedValue7,
      float kothRoundedValue8,
      float kothRoundedValue9,
      float kothRoundedValue10,
      float panelSamplerValue,
      float kothRoundedValue12,
      float kothRoundedValue13
   ) {
      handleRectRounded(
         matrix4f,
         kothRoundedValue,
         matrixStackValue,
         peekPositionLimit,
         kothRoundedValue4,
         rectRoundedFactor,
         kothRoundedValue6,
         kothRoundedValue7,
         kothRoundedValue8,
         kothRoundedValue9,
         0.0F,
         kothRoundedValue10,
         panelSamplerValue,
         kothRoundedValue12,
         kothRoundedValue13
      );
   }

   public static void handleRectRounded(
      Matrix4f matrix,
      float rectRoundedValue,
      float matrixStackValue,
      float peekPositionLimit,
      float rectRoundedValue4,
      float rectRoundedFactor,
      float rectRoundedFactor2,
      float rectRoundedValue5,
      float rectRoundedValue6,
      float rectRoundedValue7,
      float rectRoundedValue8,
      float rectRoundedValue9,
      float panelSamplerValue,
      float rectRoundedValue11,
      float rectRoundedValue12
   ) {
      if (canAmountMin(matrix)) {
         rectRoundedFactor = rectRoundedFactor * kothRoundedBoundRectRounded + rectRoundedAmount;
         rectRoundedFactor2 = rectRoundedFactor2 * kothRoundedBound2RectRounded + boundOffset;
         rectRoundedValue5 *= kothRoundedBoundRectRounded;
         rectRoundedValue6 *= kothRoundedBound2RectRounded;
         rectRoundedValue7 *= boundScale;
         rectRoundedValue8 *= boundScale;
      }

      ByteBuffer order = DynMappableUtils.getOrder(64);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      order.putFloat(8, Module.mc.getWindow().getFramebufferWidth());
      order.putFloat(12, Module.mc.getWindow().getFramebufferHeight());
      order.putFloat(16, rectRoundedFactor);
      order.putFloat(20, rectRoundedFactor2);
      order.putFloat(24, rectRoundedValue5);
      order.putFloat(28, rectRoundedValue6);
      order.putFloat(32, rectRoundedValue7);
      order.putFloat(36, rectRoundedValue8);
      order.putFloat(48, rectRoundedValue9);
      order.putFloat(52, panelSamplerValue);
      order.putFloat(56, rectRoundedValue11);
      order.putFloat(60, rectRoundedValue12);
      handleVertexShader(buildRectRounded, "KothRoundedRect", order, matrix, rectRoundedValue, matrixStackValue, peekPositionLimit, rectRoundedValue4);
   }

   public static float getPanelOverlay(float panelOverlayLimit) {
      float panelOverlayAmount2 = panelOverlayAmount;
      float panelOverlayFactor = panelOverlayLimit < 0.0F ? 0.0F : (panelOverlayLimit > 1.0F ? 1.0F : panelOverlayLimit);
      panelOverlayAmount = panelOverlayAmount2 * panelOverlayFactor;
      return panelOverlayAmount2;
   }

   public static float getFramebufferHeight() {
      return getHeightWindow() / Module.mc.getWindow().getFramebufferHeight();
   }

   public static void updateRegisterBuild() {
      if (!kothRoundedActive) {
         kothRoundedActive = true;
         RenderPipelines.register(buildRectRounded);
         RenderPipelines.register(rectRoundedRenderPipeline);
         RenderPipelines.register(build);
         RenderPipelines.register(buildTextureColor);
         RenderPipelines.register(buildMsdfKoth);
         RenderPipelines.register(buildCrosshairFramebuffer);
      }
   }

   private static void handleVertexShader(
      RenderPipeline renderPipeline,
      String vertexShaderText,
      ByteBuffer byteBuffer,
      Matrix4f matrix4f,
      float vertexShaderValue,
      float matrixStackValue,
      float peekPositionLimit,
      float vertexShaderValue4
   ) {
      BufferBuilder begin = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION);
      begin.vertex(matrix4f, vertexShaderValue, matrixStackValue, 0.0F);
      begin.vertex(matrix4f, vertexShaderValue, vertexShaderValue4, 0.0F);
      begin.vertex(matrix4f, peekPositionLimit, vertexShaderValue4, 0.0F);
      begin.vertex(matrix4f, peekPositionLimit, matrixStackValue, 0.0F);
      handleBufferClose(begin.end(), renderPipeline, "koth_shader", vertexShaderText, byteBuffer, null, null);
   }

   private static void handleMsdfKoth(BuiltBuffer builtBuffer, GpuTextureView gpuTextureView) {
      ByteBuffer order = DynMappableUtils.getOrder(16);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      handleBufferClose(builtBuffer, buildMsdfKoth, "koth_msdf_text", "KothMsdf", order, gpuTextureView, getSamplerLinear());
   }

   public static void handleTextureView(BuiltBuffer builtBuffer, Identifier id) {
      AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
      handleMsdfKoth(builtBuffer, texture.getGlTextureView());
   }

   public static void handleTextureTextured(BuiltBuffer builtBuffer, Identifier id) {
      AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
      handleTexturedKoth(builtBuffer, texture.getGlTextureView(), build, "koth_textured");
   }

   public static void handlePanelOverlay(float panelOverlay) {
      panelOverlayAmount = panelOverlay;
   }

   private static ByteBuffer getFramebufferWindow(
      Matrix4f matrix, float framebufferWindowValue, float randomValue, float framebufferWindowValue3, float framebufferWindowValue4, float kothLicenseLimit
   ) {
      float framebufferHeight = getFramebufferHeight();
      float framebufferWindowFactor = framebufferWindowValue / framebufferHeight;
      float panelSamplerValue = randomValue / framebufferHeight;
      float framebufferWindowValue6 = (framebufferWindowValue3 - framebufferWindowValue) / framebufferHeight;
      float framebufferWindowValue7 = (framebufferWindowValue4 - randomValue) / framebufferHeight;
      float framebufferWindowValue8 = kothLicenseLimit / framebufferHeight;
      if (canAmountMin(matrix)) {
         framebufferWindowFactor = framebufferWindowFactor * kothRoundedBoundRectRounded + rectRoundedAmount;
         panelSamplerValue = panelSamplerValue * kothRoundedBound2RectRounded + boundOffset;
         framebufferWindowValue6 *= kothRoundedBoundRectRounded;
         framebufferWindowValue7 *= kothRoundedBound2RectRounded;
         framebufferWindowValue8 *= boundScale;
      }

      ByteBuffer order = DynMappableUtils.getOrder(48);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      order.putFloat(8, Module.mc.getWindow().getFramebufferWidth());
      order.putFloat(12, Module.mc.getWindow().getFramebufferHeight());
      order.putFloat(16, framebufferWindowFactor);
      order.putFloat(20, panelSamplerValue);
      order.putFloat(24, framebufferWindowValue6);
      order.putFloat(28, framebufferWindowValue7);
      order.putFloat(32, framebufferWindowValue8);
      return order;
   }

   public static boolean isValid() {
      return RenderSystem.getDevice().precompilePipeline(buildValid).isValid();
   }

   private static boolean canSamplerAttachment(
      RenderPipeline renderPipeline,
      String samplerText,
      GpuBufferSlice gpuBufferSlice,
      DynMappableUtils.Vertices vertices,
      int indexCount2,
      GpuTextureView textureView,
      GpuSampler gpuSampler
   ) {
      if (textureView == null && !renderPipeline.getSamplers().isEmpty()) {
         return false;
      } else {
         Framebuffer framebuffer = Module.mc.getFramebuffer();
         GpuTextureView colorAttachmentView = framebuffer.getColorAttachmentView();
         GpuTextureView depthAttachmentView = framebuffer.getDepthAttachmentView();
         if (colorAttachmentView != null && !colorAttachmentView.isClosed() && (depthAttachmentView == null || !depthAttachmentView.isClosed())) {
            if (pendingScissorCount > 0
               && (pendingScissorCount == 512 || colorAttachmentView != attachmentView || depthAttachmentView != attachmentView4SamplerView)) {
               updateSamplerView();
            }

            attachmentView = colorAttachmentView;
            attachmentView4SamplerView = depthAttachmentView;
            KothRoundedUtils.Pending pending = msdfGpuTextureHelpers[pendingScissorCount];
            if (pending == null) {
               pending = msdfGpuTextureHelpers[pendingScissorCount] = new KothRoundedUtils.Pending();
            }

            pending.renderPipeline = renderPipeline;
            pending.samplerText = samplerText;
            pending.gpuBufferSlice = gpuBufferSlice;
            pending.gpuBuffer = vertices.buffer();
            pending.baseVertex = vertices.baseVertex();
            pending.indexCount = indexCount2;
            pending.textureView = textureView;
            pending.gpuSampler = gpuSampler;
            SCISSOR_PROBE.scissorActive = false;
            MatrixWindowUtils.handleDequeScissor(SCISSOR_PROBE);
            pending.samplerAttachmentActive = SCISSOR_PROBE.scissorActive;
            pending.scissorX = SCISSOR_PROBE.scissorValue;
            pending.samplerValue = SCISSOR_PROBE.scissorProbeValue;
            pending.samplerAttachmentValue = SCISSOR_PROBE.scissorWidth;
            pending.samplerViewValue = SCISSOR_PROBE.samplerAttachmentValue;
            RenderSystem.getSequentialBuffer(DrawMode.QUADS).getIndexBuffer(indexCount2);
            if (indexCount2 > indexCount) {
               indexCount = indexCount2;
            }

            pendingScissorCount++;
            DynMappableUtils.samplerKothCount++;
            return true;
         } else {
            return false;
         }
      }
   }

   public static void handleRectRounded(
      Matrix4f matrix,
      float rectRoundedValue,
      float matrixStackValue,
      float peekPositionLimit,
      float rectRoundedValue4,
      float rectRoundedFactor,
      float panelSamplerValue,
      float rectRoundedValue5,
      float rectRoundedValue6,
      float rectRoundedValue7,
      float rectRoundedValue8,
      float rectRoundedValue9,
      float rectRoundedValue10,
      float rectRoundedValue11,
      float rectRoundedValue12,
      float rectRoundedValue13,
      boolean rectRoundedFlag,
      float rectRoundedFactor3,
      float rectRoundedFactor4,
      float rectRoundedValue14,
      float rectRoundedValue15,
      float rectRoundedValue16,
      float rectRoundedValue17
   ) {
      if (canAmountMin(matrix)) {
         rectRoundedFactor = rectRoundedFactor * kothRoundedBoundRectRounded + rectRoundedAmount;
         panelSamplerValue = panelSamplerValue * kothRoundedBound2RectRounded + boundOffset;
         rectRoundedValue5 *= kothRoundedBoundRectRounded;
         rectRoundedValue6 *= kothRoundedBound2RectRounded;
         rectRoundedValue7 *= boundScale;
         rectRoundedValue12 *= boundScale;
         rectRoundedFactor3 = rectRoundedFactor3 * kothRoundedBoundRectRounded + rectRoundedAmount;
         rectRoundedFactor4 = rectRoundedFactor4 * kothRoundedBound2RectRounded + boundOffset;
         rectRoundedValue14 *= kothRoundedBoundRectRounded;
         rectRoundedValue15 *= kothRoundedBound2RectRounded;
         rectRoundedValue16 *= boundScale;
         rectRoundedValue17 *= boundScale;
      }

      ByteBuffer order = DynMappableUtils.getOrder(112);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      order.putFloat(8, Module.mc.getWindow().getFramebufferWidth());
      order.putFloat(12, Module.mc.getWindow().getFramebufferHeight());
      order.putFloat(16, rectRoundedFactor);
      order.putFloat(20, panelSamplerValue);
      order.putFloat(24, rectRoundedValue5);
      order.putFloat(28, rectRoundedValue6);
      order.putFloat(32, rectRoundedValue7);
      order.putFloat(36, rectRoundedValue12);
      order.putFloat(48, rectRoundedValue8);
      order.putFloat(52, rectRoundedValue9);
      order.putFloat(56, rectRoundedValue10);
      order.putFloat(60, rectRoundedValue11);
      order.putFloat(64, rectRoundedValue13);
      order.putInt(68, rectRoundedFlag ? 1 : 0);
      order.putFloat(80, rectRoundedFactor3);
      order.putFloat(84, rectRoundedFactor4);
      order.putFloat(88, rectRoundedValue14);
      order.putFloat(92, rectRoundedValue15);
      order.putFloat(96, rectRoundedValue16);
      order.putFloat(100, rectRoundedValue17);
      handleVertexShader(
         rectRoundedRenderPipeline, "KothRoundedRectGlow", order, matrix, rectRoundedValue, matrixStackValue, peekPositionLimit, rectRoundedValue4
      );
   }

   public static void update() {
      bufferCloseCount++;
   }

   public static void handleTextureColor(
      Matrix4f matrix4f,
      float textureColorValue,
      float roundOffset,
      float textureColorValue3,
      float textureColorValue4,
      float peekPositionValue,
      float textureColorValue6,
      float textureColorValue7,
      float textureColorValue8,
      Identifier id,
      float textureColorValue9,
      float textureColorValue10,
      float textureColorValue11,
      float textureColorValue12
   ) {
      AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
      GpuTextureView glTextureView = texture.getGlTextureView();
      ByteBuffer order = DynMappableUtils.getOrder(16);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      BufferBuilder begin = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
      begin.vertex(matrix4f, textureColorValue, textureColorValue4, 0.0F)
         .texture(peekPositionValue, textureColorValue8)
         .color(textureColorValue9, textureColorValue10, textureColorValue11, textureColorValue12);
      begin.vertex(matrix4f, textureColorValue3, textureColorValue4, 0.0F)
         .texture(textureColorValue7, textureColorValue8)
         .color(textureColorValue9, textureColorValue10, textureColorValue11, textureColorValue12);
      begin.vertex(matrix4f, textureColorValue3, roundOffset, 0.0F)
         .texture(textureColorValue7, textureColorValue6)
         .color(textureColorValue9, textureColorValue10, textureColorValue11, textureColorValue12);
      begin.vertex(matrix4f, textureColorValue, roundOffset, 0.0F)
         .texture(peekPositionValue, textureColorValue6)
         .color(textureColorValue9, textureColorValue10, textureColorValue11, textureColorValue12);
      handleTexturedKoth(begin.end(), glTextureView, build, "koth_textured");
   }

   private static float getWidthWindow() {
      return scaledWidth > 0.0F ? scaledWidth : (float)Module.mc.getWindow().getFramebufferWidth() / Module.mc.getWindow().getScaleFactor();
   }

   private KothRoundedUtils() {
   }

   public static void handleTextureRounded(
      Matrix4f matrix4f,
      float textureRoundedValue,
      float randomValue,
      float textureRoundedValue3,
      float textureRoundedValue4,
      float textureRoundedValue5,
      float textureRoundedValue6,
      float textureRoundedValue7,
      float textureRoundedValue8,
      Identifier id,
      float kothLicenseLimit
   ) {
      AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
      GpuTextureView glTextureView = texture.getGlTextureView();
      ByteBuffer framebufferWindow = getFramebufferWindow(
         matrix4f, textureRoundedValue, randomValue, textureRoundedValue3, textureRoundedValue4, kothLicenseLimit
      );
      float panelOverlayAmount2 = panelOverlayAmount;
      BufferBuilder begin = Tessellator.getInstance().begin(DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
      begin.vertex(matrix4f, textureRoundedValue, textureRoundedValue4, 0.0F)
         .texture(textureRoundedValue5, textureRoundedValue8)
         .color(1.0F, 1.0F, 1.0F, panelOverlayAmount2);
      begin.vertex(matrix4f, textureRoundedValue3, textureRoundedValue4, 0.0F)
         .texture(textureRoundedValue7, textureRoundedValue8)
         .color(1.0F, 1.0F, 1.0F, panelOverlayAmount2);
      begin.vertex(matrix4f, textureRoundedValue3, randomValue, 0.0F)
         .texture(textureRoundedValue7, textureRoundedValue6)
         .color(1.0F, 1.0F, 1.0F, panelOverlayAmount2);
      begin.vertex(matrix4f, textureRoundedValue, randomValue, 0.0F)
         .texture(textureRoundedValue5, textureRoundedValue6)
         .color(1.0F, 1.0F, 1.0F, panelOverlayAmount2);
      handleBufferClose(begin.end(), buildTextureColor, "koth_textured_rounded", "KothRoundedTex", framebufferWindow, glTextureView, getSamplerNearest());
   }

   private static float getHeightWindow() {
      return scaledHeight > 0.0F ? scaledHeight : (float)Module.mc.getWindow().getFramebufferHeight() / Module.mc.getWindow().getScaleFactor();
   }

   public static void updateBufferCloseCount() {
      if (bufferCloseCount > 0 && --bufferCloseCount == 0) {
         updateSamplerView();
      }
   }

   public static void handle(float kothRoundedValue, Runnable runnable) {
      float panelOverlay = getPanelOverlay(kothRoundedValue);

      try {
         runnable.run();
      } finally {
         handlePanelOverlay(panelOverlay);
      }
   }

   private static GpuSampler getSamplerNearest() {
      if (sampler == null) {
         sampler = RenderSystem.getDevice()
            .createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
      }

      return sampler;
   }

   public static void handle(
      Matrix4f matrix4f,
      float kothRoundedValue,
      float matrixStackValue,
      float peekPositionLimit,
      float kothRoundedValue4,
      float rectRoundedFactor,
      float kothRoundedValue6,
      float kothRoundedValue7,
      float kothRoundedValue8,
      float panelSamplerValue,
      float kothRoundedValue10,
      float kothRoundedValue11,
      float kothRoundedValue12,
      float kothRoundedValue13,
      float kothRoundedValue14,
      float kothRoundedValue15,
      boolean kothRoundedFlag
   ) {
      handleRectRounded(
         matrix4f,
         kothRoundedValue,
         matrixStackValue,
         peekPositionLimit,
         kothRoundedValue4,
         rectRoundedFactor,
         kothRoundedValue6,
         kothRoundedValue7,
         kothRoundedValue8,
         panelSamplerValue,
         kothRoundedValue10,
         kothRoundedValue11,
         kothRoundedValue12,
         kothRoundedValue13,
         kothRoundedValue14,
         kothRoundedValue15,
         kothRoundedFlag,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F
      );
   }

   public static float getPanelOverlay() {
      return panelOverlayAmount;
   }

   public static void handleThreadRender(boolean threadRenderFlag) {
      if (pendingScissorCount != 0 && !samplerViewActive && !threadRenderFlag && RenderSystem.isOnRenderThread()) {
         updateSamplerView();
      }
   }

   private static void handleBufferClose(
      BuiltBuffer builtBuffer,
      RenderPipeline renderPipeline,
      String bufferCloseText,
      String samplerText,
      ByteBuffer byteBuffer,
      GpuTextureView gpuTextureView,
      GpuSampler gpuSampler
   ) {
      BuiltBuffer builtBuffer2 = builtBuffer;

      label72: {
         try {
            DrawParameters drawParameters = builtBuffer2.getDrawParameters();
            DynMappableUtils.Vertices mappableRing = DynMappableUtils.getMappableRing(
               builtBuffer2.getBuffer(), renderPipeline.getVertexFormat().getVertexSize()
            );
            GpuBufferSlice slice = DynMappableUtils.getSlice(byteBuffer);
            if (bufferCloseCount > 0
               && canSamplerAttachment(renderPipeline, samplerText, slice, mappableRing, drawParameters.indexCount(), gpuTextureView, gpuSampler)) {
               break label72;
            }

            ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(drawParameters.indexCount());
            Framebuffer framebuffer = Module.mc.getFramebuffer();
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            RenderPass renderPass = commandEncoder.createRenderPass(
               () -> bufferCloseText, framebuffer.getColorAttachmentView(), OptionalInt.empty(), framebuffer.getDepthAttachmentView(), OptionalDouble.empty()
            );

            try {
               DynMappableUtils.samplerKothCount++;
               renderPass.setPipeline(renderPipeline);
               MatrixWindowUtils.handleDequeScissor(renderPass);
               renderPass.setUniform(samplerText, slice);
               if (gpuTextureView != null) {
                  renderPass.bindTexture("Sampler0", gpuTextureView, gpuSampler);
               }

               renderPass.setVertexBuffer(0, mappableRing.buffer());
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
               renderPass.drawIndexed(mappableRing.baseVertex(), 0, drawParameters.indexCount(), 1);
            } catch (Throwable var20) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable var19) {
                     var20.addSuppressed(var19);
                  }
               }

               throw var20;
            }

            if (renderPass != null) {
               renderPass.close();
            }
         } catch (Throwable var21) {
            if (builtBuffer != null) {
               try {
                  builtBuffer2.close();
               } catch (Throwable var18) {
                  var21.addSuppressed(var18);
               }
            }

            throw var21;
         }

         if (builtBuffer != null) {
            builtBuffer.close();
         }

         return;
      }

      if (builtBuffer != null) {
         builtBuffer.close();
      }
   }

   public static void handleAmbientFramebuffer(
      Matrix4f matrix,
      float ambientFramebufferFactor,
      float matrixStackValue,
      float introsoundFactor,
      float hashHuntBound,
      float wrapDegreesBound,
      float ambientFramebufferFactor6,
      float ambientFramebufferLimit,
      float[] ambientFramebufferValues,
      float[] ambientFramebufferValues2,
      int ambientFramebufferBound
   ) {
      if (!(introsoundFactor <= 0.0F) && !(hashHuntBound <= 0.0F) && !(ambientFramebufferLimit <= 0.0F)) {
         float ambientFramebufferFactor7 = 1.0F / getFramebufferHeight();
         boolean amountMin = canAmountMin(matrix);
         float ambientFramebufferFactor8 = amountMin ? kothRoundedBoundRectRounded : 1.0F;
         float ambientFramebufferFactor9 = amountMin ? kothRoundedBound2RectRounded : 1.0F;
         float ambientFramebufferFactor10 = amountMin ? boundScale : 1.0F;
         float ambientFramebufferValue = amountMin ? rectRoundedAmount : 0.0F;
         float ambientFramebufferValue2 = amountMin ? boundOffset : 0.0F;
         int max2 = Math.max(0, Math.min(6, ambientFramebufferBound));
         ByteBuffer order = DynMappableUtils.getOrder(240);
         order.putFloat(0, getWidthWindow());
         order.putFloat(4, getHeightWindow());
         order.putFloat(8, Module.mc.getWindow().getFramebufferWidth());
         order.putFloat(12, Module.mc.getWindow().getFramebufferHeight());
         order.putFloat(16, ambientFramebufferFactor * ambientFramebufferFactor7 * ambientFramebufferFactor8 + ambientFramebufferValue);
         order.putFloat(20, matrixStackValue * ambientFramebufferFactor7 * ambientFramebufferFactor9 + ambientFramebufferValue2);
         order.putFloat(24, introsoundFactor * ambientFramebufferFactor7 * ambientFramebufferFactor8);
         order.putFloat(28, hashHuntBound * ambientFramebufferFactor7 * ambientFramebufferFactor9);
         order.putFloat(32, wrapDegreesBound * ambientFramebufferFactor7 * ambientFramebufferFactor10);
         order.putFloat(36, ambientFramebufferFactor6 * ambientFramebufferFactor7 * ambientFramebufferFactor10);
         order.putFloat(40, ambientFramebufferLimit > 1.0F ? 1.0F : ambientFramebufferLimit);
         order.putFloat(44, 1.0F);

         for (int i = 0; i < 6; i++) {
            int ambientFramebufferValue3 = 48 + i * 16;
            int ambientFramebufferValue4 = 144 + i * 16;
            boolean ambientFramebufferFlag = i < max2;
            order.putFloat(
               ambientFramebufferValue3,
               ambientFramebufferFlag
                  ? ambientFramebufferValues[i * 4] * ambientFramebufferFactor7 * ambientFramebufferFactor8 + ambientFramebufferValue
                  : 0.0F
            );
            order.putFloat(
               ambientFramebufferValue3 + 4,
               ambientFramebufferFlag
                  ? ambientFramebufferValues[i * 4 + 1] * ambientFramebufferFactor7 * ambientFramebufferFactor9 + ambientFramebufferValue2
                  : 0.0F
            );
            order.putFloat(
               ambientFramebufferValue3 + 8,
               ambientFramebufferFlag ? Math.max(1.0F, ambientFramebufferValues[i * 4 + 2] * ambientFramebufferFactor7 * ambientFramebufferFactor10) : 1.0F
            );
            order.putFloat(ambientFramebufferValue3 + 12, ambientFramebufferFlag ? ambientFramebufferValues[i * 4 + 3] : 0.0F);
            order.putFloat(ambientFramebufferValue4, ambientFramebufferFlag ? ambientFramebufferValues2[i * 3] : 0.0F);
            order.putFloat(ambientFramebufferValue4 + 4, ambientFramebufferFlag ? ambientFramebufferValues2[i * 3 + 1] : 0.0F);
            order.putFloat(ambientFramebufferValue4 + 8, ambientFramebufferFlag ? ambientFramebufferValues2[i * 3 + 2] : 0.0F);
            order.putFloat(ambientFramebufferValue4 + 12, 1.0F);
         }

         handleVertexShader(
            buildValid,
            "KothAmbient",
            order,
            matrix,
            ambientFramebufferFactor,
            matrixStackValue,
            ambientFramebufferFactor + introsoundFactor,
            matrixStackValue + hashHuntBound
         );
      }
   }

   private static GpuSampler getSamplerLinear() {
      if (samplerSamplerLinear == null) {
         samplerSamplerLinear = RenderSystem.getDevice()
            .createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
      }

      return samplerSamplerLinear;
   }

   private static boolean canAmountMin(Matrix4f matrix) {
      float kothRoundedBound = matrix.m00();
      float m11 = matrix.m11();
      float kothRoundedFactor = matrix.m30();
      float m31 = matrix.m31();
      if (kothRoundedBound == 1.0F && m11 == 1.0F && kothRoundedFactor == 0.0F && m31 == 0.0F) {
         return false;
      } else if (!canFlag(matrix)) {
         return false;
      } else {
         float kothRoundedFactor3 = 1.0F / getFramebufferHeight();
         rectRoundedAmount = kothRoundedFactor * kothRoundedFactor3;
         boundOffset = m31 * kothRoundedFactor3;
         kothRoundedBoundRectRounded = kothRoundedBound;
         kothRoundedBound2RectRounded = m11;
         boundScale = Math.min(kothRoundedBound, m11);
         return true;
      }
   }

   public static void handleBufferTexture(GpuBuffer gpuBuffer, int bufferTextureLimit, Identifier id) {
      if (gpuBuffer != null && bufferTextureLimit > 0) {
         updateSamplerView();
         AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
         GpuTextureView glTextureView = texture.getGlTextureView();
         GpuDevice device = RenderSystem.getDevice();
         ByteBuffer order = DynMappableUtils.getOrder(16);
         order.putFloat(0, getWidthWindow());
         order.putFloat(4, getHeightWindow());
         GpuBufferSlice slice = DynMappableUtils.getSlice(order);
         ShapeIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getIndexBuffer(bufferTextureLimit);
         Framebuffer framebuffer = Module.mc.getFramebuffer();
         CommandEncoder commandEncoder = device.createCommandEncoder();
         RenderPass renderPass = commandEncoder.createRenderPass(
            () -> "koth_textured_cached",
            framebuffer.getColorAttachmentView(),
            OptionalInt.empty(),
            framebuffer.getDepthAttachmentView(),
            OptionalDouble.empty()
         );

         try {
            DynMappableUtils.samplerKothCount++;
            renderPass.setPipeline(build);
            MatrixWindowUtils.handleDequeScissor(renderPass);
            renderPass.setUniform("KothTextured", slice);
            renderPass.bindTexture("Sampler0", glTextureView, getSamplerLinear());
            renderPass.setVertexBuffer(0, gpuBuffer);
            renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.getIndexType());
            renderPass.drawIndexed(0, 0, bufferTextureLimit, 1);
         } catch (Throwable var16) {
            if (renderPass != null) {
               try {
                  renderPass.close();
               } catch (Throwable var15) {
                  var16.addSuppressed(var15);
               }
            }

            throw var16;
         }

         if (renderPass != null) {
            renderPass.close();
         }
      }
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   public static void updateSamplerView() {
      if (pendingScissorCount != 0 && !samplerViewActive) {
         samplerViewActive = true;
         boolean samplerViewFlag = false;
         boolean var14 = false /* VF: Semaphore variable */;

         try {
            var14 = true;
            samplerViewFlag = true;
            ShapeIndexBuffer k = RenderSystem.getSequentialBuffer(DrawMode.QUADS);
            GpuBuffer indexBuffer = k.getIndexBuffer(indexCount);
            IndexType indexType = k.getIndexType();
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();
            RenderPass renderPass = commandEncoder.createRenderPass(
               SUPPLIER, attachmentView, OptionalInt.empty(), attachmentView4SamplerView, OptionalDouble.empty()
            );

            try {
               RenderPipeline renderPipeline = null;

               for (int i = 0; i < pendingScissorCount; i++) {
                  KothRoundedUtils.Pending pending = msdfGpuTextureHelpers[i];
                  if (pending.renderPipeline != renderPipeline) {
                     renderPass.setPipeline(pending.renderPipeline);
                     renderPipeline = pending.renderPipeline;
                  }

                  if (pending.samplerAttachmentActive) {
                     renderPass.enableScissor(pending.scissorX, pending.samplerValue, pending.samplerAttachmentValue, pending.samplerViewValue);
                  } else {
                     renderPass.disableScissor();
                  }

                  renderPass.setUniform(pending.samplerText, pending.gpuBufferSlice);
                  if (pending.textureView != null) {
                     renderPass.bindTexture("Sampler0", pending.textureView, pending.gpuSampler);
                  }

                  renderPass.setVertexBuffer(0, pending.gpuBuffer);
                  renderPass.setIndexBuffer(indexBuffer, indexType);
                  renderPass.drawIndexed(pending.baseVertex, 0, pending.indexCount, 1);
               }
            } catch (Throwable var16) {
               if (renderPass != null) {
                  try {
                     renderPass.close();
                  } catch (Throwable var15) {
                     var16.addSuppressed(var15);
                  }
               }

               throw var16;
            }

            if (renderPass != null) {
               renderPass.close();
               var14 = false;
            } else {
               var14 = false;
            }
         } finally {
            if (var14) {
               if (samplerViewFlag) {
                  for (int j = 0; j < pendingScissorCount; j++) {
                     msdfGpuTextureHelpers[j].updateGpuSampler();
                  }

                  pendingScissorCount = 0;
                  indexCount = 0;
                  attachmentView = null;
                  attachmentView4SamplerView = null;
                  samplerViewActive = false;
               }
            }
         }

         if (samplerViewFlag) {
            for (int j = 0; j < pendingScissorCount; j++) {
               msdfGpuTextureHelpers[j].updateGpuSampler();
            }

            pendingScissorCount = 0;
            indexCount = 0;
            attachmentView = null;
            attachmentView4SamplerView = null;
            samplerViewActive = false;
         }

         for (int k = 0; k < pendingScissorCount; k++) {
            msdfGpuTextureHelpers[k].updateGpuSampler();
         }

         pendingScissorCount = 0;
         indexCount = 0;
         attachmentView = null;
         attachmentView4SamplerView = null;
         samplerViewActive = false;
      }
   }

   private static void handleTexturedKoth(BuiltBuffer builtBuffer, GpuTextureView gpuTextureView, RenderPipeline renderPipeline, String texturedKothText) {
      ByteBuffer order = DynMappableUtils.getOrder(16);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      handleBufferClose(builtBuffer, renderPipeline, texturedKothText, "KothTextured", order, gpuTextureView, getSamplerLinear());
   }

   private static final class Pending {
      GpuSampler gpuSampler;
      String samplerText;
      int samplerValue;
      int scissorX;
      int samplerAttachmentValue;
      int baseVertex;
      RenderPipeline renderPipeline;
      GpuTextureView textureView;
      GpuBuffer gpuBuffer;
      boolean samplerAttachmentActive;
      int indexCount;
      int samplerViewValue;
      GpuBufferSlice gpuBufferSlice;

      void updateGpuSampler() {
         this.renderPipeline = null;
         this.samplerText = null;
         this.gpuBufferSlice = null;
         this.gpuBuffer = null;
         this.textureView = null;
         this.gpuSampler = null;
      }
   }

   private static final class ScissorProbe implements RenderPass {
      int scissorWidth;
      int scissorValue;
      int samplerAttachmentValue;
      boolean scissorActive;
      int scissorProbeValue;

      public void pushDebugGroup(Supplier<String> supplier) {
      }

      public void drawIndexed(int indexedValue, int indexedValue2, int indexedValue3, int indexedValue4) {
      }

      public void close() {
      }

      public void setVertexBuffer(int vertexBufferValue, GpuBuffer gpuBuffer) {
      }

      public void draw(int scissorProbeValue, int scissorProbeValue2) {
      }

      public void setIndexBuffer(GpuBuffer gpuBuffer, IndexType indexType) {
      }

      public void enableScissor(int value, int value2, int value3, int value4) {
         this.scissorActive = true;
         this.scissorValue = value;
         this.scissorProbeValue = value2;
         this.scissorWidth = value3;
         this.samplerAttachmentValue = value4;
      }

      public void disableScissor() {
         this.scissorActive = false;
      }

      public void setUniform(String uniformText, GpuBuffer gpuBuffer) {
      }

      public void popDebugGroup() {
      }

      public void bindTexture(String bindTextureText, GpuTextureView gpuTextureView, GpuSampler gpuSampler) {
      }

      public void setUniform(String uniformText, GpuBufferSlice gpuBufferSlice) {
      }

      public void setPipeline(RenderPipeline renderPipeline) {
      }

      public <T> void drawMultipleIndexed(Collection<RenderObject<T>> collection, GpuBuffer gpuBuffer, IndexType indexType, Collection<String> collection2, T t) {
      }
   }
}
