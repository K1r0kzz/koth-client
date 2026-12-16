package dev.koth.combatengine.client.render.batch;

import dev.koth.combatengine.client.gfx.EffectBatch;
import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferInfo;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.command.TransferPass;
import dev.koth.combatengine.client.gfx.device.RenderDevice;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.sampler.SamplerInfo;
import dev.koth.combatengine.client.gfx.texture.Texture;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import dev.koth.combatengine.client.gfx.vertex.VertexFormat;
import dev.koth.combatengine.client.render.NativeMemoryWrites;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public class MultiTextureEffectBatch implements EffectBatch {
   private static final int TEXTURE_LIMIT = 16;
   private static final int SCREEN_STRIDE = 40;
   private static final int IMAGE_STRIDE = 56;
   private static final int VERTEX_USAGE = 1;
   private static final int TRANSFER_SOURCE_USAGE = 4;
   private static final int SAMPLED_TRANSFER_DESTINATION_USAGE = 5;
   private static final int VERTEX_STAGE = 1;
   private static final int WHITE_PIXEL_BYTES = 4;
   private static final int SCREEN_PUSH_CONSTANT_BYTES = 12;
   private static final int MASK_OR_FLIP_Y = 1;
   private static final int PREMULTIPLIED_INPUT = 2;
   private static final String IMAGE_SHADER = "shaders/wgsl/image/array.wgsl";
   private static final String SCREEN_SHADER = "shaders/wgsl/image/screen_array_sample_rounded.wgsl";
   private final int stride;
   private final RenderDevice device;
   private final Buffer cameraUniforms;
   private final boolean screenCoordinates;
   private final boolean premultipliedInput;
   private final GraphicsPipeline pipeline;
   private Buffer instances;
   private final Sampler sampler;
   private final Texture whiteTexture;
   private final TextureView whiteView;
   private final List<TextureView> textures = new ArrayList<>();
   private final TextureView[] boundTextures = new TextureView[16];
   private int capacity = 256;
   private int firstInstance;
   private int pendingCount;

   public MultiTextureEffectBatch(RenderDevice device, Buffer cameraUniforms, boolean screenCoordinates, boolean depthTest, boolean premultipliedInput) {
      this.device = device;
      this.cameraUniforms = cameraUniforms;
      this.screenCoordinates = screenCoordinates;
      this.premultipliedInput = premultipliedInput;
      this.stride = screenCoordinates ? 40 : 56;
      GraphicsPipelineInfo info = new GraphicsPipelineInfo(
            device, screenCoordinates ? "shaders/wgsl/image/screen_array_sample_rounded.wgsl" : "shaders/wgsl/image/array.wgsl"
         )
         .vertexAttribute(0, VertexFormat.Float4)
         .vertexAttribute(1, VertexFormat.Int)
         .vertexAttribute(2, VertexFormat.Float)
         .vertexAttribute(3, VertexFormat.Float)
         .vertexAttribute(4, VertexFormat.Float)
         .vertexAttribute(5, VertexFormat.Int)
         .vertexAttribute(6, VertexFormat.Int);
      if (!screenCoordinates) {
         info.vertexAttribute(7, VertexFormat.Float4);
      }

      info.blendEnabled = true;
      info.blendMode = GraphicsPipelineInfo.BlendMode.PREMULTIPLIED_ALPHA;
      info.depthTestEnabled = depthTest;
      info.depthWriteEnabled = depthTest;
      if (screenCoordinates) {
         info.pushConstantBytes = 12;
      }

      this.instances = device.createBuffer(BufferInfo.builder().usage(1).size((long)this.stride * this.capacity).dynamic(true).mapped(true).build());
      this.pipeline = device.createGraphicsPipeline(info);
      this.sampler = device.createSampler(SamplerInfo.builder().filter(screenCoordinates ? SamplerInfo.Filter.LINEAR : SamplerInfo.Filter.NEAREST).build());
      this.whiteTexture = device.createTexture(TextureInfo.builder().width(1).height(1).format(TextureInfo.TextureFormat.BGRA8Unorm).usage(5).build());
      Buffer upload = device.createBuffer(BufferInfo.builder().usage(4).size(4L).mapped(true).build());
      NativeMemoryWrites.putInt(upload.mappedAddress(), -1);
      TransferPass transfer = device.beginTransfer();
      transfer.uploadTexture(this.whiteTexture.views[0], upload.wholeSlice());
      transfer.end();
      device.release(upload);
      this.whiteView = this.whiteTexture.views[0];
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
      boolean maskOrFlipY,
      float u0,
      float v0,
      float u1,
      float v1,
      float depth
   ) {
      if (this.pendingCount >= 16) {
         throw new IllegalStateException("Image array batch must be flushed");
      } else {
         if (this.firstInstance + this.pendingCount >= this.capacity) {
            this.grow();
         }

         long address = this.instances.mappedAddress() + (long)(this.firstInstance + this.pendingCount) * this.stride;
         NativeMemoryWrites.putFloat4(address, x, y, width, height);
         NativeMemoryWrites.putInt(address + 16L, this.pendingCount);
         NativeMemoryWrites.putFloat(address + 20L, depth);
         NativeMemoryWrites.putFloat(address + 24L, radius);
         NativeMemoryWrites.putFloat(address + 28L, opacity);
         NativeMemoryWrites.putInt(address + 32L, tint);
         NativeMemoryWrites.putInt(address + 36L, (maskOrFlipY ? 1 : 0) | (this.premultipliedInput ? 2 : 0));
         if (!this.screenCoordinates) {
            NativeMemoryWrites.putFloat4(address + 40L, u0, v0, u1 - u0, v1 - v0);
         }

         this.textures.add(texture);
         this.pendingCount++;
      }
   }

   @Override
   public boolean isFull() {
      return this.pendingCount >= 16;
   }

   private void grow() {
      this.capacity *= 2;
      this.instances = this.device
         .reallocateMappedBuffer(this.instances, (long)this.stride * this.capacity, (long)(this.firstInstance + this.pendingCount) * this.stride);
   }

   @Override
   public void reset() {
      this.firstInstance = 0;
      this.pendingCount = 0;
      this.textures.clear();
   }

   @Override
   public void prepare(CommandEncoder commands) {
      commands.transitionBuffer(this.instances.wholeSlice(), 1, BufferAccess.VERTEX_READ);
   }

   @Override
   public void draw(CommandEncoder commands, RenderPass pass) {
      if (this.pendingCount != 0) {
         Arrays.fill(this.boundTextures, this.whiteView);

         for (int index = 0; index < this.pendingCount; index++) {
            this.boundTextures[index] = this.textures.get(this.firstInstance + index);
         }

         pass.setPipeline(this.pipeline);
         if (this.screenCoordinates) {
            MemoryStack stack = MemoryStack.stackPush();

            try {
               FloatBuffer constants = stack.mallocFloat(3);
               constants.put(0, MinecraftClient.getInstance().getWindow().getFramebufferWidth());
               constants.put(1, MinecraftClient.getInstance().getWindow().getFramebufferHeight());
               constants.put(2, pass.isYFlipped() ? 1.0F : 0.0F);
               pass.setPushConstants(MemoryUtil.memAddress(constants), 12);
            } catch (Throwable var7) {
               if (stack != null) {
                  try {
                     stack.close();
                  } catch (Throwable var6) {
                     var7.addSuppressed(var6);
                  }
               }

               throw var7;
            }

            if (stack != null) {
               stack.close();
            }
         }

         pass.setVertexBuffer(this.instances.slice((long)this.firstInstance * this.stride, (long)this.pendingCount * this.stride));
         pass.setBuffer(0, this.cameraUniforms.wholeSlice());
         pass.setTextures(1, this.boundTextures);
         pass.setSampler(2, this.sampler);
         pass.draw(4, this.pendingCount, 0);
         this.firstInstance = this.firstInstance + this.pendingCount;
         this.pendingCount = 0;
      }
   }

   @Override
   public void destroy() {
      this.pipeline.destroy();
      this.device.release(this.instances);
      this.device.release(this.sampler);
      this.device.release(this.whiteTexture);
   }
}
