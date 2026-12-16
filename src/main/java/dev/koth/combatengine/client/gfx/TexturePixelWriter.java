package dev.koth.combatengine.client.gfx;

import java.nio.ByteBuffer;

public final class TexturePixelWriter {
   private TexturePixelWriter() {
   }

   public static void putRgba(ByteBuffer destination, int argb) {
      destination.put((byte)(argb >> 16 & 0xFF));
      destination.put((byte)(argb >> 8 & 0xFF));
      destination.put((byte)(argb & 0xFF));
      destination.put((byte)(argb >> 24 & 0xFF));
   }
}
