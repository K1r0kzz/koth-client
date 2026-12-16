package dev.koth.combatengine.client.gfx.opengl;

import dev.koth.combatengine.client.gfx.buffer.BufferAccess;
import dev.koth.combatengine.client.gfx.texture.TextureInfo;

public final class OpenGlMemoryBarriers {
   private OpenGlMemoryBarriers() {
   }

   public static int bufferConsumerBits(BufferAccess access) {
      return switch (access) {
         case UNDEFINED -> 0;
         case VERTEX_READ -> 1;
         case INDEX_READ -> 2;
         case UNIFORM_READ -> 4;
         case INDIRECT_READ -> 64;
         case STORAGE_READ, STORAGE_WRITE -> 8192;
         case TRANSFER_READ, TRANSFER_WRITE -> 512;
      };
   }

   public static int textureConsumerBits(TextureInfo.TextureAccess access) {
      return switch (access) {
         case UNDEFINED, PRESENT -> 0;
         case SAMPLED -> 8;
         case STORAGE_READ, STORAGE_WRITE -> 32;
         case COLOR_ATTACHMENT, DEPTH_ATTACHMENT -> 1024;
         case TRANSFER_READ, TRANSFER_WRITE -> 256;
      };
   }
}
