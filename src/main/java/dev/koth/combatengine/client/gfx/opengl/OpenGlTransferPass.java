package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.buffer.BufferSlice;
import dev.koth.combatengine.client.gfx.command.TransferPass;
import dev.koth.combatengine.client.gfx.texture.TextureView;
import org.lwjgl.opengl.GL33C;

public class OpenGlTransferPass extends TransferPass {
   @Override
   public void uploadTexture(TextureView destination, BufferSlice source) {
      OpenGlTextureView view = (OpenGlTextureView)destination;
      OpenGlTexture texture = (OpenGlTexture)view.texture;
      int mip = view.baseMipLevel;
      int width = view.width(0);
      int height = view.height(0);
      int depth = view.depth(0);
      int oldTexture = GL33C.glGetInteger(OpenGlTexture.bindingQuery(texture.target));
      int alignment = GL33C.glGetInteger(3317);
      int rowLength = GL33C.glGetInteger(3314);
      int skipPixels = GL33C.glGetInteger(3316);
      int skipRows = GL33C.glGetInteger(3315);
      int imageHeight = GL33C.glGetInteger(32878);
      int skipImages = GL33C.glGetInteger(32877);
      int unpackBuffer = GL33C.glGetInteger(35055);
      GL33C.glPixelStorei(3317, 1);
      GL33C.glPixelStorei(3314, 0);
      GL33C.glPixelStorei(3316, 0);
      GL33C.glPixelStorei(3315, 0);
      GL33C.glPixelStorei(32878, 0);
      GL33C.glPixelStorei(32877, 0);
      GL33C.glBindBuffer(35052, 0);
      GL33C.glBindTexture(texture.target, texture.textureId);
      if (texture.target == 32879) {
         GL33C.nglTexSubImage3D(
            texture.target, mip, 0, 0, 0, width, height, depth, texture.pixelFormat, texture.pixelType, source.buffer().mappedAddress() + source.offset()
         );
      } else {
         GL33C.nglTexSubImage2D(
            texture.target, mip, 0, 0, width, height, texture.pixelFormat, texture.pixelType, source.buffer().mappedAddress() + source.offset()
         );
      }

      GL33C.glBindTexture(texture.target, oldTexture);
      GL33C.glPixelStorei(3317, alignment);
      GL33C.glPixelStorei(3314, rowLength);
      GL33C.glPixelStorei(3316, skipPixels);
      GL33C.glPixelStorei(3315, skipRows);
      GL33C.glPixelStorei(32878, imageHeight);
      GL33C.glPixelStorei(32877, skipImages);
      GL33C.glBindBuffer(35052, unpackBuffer);
   }

   @Override
   public void end() {
   }
}
