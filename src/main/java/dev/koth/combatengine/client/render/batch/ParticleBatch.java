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
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.sampler.SamplerInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatengine.client.particle.ParticleUv;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import net.minecraft.util.math.Vec3d;

public class ParticleBatch implements RenderBatch {
   private static final int STRIDE = 40;
   private static final int VERTEX_USAGE = 1;
   private static final int VERTEX_STAGE = 1;
   private static final String SHADER = "shaders/wgsl/3d/particle.wgsl";
   private final RenderDevice device;
   private final Buffer cameraUniforms;
   private final GraphicsPipeline pipeline;
   private final Sampler sampler;
   private Buffer instances;
   private long capacity = 256L;
   private int count;

   public ParticleBatch(RenderDevice device, Buffer cameraUniforms) {
      this.device = device;
      this.cameraUniforms = cameraUniforms;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(device, "shaders/wgsl/3d/particle.wgsl")
         .vertexAttribute(0, VertexFormat.Float3)
         .vertexAttribute(1, VertexFormat.Float)
         .vertexAttribute(2, VertexFormat.Int)
         .vertexAttribute(3, VertexFormat.Float4)
         .vertexAttribute(4, VertexFormat.Float);
      info.blendMode = GraphicsPipelineInfo.BlendMode.ADDITIVE;
      info.depthWriteEnabled = false;
      info.cullEnabled = true;
      this.pipeline = device.createGraphicsPipeline(info);
      this.sampler = device.createSampler(SamplerInfo.builder().build());
      this.instances = device.createBuffer(BufferInfo.builder().usage(1).size(this.capacity * 40L).mapped(true).dynamic(true).build());
   }

   public void add(double x, double y, double z, float size, int color, ParticleUv uv, float rotation, Vec3d camera) {
      if (this.count >= this.capacity) {
         this.grow();
      }

      long address = this.instances.mappedAddress() + this.count * 40L;
      NativeMemoryWrites.putFloat3(address, (float)(x - camera.x), (float)(y - camera.y), (float)(z - camera.z));
      NativeMemoryWrites.putFloat(address + 12L, size);
      NativeMemoryWrites.putInt(address + 16L, color);
      NativeMemoryWrites.putFloat4(address + 20L, uv.minU(), uv.minV(), uv.maxU(), uv.maxV());
      NativeMemoryWrites.putFloat(address + 36L, rotation);
      this.count++;
   }

   private void grow() {
      this.capacity <<= 1;
      this.instances = this.device.reallocateMappedBuffer(this.instances, this.capacity * 40L, this.count * 40L);
   }

   @Override
   public void prepare(CommandEncoder commands) {
      commands.transitionBuffer(this.instances.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void draw(CommandEncoder commands, RenderPass pass) {
      TextureView atlas = KothCombatClient.particleManager.getTexture();
      if (this.count != 0 && atlas != null) {
         pass.setPipeline(this.pipeline);
         pass.setVertexBuffer(this.instances.wholeSlice());
         pass.setBuffer(0, this.cameraUniforms.wholeSlice());
         pass.setTexture(1, atlas);
         pass.setSampler(2, this.sampler);
         pass.draw(4, this.count, 0);
         this.count = 0;
      } else {
         this.count = 0;
      }
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.instances);
      this.device.release(this.sampler);
   }
}
