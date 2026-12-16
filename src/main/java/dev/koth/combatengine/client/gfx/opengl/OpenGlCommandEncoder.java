package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.buffer.Buffer;
import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.buffer.BufferRangeState;
import dev.koth.combatengine.client.gfx.buffer.BufferSlice;
import dev.koth.combatengine.client.gfx.command.CommandEncoder;
import dev.koth.combatengine.client.gfx.command.ComputePass;
import dev.koth.combatengine.client.gfx.command.RenderPass;
import dev.koth.combatengine.client.gfx.command.TransferPass;
import dev.koth.combatengine.client.gfx.surface.RenderTargetLease;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;
import org.lwjgl.opengl.GL42C;

public class OpenGlCommandEncoder extends CommandEncoder {
   private final OpenGlDevice device;

   OpenGlCommandEncoder(OpenGlDevice device) {
      this.device = device;
   }

   @Override
   public TransferPass beginTransfer() {
      return new OpenGlTransferPass();
   }

   @Override
   public ComputePass beginComputePass() {
      return new OpenGlComputePass();
   }

   @Override
   public RenderPass beginExternalRenderPass(Supplier<RenderTargetLease> target) {
      return new OpenGlRenderPass(this.device, target.get());
   }

   @Override
   public RenderPass beginRenderPass(TextureView color, OptionalInt clearColor, TextureView depth, OptionalDouble clearDepth) {
      OpenGlRenderPass pass = new OpenGlRenderPass(this.device, null);
      pass.setAttachments(color, depth);
      pass.clearAttachments(clearColor, depth == null ? OptionalDouble.empty() : clearDepth);
      return pass;
   }

   @Override
   public void transitionBuffer(BufferSlice slice, int stages, BufferAccess access) {
      Buffer buffer = slice.buffer();

      for (BufferRangeState previous : buffer.overlappingRanges(slice.offset(), slice.length())) {
         if (previous.access == BufferAccess.STORAGE_WRITE) {
            GL42C.glMemoryBarrier(OpenGlMemoryBarriers.bufferConsumerBits(access));
            break;
         }
      }

      buffer.setRangeState(slice.offset(), slice.length(), access, stages);
   }

   @Override
   public void transitionTexture(TextureView view, int stages, TextureInfo.TextureAccess access, TextureInfo.TextureLayout layout) {
      if (view.access == TextureInfo.TextureAccess.STORAGE_WRITE) {
         GL42C.glMemoryBarrier(OpenGlMemoryBarriers.textureConsumerBits(access));
      }

      view.access = access;
      if (layout != null) {
         view.layout = layout;
      }
   }
}
