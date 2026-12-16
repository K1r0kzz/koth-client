package dev.koth.combatengine.client.gfx;

import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import dev.koth.combatengine.client.render.batch.RenderBatch;
import net.minecraft.util.math.ColorHelper;
import org.lwjgl.system.MemoryUtil;

public class QuadBatch implements RenderBatch {
   private static final int BYTES_PER_INSTANCE = 72;
   private static final int RECTANGLE = 0;
   private static final int SHADOW = 1;
   private static final int HUE = 2;
   private static final int SATURATION_BRIGHTNESS = 3;
   private static final int ALPHA = 4;
   private final RenderDevice device;
   private final Buffer cameraBuffer;
   private final GraphicsPipeline pipeline;
   private Buffer instanceBuffer;
   private int capacity = 512;
   private int submittedCount;
   private int pendingCount;

   public QuadBatch(RenderDevice device, Buffer cameraBuffer) {
      this.device = device;
      this.cameraBuffer = cameraBuffer;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/quad.wgsl")
         .vertexAttribute(0, VertexFormat.Float4)
         .vertexAttribute(1, VertexFormat.Float4)
         .vertexAttribute(2, VertexFormat.Int4)
         .vertexAttribute(3, VertexFormat.Float4)
         .vertexAttribute(4, VertexFormat.Int2);
      info.blendMode = GraphicsPipelineInfo.BlendMode.PREMULTIPLIED_ALPHA;
      this.pipeline = device.createGraphicsPipeline(info);
      this.instanceBuffer = device.createBuffer(BufferInfo.builder().usage(1).size(72L * this.capacity).dynamic(true).mapped(true).build());
   }

   public void addRectangle(
      float x,
      float y,
      float width,
      float height,
      float topLeftRadius,
      float topRightRadius,
      float bottomLeftRadius,
      float bottomRightRadius,
      int topLeftColor,
      int topRightColor,
      int bottomLeftColor,
      int bottomRightColor,
      float borderWidth,
      int borderColor,
      float depth
   ) {
      this.writeInstance(
         x,
         y,
         width,
         height,
         topLeftRadius,
         topRightRadius,
         bottomLeftRadius,
         bottomRightRadius,
         topLeftColor,
         topRightColor,
         bottomLeftColor,
         bottomRightColor,
         depth,
         borderWidth,
         1.0F,
         0,
         borderColor
      );
   }

   public void addShadow(float x, float y, float width, float height, float radius, float sigma, int color, float depth) {
      this.writeInstance(x, y, width, height, radius, 0.0F, 0.0F, 0.0F, color, color, color, color, depth, sigma, 1.0F, 1, 0);
   }

   public void addHueGradient(float x, float y, float width, float height, float opacity, float depth) {
      this.addHueGradient(x, y, width, height, 0.0F, opacity, depth);
   }

   public void addHueGradient(float x, float y, float width, float height, float radius, float opacity, float depth) {
      this.writeInstance(x, y, width, height, radius, radius, radius, radius, 0, 0, 0, 0, depth, 0.0F, opacity, 2, 0);
   }

   public void addSaturationBrightnessGradient(float x, float y, float width, float height, float hue, float opacity, float depth) {
      this.addSaturationBrightnessGradient(x, y, width, height, 0.0F, hue, opacity, depth);
   }

   public void addSaturationBrightnessGradient(float x, float y, float width, float height, float radius, float hue, float opacity, float depth) {
      this.writeInstance(x, y, width, height, radius, radius, radius, radius, 0, 0, 0, 0, depth, hue, opacity, 3, 0);
   }

   public void addAlphaGradient(float x, float y, float width, float height, float red, float green, float blue, float opacity, float depth) {
      this.addAlphaGradient(x, y, width, height, 0.0F, red, green, blue, opacity, depth);
   }

   public void addAlphaGradient(float x, float y, float width, float height, float radius, float red, float green, float blue, float opacity, float depth) {
      int color = ColorHelper.fromFloats(1.0F, red, green, blue);
      this.writeInstance(x, y, width, height, radius, radius, radius, radius, color, color, color, color, depth, 0.0F, opacity, 4, 0);
   }

   private void writeInstance(
      float x,
      float y,
      float width,
      float height,
      float topLeftRadius,
      float topRightRadius,
      float bottomLeftRadius,
      float bottomRightRadius,
      int topLeftColor,
      int topRightColor,
      int bottomLeftColor,
      int bottomRightColor,
      float depth,
      float effectParameter,
      float opacity,
      int kind,
      int borderColor
   ) {
      if (this.submittedCount + this.pendingCount >= this.capacity) {
         this.growInstanceBuffer();
      }

      long address = this.instanceBuffer.mappedAddress() + (this.submittedCount + this.pendingCount) * 72L;
      NativeMemoryWrites.putFloat4(address, x, y, width, height);
      NativeMemoryWrites.putFloat4(address + 16L, topLeftRadius, topRightRadius, bottomLeftRadius, bottomRightRadius);
      MemoryUtil.memPutInt(address + 32L, topLeftColor);
      MemoryUtil.memPutInt(address + 36L, topRightColor);
      MemoryUtil.memPutInt(address + 40L, bottomLeftColor);
      MemoryUtil.memPutInt(address + 44L, bottomRightColor);
      NativeMemoryWrites.putFloat4(address + 48L, depth, effectParameter, opacity, 0.0F);
      NativeMemoryWrites.putInt2(address + 64L, kind, borderColor);
      this.pendingCount++;
   }

   private void growInstanceBuffer() {
      this.capacity *= 2;
      this.instanceBuffer = this.device.reallocateMappedBuffer(this.instanceBuffer, 72L * this.capacity, (this.submittedCount + this.pendingCount) * 72L);
   }

   @Override
   public void prepare(CommandEncoder encoder) {
      encoder.transitionBuffer(this.instanceBuffer.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void reset() {
      this.submittedCount = 0;
      this.pendingCount = 0;
   }

   @Override
   public void draw(CommandEncoder encoder, RenderPass pass) {
      if (this.pendingCount != 0) {
         pass.setPipeline(this.pipeline);
         pass.setVertexBuffer(this.instanceBuffer.slice(this.submittedCount * 72L, this.pendingCount * 72L));
         pass.setBuffer(0, this.cameraBuffer.wholeSlice());
         pass.draw(4, this.pendingCount, 0);
         this.submittedCount = this.submittedCount + this.pendingCount;
         this.pendingCount = 0;
      }
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.instanceBuffer);
   }
}
