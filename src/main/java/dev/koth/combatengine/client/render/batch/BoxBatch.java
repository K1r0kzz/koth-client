package dev.koth.combatengine.client.render.batch;

import dev.koth.combatengine.client.KothCombatClient;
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

public final class BoxBatch implements RenderBatch {
   private static final int INSTANCE_BYTES = 28;
   private final RenderDevice device;
   private final Buffer cameraUniforms;
   private final GraphicsPipeline pipeline;
   private Buffer instances;
   private long capacity = 256L;
   private int instanceCount;

   public BoxBatch(RenderDevice device, Buffer cameraUniforms) {
      this.device = device;
      this.cameraUniforms = cameraUniforms;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/3d/box.wgsl")
         .vertexAttribute(0, VertexFormat.Float3)
         .vertexAttribute(1, VertexFormat.Float3)
         .vertexAttribute(2, VertexFormat.Int);
      info.blendEnabled = false;
      info.topology = GraphicsPipelineInfo.PrimitiveTopology.TRIANGLE_LIST;
      info.cullEnabled = true;
      this.pipeline = device.createGraphicsPipeline(info);
      this.instances = device.createBuffer(BufferInfo.builder().usage(1).size(this.capacity * 28L).mapped(true).dynamic(true).build());
   }

   public void add(double x, double y, double z, double width, double height, double depth, int color) {
      if (this.instanceCount >= this.capacity) {
         this.grow();
      }

      long address = this.instances.mappedAddress() + this.instanceCount * 28L;
      Vec3d camera = KothCombatClient.worldRenderer.cameraPosition;
      NativeMemoryWrites.putFloat3(address, (float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z));
      NativeMemoryWrites.putFloat3(address + 12L, (float)width, (float)height, (float)depth);
      NativeMemoryWrites.putInt(address + 24L, color);
      this.instanceCount++;
   }

   private void grow() {
      this.capacity <<= 1;
      this.instances = this.device.reallocateMappedBuffer(this.instances, this.capacity * 28L, this.instanceCount * 28L);
   }

   @Override
   public void prepare(CommandEncoder commands) {
      commands.transitionBuffer(this.instances.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void draw(CommandEncoder commands, RenderPass pass) {
      pass.setPipeline(this.pipeline);
      pass.setVertexBuffer(this.instances.wholeSlice());
      pass.setBuffer(0, this.cameraUniforms.wholeSlice());
      pass.draw(36, this.instanceCount, 0);
      this.instanceCount = 0;
   }

   @Override
   public void destroy() {
   }
}
