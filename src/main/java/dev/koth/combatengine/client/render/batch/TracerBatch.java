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

public final class TracerBatch implements RenderBatch {
   private static final int STRIDE = 16;
   private static final int VERTEX_BUFFER_USAGE = 1;
   private static final int VERTEX_STAGE = 1;
   private final RenderDevice device;
   private final Buffer worldUniforms;
   private final GraphicsPipeline pipeline;
   private Buffer instances;
   private long capacity = 256L;
   private int count;

   public TracerBatch(RenderDevice device, Buffer worldUniforms) {
      this.device = device;
      this.worldUniforms = worldUniforms;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/3d/tracer.wgsl")
         .vertexAttribute(0, VertexFormat.Float3)
         .vertexAttribute(1, VertexFormat.Int);
      info.topology = GraphicsPipelineInfo.PrimitiveTopology.TRIANGLE_STRIP;
      this.pipeline = device.createGraphicsPipeline(info);
      this.instances = device.createBuffer(BufferInfo.builder().usage(1).size(this.capacity * 16L).mapped(true).dynamic(true).build());
   }

   public void add(double x, double y, double z, int color, Vec3d camera) {
      if (this.count >= this.capacity) {
         this.grow();
      }

      long address = this.instances.mappedAddress() + this.count * 16L;
      NativeMemoryWrites.putFloat3(address, (float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z));
      NativeMemoryWrites.putInt(address + 12L, color);
      this.count++;
   }

   private void grow() {
      this.capacity <<= 1;
      this.instances = this.device.reallocateMappedBuffer(this.instances, this.capacity * 16L, this.count * 16L);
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
