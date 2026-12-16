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
import net.minecraft.util.math.Vec3d;

public class TriangleBatch implements RenderBatch {
   private static final int BYTES_PER_INSTANCE = 48;
   private final RenderDevice device;
   private final Buffer cameraBuffer;
   private final GraphicsPipeline pipeline;
   private Buffer instanceBuffer;
   private long capacity = 256L;
   private int instanceCount;

   public TriangleBatch(RenderDevice device, Buffer cameraBuffer) {
      this.device = device;
      this.cameraBuffer = cameraBuffer;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/3d/triangle.wgsl")
         .vertexAttribute(0, VertexFormat.Float3)
         .vertexAttribute(1, VertexFormat.Float3)
         .vertexAttribute(2, VertexFormat.Float3)
         .vertexAttribute(3, VertexFormat.Int)
         .vertexAttribute(4, VertexFormat.Int)
         .vertexAttribute(5, VertexFormat.Int);
      info.topology = GraphicsPipelineInfo.PrimitiveTopology.TRIANGLE_LIST;
      info.cullEnabled = false;
      info.depthWriteEnabled = false;
      this.pipeline = device.createGraphicsPipeline(info);
      this.instanceBuffer = device.createBuffer(BufferInfo.builder().usage(1).size(this.capacity * 48L).mapped(true).dynamic(true).build());
   }

   public void addTriangle(
      Vec3d camera,
      double firstX,
      double firstY,
      double firstZ,
      int firstColor,
      double secondX,
      double secondY,
      double secondZ,
      int secondColor,
      double thirdX,
      double thirdY,
      double thirdZ,
      int thirdColor
   ) {
      if (this.instanceCount >= this.capacity) {
         this.growInstanceBuffer();
      }

      long address = this.instanceBuffer.mappedAddress() + this.instanceCount * 48L;
      NativeMemoryWrites.putFloat3(address, (float)(firstX - camera.x), (float)(firstY - camera.y), (float)(firstZ - camera.z));
      NativeMemoryWrites.putFloat3(address + 12L, (float)(secondX - camera.x), (float)(secondY - camera.y), (float)(secondZ - camera.z));
      NativeMemoryWrites.putFloat3(address + 24L, (float)(thirdX - camera.x), (float)(thirdY - camera.y), (float)(thirdZ - camera.z));
      NativeMemoryWrites.putInt3(address + 36L, firstColor, secondColor, thirdColor);
      this.instanceCount++;
   }

   private void growInstanceBuffer() {
      this.capacity <<= 1;
      this.instanceBuffer = this.device.reallocateMappedBuffer(this.instanceBuffer, this.capacity * 48L, this.instanceCount * 48L);
   }

   @Override
   public void prepare(CommandEncoder encoder) {
      encoder.transitionBuffer(this.instanceBuffer.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void draw(CommandEncoder encoder, RenderPass pass) {
      pass.setPipeline(this.pipeline);
      pass.setVertexBuffer(this.instanceBuffer.wholeSlice());
      pass.setBuffer(0, this.cameraBuffer.wholeSlice());
      pass.draw(3, this.instanceCount, 0);
      this.instanceCount = 0;
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.instanceBuffer);
   }
}
