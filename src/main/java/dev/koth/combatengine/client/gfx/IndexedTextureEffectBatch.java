package dev.koth.combatengine.client.gfx;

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
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public class IndexedTextureEffectBatch implements EffectBatch {
   private static final String IMAGE_SHADER = "shaders/wgsl/image/textured_quad.wgsl";
   private static final String SCREEN_SHADER = "shaders/wgsl/image/screen_sample_rounded.wgsl";
   private final int bytesPerInstance;
   private final RenderDevice device;
   private final Buffer cameraBuffer;
   private final boolean screenSampling;
   private final boolean premultiplied;
   private final GraphicsPipeline pipeline;
   private Buffer instanceBuffer;
   private final Sampler sampler;
   private final List<TextureView> textures = new ArrayList<>();
   private final IntList textureRunStarts = new IntArrayList();
   private TextureView previousTexture;
   private int capacity = 256;
   private int submittedCount;
   private int firstUnfinishedRun;
   private int pendingCount;

   public IndexedTextureEffectBatch(RenderDevice device, Buffer cameraBuffer, boolean screenSampling, boolean depthEnabled, boolean premultiplied) {
      this.device = device;
      this.cameraBuffer = cameraBuffer;
      this.screenSampling = screenSampling;
      this.premultiplied = premultiplied;
      this.bytesPerInstance = screenSampling ? 36 : 52;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(
            device, screenSampling ? "shaders/wgsl/image/screen_sample_rounded.wgsl" : "shaders/wgsl/image/textured_quad.wgsl"
         )
         .vertexAttribute(0, VertexFormat.Float4)
         .vertexAttribute(1, VertexFormat.Float)
         .vertexAttribute(2, VertexFormat.Float)
         .vertexAttribute(3, VertexFormat.Float)
         .vertexAttribute(4, VertexFormat.Int)
         .vertexAttribute(5, VertexFormat.Int);
      if (!screenSampling) {
         info.vertexAttribute(6, VertexFormat.Float4);
      }

      info.blendEnabled = true;
      info.blendMode = GraphicsPipelineInfo.BlendMode.PREMULTIPLIED_ALPHA;
      info.depthTestEnabled = depthEnabled;
      info.depthWriteEnabled = depthEnabled;
      if (screenSampling) {
         info.pushConstantBytes = 12;
      }

      this.instanceBuffer = device.createBuffer(
         BufferInfo.builder().usage(1).size((long)this.bytesPerInstance * this.capacity).dynamic(true).mapped(true).build()
      );
      this.pipeline = device.createGraphicsPipeline(info);
      this.sampler = device.createSampler(SamplerInfo.builder().filter(screenSampling ? SamplerInfo.Filter.LINEAR : SamplerInfo.Filter.NEAREST).build());
   }

   @Override
   public void draw(
      TextureView texture,
      float x,
      float y,
      float width,
      float height,
      float radius,
      float opacity,
      int tint,
      boolean mask,
      float u0,
      float v0,
      float u1,
      float v1,
      float depth
   ) {
      if (this.submittedCount + this.pendingCount >= this.capacity) {
         this.growInstanceBuffer();
      }

      if (texture != this.previousTexture) {
         this.previousTexture = texture;
         this.textures.add(texture);
         this.textureRunStarts.add(this.submittedCount + this.pendingCount);
      }

      long address = this.instanceBuffer.mappedAddress() + (long)(this.submittedCount + this.pendingCount) * this.bytesPerInstance;
      NativeMemoryWrites.putFloat4(address, x, y, width, height);
      NativeMemoryWrites.putFloat(address + 16L, depth);
      NativeMemoryWrites.putFloat(address + 20L, radius);
      NativeMemoryWrites.putFloat(address + 24L, opacity);
      NativeMemoryWrites.putInt(address + 28L, tint);
      NativeMemoryWrites.putInt(address + 32L, (mask ? 1 : 0) | (this.premultiplied ? 2 : 0));
      if (!this.screenSampling) {
         NativeMemoryWrites.putFloat4(address + 36L, u0, v0, u1 - u0, v1 - v0);
      }

      this.pendingCount++;
   }

   private void growInstanceBuffer() {
      this.capacity *= 2;
      this.instanceBuffer = this.device
         .reallocateMappedBuffer(
            this.instanceBuffer, (long)this.bytesPerInstance * this.capacity, (long)(this.submittedCount + this.pendingCount) * this.bytesPerInstance
         );
   }

   @Override
   public void prepare(CommandEncoder encoder) {
      encoder.transitionBuffer(this.instanceBuffer.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void reset() {
      this.submittedCount = 0;
      this.firstUnfinishedRun = 0;
      this.pendingCount = 0;
      this.previousTexture = null;
      this.textures.clear();
      this.textureRunStarts.clear();
   }

   @Override
   public void draw(CommandEncoder encoder, RenderPass pass) {
      if (this.pendingCount != 0) {
         int pendingStart = this.submittedCount;
         int pendingEnd = this.submittedCount + this.pendingCount;
         pass.setPipeline(this.pipeline);
         if (this.screenSampling) {
            MemoryStack stack = MemoryStack.stackPush();

            try {
               FloatBuffer constants = stack.mallocFloat(3);
               constants.put(0, MinecraftClient.getInstance().getWindow().getFramebufferWidth());
               constants.put(1, MinecraftClient.getInstance().getWindow().getFramebufferHeight());
               constants.put(2, pass.isYFlipped() ? 1.0F : 0.0F);
               pass.setPushConstants(MemoryUtil.memAddress(constants), 12);
            } catch (Throwable var12) {
               if (stack != null) {
                  try {
                     stack.close();
                  } catch (Throwable var11) {
                     var12.addSuppressed(var11);
                  }
               }

               throw var12;
            }

            if (stack != null) {
               stack.close();
            }
         }

         pass.setBuffer(0, this.cameraBuffer.wholeSlice());
         pass.setSampler(2, this.sampler);
         int runCount = this.textures.size();

         int run;
         for (run = this.firstUnfinishedRun; run < runCount && this.textureRunStarts.getInt(run) < pendingEnd; run++) {
            int runStart = this.textureRunStarts.getInt(run);
            int runEnd = run + 1 < runCount ? this.textureRunStarts.getInt(run + 1) : pendingEnd;
            int drawStart = Math.max(runStart, pendingStart);
            int drawEnd = Math.min(runEnd, pendingEnd);
            if (drawEnd > drawStart) {
               pass.setVertexBuffer(this.instanceBuffer.slice((long)drawStart * this.bytesPerInstance, (long)(drawEnd - drawStart) * this.bytesPerInstance));
               pass.setTexture(1, this.textures.get(run));
               pass.draw(4, drawEnd - drawStart, 0);
            }

            if (run + 1 >= runCount || this.textureRunStarts.getInt(run + 1) > pendingEnd) {
               break;
            }
         }

         this.firstUnfinishedRun = run;
         this.submittedCount = pendingEnd;
         this.pendingCount = 0;
      }
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.instanceBuffer);
      this.device.release(this.sampler);
   }
}
