package dev.koth.combatnative.natives;

public interface WindowBackend extends AutoCloseable {
   long windowHandle();

   void synchronizeWithMainWindow();

   void setVisible(boolean var1);

   @Override
   void close();

   int framebufferWidth();

   int framebufferHeight();
}
