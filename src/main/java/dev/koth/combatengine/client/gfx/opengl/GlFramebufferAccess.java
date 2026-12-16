package dev.koth.combatengine.client.gfx.opengl;

public interface GlFramebufferAccess {
   int depthInternalFormat();

   void bindFramebuffer(int var1, int var2);

   void framebufferTexture2D(int var1, int var2, int var3, int var4, int var5);

   void deleteFramebuffer(int var1);
}
