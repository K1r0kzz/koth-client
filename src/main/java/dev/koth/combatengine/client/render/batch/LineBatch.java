package dev.koth.combatengine.client.render.batch;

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
import net.minecraft.util.math.Vec3d;

public final class LineBatch implements RenderBatch {
   private static final int STRIDE = 28;
   private static final int VERTEX_BUFFER_USAGE = 1;
   private static final int VERTEX_STAGE = 1;
   private final RenderDevice device;
   private final Buffer worldUniforms;
   private final GraphicsPipeline pipeline;
   private Buffer instances;
   private long capacity = 256L;
   private int count;

   public LineBatch(RenderDevice device, Buffer worldUniforms) {
      this.device = device;
      this.worldUniforms = worldUniforms;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/3d/line.wgsl")
         .vertexAttribute(0, VertexFormat.Float3)
         .vertexAttribute(1, VertexFormat.Float3)
         .vertexAttribute(2, VertexFormat.Int);
      info.topology = GraphicsPipelineInfo.PrimitiveTopology.TRIANGLE_STRIP;
      this.pipeline = device.createGraphicsPipeline(info);
      this.instances = device.createBuffer(BufferInfo.builder().usage(1).size(this.capacity * 28L).mapped(true).dynamic(true).build());
   }

   public void add(double x1, double y1, double z1, double x2, double y2, double z2, int color, Vec3d camera) {
      if (this.count >= this.capacity) {
         this.grow();
      }

      long address = this.instances.mappedAddress() + this.count * 28L;
      NativeMemoryWrites.putFloat3(address, (float)(x1 - camera.x), (float)(y1 - camera.y), (float)(z1 - camera.z));
      NativeMemoryWrites.putFloat3(address + 12L, (float)(x2 - camera.x), (float)(y2 - camera.y), (float)(z2 - camera.z));
      NativeMemoryWrites.putInt(address + 24L, color);
      this.count++;
   }

   private void grow() {
      this.capacity <<= 1;
      this.instances = this.device.reallocateMappedBuffer(this.instances, this.capacity * 28L, this.count * 28L);
   }

   @Override
   public void prepare(CommandEncoder encoder) {
      encoder.transitionBuffer(this.instances.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void draw(CommandEncoder encoder, RenderPass pass) {
      pass.setPipeline(this.pipeline);
      pass.setVertexBuffer(this.instances.wholeSlice());
      pass.setBuffer(0, this.worldUniforms.wholeSlice());
      pass.draw(4, this.count, 0);
      this.count = 0;
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.instances);
   }
}
