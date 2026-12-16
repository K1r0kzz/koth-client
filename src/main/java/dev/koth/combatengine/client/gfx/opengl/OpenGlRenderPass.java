package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.buffer.BufferSlice;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipeline;
import dev.koth.combatengine.client.gfx.pipeline.GraphicsPipelineInfo;
import dev.koth.combatengine.client.gfx.sampler.Sampler;
import dev.koth.combatengine.client.gfx.surface.RenderTargetLease;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.lwjgl.opengl.GL33C;

public class OpenGlRenderPass extends RenderPass {
   private final RenderTargetLease renderTargetLease;
   private final OpenGlStateSnapshot savedState;
   private final int framebufferId;
   private OpenGlGraphicsPipeline pipeline;
   private long indexByteOffset;
   private OpenGlBuffer vertexBuffer;
   private long vertexByteOffset;
   private boolean cullEnabled;
   private boolean depthTestEnabled;
   private boolean depthWriteEnabled;
   private boolean blendEnabled;
   private GraphicsPipelineInfo.DepthCompare depthCompare;
   private GraphicsPipelineInfo.BlendMode blendMode;
   private GraphicsPipelineInfo.CullFace cullFace;
   private GraphicsPipelineInfo.FrontFace frontFace;
   private final OpenGlDevice device;
   private float lineWidth;
   private boolean yFlipped;
   private int targetHeight;

   public OpenGlRenderPass(OpenGlDevice device, RenderTargetLease lease) {
      this.device = device;
      this.renderTargetLease = lease;
      this.framebufferId = lease == null ? GL33C.glGenFramebuffers() : 0;
      this.savedState = new OpenGlStateSnapshot();
      this.cullEnabled = this.savedState.cullFaceEnabled;
      this.depthTestEnabled = this.savedState.depthTestEnabled;
      this.depthWriteEnabled = this.savedState.depthWriteEnabled;
      this.blendEnabled = this.savedState.blendEnabled;
      this.lineWidth = this.savedState.lineWidth;
      GL33C.glColorMask(true, true, true, true);
      if (lease != null) {
         this.yFlipped = lease.isYFlipped();
         this.targetHeight = lease.height();
      }
   }

   @Override
   public boolean isYFlipped() {
      return this.yFlipped;
   }

   @Override
   public void setAttachments(TextureView color, TextureView depth) {
      if (this.framebufferId == 0) {
         throw new IllegalStateException("setRenderTarget is not supported on an external render pass");
      } else {
         this.yFlipped = color.yFlipped;
         this.targetHeight = color.height(0);
         this.frontFace = null;
         this.device.framebuffers.bindFramebuffer(36160, this.framebufferId);
         OpenGlTexture colorTexture = (OpenGlTexture)color.texture;
         selectAttachmentMip(colorTexture, color.baseMipLevel);
         this.device.framebuffers.framebufferTexture2D(36160, 36064, 3553, colorTexture.textureId, color.baseMipLevel);
         this.device.framebuffers.framebufferTexture2D(36160, 36096, 3553, 0, 0);
         this.device.framebuffers.framebufferTexture2D(36160, 36128, 3553, 0, 0);
         if (depth != null) {
            OpenGlTexture depthTexture = (OpenGlTexture)depth.texture;
            int attachment = depthTexture.format.stencil ? '舚' : '贀';
            selectAttachmentMip(depthTexture, depth.baseMipLevel);
            this.device.framebuffers.framebufferTexture2D(36160, attachment, 3553, depthTexture.textureId, depth.baseMipLevel);
         }

         int status = GL33C.glCheckFramebufferStatus(36160);
         if (status != 36053) {
            throw new IllegalStateException("Incomplete framebuffer: " + status);
         }
      }
   }

   private static void selectAttachmentMip(OpenGlTexture texture, int mip) {
      if (!texture.imported && !texture.immutableStorage) {
         int previous = GL33C.glGetInteger(32873);
         GL33C.glBindTexture(3553, texture.textureId);
         GL33C.glTexParameteri(3553, 33084, mip);
         GL33C.glTexParameteri(3553, 33085, mip);
         GL33C.glBindTexture(3553, previous);
      }
   }

   void clearAttachments(OptionalInt color, OptionalDouble depth) {
      GL33C.glDisable(3089);
      if (color.isPresent()) {
         int argb = color.getAsInt();
         GL33C.glClearColor((argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, (argb >> 24 & 0xFF) / 255.0F);
         GL33C.glClear(16384);
      }

      if (depth.isPresent()) {
         this.setDepthWriteEnabled(true);
         GL33C.glClearDepth(depth.getAsDouble());
         GL33C.glClear(256);
      }
   }

   public void setDepthCompare(GraphicsPipelineInfo.DepthCompare compare) {
      if (this.depthCompare != compare) {
         GL33C.glDepthFunc(switch (compare) {
            case LESS_OR_EQUAL -> 515;
            case GREATER_OR_EQUAL -> 518;
         });
         this.depthCompare = compare;
      }
   }

   public void setBlendMode(GraphicsPipelineInfo.BlendMode mode) {
      if (this.blendMode != mode) {
         switch (mode) {
            case SRC_ALPHA:
               GL33C.glBlendFuncSeparate(770, 771, 1, 771);
               break;
            case PREMULTIPLIED_ALPHA:
               GL33C.glBlendFuncSeparate(1, 771, 1, 771);
               break;
            case ADDITIVE:
               GL33C.glBlendFuncSeparate(1, 1, 1, 1);
         }

         this.blendMode = mode;
      }
   }

   public void setCullFace(GraphicsPipelineInfo.CullFace face) {
      if (this.cullFace != face) {
         GL33C.glCullFace(switch (face) {
            case FRONT -> 1028;
            case BACK -> 1029;
         });
         this.cullFace = face;
      }
   }

   public void setLineWidth(float width) {
      if (this.lineWidth != width) {
         GL33C.glLineWidth(width);
         this.lineWidth = width;
      }
   }

   public void setFrontFace(GraphicsPipelineInfo.FrontFace face) {
      if (this.frontFace != face) {
         GL33C.glFrontFace(switch (face) {
            case CLOCKWISE -> this.yFlipped ? 2304 : 2305;
            case COUNTER_CLOCKWISE -> this.yFlipped ? 2305 : 2304;
         });
         this.frontFace = face;
      }
   }

   public void setCullEnabled(boolean enabled) {
      if (this.cullEnabled != enabled) {
         this.setCapability(2884, enabled);
         this.cullEnabled = enabled;
      }
   }

   public void setBlendEnabled(boolean enabled) {
      if (this.blendEnabled != enabled) {
         this.setCapability(3042, enabled);
         this.blendEnabled = enabled;
      }
   }

   public void setDepthTestEnabled(boolean enabled) {
      if (this.depthTestEnabled != enabled) {
         this.setCapability(2929, enabled);
         this.depthTestEnabled = enabled;
      }
   }

   public void setDepthWriteEnabled(boolean enabled) {
      if (this.depthWriteEnabled != enabled) {
         GL33C.glDepthMask(enabled);
         this.depthWriteEnabled = enabled;
      }
   }

   private void setCapability(int capability, boolean enabled) {
      if (enabled) {
         GL33C.glEnable(capability);
      } else {
         GL33C.glDisable(capability);
      }
   }

   @Override
   public void setPipeline(GraphicsPipeline pipeline) {
      if (pipeline != this.pipeline) {
         OpenGlGraphicsPipeline nativePipeline = (OpenGlGraphicsPipeline)pipeline;
         nativePipeline.bind(this);
         this.pipeline = nativePipeline;
      }
   }

   @Override
   public void setScissor(int x, int y, int width, int height) {
      GL33C.glEnable(3089);
      GL33C.glScissor(x, this.yFlipped ? this.targetHeight - (y + height) : y, width, height);
   }

   @Override
   public void setVertexBuffer(BufferSlice slice) {
      super.setVertexBuffer(slice);
      if ((slice.buffer().usage & 1) == 0) {
         throw new IllegalStateException("Buffer must be a vertex buffer");
      } else {
         OpenGlBuffer buffer = (OpenGlBuffer)slice.buffer();
         GL33C.glBindBuffer(buffer.target, buffer.bufferId);
         buffer.uploadStagedData(buffer.target, slice.offset(), slice.length());
         this.pipeline.setVertexBufferPointer(slice.offset());
         this.vertexBuffer = buffer;
         this.vertexByteOffset = slice.offset();
      }
   }

   @Override
   public void setIndexBuffer(BufferSlice slice) {
      super.setIndexBuffer(slice);
      OpenGlBuffer buffer = (OpenGlBuffer)slice.buffer();
      GL33C.glBindBuffer(buffer.target, buffer.bufferId);
      buffer.uploadStagedData(buffer.target, slice.offset(), slice.length());
      this.indexByteOffset = slice.offset();
   }

   @Override
   public void setBuffer(int binding, BufferSlice slice) {
      if ((slice.buffer().usage & 4) != 0) {
         throw new IllegalStateException("Buffer can not be a staging buffer");
      } else {
         OpenGlBuffer buffer = (OpenGlBuffer)slice.buffer();
         GL33C.glBindBuffer(buffer.target, buffer.bufferId);
         buffer.uploadStagedData(buffer.target, slice.offset(), slice.length());
         GL33C.glBindBufferRange(buffer.target, binding, buffer.bufferId, slice.offset(), slice.length());
      }
   }

   @Override
   public void setTexture(int binding, TextureView view) {
      super.setTexture(binding, view);
      bindTexture(this.pipeline.textureUnits[binding], (OpenGlTextureView)view);
   }

   private static void bindTexture(int unit, OpenGlTextureView view) {
      OpenGlTexture texture = (OpenGlTexture)view.texture;
      GL33C.glActiveTexture(33984 + unit);
      GL33C.glBindTexture(texture.target, view.textureId);
      if (!texture.imported && !view.ownsTextureId()) {
         GL33C.glTexParameteri(texture.target, 33084, view.baseMipLevel);
         GL33C.glTexParameteri(texture.target, 33085, view.baseMipLevel + view.mipCount - 1);
      }
   }

   @Override
   public void setTextures(int binding, TextureView[] views) {
      super.setTextures(binding, views);
      int unit = this.pipeline.textureUnits[binding];

      for (int index = 0; index < views.length; index++) {
         bindTexture(unit + index, (OpenGlTextureView)views[index]);
      }
   }

   @Override
   public void setSampler(int binding, Sampler sampler) {
      OpenGlSampler nativeSampler = (OpenGlSampler)sampler;
      int firstUnit = this.pipeline.samplerUnits[binding];
      int count = this.pipeline.unitCounts[binding];

      for (int index = 0; index < count; index++) {
         GL33C.glBindSampler(firstUnit + index, nativeSampler.samplerId);
      }
   }

   @Override
   public void setPushConstants(long address, int bytes) {
      OpenGlShaderCompiler.uploadPushConstants(this.pipeline.pushConstantUniforms, address);
   }

   @Override
   public void drawInstanced(int vertices, int instances, int firstVertex, int firstInstance) {
      if (firstInstance != 0 && this.pipeline.isInstanced() && !this.device.baseInstanceSupported) {
         GL33C.glBindBuffer(this.vertexBuffer.target, this.vertexBuffer.bufferId);
         this.pipeline.setVertexBufferPointer(this.vertexByteOffset + (long)firstInstance * this.pipeline.vertexStride());
         this.pipeline.draw(vertices, instances, firstVertex, 0);
         this.pipeline.setVertexBufferPointer(this.vertexByteOffset);
      } else {
         this.pipeline.draw(vertices, instances, firstVertex, firstInstance);
      }
   }

   @Override
   public void drawIndexed(int indices, int instances, int firstIndex) {
      this.pipeline.drawIndexed(indices, instances, this.indexByteOffset + firstIndex * 4L);
   }

   @Override
   public void drawIndirect(BufferSlice commands, int drawCount, int stride) {
      super.drawIndirect(commands, drawCount, stride);
      if ((commands.buffer().usage & 8) == 0) {
         throw new IllegalStateException("Buffer must be an indirect buffer");
      } else {
         OpenGlBuffer buffer = (OpenGlBuffer)commands.buffer();
         GL33C.glBindBuffer(36671, buffer.bufferId);
         buffer.uploadStagedData(36671, commands.offset(), commands.length());
         this.pipeline.drawIndirect(commands.offset(), drawCount, stride);
      }
   }

   @Override
   public void setViewport(int x, int y, int width, int height) {
      GL33C.glViewport(x, this.yFlipped ? this.targetHeight - (y + height) : y, width, height);
   }

   @Override
   public void end() {
      this.savedState.restore();
      if (this.framebufferId != 0) {
         this.device.framebuffers.bindFramebuffer(36160, this.savedState.drawFramebuffer);
         this.device.framebuffers.deleteFramebuffer(this.framebufferId);
      }

      if (this.renderTargetLease != null) {
         this.renderTargetLease.close();
      }
   }
}
