package dev.koth.combatengine.client.particle;

import java.nio.ByteBuffer;

public record ParticleBuffer(Class<?> particleType, ByteBuffer pixels, int width, int height) {
   public Class<?> particleType() {
      try {
         Class.forName(Class.class.getName(), true, Class.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      return this.particleType;
   }

   public ByteBuffer pixels() {
      try {
         Class.forName(ByteBuffer.class.getName(), true, ByteBuffer.class.getClassLoader());
      } catch (ClassNotFoundException var2) {
         throw new IllegalStateException("Resolved class initialization failed", var2);
      }

      return this.pixels;
   }
}
