package dev.koth.combatnative.natives;

public final class NativeModule implements AutoCloseable {
   private final String wgslSource;

   public NativeModule(String wgslSource) {
      this.wgslSource = wgslSource;
   }

   public String wgslSource() {
      return this.wgslSource;
   }

   @Override
   public void close() {
   }
}
